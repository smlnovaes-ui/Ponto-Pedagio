#!/usr/bin/env python3
"""Private ephemeral map integration. Public landmarks, never customer addresses."""
import math
from urllib.parse import urlencode
from probe import get
def check():
    route=get("http://127.0.0.1:5000/route/v1/driving/-43.174,-22.903;-43.105,-22.885?steps=true&overview=full&geometries=geojson&alternatives=true")
    assert route.get("code")=="Ok" and route.get("routes"), "sem rota"
    r=route["routes"][0]
    assert math.isfinite(r["distance"]) and 8000<r["distance"]<50000, "distância incompatível"
    assert r["duration"]>0 and len(r["geometry"]["coordinates"])>10, "geometria inválida"
    for name in ("Rio de Janeiro","Niterói"):
        geo=get("http://127.0.0.1:8080/search?"+urlencode({"format":"jsonv2","addressdetails":1,"countrycodes":"br","limit":5,"city":name}))
        assert any(x.get("address",{}).get("country_code")=="br" and -23.02<float(x["lat"])<-22.75 and -43.35<float(x["lon"])<-43 for x in geo), "sem geocodificação local: "+name
    print("OSRM e Nominatim locais responderam; distância em metros:",round(r["distance"]))
if __name__=="__main__": check()
