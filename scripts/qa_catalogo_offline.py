"""UI acceptance: the real app, freshly installed with airplane mode already on."""
from pathlib import Path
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
    dump = adb("shell", "uiautomator", "dump", "/dev/tty")
    return ET.fromstring(re.search(rb"<hierarchy.*?</hierarchy>", dump, re.S)[0])


def select(value):
    for _ in range(7):
        try:
            for n in nodes().iter("node"):
                if value in (n.get("text"), n.get("content-desc")):
                    a, b, c, d = map(int, re.findall(r"\d+", n.attrib["bounds"]))
                    adb("shell", "input", "tap", str((a+c)//2), str((b+d)//2))
                    return
        except (TypeError, ET.ParseError):
            pass
        time.sleep(.5)
    raise AssertionError(f"UI item not found: {value}")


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
    adb("install", "app/build/outputs/apk/debug/app-debug.apk")
    adb("shell", "am", "start", "-W", "-n", f"{PKG}/br.com.pontopedagio.app.MainActivity")
    select("Menu de atendimentos e configurações")
    select("Base nacional de pedágios")
    replace("Praça ou rodovia", "Moreira")
    date_field = next(n.get("text") for n in nodes().iter("node") if re.fullmatch(r"\d{4}-\d\d-\d\d", n.get("text", "")))
    replace(date_field, "2026-12-16", 10)
    select("Consultar")
    result("federal", "Moreira César", "BR-116/SP", "Categoria 1 (automóvel): R$ 17,10", "01/09/2026", "https://anttlegis.antt.gov.br")
    replace("Moreira", "SP-070", 7)
    select("Consultar")
    result("estadual", "Guararema", "SP-070/SP", "Categoria 1 (automóvel): R$ 5,70", "01/07/2026", "https://www.ecoviaslestepaulista.com.br")
    replace("1", "2", 1)
    select("Consultar")
    result("categoria-ausente", "Guararema", "Categoria 2: tarifa não verificada")
    assert adb("shell", f"run-as {PKG} sh -c 'test ! -e files/national-toll-catalog-v1.snapshot && echo APK-ASSET'").strip() == b"APK-ASSET"
finally:
    (OUT/"logcat.txt").write_bytes(adb("logcat", "-d", "-t", "1200"))
    (OUT/"tela.png").write_bytes(adb("exec-out", "screencap", "-p"))
