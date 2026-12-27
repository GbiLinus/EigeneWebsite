# Der Tarantula-Film „Kokon“

In einer dunklen Höhle gehen rote Augen auf. Die Tarantula Broodfather seilt sich ab, der Spieler springt ihr entgegen, ein Hieb, sie rollt sich ein und stürzt. An einem zweiten Faden hängt ein Kokon, in dem etwas leuchtet. Er strampelt, seine Bänder reißen eins nach dem anderen, und aus dem letzten platzt der Drop.

Der Film ist echtes 3D: Höhle, Spinne, Kokon und Spieler bestehen aus Kästen, rund 4.200 in der Höhle und bis zu 1.700, die sich bewegen. Die Mod filmt ihn live. Was wann zu sehen ist, steht nur an einer Stelle, nämlich in den Klassen der Mod. Dieser Ordner enthält, was man braucht, um den Film auch ohne das Spiel anzusehen, dazu seinen Ton und seine Materialien.

| Klasse der Mod | Aufgabe |
| --- | --- |
| `TarantulaStory` | Der ganze Film als Funktion der Zeit: Kamera, Spieler, Spinne, Kokon, Licht |
| `TarantulaCave`, `TarantulaSpider`, `TarantulaHero`, `TarantulaCocoon`, `TarantulaActors` | Die Kästen |
| `TarantulaTake` | Die Zahlen für die Shader |
| `TarantulaStudio` | Filmt das alles auf der Grafikkarte, mit den Shadern `tarantula_*` |
| `BoxSmear` | Verwischt, was vorbeirast, ohne dafür mehr Bilder zu brauchen |
| `TarantulaAnimation` | Ablauf, Ton, Titel und Drop |
| `FilmReel`, `ReelCodec` | Der vorab gedrehte Film für Rechner, auf denen die Shader nicht laufen oder die zu langsam sind |

| Datei | Aufgabe |
| --- | --- |
| `textures.py` | Malt die 16 Materialien, `textures/film/tarantula.png` |
| `skin.py` | Malt `hero.png`: den Jäger, der in allen Bildern ohne Spieler zu sehen ist. Im Spiel trägt die Figur den Skin des Spielers |
| `reel/` | `Reel` schreibt auf, was die Mod der Grafikkarte geben würde, `Look` dasselbe für einzelne Modelle, `ReelMaker` packt fertige Bilder zu einem Film |
| `render.py` | Filmt, was `Reel` aufgeschrieben hat, mit den Shadern der Mod (moderngl) |
| `bake.sh` | Dreht den Film für `FilmReel` und packt ihn: `film/tarantula.reel` |
| `music/cues.py` | Die Zeiten, nach denen sich der Ton richtet, dieselben wie in `TarantulaStory` |
| `music/noises.py` | Höhle, Spinne, Hieb und Kokon, zusammengesetzt aus den Aufnahmen in [`music/recordings/`](music/recordings/README.md) |
| `music/music.py` | Die Musik, ein eigenes Stück: es-Moll, solange die Spinne lebt, Ges-Dur, wenn der Kokon platzt |
| `music/mix.py` | Mischt beides ab, `sounds/tarantula_film.ogg` |

Von alldem landen nur die drei fertigen Dateien in der Jar: Materialien, Ton und der gepackte Film.

## Ausführen

Nötig sind ein JDK (dieselbe Version wie für die Mod) und Python mit numpy, scipy, pillow und moderngl, für den Ton dazu soundfile, mido, FluidSynth und ffmpeg.

```sh
cd film/tarantula
python textures.py
python skin.py

cd music
python noises.py && python music.py && python mix.py      # zusammen etwa zehn Minuten
cd ..

JAVA_HOME=… PYTHON=python ./bake.sh                        # eine Viertelstunde ohne Grafikkarte
```

Einzelne Momente ansehen, hier den Hieb und den platzenden Kokon:

```sh
javac -d out/classes ../../src/client/java/dev/rngdropfx/fx/{BoxList,BoxSmear,PhoenixStory,PhoenixModel,ReelCodec}.java \
      ../../src/client/java/dev/rngdropfx/fx/Tarantula{Cave,Story,Take,Spider,Hero,Cocoon,Actors}.java reel/dev/rngdropfx/fx/*.java
java -cp out/classes dev.rngdropfx.fx.Reel out/momente.bin 1280 720 4 7.3 13.4
python render.py out/momente.bin out 1280 720 hero.png     # out/00000.png, out/00001.png
```

`-Dname=0xAA00AA` und `-Drare=0.8` geben dem Licht im Kokon die Farbe und die Helligkeit eines anderen Drops. Jedes Bild ist das Mittel aus mehreren, die über die Belichtungszeit verteilt sind; die Zahl nach der Größe (hier 4) sagt, aus wie vielen mindestens. Wo etwas vorbeirast, nimmt `Reel` von selbst mehr, sonst sähe ein schnelles Bein aus wie ein Kamm.

Im Spiel ist dafür keine Zeit, dort sind es höchstens vier Bilder. Stattdessen verteilt `BoxSmear` jeden schnellen Kasten als mehrere Kopien über seinen Weg. Jeder Bildpunkt zeigt nur eine davon, seine Nachbarn andere, und am Ende glättet `tarantula_smooth.fsh` das Muster. Das kostet höchstens ein paar tausend Kästen und kein weiteres Bild, und das Ergebnis lässt sich kaum von einem mit 72 Bildern unterscheiden. `-Dlive=true` macht es genauso, so sieht man ohne das Spiel, was die Mod zeigt.

## Der gepackte Film

Als einzelne JPEG-Bilder mit 960 × 540 Punkten wäre der Film über 20 MB groß, und Minecraft bringt keinen Videodecoder mit. `ReelCodec` ist deshalb ein eigener kleiner: Quadrate zu 16 × 16 Punkten, die aus dem Bild davor übernommen und um Viertelpunkte verschoben werden, eine ganzzahlige Kosinustransformation für den Rest und ein arithmetischer Coder, der dazulernt. Er bleibt damit knapp hinter dem Baseline-Profil von x264 und braucht etwa 10 ms Rechenzeit pro Bild mit 960 × 540 Punkten. `ReelMaker` prüft nach jedem Bild, dass beim Auspacken genau dasselbe herauskommt, und `TarantulaFilmTest` packt den ausgelieferten Film noch einmal ganz aus.

Nach jedem Schnitt, spätestens aber nach 3,6 Sekunden, beginnt der Film neu. Wer mittendrin einsteigt, wartet also nicht lange.

## Quellen

Die Aufnahmen stammen von freesound.org und sind gemeinfrei (CC0); Urheber und Fundstellen stehen in [`music/recordings/`](music/recordings/README.md). Das Orchester spielen dieselben freien Klangbanken wie beim [Phönix-Film](../phoenix/README.md#quellen), und auch Mischpult und Spielanweisungen kommen von dort (`../phoenix/music`). Modelle, Höhle, Materialien und der Jäger sind für diesen Film gebaut.
