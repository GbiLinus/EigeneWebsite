# Tarantula-Film „Kokon“: Entwurf

Kurzer Entwurf für einen neuen Slayer-Film, noch nicht in der Mod. In einer dunklen Höhle gehen rote Augen an, die Tarantula Broodfather seilt sich ab, ein Hieb trifft sie, sie rollt sich ein und fällt. An einem Faden kommt ein Kokon herunter, zappelt und reißt Band für Band auf, bis er platzt und den Drop freigibt.

Der Entwurf zeigt Ablauf, Kamera und Licht. Modelle, Ton und Länge sind absichtlich grob.

| Datei | Aufgabe |
| --- | --- |
| `cocoon.py` | Der Film als Funktion der Zeit: Höhle, Spinne, Kokon, Drop, Kamera, Titel |
| `studio.py` | Kleiner Renderer für Kästen mit Licht, Schatten, Lichtstrahl und Leuchten |
| `sound.py` | Der Ton, nur aus Zahlen gebaut und mit den Zeiten aus `cocoon.py` |

Nichts aus diesem Ordner landet in der Jar.

```sh
export FONTS=…                    # Ordner mit Pixelify Sans, wie beim Phönix-Film
mkdir -p out
for i in 0 1 2 3; do LP_NUM_THREADS=1 python cocoon.py 960 out $i 4 & done; wait
python sound.py out/ton.wav
ffmpeg -framerate 30 -i out/%04d.png -i out/ton.wav -pix_fmt yuv420p -shortest out/kokon.mp4
```
