"""UI acceptance: the real app, freshly installed with airplane mode already on."""
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "br.com.pontopedagio.app.catalogoqa"
OUT = Path("qa-catalog-evidence")
OUT.mkdir(exist_ok=True)


def adb(*args):
    return subprocess.check_output(["adb", *args])


def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ponto-catalogo-qa.xml")
    dump = adb("exec-out", "cat", "/sdcard/ponto-catalogo-qa.xml")
    (OUT/"ultima-hierarquia.xml").write_bytes(dump)
    return ET.fromstring(dump)


def select(value):
    for _ in range(7):
        try:
            for n in nodes().iter("node"):
                if value.casefold() in (n.get("text", "").casefold(), n.get("content-desc", "").casefold()):
                    a, b, c, d = map(int, re.findall(r"\d+", n.attrib["bounds"]))
                    adb("shell", "input", "tap", str((a+c)//2), str((b+d)//2))
                    return
        except (TypeError, ET.ParseError, subprocess.CalledProcessError):
            pass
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
    contents = nodes()
    (OUT/f"{name}.xml").write_bytes(ET.tostring(contents, encoding="utf-8"))
    text = "\n".join(n.get("text", "").replace("\u00a0", " ").replace("\u202f", " ") for n in contents.iter("node"))
    for token in expected:
        assert token in text, (name, token, text)
    print(f"PASS {name}: {', '.join(expected)}", flush=True)
    select("Voltar")


try:
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    adb("shell", "svc", "wifi", "disable")
    adb("shell", "svc", "data", "disable")
    assert adb("shell", "settings", "get", "global", "airplane_mode_on").strip() == b"1"
    for _ in range(10):
        wifi = adb("shell", "cmd", "wifi", "status").decode()
        connectivity = adb("shell", "dumpsys", "connectivity").decode()
        default = re.search(r"Active default network:\s*(\S+)", connectivity, re.I)
        if "wifi is disabled" in wifi.lower() and default and default[1].lower() in ("none", "null"):
            break
        time.sleep(1)
    else:
        raise AssertionError(f"Networks not disabled: {wifi!r}, default={default[1] if default else 'not reported'}")
    print("PASS rede: modo avião ligado, Wi-Fi desligado e nenhuma rede ativa", flush=True)
    install = adb("install", "app/build/outputs/apk/debug/app-debug.apk").decode()
    assert "Success" in install, install
    launched = adb("shell", "am", "start", "-W", "-n", f"{PKG}/br.com.pontopedagio.app.MainActivity").decode()
    print(launched, flush=True)
    assert "Status: ok" in launched, launched
    time.sleep(2)
    select("Menu de atendimentos e configurações")
    select("Base nacional de pedágios")
    replace("Praça ou rodovia", "Moreira")
    date_field = next(n.get("text") for n in nodes().iter("node") if re.fullmatch(r"\d{4}-\d\d-\d\d", n.get("text", "")))
    device_now = datetime.fromtimestamp(int(adb("shell", "date", "+%s").strip()), ZoneInfo("America/Sao_Paulo"))
    assert date_field == device_now.date().isoformat(), (date_field, device_now)
    if date_field != "2026-12-17":
        replace(date_field, "2026-12-17", 10)
    select("Consultar")
    result("virada", "Moreira César", "Categoria 1 (automóvel): tarifa não verificada",
           "Última tarifa oficial conhecida: R$ 17,10", "16/12/2026", "Valor para a data não confirmado.")
    replace("2026-12-17", "2026-12-16", 10)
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
    result("nova-381", "Caeté", "Pórtico eletrônico", "Categoria 1 (automóvel): R$ 16,20", "06/08/2026")
    replace("Caete", "MG-459", 5)
    select("Consultar")
    result("sul-de-minas", "Monte Sião", "MG-459/MG", "Pórtico eletrônico", "Categoria 1 (automóvel): R$ 10,60", "16/11/2026")
    assert adb("shell", f"run-as {PKG} sh -c 'test ! -e files/national-toll-catalog-v1.snapshot && echo APK-ASSET'").strip() == b"APK-ASSET"
finally:
    print(adb("logcat", "-b", "crash", "-d").decode(errors="replace"), flush=True)
    (OUT/"logcat.txt").write_bytes(adb("logcat", "-d", "-t", "1200"))
    (OUT/"tela.png").write_bytes(adb("exec-out", "screencap", "-p"))
