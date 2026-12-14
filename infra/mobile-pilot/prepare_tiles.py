"""Download a pinned public Andorinha generation into disposable CI storage.
Never accept arbitrary URLs or archive entries outside a fresh destination.
"""
import argparse, hashlib, json, pathlib, re, subprocess, tarfile, tempfile
from urllib.request import urlopen, Request
ROOT = pathlib.Path(__file__).resolve().parent
LOCK = ROOT / "andorinha-lock.json"

def plan(lock, states):
    build = lock["build_id"]
    if not re.fullmatch(r"\d{4}-\d{2}-\d{2}-[a-f0-9]{8}", build):
        raise ValueError("invalid generation")
    if (lock["engine"], lock["mobile"]) != ("3.9.1", "0.6.4"):
        raise ValueError("incompatible engine")
    expected = f"https://github.com/murkiriel/andorinha/releases/download/{build}/"
    if lock["release_url"] != expected: raise ValueError("unexpected origin")
    result=[]
    for key in ["base", *sorted(set(states))]:
        item=lock["base"] if key=="base" else lock["states"][key]
        if item["file"] != f"andorinha-{key}.tar.zst" or not re.fullmatch("[a-f0-9]{64}",item["sha256"]): raise ValueError("invalid file")
        if not 0<item["bytes"]<500_000_000 or not 0<item["bytes_tiles"]<2_000_000_000: raise ValueError("invalid size")
        result.append(item)
    return result

def download(url, path, item):
    digest=hashlib.sha256(); n=0
    with urlopen(Request(url,headers={"User-Agent":"PontoPedagio-map-pilot"}),timeout=60) as r, path.open("xb") as w:
        if not r.url.startswith("https://"): raise ValueError("insecure redirect")
        while chunk:=r.read(1024*1024):
            n+=len(chunk)
            if n>item["bytes"]: raise ValueError("size exceeded")
            digest.update(chunk); w.write(chunk)
    if n!=item["bytes"] or digest.hexdigest()!=item["sha256"]: raise ValueError("checksum mismatch")

def unpack(archive, dest, max_bytes):
    # Stream zstd -> tar; refuse traversal, symbolic/hard links, special entries and large data.
    total=0; count=0
    p=subprocess.Popen(["zstd","-dc",str(archive)],stdout=subprocess.PIPE)
    try:
        with tarfile.open(fileobj=p.stdout,mode="r|") as tar:
            for entry in tar:
                rel=pathlib.PurePosixPath(entry.name)
                if rel.is_absolute() or ".." in rel.parts or "\\" in entry.name: raise ValueError("unsafe archive")
                if entry.isdir(): continue
                if not entry.isfile(): raise ValueError("unsupported archive member")
                total+=entry.size; count+=1
                if total>max_bytes+2_000_000 or count>100_000 or entry.size>64_000_000: raise ValueError("extraction limit")
                # Only graph tiles and known public attribution files. Unexpected layouts fail.
                if not re.fullmatch(r"[012](?:/\d{3})+\.gph",str(rel)):
                    if rel.name in ("LICENCA-DADOS.txt","LICENSE","README.md"): continue
                    raise ValueError("unexpected tile: "+str(rel))
                target=dest/rel; target.parent.mkdir(parents=True,exist_ok=True)
                data=tar.extractfile(entry).read(entry.size+1)
                if len(data)!=entry.size: raise ValueError("truncated archive")
                if target.exists():
                    if target.read_bytes()!=data: raise ValueError("conflicting tile")
                else: target.write_bytes(data)
        tail=p.stdout.read(10241)
        if len(tail)>10240 or any(tail): raise ValueError("unexpected trailing data")
        if p.wait()!=0: raise ValueError("zstd failed")
    finally:
        p.stdout.close()
        if p.poll() is None: p.kill(); p.wait()
    if not count: raise ValueError("empty archive")

def main():
    parser=argparse.ArgumentParser(); parser.add_argument("dest",type=pathlib.Path); parser.add_argument("states",nargs="+")
    args=parser.parse_args(); lock=json.loads(LOCK.read_text()); packages=plan(lock,args.states)
    args.dest.mkdir(parents=True,exist_ok=False)
    with tempfile.TemporaryDirectory() as tmp:
        for item in packages:
            p=pathlib.Path(tmp)/item["file"]
            download(lock["release_url"]+item["file"],p,item)
            unpack(p,args.dest,item["bytes_tiles"]); p.unlink()
            print("verified",item["file"],flush=True)
    print(lock["attribution"],lock["build_id"])
if __name__=="__main__": main()
