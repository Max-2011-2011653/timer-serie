#!/usr/bin/env bash
# Amplifica le clip vocali per l'altoparlante piccolo del Galaxy Watch.
# Uso: ./tools/boost_audio.sh   (richiede ffmpeg)
# Legge audio-originali/*.mp3 e scrive app/src/main/res/raw/*.mp3
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=app/src/main/res/raw
mkdir -p "$OUT"
# 1) taglia i bassi (l'altoparlante dell'orologio non li riproduce e sprecano energia)
# 2) enfatizza 2-4 kHz (intellegibilita' della voce)
# 3) normalizzazione dinamica: porta ogni clip allo stesso livello alto
# 4) limitatore a circa -1 dB per non distorcere
FILTER="pan=mono|c0=0.5*c0+0.5*c1,highpass=f=250,equalizer=f=2800:t=q:w=1.0:g=4,dynaudnorm=f=50:g=5:p=0.95:m=30:s=0,volume=3dB,alimiter=limit=0.89:level=disabled"
for f in audio-originali/*.mp3; do
  n=$(basename "$f")
  ffmpeg -y -loglevel error -i "$f" -af "$FILTER" -ar 44100 -b:a 128k "$OUT/$n"
done
echo "Fatto: $(ls $OUT | wc -l) file in $OUT"
