"""Private local Valhalla adapter for the Ponto Rota OSRM/Nominatim contracts."""
import argparse
import json
import math
import re
import sqlite3
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
from urllib.parse import parse_qs, unquote, urlsplit

from build import norm, STATES

def decode_shape(s):
    out, i, lat, lon = [], 0, 0, 0
    while i < len(s):
        vals = []
        for _ in range(2):
            value = shift = 0
            while True:
                if i >= len(s) or shift > 35:
                    raise ValueError("shape inválido")
                b = ord(s[i]) - 63
                i += 1
                value |= (b & 31) << shift
                shift += 5
                if b < 32:
                    break
            vals.append(~(value >> 1) if value & 1 else value >> 1)
        lat += vals[0]
        lon += vals[1]
        out.append((lat, lon))
    return out

def encode_shape(points):
    result, last = [], (0, 0)
    for p in points:
        for delta in (p[0]-last[0], p[1]-last[1]):
            v = ~(delta << 1) if delta < 0 else delta << 1
            while v >= 32:
                result.append(chr((32 | (v & 31)) + 63))
                v >>= 5
            result.append(chr(v + 63))
        last = p
    return "".join(result)

def osrm_trip(trip):
    legs, all_points = [], []
    for leg in trip["legs"]:
        points = decode_shape(leg["shape"])
        all_points.extend(points if not all_points else points[1:])
        steps = []
        for m in leg.get("maneuvers", []):
            begin, end = m["begin_shape_index"], m["end_shape_index"]
            segment = points[begin:end+1]
            if len(segment) < 2 or m.get("time", 0) <= 0:
                continue
            names = m.get("street_names", []) or m.get("begin_street_names", [])
            # Preserve explicit OSM road references in the text for the Android matcher.
            name = "; ".join(str(n) for n in names)
            steps.append({"geometry": encode_shape(segment), "duration": m["time"],
                          "distance": m.get("length", 0)*1000, "name": name, "ref": name})
        legs.append({"steps": steps})
    summary = trip["summary"]
    return {"geometry": encode_shape(all_points), "distance": summary["length"]*1000,
            "duration": summary["time"], "legs": legs}

class Server(HTTPServer):
    def __init__(self, address, directory):
        from valhalla import Actor
        self.directory = directory
        self.actor = Actor(str(directory / "valhalla.json"))
        super().__init__(address, Handler)

class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass  # Addresses and coordinates stay out of access logs.

    def respond(self, status, value):
        data = json.dumps(value, ensure_ascii=False, separators=(",", ":")).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        try:
            url = urlsplit(self.path)
            if url.path == "/health":
                return self.respond(200, {"status": "ok", "engine": "valhalla-local"})
            if url.path == "/search":
                return self.respond(200, self.search(parse_qs(url.query)))
            match = re.fullmatch(r"/route/v1/driving/([^/]+)", unquote(url.path))
            if match:
                coords = match[1].split(";")
                if len(coords) != 2:
                    raise ValueError("dois pontos necessários")
                locations = []
                for c in coords:
                    lon, lat = map(float, c.split(","))
                    if not (-75 < lon < -27 and -35 < lat < 7):
                        raise ValueError("coordenada fora do Brasil")
                    locations.append({"lat": lat, "lon": lon})
                result = self.server.actor.route({"locations": locations, "costing": "auto",
                    "units": "kilometers", "shape_format": "polyline6", "alternates": 2})
                routes = [osrm_trip(result["trip"])]
                routes.extend(osrm_trip(x["trip"]) for x in result.get("alternates", []))
                return self.respond(200, {"code": "Ok", "routes": routes})
            self.respond(404, {"error": "endpoint desconhecido"})
        except Exception:
            self.respond(422, {"code": "NoRoute", "error": "Consulta indisponível ou fora da cobertura local"})

    def search(self, query):
        city = query.get("city", [""])[0]
        state = query.get("state", [""])[0]
        street = query.get("street", [""])[0]
        uf = next((k for k, v in STATES.items() if norm(state) in (norm(k), norm(v))), "")
        if not city or not uf or max(len(city), len(street)) > 200:
            return []
        m = re.fullmatch(r"(.+?)\s+(\d+[A-Za-z]?)", street) if street else None
        street_key, number_key = (norm(m[1]), norm(m[2])) if m else (norm(street), "")
        with sqlite3.connect(f"file:{self.server.directory / 'places.sqlite'}?mode=ro", uri=True) as db:
            rows = db.execute("SELECT lat,lon,city,street,number,kind FROM places WHERE city_key=? AND uf=? AND street_key=? AND number_key=? LIMIT 6",
                              (norm(city), uf, street_key, number_key)).fetchall()
        result = []
        for lat, lon, name, road, number, kind in rows[:5]:
            address = {"country_code": "br", "ISO3166-2-lvl4": "BR-"+uf, "city": name}
            if kind in ("address", "street"):
                address["road"] = road
                if number:
                    address["house_number"] = number
            result.append({"lat": str(lat), "lon": str(lon), "address": address,
                           "licence": "© OpenStreetMap contributors, ODbL"})
        return result

def main():
    p = argparse.ArgumentParser()
    p.add_argument("directory", type=Path)
    p.add_argument("--port", type=int, default=8765)
    args = p.parse_args()
    server = Server(("127.0.0.1", args.port), args.directory.resolve())
    print(f"Ponto Rota local em 127.0.0.1:{args.port}", flush=True)
    server.serve_forever()

if __name__ == "__main__":
    main()
