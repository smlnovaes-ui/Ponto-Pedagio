"""Join audited prices by exact inventory ID without changing plaza geometry."""
import argparse
import base64
from datetime import date, datetime, timezone
from decimal import Decimal
from pathlib import Path


def decode(line):
    return [base64.b64decode(f, validate=True).decode() for f in line.split("\t")]


def encode(fields):
    return "\t".join(base64.b64encode(f.encode()).decode() for f in fields)


def apply(snapshot, overlay):
    header, collected, *lines = snapshot.splitlines()
    formats = {
        "PONTO_PEDAGIO_CATALOGO_V1": (17, 11),
        "PONTO_PEDAGIO_CATALOGO_V2": (19, 13),
    }
    if header not in formats:
        raise ValueError("Versão do catálogo não reconhecida")
    expected_fields, tariff_index = formats[header]
    rows = [decode(line) for line in lines if line]
    for line in overlay.splitlines():
        if not line or line.startswith("#"):
            continue
        key, name, amount, since, evidence, source = line.split("\t")
        matches = [r for r in rows if r[0] == key]
        if len(matches) != 1 or matches[0][1] != name or len(matches[0]) != expected_fields:
            raise ValueError(f"Identidade do inventário mudou: {key}")
        if not source.startswith("https://anttlegis.antt.gov.br/"):
            raise ValueError(f"Fonte oficial não autorizada: {key}")
        r = matches[0]
        values = dict(pair.split("=") for pair in amount.split(","))
        if not values or any(not k.isdigit() or not Decimal(v).is_finite() or Decimal(v) <= 0 for k, v in values.items()):
            raise ValueError(f"Categoria ou valor inválido: {key}")
        stamped = datetime.fromisoformat(evidence.replace("Z", "+00:00"))
        if stamped.utcoffset() != timezone.utc.utcoffset(stamped) or date.fromisoformat(since) > stamped.date():
            raise ValueError(f"Vigência ou data de coleta inválida: {key}")
        prices = ",".join(f"categoria_{k}={v}" for k, v in values.items())
        evidence_fields = [prices, since, "", "OFFICIAL_ANTT", source, evidence]
        if r[tariff_index] and r[tariff_index:] != evidence_fields:
            raise ValueError(f"Tarifa existente não pode ser sobrescrita pelo complemento: {key}")
        r[tariff_index:] = evidence_fields
    return "\n".join([header, collected, *(encode(row) for row in rows)]) + "\n"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("snapshot", type=Path)
    parser.add_argument("overlay", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    updated = apply(args.snapshot.read_text(), args.overlay.read_text())
    args.output.write_text(updated)
