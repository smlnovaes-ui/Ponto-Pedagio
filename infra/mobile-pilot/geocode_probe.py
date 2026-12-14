"""GeocodeBR official Python oracle using public civic street examples.
No personal data; no address is sent to remote geocoding services.
"""
import polars as pl
from geocodebr import definir_campos,geocode
addresses=pl.DataFrame({
 "logradouro":["RUA PRESIDENTE VARGAS","AVENIDA PAULISTA","RUA INEXISTENTE QA ZZZZZ"],
 "numero":[123,1000,999999],
 "cep":["20080-901","01310-100",None],
 "localidade":["Centro","Bela Vista",None],
 "municipio":["RIO DE JANEIRO","SAO PAULO","SAO PAULO"],
 "estado":["RJ","SP","SP"]})
fields=definir_campos(**{x:x for x in addresses.columns})
result=geocode(enderecos=addresses,campos_endereco=fields,resultado_completo=True,resolver_empates=False,verboso=False)
rows=result.to_pandas().to_dict("records")
assert len(rows)==3
for row in rows:
 print({k:row.get(k) for k in ("logradouro","precisao","tipo_resultado","lat","lon","empate","desvio_metros")})
# Street/address granularity only; city/CEP centroids cannot silently pass.
assert all(r.get("precisao") in ("numero","numero_aproximado","logradouro") and -34<float(r["lat"])<6 and -74<float(r["lon"])<-28 for r in rows[:2])
assert rows[2].get("precisao") in (None,"municipio","localidade","cep") or str(rows[2].get("precisao"))=="nan", "false positive to investigate"
