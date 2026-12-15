"""Capture real public documents for the isolated Moreira QA. No synthetic fallback."""
import datetime, hashlib, json, pathlib, sys, urllib.request, urllib.parse

DIRECTORY = "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes"
URLS = {
    "catalog.json": "https://dados.antt.gov.br/dataset/a7e1e12d-f8e8-40cd-bc1f-57973a4a4a6d/resource/d400debd-8058-4971-9625-8b614b08cf9c/download/dados-dos-praas-de-pedgio.json",
    "table.html": DIRECTORY + "/ccr-rio-sp/tarifas-de-pedagio",
    "geo.html": DIRECTORY + "/ccr-rio-sp/localizacao-das-pracas-de-pedagio",
    "notice.html": "https://www.gov.br/antt/pt-br/assuntos/ultimas-noticias-antt/antt-aprova-reajuste-dos-pedagios-da-rio-sp-com-impacto-70-menor-que-a-inflacao",
    "operator.html": "https://rodovias.motiva.com.br/riosp/noticias/2026/agosto/pedagios-da-via-dutra-e-da-rio-santos-terao-novos-valores-a-part/",
    "act.html": "https://anttlegis.antt.gov.br/action/ActionDatalegis.php?acao=abrirTextoAto&cod_menu=9230&cod_modulo=623&link=S&numeroAto=00001053&orgao=SUROD/ANTT/MT&seqAto=000&tipo=DCS&valorAno=2026",
}

class SameOriginRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        old, new = urllib.parse.urlsplit(req.full_url), urllib.parse.urlsplit(newurl)
        if new.scheme != 'https' or (old.hostname, old.port) != (new.hostname, new.port):
            raise ValueError('unexpected redirect origin')
        return super().redirect_request(req, fp, code, msg, headers, newurl)

def main():
    target = pathlib.Path(sys.argv[1])
    target.mkdir(parents=True, exist_ok=True)
    metadata = {"captured_at": datetime.datetime.now(datetime.timezone.utc).isoformat(), "documents": {}}
    failures = []
    for name, url in URLS.items():
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "PontoPedagio/0.0.68 (public-data QA)", "Accept": "application/json" if name.endswith(".json") else "text/html", "Accept-Language": "pt-BR,pt;q=0.9"})
            with urllib.request.build_opener(SameOriginRedirect()).open(req, timeout=20) as response:
                data = response.read(8_000_001)
                content_type = response.headers.get("Content-Type", "")
                final_url = response.geturl()
                if response.status != 200 or not (0 < len(data) <= 8_000_000):
                    raise ValueError("HTTP status/size invalid")
                if urllib.parse.urlsplit(final_url).scheme != "https" or urllib.parse.urlsplit(final_url).hostname != urllib.parse.urlsplit(url).hostname:
                    raise ValueError("unexpected redirect origin")
                if name.endswith(".json"):
                    json.loads(data)
                elif b"<" not in data[:1024]:
                    raise ValueError("not HTML")
                metadata["documents"][name] = {"url": url, "final_url": final_url, "content_type": content_type, "last_modified": response.headers.get("Last-Modified"), "sha256": hashlib.sha256(data).hexdigest(), "bytes": len(data)}
                (target / name).write_bytes(data)
                print(name, content_type, len(data))
        except Exception as exc:
            failures.append(name)
            print(name, type(exc).__name__, str(exc))
    metadata["complete"] = not failures
    metadata["failures"] = failures
    (target / "manifest.json").write_text(json.dumps(metadata, ensure_ascii=False, indent=2), encoding="utf-8")
    return 1 if failures else 0

if __name__ == "__main__":
    raise SystemExit(main())
