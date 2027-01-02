# Der Inferno-Film „Teufelswürfel“

Ein brennender Würfel schlägt auf einem Altar aus Blöcken ein, der über einem See aus Lava steht, rollt, steht auf der Kante und fällt. Je höher die Zahl, desto seltener der Drop, der danach aus der Glut steigt. Es gibt vier Ausgänge:

| Film | Wurf | Sekunden |
| --- | --- | --- |
| `low` | 1 bis 5: ein Würfel | 6,8 |
| `six` | 6, und keiner kommt mehr | 8,45 |
| `two` | 6, und ein zweiter Würfel | 10,94 |
| `devil` | 7 7 7: drei Würfel, nur bei einer Dye | 13,1 |

Bis die erste Zahl liegt, sind alle vier gleich, in Bild und Ton.

Der Hintergrund ist aus Blöcken: Burg, Säulen und Altar stehen in Blender auf einem Raster, ein Block ist so groß wie ein Würfel und trägt 16 × 16 Pixel, die `inferno.py` selbst malt. Auch Lava und Wolken bestehen aus Quadraten. Nur Licht, Schatten und Spiegelungen sind die eines Films. Jede der fünf Kameras ist einmal gerendert, dazu je ein Bild, das nur das Feuer der Arena zeigt. Die Würfel, ihre Flammen und alles, was davonfliegt, zeichnet die Mod selbst, aus Pixeln wie im Spiel.

| Klasse der Mod | Aufgabe |
| --- | --- |
| `InfernoStory` | Die vier Ausgänge mit ihren Zeiten und die Bewegung der Würfel, von ihrer letzten Lage aus rückwärts gerechnet; `Gaze` ist der ruhige Blick der Kamera auf sie |
| `InfernoThrow` | Welche Zahl zu welchem Drop gehört |
| `InfernoDie` | Ein Würfel aus Pixeln, mit Licht, Glut und Rissen |
| `InfernoFire` | Flammen, Funken, Splitter und Risse im Boden |
| `InfernoAnimation` | Kameras, Ablauf, Ton, Titel und Drop |

| Datei | Aufgabe |
| --- | --- |
| `../../blender/inferno.py` | Die Arena mit ihren fünf Kameras; `bake.py inferno` rendert sie, `pack.py inferno` packt sie in die Mod |
| `flames.py` | Malt die 24 Bilder der Pixelflamme, `textures/film/inferno.png` |
| `music/cues.py` | Die Zeiten, nach denen sich der Ton richtet, dieselben wie in `InfernoStory`; welcher der vier Filme gemeint ist, sagt die Umgebungsvariable `COURSE` |
| `music/sounds.py` | Die Geräusche, zusammengesetzt aus den Aufnahmen in [`music/recordings/`](music/recordings/README.md) |
| `music/song.py` | Die Musik, ein eigenes Stück: d-Moll mit einem Anklang an das Dies irae aus dem 13. Jahrhundert, D-Dur, wenn die Würfel bersten |
| `music/mix.py` | Mischt beides ab, `sounds/inferno_<film>.ogg` |

## Ausführen

Nötig ist Python mit numpy, scipy und pillow, für den Ton dazu soundfile, mido, FluidSynth und ffmpeg, für die Arena `bpy`.

```sh
python film/inferno/flames.py

cd film/inferno/music
for film in low six two devil; do                          # zusammen gut zwei Minuten
  export COURSE=$film; python sounds.py && python song.py && python mix.py
done

cd ../../../blender
python bake.py inferno && python pack.py inferno           # ohne Grafikkarte etwa 95 Minuten
```

## Quellen

Die Aufnahmen stammen von freesound.org und sind gemeinfrei (CC0); Urheber und Fundstellen stehen in [`music/recordings/`](music/recordings/README.md). Vier weitere kommen aus dem [Tarantula-Film](../tarantula/music/recordings/README.md): Schläge, Herz, Becken und der Raum der Höhle. Orchester und Mischpult sind dieselben wie beim [Phönix-Film](../phoenix/README.md#quellen). Arena, Würfel und Flammen sind für diesen Film gebaut.
