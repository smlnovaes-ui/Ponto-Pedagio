"""Download and verify the pinned Southeast OSM extract."""
import argparse
import hashlib
import urllib.request
from pathlib import Path

URL = "https://download.geofabrik.de/south-america/brazil/sudeste-261216.osm.pbf"
SHA256 = "64ef8e087cf26e3ff459867ee5e84fd661ac51eb4ad3189ef5b1f381030037cc"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    if args.output.exists() and digest(args.output) == SHA256:
        print("Extrato existente verificado.")
        return
    temp = args.output.with_suffix(args.output.suffix + ".partial")
    try:
        with urllib.request.urlopen(URL, timeout=120) as source, temp.open("wb") as dest:
            while chunk := source.read(1024 * 1024):
                dest.write(chunk)
        if digest(temp) != SHA256:
            raise ValueError("SHA-256 do extrato divergente")
        temp.replace(args.output)
    finally:
        temp.unlink(missing_ok=True)
    print("Extrato verificado:", args.output)


if __name__ == "__main__":
    main()
