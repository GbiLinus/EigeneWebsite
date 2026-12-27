#!/bin/bash
# Shoots the Tarantula film beforehand, for computers that cannot film it themselves, and packs it into
# src/main/resources/assets/rngdropfx/film/tarantula.reel. Takes a quarter of an hour on four processors without a graphics card.
#
#   JAVA_HOME=... PYTHON=... ./bake.sh [folder for the pictures]
#
# FPS, WIDTH, HEIGHT, TAKES (at least so many pictures make one) and ROUGH (the higher, the smaller the file) can be set as well.
set -e
here=$(cd "$(dirname "$0")" && pwd)
java=$here/../../src/client/java/dev/rngdropfx/fx
out=${1:-$here/out}
fps=${FPS:-30} width=${WIDTH:-960} height=${HEIGHT:-540} takes=${TAKES:-16} rough=${ROUGH:-28}
python=${PYTHON:-python3}
bin=${JAVA_HOME:+$JAVA_HOME/bin/}
mkdir -p "$out/classes" "$out/pictures" "$here/../../src/main/resources/assets/rngdropfx/film"

"${bin}javac" -nowarn -encoding UTF-8 -d "$out/classes" "$java"/{BoxList,BoxSmear,PhoenixStory,PhoenixModel,ReelCodec}.java \
	"$java"/Tarantula{Cave,Story,Take,Spider,Hero,Cocoon,Actors}.java "$here"/reel/dev/rngdropfx/fx/*.java

# Four at a time, and each shoots every fourth picture.
for n in 0 1 2 3; do
	(
		mkdir -p "$out/part$n"
		moments=$("$python" -c "print(*[round((i + 0.5) / $fps, 4) for i in range($n, round(19.2 * $fps), 4)])")
		"${bin}java" -Dclean=true -Dshutter=60 -cp "$out/classes" dev.rngdropfx.fx.Reel "$out/part$n/film.bin" "$width" "$height" "$takes" $moments
		"$python" "$here/render.py" "$out/part$n/film.bin" "$out/part$n" "$width" "$height" "$here/hero.png"
		rm "$out/part$n/film.bin"
		for picture in "$out/part$n"/*.png; do
			i=$(basename "$picture" .png)
			mv "$picture" "$out/pictures/$(printf %05d $((10#$i * 4 + n))).png"
		done
	) &
	parts[$n]=$!
done
for part in "${parts[@]}"; do wait "$part"; done

"${bin}java" -Djava.awt.headless=true -cp "$out/classes" dev.rngdropfx.fx.ReelMaker "$out/pictures" \
	"$here/../../src/main/resources/assets/rngdropfx/film/tarantula.reel" "$fps" "$rough" "$("${bin}java" -cp "$out/classes" dev.rngdropfx.fx.Reel cuts)"
