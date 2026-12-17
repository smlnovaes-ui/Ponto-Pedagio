"""Host-only failure injection for offline QA."""
import ast
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
import xml.etree.ElementTree as ET

SCRIPT = Path(__file__).with_name("qa_catalogo_offline.py").resolve()
FAKE = """#!/bin/sh
case "$1/$2/$3" in
get-serialno//) echo "$SERIAL";;
shell/settings/put|shell/svc/wifi) exit 0;;
shell/cmd/connectivity) echo 'ADB failure' >&2; exit 17;;
*) echo 'artifact capture unavailable' >&2; exit 18;;
esac
"""
class Tests(unittest.TestCase):
    def test_launcher_anr_recovery_is_strictly_scoped(self):
        tree = ast.parse(SCRIPT.read_text(encoding="utf-8"))
        helper = next(node for node in tree.body if isinstance(node, ast.FunctionDef) and node.name == "_pixel_launcher_wait_node")
        namespace = {}
        exec(compile(ast.Module(body=[helper], type_ignores=[]), str(SCRIPT), "exec"), namespace)
        find_wait = namespace["_pixel_launcher_wait_node"]

        pixel = ET.fromstring('<hierarchy><node text="Pixel Launcher isn\'t responding"/><node text="Wait" bounds="[0,0][10,10]"/></hierarchy>')
        app = ET.fromstring('<hierarchy><node text="Ponto Pedágio isn\'t responding"/><node text="Wait" bounds="[0,0][10,10]"/></hierarchy>')
        portuguese = ET.fromstring('<hierarchy><node text="Pixel Launcher não está respondendo"/><node text="Aguardar" bounds="[0,0][10,10]"/></hierarchy>')
        self.assertEqual(find_wait(pixel).get("text"), "Wait")
        self.assertEqual(find_wait(portuguese).get("text"), "Aguardar")
        self.assertIsNone(find_wait(app))

    def test_failure_survives_collect(self):
        for serial, marker in (("physical-123", "INFRASTRUCTURE/emulator"), ("emulator-5554", "INFRASTRUCTURE/disable-network")):
            with self.subTest(serial=serial), tempfile.TemporaryDirectory() as d:
                root = Path(d)
                fake = root/"adb"
                fake.write_text(FAKE)
                fake.chmod(0o755)
                env = dict(os.environ, PATH=f"{root}:{os.environ['PATH']}", SERIAL=serial, GITHUB_STEP_SUMMARY=str(root/"summary"))
                result = subprocess.run(["python3", str(SCRIPT)], cwd=root, env=env, capture_output=True, text=True)
                log = (root/"qa-catalog-evidence"/"diagnostics.log").read_text()
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("FAIL ["+marker+"]", log)
                if serial.startswith("emulator"):
                    self.assertIn("ADB exit=17", log)
                    self.assertIn("WARN [INFRASTRUCTURE/evidence]", log)
                else:
                    self.assertNotIn("artifact capture unavailable", log)
if __name__ == "__main__":
    unittest.main()
