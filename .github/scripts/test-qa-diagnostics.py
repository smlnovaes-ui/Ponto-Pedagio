"""Deterministic host-side tests. No real Gradle, APK or ADB device is used."""
import os
import subprocess
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
FAKE_ADB = r'''#!/usr/bin/env python3
import hashlib, os, sys
from pathlib import Path
from xml.sax.saxutils import quoteattr

args = sys.argv[1:]
scenario = os.environ["SCENARIO"]
state = Path("state")
phase = int(state.read_text()) if state.exists() else 0
if args == ["get-serialno"]:
    print("device-real" if scenario == "physical" else "emulator-5554")
elif args[:1] == ["install"]:
    print("Success")
elif args[:3] == ["shell", "am", "start"]:
    print("Status: ok")
elif args[:3] == ["shell", "input", "tap"]:
    state.write_text(str(phase+1))
elif args[:3] == ["shell", "uiautomator", "dump"]:
    print("UI hierarchy dumped")
elif args[:3] == ["exec-out", "uiautomator", "dump"] or args[:2] == ["exec-out", "cat"]:
    if scenario == "file-only" and args[:3] == ["exec-out", "uiautomator", "dump"]:
        print("ERROR: tty unavailable")
        sys.exit(0)
    dump_count = Path("dump-count")
    dumps = int(dump_count.read_text()) if dump_count.exists() else 0
    dump_count.write_text(str(dumps + 1))
    if scenario == "transient-xml" and dumps == 0:
        print("ERROR: transient UI dump failure")
        sys.exit(0)
    if scenario == "bad-xml": print("ERROR: UI dump failed"); sys.exit(0)
    if phase in (0, 4):
        labels = ["Menu de atendimentos e configurações"]
    elif phase in (1, 5):
        labels = ["Base nacional de pedágios"]
    elif phase == 2:
        delay = Path("label-delay")
        count = int(delay.read_text()) if delay.exists() else 0
        delay.write_text(str(count+1))
        labels = ["Consultando o catálogo local…"] if scenario == "delayed-label" and count < 2 else ["Atualizar agora"]
    elif phase == 3:
        if scenario == "rejected":
            labels = ["Atualização não aplicada", "fonte indisponível"]
        elif scenario == "timeout":
            labels = ["Consultando fontes"]
        else:
            tariffs = "0 tarifas de automóvel de referência" if scenario == "zero" else "358 tarifas de automóvel de referência"
            labels = ["Base nacional atualizada", tariffs, "Pendências bloqueantes: 0", "OK"]
    else:
        labels = ["Registros locais: 445", "Tarifas de automóvel de referência: 358",
                  "UFs cobertas: 13/27", "Recorte prioritário: 1.000 km de Lorena/SP",
                  "Sem coordenadas na fonte: 0", "Pendências bloqueantes: 0",
                  "Pendências bloqueantes dentro do recorte: 0", "Possíveis duplicidades: 0"]
        if scenario == "empty":
            labels.append("Nenhuma base local foi instalada ainda.")
    print("<?xml version='1.0'?><hierarchy>" + "".join(
        "<node text="+quoteattr(x)+" bounds='[0,0][100,100]' />" for x in labels)+"</hierarchy>")
elif args[:3] == ["shell", "settings", "get"]:
    print("0" if scenario == "network" else "1")
elif args[:4] == ["shell", "cmd", "wifi", "status"]:
    print("Wi-Fi is disabled")
elif args[:3] == ["shell", "dumpsys", "connectivity"]:
    print("Active default network: none")
elif "sha256sum" in args:
    print(hashlib.sha256(b"remote" if scenario == "checksum" else b"catalog").hexdigest(), args[-1])
elif args[:2] == ["exec-out", "run-as"]:
    sys.stdout.buffer.write(b"catalog")
'''
FAKE_GRADLE = r'''#!/usr/bin/env bash
attempt=0
[[ ! -f gradle-count ]] || read -r attempt < gradle-count
attempt=$((attempt+1))
echo "$attempt" > gradle-count
case "$SCENARIO" in
  recovered) if (( attempt == 1 )); then echo "Could not resolve artifact"; echo "Could not GET 'https://repo.maven.apache.org/a'. Received status code 429 from server"; exit 1; fi ;;
  exhausted) echo "Could not resolve artifact"; echo "Could not GET 'https://repo.maven.apache.org/a'. Received status code 429 from server"; exit 1 ;;
  compile) echo "Compilation failed"; exit 2 ;;
esac
echo "BUILD SUCCESSFUL"
'''
FAKE_JAVA = r'''#!/usr/bin/env python3
import sys
from pathlib import Path
args = sys.argv[1:]
if "br.com.pontopedagio.core.NationalCatalogAuditCli" in args:
    cli = args.index("br.com.pontopedagio.core.NationalCatalogAuditCli")
    Path(args[cli+6]).write_text("severity\tkind\ttoll_id\tdetail\n")
    blocked = __import__("os").environ["SCENARIO"] == "blockers"
    print("manifest_matches=true")
    print("records=445")
    print("blockers=" + ("1" if blocked else "0"))
    print("blockers_within_radius=" + ("1" if blocked else "0"))
    print("duplicate_candidates=0")
    sys.exit(2 if blocked else 0)
sys.exit(0)
'''
class Tests(unittest.TestCase):
    def run_fake(self, script, scenario):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            for name, contents in (("adb", FAKE_ADB), ("gradle", FAKE_GRADLE), ("java", FAKE_JAVA),
                                   ("rg", "#!/bin/sh\nexit 0\n"), ("sleep", "#!/bin/sh\nexit 0\n")):
                p = root / name
                p.write_text(contents)
                p.chmod(0o755)
            env = dict(os.environ, PATH=f"{root}:{os.environ['PATH']}", SCENARIO=scenario, GITHUB_STEP_SUMMARY=str(root/"summary"))
            cmd = ["bash", str(HERE / script)]
            if script == "gradle-ci-build.sh":
                cmd += ["qa-national", "--no-daemon", ":app:assembleDebug"]
            proc = subprocess.run(cmd, cwd=root, env=env, text=True, capture_output=True, timeout=100)
            artifacts = root/"qa-national"
            log = artifacts/("build-status.log" if script.startswith("gradle") else "diagnostics.log")
            return proc.returncode, log.read_text(), (root/"gradle-count").read_text().strip() if (root/"gradle-count").exists() else "", (artifacts/"coverage-status.txt").read_text().strip() if (artifacts/"coverage-status.txt").exists() else ""

    def test_partial_is_not_full(self):
        rc, log, _, coverage = self.run_fake("national-catalog-qa.sh", "ok")
        self.assertEqual(rc, 0, log)
        self.assertEqual(coverage, "partial")
        self.assertIn("WARN [TARIFF_COVERAGE/national-coverage]", log)
        self.assertIn("PASS [OFFLINE_PERSISTENCE/national-toll-catalog-v1.manifest]", log)

    def test_transient_ui_dump_recovers(self):
        rc, log, _, coverage = self.run_fake("national-catalog-qa.sh", "transient-xml")
        self.assertEqual(rc, 0, log)
        self.assertEqual(coverage, "partial")
        self.assertIn("RETRY [INFRASTRUCTURE/ui-dump] tentativa=1/5", log)
        self.assertIn("RECOVERED [INFRASTRUCTURE/ui-dump] tentativa=2/5", log)

    def test_wait_for_async_label(self):
        rc, log, _, coverage = self.run_fake("national-catalog-qa.sh", "delayed-label")
        self.assertEqual(rc, 0, log)
        self.assertEqual(coverage, "partial")
        self.assertIn("WAIT [UI_NAVIGATION/start-update]", log)

    def test_file_dump_fallback(self):
        rc, log, _, coverage = self.run_fake("national-catalog-qa.sh", "file-only")
        self.assertEqual(rc, 0, log)
        self.assertEqual(coverage, "partial")
        self.assertIn("RECOVERED [INFRASTRUCTURE/ui-dump] tentativa=3/5", log)

    def test_failure_categories(self):
        for scenario, marker in (
            ("physical", "INFRASTRUCTURE/emulator"),
            ("bad-xml", "INFRASTRUCTURE/ui-dump"),
            ("rejected", "ONLINE_UPDATE/wait-update"),
            ("zero", "TARIFF_COVERAGE/online-tariffs"),
            ("network", "INFRASTRUCTURE/disable-network"),
            ("empty", "OFFLINE_PERSISTENCE/no-empty-catalog"),
            ("checksum", "OFFLINE_PERSISTENCE/national-toll-catalog-v1.snapshot"),
            ("blockers", "CATALOG_BLOCKERS/snapshot-audit"),
        ):
            with self.subTest(scenario=scenario):
                rc, log, _, _ = self.run_fake("national-catalog-qa.sh", scenario)
                self.assertNotEqual(rc, 0, log)
                self.assertIn("FAIL [" + marker + "]", log)
                self.assertIn("esperado:", log)

    def test_gradle_retries(self):
        for scenario, code, count in (("recovered", 0, "2"), ("exhausted", 1, "3"), ("compile", 2, "1")):
            with self.subTest(scenario=scenario):
                rc, log, actual, _ = self.run_fake("gradle-ci-build.sh", scenario)
                self.assertEqual((rc, actual), (code, count), log)
                if scenario != "compile":
                    self.assertIn("INFRASTRUCTURE/dependencies", log)
                else:
                    self.assertNotIn("RETRY", log)
if __name__ == "__main__":
    unittest.main()
