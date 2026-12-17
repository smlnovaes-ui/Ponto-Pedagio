"""Generate city-to-city snapshots from the private Valhalla graph."""
import argparse
import json
from datetime import datetime, timezone
from pathlib import Path
import sqlite3
from valhalla import Actor
from build import norm
from server import osrm_trip

PAIRS = [("Lorena", "SP", "Santos", "SP"),
         ("Lorena", "SP", "Belo Horizonte", "MG"),
         ("Lorena", "SP", "São Paulo", "SP"),
         ("Lorena", "SP", "Poços de Caldas", "MG"),
         ("Lorena", "SP", "Juiz de Fora", "MG"),
         ("Lorena", "SP", "Vitória", "ES")]

def main():
    p = argparse.ArgumentParser()
    p.add_argument("graph", type=Path)
    p.add_argument("output", type=Path)
    args = p.parse_args()
    actor = Actor(str((args.graph / "valhalla.json").resolve()))
    args.output.mkdir(parents=True, exist_ok=True)
    rows, failures = [], []
    with sqlite3.connect(args.graph / "places.sqlite") as db:
        def point(city, uf):
            matches = db.execute("SELECT DISTINCT lat,lon FROM places WHERE city_key=? AND uf=? AND kind='city'",
                                 (norm(city), uf)).fetchall()
            if len(matches) != 1:
                raise ValueError(f"Referência de cidade ambígua ou ausente: {city}/{uf}")
            return {"lat": matches[0][0], "lon": matches[0][1]}
        for ca, ua, cb, ub in PAIRS:
            for a, u, b, v in [(ca, ua, cb, ub), (cb, ub, ca, ua)]:
                try:
                    x, y = point(a, u), point(b, v)
                    result = actor.route({"locations": [x, y], "costing": "auto", "units": "kilometers",
                                          "shape_format": "polyline6"})
                    trip = osrm_trip(result["trip"])
                    body = json.dumps({"code": "Ok", "routes": [trip]}, ensure_ascii=False, separators=(",", ":"))
                    if len(body.encode()) > 4_000_000:
                        raise ValueError("Rota excede limite do aplicativo")
                    filename = f"leg-{len(rows):02d}.json"
                    (args.output / filename).write_text(body)
                    rows.append("\t".join(map(str, [f"{a}/{u}", f"{b}/{v}", x["lat"], x["lon"],
                                                    y["lat"], y["lon"], filename])))
                    print(a, b, round(trip["distance"]/1000, 1), "km", len(body), "bytes", flush=True)
                except Exception as exc:
                    failures.append(f"{a}/{u} -> {b}/{v}: {exc}")
    stamp = datetime.now(timezone.utc).isoformat()
    (args.output / "index.tsv").write_text("# OSM/ODbL; Valhalla; geração "+stamp+"\n"+"\n".join(rows)+"\n")
    for failure in failures:
        print("PENDENTE", failure)
    if failures:
        raise SystemExit(1)

if __name__ == "__main__":
    main()
