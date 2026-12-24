#!/usr/bin/env bash
set -eu
for i in {1..8}; do
  if (( i <= 3 )); then cat "$i.txt"
  else node -e "console.log(require('./extra.json')[$i-4][2])"
  fi | espeak-ng -v bg -s 143 --stdin --stdout | ffmpeg -y -i - -b:a 64k "public/$i.mp3"
done
