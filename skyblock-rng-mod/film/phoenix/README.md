# Der neue Phönix-Film: Entwurf und Konzept

Hier entsteht der nächste Phönix-Film, bevor er in die Mod kommt: ein Phönix aus Blöcken nach dem Vorbild von 4.3, ein Flug durchs Schwarz, eine Singularität, die seine Spur frisst, eine Explosion und die Wiedergeburt Block für Block. Der Entwurf ist echtes 3D und nutzt die Shader der Mod. Was er zeigt, lässt sich also ins Spiel übertragen.

Nichts aus diesem Ordner landet in der Jar.

| Datei | Aufgabe |
| --- | --- |
| `model.py` | Der Phönix als Kästen, in drei Stufen: A 748 Blöcke, B 416, C 204 |
| `film.py` | Der ganze Film als Funktion der Zeit: Kamera, Flug, Glut, Licht |
| `render.py` | Kleine Kopie des Filmstudios der Mod (moderngl). In `patch()` steht jede Änderung, die die Shader der Mod dafür brauchen |
| `titles.py` | Die Titel des Drops |
| `shots.py` | Einzelne Momente als Bogen |
| `stills.py` | Die Bilder der Konzeptseite |
| `movie.py`, `join.sh` | Der Entwurfsfilm, 1280 × 720 mit 30 Bildern pro Sekunde |
| `check.py` | Sucht Flackern, dunkle Lücken und Farben, die nicht ins Feuer gehören |
| `page.py` | Die Konzeptseite |
| `music/` | Die Musik: `compose.py` schreibt die drei Stücke, `finish.py` fügt sie zusammen und mischt sie ab; `see.py`, `onsets.py`, `tune.py` und `fine.py` messen nach |

## Ausführen

Nötig sind Python mit numpy, scipy, moderngl, pillow, soundfile und mido, dazu ffmpeg, FluidSynth und die Schrift Pixelify Sans in `fonts/` (oder in dem Ordner, den `FONTS` nennt).

```sh
cd film/phoenix
python shots.py bogen.jpg 640 B 4 3.28,5.4,10.15,19.25     # ein paar Momente

cd music
for stueck in A B C; do python compose.py $stueck & done; wait
python finish.py                                           # phoenix.wav
cd ..

mkdir -p out
for teil in 0 1 2 3; do LP_NUM_THREADS=1 python movie.py 1280 B 4 2 out/film part $teil 4 & done; wait
./join.sh                                                  # page/film.mp4
python check.py page/film.mp4
```

## Quellen

Die Musik ist ein eigenes Stück. Das Orchester spielen zwei freie Klangbanken, die nicht in diesem Repository liegen: MuseScore General (MIT, von S. Christian Collins, Michael Cowgill und Frank Wen) und Fluid R3 GM (MIT, von Frank Wen). Trommeln, Rauschen, Glocken und der Schrei entstehen in `music/engine.py` und `music/score.py` aus Zahlen. Pixelify Sans steht unter der SIL Open Font License.
