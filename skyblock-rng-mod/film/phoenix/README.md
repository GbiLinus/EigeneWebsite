# Der neue Phönix-Film: Entwurf und Konzept

Hier entsteht der nächste Phönix-Film, bevor er in die Mod kommt. Das Spielbild wird schwarz, eine knappe Sekunde ist es still, dann hört man Flügel schlagen. Ein Phönix aus Blöcken nach dem Vorbild von 4.3 fliegt genau einmal von links nach rechts durchs Bild. Seine Glut bleibt in der Luft hängen, eine Singularität frisst sie, fällt in sich zusammen und explodiert, und er baut sich Block für Block wieder auf. Der Entwurf ist echtes 3D und nutzt die Shader der Mod. Was er zeigt, lässt sich also ins Spiel übertragen.

Nichts aus diesem Ordner landet in der Jar.

| Datei | Aufgabe |
| --- | --- |
| `model.py` | Der Phönix als Kästen, in drei Stufen: A 748 Blöcke, B 416, C 204 |
| `film.py` | Der ganze Film als Funktion der Zeit: Kamera, Flug, Glut, Licht |
| `render.py` | Kleine Kopie des Filmstudios der Mod (moderngl). In `patch()` steht jede Änderung, die die Shader der Mod dafür brauchen |
| `titles.py` | Die Titel des Drops und das Spielbild am Anfang |
| `shots.py` | Einzelne Momente als Bogen |
| `stills.py` | Die Bilder der Konzeptseite |
| `movie.py`, `join.sh` | Der Entwurfsfilm, 1280 × 720 mit 30 Bildern pro Sekunde |
| `check.py` | Sucht Flackern, dunkle Lücken und Farben, die nicht ins Feuer gehören |
| `page.py` | Die Konzeptseite |
| `music/` | Die Musik: `compose.py` schreibt die drei Stücke A, B und C und die Flügelschläge W, `finish.py` fügt alles zusammen und mischt es ab; `see.py`, `onsets.py`, `beats.py`, `tune.py` und `fine.py` messen nach |

## Ausführen

Nötig sind Python mit numpy, scipy, moderngl, pillow, soundfile und mido, dazu ffmpeg, FluidSynth und die Schrift Pixelify Sans in `fonts/` (oder in dem Ordner, den `FONTS` nennt).

```sh
cd film/phoenix
python shots.py bogen.jpg 640 B 4 4.8,5.45,10.15,19.25     # ein paar Momente

cd music
for stueck in A B C W; do python compose.py $stueck & done; wait
python finish.py                                           # phoenix.wav
python beats.py                                            # hört man jeden Flügelschlag, und kommt er zur Zeit?
cd ..

mkdir -p out
for teil in 0 1 2 3; do LP_NUM_THREADS=1 python movie.py 1280 B 4 2 out/film part $teil 4 & done; wait
./join.sh                                                  # page/film.mp4
python check.py page/film.mp4
```

Am Anfang ist noch das Spiel zu sehen. Dafür dient ein Bildschirmfoto, das du als `spiel.png` in diesen Ordner legst. Fehlt es, beginnt der Film gleich schwarz.

Bild und Ton teilen sich den Takt der Flügel: `BEATS` in `film.py` nennt die Zeiten der Schläge, `phase()` bewegt die Schwingen danach, und `music/compose.py` setzt die Klänge auf dieselben Zeiten. Wer einen Schlag verschiebt, verschiebt also beides.

## Quellen

Die Musik ist ein eigenes Stück. Das Orchester spielen zwei freie Klangbanken, die nicht in diesem Repository liegen: MuseScore General (MIT, von S. Christian Collins, Michael Cowgill und Frank Wen) und Fluid R3 GM (MIT, von Frank Wen). Trommeln, Flügelschläge, Rauschen, Glocken und der Schrei entstehen in `music/engine.py` und `music/score.py` aus Zahlen. Pixelify Sans (im Film) und Jersey 25 (auf der Konzeptseite) stehen unter der SIL Open Font License.
