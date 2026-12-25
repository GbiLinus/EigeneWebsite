"""Builds the concept page out of its texts; pictures, film and music lie beside it."""
import json, html
loud = json.load(open("music/fine.json"))

SHOTS = [
 ("schwarz", 1, 0.0, 1.4, "Schwarz",
  "Du bist noch im Spiel. Bevor irgendetwas passiert, wird das Bild in gut einer halben Sekunde ganz schwarz. Dann ist es einen Moment lang still.",
  "Steht still.",
  "Stille."),
 ("schrei", 0, 1.4, 4.2, "Schrei und Pause",
  "Im Schwarzen schreit der Phönix, ein einziges Mal. Der Schrei hallt nach und verklingt, dann ist knapp eine Sekunde lang gar nichts zu hören. Zu sehen ist hier nichts, deshalb zeigt das Bild den Ton: links der Schrei, dann die Pause, dann die ersten Flügelschläge.",
  "Steht still.",
  "Der Schrei eines echten Bussards, langsamer und tiefer gemacht, mit einer zweiten Stimme eine Oktave darunter. So klingt er nach einem riesigen Vogel."),
 ("fluegel", 2, 4.2, 6.0, "Flügelschläge",
  "Es bleibt schwarz, aber jetzt kommt er: zwei Flügelschläge, der zweite näher als der erste. Dann weht der Wind von links die ersten Funken ins Bild, und am Rand wird es warm.",
  "Steht still und wartet.",
  "Neue Flügel aus echten Aufnahmen: schwerer Stoff, der wie eine Schwinge geschlagen wird. Man hört, wie die Luft sich staut, den Schlag, die Federn links und rechts und das leichtere Hochziehen. Kein Schlag klingt wie der andere."),
 ("flug", 3, 6.0, 9.0, "Einmal durchs Bild",
  "Der Phönix kommt links herein und fliegt genau einmal durch das Schwarz, rechts wieder hinaus. Ein ruhiger Zug, keine Zeitlupe, kein Umkehren. Fünf lange Schweifbänder wehen hinter ihm her, Flammen lecken über die Federn, in der Mitte schaut er kurz herüber. Seine Glut bleibt hinter ihm in der Luft hängen.",
  "Fährt ruhig neben ihm her, hebt sich leicht und dreht sich mit ihm mit.",
  "Jeder Flügelschlag klingt genau dann, wenn die Schwingen nach unten schlagen, und wandert mit ihm von links nach rechts. Darunter leise das Thema in Moll: Hörner, Bratschen, Harfe."),
 ("glut", 4, 9.0, 10.5, "Die Glut bleibt",
  "Der Phönix ist weg, seine Spur hängt noch in der Luft: 3.000 glühende Würfel, die langsam abkühlen. Ab 9,5 s zieht etwas in der Mitte daran. Die Spur biegt sich, die Würfel ziehen sich lang, in der Mitte sammelt sich ein Lichtpunkt.",
  "Hebt sich langsam und weitet auf, bis die Mitte frei liegt.",
  "Die Flügel verklingen in der Ferne. Ein leiser Chorton, einzelne Glocken, dann ein sanfter Sog."),
 ("singularitaet", 5, 10.5, 13.0, "Die Singularität",
  "Der Punkt klappt nach innen: ein Loch, schwärzer als der Raum. Die Glut läuft in einer Spirale hinein. Bei 11,0 s zündet der Ring auf einen Schlag und flutet das Bild mit Feuerlicht. Das Licht biegt sich um das Loch. Keine Galaxie, keine Sterne, nur Schwarz und Feuer.",
  "Kreist langsam und senkt sich auf die Höhe des Rings.",
  "Ein weicher, tiefer Schlag beim Öffnen. Beim Zünden schwillt ein dunkler Akkord an, ohne Knall. Danach fast nur ein tiefer Ton und das Thema weit weg in einem Horn."),
 ("frisst", 6, 13.0, 15.0, "Sie frisst",
  "Schnitt auf Ringhöhe. Alles rast jetzt flach auf das Loch zu, immer schneller und heißer. Oben und unten brechen zwei dünne Strahlen heraus. Das Loch wächst, das Bild beginnt zu zittern.",
  "Ganz nah, tief und leicht gekippt. Sie rückt weiter vor, das Zittern nimmt zu.",
  "Gezupfte Streicher und ein leiser Paukenwirbel werden langsam dichter, die Geigen steigen Stufe um Stufe nach oben."),
 ("kollaps", 7, 15.0, 17.0, "Kollaps und Stille",
  "Der Ring fällt in 0,8 Sekunden in sich zusammen, auf einen einzigen weißen Punkt, und reißt alles mit, was noch um ihn kreist. Dann nichts mehr. Schwarz, ein Punkt, zwei Herzschläge.",
  "Zieht zur Mitte und steht dann still.",
  "Die ganze Musik bleibt stehen wie ein angehaltenes Tonband und sackt in die Tiefe. Echte Stille. Zwei leise Herzschläge bei 16,0 und 16,5 s."),
 ("explosion", 8, 17.0, 18.5, "Explosion",
  "Weiß. Dann Orange, dann Rot, und mittendrin 2.600 Würfel, die in alle Richtungen schießen. Eine Druckwelle verbiegt das Bild. Zurück bleibt eine rote Feuerwolke, in ihrer Mitte leuchten die ersten Blöcke des neuen Phönix.",
  "Wird zurückgeworfen, wackelt und fängt sich.",
  "Tief und breit statt hart: eine große weiche Trommel, ein Chorakkord, ein langes Grollen. Dann wird es schnell wieder still."),
 ("wiedergeburt", 9, 18.5, 22.5, "Wiedergeburt",
  "Schnitt ganz nah heran. Der Phönix baut sich Block für Block selbst zusammen, vom Herzen nach außen: Körper, Kopf, Schweif, zuletzt die Schwingen. Jeder Block fliegt weißglühend an seinen Platz, rastet ein und kühlt ins Orange ab. Bei 20,5 s reißt er die Flügel hoch zum V aus 4.3. Ein Feuerstoß fegt alles aus dem Bild, er hebt den Kopf und schreit.",
  "Kreist von schräg unten nach vorn und weicht dabei zurück, bis der ganze Vogel im Bild steht.",
  "Jeder Block klickt leise, erst einzeln, dann als Schauer. Ein Horn ruft, und auf den Flügelschlag kommt das Thema in Dur: Geigen, Hörner und Chor, warm statt laut."),
 ("drop", 10, 22.5, 28.5, "Der Drop",
  "Zwischen den Flügeln springt das Pet heraus, wirbelt herum und zeigt dann sein Gesicht. Um es herum schließt sich der Kranz aus goldenen Perlen wie in 4.3. Ab 23,2 s laufen die Titel ein: PET DROP!, der Name, der Satz, der Preis. Die Flügel atmen, Lichtstrahlen fallen nach unten.",
  "Schwebt kaum merklich hin und her und rückt langsam näher. Nichts fliegt vor die Titel.",
  "Das Thema steigt in den Geigen nach oben, darunter Harfe und ein weicher Trommelschlag pro Sekunde. Kleine Glocken, wenn das Pet erscheint."),
 ("abflug", 11, 28.5, 30.5, "Abflug",
  "Ein Flügelschlag, ein letzter Feuerstoß, und er steigt senkrecht aus dem Bild. Die Glut hängt noch einen Moment und erlischt. Schwarz, dann bist du zurück im Spiel.",
  "Hebt den Blick hinter ihm her und bleibt zurück.",
  "Ein letzter Flügelschlag, dann der Schlussakkord in D-Dur, der in Ruhe ausklingt."),
]
STAGES = [("Blöcke", "Das reine Modell: 416 einzelne Kästen, echt dreidimensional."), ("Farben", "Hitze von Weiß bis Dunkelrot, Pixel für Pixel auf jedem Block."), ("Licht", "Glut von unten, Gegenlicht, Schatten. Dunkles Gelb wird orange, nie grünlich."),
          ("Feuer", "Die Feuer-Aura leckt um jede Feder, wie im jetzigen Film."), ("Entwurf", "Strahlen, Leuchten, Linse und Filmkorn. So weit ist der Film oben.")]
GRADES = [("A", "Fein", "748 Blöcke", "Dünne Federn, am nächsten an 4.3, aber weniger Minecraft."), ("B", "Blockig", "416 Blöcke", "Klar aus Blöcken, die Figur bleibt elegant. Mein Vorschlag, so läuft der Film oben."), ("C", "Sehr blockig", "204 Blöcke", "Wie ein großes Minecraft-Mob. Kräftig, aber im Flug gröber.")]
MARKS = [(1.4, "Schrei"), (3.4, "Pause"), (4.3, "Erster Flügelschlag"), (6.0, "Thema in Moll"), (11.0, "Der Ring zündet"), (15.84, "Stille"), (17.0, "Explosion"), (20.5, "Thema in Dur"), (28.5, "Schlussakkord")]

e = html.escape
def num(t): return (f"{t:.1f}").replace(".", ",")
def wipe(a, b, alt, x=44, lazy=True, raw="Rohmodell"):
    l = ' loading="lazy"' if lazy else ""
    return f'''<div class="wipe" style="--x:{x}%"><img src="{b}.webp" width="1280" height="720" alt="{e(alt)}, Entwurf"{l}><img class="raw" src="{a}.webp" width="1280" height="720" alt="{e(alt)}, {raw}"{l}><i></i><input type="range" min="0" max="100" value="{x}" aria-label="{e(alt)}: {raw} und Entwurf vergleichen"></div>'''

SOUND = '<img src="ton.webp" width="1280" height="720" alt="Der Ton der ersten sechs Sekunden als Bild: ein langer, leicht fallender Schrei, eine leere Lücke, dann breite Flügelschläge" loading="lazy">'
strip = "".join(f'<button type="button" data-t="{a}" data-end="{b}"><img src="{f"t{n:02d}" if n else "ton_klein"}.webp" width="320" height="180" alt=""><span>{e(name)}</span><small>{num(a)} s</small></button>' for (_, n, a, b, name, *_r) in SHOTS)
story = "".join(f'''<article id="{i}">{wipe(f"s{n:02d}_0", f"s{n:02d}_4", name, {2: 3, 7: 40, 10: 26}.get(n, 44), n > 1, "Spielbild" if n == 1 else "Rohmodell") if n else SOUND}<div><h3>{e(name)}</h3><p class="when"><button type="button" data-t="{a}">{num(a)} bis {num(b)} s ansehen</button></p><p>{e(pic)}</p><dl><dt>Kamera</dt><dd>{e(cam)}</dd><dt>Ton</dt><dd>{e(snd)}</dd></dl></div></article>''' for (i, n, a, b, name, pic, cam, snd) in SHOTS)
stages = "".join(f'<button type="button" aria-pressed="{"true" if k == 4 else "false"}" data-s="{k}"><img src="stufe_{k}.webp" width="1280" height="720" alt="Der Phönix in Stufe {k + 1}: {e(a)}" loading="lazy"><b>{e(a)}</b><span>{e(b)}</span></button>' for k, (a, b) in enumerate(STAGES))
grades = "".join(f'<figure{" class=pick" if g == "B" else ""}>{wipe(f"grad_{g}_0", f"grad_{g}_4", f"Variante {g}", 50)}<figcaption><b>{g}: {e(a)}</b> <span>{e(c)}</span><p>{e(t)}</p></figcaption></figure>' for g, a, c, t in GRADES)
marks = "".join(f'<li><button type="button" data-t="{t}">{num(t)} s</button> {e(x)}</li>' for t, x in MARKS)

def notes(line, special=-1):
    low = 57
    return "".join(f'<li style="--p:{p - low}"{" class=new" if k == special else ""}>{e(n)}</li>' for k, (n, p) in enumerate(line))
minor = [("A", 57), ("D", 62), ("F", 65), ("E", 64), ("A", 69), ("G", 67)]
major = [("A", 57), ("D", 62), ("Fis", 66), ("E", 64), ("A", 69), ("G", 67)]

page = f'''<!DOCTYPE html>
<html lang="de">
<head>
<meta charset="utf-8">
<title>Phönix-Film Konzept</title>
<meta name="claude:search" content="Konzept und Storyboard für den neuen Phönix-Film der Minecraft-Mod RNG Drop FX. Oben läuft der dritte Entwurfsfilm mit Schrei, Flügelschlägen und ruhiger Orchestermusik, darunter stehen alle zwölf Einstellungen mit Bild, Kamera und Ton. Ein Schieber zeigt an jedem Bild das rohe Blockmodell und den Entwurf. Schwarz, Feuerrot und Gold; auch Animatic, Previs oder Regiebuch genannt.">
<meta name="viewport" content="width=device-width,initial-scale=1">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Jersey+25&family=Rubik:wght@400;500;600&display=swap">
<style>
:root{{color-scheme:dark;--bg:#0b0403;--ink:#fdeee2;--soft:#d9baa8;--hot:#ffc83d;--ember:#b8230a;--cream:#ffe2b3;--deep:#200804}}
*{{box-sizing:border-box;min-width:0}}
html{{scroll-behavior:smooth}}
body{{margin:0;background:var(--bg);color:var(--ink);font:400 17px/1.55 Rubik,system-ui,sans-serif;overflow-x:clip}}
img,video{{display:block;max-width:100%;height:auto}}
h1,h2,h3{{font-family:"Jersey 25",Rubik,sans-serif;font-weight:400;font-variant-ligatures:none;line-height:1;margin:0;text-wrap:balance}}
h1{{font-size:clamp(46px,5.4vw,62px)}}h2{{font-size:clamp(38px,4.3vw,53px)}}h3{{font-size:34px}}
p{{margin:0 0 14px;max-width:66ch}}
.band{{padding:clamp(36px,5vw,76px) max(4vw,16px)}}
.in{{max-width:1240px;margin-inline:auto}}
.lead{{margin:14px 0 30px;color:var(--soft)}}
button{{font:inherit;color:inherit;cursor:pointer}}
:focus-visible{{outline:3px solid var(--hot);outline-offset:3px}}
a{{color:inherit}}

.top{{padding-top:clamp(20px,3vw,40px);padding-bottom:28px}}
.hero{{display:grid;grid-template-columns:minmax(0,300px) minmax(0,1fr);gap:clamp(20px,3vw,44px);align-items:center}}
.hero p{{margin:16px 0 0}}
.facts{{display:grid;grid-template-columns:repeat(3,auto);gap:4px 18px;margin:22px 0 0;justify-content:start}}
.facts dt{{grid-row:2;font-size:14px;color:var(--soft)}}.facts dd{{margin:0;font:600 30px/1 Rubik,system-ui,sans-serif;color:var(--hot)}}
video{{width:100%;aspect-ratio:16/9;background:#000}}
.strip{{display:flex;gap:6px;overflow-x:auto;scroll-snap-type:x proximity;margin-top:18px;padding:4px 4px 10px;scrollbar-color:#6b2a18 transparent}}
.strip button{{flex:1 0 95px;scroll-snap-align:start;background:none;border:0;padding:0 0 6px;text-align:left;font-size:14px;line-height:1.25;border-bottom:3px solid #3a150d;display:flex;flex-direction:column;justify-content:flex-start}}
.strip button[aria-current=true]{{border-color:var(--hot)}}
.strip img{{width:100%;margin-bottom:6px}}.strip span{{display:block}}.strip small{{font-size:13px;color:var(--soft)}}

.wipe{{position:relative;aspect-ratio:16/9;overflow:hidden;background:#000}}
.wipe img{{position:absolute;inset:0;width:100%;height:100%;object-fit:cover}}
.wipe .raw{{clip-path:inset(0 calc(100% - var(--x)) 0 0)}}
.wipe i{{position:absolute;inset-block:0;left:var(--x);width:3px;margin-left:-1px;background:var(--hot)}}
.wipe i::after{{content:"";position:absolute;top:50%;left:50%;width:22px;height:22px;transform:translate(-50%,-50%);background:var(--hot);box-shadow:0 0 0 3px #0b0403}}
.wipe input{{position:absolute;inset:0;width:100%;height:100%;margin:0;opacity:0;cursor:ew-resize;touch-action:pan-y}}
.wipe:focus-within{{outline:3px solid var(--hot);outline-offset:3px}}

article{{display:grid;grid-template-columns:minmax(0,1.45fr) minmax(0,1fr);gap:clamp(18px,3vw,44px);align-items:center;padding-block:clamp(20px,2.6vw,36px);scroll-margin-top:12px}}
article p{{margin-top:12px}}
.when button,.marks button,.play{{background:none;border:0;border-bottom:2px solid var(--hot);padding:10px 0 3px;color:var(--hot);min-height:44px}}
.when{{margin:0!important}}
dl{{margin:0}}article dt{{font-weight:600;color:var(--hot);font-size:15px}}article dd{{margin:0 0 10px;color:var(--soft)}}

.big{{aspect-ratio:16/9;background:#000;margin-bottom:12px}}
.steps{{display:grid;grid-template-columns:repeat(5,minmax(0,1fr));gap:12px}}
.steps button{{display:flex;flex-direction:column;justify-content:flex-start;text-align:left;background:none;border:0;border-top:4px solid #5a2114;padding:0 0 8px;font-size:15px;line-height:1.4;color:var(--soft)}}
.steps button[aria-pressed=true]{{border-color:var(--hot)}}
.steps b{{display:block;font:400 27px/1.1 "Jersey 25",sans-serif;color:var(--ink);margin:10px 0 4px}}

.pair{{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:clamp(12px,2vw,24px)}}
figure{{margin:0}}figcaption{{margin-top:10px;font-size:16px}}figcaption b{{font:400 30px/1.05 "Jersey 25",sans-serif}}figcaption p{{margin:4px 0 0;font-size:16px}}
.keep{{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:clamp(12px,2vw,24px);margin-top:26px}}
.keep ul,.game{{list-style:none;margin:10px 0 0;padding:0}}.keep li,.game li{{position:relative;margin-bottom:9px;padding-left:24px;max-width:62ch}}.keep li::before,.game li::before{{content:"";position:absolute;left:0;top:.5em;width:11px;height:11px;background:var(--hot)}}
.three{{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:clamp(12px,2vw,24px)}}

.music{{background:var(--ember);color:#fff}}.music .lead{{color:#ffe6d6}}
.music audio{{width:100%;margin:6px 0 24px}}
#loud{{width:100%;height:230px;display:block;touch-action:pan-y}}
#loud text{{font:500 14px Rubik,sans-serif;fill:#fff}}
#say{{min-height:1.6em;margin:6px 0 0;font-size:15px;color:#ffe6d6}}
.two{{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1.1fr);gap:clamp(24px,4vw,64px);margin-top:28px;align-items:start}}
.marks{{list-style:none;margin:0;padding:0}}.marks li{{display:grid;grid-template-columns:5.2em 1fr;align-items:baseline;border-bottom:1px solid #d9553d}}
.marks button{{border:0;color:var(--cream);font-weight:600;text-align:left;text-decoration:underline;text-underline-offset:4px;padding:8px 0}}
.tune{{list-style:none;display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:6px;margin:6px 0 18px;padding:0;height:118px}}
.tune li{{align-self:end;margin-bottom:calc(var(--p)*6px);height:40px;display:grid;place-items:center;background:var(--deep);color:#fff;font:400 26px/1 "Jersey 25",sans-serif}}
.tune .new{{background:var(--hot);color:var(--deep)}}
.music h3{{margin-bottom:8px}}

.end{{background:var(--cream);color:var(--deep)}}.end .lead{{color:#5a2a1c}}
.ask{{list-style:none;margin:0;padding:0;display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:clamp(16px,2.4vw,32px)}}
.ask h3{{border-top:6px solid var(--ember);padding-top:14px;margin-bottom:8px}}
.end .answer{{margin:26px 0 0;font-size:20px;font-weight:500}}
@media(max-width:900px){{.hero,article,.two{{grid-template-columns:minmax(0,1fr)}}.hero{{gap:18px}}.facts{{margin-top:16px}}.steps{{grid-template-columns:none;grid-auto-flow:column;grid-auto-columns:200px;overflow-x:auto;scroll-snap-type:x mandatory;padding-bottom:10px}}.steps button{{scroll-snap-align:start}}.three,.ask{{grid-template-columns:minmax(0,1fr)}}article{{align-items:start}}}}
@media(max-width:560px){{.pair,.keep{{grid-template-columns:minmax(0,1fr)}}#loud{{height:180px}}}}
@media(prefers-reduced-motion:reduce){{html{{scroll-behavior:auto}}}}
</style>
</head>
<body>
<header class="band top"><div class="in">
<div class="hero">
<div>
<h1>Phönix: Entwurf&nbsp;3</h1>
<p>Neu ist der Ton: Im Schwarzen schreit der Phönix, dann kommt eine kurze Pause, dann fliegt er ins Bild. Die Flügelschläge sind ganz neu gemacht. Bilder und Musik sind geblieben.</p>
<dl class="facts"><dt>Sekunden</dt><dd>30,5</dd><dt>Einstellungen</dt><dd>12</dd><dt>Blöcke im Vogel</dt><dd>416</dd></dl>
<p><a href="#entscheiden">Was ich von dir brauche</a></p>
</div>
<video id="film" src="film.mp4" poster="poster.webp" controls playsinline preload="metadata" width="1280" height="720" aria-label="Entwurfsfilm mit Ton"></video>
</div>
<nav class="strip" aria-label="Einstellungen im Film">{strip}</nav>
</div></header>
<main>
<section class="band" id="ablauf"><div class="in">
<h2>So läuft der Film ab</h2>
<p class="lead">Neu ist der Anfang mit Schrei und Pause. Links vom Regler das rohe Blockmodell, rechts der Entwurf. Zieh den Regler, um beides ganz zu sehen.</p>
{story}
</div></section>
<section class="band" id="stufen"><div class="in">
<h2>Vom Block zum Bild</h2>
<p class="lead">Derselbe Moment in fünf Stufen, direkt nach dem Flügelschlag bei 20,5 s.</p>
<img class="big" id="big" src="stufe_4.webp" width="1280" height="720" alt="Der Phönix mit offenen Flügeln" loading="lazy">
<div class="steps">{stages}</div>
</div></section>
<section class="band" id="vorbild"><div class="in">
<h2>Der Vogel kommt aus 4.3</h2>
<p class="lead">Form und Farben von damals, jetzt aus Blöcken gebaut.</p>
<div class="pair"><figure><img src="alt43.webp" width="960" height="540" alt="Der Phönix aus Version 4.3 im Flug" loading="lazy"><figcaption><b>4.3</b><p>Flach gemalt, weiche Formen.</p></figcaption></figure>
<figure><img src="seite.webp" width="1280" height="720" alt="Der neue Phönix im Flug" loading="lazy"><figcaption><b>Neu</b><p>Jede Feder ein eigener Block, mit Tiefe, Licht und Schatten.</p></figcaption></figure></div>
<div class="keep"><div><h3>Bleibt wie in 4.3</h3><ul><li>Heller Rücken, orange Seiten, roter Bauch</li><li>Federkamm, großes Auge, kleiner Schnabel</li><li>Fünf lange, wehende Schweifbänder mit Glut an den Enden</li><li>Flügel als V, davor das Pet im Kranz aus goldenen Perlen</li><li>Schwarzer Raum mit roter Glut am unteren Rand</li></ul></div>
<div><h3>Kommt neu dazu</h3><ul><li>Echtes 3D: Die Kamera fliegt um ihn herum, nichts ist ein flaches Bild</li><li>Er baut sich nach der Explosion Block für Block selbst zusammen</li><li>Die Feuer-Aura aus dem jetzigen Film, passend zu jeder Bewegung</li><li>Seine Spur wird zum Futter der Singularität und die Singularität zu ihm</li></ul></div></div>
</div></section>
<section class="band" id="blockig"><div class="in">
<h2>Wie blockig soll er sein?</h2>
<p class="lead">Dreimal derselbe Moment aus dem Flug, nah herangeholt. Links vom Regler das rohe Modell.</p>
<div class="three">{grades}</div>
</div></section>
<section class="band music" id="musik"><div class="in">
<h2>Musik und Ton</h2>
<p class="lead">Die Musik ist eigens für diesen Film geschrieben und so ruhig wie im letzten Entwurf. Schrei und Flügel sind neu und kommen aus echten, frei nutzbaren Aufnahmen. Vor dem Schrei und danach ist es ganz still.</p>
<audio src="musik.mp3" controls preload="none" aria-label="Musik und Ton ohne Bild"></audio>
<svg id="loud" role="img" aria-label="Lautstärke über den Film: Stille, bei 1,4 Sekunden der Schrei, Pause bis 4,2 Sekunden, dann einzelne Flügelschläge bis 9 Sekunden, Stille um 16 Sekunden, Höhepunkte bei 17, 20,5 und 28,5 Sekunden"></svg>
<p id="say" aria-live="off">So laut ist der Film über die Zeit. Zuerst der Schrei, dann die Pause, dann als Zacken die Flügelschläge. Der tiefe Einschnitt in der Mitte ist die Stille vor der Explosion.</p>
<div class="two"><div><h3>Stellen zum Anspringen</h3><ul class="marks">{marks}</ul></div>
<div><h3>Ein Ton macht den Unterschied</h3><p>Im Flug steht das Thema in Moll. Nach der Wiedergeburt kommt es wieder, nur ein Ton liegt einen halben Schritt höher: Aus F wird Fis, aus düster wird strahlend.</p>
<p><b>Flug, d-Moll</b></p><ul class="tune">{notes(minor)}</ul><p><b>Wiedergeburt, D-Dur</b></p><ul class="tune">{notes(major, 2)}</ul></div></div>
</div></section>
<section class="band" id="spiel"><div class="in">
<h2>Was im Spiel noch besser wird</h2>
<ul class="game"><li>Kein Video: Das Spiel rechnet den Film live. Er wird so scharf wie dein Fenster und so flüssig wie deine Bildrate. Der Entwurf hier hat 1280 × 720 Bildpunkte und 30 Bilder pro Sekunde.</li>
<li>Spielbild und Pet sind hier Platzhalter. Im Spiel wird genau das Bild schwarz, das du gerade siehst, und am Ende stehen der echte Kopf, der Name und der Preis deines Drops.</li>
<li>Bricht deine Bildrate ein, schaltet der Film von selbst Effekte herunter, bevor es ruckelt.</li>
<li>Er ersetzt den jetzigen Singularitäts-Film, der rund 25 Sekunden dauert. Der kurze Flug bleibt über den Schalter wählbar und bekommt denselben neuen Vogel.</li>
<li>Überspringen geht wie bisher mit der Rücktaste.</li></ul>
</div></section>
<section class="band end" id="entscheiden"><div class="in">
<h2>Was ich von dir brauche</h2>
<p class="lead">Danach baue ich den Film fertig ins Spiel.</p>
<ul class="ask"><li><h3>Passt der Schrei?</h3><p>Er kann höher, tiefer, länger oder leiser sein, und auch die Pause danach lässt sich kürzer oder länger machen.</p></li><li><h3>Klingen die Flügel richtig?</h3><p>Sag mir, ob sie schwerer, luftiger, lauter oder leiser sein sollen.</p></li><li><h3>Wie blockig?</h3><p>A, B oder C. Sagst du nichts dazu, nehme ich B.</p></li></ul>
<p class="answer">Wenn alles passt, reicht im Chat: „go“.</p>
</div></section>
</main>
<script>
{{
const $=s=>document.querySelector(s),$$=s=>[...document.querySelectorAll(s)];
const film=$('#film'),calm=matchMedia('(prefers-reduced-motion:reduce)').matches;
for(const w of $$('.wipe')){{const i=w.querySelector('input');i.addEventListener('input',()=>w.style.setProperty('--x',i.value+'%'))}}
// The film comes straight from its file. If the server does not hand out parts of it, the browser could not jump: then it is loaded whole.
let wish=null,parts=null,whole=false;
const set=()=>{{if(wish===null)return;film.currentTime=wish+0.01;film.play().catch(()=>{{}})}};
async function check(){{
  const c=new AbortController();
  try{{const r=await fetch('film.mp4',{{headers:{{Range:'bytes=0-1'}},signal:c.signal}});const ok=r.status===206;c.abort();return ok}}catch(e){{return true}}
}}
async function load(){{
  if(whole)return;whole=true;
  try{{const b=await(await fetch('film.mp4')).blob();film.addEventListener('loadedmetadata',set,{{once:true}});film.src=URL.createObjectURL(new Blob([b],{{type:'video/mp4'}}));film.load()}}catch(e){{whole=false}}
}}
film.addEventListener('error',load);
function go(t){{
  wish=t;film.scrollIntoView({{block:'center',behavior:calm?'auto':'smooth'}});
  if(film.readyState>0)set();else{{film.addEventListener('loadedmetadata',set,{{once:true}});film.load()}}
  parts??=check();parts.then(ok=>{{if(!ok)load()}});
}}
for(const b of $$('[data-t]'))b.addEventListener('click',()=>{{const a=$('audio');if(a)a.pause();go(+b.dataset.t)}});
const cells=$$('.strip button');
film.addEventListener('timeupdate',()=>{{const t=film.currentTime;for(const c of cells)c.setAttribute('aria-current',t>=+c.dataset.t&&t<+c.dataset.end)}});
$('audio').addEventListener('play',()=>film.pause());film.addEventListener('play',()=>$('audio').pause());
for(const b of $$('.steps button'))b.addEventListener('click',()=>{{for(const c of $$('.steps button'))c.setAttribute('aria-pressed',c===b);const i=b.querySelector('img');$('#big').src=i.getAttribute('src');$('#big').alt=i.alt}});
// How loud the music is, measured twenty times a second.
const LOUD={json.dumps(loud)},MARKS={json.dumps([[t, x] for t, x in MARKS], ensure_ascii=False)},SHOTS={json.dumps([[a, b, name] for (_, n, a, b, name, *_r) in SHOTS], ensure_ascii=False)};
const svg=$('#loud'),say=$('#say'),rest=say.textContent;
let geo=null;
function draw(){{
  const w=svg.clientWidth,h=svg.clientHeight,top=34,bottom=h-22;if(!w)return;
  const x=t=>t/33*w,y=v=>bottom-(Math.max(-42,v)+42)/36*(bottom-top);
  const pts=LOUD.map((v,i)=>x(i/20).toFixed(1)+' '+y(v).toFixed(1));
  let s='<path d="M0 '+bottom+' L'+pts.join(' L')+' L'+w+' '+bottom+'Z" fill="#ffe2b3"/>';
  for(const [t] of MARKS)s+='<line x1="'+x(t)+'" x2="'+x(t)+'" y1="'+(top-6)+'" y2="'+bottom+'" stroke="#200804" stroke-width="2" opacity=".55"/>';
  let last=-99;
  for(const [t,n] of MARKS){{const at=x(t),wide=n.length*7.4;if(at<last+10||at+wide>w){{continue}}s+='<text x="'+at+'" y="18">'+n+'</text>';last=at+wide}}
  for(let t=0;t<=30;t+=5){{const at=x(t),end=at+18>w;s+='<text x="'+(end?w:at)+'" y="'+(h-4)+'" text-anchor="'+(end?'end':t?'middle':'start')+'">'+t+' s</text>'}}
  s+='<line id="hair" y1="'+top+'" y2="'+bottom+'" stroke="#200804" stroke-width="2" visibility="hidden"/>';
  svg.innerHTML=s;geo={{w}};
}}
const watch=new ResizeObserver(draw);watch.observe(svg);
svg.addEventListener('pointermove',e=>{{if(!geo)return;const r=svg.getBoundingClientRect(),t=Math.min(32.8,Math.max(0,(e.clientX-r.left)/geo.w*33)),hair=svg.querySelector('#hair');hair.setAttribute('x1',t/33*geo.w);hair.setAttribute('x2',t/33*geo.w);hair.setAttribute('visibility','visible');
  const s=SHOTS.find(s=>t>=s[0]&&t<s[1]),v=LOUD[Math.min(LOUD.length-1,Math.round(t*20))];say.textContent=t.toFixed(1).replace('.',',')+' s, '+(s?s[2]:'Ausklang')+': '+(v<-40?'still':v<-26?'sehr leise':v<-20?'leise':v<-14?'mittel':'laut')}});
svg.addEventListener('pointerleave',()=>{{const h=svg.querySelector('#hair');if(h)h.setAttribute('visibility','hidden');say.textContent=rest}});
svg.addEventListener('click',e=>{{const r=svg.getBoundingClientRect(),t=(e.clientX-r.left)/geo.w*33;if(t<30.4)go(t)}});
}}
</script>
</body>
</html>
'''
open("page/index.html", "w").write(page)
print(len(page), "bytes")
