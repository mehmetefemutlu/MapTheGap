#!/usr/bin/env bash
# MapTheGap PC arayüzü: ./pc/baslat.sh
cd "$(dirname "${BASH_SOURCE[0]}")/.."
PY=python3; [[ -x .venv/bin/python ]] && PY=.venv/bin/python
exec "$PY" pc/server.py "$@"
