"""Host-only failure injection for offline QA."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("qa_catalogo_offline.py").resolve()
FAKE = """#!/bin/sh
case "$1/$2/$3" in
get-serialno//) echo "$SERIAL";;
shell/cmd/connectivity) echo 'ADB failure' >&2; exit 17;;
*) echo 'artifact capture unavailable' >&2; exit 18;;
esac
"""
class Tests(unittest.TestCase):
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
