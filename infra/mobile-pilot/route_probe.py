"""Actual desktop Valhalla + pinned Andorinha graph smoke test (not Android)."""
import json, sys, math, pathlib
from valhalla import Actor,get_config
config=get_config(tile_extract="",tile_dir=str(pathlib.Path(sys.argv[1]).resolve()))
config["loki"]["use_connectivity"]=False
actor=Actor(config)
for name,a,b,lo,hi in [
 ("Rio-Niteroi",(-22.903,-43.174),(-22.885,-43.105),8,50),
 ("Lorena-Belo Horizonte",(-22.730,-45.122),(-19.924,-43.935),300,650),
 ("Lorena-Pocos de Caldas",(-22.730,-45.122),(-21.788,-46.563),150,400),
]:
 for direction,x,y in [("ida",a,b),("volta",b,a)]:
    request={"locations":[{"lat":x[0],"lon":x[1]},{"lat":y[0],"lon":y[1]}],"costing":"auto","format":"osrm","shape_format":"polyline6","alternates":2}
    result=actor.route(request)
    if isinstance(result,str): result=json.loads(result)
    assert result.get("code")=="Ok" and result["routes"], "missing route"
    r=result["routes"][0]
    assert lo*1000<r["distance"]<hi*1000 and r["duration"]>0 and r["geometry"], (name,r["distance"])
    # Validate waypoints against request (not only route distance).
    for wp,point in zip(result["waypoints"],[x,y],strict=True):
        lon,lat=wp["location"]; delta=math.hypot((lat-point[0])*111.2,(lon-point[1])*111.2*math.cos(math.radians(lat)))
        assert delta<0.5, (name,"wrong snap",delta)
    print(name,direction,round(r["distance"]/1000,2),"km",len(result["routes"]),"alternatives",flush=True)
