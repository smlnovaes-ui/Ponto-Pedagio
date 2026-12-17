"""Local Google Routes prototype. The key stays on the computer."""
import getpass
import json
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

URL = "https://routes.googleapis.com/directions/v2:computeRoutes"
MASK = "routes.distanceMeters,routes.duration,routes.travelAdvisory.tollInfo"


def compute(origin, destination, key):
    payload = {
        "origin": {"address": origin}, "destination": {"address": destination},
        "travelMode": "DRIVE", "extraComputations": ["TOLLS"],
    }
    # No toll pass specified. Google attempts to return the cash price.
    request = Request(URL, data=json.dumps(payload).encode(), method="POST", headers={
        "Content-Type": "application/json", "X-Goog-Api-Key": key,
        "X-Goog-FieldMask": MASK,
    })
    with urlopen(request, timeout=25) as response:
        data = json.loads(response.read(1_000_001))
    routes = data.get("routes", [])
    if not routes:
        raise ValueError("Google não retornou rota.")
    route = routes[0]
    toll = route.get("travelAdvisory", {}).get("tollInfo")
    prices = []
    for item in (toll or {}).get("estimatedPrice", []):
        prices.append({"currency": item.get("currencyCode", ""),
                       "units": str(item.get("units", "0")),
                       "nanos": int(item.get("nanos", 0))})
    return {"distanceMeters": route.get("distanceMeters"),
            "duration": route.get("duration"),
            "tollStatus": "estimated" if prices else ("unknown" if toll is not None else "not_reported"),
            "prices": prices}


class Handler(BaseHTTPRequestHandler):
    server_version = "PontoRotaLocal/1"

    def log_message(self, *args):
        pass  # Addresses and credentials must not appear in access logs.

    def reply(self, code, data):
        body = json.dumps(data, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self):
        if self.path != "/round-trip":
            self.reply(404, {"error": "Endpoint desconhecido."})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 4096:
                raise ValueError()
            body = json.loads(self.rfile.read(length))
            origin, destination = (body[name].strip() for name in ("origin", "destination"))
            if not all(2 <= len(s) <= 250 for s in (origin, destination)):
                raise ValueError()
        except (ValueError, TypeError, KeyError, AttributeError):
            self.reply(400, {"error": "Informe origem e destino válidos."})
            return
        try:
            outbound = compute(origin, destination, self.server.api_key)
            inbound = compute(destination, origin, self.server.api_key)
            self.reply(200, {"outbound": outbound, "inbound": inbound})
        except HTTPError as exc:
            self.reply(502, {"error": f"Google recusou a consulta (HTTP {exc.code}). Confira a chave e a disponibilidade de TOLLS."})
        except (URLError, TimeoutError, OSError, ValueError, TypeError, KeyError):
            self.reply(502, {"error": "Consulta ao Google indisponível. Nenhum valor foi confirmado."})


def main():
    key = os.environ.get("GOOGLE_MAPS_API_KEY") or getpass.getpass("Nova chave Google Maps (entrada oculta): ")
    if not key.strip():
        raise SystemExit("Chave não informada.")
    server = ThreadingHTTPServer(("127.0.0.1", 8766), Handler)
    server.api_key = key.strip()
    print("Servidor local em 127.0.0.1:8766. Ctrl+C para encerrar.", flush=True)
    try:
        server.serve_forever()
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
