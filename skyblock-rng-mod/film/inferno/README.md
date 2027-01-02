# Der Inferno-Film „Teufelswürfel“

Zwei brennende Würfel schlagen auf einem Altar aus Obsidian ein, der über einem See aus Lava steht. Einer liegt, der andere steht auf der Kante und fällt. Je höher die Zahl, desto seltener der Drop, der danach aus der Glut steigt. Der Film dauert 7,6 Sekunden.

Der Hintergrund ist gemalt: Burg, Lava und Altar sind in Blender gebaut und für jede der vier Kameras einmal gerendert, dazu je ein Bild, das nur das Feuer der Arena zeigt. Die Würfel, ihre Flammen und alles, was davonfliegt, zeichnet die Mod selbst, aus Pixeln wie im Spiel.

| Klasse der Mod | Aufgabe |
| --- | --- |
| `InfernoStory` | Die Zeiten des Films und die Bewegung der Würfel, von ihrer letzten Lage aus rückwärts gerechnet |
| `InfernoThrow` | Welche Zahlen die Würfel für einen Drop zeigen |
| `InfernoDie` | Ein Würfel aus Pixeln, mit Licht, Glut und Rissen |
| `InfernoFire` | Flammen, Funken, Splitter und Risse im Boden |
| `InfernoAnimation` | Kameras, Ablauf, Ton, Titel und Drop |

| Datei | Aufgabe |
| --- | --- |
| `../../blender/inferno.py` | Die Arena mit ihren vier Kameras; `bake.py inferno` rendert sie, `pack.py inferno` packt sie in die Mod |
| `flames.py` | Malt die 24 Bilder der Pixelflamme, `textures/film/inferno.png` |
| `music/cues.py` | Die Zeiten, nach denen sich der Ton richtet, dieselben wie in `InfernoStory` |
| `music/sounds.py` | Die Geräusche, zusammengesetzt aus den Aufnahmen in [`music/recordings/`](music/recordings/README.md) |
| `music/song.py` | Die Musik, ein eigenes Stück: d-Moll mit einem Anklang an das Dies irae aus dem 13. Jahrhundert, D-Dur, wenn die Würfel bersten |
| `music/mix.py` | Mischt beides ab, `sounds/inferno_film.ogg` |

## Ausführen

Nötig ist Python mit numpy, scipy und pillow, für den Ton dazu soundfile, mido, FluidSynth und ffmpeg, für die Arena `bpy`.

```sh
python film/inferno/flames.py

cd film/inferno/music
python sounds.py && python song.py && python mix.py        # zusammen knapp eine Minute

cd ../../../blender
python bake.py inferno && python pack.py inferno           # ohne Grafikkarte etwa 80 Minuten
```

## Quellen

Die Aufnahmen stammen von freesound.org und sind gemeinfrei (CC0); Urheber und Fundstellen stehen in [`music/recordings/`](music/recordings/README.md). Vier weitere kommen aus dem [Tarantula-Film](../tarantula/music/recordings/README.md): Schläge, Herz, Becken und der Raum der Höhle. Orchester und Mischpult sind dieselben wie beim [Phönix-Film](../phoenix/README.md#quellen). Arena, Würfel und Flammen sind für diesen Film gebaut.
