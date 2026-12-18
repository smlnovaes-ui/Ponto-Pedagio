import hashlib
import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from verify_fundamental_proofs import HEADER, verify


class ProofTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.addCleanup(self.temp.cleanup)
        subprocess.run(["git", "init", "-q"], cwd=self.root, check=True)
        self.evidence = {
            "dimension": "TESTS", "id": "fixture", "fingerprint": "a" * 64,
            "from": "2026-12-18", "through": "2026-12-19", "producer": "one",
            "reviewer": "two", "caseId": "round-trip", "evidence": ["fixture"],
            "routes": {d: {"geometryRef": d, "expected": "12.30", "actual": "12.30", "passed": True}
                       for d in ("outbound", "return")},
        }

    def ledger(self):
        data = json.dumps(self.evidence).encode()
        (self.root / "proof.json").write_bytes(data)
        subprocess.run(["git", "add", "proof.json"], cwd=self.root, check=True)
        subprocess.run(["git", "-c", "user.name=Test", "-c", "user.email=test@example.org",
                        "commit", "-qm", "fixture", "--allow-empty"], cwd=self.root, check=True)
        sha = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=self.root, text=True).strip()
        url = f"https://github.com/smlnovaes-ui/Ponto-Pedagio/blob/{sha}/proof.json"
        fields = ["TESTS", "fixture", "a" * 64, "2026-12-18", "2026-12-19", "one", "two",
                  url, hashlib.sha256(data).hexdigest(), "round-trip"]
        return HEADER + "\n" + "\t".join(fields) + "\n"

    def test_verified_and_tampered(self):
        ledger = self.ledger()
        self.assertEqual(verify(self.root, ledger), 1)
        with self.assertRaises(ValueError):
            verify(self.root, ledger.replace("round-trip", "other"))
        with self.assertRaises(ValueError):
            verify(self.root, ledger + ledger.splitlines()[1] + "\n")

    def test_unverified_return(self):
        self.evidence["routes"]["return"]["passed"] = False
        with self.assertRaises(ValueError):
            verify(self.root, self.ledger())


if __name__ == "__main__":
    unittest.main()
