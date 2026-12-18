"""UI acceptance: the real app, freshly installed with airplane mode already on."""
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo
import re
import subprocess
import os
import sys
import traceback
import time
import xml.etree.ElementTree as ET

PKG = "br.com.pontopedagio.app.catalogoqa"
OUT = Path("qa-catalog-evidence")
OUT.mkdir(exist_ok=True)
LOG = OUT / "diagnostics.log"
LOG.write_text("", encoding="utf-8")
stage = "INFRASTRUCTURE/start"
expected = "emulador disponível"
emulator_ready = False


def log(message):
    print(message, flush=True)
    with LOG.open("a", encoding="utf-8") as handle:
        handle.write(message + "\n")


def begin(category, name, condition):
    global stage, expected
    stage, expected = f"{category}/{name}", condition
    log(f"CHECK [{stage}] esperado: {expected}")


def check(condition, observed):
    if not condition:
        raise AssertionError(f"esperado: {expected}; encontrado: {observed}")
    log(f"PASS [{stage}] encontrado: {observed}")



def adb(*args):
    try:
        return subprocess.check_output(["adb", *args], stderr=subprocess.PIPE, timeout=60)
    except subprocess.CalledProcessError as exc:
        message = f"ADB exit={exc.returncode}; args={args}; stderr={exc.stderr.decode(errors='replace')}"
        log(f"ERROR [INFRASTRUCTURE/adb] {message}")
        raise
    except subprocess.TimeoutExpired:
        log(f"ERROR [INFRASTRUCTURE/adb] timeout: {args}")
        raise


def nodes():
    # System launcher ANRs can appear over any screen, including result polling.
    # Recover only the identified launcher dialog. App ANRs remain failures.
    for attempt in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/ponto-catalogo-qa.xml")
        dump = adb("exec-out", "cat", "/sdcard/ponto-catalogo-qa.xml")
        (OUT/"ultima-hierarquia.xml").write_bytes(dump)
        tree = ET.fromstring(dump)
        wait = _pixel_launcher_wait_node(tree)
        if wait is None:
            return tree
        action = wait
        if attempt >= 1:
            for node in tree.iter("node"):
                label = (node.get("text", "") or node.get("content-desc", "")).strip().casefold()
                if label in ("close app", "fechar app", "fechar aplicativo"):
                    action = node
                    break
        log(f"RECOVER [INFRASTRUCTURE/pixel-launcher-anr] tentativa {attempt + 1}")
        _tap_node(action)
        time.sleep(2)
    raise AssertionError("Pixel Launcher ANR persistiu após quatro tentativas")


def _pixel_launcher_wait_node(contents):
    """Return the safe action for the known emulator launcher ANR, if present.

    This is intentionally limited to Pixel Launcher. An ANR from Ponto Pedágio
    must remain a test failure instead of being dismissed by the harness.
    """
    labels = [
        (node.get("text", "") or node.get("content-desc", "")).strip()
        for node in contents.iter("node")
    ]
    launcher_anr = any(
        "pixel launcher" in label.casefold()
        and (
            "isn't responding" in label.casefold()
            or "is not responding" in label.casefold()
            or "não está respondendo" in label.casefold()
        )
        for label in labels
    )
    if not launcher_anr:
        return None
    for node in contents.iter("node"):
        label = (node.get("text", "") or node.get("content-desc", "")).strip().casefold()
        if label in ("wait", "aguardar"):
            return node
    return None


def _tap_node(node):
    bounds = re.findall(r"\d+", node.attrib["bounds"])
    if len(bounds) != 4:
        raise ValueError(f"invalid UI bounds: {node.attrib.get('bounds')!r}")
    a, b, c, d = map(int, bounds)
    adb("shell", "input", "tap", str((a+c)//2), str((b+d)//2))


def select(value):
    begin("UI_NAVIGATION", "select", f"rótulo {value!r}")
    for attempt in range(1, 8):
        try:
            contents = nodes()
            launcher_wait = _pixel_launcher_wait_node(contents)
            if launcher_wait is not None:
                log(f"RECOVER [INFRASTRUCTURE/pixel-launcher-anr] tentativa {attempt}: escolhendo Aguardar")
                _tap_node(launcher_wait)
                time.sleep(1)
                resumed = adb("shell", "am", "start", "-W", "-n", f"{PKG}/br.com.pontopedagio.app.MainActivity")
                if b"Status: ok" not in resumed:
                    raise AssertionError(f"app não retomou após ANR do launcher: {resumed.decode(errors='replace')}")
                time.sleep(2)
                continue
            for n in contents.iter("node"):
                if value.casefold() in (n.get("text", "").casefold(), n.get("content-desc", "").casefold()):
                    _tap_node(n)
                    time.sleep(1)
                    check(True, f"rótulo {value!r}, tentativa {attempt}")
                    return
            # A transient system overlay may have intercepted the menu tap.
            # Reopen only while the home screen is still visible.
            if value == "Base nacional de pedágios":
                for n in contents.iter("node"):
                    if n.get("content-desc") == "Menu de atendimentos e configurações":
                        log(f"RETRY [UI_NAVIGATION/menu] tentativa {attempt}")
                        _tap_node(n)
                        time.sleep(1)
                        break
        except (TypeError, ET.ParseError, subprocess.CalledProcessError) as exc:
            log(f"WAIT [{stage}] tentativa {attempt}: {exc}")
        time.sleep(.5)
    observed = []
    try:
        observed = [(n.get("text"), n.get("content-desc")) for n in nodes().iter("node") if n.get("text") or n.get("content-desc")]
    except (TypeError, ET.ParseError, subprocess.CalledProcessError):
        pass
    raise AssertionError(f"UI item not found: {value}; nodes={observed}")


def replace(value, new, delete_count=0):
    select(value)
    if delete_count:
        adb("shell", "input", "keyevent", "KEYCODE_MOVE_END", *(["KEYCODE_DEL"]*delete_count))
    adb("shell", "input", "text", new)
    adb("shell", "input", "keyevent", "KEYCODE_BACK")


def result(name, *expected):
    begin("TARIFF_COVERAGE", name, ", ".join(expected))
    for attempt in range(20):
        contents = nodes()
        text = "\n".join(n.get("text", "").replace("\u00a0", " ").replace("\u202f", " ") for n in contents.iter("node"))
        if all(token in text for token in expected):
            break
        time.sleep(.5)
    (OUT/f"{name}.xml").write_bytes(ET.tostring(contents, encoding="utf-8"))
    for token in expected:
        if token not in text:
            raise AssertionError(f"token ausente: {token!r}; encontrado: {text}")
    check(True, text)
    select("Voltar")


try:
    begin("INFRASTRUCTURE", "emulator", "serial emulator-*")
    serial = adb("get-serialno").decode().strip()
    check(serial.startswith("emulator-"), serial)
    os.environ["ANDROID_SERIAL"] = serial
    emulator_ready = True
    # Android's airplane-mode heads-up can cover the app's menu during taps.
    # This setting is changed only on the verified disposable emulator.
    adb("shell", "settings", "put", "global", "heads_up_notifications_enabled", "0")
    begin("INFRASTRUCTURE", "disable-network", "modo avião ligado, Wi-Fi desligado e nenhuma rede ativa")
    adb("shell", "svc", "wifi", "disable")
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    adb("shell", "svc", "wifi", "disable")
    adb("shell", "svc", "data", "disable")
    airplane = adb("shell", "settings", "get", "global", "airplane_mode_on").strip()
    check(airplane == b"1", f"airplane_mode_on={airplane!r}")
    for _ in range(10):
        wifi = adb("shell", "cmd", "wifi", "status").decode()
        connectivity = adb("shell", "dumpsys", "connectivity").decode()
        (OUT/"wifi-status.txt").write_text(wifi, encoding="utf-8")
        (OUT/"connectivity.txt").write_text(connectivity, encoding="utf-8")
        default = re.search(r"Active default network:\s*(\S+)", connectivity, re.I)
        if re.search(r"wi-?fi is disabled", wifi, re.I) and default and default[1].lower() in ("none", "null"):
            break
        time.sleep(1)
    else:
        raise AssertionError(f"Networks not disabled: {wifi!r}, default={default[1] if default else 'not reported'}")
    check(True, f"{wifi.strip()}; default={default[1]}")
    begin("INFRASTRUCTURE", "install", "APK instalado com Success")
    install = adb("install", "app/build/outputs/apk/debug/app-debug.apk").decode()
    check("Success" in install, install)
    begin("INFRASTRUCTURE", "launch", "Status: ok")
    launched = adb("shell", "am", "start", "-W", "-n", f"{PKG}/br.com.pontopedagio.app.MainActivity").decode()
    check("Status: ok" in launched, launched)
    time.sleep(2)
    select("Menu de atendimentos e configurações")
    select("Base nacional de pedágios")
    begin("CATALOG_BLOCKERS", "seed-reviewed", "sem bloqueios fora das suspensões estaduais identificadas e sem duplicidades")
    zero_tokens = ("Possíveis duplicidades: 0",)
    def reviewed_blockers(text):
        return "Bloqueios sem suspensão estadual: 0" in text or "Pendências bloqueantes: 0" in text
    for attempt in range(1, 31):
        seed_text = "\n".join(n.get("text", "") for n in nodes().iter("node"))
        if reviewed_blockers(seed_text) and all(token in seed_text for token in zero_tokens):
            break
        if attempt < 30 and "Base nacional de pedágios" in seed_text and "Atualizar agora" not in seed_text and "Consultando o catálogo local" not in seed_text:
            select("Base nacional de pedágios")
        else:
            time.sleep(1)
    check(reviewed_blockers(seed_text) and all(token in seed_text for token in zero_tokens), seed_text)
    # The catalog summary is a modal dialog. Close it before navigating to the
    # offline lookup entry in the underlying menu.
    select("FECHAR")
    select("Menu de atendimentos e configurações")
    select("Consultar base offline")
    replace("Praça ou rodovia", "Moreira")
    begin("TARIFF_COVERAGE", "default-date", "data exibida igual à data local do emulador")
    date_field = next(n.get("text") for n in nodes().iter("node") if re.fullmatch(r"\d{4}-\d\d-\d\d", n.get("text", "")))
    device_now = datetime.fromtimestamp(int(adb("shell", "date", "+%s").strip()), ZoneInfo("America/Sao_Paulo"))
    check(date_field == device_now.date().isoformat(), f"UI={date_field}; dispositivo={device_now}")
    if date_field != "2026-12-18":
        replace(date_field, "2026-12-18", 10)
    select("Consultar")
    result("virada", "Moreira César", "Categoria 1 (automóvel): R$ 17,10",
           "Vigência: desde 01/09/2026", "Data consultada: 18/12/2026")
    replace("2026-12-18", "2026-12-17", 10)
    select("Consultar")
    result("federal", "Moreira César", "BR-116/SP", "Categoria 1 (automóvel): R$ 17,10", "01/09/2026", "https://anttlegis.antt.gov.br")
    replace("Moreira", "SP-070", 7)
    select("Consultar")
    result("estadual", "Guararema", "SP-070/SP", "Categoria 1 (automóvel): R$ 5,70", "01/07/2026", "https://www.ecoviaslestepaulista.com.br")
    replace("1", "2", 1)
    select("Consultar")
    result("categoria-ausente", "Guararema", "Categoria 2: tarifa não verificada")
    replace("2", "1", 1)
    replace("SP-070", "Amparo", 6)
    select("Consultar")
    result("fernao-dias", "Santo Antônio do Amparo", "BR-381/MG", "Categoria 1 (automóvel): R$ 3,70", "12/05/2026")
    replace("Amparo", "Guararema", 6)
    select("Consultar")
    result("guararema-rodovias", "Guararema Norte", "Guararema Sul", "BR-116/SP", "SP-070/SP",
           "Categoria 1 (automóvel): R$ 4,60", "Categoria 1 (automóvel): R$ 5,70")
    replace("Guararema", "Itatiaia", 9)
    select("Consultar")
    result("itatiaia", "Itatiaia Norte", "Itatiaia Sul", "BR-116/RJ", "Categoria 1 (automóvel): R$ 14,70")
    replace("Itatiaia", "Caete", 8)
    select("Consultar")
    result("nova-381", "Caeté", "Free Flow", "Categoria 1 (automóvel): R$ 15,50", "17/12/2026")
    replace("Caete", "MG-459", 5)
    select("Consultar")
    result("sul-de-minas-suspenso", "Monte Sião", "MG-459/MG", "Free Flow", "Categoria 1 (automóvel): tarifa não verificada", "ARTEMIG")
    # The external directions shortcut must be reachable without network, API or USB.
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    select("Menu de atendimentos e configurações")
    select("Simular rota e pedágios")
    replace("Origem, ex. Lorena/SP", "Lorena/SP")
    replace("Destino, ex. Vitória/ES", "Santos/SP")
    select("Abrir rota no Google Maps")
    begin("UI_NAVIGATION", "google-maps-without-key", "opções Ida e Volta sem consulta à API")
    maps_chooser = nodes()
    (OUT/"maps-chooser.xml").write_bytes(ET.tostring(maps_chooser, encoding="utf-8"))
    maps_labels = {n.get("text", "").casefold() for n in maps_chooser.iter("node")}
    check({"ida", "volta"}.issubset(maps_labels), sorted(maps_labels))
    begin("OFFLINE_PERSISTENCE", "apk-asset", "APK-ASSET; nenhum snapshot baixado previamente")
    asset = adb("shell", f"run-as {PKG} sh -c 'test ! -e files/national-toll-catalog-v1.snapshot && echo APK-ASSET'").strip()
    check(asset == b"APK-ASSET", repr(asset))
    log("RESULT exit=0; todas as validações executadas")
except Exception as exc:
    log(f"FAIL [{stage}] esperado: {expected}; motivo: {type(exc).__name__}: {exc}")
    log(traceback.format_exc())
    log(f"RESULT falha; última etapa={stage}")
    raise
finally:
    # Collection must neither mask the original error nor touch physical devices.
    if emulator_ready:
        for filename, args in (
            ("crash-logcat.txt", ("logcat", "-b", "crash", "-d")),
            ("logcat.txt", ("logcat", "-d", "-t", "1200")),
            ("tela.png", ("exec-out", "screencap", "-p")),
        ):
            try:
                (OUT/filename).write_bytes(adb(*args))
            except Exception as exc:
                log(f"WARN [INFRASTRUCTURE/evidence] {filename}: {exc}")
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        try:
            with open(summary, "a", encoding="utf-8") as handle:
                handle.write("### QA catálogo offline\n\n```text\n")
                handle.write("\n".join(LOG.read_text(encoding="utf-8").splitlines()[-35:]))
                handle.write("\n```\n")
        except OSError as exc:
            print(f"WARN não foi possível gravar resumo: {exc}", file=sys.stderr)
