#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
DATA="${PONTO_DATA:-$HOME/.local/share/ponto-rota}"
mkdir -p "$DATA"
python3 -m venv "$DATA/venv"
"$DATA/venv/bin/python" -m pip install -r "$ROOT/requirements.txt"
export PATH="$DATA/venv/bin:$PATH"
if [[ -n "${PONTO_PBF:-}" ]]; then
  PBF="$PONTO_PBF"
  [[ -f "$PBF" ]] || { echo "Extrato não encontrado: $PBF" >&2; exit 1; }
else
  PBF="$DATA/sudeste-261216.osm.pbf"
  python "$ROOT/download.py" "$PBF"
fi
if [[ -e "$DATA/graph" ]]; then
  echo "O diretório graph já existe. Use outro PONTO_DATA para uma nova versão." >&2
  exit 1
fi
python "$ROOT/build.py" "$PBF" "$DATA/graph" --threads "${PONTO_THREADS:-4}"
echo "Grafo criado em $DATA/graph"
