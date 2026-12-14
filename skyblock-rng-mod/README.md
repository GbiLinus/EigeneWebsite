# RNG Drop FX

Fabric-Mod für **Minecraft 26.2**, die seltene RNG-Drops auf **Hypixel SkyBlock** feiert: Banner-Animation mit echtem Item-Bild, Lichtstrahlen, Konfetti, Partikel um den Spieler und ein eigener Sound-Jingle. Die größten Drops bekommen eine kleine **Cutscene** oder, im **Movie Mode**, einen ganzen Kurzfilm mit Vorspann, Kamerafahrt und Abspann. Ein Crystal-Nucleus-Run bekommt ein **Plinko-Brett**. Je seltener der Drop, desto größer die Show. Alles lässt sich im Menü `/rngmation` an- und abschalten.

Die Mod läuft nur auf deinem Client. Sie liest den Chat und zeichnet Effekte lokal. Sie sendet nichts an den Hypixel-Server und automatisiert nichts. Für die Item-Bilder lädt sie, wenn erlaubt, die öffentliche Itemliste und Item-Bilder aus dem Internet (siehe [Item-Bilder](#item-bilder)).

## Bereiche

Jeder Bereich hat eigene Farbe, eigenes Icon, eigene Partikel und einen eigenen Akzent-Sound.

| Bereich | Beispiele |
|---|---|
| Slayer: Revenant Horror | Scythe Blade, Shard of the Shredded, Warden Heart |
| Slayer: Tarantula Broodfather | Digested Mosquito, Primordial Eye |
| Slayer: Sven Packmaster | Red Claw Egg, Overflux Capacitor |
| Slayer: Voidgloom Seraph | Judgement Core, Ender Slayer VII |
| Slayer: Inferno Demonlord | High Class Archfiend Dice, Lavatears Rune |
| Slayer: Riftstalker Bloodfiend | McGrubber's Burger, Bubba Blister |
| Dungeons | Necron's Handle, Dark Claymore, Master Stars |
| Kuudra | Wheel of Fate, Tentacle Dye |
| Diana | Minos Relic, Chimera, Minos Inquisitor (Spawn) |
| Angeln | Radioactive Vial, OUTSTANDING CATCH, Lord Jawbus (Spawn) |
| Trophäenfische | GOLD und DIAMOND |
| Mining | Divan's Alloy, Perfect Gemstones, Golden Goblin (Spawn) |
| Garden | Fermento, Burrowing Spores, RARE CROP |
| Haustiere | PET DROP (Stufe nach Seltenheitsfarbe) |
| Das End | Summoning Eye, Special Zealot (Spawn), Drachen-Drops |
| Crimson Isle | Vanquisher (Spawn) |
| The Rift | Drops in der Rift |
| SkyBlock | alles andere, z. B. Dyes und Recombobulator |

Den Bereich erkennt die Mod in dieser Reihenfolge:

1. an der Art der Meldung (PET DROP, CATCH, CROP, TROPHY FISH, Spawn),
2. an bekannten Items,
3. an der aktiven Slayer-Quest in der Sidebar,
4. am Ort aus Sidebar und Tab-Liste.

## Stufen

| Stufe | Effekte |
|---|---|
| Selten | Banner, Pling, Partikel-Helix |
| Sehr selten | + Randleuchten, Konfetti, Arpeggio |
| Extrem selten | + Bildschirmblitz, Lichtstrahlen, Totem-Fontäne, größerer Banner |
| Pray RNGesus | + Wackeln, Feuerwerk über dem Kopf, Konfetti-Regen, Totem-Item-Animation |
| RNGesus Incarnate | + Regenbogen-Schrift, Portal-Säule, mehrere Blitze, End-Portal-Sound |

Die Stufe kommt aus den Wörtern der Hypixel-Meldung (RARE, VERY RARE, CRAZY RARE, PRAY RNGESUS, INSANE, ...). Bekannte Top-Items heben die Stufe an. Ein Judgement Core bekommt also immer die große Animation.

## Menü

`/rngmation` (oder `/rngfx menu`) öffnet das Einstellungsmenü. Es ist komplett selbst gezeichnet, im Stil moderner SkyBlock-Clients: dunkles Navy-Fenster mit weichem Schatten, Seitenleiste mit Reitern, Einstellungen als Karten mit Titel und Erklärung, animierte Schalter, Schieberegler und Auswahlfelder. Der Hintergrund wird weichgezeichnet. Änderungen werden beim Schließen gespeichert.

- **Suche:** einfach lostippen (oder `Strg+F`). Gesucht wird über alle Reiter. `Esc` leert die Suche, ein zweites `Esc` schließt das Menü.
- **Bedienung:** Klick auf eine Zeile schaltet sie um. Bei Auswahlfeldern geht die linke Hälfte zurück, die rechte vor (Rechtsklick: zurück). `↑`/`↓` wechseln den Reiter, `Bild↑`/`Bild↓` und das Mausrad scrollen.
- **Schnelltest:** „Test-Drop“ und „Demo“ unten in der Seitenleiste.
- In kleinen Fenstern zeigt die Seitenleiste nur Symbole.

| Reiter | Inhalt |
|---|---|
| Allgemein | Mod an/aus, nur auf Hypixel, Mindest-Stufe, Totem ab Stufe, Banner-Größe und -Höhe, Dauer, Sounds, Lautstärke |
| Effekte | Banner, Bildschirm-Blitz, Lichtstrahlen, Rand-Leuchten, Wackeln, Konfetti, Welt-Partikel, Totem-Animation, seltene Spawns, GOOD CATCH, Trophäenfisch-Rang |
| Bilder | Quelle der Item-Bilder, Downloads an/aus, Bilder neu laden, Status und Vorschau |
| Cutscenes | Cutscenes an/aus, ab welcher Stufe, schwarze Balken, Kamera-Fahrt, Movie Mode mit allen Teilen einzeln, Test-Knöpfe |
| Plinko | Nucleus-Plinko an/aus, Jackpot-Animation, Stift-Klicks, Test-Knöpfe |
| Bereiche | jeden der 18 Bereiche einzeln an/aus, alle an/aus |
| Design | Akzentfarbe, eigene Farbe, Regenbogen-Akzent, HUD im Menü-Design, Hintergrund-Unschärfe, Live-Vorschau |

### Design und Akzentfarbe

Die Akzentfarbe färbt Menü und HUD: Schalter, Regler, Knöpfe, die Leuchtlinie oben an Banner und Plinko-Brett, den Zeitbalken und die Cutscene-Balken. Die Seltenheit eines Drops behält ihre eigene Farbe (Überschrift, Lichtstrahlen, Konfetti), damit man sie weiter sofort erkennt.

- **10 Vorlagen:** Saphir (Standard), Violett, Orchidee, Rosé, Koralle, Bernstein, Smaragd, Petrol, Himmel, Silber.
- **Eigene Farbe:** Regler für Farbton, Sättigung und Helligkeit, oder einen Hex-Code eintippen bzw. mit `Strg+V` einfügen.
- **Regenbogen-Akzent:** die Farbe wandert langsam durch alle Farbtöne.
- **HUD im Menü-Design:** aus = der alte, bunte Banner-Stil.

Aus der Akzentfarbe werden automatisch eine kräftigere Variante (für Knöpfe) und eine helle Variante (für ausgewählten Text) berechnet. Beide bleiben bei jeder Farbe lesbar; das prüft ein Unit-Test.

## Cutscenes

Ab **Pray RNGesus** (einstellbar) läuft statt des Banners eine kurze Kino-Szene von 6 bis 8 Sekunden: Schwarze Balken fahren ein, die Welt wird abgedunkelt, ein Lichtkegel fällt von oben. Das Item steigt drehend von unten auf und schlägt mit Blitz, Schockwelle und Konfetti in der Mitte ein. Danach wird die Überschrift und der Item-Name Buchstabe für Buchstabe getippt, während Lichtstrahlen und Ringe um das Item kreisen.

Die Cutscene ändert nur die Anzeige. Die Kamera bleibt, wie sie ist, außer du schaltest „Kamera-Fahrt“ ein: Dann dreht sie in die Frontansicht und danach zurück. Das ist im Kampf riskant und darum standardmäßig aus. `/rngfx stop` oder die Überspringen-Taste (Rücktaste) bricht eine Cutscene ab.

### Movie Mode

Mit **Movie Mode** (Menü → Cutscenes) wird aus der Cutscene ein Kurzfilm von etwa 20 Sekunden:

1. **Abblende**: Kinobalken im Breitbildformat 2,39:1 fahren ein, das Bild wird schwarz.
2. **Vorspann**: „RNGesus präsentiert“ und „Ein Film von“ mit deinem Namen in gesperrter Schrift auf Schwarz, mit Filmkorn, Staub und leichtem Flackern.
3. **Countdown**: der klassische Filmvorlauf 3-2-1 mit Fadenkreuz, Ringen und umlaufendem Zeiger, dazu Projektor-Ticken und Piepton.
4. **Enthüllung**: harter Schnitt in die Welt. Die Kamera kreist in der Dritte-Person-Ansicht um dich, fährt zuerst nah heran und hebt sich dann wie ein Kran. Das Item steigt auf und schlägt mit einem anamorphen Lens-Flare ein, die Überschrift bekommt eine chromatische Aberration (Rot/Cyan-Versatz). Die Partikel entstehen um dich herum, damit die Kamera sie von außen sieht.
5. **Abspann**: Item mit Bild, Seltenheit in Sternen, „In der Hauptrolle“ (du), Drehort (der Bereich), Regie (RNGesus), Glücksbonus, Drop-Nummer. Dazu läuft eine kleine Harfen-Melodie. Am Ende steht „ENDE“ in der Mitte.
6. **Aufblende**: Schwarz, die Kamera springt in deine alte Ansicht zurück, die Balken fahren aus.

Während des Films sind Hotbar, Herzen, Fadenkreuz, Scoreboard und Chat ausgeblendet. Die Spielerliste (Tab), Untertitel und der Chat bei offenem Chatfenster bleiben sichtbar. Bewegen und Umsehen funktionieren die ganze Zeit; die Kamera ändert nur, von wo aus du zusiehst. Drückst du F5 in die Ego-Ansicht, bleibt die Kamera dort.

Sicherheit im Kampf:

- **Überspringen**: Die Rücktaste beendet den Film mit einer kurzen Abblende. Die Taste änderst du unter Optionen → Steuerung → RNG Drop FX.
- **Bei Schaden abbrechen** (Standard an): Ein Treffer beendet den Film sofort.
- Kommt während des Films ein weiterer Drop, entfallen Vorspann und Abspann, und der Film endet nach der Enthüllung.

Jeder Teil lässt sich einzeln abschalten: Vorspann und Countdown, Abspann, Kamerafahrt, HUD ausblenden, Film-Look (Korn, Vignette, warme Farben) und der Abbruch bei Schaden. Testen geht mit `/rngmation movie`, `/rngmation movie rngesus_incarnate` oder den Knöpfen unter „Film ansehen“, auch wenn Movie Mode aus ist.

Die Kamerafahrt braucht einen kleinen Client-Mixin auf die Kamera (`CameraMixin`). Er greift nur, solange ein Film läuft und die Dritte-Person-Ansicht aktiv ist; sonst bleibt die Kamera unverändert.

## Nucleus-Plinko

Nach einem Crystal-Nucleus-Run schickt Hypixel laut [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki/w/Crystal_Nucleus) die Meldung `CRYSTAL NUCLEUS LOOT BUNDLE` mit allen Belohnungen. Die Mod sammelt diese Zeilen und zeigt ein Plinko-Brett mit 8 Stiftreihen und 9 Fächern. Jede Belohnung fällt als Kugel mit ihrem Item-Bild durch die Stifte:

| Fach | Belohnungen |
|---|---|
| Mitte: **JACKPOT** | Divan's Alloy, Jade Dye |
| Episch | Flawless Gemstones, Quick Claw, Fine Jasper, Recall Potion, Treasurite ×10 |
| Selten | Fine Gemstones, Wishing Compass, Precious Pearl, Claw Fossil, Flawed Jasper, Gemstone Mixture, Enchanted Books, Essence |
| Gut | Jaderald, Gemstone Grahams, Crystals, Fossilien, Divan Fragment, Prehistoric Egg, Oil Barrel |
| Normal (außen) | Flawed Gemstones, Pickonimbus, Bob-omb, Powder |

Unbekannte Items landen nach ihrer Seltenheitsfarbe. Der Weg jeder Kugel steht vorher fest, sie landet also immer im richtigen Fach. Landet eine Kugel im Jackpot, gibt es Fanfare, Konfetti und „JACKPOT!“. Danach spielt das Jackpot-Item seine eigene Drop-Animation (Cutscene); das lässt sich abschalten.

Die genaue Form der einzelnen Belohnungszeilen ist im Wiki nicht dokumentiert. Die Mod versteht darum Mengen als `2x Item`, `Item x2` und `Item (2)`. Testen geht ohne Run mit `/rngmation plinko`, `/rngmation plinko dye` oder den Knöpfen im Menü.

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

## Installation

1. [Fabric Loader](https://fabricmc.net/use/) 0.20.1 oder neuer für Minecraft 26.2 installieren.
2. [Fabric API](https://modrinth.com/mod/fabric-api) für 26.2 in den `mods`-Ordner legen.
3. `rng-drop-fx-1.3.0.jar` in den `mods`-Ordner legen.
4. Optional für FurfSky-Texturen: [Catharsis](https://modrinth.com/mod/catharsis) und [FurfSky Reborn](https://furfsky.net/) installieren.

Minecraft 26.2 braucht Java 25. Der offizielle Launcher bringt es mit.

## Selbst bauen

```bash
./gradlew build
```

Dafür brauchst du ein JDK 25. Die fertige Mod liegt dann in `build/libs/rng-drop-fx-1.3.0.jar`.

## Befehle

| Befehl | Wirkung |
|---|---|
| `/rngmation` | Einstellungsmenü öffnen (auch `/rngfx menu`) |
| `/rngmation plinko [none\|alloy\|dye]` | Plinko mit einem Test-Beutepaket (auch `/rngfx plinko`) |
| `/rngmation cutscene [stufe]` | Test-Cutscene; im Movie Mode als Film (auch `/rngfx cutscene`) |
| `/rngmation movie [stufe]` | Test-Film im Movie Mode, auch wenn er aus ist (auch `/rngfx movie`) |
| `/rngfx test [stufe] [bereich]` | Test-Animation, z. B. `/rngfx test pray_rngesus slayer_voidgloom` |
| `/rngfx demo` | alle fünf Stufen nacheinander |
| `/rngfx simulate <chatzeile>` | prüft eine Chatzeile, `&` steht für Farbcodes, z. B. `/rngfx simulate &d&lCRAZY RARE DROP! &fJudgement Core` |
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
| `worldParticles`, `confetti`, `screenFlash`, `lightRays`, `screenShake`, `totemAnimation`, `banner`, `edgeGlow` | `true` | einzelne Effekte |
| `itemImageSource` | `AUTO` | Item-Bilder: `AUTO`, `RESOURCE_PACK`, `INTERNET`, `OFF` |
| `internetAccess` | `true` | Itemliste und Item-Bilder laden |
| `cutscenes` | `true` | Cutscenes für die größten Drops |
| `cutsceneMinTier` | `PRAY_RNGESUS` | ab welcher Stufe |
| `cutsceneLetterbox` | `true` | schwarze Balken |
| `cutsceneCamera` | `false` | Kamera in die Frontansicht drehen |
| `movieMode` | `false` | Cutscenes als Kurzfilm (Movie Mode) |
| `movieIntro` | `true` | Vorspann und 3-2-1-Countdown |
| `movieCredits` | `true` | Abspann |
| `movieCamera` | `true` | Kamera kreist um den Spieler |
| `movieHideHud` | `true` | Spiel-HUD während des Films ausblenden |
| `movieFilmLook` | `true` | Filmkorn, Vignette, warme Farben |
| `movieSkipOnDamage` | `true` | Film bei Schaden sofort beenden |
| `plinko` | `true` | Plinko nach einem Crystal-Nucleus-Run |
| `plinkoJackpotDrop` | `true` | Jackpot spielt danach seine Drop-Animation |
| `plinkoSounds` | `true` | Klicken der Kugeln an den Stiften |
| `showGoodCatch` | `false` | auch normale GOOD CATCH-Schätze feiern |
| `trophyFishMinRank` | `GOLD` | ab welchem Rang Trophäenfische zählen |
| `spawnEvents` | `true` | seltene Spawns (Inquisitor, Vanquisher, Special Zealot, Seeungeheuer, Goblins) |
| `themeAccent` | `#6482D2` | Akzentfarbe von Menü und HUD als Hex-Code |
| `themeRainbow` | `false` | Akzentfarbe wandert durch alle Farbtöne |
| `hudThemed` | `true` | Banner, Plinko und Cutscene-Balken im Menü-Design |
| `menuBlur` | `true` | Spiel hinter dem Menü weichzeichnen |
| `categories` | alle `true` | einzelne Bereiche abschalten |
| `ignoredItems` | leer | Items, die nie eine Animation auslösen, z. B. `["Foul Flesh"]` |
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

## Wie die Erkennung arbeitet

Die Mod sucht am Anfang einer Server-Chatzeile eine Ankündigung aus bis zu vier Wörtern plus `DROP!`, `REWARD!`, `CATCH!` oder `CROP!`. Spielerchat beginnt immer mit Name, Rang oder Kanal. Er löst darum nie aus. Doppelt gesendete Zeilen innerhalb von 0,4 Sekunden zählen einmal.

## Tests

```bash
./gradlew test                 # 56 Unit-Tests: Chat-Erkennung, Nucleus-Beute, Item-Namen, Plinko-Wege, Farben, Film-Ablauf, Kamerafahrt
./gradlew runClientGameTest    # echter Client: Drops, Cutscene, Movie Mode (Kamera, HUD, Überspringen-Taste, Abbruch bei Schaden), Plinko per Chat, Menü mit Suche und echten Mausklicks, Akzentfarbe; mit Screenshots
```

Ohne Bildschirm, z. B. auf einem Server: `xvfb-run -a ./gradlew runClientGameTest`.

## Statistik

Datei: `.minecraft/config/rngdropfx-stats.json`. Sie zählt Drops pro Bereich und Stufe und merkt sich die letzten 50.
