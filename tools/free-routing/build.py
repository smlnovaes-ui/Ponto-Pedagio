"""Build a private Valhalla graph and an offline place index from an OSM extract."""
import argparse
import json
import re
import sqlite3
import subprocess
import unicodedata
import urllib.request
from pathlib import Path

import osmium
from valhalla.config import get_config

IBGE = "https://servicodados.ibge.gov.br/api/v1/localidades/municipios"
STATES = {"SP": "São Paulo", "RJ": "Rio de Janeiro", "MG": "Minas Gerais", "ES": "Espírito Santo",
          "PR": "Paraná", "SC": "Santa Catarina", "RS": "Rio Grande do Sul", "GO": "Goiás",
          "BA": "Bahia", "MS": "Mato Grosso do Sul", "MT": "Mato Grosso", "DF": "Distrito Federal",
          "TO": "Tocantins"}

def norm(value):
    return " ".join("".join(c for c in unicodedata.normalize("NFD", value or "")
                            if not unicodedata.combining(c)).lower().split())

def get_municipalities(path):
    if not path.exists():
        with urllib.request.urlopen(IBGE, timeout=60) as response:
            path.write_bytes(response.read())
    data = json.loads(path.read_text())
    by_name = {}
    for item in data:
        region = item.get("regiao-imediata", {}).get("regiao-intermediaria", {}).get("UF")
        if not region:
            region = item.get("microrregiao", {}).get("mesorregiao", {}).get("UF")
        if region:
            by_name.setdefault(norm(item["nome"]), []).append((item["nome"], region["sigla"]))
    return by_name

class Places(osmium.SimpleHandler):
    def __init__(self, db, municipalities):
        super().__init__()
        self.db = db
        self.municipalities = municipalities
        self.batch = []

    def add(self, city, uf, street, number, lat, lon, label):
        self.batch.append((norm(city), uf, norm(street), norm(number), lat, lon, city, street, number, label))
        if len(self.batch) >= 10000:
            self.flush()

    def flush(self):
        self.db.executemany("INSERT OR IGNORE INTO places VALUES (?,?,?,?,?,?,?,?,?,?)", self.batch)
        self.batch.clear()

    def visit(self, tags, lat, lon):
        if not (-35 < lat < 7 and -75 < lon < -27):
            return
        city, state = tags.get("addr:city", ""), tags.get("addr:state", "")
        uf = next((k for k, v in STATES.items() if norm(state) in (norm(k), norm(v))), "")
        if city and uf and tags.get("addr:street"):
            self.add(city, uf, tags["addr:street"], tags.get("addr:housenumber", ""), lat, lon, "address")
        if tags.get("place") in ("city", "town", "village") and tags.get("name"):
            matches = self.municipalities.get(norm(tags["name"]), [])
            if len(matches) == 1:
                name, uf = matches[0]
                self.add(name, uf, "", "", lat, lon, "city")

    def node(self, n):
        if n.location.valid() and (n.tags.get("place") or n.tags.get("addr:street")):
            self.visit(n.tags, n.location.lat, n.location.lon)

def main():
    p = argparse.ArgumentParser()
    p.add_argument("pbf", type=Path)
    p.add_argument("output", type=Path)
    p.add_argument("--threads", type=int, default=4)
    p.add_argument("--index-only", action="store_true")
    args = p.parse_args()
    out = args.output.resolve()
    out.mkdir(parents=True, exist_ok=True)
    tiles = out / "tiles"
    tiles.mkdir(exist_ok=True)
    config = get_config(tile_extract="", tile_dir=tiles)
    config["mjolnir"]["admin"] = ""
    config["mjolnir"]["concurrency"] = max(1, args.threads)
    config["logging"]["type"] = "std_out"
    (out / "valhalla.json").write_text(json.dumps(config))
    db_path = out / "places.sqlite"
    temp = out / "places.building.sqlite"
    temp.unlink(missing_ok=True)
    db = sqlite3.connect(temp)
    db.execute("CREATE TABLE places(city_key TEXT, uf TEXT, street_key TEXT, number_key TEXT, lat REAL, lon REAL, city TEXT, street TEXT, number TEXT, kind TEXT, UNIQUE(city_key,uf,street_key,number_key,lat,lon))")
    handler = Places(db, get_municipalities(out / "municipios.json"))
    nodes = osmium.FileProcessor(str(args.pbf), osmium.osm.NODE).with_filter(
        osmium.filter.KeyFilter("place", "addr:street"))
    for node in nodes:
        if node.location.valid():
            handler.visit(node.tags, node.location.lat, node.location.lon)
    handler.flush()
    db.execute("""INSERT OR IGNORE INTO places
        SELECT city_key,uf,street_key,'',avg(lat),avg(lon),city,street,'','street'
        FROM places WHERE kind='address' AND street_key<>'' GROUP BY city_key,uf,street_key""")
    db.execute("CREATE INDEX lookup ON places(city_key,uf,street_key,number_key)")
    db.commit()
    print("Locais indexados", db.execute("SELECT kind,count(*) FROM places GROUP BY kind").fetchall(), flush=True)
    db.close()
    temp.replace(db_path)
    if not args.index_only:
        subprocess.run(["valhalla_build_tiles", "-c", str(out / "valhalla.json"), "-j", str(max(1,args.threads)), str(args.pbf.resolve())], check=True)

if __name__ == "__main__":
    main()
