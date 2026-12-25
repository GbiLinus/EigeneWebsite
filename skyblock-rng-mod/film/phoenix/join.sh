#!/bin/bash
# The film out of its parts out/film_0.mkv …, two dark seconds for the last chord, the music under it.
# The colours are converted with exact rounding: the quick way rounds down, and the black turns slightly green.
set -e
cd "$(dirname "$0")"
mkdir -p page
ls -v out/film_[0-9]*.mkv | sed "s|out/\(.*\)|file '\1'|" > out/list.txt
ffmpeg -loglevel error -y -f concat -safe 0 -i out/list.txt -i music/phoenix.wav -filter_complex "
[0:v]tpad=stop_mode=clone:stop_duration=2.0,scale=in_color_matrix=bt601:out_color_matrix=bt709:in_range=tv:out_range=tv:flags=bicubic+accurate_rnd+full_chroma_int+full_chroma_inp,format=yuv420p[v];
[1:a]afade=t=out:st=31.8:d=0.7[s]" -map "[v]" -map "[s]" -t 32.5 -r 30 -c:v libx264 -preset slow -crf 20 -maxrate 7M -bufsize 10M \
  -profile:v high -pix_fmt yuv420p -color_range tv -color_primaries bt709 -color_trc bt709 -colorspace bt709 -c:a aac -b:a 224k -movflags +faststart page/film.mp4
