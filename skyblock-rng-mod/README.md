# RNG Drop FX

Fabric-Mod für **Minecraft 26.2**, die seltene RNG-Drops auf **Hypixel SkyBlock** feiert: Banner-Animation mit echtem Item-Bild, Lichtstrahlen, Konfetti, Partikel um den Spieler und ein eigener Sound-Jingle. Die größten Drops bekommen eine kleine **Cutscene** oder, im **Movie Mode**, einen ganzen Kurzfilm mit Vorspann, Kamerafahrt und Abspann. Ender-Drachen-Loot spielt das Glücksspiel **Dragon Crash** bis 100x (die Pearlescent Dye sogar 120x bis 1000x), bei dem ein ganzer Ender-Drache die Kurve entlangfliegt, eingeleitet von deinen gesetzten Summoning Eyes. Ein Crystal-Nucleus-Run bekommt ein **Plinko-Brett**, große Dungeon-Drops drehen eine **Slotmaschine**, beim **Voidgloom Seraph** läuft ein kurzer **Actionfilm** mit Handkamera, Zeitlupe und Film-Look, bis ihn die Ferocity zerreißt, beim **Revenant Horror** fällt in 3D eine **Guillotine**, gegen die **Tarantula Broodfather** springst du in ihrer Höhle selbst an, bis dein Drop aus einem leuchtenden **Kokon** platzt, gegen den **Inferno Demonlord** rollt ein brennender **Teufelswürfel** über seinen Altar, und nach einer 6 vielleicht noch einer, ein **Scatha** wird Teil für Teil **gesnipt**, bis zum **Headshot**, und die Drops des **Wiki Tiki** spielen den **Tiki-Tiki-Turm**, auf Wunsch mit deinem eigenen Song. Beim **Phoenix Pet** wird es Nacht, während ein brennender Phönix durchs Bild fliegt; auf Wunsch entsteht in einem halbminütigen 3D-Film aus seiner Glut eine **Singularität**, aus deren Explosion er Block für Block neu geboren wird. Je seltener der Drop, desto größer die Show, und jede Animation zeigt, was der Drop wert ist. Pro Szene schaltest du jeden Drop, den sie kennt, einzeln an oder aus. Pro Bereich stellst du ein, ab wann eine Cutscene läuft, oder schaltest sie mit **Anti Downtime** ganz ab. Jede Animation kann als **Vollbild** laufen und den **Chat ausblenden**, damit dich die Chat-Zeile nicht spoilert. Alle Szenen lassen sich vorher im Menü ansehen, und alles lässt sich im Menü `/rngmation` an- und abschalten.

Die Mod läuft nur auf deinem Client. Sie liest den Chat und zeichnet Effekte lokal. Sie sendet nichts an den Hypixel-Server und automatisiert nichts. Für die Item-Bilder lädt sie, wenn erlaubt, die öffentliche Itemliste und Item-Bilder aus dem Internet (siehe [Item-Bilder](#item-bilder)).

## Bereiche

Jeder Bereich hat eigene Farbe, eigenes Icon, eigene Partikel und einen eigenen Akzent-Sound.

| Bereich | Beispiele |
|---|---|
| Slayer: Revenant Horror | Scythe Blade, Shredded Sinew, Warden Heart |
| Slayer: Tarantula Broodfather | Digested Mosquito, Primordial Eye |
| Slayer: Sven Packmaster | Overflux Capacitor, Soul of the Omega, Plasma Nucleus (Tier V) |
| Slayer: Voidgloom Seraph | Judgement Core, Big Brain III |
| Slayer: Inferno Demonlord | High Class Archfiend Dice, Subzero Inverter, Flame Dye |
| Slayer: Riftstalker Bloodfiend | McGrubber's Burger, Bubba Blister |
| Dungeons | Necron's Handle, Dark Claymore, Master Stars, Giant Killer VII |
| Kuudra | Wheel of Fate, Hellstorm Wand, Tentacle Dye |
| Diana | Minos Relic, Chimera, Crown of Greed, Minos Inquisitor (Spawn) |
| Angeln | Radioactive Vial, OUTSTANDING CATCH, Lord Jawbus (Spawn) |
| Trophäenfische | GOLD und DIAMOND |
| Mining | Divan's Alloy, Perfect Gemstones, Golden Goblin (Spawn) |
| Garden | Fermento, Burrowing Spores, RARE CROP, Pest-Drops |
| Haustiere | PET DROP (Stufe nach Seltenheitsfarbe und Drop-Chance; die Mindest-Stufe gilt für Pets nicht) |
| Das End | Summoning Eye, Protection VII, Special Zealot (Spawn), Drachen-Drops |
| Crimson Isle | Vicious III, Counter-Strike V, Vanquisher (Spawn) |
| The Rift | Drops in der Rift |
| Shards | Attribut-Shards aus Charm, Jagd, Bossen und Truhen; ab 3.8 standardmäßig aus (der Reiter Shards ist zum Nachschlagen) |
| SkyBlock | alles andere, z. B. Dyes und Recombobulator |

**Seltene Seekreaturen** zählen nur, wenn du sie selbst an der Angel hast. Jede hat eine eigene Chat-Zeile, die nur der Angler sieht, etwa `A Reindrake forms from the depths.` Die Meldung an die ganze Lobby (`WOAH! [MVP+] <Name> summoned a Reindrake from the depths!`) und Fänge anderer ignoriert die Mod.

### Drop-Pools (Stand Dezember 2026, SkyBlock 0.28)

Die bekannten Items kommen aus den Drop-Tabellen des offiziellen [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki): alle sechs Slayer (mit dem neuen Tier-V-Wolf), die Belohnungstruhen von Floor I bis VII und Master Mode, Kuudras bezahlte Truhe, Diana, alle Seekreaturen, der Crystal Nucleus, Pests, End, Crimson-Isle-Minibosse und die Rift. Ein bekanntes Item hebt die Stufe der Animation mindestens auf diesen Wert:

| Chance | Stufe |
|---|---|
| 2 % und mehr | Selten |
| ab 0,5 % | Sehr selten |
| ab 0,15 % | Extrem selten |
| ab 0,025 % | Pray RNGesus |
| darunter und jede Dye | RNGesus Incarnate |

- Slayer zählen pro Boss (höchste Stufe, die das Item droppt), Dungeons pro Run mit der halben Chance der besten Truhe, Kuudra pro bezahlter Truhe, der Nucleus pro Bündel. Bei Diana und beim Angeln zählt zusätzlich, wie oft das Monster kommt (Chance × Anteil × 5). Der Necron's Handle bleibt RNGesus Incarnate, wie Hypixels eigene Meldung.
- **Trial of Scorpius:** Die Bücher der Darker Auctions droppen jetzt woanders und gehören zu diesem Bereich: Big Brain III (Voidgloom Tier III und IV), Sharpness VII (Inferno Demonlord Tier IV), Giant Killer VII (Master Mode Floor VI, Bedrock-Truhe), Vicious III (Barbarian Duke X) und Counter-Strike V (Mage Outlaw) auf der Crimson Isle, Protection VII (End Stone Protector), Power VII (Superior Dragon). Growth VII gibt es im Safari-Essenz-Shop, Midas Staff und Hegemony Artifact in der normalen Dark Auction; das sind keine Drops. Die Plasma Nucleus droppt jetzt vom Wolf Slayer Tier V.
- **Nie ein Drop:** Das Spirit Sceptre wird aus Spirit Wings gecraftet; keine Truhe und kein Mob droppt es. Eine Zeile mit dem Spirit Sceptre spielt deshalb nie eine Animation. Dasselbe gilt für den Enrager (nicht mehr erhältlich) und die Dwarven Handwarmers (geschmiedet).
- Umbenannt: Shard of the Shredded heißt jetzt Shredded Sinew, Grizzly Bait ist bei Sven die Grizzly Salmon, Guardian Lucky Claw ist ein Guardian Lucky Block.

Den Bereich erkennt die Mod in dieser Reihenfolge:

1. an der Art der Meldung (PET DROP, CATCH, CROP, TROPHY FISH, Spawn),
2. an bekannten Items,
3. an der aktiven Slayer-Quest in der Sidebar,
4. am Ort aus Sidebar und Tab-Liste.

## Stufen

| Stufe | Effekte |
|---|---|
| Selten | Banner, kurzer Sound, Partikel-Helix |
| Sehr selten | + Randleuchten, Konfetti, Arpeggio |
| Extrem selten | + Bildschirmblitz, Lichtstrahlen, Totem-Fontäne, größerer Banner |
| Pray RNGesus | + Wackeln, Feuerwerk über dem Kopf, Konfetti-Regen, Totem-Item-Animation |
| RNGesus Incarnate | + Regenbogen-Schrift, Portal-Säule, mehrere Blitze, End-Portal-Sound |

Die Stufe kommt aus den Wörtern der Hypixel-Meldung (RARE, VERY RARE, CRAZY RARE, PRAY RNGESUS, INSANE, ...). Bekannte Top-Items heben die Stufe an. Ein Judgement Core bekommt also immer die große Animation.

Ab „Sehr selten“ baut sich der Banner erst auf: Wo er gleich erscheint, sammelt sich ein Licht in der Farbe der Stufe, Funken werden hineingezogen und eine Linie wächst auf Bannerbreite. Du siehst also zuerst, wie selten der Drop ist, und erst dann, was es ist. Der Aufbau dauert so lange wie der Anstieg des Sounds (bis knapp eine Sekunde), der Banner springt genau auf dem Treffer des Sounds auf, mit einem Ring, der nach außen läuft, und einem Lichtstreifen, der einmal über den Banner zieht. Mit dem Sound-Stil „Klassisch“ und bei „Selten“ erscheint der Banner sofort.

## Sounds

Unter Animationen → Sounds wählst du, wie ein Drop klingt. Alle Klänge sind Minecraft-Sounds, nur du hörst sie, und sie folgen den Lautstärkereglern des Spiels.

| Stil | Klang |
|---|---|
| Kristall (Standard) | Amethyst- und Glockenspiel-Töne steigen an, kurze Pause, dann ein Glocken-Akkord auf klingendem Amethyst, ab „Pray RNGesus“ mit tiefem Schlag, danach hohe Töne, die ausklingen |
| Klassisch | die Jingles der früheren Versionen |
| Arcade | Chiptune: schnelle Läufe und Arpeggien auf dem Bit-Notenblock, Trommel unter dem Treffer, für die zwei höchsten Stufen eine kurze Siegesschleife |
| Orchester | Trommelwirbel, der anschwillt, dann Harfe, Flöte, Glocken und Blech, für die höchsten Stufen mit Schlusskadenz |

Je seltener der Drop, desto länger steigt der Sound an; kleine Drops bleiben kurz. In den Cutscenes landet der Treffer genau auf dem Einschlag des Items, im Banner auf dem Aufspringen, in der Dye-Animation auf dem Farbklecks. Auch der Reveal in jeder Szene (Totem-Sound plus Akkord) folgt dem Stil. Die **Hörprobe** im selben Reiter spielt jede Stufe und den Reveal zum Anhören, die Balken der Taste tanzen dabei.

## Menü

`/rngmation` (oder `/rngfx menu`) öffnet das Einstellungsmenü, ebenso die **rechte Umschalttaste** (änderbar unter Optionen → Steuerung → RNG Drop FX → „RNG-Drop-FX-Menü öffnen“) und der Knopf **„RNG Drop FX“ oben links im Pausemenü und in den Optionen** (abschaltbar unter Allgemein → „Knopf im Pausemenü“). Mit der Mod **Mod Menu** (ab 20.0 für Minecraft 26.2) führt auch der Knopf „Konfigurieren“ bei RNG Drop FX dorthin. Das geht auch im Titelbild, bevor du einer Welt beigetreten bist; weil das Spiel dann seine Items noch nicht kennt, stehen in der Seitenleiste solange Punkte in der Farbe des Reiters. Es ist komplett selbst gezeichnet, im Stil moderner SkyBlock-Clients: dunkles Navy-Fenster mit weichem Schatten, Seitenleiste mit Reitern, Einstellungen als Karten mit Titel und Erklärung, animierte Schalter, Schieberegler und Auswahlfelder. Der Hintergrund wird weichgezeichnet. Änderungen werden beim Schließen gespeichert.

- **Suche:** einfach lostippen (oder `Strg+F`). Gesucht wird über alle Reiter. `Esc` leert die Suche, ein zweites `Esc` schließt das Menü.
- **Bedienung:** Klick auf eine Zeile schaltet sie um. Bei Auswahlfeldern geht die linke Hälfte zurück, die rechte vor (Rechtsklick: zurück). `↑`/`↓` wechseln den Reiter, `Bild↑`/`Bild↓` und das Mausrad scrollen.
- **Sprache:** Ganz oben unter Allgemein wechseln die Knöpfe „Deutsch“ und „English“ sofort alle Texte der Mod, egal welche Sprache Minecraft hat.
- **Mauszeiger:** Auf manchen Rechnern bleibt der Zeiger des Systems im Spiel unsichtbar. Darum zeichnet die Mod in jedem Fenster des Spiels einen eigenen, einen kleinen weißen Pfeil mit dunklem Rand (über Textfeldern ein dünner Strich), und blendet den des Systems so lange aus. Er folgt der Bildrate des Spiels. Ausschalten: Mod Menu → RNG Drop FX → Konfigurieren (oder das Menü der Mod) → Allgemein → „Eigener Mauszeiger“, oder `/rngfx cursor off`.
- **Schnelltest:** „Test-Drop“ und „Demo“ unten in der Seitenleiste.
- **Animationen:** Beim Reiterwechsel wischt die neue Seite wie ein Blatt von der Seite des Reiters herein, die alte gleitet weg und dunkelt ab; die Karten steigen nacheinander auf, der Titel unterstreicht sich. Der Reiter-Marker federt mit leichtem Nachschwingen und streckt sich in Bewegungsrichtung. Schieberegler gleiten zum neuen Wert, der Knopf wächst unter der Maus und zeigt den Wert in einer Blase. Auswahlfelder wischen den alten Wert hinaus und den neuen herein. Schalter füllen sich, der Knopf zieht sich beim Umschalten lang. Knöpfe zeigen eine Welle, wo geklickt wurde, und Zeilen unter der Maus bekommen einen Akzentbalken.
- **Gruppen:** Die Seitenleiste beginnt mit der Startseite; darunter stehen acht Gruppen: Animationen, Szenen (eine Seite pro Mob), Gebiete (eine Seite pro Gebiet mit RNG-Drops), Sammlung, Profit, Waypoints, Anzeige und Werkzeuge. Nur die Gruppe der offenen Seite ist aufgeklappt, die anderen sind zu; beim Wechsel klappt die eine weich zu und die andere auf, eine dünne Linie in der Farbe der Gruppe verbindet ihre Seiten. Ein Klick auf eine Gruppe öffnet die Seite, die du dort zuletzt offen hattest. Neben dem Titel jeder Seite steht ihre Gruppe als kleines Schild. `↑`/`↓` gehen über alle Seiten, auch über die Gruppen hinweg.
- In kleinen Fenstern zeigt die Seitenleiste nur Symbole (die Gruppe als Symbol, der Name als Tooltip). Passt die größte Gruppe nicht hinein (kleines Fenster, große GUI-Skalierung), rücken die Reiter enger zusammen; reicht das nicht, scrollt die Seitenleiste mit dem Mausrad, und der offene Reiter ist immer zu sehen.
- **Texte:** Jede Einstellung zeigt ihren ganzen Text und alle Knöpfe, in jeder Fenstergröße und GUI-Skalierung, auch bei 1080p mit der automatischen: Eine längere Erklärung rutscht unter Titel und Schalter, Knöpfe brechen in eine zweite Zeile um.

| Gruppe | Reiter | Inhalt |
|---|---|---|
| Start | | deine Zahlen, die letzten Drops, schnelle Wege zu den wichtigsten Seiten, Neues in dieser Version, nützliche Schalter |
| Animationen | Allgemein | Sprache der Mod, Mod an/aus, eigener Mauszeiger, nur auf Hypixel, Mindest-Stufe, Totem ab Stufe, Banner-Größe und -Höhe, Dauer, Vollbild und Chat aus pro Animation, Chat-Mitschnitt |
| | Effekte | Banner, Bildschirm-Blitz, Lichtstrahlen, Rand-Leuchten, Wackeln, Konfetti, Welt-Partikel, Totem-Animation, seltene Spawns, GOOD CATCH, Trophäenfisch-Rang |
| | Sounds | Sound-Stil (Kristall, Klassisch, Arcade, Orchester), Hörprobe für jede Stufe und den Reveal, Sounds an/aus, Lautstärke, Totem-Sound, Fanfare |
| | Cutscenes | Vorschau-Bühne mit allen Szenen, Cutscenes an/aus, ab welcher Stufe, Kinobalken an/aus (für alle Filme, ab Werk aus), Kamera-Fahrt, Movie Mode mit allen Teilen einzeln, Test-Knöpfe |
| | Bereiche | jeden der 19 Bereiche einzeln an/aus, alle an/aus, Shards ab Seltenheit; Cutscenes pro Bereich mit Anti Downtime |
| | Bilder | Quelle der Item-Bilder, Downloads an/aus, Bilder neu laden, Status und Vorschau |
| Szenen | Ender-Drache | Dragon Crash, Summoning-Eye-Regel, Crash ab Wert, Drops pro Szene, Vorschau, Test-Knöpfe |
| | Phönix, Dungeons, Voidgloom, Revenant, Tarantula, Inferno, Scatha, Tiki Tiki | jede Szene auf ihrer eigenen Seite: an/aus, ab welcher Stufe, Drops pro Szene, Vorschau direkt im Menü, Test-Knöpfe |
| | Plinko | Nucleus-Plinko an/aus, Jackpot-Animation, Stift-Klicks, Test-Knöpfe |
| | Dyes | Dye-Animation an/aus, Aussehen (Kopf oder Flasche), Totem-Animation (aus, Totem-Flug, voll), Ausprobieren |
| Gebiete | Sven, Riftstalker, Kuudra, Crimson Isle, Zealots, Diana, Angeln, Trophy Fish, Mining, Garden, The Rift, Haustiere | Schild „Vorsicht, in Planung!“, solange das Gebiet keine eigene Szene hat; Drops an/aus, ab wann eine Cutscene läuft, die bekannten Drops (ein Klick testet sie) |
| Sammlung | Trophäen | das Sammelalbum: eine Seite pro Event, ein Sticker pro Drop |
| | Clips | deine Clips als Karten, Clip-Aufnahme, Clips pro Item, Mikrofon, MP4-Export |
| | Shards | Shard-Lexikon zum Nachschlagen: Suche, Filter nach Bereich, Stat und Seltenheit, Effekt und Fundorte jedes Shards |
| Profit | Tracker | eigener Tracker (starten, pausieren, abschließen, unter Namen speichern), der Tracker, der gerade zählt, als Tabelle, Einstellungen |
| | Bereiche | alle 24 Bereichs- und Slayer-Tracker mit Gesamtwert, Sitzungen, an/aus, Sitzung beenden, zurücksetzen |
| | Gespeichert | deine gespeicherten Tracker mit allen Items, löschen |
| Waypoints | | deine Routen und Orte: Region, Punkte, Farbe, Aufnahme, Codes; Aussehen in der Welt |
| Anzeige | HUD | Feuer im Bild (No Fire: Normal, Tief, Aus), HUD-Editor (alles verschieben und vergrößern), SkyBlock-Sidebar im Menü-Stil, ganzes Inventar auf dem Bildschirm, Statusleiste mit FPS, Ping und TPS (einzeln), eigene Hotbar mit Animation |
| | Enchants | Verzauberungen auf dem höchsten Level und eine Stufe darunter, jede mit eigenen Farben, Effekt und Bewegung, mit Vorschau |
| | Dein Name | Farben, Effekte und Bewegung für Name, Rang und Level, Zeichen daneben, wo der Look gilt |
| | Mod-Nutzer | Zeichen und Schrift anderer Spieler mit der Mod, eigene Schrift teilen, Freunde per Code |
| | Design | Akzentfarbe, eigene Farbe, bunte Bereiche, Regenbogen-Akzent, HUD im Menü-Design, Schrift im Menü, Hintergrund-Unschärfe, Live-Vorschau |
| Werkzeuge | Item-Planer | was deinem Item zum Maximum fehlt: jede Verzauberung, jeder Stern, Edelstein und jedes Teil mit Preis, billigster nächster Schritt, Einkaufsliste |
| | Schmiedeplan | was ein Item der Forge braucht: Zwischenstücke, Grund-Ressourcen, Bestand, Preis und Zeit |
| | Werkzeuge | Don-Expresso-Warnungen, Bazaar-Schutz, Checklisten |
| | Befehle | eigene Befehle auf Tasten, mit Strg/Shift/Alt, Warnung bei doppelt belegten Tasten |
| | Leistung | live gemessen: wie viel die Mod von jedem Frame braucht, Verlauf der letzten Frames, jeder Teil einzeln, Speicher |
| | Profile | Einstellungen über alle Instanzen und Versionen behalten, Profil-Code kopieren, Code importieren mit Rückgängig, gespeicherte Profile |

### Design und Akzentfarbe

Die Akzentfarbe färbt Menü und HUD: Schalter, Regler, Knöpfe, die Leuchtlinie oben an Banner und Plinko-Brett, den Zeitbalken und die Cutscene-Balken. Die Seltenheit eines Drops behält ihre eigene Farbe (Überschrift, Lichtstrahlen, Konfetti), damit man sie weiter sofort erkennt.

- **10 Vorlagen:** Saphir (Standard), Violett, Orchidee, Rosé, Koralle, Bernstein, Smaragd, Petrol, Himmel, Silber.
- **Eigene Farbe:** Regler für Farbton, Sättigung und Helligkeit, oder einen Hex-Code eintippen bzw. mit `Strg+V` einfügen.
- **Regenbogen-Akzent:** die Farbe wandert langsam durch alle Farbtöne.
- **HUD im Menü-Design:** aus = der alte, bunte Banner-Stil.
- **Schrift im Menü:** Glatt (Standard, [Inter](https://rsms.me/inter/), für jede GUI-Größe von 2 bis 8 eigens gezeichnet und darum immer scharf; SIL Open Font License 1.1, der Lizenztext liegt bei) oder Pixel (die Schrift von Minecraft). Mit der glatten Schrift sind auch Ecken, Kreise und Farbverläufe glatt, mit der Pixel-Schrift haben sie Stufen. Bei GUI-Größe 1 gilt immer die Pixel-Schrift.
- **Bunte Bereiche** (Standard an): Jeder Reiter hat seine eigene Farbe, z. B. Trophäen gold, Werkzeuge mint, HUD blau, Shards türkis, Befehle orange, Effekte pink, Cutscenes violett, Bereiche grün, Profile lachsrot. Beim Reiterwechsel blendet das ganze Fenster in die neue Farbe über: Schalter, Regler, Knöpfe, Abschnittstitel, Kartenrahmen und die Leuchtlinien. Hinter den Symbolen der Seitenleiste sitzen kleine Kacheln in der Farbe ihres Reiters, die Leuchtlinien laufen in eine zweite, passende Farbe über, und der Hintergrund bekommt oben und unten einen Farbschimmer. Auch HUD-Teile, Banner und der HUD-Editor (jeder Teil in seiner Farbe) nutzen die zweifarbigen Linien. Der Reiter Design zeigt weiter die gewählte Akzentfarbe; aus = überall die Akzentfarbe.

Aus der Akzentfarbe werden automatisch eine kräftigere Variante (für Knöpfe) und eine helle Variante (für ausgewählten Text) berechnet. Beide bleiben bei jeder Farbe lesbar; das prüft ein Unit-Test.

### Farben, Effekte und Bewegung für Text

Dein Name und die Verzauberungen haben denselben Baukasten. Jeder Text (Name, Rang, Level, Max-Verzauberung, eine Stufe darunter) hat sein eigenes Aussehen:

- **Farben:** eine bis fünf, als Verlauf über die Buchstaben. 12 Vorlagen (Eis, Feuer, Gift, Amethyst, Gold, Ozean, Sonnenuntergang, Bonbon, Galaxie, Polarlicht, Blut, Regenbogen) oder eigene, mit Farbfeld, Farbton-Leiste und Hex-Code.
- **Effekt:** Ruhig, Welle (der Verlauf läuft durch), Puls (dunkel und hell), Regenbogen, Glanz (ein Licht läuft darüber), Blitz, Funkeln.
- **Bewegung:** Keine, Wellen, Hüpfen, Zittern, Glitch, Herzschlag. Die Buchstaben bewegen sich höchstens zwei, drei Pixel, der Text bleibt lesbar.
- **Tempo** von 0 (steht still) bis 3, dazu **Fett**, **Kursiv** und **Unterstrichen**.

Jede Kachel zeigt ihren Effekt live in deinen Farben. Die Effekte laufen überall, wo Minecraft Text zeichnet, ohne dass der Text dafür neu gebaut wird.

### Dein Name

Anzeige → **Dein Name** gibt deinem Namen ein eigenes Aussehen, im Chat (Nachrichten, Beitritte, Tode, Erwähnungen) und in der Tab-Liste.

- **Rang** (`[MVP+]`) und **Level** (`[283]`) bleiben normal, laufen mit dem Namen mit oder bekommen ihr eigenes Aussehen.
- **Zeichen** vor und hinter dem Namen, z. B. ein Stern oder ein Herz.
- **Auch in Item-Texten und über Köpfen** (Standard an): überall, wo dein Name steht, zum Beispiel als Verkäufer im Auktionshaus.
- **Eigenes Namensschild in F5:** zeigt deinen Namen über deinem Kopf, wenn du dich von außen ansiehst.
- Die Vorschau zeigt den Namen groß und eine Chatzeile, wie andere sie sehen und wie du sie siehst.
- Nur ganze Namen werden gefärbt (`Lost_Linus2` ist nicht `Lost_Linus`); der Rest der Zeile behält Farben, Hover und Klicks.
- **Wer es sieht:** Hypixel schickt allen deinen normalen Namen. Andere sehen deine Schrift nur, wenn sie diese Mod haben und du sie teilst, siehe [Andere Spieler mit der Mod](#andere-spieler-mit-der-mod). Die Drop-Erkennung liest jede Zeile, bevor sie eingefärbt wird.

### Andere Spieler mit der Mod

Anzeige → **Mod-Nutzer**. Hinter dem Namen jedes Spielers, der die Mod auch hat, steht ein kleiner blauer Stern, und sein Name hat die Schrift, die er sich unter „Dein Name“ ausgesucht hat: Farben, Effekt, Bewegung, Rang, Level und Zeichen. Beides gilt im Chat, in der Tab-Liste und über Köpfen und lässt sich einzeln abschalten.

Hypixel leitet zwischen Mods nichts weiter. Deshalb gibt es zwei Wege, sich zu finden:

- **Gemeinsame Liste:** „Meine Schrift teilen“ setzt dich auf die Liste aller Mod-Nutzer (die Mod fragt einmal im Chat, vorher wird nichts geschickt). Geteilt werden nur Minecraft-Name, Konto-ID und das Aussehen deines Namens. Ausschalten nimmt dich wieder herunter, nach 30 Tagen ohne Spielen verschwindest du von selbst. Jede Karte ist mit dem Chat-Schlüssel deines Minecraft-Kontos unterschrieben, niemand kann also eine Schrift für jemand anderen eintragen. Die Mod lädt immer die ganze Liste; wen du triffst, erfährt niemand. Der Server dafür liegt in [`server/`](server/README.md). **Solange er nicht eingerichtet ist, steht im Menü „Es gibt noch keine gemeinsame Liste“, und es geht nur per Code.**
- **Freunde per Code:** „Meinen Code kopieren“ und dem Freund schicken, seinen Code kopieren und „Code aus der Zwischenablage“ klicken. Das geht ganz ohne Server. Ändert jemand seine Schrift, braucht er einen neuen Code. Gespeichert in `.minecraft/config/rngdropfx-friends.json`.

Eine Karte kann keinen Text enthalten, nur Farben und Auswahlen. Was jemand im Chat schreibt, bleibt unverändert; der Stern steht nur beim Absender. Heißt ein Spieler wie ein normales Wort („Bank“, „Mage“), zählt das Wort nur hinter einem Rang, einem Level oder einem Kanal, oder solange er in deiner Lobby ist.

### Verzauberungen im Item-Text

Anzeige → **Enchants** hebt zwei Stufen hervor, jede mit eigenem Aussehen und eigenem Schalter:

- **Höchste Stufe**, z. B. „Critical VII“ (ab Werk Regenbogen).
- **Eine darunter**, z. B. „Critical VI“ (ab Werk orange). So siehst du sofort, was fast fertig ist.

Niedrigere Level und der Rest des Textes bleiben, wie der Server sie schickt. Ultimates zählen auf Wunsch nicht mit. Es gilt für jedes Item mit Verzauberungen, auch in Truhen und im Auktionshaus. Das höchste Level kommt aus derselben Liste wie beim [Item-Planer](#item-planer); Efficiency V ist bei einer Axt Maximum, bei einem Bohrer erst X. Nur du siehst die Farben.

Beides gilt auch, wenn die Mod [Iconographic](https://modrinth.com/mod/iconographic) den Item-Text umbaut: Namen und Level-Schilder laufen dort im gewählten Aussehen, auch mit Hintergrund hinter den Namen, dazu der Titel verzauberter Bücher. Was Maximum ist, sagt in diesem Fall Iconographic. Getestet mit Version 1.0.0-beta.7 für Minecraft 26.2.

## Cutscenes

Ab **Pray RNGesus** (einstellbar) läuft statt des Banners eine kurze Kino-Szene von 6 bis 8 Sekunden: Die Welt wird abgedunkelt (mit eingeschalteten Kinobalken fahren auch diese ein), ein Lichtkegel fällt von oben. Das Item steigt drehend von unten auf und schlägt mit Blitz, Schockwelle und Konfetti in der Mitte ein. Danach wird die Überschrift und der Item-Name Buchstabe für Buchstabe getippt, während Lichtstrahlen und Ringe um das Item kreisen.

Die Cutscene ändert nur die Anzeige. Die Kamera bleibt, wie sie ist, außer du schaltest „Kamera-Fahrt“ ein: Dann dreht sie in die Frontansicht und danach zurück. Das ist im Kampf riskant und darum standardmäßig aus. `/rngfx stop` oder die Überspringen-Taste (Rücktaste) bricht eine Cutscene ab.

### Movie Mode

Mit **Movie Mode** (Menü → Cutscenes) wird aus der Cutscene ein Kurzfilm von etwa 20 Sekunden:

1. **Abblende**: Das Bild blendet in einen Abendhimmel in der Farbe des Drops über. Mit eingeschalteten Kinobalken fahren diese im Format 2,39:1 ein.
2. **Vorspann**: „RNGesus präsentiert“ und „Ein Film von“ mit deinem Namen in gesperrter Schrift auf dem Abendhimmel, mit Filmkorn, Staub und leichtem Flackern.
3. **Countdown**: der klassische Filmvorlauf 3-2-1 mit Fadenkreuz, Ringen und umlaufendem Zeiger, dazu Projektor-Ticken und Piepton.
4. **Enthüllung**: harter Schnitt in die Welt. Die Kamera kreist in der Dritte-Person-Ansicht um dich, fährt zuerst nah heran und hebt sich dann wie ein Kran. Das Item steigt auf und schlägt mit einem anamorphen Lens-Flare ein, die Überschrift bekommt eine chromatische Aberration (Rot/Cyan-Versatz). Die Partikel entstehen um dich herum, damit die Kamera sie von außen sieht.
5. **Abspann**: Item mit Bild, Seltenheit in Sternen, „In der Hauptrolle“ (du), Drehort (der Bereich), Regie (RNGesus), Glücksbonus, Drop-Nummer. Dazu läuft eine kleine Harfen-Melodie. Am Ende steht „ENDE“ in der Mitte.
6. **Aufblende**: Das Bild geht kurz in den Abendhimmel, die Kamera springt in deine alte Ansicht zurück, dann ist das Spiel wieder da.

Während des Films sind Hotbar, Herzen, Fadenkreuz, Scoreboard und Chat ausgeblendet. Die Spielerliste (Tab), Untertitel und der Chat bei offenem Chatfenster bleiben sichtbar. Bewegen und Umsehen funktionieren die ganze Zeit; die Kamera ändert nur, von wo aus du zusiehst. Drückst du F5 in die Ego-Ansicht, bleibt die Kamera dort.

Sicherheit im Kampf:

- **Überspringen**: Die Rücktaste beendet den Film mit einer kurzen Abblende. Die Taste änderst du unter Optionen → Steuerung → RNG Drop FX.
- **Bei Schaden abbrechen** (Standard an): Ein Treffer beendet den Film sofort.
- Kommt während des Films ein weiterer Drop, entfallen Vorspann und Abspann, und der Film endet nach der Enthüllung.

Jeder Teil lässt sich einzeln abschalten: Vorspann und Countdown, Abspann, Kamerafahrt, HUD ausblenden, Film-Look (Korn, Vignette, warme Farben) und der Abbruch bei Schaden. Testen geht mit `/rngmation movie`, `/rngmation movie rngesus_incarnate` oder den Knöpfen unter „Film ansehen“, auch wenn Movie Mode aus ist.

Die Kamerafahrt braucht einen kleinen Client-Mixin auf die Kamera (`CameraMixin`). Er greift nur, solange ein Film läuft und die Dritte-Person-Ansicht aktiv ist; sonst bleibt die Kamera unverändert.

### Cutscenes pro Bereich und Anti Downtime

Im Menü unter **Bereiche → Cutscenes pro Bereich** stellst du für jeden Bereich ein, ab welcher Stufe dort eine Cutscene läuft:

- **Standard**: wie die globale Einstellung „ab welcher Stufe“ im Reiter Cutscenes.
- **Selten** bis **RNGesus Incarnate**: ab dieser Stufe, nur in diesem Bereich.
- **Anti Downtime**: hier nie eine Cutscene, nur das Banner. So kostet ein Drop keine Zeit, etwa in Dungeons oder beim Slayer-Grind.

„Alle Bereiche setzen“ stellt alle auf einmal auf Standard oder Anti Downtime. Der Schalter „Cutscenes“ bleibt der Hauptschalter: Ist er aus, läuft nirgends eine.

### Vorschau im Menü

Oben im Reiter Cutscenes steht eine kleine Bühne in der Form deines Spielfensters. Dort spielen Cutscene, Film, Phönix, Dragon Crash (100x, 75x oder Zufall), Dungeon-Slots, Voidgloom, Revenant (Kopf ab oder grüne Soße), Tarantula (drei Drops mit verschieden hellem Kokon), Inferno (auf seiner Seite alle vier Ausgänge des Würfelwurfs), Scatha und Tiki-Turm direkt im Menü, mit Ton und Fortschrittsbalken. Im Spiel passiert dabei nichts: keine Kamerafahrt, kein ausgeblendetes HUD, keine Partikel. „Stopp“ beendet die Vorschau, beim Schließen des Menüs endet sie von selbst. Die Test-Knöpfe weiter unten spielen die Szenen dagegen echt im Spiel.

## Dragon Crash

Ender-Drachen-Loot spielt das Glücksspiel **Crash**: Ein Ender-Drache fliegt eine steigende Kurve entlang, der Multiplikator klettert ab 1,00x, bis die Kurve crasht. Der Crash-Punkt ist der Wert des Loots: Je seltener der Drop, desto höher steigt es. Danach wird der Loot enthüllt. Eine Runde bis 100x dauert etwa 22 Sekunden, mit Augen-Intro bis zu 26, beim Dye bis etwa 28 (mit Intro 32); das passt, weil der Drache ohnehin einen Cooldown hat.

1. **Summoning Eyes**: Der Altar mit acht End-Portal-Rahmen erscheint, deine eigenen Augen leuchten nacheinander auf, jedes mit einem Klang. Von jedem Auge fließt ein Lichtstrahl in das Portal in der Mitte, das sich mit jedem Auge weiter öffnet. Darunter stehen die Zahl („3/8“) und die Loot-Qualität, die sie bringen (+100 pro Auge). Freie Punkte stehen für die Augen der anderen. Dauert je nach Zahl 1 bis 4 Sekunden.
2. **Einsatz**: Countdown mit Piepen (2,4 s).
3. **Flug**: Der Multiplikator wächst wie im echten Crash exponentiell und für jeden Loot gleich schnell (er verdoppelt sich etwa alle 1,9 s), damit man das Ergebnis nicht vorher sieht. Die Kurve leuchtet und wechselt fließend die Farbe, von Weiß über Türkis, Grün, Blau, Lila und Pink bis Gold und am Ende Regenbogen. Hinter ihr liegt ein End-Himmel, dessen Sterne umso schneller vorbeiziehen, je höher es geht; darunter ziehen End-Inseln mit Obsidiantürmen und ihren Kristallen vorbei und versinken, je höher er steigt. Der Drache ist aus Blöcken gebaut wie ein Wesen aus dem Spiel, mit groben Pixeln und scharfen Kanten. Er schlägt mit den Flügeln, umso schneller, je höher es geht, sein Schwanz pendelt, seine Augen glühen lila, und er neigt sich in die Steigung. Hinter ihm ziehen Flammen, Funken und Geschwindigkeitsstreifen her. Vor dem Start schwebt er am Nullpunkt. Die Achsen zoomen mit, das Ticken wird schneller. Bei 2x, 5x, 10x, 25x, 50x, 75x und 100x gibt es einen Ton, eine Markierung und einen kleinen Sprung der großen Zahl.
4. **Crash**: Blitz, zwei Schockwellen, Risse, Rauch und Trümmer; der Drache wird rot getroffen, faltet die Flügel, seine Augen erlöschen, und er überschlägt sich im Absturz, die Zahl zerfällt kurz in ihre Farbkanäle, ein „GECRASHT!“-Stempel knallt aufs Bild, Drachenbrüllen.
5. **Enthüllung**: drehende Lichtstrahlen, ein Rahmen in der Farbe des Loots, der Crash-Punkt als Plakette, Item-Bild (beim Ender Dragon das Pet-Bild), Name in Seltenheitsfarbe, Konfetti; ab 50x die Jackpot-Fanfare, ab 75x Regenbogen und Konfettiregen.

Rechts zeigt die **Loot-Leiter** alle Werte, jeden mit seinem Item-Bild, wie die Beuteliste neben dem Plinko-Brett. Eine Leiste daneben füllt sich mit dem Multiplikator, was die Kurve schon erreicht hat, leuchtet, und die nächste Stufe pulsiert. Über der Leiter stehen die letzten Crash-Punkte der Sitzung, über dem Graphen der Titel mit Glanz, und zwei Lichtfunken laufen um den Rand des Fensters.

| Loot | Crash bei |
|---|---|
| Pearlescent Dye | 120x bis 1000x |
| Ender Dragon (Legendary) | 100x |
| Power VII | 75x |
| Ender Dragon (Epic) | 50x |
| Dragon Horn | 25x |
| Aspect of the Dragons | 15x |
| Dragon Claw | 12x |
| Dragon Chestplate (jede Sorte) | 6x |
| Dragon Leggings | 5x |
| Dragon Scale | 4x |
| Dragon Helmet | 3,5x |
| Dragon Boots | 3x |
| Travel Scroll to Dragon's Nest | 2,5x |

Die Reihenfolge folgt der Loot-Qualität im [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/Ender_Dragon). Power VII gibt es laut Wiki seit dem [Update vom 7. Dezember 2026](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_7) nur vom Superior Dragon (1 %). 100x und 75x sind fest; kleinere Werte schwanken um bis zu 4 %, damit nicht jede Runde gleich endet. Alles über 100x gehört der Pearlescent Dye: Ihr Crash-Punkt wird jede Runde neu gezogen, zwischen 120x und 1000x, kleine Werte öfter als große. Dragon Fragments lösen keinen Crash aus. Ob das Pet Legendary oder Epic ist, erkennt die Mod an der Farbe des Namens (Gold = Legendary).

Gestartet wird die Animation, sobald der Loot am Boden liegt ([weiße Boxen](#weiße-boxen-um-loot)), oder ohne die Boxen, sobald du ihn aufhebst. Welchen Loot du bekommst, schreibt Hypixel [seit April 2022](https://hypixelskyblock.minecraft.wiki/w/Ender_Dragon) nicht mehr in den Chat. Der Chat sagt der Mod darum nur, dass ein Kampf läuft und wann er vorbei ist (`SUPERIOR DRAGON DOWN!`); danach achtet sie 5 Minuten lang auf Drachen-Items am Boden und auf neue in deinem Inventar. Was du aus einem Menü nimmst (Kiste, Auktionshaus, Wardrobe) oder schon hattest, zählt nicht. Dazu erkennt die Mod den Loot am Item-Namen in jeder Drop-Meldung, etwa `PET DROP! Ender Dragon` oder `RARE DROP! Dragon Claw`. Melden zwei Zeilen denselben Drop, zählt er einmal.

### Weiße Boxen um Loot

Der Loot eines Ender Dragons, der am Boden liegt, steckt in weißen Boxen mit Fragezeichen, und seine Animation startet sofort. Du musst also nichts aufheben und siehst vorher nicht, was gedroppt ist. Nach der Animation springen die Boxen auf. **Andere Drops bekommen nie eine Box**, ihre Animationen laufen wie bisher.

- Alles, was im selben Moment erscheint, kommt in eine Crash-Runde.
- Eine Box bekommen der Loot aus der Tabelle oben, Dragon Fragments und Dragon Essence. Liegen nur Fragmente da, springen die Boxen nach einem Moment ohne Animation auf. Ender Pearls bleiben ohne Box, weil sie auch von jedem Enderman kommen.
- Sagt ein Item in den ersten 25 Sekunden nach `DRAGON DOWN!` selbst nicht, was es ist, bekommt es auch eine Box, bis die Mod sein Namensschild gelesen hat. Die Schilder über den Boxen sind so lange verborgen.
- Die Mod hebt nichts auf. Das Item gehört dir erst, wenn du es einsammelst; dabei zählt es kein zweites Mal.
- Eine Box siehst du nur dort, wo du auch das Item sehen würdest, nie durch Wände.
- Weggeworfene Items und Pets anderer Spieler bekommen keine Box. Erkennt die Mod den Loot am Boden nicht, startet die Animation wie früher beim Aufheben.
- Keine Box bleibt länger als 90 Sekunden zu.

Ein- und ausschalten kannst du die Boxen im Menü unter „Ender-Drache“. Der Knopf „Boxen ausprobieren“ und `/rngfx lootbox` legen Beispiel-Loot vor dich, den nur du siehst.

Wie Hypixel den Loot genau hinlegt (als Item, auf einem Rüstungsständer, mit eigenem Schild), ist noch nicht in einem echten Kampf geprüft. Was am Boden lag und was die Mod daraus gemacht hat, steht in `/rngfx report` unter „Loot on the ground“.

### Summoning Eyes

Wie gut der Loot wird, hängt davon ab, wie viele Summoning Eyes du selbst gesetzt hast: Laut [Wiki](https://hypixelskyblock.minecraft.wiki/w/Ender_Dragon) bringt jedes Auge +100 Loot-Qualität, und die Pet-Chance steigt mit jedem Auge. Darum laufen Drachen-Animationen nur, wenn du in diesem Kampf mindestens ein Auge gesetzt hast. Der Drop wird trotzdem in der Statistik gezählt.

- Die Mod zählt die Zeilen `☬ <Name> placed a Summoning Eye! (N/8)` mit deinem Namen, auch mit Rang davor, und `☬ You placed a Summoning Eye!`. Bei `(8/8)` folgt `Brace yourselves!`; dann gilt der Altar als voll. Holst du ein Auge zurück, zählt es nicht mehr.
- Eine neue Runde beginnt mit `(1/8)` oder, falls diese Zeile fehlt, sobald die Zahl nach einem vollen Altar wieder sinkt. Deine Augen der alten Runde zählen dann nicht mehr.
- `SUPERIOR DRAGON DOWN!` beendet den Kampf: Deine Augen gelten noch 5 Minuten für den Loot. Fehlt die Zeile, gelten sie bis 30 Minuten nach dem vollen Altar, vorher bis 30 Minuten nach deinem letzten Auge. Wechselst du die Lobby oder verlässt den Server, wird gelöscht.
- Willst du die Animation auch ohne eigene Augen sehen, schalte im Menü (Szenen → Ender-Drache) „Nur mit eigenem Summoning Eye“ aus. Dann läuft der Crash ohne Augen-Intro. Der Menüpunkt darunter zeigt, wie viele Augen die Mod gerade zählt.

### Weitere Regeln

- Kommt während des Flugs weiterer Drachen-Loot, fliegt er in derselben Runde mit: Die Kurve steigt bis zum höchsten Wert, die anderen Drops stehen in der Enthüllung.
- Im Menü stellst du ein, ab welchem Wert ein Crash läuft (Standard: ab 1x, also immer). Kleinerer Loot zeigt das Banner. Darunter schaltest du jeden Loot einzeln an oder aus (siehe [Drops pro Szene](#drops-pro-szene)).
- Steht der Bereich The End auf Anti Downtime, zeigt Drachen-Loot nur das Banner.
- Die Rücktaste springt zum Crash, ein zweites Mal ans Ende.
- Testen: `/rngmation crash`, `/rngmation crash power_vii`, `/rngmation crash random 8` oder die Knöpfe im Menü. Die Zahl am Ende sind die Augen fürs Intro (1 bis 8); ohne Zahl nimmt der Test deine gezählten Augen oder 3.

## Phönix-Pet

Für das Phoenix Pet gibt es zwei Filme: den kurzen **Flug** (Standard) und die lange **Singularität**. Der Schalter „Langer Film: Singularität“ (Menü → Szenen → Phönix) wählt, welcher bei deinem Drop läuft. Ansehen kannst du beide jederzeit auf derselben Seite, ohne etwas umzustellen. In beiden fliegt derselbe Phönix aus 416 Blöcken.

### Flug

Findest du ein **Phoenix Pet**, wird es Nacht, am unteren Rand glüht es wie von Glut, und ein brennender Phönix fliegt in einem Bogen durchs Bild, mit schlagenden Flügeln, langem Schweif und Glut, die hinter ihm herabregnet. Danach sammelt sich das Feuer in der Mitte zu einem Feuerball, der aufflammt: Das Pet erscheint vor dem wiedergeborenen Phönix, darunter „Aus der Asche wiedergeboren“. Die ganze Szene dauert etwa 11 Sekunden; die Rücktaste beendet sie früher.

### Singularität

Der lange Film dauert rund 30 Sekunden und ist echtes 3D. Das Spiel rechnet jedes Bild live, so scharf wie dein Fenster und so flüssig wie deine Bildrate:

1. **Schwarz:** Das Spielbild wird schwarz, und es ist still.
2. **Schrei:** Irgendwo im Dunkeln schreit ein Phönix. Dann eine knappe Sekunde Pause.
3. **Flügel:** Man hört seine Flügel näher kommen.
4. **Flug:** Er fliegt einmal von links nach rechts durchs Bild und verliert dabei Glut.
5. **Glut:** Sie bleibt in der Luft hängen, bis etwas an ihr zieht.
6. **Geburt:** In der Mitte öffnet sich die Singularität, und ihr Ring fängt Feuer. Sonst ist nichts zu sehen, keine Sterne und keine Galaxie.
7. **Hunger:** Die Kamera sinkt an die Kante des Rings, Strahlen schießen aus den Polen.
8. **Kollaps:** Alles stürzt in einen Punkt. Es ist still, bis auf zwei Herzschläge.
9. **Explosion:** Der Punkt zerreißt.
10. **Wiedergeburt:** Der Phönix baut sich Block für Block aus dem Feuer auf, reißt die Flügel auf und schreit.
11. **Drop:** Vor seiner Brust erscheint das Pet, darunter Name und Preis.
12. **Abflug:** Mit einem Flügelschlag ist er weg, und du bist wieder im Spiel.

Bild und Musik sind auf den Schlag genau zueinander geschnitten. Deshalb läuft der Film immer in seinem eigenen Tempo; die Einstellung „Dauer“ ändert ihn nicht. Die Rücktaste blendet ihn jederzeit aus.

Der Phönix besteht aus 416 Kästen, jeder mit eigenen Pixeln, durch die Flammen laufen. Dazu kommen bis zu 3000 Stücke Glut, die sich gegenseitig, den Vogel und das Loch richtig verdecken. Für die Singularität biegt ein Shader die Lichtstrahlen wirklich um das Loch, ein zweiter lässt die Flammen an den Federn entlangziehen. Sinkt die Bildrate, spart der Film von selbst: zuerst an Lichtreflexen und Kantenglättung, dann an Strahlen und Glut. Ist der Film-Look aus, zeichnet die Mod denselben Film ohne Shader. Musik, Flügelschläge und Schrei sind eigene Stücke. Wie der Film entstanden ist, steht in [`film/phoenix`](film/phoenix/README.md).

### Regeln

- Die Mod startet die Animation bei deiner eigenen Zeile `Wow! <Name> found a Phoenix pet!` (auch mit Rang vor dem Namen oder mit „You“) oder bei `PET DROP! Phoenix`. Findet jemand anderes einen Phönix, passiert nichts.
- Laut [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/Phoenix_Pet) droppt das Phoenix Pet von jedem Mob auf öffentlichen Inseln und in Dungeons und gibt es seit dem Update vom 6. Oktober 2026 nur noch als SPECIAL oder VERY SPECIAL. Der genaue Wortlaut und die Farben der Chat-Zeile stammen aus dem Wiki und sind noch nicht im Spiel geprüft. Welche der beiden Seltenheiten du hast, steht nicht in der Zeile; die Animation ist für beide gleich.
- Skins wie die Ice, Flamingo oder Seagull Phoenix Skin lösen die Animation nicht aus.
- Steht der Bereich Pets auf Anti Downtime, zeigt der Phönix nur das Banner. Schaltest du die Phönix-Animation im Menü (Cutscenes → Phoenix Pet) ab, läuft stattdessen die normale Cutscene.
- Testen: `/rngmation phoenix` (der eingestellte Film), `/rngmation phoenix flight`, `/rngmation phoenix singularity`, die Knöpfe im Menü oder die Vorschau-Bühne.

## Dungeon-Slots

Große Dungeon-Drops wie **Necron's Handle**, **Implosion**, **Shadow Warp**, **Wither Shield**, **Dark Claymore** oder **Giant's Sword** spielen eine **Slotmaschine**. Sie läuft ab der Stufe PRAY RNGESUS, kleinere Dungeon-Drops zeigen weiter Banner oder Cutscene.

1. Die Maschine mit Schild, Lauflichtern und Wither-Schädeln erscheint, „Viel Glück!“ steht im Display.
2. Der Hebel wird gezogen, drei Walzen mit Dungeon-Items drehen los.
3. Die Walzen stoppen nacheinander auf deinem Drop, jede mit einem Schlag und einem Ton. Die letzte dreht am längsten und lässt dein Item einmal vorbeilaufen, bevor sie darauf hält.
4. **Drei Gleiche!**: Die Gewinnlinie leuchtet in Regenbogenfarben, Glocke und Jackpot-Fanfare, Münzen fallen in die Schale.
5. Die Maschine wird dunkel, dein Item steigt mit Lichtstrahlen auf, darunter Name, „Catacombs • Slots“ und Konfetti.

Die Mod erkennt die Drops an Dungeon-Zeilen wie `RARE REWARD! <Name> found a Necron's Handle in their Bedrock Chest!`. Die Szene dauert etwa 9 Sekunden. Im Menü (Cutscenes → Dungeon-Slots) schaltest du sie ab oder stellst ein, ab welcher Stufe sie läuft. Steht der Bereich Dungeons auf Anti Downtime, kommt nur das Banner. Testen: `/rngmation slots`, der Knopf im Menü oder die Vorschau-Bühne.

## Voidgloom Seraph

Bei einem großen Voidgloom-Drop (ab CRAZY RARE, z. B. **Judgement Core**) läuft ein kurzer **Actionfilm**. Du kämpfst mit deinem eigenen Skin und dem Item aus deiner Hand gegen den Seraph. Den Film gibt es in drei Fassungen, umschaltbar im Menü (Szenen → Voidgloom → **Stil**):

- **Anime** (voreingestellt): neu ab Version 5.1, gezeichnet wie ein Anime.
- **Kino**: neu ab Version 5.2, dasselbe Duell als echter Film, ohne Zeichnung.
- **Klassisch**: der Film aus den Versionen davor, unverändert.

### Anime

Die Handlung folgt dem klassischen Film, ist aber neu inszeniert:

1. **Blickduell**: Du stehst groß im Vordergrund, der Seraph mit lila Aura vor dem zerbrochenen Mond. Zwei schräge Panels schieben sich ins Bild und zeigen eure Augen, dazwischen sein Name.
2. **Sprint**: Du rennst auf ihn zu, mit Nachbildern und Speedlines.
3. **Schlagabtausch**: gezeichnete Klingenbögen, jeder Treffer hält das Bild an. Der erste und der letzte sind ein **Impact Frame**: das Bild steht für einen Moment nur in Schwarz, Weiß und Violett. Danach schneidet die Ferocity in Rot, mit roten Schadenszahlen.
4. **Verschwinden**: Du springst in Blitzen um ihn herum und hängst dann als Silhouette mit erhobener Klinge vor dem Mond.
5. **Der Schnitt**: Alles wird für einen Moment violett, eine einzige Linie zieht hindurch, und das ganze Bild rutscht an ihr auseinander. Du stehst schon hinter ihm und steckst die Klinge weg.
6. **Explosion**: Er platzt in einer gezeichneten Wolke.
7. **Schwarz**: Für 0,7 Sekunden ist nichts zu sehen und nichts zu hören.

Danach der Drop vor drehenden Strahlen, mit dem Namen auf einem Band quer durchs Bild. Bei den vier großen Drops (siehe unten) wird das Bild dafür ein zweites Mal aufgeschnitten, und die Strahlen füllen das ganze Bild. Der Film dauert etwa 10 Sekunden, bei großen Drops etwa 11,5.

Den Look machen sieben eigene Shader (`assets/rngdropfx/shaders/core/anime_*.fsh`):

| Shader | Was er macht |
|---|---|
| `anime_paint` | malt den Hintergrund: glättet die Texturen zu Farbflächen wie mit einem breiten Pinsel und taucht sie in Dämmerung |
| `anime_cel` | färbt Figuren in wenigen harten Stufen, mit dunkler Umrisslinie und hellem Rand zum Licht hin; auch die Silhouette |
| `anime_ink` | zieht Tuschelinien um alles, was hell auf dunkel oder dunkel auf hell steht |
| `anime_impact` | macht aus dem Bild einen Impact Frame in drei Tönen |
| `anime_zoom` | zieht das Bild zum Treffer hin und trennt kurz die Farben |
| `anime_split` | schneidet das Bild an einer Linie und schiebt die Hälften auseinander |
| `anime_grade` | Farblook zum Schluss: Kontrast, Sättigung, dunkler Rand, etwas Korn |

Mond, Wolken, Klingenbögen, Explosion und Aura sind dafür in Blender als Cel-Shading mit Umrisslinien gerendert (siehe [Bilder aus Blender](#bilder-aus-blender)).

Der Menüpunkt **Film-Look** schaltet die Shader ab; dann läuft der Film schlicht gezeichnet. Die **Filmqualität** gilt auch hier: Auf Automatisch lässt die Mod erst das Glühen weg, dann den gemalten Hintergrund, dann die Streifen und Farbsäume bei Treffern, wenn die Bilder langsamer als 45 FPS werden.

### Kino

Dieselbe Handlung wie im Anime, aber nichts daran ist gezeichnet: keine Tusche, keine Panels, keine Impact Frames. Stattdessen Mondlicht von hinten, Dunst, Rauch und eine Linse, die nur dort scharf ist, wo sie es sein soll.

1. **Blickduell**: Über deine Schulter, der Seraph als dunkle Gestalt vor dem zerbrochenen Mond. Die Schärfe wandert von dir zu ihm, sein Name steht unten im Bild wie im Vorspann. Dann harte Schnitte ganz nah auf seine glühenden Augen und auf deine.
2. **Sprint**: Die Kamera fährt neben dir her, die Ruinen verwischen, hinter deinen Füßen steht Staub.
3. **Schlagabtausch**: Die Klinge zieht eine Lichtspur durch die Luft, beim Treffer schlägt ein Lichtstreifen quer über die Linse, und Funken regnen auf den Boden. Die Ferocity schneidet in Rot.
4. **Verschwinden**: Du löst dich in Rauch auf, tauchst hier und dort auf und hängst dann im Gegenlicht des Mondes.
5. **Der Schnitt**: Ein haarfeiner Lichtstrich läuft durchs Bild, und der Raum rutscht an ihm auseinander. Danach bricht Licht aus dem Seraph.
6. **Explosion**: Violettes Feuer hinter deinem Rücken, Brocken aus Obsidian fliegen, die Druckwelle verbiegt das Bild. Du siehst nicht hin.
7. **Schwarz**: Für 0,7 Sekunden ist nichts zu sehen und nichts zu hören.

Danach der Drop vor der unscharfen Insel. Bei den vier großen Drops (siehe unten) zündet vorher ein Licht über der leeren Insel und wird mit Funken und Lichtstrahlen zum Drop. Der Film dauert gut 10 Sekunden, bei großen Drops etwa 12. Statt Konfetti sprühen hier Funken; der Schalter **Konfetti** gilt auch für sie.

Den Look machen zehn eigene Shader (`assets/rngdropfx/shaders/core/cine_*.fsh`):

| Shader | Was er macht |
|---|---|
| `cine_bokeh` | Unschärfe wie hinter einem Objektiv: Lichtpunkte werden zu Scheiben |
| `cine_pan` | verwischt die Kulisse, solange die Blende bei einer Kamerafahrt offen ist |
| `cine_light` | beleuchtet die Figuren neu: heller Rand zum Licht hin, dunkle Vorderseite |
| `cine_shade` | wirft ihre Schatten auf den Boden und spiegelt sie schwach darin |
| `cine_spot`, `cine_shafts` | Lichtstrahlen im Dunst, an den Figuren vorbei |
| `cine_flare` | der waagerechte Lichtstreifen einer Breitbildlinse |
| `cine_shock` | die Druckwelle, die das Bild verbiegt |
| `cine_split` | der Schnitt durch den Raum |
| `cine_grade` | das Labor: Belichtung, Filmfarben, Korn, dunkler Rand und die Breitbild-Balken |

Mond, Nebel, Wolkenmeer, Rauch und Feuer sind in Blender gerendert oder als Gas simuliert (siehe [Bilder aus Blender](#bilder-aus-blender)).

**Film-Look** und **Filmqualität** gelten auch hier: Auf Automatisch lässt die Mod erst Linsenstreifen und Spiegelungen weg, dann Tiefenunschärfe und Lichtstrahlen, dann das Verwischen.

### Klassisch

In allen drei Fassungen wird es zwischen Kill und Drop 0,7 Sekunden lang ganz schwarz und still, bei jedem Drop. Das ist Absicht und die einzige Stelle: Am Anfang und am Ende gehen die Filme weich ins Spiel über, auch Revenant, Scatha und Tiki. Schwarze Ränder gibt es nicht: Das Bild jedes Vollbild-Films füllt das Fenster, egal ob es 16:9, 16:10, 21:9 oder schmal ist; nur die Titel bleiben so weit innen, dass man sie immer ganz sieht. Wer die schwarzen Balken eines Kinofilms mag, schaltet sie unter Cutscenes → Kinobalken für alle Filme ein.

Gedreht wie ein Film und nicht wie Gameplay: Die Kamera wird von Hand geführt und steht nie ganz still, es gibt Schnitte, einen Reißschwenk, Zeitlupe, Tiefenunschärfe und den [Film-Look](#film-look). Ohne Item in der Hand kämpfst du in allen Fassungen mit einem Diamantschwert. Es gibt kein Namensschild und keine Lebensleiste.

Das Set ist eine Insel des Ends im Stil der Void Sepulture, gebaut aus den echten Blocktexturen des Spiels:

- **Boden**: End Stone, in der Mitte eine Arena aus End-Stone-Ziegeln, darum ein Ring aus Obsidian mit leuchtendem Crying Obsidian. Das Licht des Voids färbt den Boden lila, zum Rand hin wird er dunkel.
- **Säulen**: sechs Obsidian-Säulen mit Bedrock-Sockel und End-Kristall (ein drehender Glaswürfel um einen leuchtenden Kern), zwei davon in Eisengittern. Ihre pinken Strahlen laufen in einen Orb aus Void über dem Seraph. Beim Kill flackern sie, mit der Explosion erlöschen sie.
- **Ruinen**: zerbrochene Mauern aus End-Stone-Ziegeln mit Crying Obsidian und End Rods, die weiß leuchten.
- **Chorus-Bäume** am Rand der Insel.
- **Der Void**: schwebende End-Stone-Inseln im Dunst, ein Nebel in Magenta, Violett und Türkis, ein Band aus Sternen und weit hinten der kreisende Ender-Drache. Lila, pinke und türkise Teilchen steigen um die Arena auf.

1. **Über die Schulter**: Ein Teleobjektiv blickt über deine Schulter, die unscharf vor der Linse steht, auf den Seraph, der dich anstarrt. Sein Name tippt sich ein.
2. **Sprint**: Schnitt auf eine tiefe Kamerafahrt von der Seite, während du auf ihn zurennst.
3. **Zwei Treffer von vorn**: Jeder Treffer hält die Handlung kurz an und lässt das Bild wackeln. Danach schneidet die **Ferocity** als rote Schnitte durch seinen Körper, mit roten Schadenszahlen; die Treffer selbst zeigen goldene Krit-Zahlen.
4. **Teleport**: Du verschwindest in einer Wolke aus Void-Partikeln, die Kamera reißt in einem Schwenk um den Seraph herum, und du stehst hinter ihm.
5. **Der Kill**: Zeitlupe. Die Klinge trifft seinen Rücken, die Ferocity zerreißt ihn, Risse aus Licht laufen über seinen Körper.
6. **Explosion**: Er platzt in Void-Feuer, Enderperlen und Stücke von sich selbst.

Danach der Drop:

- **Normaler Drop**: Er springt aus der Explosion, die Schärfe wandert von der Insel zum Drop, und sein Name tippt sich ein. Etwa 9 Sekunden.
- **Judgement Core, Byzantium Dye, Exceedingly Rare Ender Artifact Upgrade und Void Conqueror Enderman Skin**: vor der unscharfen Insel zündet ein Lichtpunkt, zieht einen Lichtstreifen über das Bild und wird zum Drop, mit Lichtstrahlen und Konfetti. Etwa 10,5 Sekunden.

Am Ende ist nur noch der Drop zu sehen.

Die Szene läuft standardmäßig als Vollbild. Im Menü (Cutscenes → Voidgloom Seraph) schaltest du sie ab, stellst die Stufe ein, wählst die Drops einzeln oder schaltest den Film-Look ab. Steht der Bereich Voidgloom auf Anti Downtime, kommt nur das Banner. Testen: `/rngmation voidgloom` (Judgement Core), `/rngmation voidgloom dye`, `upgrade`, `skin` oder `small` (ein normaler Drop).

### Film-Look

Der klassische Voidgloom-Film wird nicht direkt auf den Bildschirm gezeichnet, sondern in ein eigenes Bild, das danach wie bei einer echten Kamera und im Schnittraum bearbeitet wird:

- **Tiefenunschärfe**: Himmel und Säulen hinter den Figuren werden weich, im Über-die-Schulter-Shot auch deine Schulter vor der Linse. Beim Drop wandert die Schärfe zum Item.
- **Bewegungsunschärfe**: Bei schnellen Bewegungen wird jedes Bild aus mehreren Momenten einer offenen Blende gemittelt, am stärksten beim Reißschwenk.
- **Glühen**: Helle Stellen strahlen über ihren Rand hinaus.
- **Farblook**: eine Kontrastkurve, kühle Schatten und warme Lichter, ein dunkler Rand, leichte Farbsäume zum Rand hin und bewegtes Filmkorn.

Die Kamera wackelt bei Treffern je nach Wucht (sanft bei kleinen, stark bei großen), Treffer halten die Handlung für einen Moment an, und der Kill läuft in Zeitlupe. Geht beim Film-Look etwas schief, schaltet er sich selbst ab, und die Szene läuft schlicht weiter.

#### Farbprüfung: kein Grünstich

Bis Version 6.3 lag auf manchen Computern ein grüner Schleier über den Filmen, aber nur im Spiel und nie in der Vorschau im Menü. Der wahrscheinliche Grund: Jeder Arbeitsschritt des Film-Looks bekam seine Werte (Helligkeit, Farbstärke, Balken) als Farbe der vier Bildecken. Färbt ein Computer den fertigen Film mit dieser Farbe, statt sie als Werte zu lesen, bleibt vom Rot die Hälfte, vom Grün alles und vom Blau nichts. Nachstellen ließ sich der Fehler nur künstlich. Seit Version 6.4 gibt es diese Ecken nicht mehr: Die Werte gehen als Zahlen an die Grafikkarte.

Außerdem vergleicht die Mod am Anfang jedes Films und danach alle anderthalb Sekunden drei winzige Bilder desselben Moments: die Szene ohne Film-Look, den fertigen Film und den Bildschirm. Ist der Film zweimal hintereinander deutlich grüner als seine Szene, zeichnet die Mod die Filme ab da schlicht, so wie in der Vorschau, und merkt sich das für diese Grafikkarte und diesen Treiber. Ist der Bildschirm auch dann noch grün, kommt der Schleier nicht von den Filmen, und sie behalten ihren Look. Was die Prüfung ergeben hat, steht im Menü unter dem Schalter **Film-Look** (Szenen → Voidgloom), im Log und im [Prüfbericht](#prüfbericht). Film-Look aus- und wieder einschalten startet einen neuen Versuch.

### 45 bis 60 FPS

Die **Filmqualität** (Szenen → Voidgloom) steht auf **Automatisch**: Die Mod misst, wie lange die Bilder brauchen, und hält die Szene zwischen 45 und 60 FPS. Werden zu viele Bilder langsamer als 45 FPS, lässt sie den teuersten Teil des Film-Looks weg, Schritt für Schritt:

1. Der Hintergrund wird einmal pro Bild gezeichnet statt für jeden Moment der Bewegungsunschärfe, höchstens 4 Momente pro Bild.
2. Höchstens 2 Momente, keine Unschärfe vor der Linse.
3. Keine Bewegungs- und keine Tiefenunschärfe; Glühen und Farblook bleiben.
4. Die Szene wird schlicht gezeichnet.

Laufen die Bilder danach eine Weile schneller als 58 FPS, holt sie die Teile zurück. Ist ein Schritt zurück schon einmal gescheitert, wartet sie beim nächsten Mal doppelt so lange, damit das Bild nicht hin- und herspringt. Ein FPS-Limit unter 45 in den Videoeinstellungen (oder das Limit, wenn du AFK bist) zählt nicht als langsam. **Hoch**, **Mittel** und **Niedrig** legen die Stufe fest; der Menüpunkt **Film-Look** schaltet alles ab.

Der Hintergrund einer Szene wird einmal pro Bild gezeichnet und in halber Größe weichgezeichnet; Bewegungsunschärfe gibt es nur für das, was sich bewegt. Alle Animationen zeichnen schräge Kanten, Kreise und Dreiecke als je eine Form, die die Grafikkarte füllt, und fassen alles, was vom selben Bogen kommt, zu einem Auftrag zusammen (siehe [Leistung](#leistung)).

## Der Drop erscheint wie ein Totem

In jeder Szene (Cutscene, Movie Mode, Dragon Crash, Phönix, Dungeon-Slots, Voidgloom, Revenant, Tarantula, Inferno, Scatha und Tiki Tiki) erscheint der Drop wie ein Totem der Unsterblichkeit. Er taucht klein auf, fliegt drehend auf die Kamera zu und wird riesig. Dann schwingt er zur Seite und landet nach einer Sekunde frontal an seinem Platz. Dabei sprühen grüne und gelbe Funken aus ihm heraus, die Farben des Totems; eine Dye sprüht in ihrer eigenen Farbe. Erst danach erscheinen Name und Preis.

Wenn eine Dye landet, platzt hinter ihr ein Klecks ihrer Farbe, und sie bleibt als Kopf mit kreisenden Farbtropfen stehen (oder als Flasche, siehe [Dyes](#dyes)). Köpfe und Blöcke drehen sich als echte 3D-Würfel: Pets und Dyes als Kopf mit Hut-Schicht, Blöcke wie der Enchanted Diamond Block mit ihrer Textur auf jeder Seite. Sie landen leicht schräg und von oben gesehen, wie ein Block im Inventar. Jedes andere Item ist ein fester Körper aus seinen Pixeln, mit Vorder-, Rückseite und jeder Kante dazwischen, ohne Lücken. Den Skin eines Kopfes lädt die Mod schon zu Beginn der Szene von Mojangs Textur-Server; ist er noch nicht da, dreht sich so lange ein Würfel in seiner Farbe.

Dazu spielt der Totem-Sound und darunter ein Akkord im gewählten [Sound-Stil](#sounds); beim Stil „Klassisch“ ist es die Fanfare, die Minecraft bei den schwersten Fortschritten (Herausforderungen) spielt. Mit `sounds: false` bleibt beides stumm. Unter Animationen → Sounds haben Totem-Sound und Fanfare (der Akkord) je einen eigenen Regler (0 bis 200 %, 0 % schaltet aus). Der normale Banner bleibt, wie er ist; ab `totemMinTier` zeigt er die echte Totem-Animation von Minecraft.

## Dyes

Dyes haben eine eigene Animation, egal welche Stufe:

1. Es wird Abend auf der Bühne, in der Mitte sammelt sich ein Licht in der Farbe der Stufe, Funken fliegen hinein. Ein Tropfen Farbe fällt von oben.
2. Er platzt zu einem Klecks in der Farbe der Dye, mit Spritzern, die davonfliegen, und Tropfen, die langsam nach unten laufen. Die Bühne blitzt kurz in der Farbe auf und wackelt.
3. Aus dem Klecks steigt die Dye auf, Lichtstrahlen und Funken in ihrer Farbe drehen sich dahinter. Mit der **Totem-Animation** (Standard: Totem-Flug) fliegt sie wie ein Totem der Unsterblichkeit auf dich zu: sie dreht sich dreimal, wird dreimal so groß, schwingt aus und landet, dabei sprühen Funken in ihren Farben und denen des Totems. „Voll“ spielt dazu Minecrafts eigene Totem-Animation mit der Dye über den ganzen Bildschirm, „Aus“ lässt sie einfach aufsteigen. Wie sie aussieht, stellst du unter „Aussehen der Dye“ ein:
   - **Kopf** (Standard): ihr SkyBlock-Kopf als großer 3D-Würfel, der sich ganz herum dreht und dabei von oben bis unten kippt, sodass jede Seite zu sehen ist, auch Ober- und Unterseite. Um ihn ein Ring ihrer Farbe aus Strichen, der sich langsam dreht, Farbtropfen auf einer schrägen Bahn, die hinter und vor ihm vorbeiziehen, und Tropfen, die unten herabfallen und in der Pfütze Ringe ziehen. An seinen Kanten blitzt es. Unter ihm liegt die Farbe als Pfütze am Boden.
   - **Flasche**: eine runde Glasflasche mit Korken, gefüllt mit ihrer Farbe. Die Farbe schwappt und kommt zur Ruhe, Bläschen steigen auf.
4. Daneben landet ihre Farbkarte wie ein Farbmuster: ein großes Feld in ihrer Farbe, über das einmal ein Lichtstreifen zieht, darunter Name, Hex-Code und Seltenheit.
5. Ihr Name steht groß in ihren eigenen Farben darunter, dann Bereich, Magic Find, Preis und Drop-Nummer.

Animierte Dyes (Aurora, Portal, Warden, ...) laufen dabei durch alle ihre Farben: die Tropfen, die Flasche, der Klecks, die Karte und der Name. Die Farben aller 70 Dyes stammen aus dem [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/Dyes), bei animierten Dyes die Farbfolge von ihrer Wiki-Seite. Der Treffer des Sounds liegt auf dem Klecks, dazu platscht die Farbe, die Flasche füllt sich und die Karte wird hingelegt.

Die Bühne der Dye-Animation ist größer als die der anderen Szenen (soweit der Bildschirm reicht). An- und ausschalten unter Szenen → Dyes; dort spielen „Jade Dye“ und „Aurora Dye“ die Animation zum Ausprobieren (ohne zu zählen). Ausgeschaltet läuft eine Dye wie jeder andere Drop. In den Szenen (Plinko-Jackpot, Tiki-Turm, Cutscene) landet sie immer mit einem Klecks ihrer Farbe und bleibt im gewählten Aussehen stehen: als Kopf mit kreisenden Tropfen oder als Flasche. Vollbild und Chat ausblenden gibt es für die Dye-Animation wie für jede andere.

## Profit-Tracker

Die Mod zählt mit, was du mit dem verdienst, was du gerade machst. Fängst du z. B. an, **Diamanten abzubauen**, gleitet der Diamant-Tracker auf den Bildschirm; hörst du auf, geht er nach 30 Sekunden wieder (einstellbar, 10 bis 180). Verschieben kannst du ihn im HUD-Editor. Wer lieber immer einen sieht, schaltet „Nur bei der Aktion zeigen“ aus.

Im Panel stehen:

- oben der Name des Trackers, seine **Uhr** (▶ läuft, ❚❚ pausiert) und die **Uhrzeit**,
- bei Nucleus-Runs, Slayer und Dungeons die Zahl der Runs, Bosse oder Truhen mit Durchschnittszeit und -gewinn,
- die **Items**, die wertvollsten zuerst, mit Anzahl und Wert: Bazaar-Items zum **Sell-Order-Preis** (SO, oder auf Wunsch zum Sofortverkauf, IS), alles andere zum **niedrigsten BIN** im Auktionshaus,
- unten die Summen „LBIN“, „Sell Order“, Coins und Kosten, der **Profit** und der **Profit pro Stunde**, im Rift dazu die **Motes**.

### Welche Tracker es gibt

| Aktion | Eigener Tracker für |
| --- | --- |
| Mining, Farming, Foraging | jedes Material: Diamant, Kohle, Mithril & Titanium, Gemstones, Glacite, Weizen, Karotten, Feigenholz ... |
| Fischen und Kampf | jeden Ort |
| Slayer | jeden Boss, mit den Startkosten der Quest |
| Crystal Nucleus | die Runs, siehe unten |
| Dungeons und Kuudra | die Truhen, die du öffnest, mit ihrem Preis |
| Rift | das Rift allgemein und Wilted Berberis, Caducous Stem, Agaricus Cap, Half-Eaten Carrot, Hemovibe, Living Metal, Timite, dazu Slayer: Riftstalker |
| Sonstiges | was ohne erkannte Aktion reinkommt, nach Ort |

Was du machst, liest die Mod aus dem Block, den du abbaust, der ausgeworfenen Angel, deinen Treffern, der laufenden Slayer-Quest und der Skill-Zeile über der Hotbar. Drei Blöcke oder drei Sekunden braucht sie dafür; ein einzelnes Erz am Weg ändert nichts, ein Goblin an der Ader auch nicht. Die Uhr läuft nur zwischen zwei Zeichen derselben Aktion, die höchstens eine Minute auseinanderliegen. Warten, Reden oder ein Abend im Auktionshaus drücken deinen Stundenlohn also nicht.

### Crystal Nucleus

Der Nucleus-Tracker speichert **nur Runs**, jeden als eigenen Eintrag: das Loot-Bundle, was der Run **gekostet** hat (Jungle Key, die sechs Roboterteile oder ein Precursor Apparatus, Goblin Eggs, Wishing Compass, Ascension Rope, Pickonimbus, Bob-omb) und wie lange er gedauert hat. Was du dazwischen abbaust, aufhebst oder an Coins bekommst, landet beim jeweiligen Mining-Tracker oder unter Crystal Hollows, nie im Run; solange du abbaust, steht auch die Uhr des Runs. Unterwegs zeigt das Panel „Run 4: 2/5 Kristalle“ mit Zeit und Kosten, nach dem Bundle eine Minute lang das Ergebnis. Runs mit weniger als zwei Stunden Abstand werden zusammen angezeigt. Unter Profit → Alle Tracker stehen die letzten Runs mit Nummer, Zeit, Kosten und Gewinn und der beste.

### Rift

Im Rift zählen **Motes** in einer eigenen Zeile und werden nie mit Coins vermischt. Items, die das Rift verlassen dürfen und einen Preis haben, zählen in Coins; alles andere zählt mit dem Preis des Motes Grubbers (MOT). Beides steht in Hypixels eigener Item-Liste. Manche Rift-Items kauft niemand, die stehen dann ohne Wert da.

### Pickaxe Ability

Solange du minst, sitzt am Profit-Tracker ein Balken für deine Pickaxe Ability (Pickobulus, Mining Speed Boost, Tunnel Vision, Maniac Miner, Gemstone Infusion, Sheer Force):

- **lädt**: Der Balken füllt sich, rechts stehen die restlichen Sekunden,
- **bereit**: grün, mit einem kurzen Aufleuchten,
- **aktiv**: gold, läuft mit der Wirkung ab.

Er erscheint, sobald du mit Drill, Pickaxe oder Gauntlet Blöcke abbaust, und geht mit dem Tracker wieder (gleiche Zeit unter „Ausblenden nach“). Er läuft auch ohne Profit-Tracker. Schalter: Profit → Tracker → „Pickaxe-Ability-Balken“; Platz und Größe im HUD-Editor. Name, Ladezeit und Dauer liest er vom Werkzeug, genau wird er durch die Chat-Nachrichten und das Tab-Widget „Pickaxe Ability“, falls du es eingeschaltet hast. In einer Glacite Mineshaft ist die Ability sofort bereit.

### Statistik

Unter **Profit → Statistik** (auch `/rngfx profit stats`), für heute, 7 Tage, 30 Tage oder insgesamt:

- Profit, Profit pro Stunde, Zeit und Sitzungen, dazu wie viel aus der Purse, aus Bazaar-Items und aus Auktions-Items kam und was es gekostet hat,
- der Profit Tag für Tag (insgesamt: Monat für Monat) als Balken; der unter der Maus wird benannt,
- **wo das Geld herkam**, nach Ort oder nach Aktion: Zeit, Coins pro Stunde, Profit und Anteil,
- die wertvollsten Items,
- was **nicht mitgezählt** wurde und warum.

### Damit die Zahlen stimmen

- Jede Einnahme gehört zu **genau einem** Tracker. Deshalb zählt in der Statistik nichts doppelt. Dein eigener Tracker läuft daneben und ist nicht Teil der Statistik.
- Nicht gezählt wird, was in Menüs passiert (Truhen, Bazaar, Handel, Bank, Crafting), was du mit `/gfs` aus den Sacks oder aus dem Stash holst, einzelne Items, die älter als zehn Minuten sind (die hat dir jemand gegeben), alles in den ersten Sekunden nach einem Weltwechsel und Sprünge der Purse über 5 Millionen auf einmal.
- Das gilt auch, wenn die Items **direkt in die Sacks** gehen. Hypixels Sack-Nachricht sagt nicht, woher etwas kommt, und bis 7.1 zählte sie immer als Fund. Seit 7.2 merkt sich die Mod, was unterwegs ist, und rechnet genau diese Menge ab:
  - **Bazaar**: Buy Orders, die du in die Sacks oder ins Inventar abholst, Sofortkäufe und zurückgeholte Sell Orders. Die Mod liest den Klick auf die Order und die `[Bazaar]`-Zeile im Chat.
  - **Supercraft**: Das Ergebnis zählt nicht, denn die Rohstoffe wurden schon gezählt, als du sie gefunden hast.
  - **Minions, Minion-Storages und Truhen** auf deiner Insel, auch wenn du vor der Sack-Nachricht schon woanders bist.
  - **Stash**, den du in die Sacks schickst.
  - **Selbst eingelagert**: Was du in einem Sack-Menü ablegst, zählt kein zweites Mal, auch nicht, wenn du danach „Go Back“ klickst oder die Insel wechselst.
  - Erkennt die Mod keine dieser Quellen, hast du aber gerade ein Menü benutzt und 35 Sekunden lang nichts abgebaut, geangelt oder bekämpft, zählt der Sack-Eingang auch nicht. Alles Ausgelassene steht mit Grund unter Statistik → „Nicht mitgezählt“.
- **Ein Item, eine Zeile**: Einige Namen gibt es in Hypixels Item-Liste zweimal (Cactus, Brown Mushroom, Melon, Apple, Hay Bale als Block und als Deko oder Pet). Bis 7.1 landeten sie aus den Sacks unter der Deko, also als zweite Zeile ohne Preis. Runen zählen jetzt einzeln mit ihrem eigenen Preis.
- Was ein Tracker gezählt hat und wieder rausgeht, zählt wieder ab, z. B. Rohstoffe, die ein Compactor verdichtet (dann zählt das verdichtete Item).
- Die **Personal Compactors** (im Menü das Crafter-Symbol) verdichten seit Herbst 2026 direkt in den Sacks. Bis Version 6.4 zählten dabei die Rohstoffe und das verdichtete Item, also doppelt. Seit 6.5 liest die Mod auch, was die Sack-Nachricht als weg meldet, und zieht die Rohstoffe ab. Lagen die Rohstoffe schon vorher in den Sacks, zählt das verdichtete Item nur zu dem Anteil, den du wirklich gefunden hast. Verkaufst du aus den Sacks oder holst etwas raus, bleibt der Profit, wie er ist.
- **Drills und Gauntlets** zählen nie: Sie droppen nicht, sondern kommen aus der Schmiede oder einer Truhe. Auch anderes eigenes Werkzeug, das in einem geöffneten Menü lag, zählt nicht. Drills, die ältere Versionen mitgezählt haben, nimmt die Mod beim ersten Start aus Sitzungen, Summen und Statistik. Alte Doppelzählungen (Compactor, Bazaar, Supercraft) lassen sich nicht mehr trennen; dafür gibt es das Zurücksetzen.
- Was du fallen lässt und innerhalb einer Minute wieder aufhebst, zählt nicht noch einmal, auch wenn du es aus dem offenen Inventar wirfst. Die Items eines Loot-Bundles oder einer Truhe zählen nicht ein zweites Mal, wenn du sie aufhebst.
- Nach zehn Minuten ohne die Aktion endet eine Sitzung. Sie wird gebucht, sobald alle Preise da sind, und behält diese Preise für immer. Ohne Internet wartet sie bis zu sieben Tage darauf.
- Ist doch etwas falsch gezählt, klickst du die Sitzung unter Profit → Alle Tracker an und löschst nur sie. Dort kannst du einen Tracker auch ausschalten, seine Sitzung beenden oder ihn ganz zurücksetzen (zweimal klicken).

### Wo alles gespeichert wird

- `.minecraft/config/rngdropfx-profit.json`: Summen, Sitzungen und Tage. Eine Kopie vom Vortag liegt als `rngdropfx-profit.bak.json` daneben, und mit den geteilten Einstellungen eine im gemeinsamen Ordner für neue Versionen und Instanzen.
- `.minecraft/config/rngdropfx-profit/2026-12.jsonl`: das **Journal**. Jede gebuchte Sitzung ist eine Zeile, die nie mehr geändert wird. Geht die Hauptdatei kaputt oder stürzt das Spiel ab, baut die Mod sie daraus wieder auf.
- Daten aus 5.5 und älter werden beim ersten Start übernommen; die alte Datei bleibt als `rngdropfx-profit.v1.json` liegen. Die alten Sitzungen der Crystal Hollows stehen dann unter „Sonstiges: Crystal Hollows“, denn dort waren Runs und Mining vermischt.

Preise kommen aus derselben Quelle wie in den Animationen (Hypixels Bazaar-Liste, SkyCofl für den niedrigsten BIN).

### Eigener Tracker

Unter Profit → Tracker gibst du einen Namen ein und startest ihn; er läuft, bis du ihn pausierst oder abschließt, egal wo du bist, und hat Vorrang auf dem Bildschirm. Beim Abschließen fragt das Menü nach dem Namen, unter dem er gespeichert wird; „Nicht speichern“ wirft ihn weg. Gespeicherte Tracker stehen unter Profit → Gespeichert mit allen Items und ihrem Wert. Schneller geht es mit `/rngfx profit start <Name>`, `pause`, `resume`, `finish [Name]` (mit Name wird sofort gespeichert) und `discard`.

## Sammelalbum und Clips

Im Menü gibt es den Tab **Trophäen** (auch `/rngfx trophies`). Deine Drops sammelst du dort wie in einem Panini-Sammelheft:

- **Eine Seite pro Event:** Revenant, Tarantula, Sven, Voidgloom, Inferno, Riftstalker, Dungeons, Kuudra, Diana, Angeln, Trophy Fish, Mining, Garden, Pets, End, Crimson Isle, Rift, Shards und Allgemein. Oben wählst du die Seite mit Chips (Farbe des Bereichs, „gesammelt/Plätze“, goldener Rand bei voller Seite), die Pfeile im Seitenkopf blättern um.
- **Nummerierte Plätze:** Jede Seite hat einen Platz für jeden Drop, den die Mod dort kennt (aus den Drop-Pools des Wikis), von der häufigsten bis zur seltensten Stufe. Ein leerer Platz zeigt seine Nummer, einen Punkt in der Farbe seiner Stufe und blass, was dorthin gehört.
- **Sticker:** Ein gefundener Drop klebt als Sticker auf seinem Platz: Papierrand, Bild auf der Farbe des Bereichs, Rahmen in der Farbe der Stufe, Nummer und Name. Findest du denselben Drop wieder, kommt keine zweite Karte dazu: der Sticker zählt hoch („×3“). Pray-RNGesus- und RNGesus-Incarnate-Sticker glänzen. Hat der Drop einen Clip, zeigt der Sticker ein ▶ und ein Klick spielt den neuesten ab; Rechtsklick schaltet Clips für dieses Item.
- **Tooltip:** wie oft gefunden, wann zuerst und zuletzt, der beste Preis.
- **Weitere Funde:** Drops, die die Liste nicht kennt (z. B. Dyes oder ein Item von woanders), kleben unter „Weitere Funde“ auf der Seite ihres Bereichs, ebenfalls mit „×N“. Ein Drop landet immer auf der Seite seines Events, auch wenn er woanders erkannt wurde.
- Oben stehen der Gesamtwert und wie viele Sticker du von allen hast, mit einem goldenen Balken. Clips, die du von Hand speicherst, stehen nicht im Album, sondern unter „Deine Clips“.
- **Nur echte Drops:** Test-Knöpfe, Vorschau, `/rngfx test`, `demo`, `simulate`, die Szenen-Befehle (`/rngmation slots`, `crash` …) und die Test-Bretter von Plinko spielen nur die Animation. Sie zählen nicht in der Statistik und kommen nicht ins Album; die Drop-Nummer zeigt, welche Nummer dein nächster echter Drop bekäme. Bis 4.3 landete der Jackpot des Plinko-Test-Bretts (die Jade Dye) im Album; 4.4 nimmt sie beim ersten Start einmal heraus.
- **Entfernen:** Zweimal Shift+Rechtsklick auf einen Sticker (der erste färbt ihn rot) nimmt alle Funde dieses Items aus dem Album. Hatte ein Fund einen Clip, bleibt der Clip unter „Deine Clips“.

Unter dem Album zeigt **„Deine Clips“** jede Aufnahme als Karte mit Bild aus dem Clip, Länge, Name, Stufe, Datum und Preis.

**Clips** (Schalter „Clips aufnehmen“, aus ab Werk): Die Mod nimmt den Bildschirm laufend auf, behält aber nur die letzten Sekunden im Arbeitsspeicher. Kommt ein Drop ab der eingestellten Stufe („Clip ab Stufe“, Standard Extrem selten), speichert sie diese Sekunden und alles bis zum Ende der Animation als Clip. Unter „Deine Clips“ erscheint dann eine Karte mit einem Bild aus dem Clip und der Länge. Ein Klick (auch auf den Sticker im Album) öffnet den Player: Pause mit Leertaste oder Klick ins Bild, Spulen mit der Leiste oder den Pfeiltasten (5 s), Lautstärke, Ordner öffnen, Löschen.

- **Clips pro Item**: Im Abschnitt „Clips pro Item“ hat jedes Item einen eigenen Schalter. Oben wählst du die Liste: deine eigenen Drops oder die bekannten RNG-Drops eines Bereichs. An heißt immer clippen, aus heißt nie. Ein blasser Schalter folgt „Clip ab Stufe“; Rechtsklick auf den Schalter gibt ihn dorthin zurück. Auch ein Rechtsklick auf eine Trophäe schaltet ihr Item um. „Alle an“, „Alle aus“ und „Alle zurücksetzen“ wirken auf die gezeigte Liste beziehungsweise auf alle Items.
- Einstellbar: Sekunden vor dem Drop (3 bis 30), Bildgröße (480p, 720p, 1080p), Bildrate (20, 30, 60 FPS) und Platz für Clips (Standard 3 GB). Darüber werden die ältesten Clips gelöscht; ihre Trophäen bleiben.
- Die Grafikkarte verkleinert das fertige Bild auf die Größe des Clips; dann wird es wie bei einem Screenshot gelesen, ohne auf sie zu warten. Als JPEG gepackt wird es auf zwei Hintergrund-Threads. Kommt der Rechner nicht mit, werden Bilder übersprungen statt das Spiel zu bremsen. Das Menü zeigt dann, wie viele.
- **Die Aufnahme gibt nicht auf:** Lässt sich der Bildschirm einmal nicht lesen, versucht die Mod es nach einer kurzen Pause neu und wechselt nach drei Fehlschlägen den Weg: verkleinert von der Grafikkarte, ganzes Bild, Minecrafts eigener Screenshot. Bilder in anderen Farbformaten (Shaderpacks) zeichnet sie vorher um. Wird der Speicher knapp, bleiben alle Sekunden erhalten, nur mit weniger Bildern.
- **Ein begonnener Clip wird immer fertig:** auch wenn du Clips ausschaltest, das Fenster in der Größe änderst oder minimierst, das Spiel schließt oder es abstürzt. Kann eine Datei nicht geschrieben werden (Virenscanner, Cloud-Ordner), versucht die Mod es mehrmals. Klappt es gar nicht, steht der Grund auf dem Bildschirm und im Menü unter „Aufnahme“. Dort steht auch, warum der letzte Drop keinen Clip bekam.
- Clips im Ordner, die der Schrank nicht kennt, holt die Mod beim Start zurück unter „Deine Clips“.
- Drops mit eigenem Film bekommen immer einen Clip, auch unter „Clip ab Stufe“ (außer das Item ist unter „Clips pro Item“ aus).
- **Mikrofon** (eigener Schalter, aus ab Werk): Deine Stimme kommt mit in den Clip. Gerät und Lautstärke sind wählbar, ein Pegel zeigt, ob das Mikrofon dich hört. Das Mikrofon läuft nur, solange Clips und dieser Schalter an sind. Gespeichert werden nur die Sekunden um einen Drop.
- Den Spielsound nimmt die Mod nicht auf; Minecraft gibt ihn an keiner Stelle heraus. Ohne Kopfhörer hört das Mikrofon ihn über die Lautsprecher mit.
- Clips sind AVI-Dateien (Motion JPEG, Ton als PCM) in `.minecraft/rngdropfx/clips`. VLC und der Windows-Filmplayer spielen sie ab. Ist **ffmpeg** installiert (im PATH oder über `ffmpegPath`), speichert der Player mit „Als MP4“ eine Kopie für Discord und andere Seiten in `clips/mp4`. Die Mod bringt kein ffmpeg mit.
- Eine Taste „Clip speichern“ (unter Steuerung, ab Werk ohne Taste) und `/rngfx clip` speichern die letzten Sekunden sofort, auch ohne Drop.
- Nichts davon verlässt den Computer.

## Werkzeuge

Der Tab **Werkzeuge** sammelt Nützliches, das keine Animation ist.

**Don Expresso (Mithril Gourmand).** Das Event in den Dwarven Mines dauert zehn Minuten. Bringt die Lobby genug Tasty Mithril, geht Don schon eine Minute später. Die Mod folgt Hypixels Chatzeilen („MITHRIL GOURMAND STARTED!“, „Don Expresso is leaving in 1 minute!“, „… in 20 seconds!“, „MITHRIL GOURMAND ENDED!“). Sie zeigt zu zwei einstellbaren Zeitpunkten vor dem Ende ein Banner mit Ton (Standard 1:45 und 0:30, 0 schaltet eins aus). Oben rechts läuft ein kleiner Countdown.
- Die Taste „Zu Don Expresso teleportieren“ (unter Steuerung, ab Werk ohne Taste) sendet pro Druck einmal `/tptodonexpresso`.
- Automatisch warpt die Mod nicht: Hypixel erlaubt keinen Mods, ohne Tastendruck für dich zu handeln. Das Banner sagt dir rechtzeitig Bescheid.

**Bazaar-Schutz.** „Sell Sacks Now“ und „Sell Inventory Now“ brauchen einen zweiten Klick. Der erste Klick wird nicht an den Server geschickt; der Knopf bekommt einen roten Rahmen, über der Truhe steht „Nochmal klicken“. Ein zweiter Klick auf denselben Knopf innerhalb von drei Sekunden verkauft. Beide Schutzschalter sind ab Werk an.

**Checklisten.** Neue Listen für den Nucleus-Run (die fünf Kristalle und wo es sie gibt) oder leer für alles andere. Listen für Bohrer, Waffe und Rüstung aus älteren Versionen bleiben erhalten; für Items gibt es jetzt den [Item-Planer](#item-planer).
- Schritte abhaken, eigene hinzufügen (Enter), mit „×“ entfernen.
- Den Titel umbenennen per Klick, die Liste per Pfeil zuklappen.
- Mit „↺“ alle Haken entfernen, etwa für den nächsten Nucleus-Run. Mit „✕“ löschen (zweimal klicken).
- Gespeichert in `.minecraft/config/rngdropfx-checklists.json`.

### Forge

Der Tab **Schmiede** unter Werkzeuge zeigt, was in deiner Forge liegt, und rechnet aus, was sich gerade lohnt.

**Läuft gerade.** Jeder belegte Platz mit Item, Fortschritt, Restzeit und Uhrzeit, zu der er fertig ist. Sind Plätze frei, steht darunter das Rezept, das jetzt am meisten pro Stunde bringt. Die Mod liest das an drei Stellen und sendet dafür nichts:

- im Menü „The Forge“, sobald du es öffnest (auch über Fred im Abiphone),
- im Forge-Widget der Tab-Liste (SkyBlock-Einstellungen, Tablist Widgets), das auch neue Aufträge und Verkürzungen meldet,
- im Menü „Heart of the Mountain“: deine Stufe und dein Quick-Forge-Level.

Die Zeiten liegen pro Account und Profil in `config/rngdropfx-forge.json` und laufen weiter, während du offline bist.

**Was am meisten Geld bringt.** Alle 122 Rezepte aus dem Hypixel SkyBlock Wiki, sortiert nach Gewinn pro Stunde und Platz, Gewinn pro Stück oder Rendite. Ein Klick auf ein Rezept öffnet die Rechnung mit jedem Material, Verkauf, Gebühren und Gewinn; ein Klick auf eine Zeile darin öffnet das Item auf dem Bazaar oder im Auktionshaus (ein Befehl pro Klick).

- Bazaar-Preise kommen von Hypixel. Du wählst, ob du sofort kaufst oder per Buy Order und ob du sofort verkaufst oder per Sell Order. Die Steuer von 1,25 % ist abgezogen.
- Auktionspreise kommen von SkyCofl: das günstigste Sofortkauf-Angebot, höchstens aber der übliche Verkaufspreis. Einstell- und Abholgebühr sind abgezogen.
- Der Gewinn pro Stunde rechnet nie mit mehr Stück, als am Tag verkauft werden. Was seltener als einmal am Tag verkauft wird, ist ausgeblendet; „Selten verkauft“ zeigt es wieder. Solange die Verkäufe eines Items noch laden, steht es unten.
- Rezepte mit 30 Sekunden Dauer haben einen eigenen Schalter, weil du für jedes an der Forge stehen musst.
- Edelstein-Kristalle kann man nicht kaufen. Sie zählen nicht als Kosten und stehen als „selbst holen“ in der Rechnung.
- Deine HotM-Stufe blendet aus, was du noch nicht schmieden kannst. Quick Forge und Coles Molten Forge verkürzen die Dauer.

**Erinnerung.** Ist ein Auftrag fertig, erscheint auf jeder Insel ein Banner mit Ton, auch für andere Profile desselben Accounts. Was fertig wurde, während du offline warst, meldet es nach dem Beitreten. Auf Wunsch erinnert es alle 5 bis 60 Minuten noch einmal, bis du es abgeholt hast. Oben rechts läuft ein Countdown bis zum nächsten fertigen Auftrag, auf Wunsch für alle Plätze; im HUD-Editor lässt er sich verschieben.

### Schmiedeplan

Werkzeuge → **Schmiedeplan** zeigt für jedes Item der Forge, was du dafür brauchst, bis hinunter zu den Grund-Ressourcen. Such das Item (z. B. „655“) oder öffne in der Gewinnliste ein Rezept und klick auf „Materialliste öffnen“. Die Liste hat drei Teile:

- **Kommt direkt hinein:** das Rezept selbst. Beim DR-X655 unter anderem 5 Refined Diamond und 10 Mithril Plate.
- **Unterwegs schmieden:** jedes Zwischenstück mit Gesamtzahl, Zutaten und Dauer, in der Reihenfolge, in der du es schmieden kannst. In den Platten stecken 10 weitere Refined Diamond, also sind es 15.
- **Grund-Ressourcen:** alles, was du abbauen, craften oder kaufen musst, zusammengezählt. Für die 15 Refined Diamond sind das 30 Enchanted Diamond Block; darunter steht, woraus sie bestehen (4.800 Enchanted Diamond, 768k Diamond).

Bei Upgrades wählst du, was du schon hast: den DR-X555, einen älteren Bohrer oder nichts davon. Oben stehen Fortschritt, Preis der fehlenden Ressourcen, Schmiedezeit und nötige HotM-Stufe; planen lassen sich bis zu 64 Stück.

- **Bestand:** Was im Inventar liegt, zählt von selbst. Was in Sacks und Kisten liegt, liest die Mod nicht: Klick auf die Zeile und tipp die Menge ein, oder klick auf den Kreis, wenn du alles hast. Hast du ein Zwischenstück, fallen auch seine Zutaten weg.
- **Auf dem Bildschirm zeigen:** Die fehlenden Grund-Ressourcen stehen dann beim Spielen auf dem Bildschirm; Platz und Größe im HUD-Editor.
- Ein Klick auf einen Preis öffnet das Item auf dem Bazaar oder im Auktionshaus.

### Item-Planer

Werkzeuge → **Item-Planer** zeigt, was einem Item zum Maximum fehlt und was es kostet.

- **Aus der Hand lesen:** Halte das Item und drück den Knopf. Die Mod liest, was Hypixel auf dem Item speichert: Verzauberungen, Hot Potato und Fuming Potato Books, Recombobulator, Reforge, Sterne und Master-Sterne, Edelsteine und offene Slots, Bohrer- und Angelteile, Ability Scrolls und mehr. Hältst du das Item später wieder, aktualisiert sich der Plan von selbst. Zwei gleiche Schwerter bekommen zwei Pläne.
- **Oder suchen:** ein Item („Hyperion“, „Divan's Drill“) oder eine ganze Item-Art („Bohrer“). Ein gesuchtes Item wird erst gemerkt, wenn du etwas daran änderst oder „Merken“ drückst.
- **Oben** steht das Item als drehender 3D-Körper mit Fortschritt und dem, was insgesamt noch fehlt. Mit der Maus auf dem Betrag erscheint die Einkaufsliste, ein Klick kopiert sie.
- **Am billigsten** nennt die nächsten Schritte mit dem kleinsten Preis.
- **Die Schritte** sind nach Aufwertung, Sternen, Edelsteinen, Teilen, Ultimate und Verzauberungen geordnet, jeder mit Bild, Stand („V › VII“, „2/5“) und Preis. Filter: Alles, Fehlt noch, Nach Preis.
  - Klick: erledigt. Umschalt-Klick: eine Stufe weiter. Rechtsklick: nicht nötig, zählt nicht mit.
  - Der kleine Pfeil öffnet die Auswahl, wo nur eins passt: Ultimate, Reforge, Edelstein, Angelteile, Thunderlord oder Thunderbolt. Vorgewählt ist, was die meisten nehmen; Magier-Waffen bekommen Ultimate Wise und Heroic.
  - Klick auf einen Preis schickt einmal `/bz <Item>` oder `/ahs <Item>`, wie selbst getippt.
- **Anheften** zeigt den Plan mit den drei billigsten Schritten im Spiel; Platz und Größe im HUD-Editor.
- **Preise:** Bazaar (Kaufpreis) oder niedrigstes Sofortkauf-Angebot. Ist es billiger, ein Buch aus kleineren zusammenzusetzen, rechnet der Planer so („16× Chimera I“). Die Kosten für Sterne und Edelstein-Slots kommen aus Hypixels Itemliste. Ein „+“ hinter einem Betrag heißt, dass für etwas kein Preis bekannt ist.
- Verzauberungen, ihre höchsten Level und die Reforges stammen aus dem [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki) (CC BY-SA 4.0), Stand Dezember 2026, mitgeliefert als `assets/rngdropfx/enchants.json` und `reforges.json`.
- Gespeichert in `.minecraft/config/rngdropfx-plans.json`, wie die Einstellungen für alle Instanzen.

## HUD

Der Tab **HUD** sammelt, was immer auf dem Bildschirm steht. Alles ist einzeln abschaltbar und in den Farben des Menüs gezeichnet: dasselbe dunkle Fenster mit Rahmen, weichem Schatten und Leuchtlinie in der Akzentfarbe oben, Plätze wie die Karten im Menü, Beschriftungen wie die Abschnittstitel. Die Akzentfarbe ist die aus dem Tab Design, auch der Regenbogen.

**Feuer im Bild (No Fire):** Wenn du brennst, verdecken die Flammen vor der Kamera viel vom Bild. Unter HUD → Bildschirm wählst du „Aus“ (Standard, keine Flammen), „Tief“ (die Flammen sitzen tiefer und verdecken weniger) oder „Normal“ (wie im Spiel). Du brennst trotzdem und nimmst Schaden; nur das Bild ändert sich.

**Eigene UI an/aus:** Ganz oben im Tab HUD schaltet „Eigene UI an“ alles auf einmal: Sidebar im Menü-Stil, eigene Hotbar, Inventar auf dem Bildschirm, Statusleiste und die verschobenen HUD-Plätze. Aus = das HUD des Spiels an seinen normalen Plätzen; die einzelnen Schalter behalten ihre Werte für das nächste Einschalten. Auch mit einer eigenen Taste (Steuerung → RNG Drop FX → „Eigene UI an/aus“, ab Werk ohne Taste) oder `/rngfx ui` (umschalten), `/rngfx ui on`, `/rngfx ui off`. Über der Hotbar steht kurz, was jetzt gilt. Gespeichert in `customHud`.

**SkyBlock-Sidebar** (Standard an): Die Sidebar rechts (das Scoreboard) in den Farben des Menüs statt im grauen Kasten des Spiels. Oben der Titel mit einem Farbstreifen, darunter die Zeilen des Servers, jede mit einem kleinen Bild: Ort (Kompass), Datum (Buch), Uhrzeit (Uhr), Purse und Piggy (Gold), Bank, Bits (blau), Motes (Rift), Copper, Gems, Powder, Heat, Cold, North Stars, Slayer-Quest und Objective. Bei „Name: Wert“-Zeilen ist der Name gedämpft und der Wert farbig (Purse gold, Bits hellblau, Motes rosa …). Die roten Punktzahlen rechts fallen weg, Leerzeilen werden schmaler, Server-Kennung und `www.hypixel.net` stehen klein und gedämpft. Zeilen, die die Mod nicht kennt, behalten die Farben des Servers. Sie liest dasselbe Scoreboard wie das Spiel (auch die Team-Farben-Sidebar). Verschieben und vergrößern im HUD-Editor; Standard ist rechts in der Mitte wie im Spiel, über dem Inventar, wenn das dort sitzt. Aus = die Sidebar des Spiels. Gespeichert in `sidebarHud`.

**HUD-Editor** („HUD bearbeiten“ im Tab HUD, `/rngfx hud` oder eine eigene Taste unter Steuerung, ab Werk ohne Taste): Jeder Teil zeigt seinen Platz mit Rahmen und Namen.
- **Ziehen** verschiebt ihn frei. Er rastet an den Bildschirmrändern, an den Mittellinien und an den Kanten und Mitten der anderen Teile ein; eine Linie zeigt, woran. Mit gedrückter Shift-Taste rastet nichts ein.
- **Mausrad** über einem Teil macht ihn größer oder kleiner (0,5× bis 2×). **Rechtsklick** setzt ihn auf seinen Platz zurück, „Alles zurücksetzen“ alle.
- **Pfeiltasten** schieben den zuletzt angefassten Teil um 1 Pixel, mit Shift um 10. `R` setzt ihn zurück. **Esc** oder „Fertig“ speichert.
- Liegen Teile übereinander, packt die Maus den kleineren. Das Drop-Banner zeigt der Editor nur als durchsichtigen Umriss. Die Werkzeugleiste sucht sich den freiesten Platz und lässt sich selbst wegziehen.
- Verschiebbar: die Hotbar samt Herzen, Hunger, Rüstung, Luft, Erfahrungsleiste und Itemname (als eine Gruppe, auch die normale Hotbar von Minecraft), das Inventar, die Statusleiste, die Sidebar, der Don-Expresso-Countdown, der Profit-Tracker, der angeheftete Item-Plan und das Drop-Banner. Ohne Sidebar vom Server zeigt der Editor eine Beispiel-Sidebar zum Platzieren. Die Größe des Banners ist die Banner-Größe unter Allgemein. Ausgeschaltete Teile zeigt der Editor blass.
- Ein Teil merkt sich, in welchem Drittel des Bildschirms er sitzt, und hängt dort am Rand oder an der Mitte. So bleibt er bei einem anderen Fenster oder einer anderen GUI-Größe an seiner Stelle und nie außerhalb des Bildschirms. Gespeichert in `hudLayout`.

- **Inventar auf dem Bildschirm:** Die 27 Plätze deines Inventars (die drei Reihen über der Hotbar) stehen in einer Ecke, mit Anzahl und Haltbarkeit wie im Inventar. Oben rechts steht, wie viele Plätze frei sind: gelb ab 3, rot bei 0. Standard ist unten rechts; in einem schmalen Fenster sitzt es dort über Hotbar und Herzen. Bei offenem Inventar oder einer offenen Truhe (jedes Fenster, das das Inventar selbst zeigt), mit F1, während eines Movie-Mode-Films und solange eine Drop-Szene läuft, ist es weg (beim kleinen Banner bleibt es). So zeichnet die Mod beim Öffnen einer Truhe nichts doppelt.
- **Statusleiste:** FPS, Ping und TPS in einer kleinen Leiste, jeder Wert mit einem Punkt: grün gut, gelb mittel, rot schlecht. FPS ab 60 grün, ab 30 gelb. Ping bis 80 ms grün, bis 180 ms gelb. TPS ab 18,5 grün, ab 14 gelb. Standard oben links; solange F3 offen ist oder eine Drop-Szene läuft, verschwindet sie.
  - **Ping:** Alle 2 Sekunden schickt die Mod die Ping-Anfrage des Spiels an den Server, dieselbe, die das F3-Netzwerkdiagramm nutzt. Die Zeit bis zur Antwort ist der Ping, leicht geglättet. Antwortet der Server nicht, nimmt die Mod die Latenz aus der Spielerliste. Ohne Ping-Anzeige wird nichts gesendet.
  - **TPS:** Der Server schickt etwa jede Sekunde seine Spielzeit. Aus den letzten 12 Zeit-Updates rechnet die Mod, wie viele Ticks pro Echtzeit-Sekunde vergangen sind, höchstens 20. Bleiben die Updates aus, zählt die Stille mit, die Zahl fällt also bei einem hängenden Server. Nach einem Welt- oder Serverwechsel beginnt die Messung neu.
- **Eigene Hotbar:** ersetzt die Hotbar des Spiels durch eine im Design des Menüs: dunkle, abgerundete Leiste, weiche Plätze, ein Rahmen in der Akzentfarbe. Sie hat genau die Größe der normalen Hotbar, Herzen, Hunger und Erfahrung bleiben also an ihrem Platz. Zweite Hand und Angriffs-Abklingzeit (als kleiner Balken) sind dabei.
  - **Animation:** Wechselst du den Platz, gleitet der Rahmen federnd hinüber, schießt ein wenig über das Ziel und schwingt zurück. Dabei leuchtet er auf, und das neue Item hüpft kurz hoch. Mit „Hotbar-Animation“ aus springt der Rahmen.
  - Im Zuschauermodus und bei ausgeschalteter eigener Hotbar zeigt sich die normale Hotbar.
  - Das Design ist ein eigenes, im Stil dieser Mod. Es kopiert keinen anderen Client.

## Waypoints

Eigene Gruppe **Waypoints** im Menü. Jede Route gehört zu einer Region (Crystal Hollows, Dwarven Mines, Hub, Garden, The End und alle anderen) und ist **nur dort zu sehen**; auf Wunsch sogar nur in einem Teil davon, etwa dem Jungle. Woanders und ohne erkannte Region ist nichts da.

- **Punkte setzen:** Taste „Waypoint setzen“ (unter Steuerung belegen), `/rngfx waypoint` oder „+ Punkt hier“. Der erste Punkt legt gleich eine Route für deine Region an. Gesetzt wird der Block im Fadenkreuz oder der unter dir.
- **Route aufnehmen:** „Aufnehmen“ drücken und losgehen. Gemerkt werden die abgebauten Blöcke (ein Punkt pro Ader, für Mining-Routen) oder dein Laufweg (alle 10 Blöcke ein Punkt).
- **Nummeriert oder nur Orte:** Eine nummerierte Route zeigt den nächsten Punkt hell mit Lichtstrahl und Linie vom Fadenkreuz. Kommst du nah genug heran, ist der nächste dran, als Rundweg oder einfacher Weg. Orte wie „Goblin King“ stehen einfach da.
- **Gespeichert und sortiert:** jede Route mit Name, Farbe und Schalter, jeder Punkt mit eigenem Namen; verschieben, löschen, umdrehen. Nur Routen der jetzigen Region anzeigen geht auch.
- **Teilen:** „Code kopieren“ und „Aus Zwischenablage“. Gelesen werden auch Listen anderer Mods (JSON mit `x`, `y`, `z`) und einfache Zeilen wie `512 64 -30 Jade`.
- **Aussehen:** Punkte im Voraus, Linien, Lichtstrahl, Entfernung, durch Wände, Größe der Schilder.

Die Mod zeigt nur an. Sie läuft, dreht und klickt nie für dich. Gespeichert in `.minecraft/config/rngdropfx-waypoints.json`.

## Befehle auf Tasten

Im Reiter **Befehle** legst du eigene Befehle auf Tasten, z. B. `/warp garden` auf F6 oder `/pets` auf Strg + P.

- „+ Befehl hinzufügen“ legt eine Zeile an und wartet gleich auf die Taste: Taste drücken, gern zusammen mit Strg, Shift oder Alt. Esc bricht ab, die Rücktaste nimmt die Taste wieder weg. Danach den Befehl eintippen; der `/` vorne ist egal. Ein Klick auf die Taste einer Zeile ändert sie, „✕“ löscht die Zeile. Bis zu 30 Befehle.
- Ein Druck schickt den Befehl einmal, wie im Chat getippt, auch die Befehle dieser Mod wie `/rngfx stats`. Strg, Shift und Alt müssen genau so gedrückt sein wie eingestellt, F6 und Strg + F6 sind also zwei Tasten.
- Nur wenn kein Fenster offen ist (Chat, Inventar, Menü) und höchstens ein Befehl pro Viertelsekunde, damit gehaltene oder prellende Tasten den Server nicht zuspammen. Von selbst schickt die Mod nichts: Hypixel erlaubt eine Taste pro Befehl, aber keine Automatik.
- Benutzt das Spiel dieselbe Taste (z. B. W für Vorwärts), warnt die Zeile in Gelb. Beides passiert dann bei einem Druck.
- Befehls-Tasten sind nie in Profil-Codes: ein Code von Freunden kann dir keinen Befehl auf eine Taste legen. Gespeichert in `commandKeyList`.

## Leistung

Der Reiter **Leistung** zeigt live, wie viel die Mod von jedem Frame braucht:

- **Überblick:** die Zeit der Mod pro Frame (z. B. „0,15 ms pro Frame“), ihr Anteil an deiner Frame-Zeit und ein Urteil: unter 2 % „Kaum spürbar“, bis 5 % „Leicht spürbar“, darüber „Spürbar“. Darunter die Frame-Zeit des Spiels, die FPS und der langsamste Frame der Mod.
- **Verlauf:** die letzten 300 Frames als Balken, der ganze Frame blass, der Teil der Mod in der Farbe des Reiters, mit Linien bei 60 und 30 FPS. Ruckler der Mod sieht man als Spitze.
- **Teile der Mod:** Drop-Animationen, Sidebar, eigene Hotbar, Inventar auf dem Bildschirm, Statusleiste, Profit-Tracker, Pickaxe Ability, Item-Plan, Don Expresso, Schmiede-Anzeige, dieses Menü, Clip-Aufnahme, Arbeit pro Tick und Chat-Erkennung, jeweils mit Ø pro Frame, Spitze und Aufrufen pro Sekunde, der teuerste oben. Darunter ein Tipp, wo man den teuersten Teil abschaltet oder kleiner stellt. „Messung neu starten“ vergisst die letzten Sekunden.
- **Speicher und Hintergrund:** Arbeitsspeicher des ganzen Spiels, Größe des Clip-Puffers, Item-Bilder im Speicher und wie viele Dateien im Hintergrund gespeichert wurden.

Gemessen wird die Zeit, die der Code der Mod im Render-Thread braucht, gemittelt über die letzten 5 Sekunden. Jede Messung sind zwei Zeitstempel und eine Addition, also ein paar Nanosekunden; sie läuft immer mit. Speichern, Downloads und Preise laufen im Hintergrund und halten keinen Frame auf. Mit der Messung wurden die HUD-Teile schneller: Ein Panel zeichnet seinen Schatten aus 4 statt 8 Ebenen, ein Inventarplatz besteht aus 7 statt rund 20 Flächen. Seit 5.0 werden Profit-Liste, Sidebar und Statusleiste nur ein paarmal pro Sekunde neu gesetzt und dazwischen fertig gezeichnet. Im Test (Software-Rendering) braucht das ganze HUD 0,9 statt 2,6 ms pro Frame, der Dragon Crash 1,0 statt 5,0 ms und Plinko 0,7 statt 2,2 ms; mit einer echten Grafikkarte ist es weniger.

### Keine Ruckler beim ersten Mal

Vieles kostet nur beim ersten Mal Zeit: Java liest eine Klasse, wenn sie gebraucht wird, die Grafikkarte übersetzt einen Shader, wenn mit ihm gezeichnet wird. Mitten im Spiel ist das ein Ruckler. Seit 6.7 erledigt die Mod das vorher und verteilt den Rest:

- **Beim Start:** Klassen, Drop-Listen, Forge-Rezepte und das Album liest ein eigener Thread, der hinter allem anderen zurücksteht. Im Titelbild folgen die Shader der Filme und die Seiten des Menüs, je Bild ein Stück; nach rund zwei Sekunden ist alles bereit. Wer schneller in eine Welt geht oder die Ressourcenpakete neu lädt, bekommt die Shader im Spiel einzeln mit Pausen dazwischen.
- **Menü:** Eine Seite entsteht erst, wenn du sie öffnest; die übrigen macht die Mod danach nebenbei, je Bild eine.
- **Bilder:** Große Bildbögen gehen in Streifen zur Grafikkarte, höchstens 2,5 ms pro Bild, Item-Bilder höchstens 1 ms.
- **Speichern:** Einstellungen, Profile, Pläne, Checklisten, Forge, Statistik und Album schreibt der Hintergrund-Thread, auch den Text dafür macht er.
- **Bazaar-Preise:** Die Antwort (rund 4 MB, alle 10 Minuten) wird in einem Durchgang gelesen, statt dreimal ganz in den Speicher zu wandern: 3,5 statt 142 MB, die Java danach aufräumen muss.
- **Item-Bilder** werden nur neu nachgeschlagen, wenn sich die Item-Liste oder die Ressourcenpakete ändern, statt alle drei Sekunden alle auf einmal.
- **Items von Hypixel** (Bohrer mit jedem Block neu, volle Rucksäcke) liest die Mod, ohne ihre Daten zu kopieren.
- **Clips:** Das Bild wird schon auf der Grafikkarte verkleinert. Bei 2560 × 1440 kopiert der Haupt-Thread so 4 statt 15 MB pro Bild, 30-mal pro Sekunde.
- **Welt hinter Vollbild-Filmen:** Füllt ein Film den ganzen Bildschirm, zeichnet das Spiel die Welt dahinter seit 7.4 nicht mehr. Man sieht sie dort nicht, sie kostet aber Zeit in jedem Bild, am meisten in vollen Lobbys. Selbst in einer leeren flachen Welt kamen die Bilder des Films im Test ohne Grafikkarte so ein Viertel bis ein Drittel schneller (Inferno 348 statt 454 ms, Tarantula ohne Film-Look 99 statt 148 ms). Chunks und Blöcke lädt das Spiel weiter, und sobald der Film ausblendet, ist die Welt wieder da. Der Schalter steht unter Werkzeuge → Leistung → Filme.
- **Ungleichmäßige Bilder:** „Automatisch“ bei der Filmqualität greift seit 7.4 auch ein, wenn nur jedes fünfte Bild zu spät kommt, denn auch das sieht man als Ruckeln. Die Stufe, die auf deinem Computer gepasst hat, gilt beim nächsten Start von Anfang an.
- **Profit-Tracker und Köpfe:** Der Tracker auf dem Bildschirm löste in jedem Bild interne Fehlermeldungen aus, die Java teuer zusammenbaut; eine Animation las die Daten ihres Kopfes in jedem Bild neu. Beides steht jetzt in einer Tabelle.

Das längste Stück Arbeit der Mod am Haupt-Thread, gemessen ohne Grafikkarte, jeweils beim ersten Mal nach dem Spielstart (einzelne Messungen, ein paar Millisekunden Streuung):

| | 6.6 | 6.7 |
|---|---|---|
| Menü zum ersten Mal öffnen | 206 ms | unter 6 ms |
| Phönix-Singularität, Filmstart | 194 ms | 15 ms |
| Phönix, kurzer Flug | 36 ms | 28 ms |
| Revenant-Film | 30 ms | 14 ms |
| Enderman-Film | 28 ms | 8 ms |
| Forge-Seite | 18 ms | 12 ms |
| Shard-Seite | 15 ms | 6 ms |
| Cutscene | 15 ms | 12 ms |
| Banner bei einem Drop | 13 ms | 5 ms |
| Dragon Crash | 16 ms | 16 ms |

Die Startseite des Menüs kam erst nach 6.7 dazu, das erste Öffnen kostete mit ihr wieder 35 ms am Haupt-Thread. Seit 7.4 zeichnet die Mod sie einmal hinter dem Ladebildschirm der ersten Welt, danach sind es 12 ms.

Was beim Phönix und beim Crash bleibt, ist der Speicher für ihre großen Bilder, den ohne Grafikkarte der Prozessor anlegt.

Nachmessen kann man das mit `-Drngdropfx.stutter=all` im Client-Test: Ein zweiter Thread sieht jede Millisekunde nach, was der Haupt-Thread gerade tut, und nennt die längsten Stücke der Mod mit der Stelle im Code (`StutterBench`, `StallWatch`). Dabei spielt ein nachgemachter Server mit: Bohrer, Rucksack, Chat, Aktionsleiste, Sidebar, Tab-Liste mit 80 Zeilen und Truhen.

## Shards

Der Reiter **Shards** ist ein Shard-Lexikon zum Nachschlagen, keine Einstellung. Die Liste der 327 Shards mit Seltenheit, Bereich, Familie, Attribut, Werten, Effekt und Fundorten stammt aus dem Hypixel SkyBlock Wiki (Attributes/List, Dezember 2026), die Kopf-Texturen aus dem NotEnoughUpdates-REPO (MIT-Lizenz, Copyright (c) 2020 Moulberry), mitgeliefert als `assets/rngdropfx/shards.json`.

- **Suche:** nach Name, Attribut, Familie, Stat, Effekt oder Ort, z. B. „magic find“ oder „galatea“. Jedes Wort muss vorkommen.
- **Filter-Chips** in eigenen Farben: Bereich (Kampf, Mining, Angeln, Holzfällen, Farming, Jagd, Zähmen, Verzaubern, Alchemie, Überall, mit der Zahl ihrer Shards), Stat (Magic Find, Attack Speed, Stärke, Schaden, Verteidigung & Leben, Tempo, Intelligenz, Fortune, Wisdom, Angel-, Mining- und Jagd-Werte, Andere Effekte) und Seltenheit. Je Gruppe ist einer gewählt; ein zweiter Klick nimmt ihn wieder weg.
- **Liste:** jeder passende Shard mit Kopf, Name in Seltenheitsfarbe, Seltenheit, Bereich und seinem Effekt („Grants +2–20 Health“). Ein Klick klappt ihn auf: ganzer Effekt, Attribut, Familie und jeder Weg, ihn zu bekommen (Fusion, Charm, Huntrap-Ort, Angeln …).
- Nichts davon wird gespeichert; Suche und Chips ändern nur die Ansicht.

**Animationen für Shard-Drops** sind seit 3.8 aus (einmalig auch bei bestehenden Einstellungen) und werden im Reiter Bereiche mit dem Bereich „Shards“ wieder eingeschaltet. Dort steht auch **Shards ab Seltenheit** (Standard Selten). Erkannt werden dann die CHARM!-Zeile („You charmed the Grove and received 1 Grove Shard!“), Shard-Drops von Bossen und Minibossen („RARE DROP! Revenant Shard“) und Zeilen wie „You caught a Grove Shard!“, aber nur mit Namen von der Shard-Liste. Die Stufe der Animation folgt der Seltenheit: Gewöhnlich und Ungewöhnlich wie ein Selten-Drop, Selten Sehr selten, Episch Extrem selten, Legendär Pray RNGesus.

## Profile und Profil-Codes

### Einstellungen behalten

Ganz oben im Tab **Profile**: „Überall dieselben Einstellungen“ (Standard an). Jede Änderung speichert die Mod in den `config`-Ordner der Instanz und zusätzlich in einen gemeinsamen Ordner außerhalb des Spielordners:

- Windows: `%APPDATA%\rngdropfx`
- macOS: `~/Library/Application Support/rngdropfx`
- Linux: `$XDG_CONFIG_HOME/rngdropfx`, sonst `~/.config/rngdropfx`
- Mit dem Java-Argument `-Drngdropfx.shared=<Ordner>` liegt er woanders, z. B. in einem Cloud-Ordner.

Dort liegen `rngdropfx.json` und die gespeicherten Profile. Beim Start gewinnt die Kopie mit dem jüngeren Speicherzeitpunkt (`savedAt` in der Datei). So startet eine neue Mod-Version, eine neue Launcher-Instanz oder ein aktualisiertes Modpack sofort mit deinen Einstellungen, und eine Datei, die ein Modpack mitbringt oder die liegen bleibt, überschreibt nie deine neueren. Ein Zeitpunkt mehr als einen Tag in der Zukunft gilt nicht.

Gibt es noch gar keine gemeinsame Kopie (der erste Start nach einem Update von 3.7 oder älter), übernimmt die Mod die neueste `rngdropfx.json` einer benachbarten Instanz (CurseForge, Modrinth, ATLauncher, GDLauncher: `<Instanz>/config`; Prism und MultiMC: `<Instanz>/.minecraft/config`) oder aus dem normalen `.minecraft`-Ordner. Dabei zählen nur Dateien desselben Besitzers, und alles, was zu diesem Computer gehört (Clip-Aufnahme, Mikrofon, Chat-Mitschnitt, Internetzugriff, ffmpeg-Pfad, Befehls-Tasten, eigene Chat-Muster), lässt sie weg: ein heruntergeladenes Modpack kann so nichts davon einschleusen. Die Befehls-Tasten legst du nach diesem einen Umzug also neu an.

Darunter steht, woher die Einstellungen beim Start kamen, und „Ordner öffnen“ zeigt den gemeinsamen Ordner. Aus = diese Instanz behält eigene Einstellungen; beim Wieder-Einschalten teilt sie ihre.

### Profil-Codes

Im Tab **Profile** werden deine Einstellungen zu einem Code, den du aufheben oder Freunden schicken kannst (auch `/rngfx profile`).

- **Code kopieren** legt alle Einstellungen, die du geändert hast, als einen Code in die Zwischenablage. Er beginnt mit `RNGFX1-`. Technisch ist es das JSON der geänderten Einstellungen, komprimiert und in URL-sicherem Base64. Mit Standard-Einstellungen ist der Code ganz kurz.
- **Code importieren:** Code einfügen (Strg+V oder „Einfügen“). Die Mod prüft ihn sofort und zeigt, wie viele Einstellungen sich ändern. „Übernehmen“ setzt alles auf die Werte des Codes; was der Code nicht nennt, ist Standard. „Rückgängig“ holt deine Einstellungen von vor dem letzten Import zurück. Im Chat geht das auch mit `/rngfx profile import <code>` und `/rngfx profile undo`.
- **Gespeicherte Profile:** Die aktuellen Einstellungen unter einem Namen speichern (bis zu 20), später laden, ihren Code kopieren oder löschen. Gespeichert in `.minecraft/config/rngdropfx-profiles.json`.
- **Bleibt immer lokal:** Clip-Aufnahme, Mikrofon, Chat-Mitschnitt, Internetzugriff, ffmpeg-Pfad, deine Befehls-Tasten, deine eigenen Chat-Muster und ob Einstellungen geteilt werden sind nie in einem Code und werden von keinem geändert. Ein Code von Freunden kann also keine Aufnahme einschalten. Unbekannte Einstellungen aus neueren Versionen werden übergangen; ein beschädigter Code wird abgelehnt.

## Preise

Jede Animation zeigt, was der Drop wert ist, z. B. „≈ 82,5M Coins · Niedrigster BIN“ in Münzgold unter dem Namen. Gibt es mehrere Drops auf einmal, ist es der beste: beim Dragon Crash der Drop mit dem höchsten Multiplikator auf der Leiter, beim Plinko die Belohnung mit dem höchsten Preis (mit Anzahl), unten unter der Liste. Im Movie Mode steht der Preis im Abspann als „Einspielergebnis“.

- Items aus dem **Bazaar** (z. B. Verzauberungsbücher, Null Atom) bekommen den Sofort-Kaufpreis aus der öffentlichen Hypixel-API (`api.hypixel.net/v2/skyblock/bazaar`, ohne API-Key), höchstens alle 10 Minuten neu geladen.
- Alles andere bekommt den **niedrigsten BIN** im Auktionshaus von [sky.coflnet.com](https://sky.coflnet.com). Pets werden nach ihrer Seltenheit gesucht, die aus der Farbe des Namens im Chat kommt.
- **Runen** (z. B. „Pestilence Rune I“) haben bei SkyCofl eigene Namen (`RUNE_ZOMBIE_SLAYER`) und einen Filter für die Stufe. Die Mod sucht beides über die SkyCofl-Suche und nimmt den niedrigsten BIN genau dieser Stufe.
- Gesendet werden nur Item-IDs, nichts über dich. Der Preis wird geladen, sobald der Drop im Chat steht, und ist meist da, bevor die Animation ihn zeigt; bis dahin steht dort „Preis wird geladen …“, ohne Marktpreis „Kein Marktpreis“.

Abschalten: Menü → Bilder → **Preise anzeigen**. Mit „Downloads: AUS“ gibt es ebenfalls keine Preise.

## Revenant Horror

Bei Revenant-Drops (ab VERY RARE) spielt ein kurzer **Film** nachts auf einem Friedhof, gefilmt wie der [Voidgloom-Film](#film-look) mit Handkamera, Tiefenunschärfe und Glühen. Der Friedhof ist für jede der vier Kameras eigens in Blender gebaut und gemalt: Kapelle, Grabsteine, Laternen, tote Bäume und Nebel unter dem Vollmond. Was sich bewegt, kommt aus dem Spiel dazu und wird vom Licht der Laternen getroffen. Der Revenant Horror liegt in Diamantrüstung auf der Bank einer **Guillotine**, den Kopf im Halsbrett, und starrt mit roten Augen in die Kamera. Ein kurzer Trommelwirbel, die Klinge zittert, und nach einer halben Sekunde reißt das Seil von selbst: Die Klinge saust herunter, mit Bewegungsunschärfe. Niemand muss dafür etwas tun.

- **Guter Drop** (ab PRAY RNGESUS, z. B. **Warden Heart**, **Shard of the Shredded**, **Beheaded Horror**): Der Kopf fällt ab, prallt auf, rollt vom Gerüst auf die Kamera zu, und dein Drop rollt aus ihm heraus. Danach die große Enthüllung mit Lichtstrahlen und Konfetti.
- **Kleiner Drop** (darunter, z. B. **Undead Catalyst** oder **Revenant Catalyst**): Die Klinge bleibt mit einem Klong im Hals stecken, „Steckt fest!“. Der Kopf bleibt dran, stattdessen läuft grüne Zombie-Soße die Guillotine herunter, und dein Drop rutscht mit ihr heraus. Die Enthüllung ist kleiner.

Die Szene dauert knapp 6 Sekunden (grüne Soße: 5,5) und läuft standardmäßig als Vollbild. Im Menü (Cutscenes → Revenant Horror) stellst du ein, ab welcher Stufe die Guillotine läuft und ab welcher Stufe der Kopf abfällt, und wählst die Drops einzeln. Steht der Bereich Revenant auf Anti Downtime, kommt nur das Banner. Testen: `/rngmation revenant` (Kopf ab) oder `/rngmation revenant poor` (grüne Soße).

## Tarantula Broodfather

Bei Drops der Tarantula Broodfather (ab CRAZY RARE) spielt der Film **Kokon**. Er dauert 7 Sekunden und ist echtes 3D wie die [Singularität](#singularität): Das Spiel rechnet jedes Bild live, so scharf wie dein Fenster und so flüssig wie deine Bildrate.

1. **Kokon:** In ihrer dunklen Höhle hängt ein Kokon, rundum eingesponnen. Kein Licht dringt heraus, aber etwas darin schlägt und tritt.
2. **Riss:** Die Hülle zerfällt in fünf Schritten, jeder schneller als der davor. Jedes Mal reißen ein paar Bänder und fliegen davon, und immer mehr Licht bricht durch die Seide.
3. **Drop:** Im sechsten Schritt platzt der Rest, und aus dem Licht kommt dein Drop, darunter Name und Preis.
4. **Ausklang:** Das Licht erlischt, und du bist zurück im Spiel.

**Das Licht verrät den Drop.** Es hat die Farbe seines Namens: lila bei einem epischen Drop wie der Fly Swatter, golden bei einem legendären wie Digested Mosquito. Und je seltener er ist, desto heller leuchtet es, am hellsten beim Primordial Eye.

Bild und Ton sind auf den Schlag genau zueinander geschnitten. Deshalb läuft der Film immer in seinem eigenen Tempo; die Einstellung „Dauer“ ändert ihn nicht. Die Rücktaste blendet ihn jederzeit aus. Was du hörst, sind echte Aufnahmen: ein Herz, ein knarrendes Seil, der Kokon aus zerreißenden Bettlaken. Die Musik ist für diesen Film geschrieben.

Die Höhle besteht aus rund 4.200 Kästen, der Kokon und was von ihm davonfliegt aus bis zu 1.200. Die Lampe über der Höhle und das Licht im Kokon werfen echte Schatten, und beide sieht man in der staubigen Luft. Was vorbeirast, verwischt wie vor einer echten Kamera. Sinkt die Bildrate, spart der Film von selbst: zuerst an Kantenglättung und Lichtstrahlen, dann an Tiefenunschärfe, zuletzt an Bewegungsunschärfe und dunklen Ecken. Ist der Film-Look aus, macht die Grafikkarte bei den Shadern nicht mit oder reicht auch die niedrigste Stufe nicht, spielt die Mod denselben Film vorab gedreht ab, mit 30 Bildern pro Sekunde. Wie der Film entstanden ist, steht in [`film/tarantula`](film/tarantula/README.md).

Im Menü (Szenen → Tarantula) stellst du ein, ab welcher Stufe der Film läuft, wählst die Drops einzeln und siehst ihn dir mit drei verschiedenen Drops an. Steht der Bereich Tarantula auf Anti Downtime, kommt nur das Banner. Testen: `/rngmation tarantula` (oder mit `swatter`, `mosquito`, `eye`).

## Inferno Demonlord

Bei Drops des Inferno Demonlord (ab RARE) spielt der Film **Teufelswürfel**. Ein Würfel entscheidet, und nur nach einer 6 kommt vielleicht noch einer.

1. **Altar:** Ein Altar aus Blöcken über einem See aus Lava, dahinter die Burg mit ihren Hörnern. Kurz ist es still.
2. **Wurf:** Ein brennender Würfel fällt vom Himmel, schlägt ein und rollt in Zeitlupe weiter.
3. **Kante:** Er steht auf der Kante, neigt sich zu der einen Zahl, dann zu der anderen, und fällt. Bei 1 bis 5 war es das.
4. **Nach einer 6:** „6 + ?“ Alles hält den Atem an. Manchmal bleibt es bei der 6, manchmal fällt ein zweiter Würfel vom Himmel.
5. **Drop:** Die Zahl schlägt ein, die Würfel bekommen Risse und bersten, und aus der Glut steigt dein Drop, darunter Name und Preis.

**Jeder Drop hat seine Zahl,** und je höher sie ist, desto seltener ist er. Der Drop bestimmt den Wurf, die Würfel lügen also nie:

| Wurf | Drop |
| --- | --- |
| 1 | Bundle of Magma Arrows, Wisp's Ice-Flavored Water |
| 2 | Lavatears Rune, Mana Disintegrator |
| 3 | Kelvin Inverter, Scorched Power Crystal |
| 4 | Duplex |
| 5 | Scorched Books, Archfiend Dice |
| 6 | Smoldering VI |
| 6 + 2 = 8 | Fiery Burst Rune |
| 6 + 3 = 9 | High Class Archfiend Dice |
| 6 + 4 = 10 | Subzero Inverter |
| 6 + 5 = 11 | Wilson's Engineering Plans |
| 6 + 6 = 12 | Sharpness VII |
| **7 7 7** | Flame Dye, der **Teufelswurf** |

Die 7 steht auf keinem Würfel, und 6 + 1 fällt nie. Nur bei einer Dye brennt sich in die 6 ein siebtes Auge. Der zweite Würfel zeigt auch eine 7, und dann kommt noch ein dritter.

Der Film dauert mit einem Würfel knapp 7 Sekunden, mit einer 6 gut 8, mit zwei Würfeln 11 und beim Teufelswurf 13. Bis die erste Zahl liegt, sehen und klingen alle gleich. Mit der Zahl wachsen danach die Flammen: Ab 10 brennt ein Ring um den Altar, und beim Teufelswurf brennt die ganze Arena. Die Flame Dye spielt deshalb diesen Film statt der [Dye-Animation](#dyes), es sei denn, du schaltest sie auf der Inferno-Seite aus.

Die Arena ist ganz aus Blöcken gebaut, jeder so groß wie ein Würfel und mit 16 × 16 Pixeln bemalt: der runde Altar, die Säulen mit ihrem Magma, die Burg, der Lavasee und die Lavafälle. In Blender hat sie Licht, Schatten und Spiegelungen bekommen, wie mit einem guten Shader-Paket, für jede der fünf Kameras eigens. Würfel, Flammen, Funken und Splitter davor sind aus denselben Pixeln. Bild und Ton sind auf den Schlag genau zueinander geschnitten, deshalb ändert die Einstellung „Dauer“ diesen Film nicht. Was du hörst, sind echte Aufnahmen von Stein, Feuer und Kanonen; die Musik ist für diesen Film geschrieben, für jeden der vier Ausgänge eigens. Wie er entstanden ist, steht in [`film/inferno`](film/inferno/README.md).

Im Menü (Szenen → Inferno) stellst du ein, ab welcher Stufe der Film läuft, wählst die Drops einzeln und siehst dir alle vier Ausgänge an: kleine Zahl, nur die 6, 6 + 6 und 7 7 7. Steht der Bereich Inferno auf Anti Downtime, kommt nur das Banner. Testen: `/rngmation inferno` (oder mit `kelvin`, `archfiend`, `smoldering`, `dice`, `inverter`, `sharpness`, `dye`).

## Scatha

Findest du ein **Scatha-Pet** (`PET DROP! Scatha`), snipest du den Scatha in einer Kristallhöhle der Crystal Hollows, gefilmt wie der [Voidgloom-Film](#film-look) mit Tiefenunschärfe, Bewegungsunschärfe und Glühen. Die Höhle mit ihren leuchtenden Gemstones, Pfützen und Laternen ist für jede der vier Kameras eigens in Blender gebaut und gemalt. Der Scatha sieht aus wie im Spiel: eine Kette aus Köpfen mit der Haut des Scatha-Pets. Hier hat er fünf Teile, und auf seinem Rücken wachsen Kristalle in den Farben des Loots, der in jedem Teil steckt.

1. **Annäherung**: „Du hörst, wie sich etwas nähert …“, dreimal das Schmatzen, und der Scatha kriecht aus dem Dunkel auf die Kamera zu.
2. **Zielfernrohr**: Du legst an. Im Zielfernrohr siehst du Fadenkreuz und Entfernung, links die fünf Teile des Scatha, rechts den Loot.
3. **Vier Schüsse**: Teil für Teil, vom Schwanz nach vorn: Mündungsfeuer, Rückstoß, Leuchtspur, Treffer. Jeder Teil fliegt in Stücken davon und droppt seinen Teil vom Loot des Scatha:
   - Schwanz: 4 Worm Membrane
   - Rumpf: je 32 Flawed Amethyst und Flawed Sapphire
   - Rumpf: je 32 Flawed Jade und Flawed Amber
   - Hals: 32 Flawed Topaz, in einem von zehn Kämpfen dazu die Dwarven O's Block Bran
4. **Headshot**, als eigene Szene: Du hältst den Atem an (der Herzschlag ist zu hören, das Fadenkreuz wird rot), dann fliegt die Kamera neben der Kugel in Zeitlupe durch die Höhle: Kupfer mit Zügen vom Lauf und einer Spitze aus Amethyst. Der Kopf hält kurz still und platzt in Stücke aus Amethyst, „HEADSHOT!“, und aus der Wolke steigt das Scatha-Pet.
5. **Enthüllung**: das Pet mit Lichtstrahlen, sein Name und sein Preis.

Seit SkyBlock 0.28 (Dezember 2026) droppt der Scatha das Pet nur noch in **Common**; Rare, Epic und Legendary entstehen erst durch Upgrades. Deshalb gibt es für jedes Scatha-Pet denselben Headshot. Die Haut lädt die Mod einmal von Mojangs Textur-Server (`textures.minecraft.net`, wie das Spiel bei Köpfen) und speichert sie bei den Item-Bildern; ohne Internet sind die Köpfe aus poliertem Schwarzstein. Die Szene dauert etwa 12 Sekunden und läuft standardmäßig als Vollbild. Steht der Bereich Pets oder Mining auf Anti Downtime, kommt nur das Banner. Testen: `/rngmation scatha`.

**Kill ohne Pet:** Tötest du einen Scatha und er droppt kein Pet, läuft ein kurzer Film, knapp 3 Sekunden: Der letzte Schuss geht am Kopf vorbei in einen Kristall, der Scatha gräbt sich ein, dazu „DANEBEN!“ (Schalter „Kurzer Fehlschuss bei jedem Kill“, standardmäßig an). Den Headshot gibt es nur mit Pet. Die Mod wartet dafür auf die Zeile `You hear the sound of something approaching...`, sucht danach das Namensschild eines Scatha und merkt am Leben auf dem Schild, dass er tot ist. Ein Stoneworm löst nichts aus. Der Kill zählt nicht als Drop. Testen: `/rngmation scatha kill`.

**Pet ohne Chat-Zeile:** Liegt in einem Gebiet mit Drops plötzlich ein neues Pet mit Level 1 in deinem Inventar und stand dazu nichts im Chat, startet die Animation trotzdem. Das gilt für alle Pets außer denen aus Menüs (Truhen, Auktionshaus, Pet-Menü) und nicht im Hub, wo Kat Pets zurückgibt.

## Tiki Tiki

Die Drops des Seemonsters **Wiki Tiki** spielen den **Tiki-Tiki-Turm** aus vier Reihen mit je vier Kisten, wie ein Turm-Glücksspiel. Jede Kiste hat eine Chance von 25 %. Von unten nach oben steht jede Reihe für einen Drop:

| Reihe | Drop |
|---|---|
| 1 | Bobbin' Scriptures |
| 2 | Troubled Bubble |
| 3 | Tiki Mask |
| 4 (oben) | Aquamarine Dye |

In jeder Kiste steckt eine Tiki-Maske. Die erste Maske legt die Augenfarbe fest, weiter hoch geht es nur mit gleichen Augen. Oben zählt zusätzlich die Aura, ein leuchtender Rahmen um die Masken der letzten beiden Reihen: Nur mit gleichen Augen **und** gleicher Aura gibt es die Dye, „PERFEKTER TURM!“. Dein Drop entscheidet, wie hoch du kommst: Bei einer Tiki Mask scheitert die oberste Reihe an anderen Augen oder an der falschen Aura, danach decken sich die übrigen Kisten auf.

Gedreht ist das als Film in einer nächtlichen Sumpflagune: Das Wasser brodelt, zwei Augen leuchten in der Tiefe, und mit dem ersten Schlag der Trommel bricht der Wiki Tiki durch, ein Turm aus altem Holz mit seinem Kopf obendrauf, der einen Ring aus Feuer sprüht. Die Kamera taucht zur untersten Reihe und wird mit jedem Treffer eine Reihe höher gerissen. Die gewählte Kiste springt heraus, dreht sich um und zeigt eine geschnitzte Maske; passen die Augen, schießt ein Strahl von Maske zu Maske und die Feuerschalen der Reihe gehen an. Links steht, welcher Drop auf welcher Reihe liegt. Passt es nicht, gehen die Feuer aus und die Maske, die gepasst hätte, blinkt. Bei der Dye läuft das Licht durch den ganzen Turm bis in den Kopf und als Säule in den Himmel. Masken, Turm und Lagune sind eigene Modelle (`blender/tiki.py`, `blender/bayou.py`).

Dazu läuft ein eigenes **Musikstück** der Mod: Marimba, Bass, Holztrommeln, Congas, Muschelhorn und Bambusflöte. Es folgt dem Film: ruhig in der Lagune, das Muschelhorn, wenn der Turm auftaucht, Trommeln beim Klettern, und zur Dye setzt die Flöte mit dem Thema ein. Scheitert eine Reihe, läuft es aus wie ein Tonband ohne Strom. Geschrieben und gespielt wird es von einem Skript (`music/tiki_lagoon.py`), ohne fremde Aufnahmen. Die Szene dauert 9 bis 13 Sekunden und läuft standardmäßig als Vollbild; nach dem Update auf 5.5 schaltet sich das einmal ein, danach gilt dein Schalter. Steht der Bereich Angeln auf Anti Downtime, kommt nur das Banner. Testen: `/rngmation tiki [scriptures|bubble|mask|dye]`.

### Der eigene Song

Ein **eigenes Ressourcenpaket** ersetzt die Musik durch deinen Song (z. B. „Tiki Tiki"). Es reicht, wenn darin die Datei `assets/rngdropfx/sounds/tiki_tiki.ogg` liegt:

- **Beim Fang**: Sobald du einen Wiki Tiki angelst (`… you have disturbed the Wiki Tiki! …`), läuft der Song 5 Sekunden im Hintergrund und blendet dann aus.
- **Beim Turm**: Beginnt der Tiki-Tiki-Turm, läuft der Song wieder von vorn, also mit dem Intro, statt der Musik der Mod, und blendet aus, wenn die Kisten scheitern oder die Szene endet.

**Schnell:** Die Vorlage von der Download-Seite entpacken und deine eigene Musikdatei (mp3, m4a, wav …) auf `PACK-BAUEN.bat` ziehen. Das Skript wandelt sie mit [ffmpeg](https://ffmpeg.org/download.html) in OGG Vorbis um, baut `RNG-Drop-FX-Tiki-Tiki.zip` und legt es in `.minecraft/resourcepacks`, falls es den Ordner gibt. Auf macOS und Linux: `sh pack-bauen.sh <datei>`. ffmpeg musst du selbst installieren (oder `ffmpeg.exe` neben das Skript legen). Die Skripte laden nichts herunter; die Musik kommt immer von dir.

So baust du das Paket von Hand:

1. Eine Musikdatei, die du selbst besitzt, ins Format **OGG Vorbis** umwandeln (z. B. mit Audacity) und `tiki_tiki.ogg` nennen. Streaming-Apps geben keine Dateien heraus.
2. Ein Ressourcenpaket mit diesem Aufbau anlegen (die Vorlage ohne Song gibt es auf der Download-Seite):

```
RNG-Drop-FX-Tiki-Tiki/
├── pack.mcmeta              {"pack": {"description": "Tiki Tiki", "min_format": 88, "max_format": 88}}
└── assets/rngdropfx/
    └── sounds/tiki_tiki.ogg
```

3. Den Ordner nach `.minecraft/resourcepacks/` legen und im Spiel unter Optionen → Ressourcenpakete aktivieren.

Eine `sounds.json` mit dem Sound `tiki_tiki`, wie in älteren Vorlagen, stört nicht und kann auch auf eine anders benannte Datei zeigen. Die Seite Tiki Tiki im Menü sagt, welche Musik gerade spielt, auch wenn die Datei kein OGG Vorbis ist (eine umbenannte mp3 spielt Minecraft nicht ab); dann läuft die Musik der Mod.

Ohne Paket läuft beim Fang nichts. Immer die Musik der Mod: Menü (Szenen → Tiki Tiki) → „Eigener Song für Tiki Tiki" aus.


## Drops pro Szene

Dragon Crash, Dungeon-Slots, Voidgloom, Revenant, Tarantula, Inferno und Tiki Tiki listen im Menü (Cutscenes, im Abschnitt der Szene) jeden Drop, den sie kennen, mit Item-Bild und eigenem Schalter. An heißt: Dieser Drop spielt die Szene. Aus heißt: nur das Banner (oder die Cutscene, wenn er dafür groß genug ist).

- Solange du einen Schalter nicht umlegst, folgt er der Regel der Szene: ab welcher Stufe, beim Crash ab welchem Wert.
- Ein umgelegter Schalter gilt, egal was die Regel sagt.
- Drops, die eine Szene nicht kennt, gehen immer nach der Regel.

## Vollbild und Chat ausblenden

Im Menü (Allgemein → Animationen) hat jede Animation zwei eigene Schalter: Banner, Cutscene, Movie Mode, Dragon Crash, Nucleus Plinko, Phoenix Pet, Dungeon-Slots, Voidgloom Seraph, Revenant Horror, Tarantula Broodfather, Inferno Demonlord, Scatha und Wiki Tiki.

- **Vollbild**: Die Animation läuft groß auf einer eigenen Bühne im Abendlicht der Szene mit weichen Lichtern und aufsteigendem Staub, statt klein über der Welt. Banner, Crash, Plinko und Slots werden dabei so groß wie möglich gezeichnet, Cutscene und Film drehen die Kamera nicht. Ohne Vollbild laufen Voidgloom, Revenant, Tarantula, Inferno, Scatha und Tiki Tiki in einem Fenster über der Welt. Standard: an bei Phönix, Voidgloom, Revenant, Tarantula, Inferno, Scatha und Tiki Tiki.
- **Chat aus**: Der Chat ist versteckt, solange die Animation läuft oder in der Warteschlange steht, damit die Chat-Zeile den Drop nicht verrät. Bei Plinko gilt das schon, während die Mod die Beute-Zeilen des Nucleus-Runs sammelt. Öffnest du den Chat mit `T`, siehst du ihn trotzdem. Standard: bei allem außer dem Banner an.
- Zwei Knopfzeilen schalten Vollbild oder Chat aus für alle Animationen auf einmal an oder aus.
- **Taste `F9`** (Steuerung → RNG Drop FX → „Filme: Vollbild oder kleines Fenster“): stellt alle Filme und Szenen zwischen Vollbild und kleinem Fenster um, ohne Menü. Läuft gerade einer, wechselt er sofort. Läuft keiner und ist mindestens einer auf Vollbild, werden alle klein. Das Banner behält seine Größe. Über der Hotbar steht kurz, was jetzt gilt; die Wahl bleibt gespeichert.

## Nucleus-Plinko

Nach einem Crystal-Nucleus-Run schickt Hypixel laut [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/Crystal_Nucleus) die Meldung `CRYSTAL NUCLEUS LOOT BUNDLE` mit allen Belohnungen. Die Mod sammelt diese Zeilen und zeigt ein Plinko-Brett mit 8 Stiftreihen und 9 Fächern. Jede Belohnung fällt als silberne Kugel mit einem „?“ durch die Stifte. Was drin ist, siehst du erst, wenn die Kugel in ihr Fach fällt: Das Fach blitzt auf und das Item springt heraus.

Die Fächer richten sich nach dem **Wert der Kugel** (Preis mal Anzahl), je weiter innen, desto mehr:

| Fach | Wert | Zum Beispiel |
|---|---|---|
| Mitte: **JACKPOT** | egal | Divan's Alloy, Jade Dye, Quick Claw |
| daneben | ab 500k | Flawless Gemstones, Jaderald, Precious Pearl, Gemstone Mixture |
| | ab 100k | Divan Fragment, Claw Fossil, Recall Potion |
| | ab 15k | Fine Gemstones, Helix Fossil, Pickonimbus |
| außen | darunter | Powder, Kristalle, Essence, Oil Barrel, Prehistoric Egg |

**Multiplikatoren:** Jedes Fach trägt wie im echten Plinko einen Faktor: in der Mitte 100x, dann 25x, 5x, 2x und ganz außen 0,5x. Fällt eine Kugel hinein, springt ihr Faktor heraus („+25x“), und oben rechts wächst die Summe des ganzen Runs. Nach der letzten Kugel leuchtet sie noch einmal auf. Die Faktoren sind nur Show, am Profit ändern sie nichts. Der Schalter „Multiplikatoren“ (Szenen → Plinko) blendet sie aus; dann stehen unter den Fächern wieder die Werte.

Es zählen die Preise von jetzt: Wird ein Item teurer, rückt es nach innen. Ohne Preis (kein Internet) gilt die Liste oben, Stand Dezember 2026; Items, die sie nicht kennt, landen nach ihrer Seltenheitsfarbe. Rechts neben dem Brett steht jede Belohnung mit ihrem Wert; nach der letzten Kugel rückt die wertvollste nach oben. Darunter steht die Abrechnung: Wert der Beute, was der Run verbraucht hat, der **Profit** und nach mehreren Runs der Durchschnitt. Der Profit-Tracker rechnet mit denselben Zahlen. Der Weg jeder Kugel steht vorher fest, sie landet also immer im richtigen Fach. Landet eine Kugel im Jackpot, gibt es Fanfare, Konfetti und „JACKPOT!“. Danach spielt das Jackpot-Item seine eigene Drop-Animation (Cutscene); das lässt sich abschalten. Die Dye ist der größte Jackpot (RNGESUS INCARNATE), dann Divan's Alloy (PRAY RNGESUS), dann Quick Claw (CRAZY RARE).

Die genaue Form der einzelnen Belohnungszeilen ist im Wiki nicht dokumentiert. Die Mod versteht darum Mengen als `2x Item`, `Item x2` und `Item (2)`. Testen geht ohne Run mit `/rngmation plinko`, `/rngmation plinko claw`, `/rngmation plinko dye` oder den Knöpfen im Menü.

## Item-Bilder

Banner, Cutscene und Plinko zeigen das echte Bild des Items. Die Quelle stellst du im Menü unter „Bilder“ ein:

| Einstellung | Reihenfolge |
|---|---|
| Automatisch (Standard) | Resourcepack, dann Internet-Bild, dann Minecraft-Item |
| Resourcepack | nur Resourcepack und Minecraft-Item, keine Bild-Downloads |
| Internet | zuerst Internet-Bild |
| Aus | nur das Symbol des Bereichs |

- **Resourcepack / FurfSky:** Hypixel gibt SkyBlock-Items ein eigenes Item-Modell (`hypixel_skyblock:item/...`). Hat ein aktiver Resourcepack dieses Modell, zeichnet die Mod das Item damit. Mit [FurfSky Reborn](https://furfsky.net/) und [Catharsis](https://modrinth.com/mod/catharsis) siehst du so die FurfSky-Texturen. Die Items tragen außerdem ihre SkyBlock-ID, wie auf Hypixel. FurfSky-Texturen sind **nicht** in dieser Mod enthalten: Die Seite nennt keine Lizenz, die das Weitergeben erlaubt. Sie kommen nur aus deinem eigenen installierten Pack.
- **Internet:** Die Itemliste kommt von der öffentlichen Hypixel-API (`api.hypixel.net/v2/resources/skyblock/items`, ohne API-Key), die Bilder vom Icon-Dienst von [sky.coflnet.com](https://sky.coflnet.com). Beides wird unter `.minecraft/config/rngdropfx/` gespeichert, die Itemliste alle 3 Tage erneuert. Es werden keine persönlichen Daten gesendet. Mit „Downloads: AUS“ lädt die Mod nichts.
- **Minecraft-Item:** Ohne bessere Quelle zeigt die Mod das Grundmaterial (z. B. den Kopf mit Skin) oder das Bereichssymbol.

**Pets und Dyes** fehlen in Hypixels Itemliste. Für sie bringt die Mod die Köpfe von 92 Pets und 68 Dyes mit (`assets/rngdropfx/heads.json`, Skin-Texturen aus dem NotEnoughUpdates-REPO, MIT-Lizenz, Copyright (c) 2020 Moulberry). So zeigen auch die Totem-Animation von Minecraft und die Szenen den echten Kopf statt des Bereichssymbols. Gefunden werden Namen wie „Jade Dye“, „Scatha Pet“, „[Lvl 1] Scatha“ oder „Legendary Ender Dragon“.

Seltene Spawns sind Kreaturen, keine Items, und haben deshalb kein Bild in der Itemliste. Golden Goblin, Diamond Goblin und Minos Inquisitor bekommen ihren eigenen Kopf (Texturen aus dem NotEnoughUpdates-REPO). Der Vanquisher bekommt einen Wither-Skelett-Schädel, der Special Zealot eine Ender-Truhe.

Fischst du ein seltenes Mob hoch, das eine Cutscene auslöst (zum Beispiel Titanoboa, Lord Jawbus oder Wiki Tiki), stört kein Film den Kampf: Die Cutscene startet erst, wenn das Mob tot ist. Das Gleiche gilt für den Minos Inquisitor und für jeden anderen seltenen Spawn, wenn du seinen Bereich auf Cutscene stellst. Reine Banner kommen wie bisher sofort.

- Die Mod liest dafür das Namensschild über dem Mob. Tot ist es, wenn dort 0 Leben steht oder das Schild in deiner Nähe verschwindet.
- Bringt der Kill selbst einen Drop mit eigenem Film, läuft nur dieser.
- Stirbst du und wachst weit weg auf, wartet der Film, bis du das Mob wieder siehst und es stirbt. Verlässt du die Insel oder verschwindet das Mob nach 6 Minuten von selbst, kommt kein Film. Gezählt ist der Spawn trotzdem.
- Findet die Mod 15 Sekunden lang kein Namensschild, zeigt sie nur das Banner. Wie das Schild wirklich aussah, steht dann im Bericht von `/rngfx report` unter „Last rare mob“. Das genaue Format ist noch nicht auf Hypixel geprüft.

## Installation

1. [Fabric Loader](https://fabricmc.net/use/) 0.20.1 oder neuer für Minecraft 26.2 installieren.
2. [Fabric API](https://modrinth.com/mod/fabric-api) für 26.2 in den `mods`-Ordner legen.
3. `rng-drop-fx-7.4.jar` in den `mods`-Ordner legen.
4. Optional für FurfSky-Texturen: [Catharsis](https://modrinth.com/mod/catharsis) und [FurfSky Reborn](https://furfsky.net/) installieren.

Minecraft 26.2 braucht Java 25. Der offizielle Launcher bringt es mit.

## Selbst bauen

```bash
./gradlew build
```

Dafür brauchst du ein JDK 25. Die fertige Mod liegt dann in `build/libs/rng-drop-fx-7.4.jar`.

### Bilder aus Blender

Die Effekte der Animationen sind in Blender (Cycles) gerendert und liegen fertig in der Mod: Lichtkegel, Strahlen, Funken, Farbkrone, Spritzer und Schlieren der Dyes, Feuerball, Flammen und Rauch, der Ender-Drache aus Blöcken mit eigenen Pixel-Texturen, Münzen, Hebel, Kugeln und Slot-Automat, dazu Mond, Wolken, Klingenbögen, Explosion und Aura des Voidgloom-Anime und Mond, Nebel, Wolkenmeer, Rauch und violettes Feuer des Voidgloom-Kinofilms, der Friedhof und die Klinge des Revenant-Films, die Kristallhöhle und die Kugel des Scatha-Films, der Altar über der Lava im Inferno-Film. Die Skripte dazu stehen in `blender/`. Die beiden Bilderbögen des Phönix für den kurzen Flug kommen aus `film/phoenix/sheets.py`, dem Entwurfsprogramm des langen Films. Materialien, Ton und die vorab gedrehte Fassung des Tarantula-Films macht [`film/tarantula`](film/tarantula/README.md), Flammen und Ton des Inferno-Films [`film/inferno`](film/inferno/README.md). Zum Bauen der Mod brauchst du Blender nicht, nur wenn du die Bilder ändern willst:

```bash
pip install bpy numpy scipy pillow     # Blender als Python-Paket
cd blender
python bake.py                         # alles neu rendern und auf die Bögen packen
python bake.py --quick fire            # nur ein Skript, klein und körnig zum Ausprobieren
python ../film/phoenix/sheets.py       # der Phönix des kurzen Flugs; danach python pack.py
```

Die Bögen landen in `src/main/resources/assets/rngdropfx/textures/baked/`. Jedes Bild ist auf seinen Inhalt zugeschnitten, und große Bögen liegen als JPEG mit einem grauen Bild für die Deckkraft bei. Jeder Bogen hat dazu zwei kleinere Fassungen, damit klein gezeichnete Bilder ruhig aussehen. Zusammen brauchen die Bögen so rund 40 % weniger Grafikspeicher als in 5.3; nur der Drache braucht mehr, weil er mehr als doppelt so hoch aufgelöst ist. Die gemalten Kulissen der Filme liegen als `plates/` daneben, mit den Zahlen ihrer Kamera in `atlas.json`.

## Befehle

| Befehl | Wirkung |
|---|---|
| `/rngmation` | Einstellungsmenü öffnen (auch `/rngfx menu`) |
| `/rngfx trophies` | Trophäenschrank öffnen (auch `/rngmation trophies`) |
| `/rngfx hud` | HUD-Editor öffnen: HUD verschieben und vergrößern |
| `/rngfx cursor` (`on`, `off`) | eigenen Mauszeiger umschalten, an- oder ausschalten |
| `/rngfx ui` (`on`, `off`) | eigene UI als Ganzes umschalten, an- oder ausschalten |
| `/rngfx clip` | die letzten Sekunden jetzt als Clip speichern |
| `/rngfx lootbox` | Beispiel-Loot in weißen Boxen vor dich legen; nur du siehst ihn, er zählt nirgends |
| `/rngfx chatlog` | Chat-Mitschnitt an oder aus |
| `/rngfx report` | Prüfbericht: was Hypixel schickt und was die Mod daraus liest, in die Zwischenablage und nach `rngdropfx/report.txt` |
| `/rngfx profit` | Profit-Seite öffnen; `stats` öffnet die Statistik; `start [Name]`, `pause`, `resume`, `finish [Name]`, `discard` steuern den eigenen Tracker |
| `/rngfx waypoint` | Punkt setzen; `add <Name>` mit Namen, `next` und `back` gehen die Route weiter und zurück, `undo` nimmt den letzten Punkt weg, `record` nimmt auf, `menu` öffnet die Seite |
| `/rngfx users` | Seite der Mod-Nutzer; `on` und `off` teilen deine Schrift oder nicht, `code` kopiert deinen Code, `add <Code>` nimmt den eines Freundes |
| `/rngfx profile` | Einstellungen als Profil-Code kopieren; `import <code>` übernimmt einen, `undo` macht den letzten Import rückgängig |
| `/rngmation plinko [none\|claw\|alloy\|dye]` | Plinko mit einem Test-Beutepaket (auch `/rngfx plinko`) |
| `/rngmation cutscene [stufe]` | Test-Cutscene; im Movie Mode als Film (auch `/rngfx cutscene`) |
| `/rngmation movie [stufe]` | Test-Film im Movie Mode, auch wenn er aus ist (auch `/rngfx movie`) |
| `/rngmation phoenix [flight\|singularity]` | Phönix-Animation: der eingestellte Film oder der genannte (auch `/rngfx phoenix`) |
| `/rngmation slots` | Dungeon-Slotmaschine mit einem zufälligen Dungeon-Drop (auch `/rngfx slots`) |
| `/rngmation voidgloom [core\|dye\|upgrade\|skin\|small]` | Voidgloom-Film; `core` (Standard), `dye`, `upgrade` und `skin` mit dem Licht vor dem Drop, `small` als normaler Drop (auch `/rngfx voidgloom`) |
| `/rngmation revenant [good\|poor]` | Revenant-Guillotine: `good` Kopf ab, `poor` grüne Soße (auch `/rngfx revenant`) |
| `/rngmation tarantula [swatter\|mosquito\|eye]` | Tarantula-Film „Kokon“ mit diesem Drop, vom matten bis zum hellsten Licht; ohne Angabe `mosquito` (auch `/rngfx tarantula`) |
| `/rngmation inferno [kelvin\|archfiend\|smoldering\|dice\|inverter\|sharpness\|dye]` | Inferno-Film „Teufelswürfel“ mit diesem Drop, von der 3 bis zum Teufelswurf; ohne Angabe `inverter` (auch `/rngfx inferno`) |
| `/rngmation scatha` | Scatha-Sniper-Schuss mit Headshot (auch `/rngfx scatha`) |
| `/rngmation tiki [scriptures\|bubble\|mask\|dye]` | Tiki-Turm bis zu diesem Drop; ohne Angabe die Dye (auch `/rngfx tiki`) |
| `/rngmation crash [loot] [augen]` | Dragon Crash, z. B. `pearlescent_dye` (120x bis 1000x), `pet_legendary` (100x), `power_vii` (75x), `dragon_claw` oder `random`; `augen` = 1 bis 8 Summoning Eyes fürs Intro (auch `/rngfx crash`) |
| `/rngfx test [stufe] [bereich]` | Test-Animation, z. B. `/rngfx test pray_rngesus slayer_voidgloom`; zählt nicht und kommt nicht ins Album |
| `/rngfx demo` | alle fünf Stufen nacheinander (Test) |
| `/rngfx simulate <chatzeile>` | prüft eine Chatzeile und spielt sie als Test, `&` steht für Farbcodes, z. B. `/rngfx simulate &d&lCRAZY RARE DROP! &fJudgement Core` |
| `/rngfx toggle` | Mod an oder aus |
| `/rngfx reload` | Config neu laden |
| `/rngfx stats` | Drops pro Bereich, Sitzung und gesamt |
| `/rngfx history` | die letzten 10 Drops |
| `/rngfx reset confirm` | Statistik löschen |
| `/rngfx area` | zeigt, welchen Bereich und welche Slayer-Quest die Mod gerade erkennt |
| `/rngfx stop` | laufende Animationen abbrechen |

## Einstellungen

Am einfachsten im Menü `/rngmation`. Alles steht auch in der Datei `.minecraft/config/rngdropfx.json`. Sie wird beim ersten Start angelegt. Nach dem Ändern von Hand `/rngfx reload` eingeben.

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `enabled` | `true` | Hauptschalter |
| `onlyOnHypixel` | `true` | Chat nur auf Hypixel auswerten |
| `minTier` | `RARE` | niedrigste Stufe mit Animation |
| `totemMinTier` | `PRAY_RNGESUS` | ab dieser Stufe die Totem-Item-Animation |
| `hudScale` | `1.0` | Bannergröße (0.5 bis 2.0) |
| `hudYOffset` | `0` | Banner nach oben (negativ) oder unten (positiv) |
| `durationMultiplier` | `1.0` | Animationsdauer (0.3 bis 3.0) |
| `sounds`, `soundVolume` | `true`, `1.0` | Sounds und deren Lautstärke (0 bis 2) |
| `dropSound` | `CRYSTAL` | Sound-Stil: `CRYSTAL`, `CLASSIC`, `ARCADE`, `ORCHESTRA` |
| `dyeAnimation` | `true` | eigene Animation für Dyes (Farbklecks, die Dye, Farbkarte) |
| `dyeLook` | `HEAD` | Aussehen der Dye: `HEAD` (Kopf mit kreisenden Farbtropfen) oder `FLASK` (Glasflasche) |
| `dyeTotem` | `FLIGHT` | Totem-Animation der Dye: `OFF`, `FLIGHT` (Totem-Flug) oder `FULL` (dazu Minecrafts Totem-Animation) |
| `profitTracker` | `true` | Profit-Tracker für jede Aktion und den eigenen Tracker |
| `profitHud` | `true` | Tracker-Panel auf dem Bildschirm |
| `pickaxeHud` | `true` | Balken der Pickaxe Ability am Tracker, nur während du minst |
| `profitOnlyActive` | `true` | Tracker nur zeigen, während du die Aktion machst |
| `profitHideAfter` | `30` | Sekunden nach dem letzten Zeichen der Aktion bis zum Ausblenden (10 bis 180) |
| `profitRows` | `8` | Items im Panel (3 bis 20) |
| `profitInstaSell` | `false` | Bazaar-Items zum Sofortverkauf statt zum Sell-Order-Preis |
| `profitAreasOff` | leer | Tracker, die aus sind, z. B. `["MINING/COAL", "OTHER/HUB"]` |
| `worldParticles`, `confetti`, `screenFlash`, `lightRays`, `screenShake`, `totemAnimation`, `banner`, `edgeGlow` | `true` | einzelne Effekte |
| `itemImageSource` | `AUTO` | Item-Bilder: `AUTO`, `RESOURCE_PACK`, `INTERNET`, `OFF` |
| `internetAccess` | `true` | Itemliste, Item-Bilder und Preise laden |
| `showPrices` | `true` | in jeder Animation zeigen, was der Drop wert ist (Bazaar oder niedrigster BIN) |
| `cutscenes` | `true` | Cutscenes für die größten Drops |
| `cutsceneMinTier` | `PRAY_RNGESUS` | ab welcher Stufe |
| `cutsceneAreas` | alle `DEFAULT` | pro Bereich: `DEFAULT`, eine Stufe wie `CRAZY_RARE` oder `ANTI_DOWNTIME` |
| `cinemaBars` | `false` | schwarze Balken oben und unten in allen Filmen und Cutscenes; aus füllt das Bild den ganzen Bildschirm |
| `cutsceneCamera` | `false` | Kamera in die Frontansicht drehen |
| `movieMode` | `false` | Cutscenes als Kurzfilm (Movie Mode) |
| `movieIntro` | `true` | Vorspann und 3-2-1-Countdown |
| `movieCredits` | `true` | Abspann |
| `movieCamera` | `true` | Kamera kreist um den Spieler |
| `movieHideHud` | `true` | Spiel-HUD während des Films ausblenden |
| `movieFilmLook` | `true` | Filmkorn, Vignette, warme Farben |
| `movieSkipOnDamage` | `true` | Film bei Schaden sofort beenden |
| `dragonCrash` | `true` | Dragon Crash für Ender-Drachen-Loot |
| `dragonCrashMin` | `1.0` | Crash erst ab diesem Wert: `1`, `5`, `10`, `25`, `50`, `75` oder `100` |
| `dragonNeedsEye` | `true` | Drachen-Animationen nur, wenn du selbst mindestens ein Summoning Eye gesetzt hast |
| `phoenix` | `true` | Phönix-Animation beim Phoenix Pet |
| `phoenixSingularity` | `false` | der lange Film mit der Singularität statt des Flugs |
| `language` | `GAME` | Sprache der Mod: `GAME` (wie Minecraft), `GERMAN` oder `ENGLISH` |
| `slots` | `true` | Slotmaschine für große Dungeon-Drops |
| `slotsMinTier` | `PRAY_RNGESUS` | Slots ab dieser Stufe |
| `voidgloom` | `true` | Voidgloom-Film für Voidgloom-Drops |
| `voidgloomMinTier` | `CRAZY_RARE` | Voidgloom-Film ab dieser Stufe |
| `voidgloomStyle` | `ANIME` | Fassung des Voidgloom-Films: `ANIME`, `CINEMA` oder `CLASSIC` |
| `filmLook` | `true` | Film-Look für die 3D-Szenen: Tiefen- und Bewegungsunschärfe, Glühen, Farblook |
| `filmQuality` | `AUTO` | `AUTO` hält die 3D-Szenen bei 45 bis 60 FPS; `HIGH`, `MEDIUM`, `LOW` legen die Stufe fest |
| `filmFault` | leer | schreibt die Farbprüfung: Grafikkarte und Treiber, auf denen die Filme grün herauskamen; leer heißt alles in Ordnung |
| `revenant` | `true` | Guillotine für Revenant-Drops |
| `revenantMinTier` | `VERY_RARE` | Guillotine ab dieser Stufe |
| `revenantGoodTier` | `PRAY_RNGESUS` | ab dieser Stufe fällt der Kopf ab, darunter läuft grüne Soße |
| `tarantula` | `true` | Film „Kokon“ für die Drops der Tarantula Broodfather |
| `tarantulaMinTier` | `CRAZY_RARE` | Kokon ab dieser Stufe |
| `inferno` | `true` | Film „Teufelswürfel“ für die Drops des Inferno Demonlord |
| `infernoFrom` | `RARE` | Teufelswürfel ab dieser Stufe (bis 7.4 `infernoMinTier`; eine eigene Wahl wird übernommen) |
| `scatha` | `true` | Sniper-Schuss mit Headshot beim Scatha-Pet |
| `tiki` | `true` | Tiki-Tiki-Turm für die Drops des Wiki Tiki |
| `tikiSong` | `true` | Der Song eines eigenen Ressourcenpakets (`sounds/tiki_tiki.ogg`) ersetzt die Musik des Tiki-Turms und läuft 5 Sekunden beim Fang eines Wiki Tiki |
| `sceneDrops` | leer | Schalter pro Szene und Drop, z. B. `"REVENANT:warden heart": false`; fehlt ein Eintrag, gilt die Regel der Szene |
| `fullscreen` | `PHOENIX`, `VOIDGLOOM`, `REVENANT`, `TARANTULA`, `INFERNO`, `SCATHA`, `TIKI` an | pro Animation (`BANNER`, `CUTSCENE`, `MOVIE`, `CRASH`, `PLINKO`, `PHOENIX`, `SLOTS`, `VOIDGLOOM`, `REVENANT`, `TARANTULA`, `INFERNO`, `SCATHA`, `TIKI`): als Vollbild abspielen |
| `hideChat` | alle außer `BANNER` an | pro Animation: Chat ausblenden, solange sie läuft |
| `plinko` | `true` | Plinko nach einem Crystal-Nucleus-Run |
| `plinkoMultiplier` | `true` | Multiplikatoren an den Plinko-Fächern und ihre Summe |
| `plinkoJackpotDrop` | `true` | Jackpot spielt danach seine Drop-Animation |
| `plinkoSounds` | `true` | Klicken der Kugeln an den Stiften |
| `showGoodCatch` | `false` | auch normale GOOD CATCH-Schätze feiern |
| `trophyFishMinRank` | `GOLD` | ab welchem Rang Trophäenfische zählen |
| `spawnEvents` | `true` | seltene Spawns (Inquisitor, Vanquisher, Special Zealot, Seeungeheuer, Goblins); eine Cutscene dafür wartet auf den Kill |
| `themeAccent` | `#6482D2` | Akzentfarbe von Menü und HUD als Hex-Code |
| `themeRainbow` | `false` | Akzentfarbe wandert durch alle Farbtöne |
| `hudThemed` | `true` | Banner, Plinko und Cutscene-Balken im Menü-Design |
| `menuBlur` | `true` | Spiel hinter dem Menü weichzeichnen |
| `colorfulMenu` | `true` | jeder Menü-Reiter in seiner Farbe, Farbkacheln, zweifarbige Leuchtlinien |
| `nameLook`, `rankLook`, `levelLook`, `maxLook`, `nearLook` | | je ein Aussehen für Name, Rang, Level, Max-Verzauberung und eine Stufe darunter: `on`, `colors` (`"#RRGGBB #RRGGBB"`, bis zu fünf, oder `"RAINBOW"`), `effect` (`NONE`, `WAVE`, `PULSE`, `CHROMA`, `SHINE`, `FLASH`, `SPARKLE`), `motion` (`NONE`, `WAVY`, `BOUNCE`, `SHAKE`, `GLITCH`, `HEARTBEAT`), `speed` (0 bis 3), `bold`, `italic`, `underline` |
| `nameRank` / `nameLevel` | `"NAME"` / `"PLAIN"` | Rang und Level: `PLAIN` (normal), `NAME` (wie der Name) oder `OWN` (eigenes Aussehen) |
| `nameSymbolBefore` / `nameSymbolAfter` | `""` | Zeichen vor und hinter dem Namen |
| `nameEverywhere` / `ownNameTag` | `true` / `false` | Look auch in Item-Texten und über Köpfen / eigenes Namensschild in F5 |
| `maxEnchantsUltimate` | `true` | Ultimates mitfärben |
| `menuFont` | `"SMOOTH"` | Schrift und Kanten im Menü: `SMOOTH` oder `PIXEL` |
| `categories` | alle `true` | einzelne Bereiche abschalten |
| `ignoredItems` | leer | Items, die nie eine Animation auslösen, z. B. `["Foul Flesh"]` |
| `totemSoundVolume` | `1.0` | Lautstärke des Totem-Sounds beim Reveal (0 bis 2) |
| `fanfareVolume` | `1.0` | Lautstärke der Herausforderungs-Fanfare beim Reveal (0 bis 2) |
| `donTimer` | `true` | Warnungen vor Don Expressos Abgang beim Mithril Gourmand |
| `donFirstWarning` | `105` | Sekunden vor dem Ende für das erste Banner; `0` = aus |
| `donSecondWarning` | `30` | Sekunden vor dem Ende für das zweite Banner; `0` = aus |
| `donCountdown` | `true` | kleiner Countdown oben rechts während des Events |
| `forgeReminder` / `forgeRemindAgain` | `true` / `0` | Banner und Ton, wenn die Forge fertig ist / Minuten bis zur nächsten Erinnerung, `0` = aus |
| `forgeHud` / `forgeHudList` | `true` / `false` | Forge-Countdown auf dem Bildschirm / alle Plätze statt nur des nächsten |
| `forgeHotm` / `forgeQuick` | `0` / `0` | Heart-of-the-Mountain-Stufe (`0` = alle Rezepte) / Quick-Forge-Level; werden aus dem Spiel gelesen |
| `forgeSort` | `"HOUR"` | Reihenfolge der Rezepte: `HOUR`, `PROFIT` oder `RETURN` |
| `forgeBuyOrders` / `forgeInstaSell` | `false` / `false` | Material per Buy Order kaufen / im Bazaar sofort verkaufen |
| `forgePlan` / `forgePlanStart` / `forgePlanCount` | `""` / `""` / `1` | Schmiedeplan: ID des Items / was schon da ist (`-` = nichts) / wie viele |
| `forgePlanHave` / `forgePlanHud` | `{}` / `false` | Schmiedeplan: Bestand außerhalb des Inventars / auf dem Bildschirm zeigen |
| `forgeShort` / `forgeRare` | `false` / `false` | 30-Sekunden-Rezepte / selten verkaufte Items zeigen |
| `bazaarConfirmSacks` | `true` | „Sell Sacks Now“ braucht einen zweiten Klick |
| `bazaarConfirmInventory` | `true` | „Sell Inventory Now“ braucht einen zweiten Klick |
| `customHud` | `true` | eigene UI als Ganzes (Sidebar, Hotbar, Inventar, Statusleiste, HUD-Plätze); aus = HUD des Spiels |
| `inventoryHud` | `true` | die 27 Inventarplätze immer auf dem Bildschirm |
| `statsHud` | `true` | Statusleiste mit FPS, Ping und TPS |
| `sidebarHud` | `true` | SkyBlock-Sidebar im Menü-Stil statt der des Spiels |
| `statsFps` / `statsPing` / `statsTps` | `true` | die einzelnen Werte der Statusleiste |
| `customHotbar` | `true` | eigene Hotbar statt der des Spiels |
| `hotbarAnimation` | `true` | Rahmen gleitet federnd, Item hüpft; aus: Rahmen springt |
| `lootBoxes` | `"DRAGONS"` | weiße Boxen um den Loot eines Ender Dragons: `DRAGONS` (an), `OFF` (aus) |
| `fireOverlay` | `"OFF"` | Feuer vor der Kamera beim Brennen: `NORMAL`, `LOW` (tiefer), `OFF` (keins) |
| `commandKeys` | `true` | Befehls-Tasten an/aus |
| `userTags` / `userLooks` | `true` / `true` | Stern hinter Spielern mit der Mod / ihre Namen in ihrer Schrift |
| `userShare` | `false` | deine Schrift mit allen Mod-Nutzern teilen; bleibt immer lokal |
| `userServer` | `""` | Adresse einer anderen Liste (`https://…`); leer für die der Mod; bleibt immer lokal |
| `waypoints` | `true` | Waypoints anzeigen |
| `waypointAhead` | `5` | so viele Punkte einer nummerierten Route sind im Voraus zu sehen; `0` für alle |
| `waypointReach` | `4.0` | ab so vielen Blöcken Abstand gilt ein Punkt als erreicht |
| `waypointTarget` / `waypointRecord` | `LOOK` / `MINED` | neuer Punkt: `LOOK` angeschauter Block, `FEET` unter dir / Aufnahme: `MINED` abgebaute Blöcke, `WALK` Laufweg |
| `waypointLines`, `waypointTracer`, `waypointBeam`, `waypointDistance`, `waypointThroughWalls`, `waypointSound` | `true` | Linien, Linie vom Fadenkreuz, Lichtstrahl, Entfernung, durch Wände, Ton |
| `waypointScale` | `1.0` | Größe der Schilder |
| `commandKeyList` | `[]` | Befehle auf Tasten: `command`, `key` (GLFW-Tastencode), `ctrl`, `shift`, `alt`; bleibt immer lokal |
| `shardMinRarity` | `"RARE"` | Shards: ab dieser Seltenheit (`COMMON` bis `LEGENDARY`), wenn der Bereich Shards an ist |
| `shardsLookupOnly` | `true` | intern: der Bereich Shards wurde einmal ausgeschaltet (3.8) |
| `sharedSettings` | `true` | Einstellungen und Profile auch im gemeinsamen Ordner speichern; bleibt immer lokal |
| `savedAt` | Zeitpunkt | wann die Datei gespeichert wurde; die jüngere Kopie gewinnt beim Start |
| `hudLayout` | `{}` | Plätze und Größen aus dem HUD-Editor pro Teil (`hotbar`, `inventory`, `stats`, `sidebar`, `don_timer`, `banner`, `profit`, `pickaxe`, `plan`, `forge`, `forge_plan`); fehlt ein Teil, sitzt er an seinem Standardplatz |
| `chatLog` | `false` | Chatzeilen, die nach Drops aussehen, in `rngdropfx/chat-log.txt` schreiben |
| `clips` | `false` | Bildschirm laufend aufnehmen; Drops bekommen einen Clip im Trophäenschrank |
| `clipMinTier` | `CRAZY_RARE` | Clip ab dieser Stufe; kleinere Drops kommen ohne Clip in den Schrank |
| `clipItems` | leer | Clip pro Item, z. B. `"warden heart": false`; fehlt ein Item, gilt `clipMinTier` |
| `clipSecondsBefore` | `10` | so viele Sekunden vor dem Drop beginnt der Clip (3 bis 30) |
| `clipHeight` | `720` | Bildhöhe der Clips: `480`, `720` oder `1080` |
| `clipFps` | `30` | Bilder pro Sekunde: `20`, `30` oder `60` |
| `clipMaxGb` | `3.0` | Platz für Clips in GB; darüber werden die ältesten gelöscht |
| `clipMic` | `false` | Mikrofon in die Clips aufnehmen |
| `clipMicDevice` | leer | Name des Mikrofons; leer für das Standardgerät |
| `clipMicVolume` | `1.0` | Lautstärke des Mikrofons in den Clips (0 bis 3) |
| `ffmpegPath` | leer | Pfad zu ffmpeg für den MP4-Export; leer sucht im PATH |
| `ownCursor` | `true` | die Mod zeichnet den Mauszeiger selbst |
| `menuButton` | `true` | Knopf „RNG Drop FX“ oben links im Pausemenü und in den Optionen |
| `customTriggers` | leer | eigene Chat-Muster, siehe unten |

### Eigene Chat-Muster

Hypixel ändert Meldungen manchmal. Mit `/rngfx simulate` prüfst du, ob eine Zeile erkannt wird. Wenn nicht, trägst du ein eigenes Muster ein. Das Beispiel unten zeigt nur den Aufbau: Passe den Text an die Chatzeile an, die du wirklich siehst. `regex` ist ein Java-Regex auf die Chatzeile ohne Farbcodes. Eine Gruppe `item` wird zum Item-Namen.

```json
"customTriggers": [
  {
    "regex": "^LEGENDARY RABBIT! You found (?<item>.+?)!",
    "tier": "PRAY_RNGESUS",
    "category": "GENERAL",
    "headline": "HOPPITY!",
    "label": ""
  }
]
```

Mögliche Werte für `tier`: `RARE`, `VERY_RARE`, `CRAZY_RARE`, `PRAY_RNGESUS`, `RNGESUS_INCARNATE`.

Mögliche Werte für `category`: `slayer_revenant`, `slayer_tarantula`, `slayer_sven`, `slayer_voidgloom`, `slayer_inferno`, `slayer_riftstalker`, `dungeons`, `kuudra`, `diana`, `fishing`, `trophy_fishing`, `mining`, `garden`, `pets`, `end`, `crimson_isle`, `rift`, `general`.

## Fehlersuche: Chat-Mitschnitt

Verpasst die Mod einen Drop, hilft der **Chat-Mitschnitt** (Menü → Allgemein → Fehlersuche, oder `/rngfx chatlog`; aus ab Werk). Er schreibt Chatzeilen vom Server, die nach Drops aussehen, nach `.minecraft/rngdropfx/chat-log.txt`. Jeder Eintrag hat Uhrzeit, was die Mod daraus gemacht hat und eine Zeile zum Nachspielen:

```
2026-12-16 12:01:33  detected  CRAZY_RARE SLAYER_VOIDGLOOM "Judgement Core"
    CRAZY RARE DROP! Judgement Core (+245% ✯ Magic Find)
    /rngfx simulate &d&lCRAZY RARE DROP! &6Judgement Core&b (+245% ✯ Magic Find)
```

- `detected`: erkannt und gefeiert. `filtered`: erkannt, aber durch deine Einstellungen ausgelassen (Stufe, Bereich, ignorierte Items). `not detected`: verpasst. Diese Zeilen kannst du mir schicken, damit sie dazukommen.
- Geschrieben werden nur Zeilen mit Wörtern wie DROP, CATCH, REWARD, LOOT, SPAWN oder „found a“. Spieler-Chat (mit Doppelpunkt vor dem Text) wird nie geschrieben.
- Die Datei bleibt auf deinem Computer. Ab 512 KB wird sie zu `chat-log.old.txt` und eine neue beginnt.

### Prüfbericht

Erkennt die Mod etwas anderes falsch, etwa dein Item im Planer, den Bereich, die Purse, die Sacks oder eine Max-Verzauberung, nimm das Item in die Hand und tippe `/rngfx report` (oder Menü → Allgemein → Fehlersuche → Prüfbericht). Der Bericht stellt nebeneinander, was Hypixel schickt und was die Mod daraus liest: Tab-Liste und Scoreboard, Bereich, Slayer, Purse, das Item mit Text und Daten, die letzte Sacks-Zeile mit Tooltip und die letzten 30 Zeilen, die nach Drops aussehen. Dazu kommt, womit die Filme gezeichnet werden, falls einer falsch aussieht: Ergebnis der Farbprüfung, Grafikkarte und Treiber, Fenstergröße, Ressourcenpakete und die Liste der Mods. Er liegt danach in der Zwischenablage und in `.minecraft/rngdropfx/report.txt`. Namen von Spielern und die Nummern von Items und Spielern werden entfernt, von Item-Daten, die die Mod nicht liest, steht nur der Name darin, und nichts wird von selbst verschickt.

## Wie die Erkennung arbeitet

Die Mod sucht am Anfang einer Server-Chatzeile eine Ankündigung aus bis zu vier Wörtern plus `DROP!`, `REWARD!`, `CATCH!` oder `CROP!`. Spielerchat beginnt immer mit Name, Rang oder Kanal. Er löst darum nie aus. Doppelt gesendete Zeilen innerhalb von 0,4 Sekunden zählen einmal.

## Tests

```bash
./gradlew test                 # 750 Unit-Tests: Zählung pro Item, kaputte Dateien, Clips (wenig Speicher, andere Fenstergröße, gesperrte Datei, zweiter JPEG-Weg), Sammelalbum über 500 Funde, ausfallende Teile, Profit-Buchführung (Aktion erkennen, eine Einnahme nur einmal, Nucleus-Runs, Slayer-Kosten, Truhen, Motes), Journal und Übernahme alter Daten, Tiki-Masken, Kosten eines Nucleus-Runs, Plinko-Fächer nach Wert, Iconographic-Schilder, Schmiedeplan (Grund-Ressourcen, Upgrades, Bestand, Reihenfolge), Item-Planer (Schritte pro Item, Preise, Lesen aus der Hand, Auswahl), Verzauberungen auf Max und eine Stufe darunter, Text-Effekte (Farben ohne Sprünge, Bewegung bleibt klein), Übernahme der alten Einstellungen, feste 3D-Körper, Waypoints (Regionen, Ablauf einer Route, Codes, Listen anderer Mods), Mod-Nutzer (Karten, Freundescodes, Namen im Chat, Unterschrift für den Server), Profit-Tracker (Orte, Inventar-Änderungen, Compactor und Zurückholen, Sacks-Tooltip, Gekauftes, Gecraftetes, Minions und Stash, gleichnamige Items, Werte pro Markt und Stunde, feste Preise abgeschlossener Sitzungen, Purse), Dye-Farben und animierte Dyes, Fang-Zeile des Wiki Tiki, Zeitverzerrung (Halt bei Treffern, Zeitlupe), Kamerarauschen und Wackeln, große Voidgloom-Drops, Treffer-Halt und Stile der Voidgloom-Filme, Chat-Erkennung, Nucleus-Beute und Jackpots, Item-Namen, Plinko-Wege, Farben, Film-Ablauf, Kamerafahrt, Drachen-Loot und Dye-Werte über 100x, aufgehobener Drachen-Loot, Summoning Eyes, eigene und fremde Seekreaturen, Crash-Ablauf und -Leiter, Cutscenes pro Bereich, Phönix-Erkennung und -Ablauf, Szenen-Ablauf, Slot-Walzen, Bereichs-Szenen, Vollbild- und Chat-Schalter, Scatha-Erkennung und Gems, Wiki-Tiki-Drops, Tiki-Turm und seine Musik, Drops pro Szene, Ablauf der Phönix-Singularität, Tarantula-Film (Ablauf, Hülle am Anfang rundum zu, jeder Riss lässt mehr Licht heraus, Kästen, Wischspuren, Licht nie grün, vorab gedrehte Fassung), Inferno-Film (Würfel zeigen die richtige Zahl, Kamera ohne Ruck), Filmqualität (langsame und ungleichmäßige Bilder, gemerkte Stufe), Sprache der Mod, jeder Menütext in beiden Sprachen, Filmbilder ohne schwarze Löcher, schwarze Ränder und Grünstich, Farbprüfung der Filme
./gradlew runClientGameTest    # echter Client: Drops, Cutscene, Movie Mode (Kamera, HUD, Überspringen-Taste, Abbruch bei Schaden), Dragon Crash per Chat (Summoning Eyes, 100x, Loot in derselben Runde, Überspringen), Anti Downtime, Plinko per Chat, Phönix per Chat (eigener und fremder Fund, Flug und Singularität), Sprache der Mod umschalten, eigener Mauszeiger, eine Seite für jedes Gebiet, Dungeon-Slots, Voidgloom-Film (schwarze Pause vor dem Drop, großer und normaler Drop, Film-Look läuft ohne Fehler, der FPS-Regler bemerkt die langsamen Bilder und der Film läuft auf Automatisch weiter) und Revenant-Guillotine (Kopf ab und grüne Soße) per Chat, Tarantula-Film per Chat (live und vorab gedreht dieselben Bilder, im Fenster, in der Vorschau), ein abgeschalteter Drop bekommt nur das Banner, Scatha-Sniper-Schuss bis zum Headshot und Tiki-Turm per Chat, seine Musik und der Song eines Ressourcenpakets, Vollbild für Crash, Banner, Cutscene und Slots, Chat ausblenden, Menü mit Gruppen, Suche, echten Mausklicks auf Gruppen, Schalter, Hörprobe und Vorschau, Akzentfarbe, Banner-Aufbau, Dye-Animation mit Totem-Flug, Kopf und Flasche, Item-Planer (Bohrer, Hyperion aus der Hand, Auswahl), Profit-Tracker (eigener Tracker mit aufgehobenen Items und Sacks, nichts aus Menüs, Abschließen mit Namen, Nucleus-Run im Crystal-Hollows-Tracker, Panel im Bereich), Waypoints (nur in ihrer Region, Befehle, Aufnahme, Code), Mod-Nutzer (Frage im Chat, Liste, Stern und Schrift, Freundescode), Farbprüfung der Filme (ein absichtlich grüner Schleier im Film und einer über dem ganzen Bildschirm werden bemerkt und unterschieden); mit Screenshots
```

Ohne Bildschirm, z. B. auf einem Server: `xvfb-run -a ./gradlew runClientGameTest`.

Der Client-Test besteht aus sieben Teilen. Mit der Eigenschaft `rngdropfx.gametest.parts` (z. B. `1,3`) spielt ein Client nur einen Teil davon, so können mehrere Clients gleichzeitig testen. `rngdropfx.clipcheck=true` prüft nur die Clips: ausfallende Grafikkarte, andere Fenstergröße, Abschalten mitten im Clip, Ende und Absturz des Spiels. `rngdropfx.lootcheck=true` prüft nur die weißen Boxen um Loot, `rngdropfx.waypointcheck=true` nur die Waypoints und `rngdropfx.usercheck=true` nur die Mod-Nutzer. `rngdropfx.monkey=<Zahl>` klickt, zieht und tippt zufällig durch alle Menüseiten und füttert die Erkennung mit verstümmelten Chatzeilen. Die Eigenschaft `rngdropfx.bench` misst stattdessen, was jede Animation und das HUD pro Bild kosten (`all` oder eine Liste wie `crash,plinko,hud`), und `rngdropfx.menushots` macht nur Bilder einzelner Menüseiten (z. B. `planner,tooltip,enchants,film-look`). `rngdropfx.filmcheck=true` schreibt jede Messung der Farbprüfung ins Log.

## Statistik

Datei: `.minecraft/config/rngdropfx-stats.json`. Sie zählt Drops pro Item, Bereich und Stufe und merkt sich die letzten 50.

Die Zahl in jeder Animation („3× gedroppt“) zählt nur dieses eine Item, seit dem ersten Start. Beim Update auf 6.0 übernimmt sie, was im Sammelalbum steht; nimmst du dort ein Item heraus, zählen dessen Funde auch hier nicht mehr. Die Zahl unten in der Seitenleiste des Menüs zählt dagegen alle Drops zusammen. `/rngfx stats` zeigt beides.

Statistik und Trophäenschrank schreibt die Mod im Hintergrund auf die Platte: Ein Drop (auch mehrere auf einmal beim Öffnen einer Truhe) wartet nie auf die Festplatte, die Animation startet sofort. Wird kurz hintereinander gespeichert, schreibt sie nur den neuesten Stand; beim Beenden des Spiels wartet sie, bis alles geschrieben ist.

**Kaputte Dateien:** Lässt sich eine Datei der Mod nicht lesen (Stromausfall, Tippfehler von Hand), bleibt sie als `<Name>.broken` liegen, und die Kopie vom letzten Start (`<Name>.bak`) springt ein. Das gilt für Einstellungen, Statistik, Sammelalbum, Checklisten, Item-Pläne, Forge und Profile.

Der Trophäenschrank steht in `.minecraft/config/rngdropfx-trophies.json` (bis zu 500 einzelne Funde; ältere ohne Clip zählen danach beim neuesten Fund desselben Items mit, Anzahl, Wert und erster Fund bleiben also erhalten), die Clips in `.minecraft/rngdropfx/clips`.
