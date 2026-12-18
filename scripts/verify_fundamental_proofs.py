#!/usr/bin/env python3
"""Verify pinned evidence files before building. Requires their commits locally."""
import hashlib
import json
import re
import subprocess
from datetime import date
from pathlib import Path
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]
HEADER = "tipo\tid\tfingerprint\tde\tate\tprodutor\trevisor\treferencia\tsha256\tcaso"
ALLOWED = {"GEOGRAPHY", "ROAD", "CALCULATION", "AUDIT", "TESTS"}
PREFIX = "/smlnovaes-ui/Ponto-Pedagio/blob/"


def verify(root, ledger):
    lines = ledger.splitlines()
    if not lines or lines[0] != HEADER:
        raise ValueError("Cabeçalho inválido")
    intervals = {}
    for number, line in enumerate(lines[1:], 2):
        if not line.strip():
            continue
        fields = line.split("\t")
        if len(fields) != 10:
            raise ValueError(f"Linha {number}: campos inválidos")
        kind, identity, fingerprint, start, end, producer, reviewer, url, digest, case = fields
        if (kind not in ALLOWED or not identity.strip() or not case.strip()
                or not re.fullmatch("[0-9a-f]{64}", fingerprint)
                or not re.fullmatch("[0-9a-f]{64}", digest)
                or not producer.strip() or not reviewer.strip()
                or producer.casefold() == reviewer.casefold()):
            raise ValueError(f"Linha {number}: prova inválida")
        first, last = date.fromisoformat(start), date.fromisoformat(end)
        if first > last:
            raise ValueError(f"Linha {number}: vigência inválida")
        key = (kind, identity, fingerprint)
        for a, b in intervals.get(key, []):
            if first <= b and a <= last:
                raise ValueError(f"Linha {number}: vigências sobrepostas")
        intervals.setdefault(key, []).append((first, last))
        parsed = urlsplit(url)
        match = re.fullmatch(re.escape(PREFIX) + r"([0-9a-f]{40})/([A-Za-z0-9_./-]+)", parsed.path)
        if (parsed.scheme != "https" or parsed.netloc != "github.com" or parsed.query
                or parsed.fragment or not match or ".." in parsed.path or "//" in parsed.path):
            raise ValueError(f"Linha {number}: referência deve fixar um commit")
        commit, path = match.groups()
        data = subprocess.check_output(["git", "show", f"{commit}:{path}"], cwd=root)
        if hashlib.sha256(data).hexdigest() != digest:
            raise ValueError(f"Linha {number}: hash divergente")
        evidence = json.loads(data)
        expected = {"dimension": kind, "id": identity, "fingerprint": fingerprint,
                    "from": start, "through": end, "producer": producer,
                    "reviewer": reviewer, "caseId": case}
        if any(evidence.get(k) != v for k, v in expected.items()):
            raise ValueError(f"Linha {number}: identidade da evidência divergente")
        if not isinstance(evidence.get("evidence"), list) or not evidence["evidence"]:
            raise ValueError(f"Linha {number}: evidências ausentes")
        if kind == "TESTS":
            for direction in ("outbound", "return"):
                result = evidence.get("routes", {}).get(direction, {})
                if (not result.get("geometryRef") or not result.get("expected")
                        or result.get("actual") != result.get("expected")
                        or result.get("passed") is not True):
                    raise ValueError(f"Linha {number}: rota {direction} não homologada")
    return sum(map(len, intervals.values()))


if __name__ == "__main__":
    count = verify(ROOT, (ROOT / "app/src/main/assets/fundamental-proofs-v1.tsv").read_text())
    print(f"Provas fixadas verificadas: {count}")
