"""Extract exact-match plaza location evidence from ARTESP's public concession KMZs."""
import argparse
import base64
import collections
import hashlib
import json
import math
from pathlib import Path
import re
import unicodedata
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

METADATA = "https://dadosabertos.artesp.sp.gov.br/api/3/action/package_show?id=malha-rodoviaria"
NS = "{http://www.opengis.net/kml/2.2}"
LOTS = {
    "Autoban": "autoban", "Intervias": "intervias", "Rota das Bandeiras": "rota_das_bandeiras",
    "Renovias": "renovias", "Colinas": "colinas", "Cart": "cart", "ViaRondon": "viarondon",
    "SPVias": "spvias", "Rodovias do Tiete": "rodovias_do_tiete", "Ecovias Imigrantes": "ecovias",
    "Rodoanel": "rodoanel", "SPMar": "spmar", "Tamoios": "tamoios", "Entrevias": "entrevias",
    "ViaPaulista": "viapaulista", "Eixo": "eixo", "Noroeste Paulista": "noroeste",
    "Novo Litoral": "novo_litoral", "Rota Sorocabana": "rota_sorocabana",
    "Raposo Castello": "raposo_castello", "SP Serra": "sp_serra",
    "Ecovias Leste Paulista": "ecovias_leste",
}


def norm(value):
    ascii_text = unicodedata.normalize("NFKD", value or "").encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", "_", ascii_text.lower()).strip("_")


def distance_km(a, b):
    x, y = map(math.radians, (a[0], b[0]))
    dl, dn = y - x, math.radians(b[1] - a[1])
    return 12742 * math.asin(min(1, math.sqrt(math.sin(dl / 2)**2 + math.cos(x) * math.cos(y) * math.sin(dn / 2)**2)))


def road_km(description):
    s = unicodedata.normalize("NFKD", description).encode("ascii", "ignore").decode().upper()
    road = re.search(r"\b(SP|BR|MG|RJ)[ _-]?(\d{3})\b", s)
    km = re.search(r"\bKM[ _:-]*(\d{1,4})(?:\s*\+\s*(\d{1,3})|[,.](\d{1,3}))?", s)
    if not road or not km:
        return None
    fraction = int(km[2]) if km[2] else int(km[3].ljust(3, "0")) if km[3] else 0
    return road[1] + "-" + road[2], int(km[1]) * 1000 + fraction


def extract(path, lot, url):
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    with zipfile.ZipFile(path) as archive:
        raw = archive.read(next(n for n in archive.namelist() if n.lower().endswith(".kml")))
    # One ARTESP file contains an undeclared py: attribute prefix.
    if b"py:pytype=" in raw and b"xmlns:py=" not in raw:
        raw = raw.replace(b"<kml ", b'<kml xmlns:py="urn:python-metadata" ', 1)
    root = ET.fromstring(raw)
    found = []

    def visit(element, folders=()):
        tag = element.tag.removeprefix(NS)
        if tag in ("Folder", "Document"):
            folders += (element.findtext(NS + "name", ""),)
        if tag == "Placemark" and any("pedag" in norm(f) or "portico" in norm(f) for f in folders):
            desc = element.findtext(NS + "description", "")
            if "praca" not in norm(desc) or "portico" in norm(desc.splitlines()[0]):
                return
            location = element.findtext(".//" + NS + "Point/" + NS + "coordinates", "").strip().split(",")
            key = road_km(desc)
            if not key or len(location) < 2:
                return
            lon, lat = map(float, location[:2])
            if -26 < lat < -19 and -54 < lon < -44:
                found.append((key, (round(lat, 7), round(lon, 7)), lot, url, digest,
                              desc.splitlines()[0] + " " + element.findtext(NS + "name", "")))
            return
        for child in element:
            visit(child, folders)
    visit(root)
    return found


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--cache", type=Path, required=True)
    parser.add_argument("--catalog", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--download", action="store_true")
    args = parser.parse_args()
    args.cache.mkdir(parents=True, exist_ok=True)
    meta = args.cache / "artesp-malha.json"
    if args.download:
        meta.write_bytes(urllib.request.urlopen(METADATA, timeout=60).read())
    resources = json.loads(meta.read_text())["result"]["resources"]
    index = collections.defaultdict(list)
    for resource in resources:
        if resource.get("format", "").upper() != "KMZ":
            continue
        lot = resource["name"].removeprefix("KMZ ")
        if lot not in LOTS:
            continue
        path = args.cache / resource["url"].split("/")[-1]
        if args.download and not path.exists():
            path.write_bytes(urllib.request.urlopen(resource["url"], timeout=90).read())
        for key, point, lot, url, digest, label in extract(path, lot, resource["url"]):
            index[key].append((point, lot, url, digest, label))
    matches = []
    for line in args.catalog.read_text().splitlines():
        try:
            row = [base64.b64decode(s, validate=True).decode() for s in line.split("\t")]
        except (ValueError, UnicodeError):
            continue
        if len(row) < 19 or row[4] != "SP" or row[11] != "Praça física" or row[12] not in ("Ativa", "Ativo", "ACTIVE"):
            continue
        if any(x in norm(row[1]) for x in ("portico", "bloqueio", "validador")):
            continue
        municipality = norm(row[5])
        candidates = []
        for point, lot, url, digest, label in index[(row[3], int(row[6]))]:
            label_norm = norm(label)
            if LOTS[lot] not in norm(row[2]) or not municipality or ("_" + municipality + "_") not in ("_" + label_norm + "_"):
                continue
            if "bloqueio" in label_norm or "portico" in label_norm:
                continue
            if row[7] and row[8] and distance_km((float(row[7]), float(row[8])), point) > 3:
                continue
            candidates.append((point, lot, url, digest))
        if not candidates or any(distance_km(a[0], b[0]) > .25 for a in candidates for b in candidates):
            continue
        point, lot, url, digest = sorted(candidates)[0]
        matches.append((row[0], row[1], row[2], row[3], row[4], row[6], str(point[0]), str(point[1]), url, digest))
    args.output.write_text("id\tnome\tconcessao\trodovia\tuf\tmetros\tlatitude\tlongitude\turl\tsha256\n" +
                           "".join("\t".join(row) + "\n" for row in sorted(matches)), encoding="utf-8")
    print(f"{len(matches)} evidências conciliadas em {args.output}")


if __name__ == "__main__":
    main()
