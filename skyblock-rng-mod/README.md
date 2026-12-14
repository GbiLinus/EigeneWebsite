# RNG Drop FX

Fabric-Mod für **Minecraft 26.2**, die seltene RNG-Drops auf **Hypixel SkyBlock** feiert: Banner-Animation, Lichtstrahlen, Konfetti, Partikel um den Spieler und ein eigener Sound-Jingle. Je seltener der Drop, desto größer die Show.

Die Mod läuft nur auf deinem Client. Sie liest den Chat und zeichnet Effekte lokal. Sie sendet nichts an den Server und automatisiert nichts.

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

## Installation

1. [Fabric Loader](https://fabricmc.net/use/) 0.20.1 oder neuer für Minecraft 26.2 installieren.
2. [Fabric API](https://modrinth.com/mod/fabric-api) für 26.2 in den `mods`-Ordner legen.
3. `rng-drop-fx-1.0.0.jar` in den `mods`-Ordner legen.

Minecraft 26.2 braucht Java 25. Der offizielle Launcher bringt es mit.

## Selbst bauen

```bash
./gradlew build
```

Dafür brauchst du ein JDK 25. Die fertige Mod liegt dann in `build/libs/rng-drop-fx-1.0.0.jar`.

## Befehle

| Befehl | Wirkung |
|---|---|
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

Datei: `.minecraft/config/rngdropfx.json`. Sie wird beim ersten Start angelegt. Nach dem Ändern `/rngfx reload` eingeben.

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
| `worldParticles`, `confetti`, `screenFlash`, `lightRays`, `screenShake`, `totemAnimation` | `true` | einzelne Effekte |
| `showGoodCatch` | `false` | auch normale GOOD CATCH-Schätze feiern |
| `trophyFishMinRank` | `GOLD` | ab welchem Rang Trophäenfische zählen |
| `spawnEvents` | `true` | seltene Spawns (Inquisitor, Vanquisher, Special Zealot, Seeungeheuer, Goblins) |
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
./gradlew test                 # 17 Unit-Tests für die Chat-Erkennung
./gradlew runClientGameTest    # startet einen echten Client, löst Drops aus und macht Screenshots
```

Ohne Bildschirm, z. B. auf einem Server: `xvfb-run -a ./gradlew runClientGameTest`.

## Statistik

Datei: `.minecraft/config/rngdropfx-stats.json`. Sie zählt Drops pro Bereich und Stufe und merkt sich die letzten 50.
