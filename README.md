# 🛡️ ZtoneSMP – Modulares Folia-26.2 SMP-System

Willkommen in der offiziellen Dokumentation für **ZtoneSMP** (Version 1.13.0).  
ZtoneSMP ist die modulare, vollständig **Folia-26.2-native** SMP-Edition von Ztone (Java 25, `folia-supported: true`).

---

## 📑 Inhaltsverzeichnis
1. [Übersicht & Module](#-übersicht--module)
2. [Clan-System & Clankasse](#1-clan-system--clankasse)
3. [ClearLag (Item-Bereinigung)](#2-clearlag-item-bereinigung)
4. [DeathChest (Todeskisten)](#3-deathchest-todeskisten)
5. [DragonEgg (Glow & Container-Sperre)](#4-dragonegg-glow--container-sperre)
6. [PlayRewards (Spielzeit & Streak-Belohnungen)](#5-playrewards-spielzeit--streak-belohnungen)
7. [StoneSit (Sitzen, Hinlegen, Spin & Spielerstapeln)](#6-stonesit-sitzen-hinlegen-spin--spielerstapeln)
8. [Hauptverwaltung, Auto-Backups & Konfiguration](#7-hauptverwaltung-auto-backups--konfiguration)
9. [PlaceholderAPI Gesamtübersicht](#8-placeholderapi-gesamtübersicht)
10. [Kompilierung & Entwicklung](#9-kompilierung--entwicklung)
11. [Changelog v1.1.0](#10-changelog-v110)
12. [Changelog v1.1.1](#11-changelog-v111)
13. [Changelog v1.1.2](#12-changelog-v112)
14. [Changelog v1.2.0](#13-changelog-v120)
15. [Changelog v1.3.0](#14-changelog-v130)
16. [Changelog v1.3.1](#15-changelog-v131)
17. [Changelog v1.3.2](#changelog-v132)
18. [Changelog v1.4.0](#changelog-v140)
19. [Changelog v1.5.0](#changelog-v150)
20. [Changelog v1.5.1](#changelog-v151)
21. [Changelog v1.6.0](#changelog-v160)
22. [Changelog v1.7.0](#changelog-v170)
23. [Changelog v1.8.0](#changelog-v180)
24. [Changelog v1.8.1](#changelog-v181)
25. [Changelog v1.8.2](#changelog-v182)
26. [Changelog v1.9.0](#changelog-v190)
27. [Changelog v1.10.0](#changelog-v1100)
28. [Changelog v1.10.1](#changelog-v1101)
29. [Changelog v1.11.0](#changelog-v1110)
30. [Changelog v1.11.1](#changelog-v1111)
31. [Changelog v1.12.0](#changelog-v1120)
32. [Changelog v1.12.1](#changelog-v1121)
33. [Changelog v1.13.0](#changelog-v1130)

---

## 🧩 Übersicht & Module

Alle 6 Module lassen sich zentral in `plugins/ZtoneSMP/config.yml` einzeln aktivieren oder deaktivieren. Deaktivierte Module werden über den `ModuleCommandFilterListener` automatisch aus Chat und Tab-Completion ausgeblendet:

* **Clansystem:** Clans, Ränge, Allianzen, Homes, Warps, Clan-Truhe, Clan-Kills, Clankasse/Bank (Vault), automatisches Steuersystem & ProtocolLib-Team-Glow (alle Features ab Erstellung freigeschaltet).
* **ClearLag:** Folia-konforme Boden-Item-Bereinigung (pro geladenem Chunk per `RegionScheduler`), Countdown-Warnungen und PlaceholderAPI-Support.
* **DeathChest:** Todesdoppelkisten bei **jedem** Spielertod (ohne PvPManager) – bei PvP-Kill mit zeitlichem Killer-Schutz, bei PvE-Tod sofort für alle offen, inkl. TextDisplay-Hologramm, Restart-Persistenz und Welt-Steuerung.
* **DragonEgg:** Gilt für **jedes Vanilla-Drachenei** (`Material.DRAGON_EGG`) – permanenter Glow (für alle Spieler sichtbar, gekoppelt mit Clan-Glow), strikte Container-/Bundle-/Shulkerbox-/Hopper-/Entity-Sperre (Droppen, Platzieren & Deathchest erlaubt) sowie wöchentliche `/dragonquest`-Quest mit 7-Tage-Offline-/Ablauf-Einzug in den Admin-Vault (`/dragonegg vault`).
* **ItemStacker:** 100 % Folia-natives Performance-Modul (`RegionScheduler` + `isOwnedByCurrentRegion`), das identische Boden-Items (auch 1er- und 16er-Stacks) unbegrenzt zu **1 Entity** inkl. CustomName-Display zusammenfasst – dupe-frei für Spieler, Mobs und Hopper sowie voll kompatibel mit ClearLag.
* **PlayRewards:** Tägliche Belohnungen, Spielzeit-Belohnungen und Login-Streaks mit GUIs, AFK-Erkennung und optionalem Floodgate-Hook.
* **StoneSit:** *Wurde ab Version 1.2.0 als eigenständiges Folia-26.2-Plugin (`StonesitSMP`) ausgelagert.*

---

## 1. Clan-System & Clankasse

*Konfiguration:* `plugins/ZtoneSMP/clansystem/config.yml` & `messages.yml`

### 🔹 Spieler-Befehle (`/clan`)
| Befehl | Beschreibung | Berechtigung |
| :--- | :--- | :--- |
| `/clan` | Öffnet das Clan-Hauptmenü (bzw. No-Clan-Menü) | `clansystem.use` |
| `/clan create <Name>` | Erstellt einen neuen Clan | `clansystem.create` |
| `/clan disband` | Löst den eigenen Clan auf | Leader |
| `/clan leave` | Verlässt den aktuellen Clan | `clansystem.leave` |
| `/clan invite <Spieler>` / `/clan accept [Clan]` / `/clan deny [Clan]` | Lädt Spieler ein bzw. nimmt Einladungen an/lehnt sie ab | `clansystem.invite` / `clansystem.join` |
| `/clan apply <Clan>` / `/clan applyaccept\|applydeny <Spieler>` / `/clan join <Clan>` | Bewirbt sich bei einem Clan, bearbeitet Bewerbungen bzw. tritt bei | `clansystem.join` / `clansystem.invite` |
| `/clan kick <Spieler>` | Entfernt ein Mitglied aus dem Clan | `clansystem.kick` |
| `/clan sethome` / `/clan home` / `/clan delhome` | Verwaltet das Clan-Home | `clansystem.home` |
| `/clan setwarp <Name>` / `/clan warp <Name>` / `/clan delwarp <Name>` / `/clan warps` | Verwaltet Clan-Warps | `clansystem.warp` |
| `/clan chest` | Öffnet die virtuelle Clan-Truhe | `clansystem.chest` |
| `/clan quests` | Öffnet die wöchentlichen Clan-Quests (mit Kassen-Bonus & Steuer-Rabatt) | `clansystem.use` |
| `/clan log` | Öffnet das paginierte Clan-Aktivitäts- & Truhen-Log (mit Kategorie-Filter) | `clansystem.use` |
| `/clan ping [Notiz]` | Markiert deine Position für alle Clan-Mitglieder mit Actionbar-Richtungspfeil & Partikel-Säule | `clansystem.use` |
| `/clan bank [deposit\|withdraw\|info\|transactions\|top\|taxes]` | Verwaltet die Clankasse (Vault) | `clansystem.use` |
| `/clan deposit <Betrag>` / `/clan withdraw <Betrag>` | Ein- & Auszahlung direkt über Hauptbefehl | `clansystem.use` |
| `/clan taxes` | Zeigt anstehende Clan-Steuern & Schonfrist | `clansystem.use` |
| `/clan top [kills\|balance]` | Zeigt Top-Clans nach Kills oder Clankasse | `clansystem.top` |
| `/clan info [Clan]` / `/clan list` | Zeigt Clan-Infos bzw. Clan-Liste | `clansystem.info` / `clansystem.list` |
| `/clan chat <Nachricht>` / `/clan ac <Nachricht>` | Schreibt in den Clan- bzw. Allianz-Chat | `clansystem.chat` / `clansystem.ally` |
| `/clan ally <invite\|accept\|deny\|remove> <Clan>` | Verwaltet Clan-Allianzen | `clansystem.ally` |
| `/clan rank <set\|create\|delete\|rename>` | Verwaltet Clan-Ränge | `clansystem.rank` |
| `/clan settings` / `/clan suffix <Tag>` | Öffnet Einstellungen bzw. setzt Suffix | `clansystem.settings` |
| `/clan promote <Spieler>` / `/clan demote <Spieler>` / `/clan transfer <Spieler>` | Befördert/degradiert Mitglieder oder überträgt Leadership | Leader / Rangrecht |

### 🔹 Admin-Befehle (`/clanadmin`)
*Hauptberechtigung:* `clansystem.admin`  
`/clanadmin <reload|delete|setleader|chest|kills|info|forcejoin|forceleave|list|settings|bold|home|warp|promote|demote|taxes|bank|inactivity|help>`

---

## 2. ClearLag (Item-Bereinigung)

*Konfiguration:* `plugins/ZtoneSMP/clearlag/config.yml`

| Befehl | Beschreibung | Berechtigung |
| :--- | :--- | :--- |
| `/clearlag clear` | Entfernt sofort alle herumliegenden Items (Folia `RegionScheduler` pro Chunk) | `clearlag.admin` |
| `/clearlag time` | Zeigt verbleibende Zeit bis zum nächsten Auto-Clear | `clearlag.admin` |
| `/clearlag reload` | Lädt die ClearLag-Konfiguration neu | `clearlag.admin` |

---

## 3. DeathChest (Todeskisten)

*Konfiguration:* `plugins/ZtoneSMP/deathchest/config.yml`

* Spawnt bei **jedem** Spielertod eine geschützte Doppelkiste mit TextDisplay-Hologramm und Restart-Persistenz (`chests.yml`).
* **PvP-Tod (rein Vanilla-Erkennung, kein PvPManager):** Für den Killer gesperrt (`killer-lock-seconds`, Standard: 30s).
* **PvE-/Umwelttod:** Sofort für alle offen.

| Befehl | Beschreibung | Berechtigung |
| :--- | :--- | :--- |
| `/deathchest bypass [on\|off] [Spieler]` | Aktiviert/deaktiviert den Killer-Lock-Bypass | `deathchest.bypass` / `deathchest.bypass.other` |
| `/deathchest world <welt\|here\|*\|list> [on\|off]` | Aktiviert/deaktiviert Deathchests pro Welt | `deathchest.admin` |
| `/deathchest clear` | Entfernt alle aktiven Todeskisten | `deathchest.admin` |
| `/deathchest reload` | Lädt die Konfiguration neu | `deathchest.admin` |

---

## 4. DragonEgg (Glow & Container-Sperre)

*Konfiguration:* `plugins/ZtoneSMP/dragonegg/config.yml`

* Gilt für **jedes Vanilla-Drachenei** (`Material.DRAGON_EGG`, inkl. verschachtelt in Shulkerboxen/Bundles).
* **Permanenter Glow:** Jeder Träger leuchtet permanent für alle Spieler (gekoppelt an `GlowManager` / ProtocolLib).
* **Container- & Entity-Sperre:** Blockiert das Einlegen in Kisten, Fässer, Endertruhen, Shulkerboxen, Bundles, Hopper, Dropper, Dispenser, Werkbänke (inkl. 2x2 Crafting-Grid), Crafter, Öfen, Clan-Truhen, externe Plugin-Container sowie ItemFrames, ArmorStands, Allays, ChestBoats, Minecarts und Spezialblöcke.
* **Erlaubt:** Droppen (`Q`), Platzieren als Block sowie automatische Sicherung in der Deathchest beim Tod.

| Befehl | Beschreibung | Berechtigung |
| :--- | :--- | :--- |
| `/dragonquest` (`/dq`, `/eggquest`) | Öffnet das 3×9-Quest-GUI für die wöchentliche Drachenei-Quest | – |
| `/dragonegg vault` | Öffnet den Admin-Vault mit eingezogenen Dracheneiern (exakter Original-ItemStack) | OP / `*` / `dragonegg.admin` |
| `/dragonegg bypass [on\|off] [Spieler]` | Umgeht Glowing, Container-Sperre & Quest-Timer | `dragonegg.bypass` / `dragonegg.bypass.other` |
| `/dragonegg reload` | Lädt die Konfiguration neu | `dragonegg.admin` |

---

## 5. PlayRewards (Spielzeit & Streak-Belohnungen)

*Konfiguration:* `plugins/ZtoneSMP/playrewards/config.yml` & `rewards/{daily,playtime,streak}.yml`

| Befehl | Aliase | Beschreibung | Berechtigung |
| :--- | :--- | :--- | :--- |
| `/playrewards` | `/pr`, `/playreward` | Öffnet das Belohnungsmenü | `playrewards.use` |
| `/playrewards reload` | - | Lädt alle Belohnungs-Configs neu | `playrewards.admin` |
| `/playrewards sync [Spieler]` | - | Synchronisiert Spielzeit über PlaceholderAPI | `playrewards.admin` |
| `/playrewards setplaytime <Spieler> <Zeit>` | - | Setzt Spielzeit manuell (`1000s`, `5h`, `3d`) | `playrewards.admin` |
| `/playrewards resetstreak <Spieler>` | - | Setzt Login-Streak zurück | `playrewards.admin` |

---

## 6. StoneSit (Sitzen, Hinlegen, Spin & Spielerstapeln)

*Konfiguration:* `plugins/ZtoneSMP/stonesit/config.yml`

| Befehl | Aliase | Beschreibung | Berechtigung |
| :--- | :--- | :--- | :--- |
| `/sit` | `/gsit`, `/stonesit` | Setzt dich auf den aktuellen Block | `stonesit.sit` |
| `/lay` | `/glay`, `/layback`, `/glayback` | Legt dich hin (zählt als Schlafen ohne Respawn-Punkt) | `stonesit.lay` |
| `/legsup` | `/glegsup` | Legt dich mit hochgestreckten Beinen hin | `stonesit.legsup` |
| `/spin` | `/gspin`, `/stonespin` | Startet 360°-Spin-Animation | `stonesit.spin` |
| `/stonesitreload` | `/gsitreload`, `/gsitrl`, `/stonesitrl` | Lädt die StoneSit-Konfiguration neu | `stonesit.reload` |

---

## 7. Hauptverwaltung, Auto-Backups & Konfiguration

| Befehl | Beschreibung | Berechtigung |
| :--- | :--- | :--- |
| `/ztonesmp reload` | Lädt alle aktiven Module & Konfigurationen neu | `ztonesmp.admin` |
| `/ztonesmp backup` | Erstellt sofort ein asynchrones Datenbank-Backup | `ztonesmp.admin` |

* **Automatisches Backup-System (`DatabaseBackupManager`):** Erstellt im konfigurierten Intervall (Standard: alle 5 Minuten via Folia `AsyncScheduler`) **sowie immer beim Stoppen/Restarten des Servers** (`onDisable()`) atomare Backups von `clans.db` und `playrewards/playrewards.db` in `plugins/ZtoneSMP/backups/`.

---

## 8. PlaceholderAPI Gesamtübersicht

* **Clansystem:** `%clansystem_...%` & `%ztonesmp_...%`
* **ClearLag:** `%clearlag_countdown%`, `%clearlag_countdown_digital%`, `%clearlag_countdown_smallcaps%`
* **PlayRewards:** `%playrewards_...%`
* **StoneSit:** `%stonesit_...%` & `%gsit_...%`

---

## 9. Kompilierung & Entwicklung

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-25.0.3"
.\gradlew.bat build --no-daemon
```
Die fertige Fat-JAR liegt unter `build/libs/ZtoneSMP-1.3.2.jar`.

---

## 10. Changelog v1.1.0

### 🚀 Neue Architektur & Folia-26.2-Migration
* **Umbenennung & Modularisierung:** `ClansystemSMP` vollständig zu **ZtoneSMP** (`de.Z7534.ztonesmp`) umgebaut – mit globaler `config.yml`, Modul-Schaltern, `/ztonesmp <reload|backup>` und `ModuleCommandFilterListener`.
* **5 neue Module aus Ztone auf Folia 26.2 portiert:** `ClearLag`, `Deathchest` (ohne PvPManager), `DragonEgg` (Vanilla-Ei, Glow + vollständige Container-/Bundle-/Entity-Sperre), `PlayRewards` (mit optionalem Floodgate-Hook) und `StoneSit` (ohne Claims, mit optionalem WorldGuard-Hook).
* **Automatische & Shutdown-Backups:** Periodische SQLite-Backups per `AsyncScheduler` plus verpflichtendes Shutdown-/Restart-Backup in `plugins/ZtoneSMP/backups/`.

### 🧹 Cleanup & Vereinheitlichung
* **Englische Commands (deutsche Nachrichten in SmallCaps):** DE/EN-Command-Doppelungen in allen Modulen auf Englisch vereinheitlicht und doppelte Utility-Klassen (`ConfigUtil`, `SmallCapsUtil`) dedupliziert.

---

## 11. Changelog v1.1.1

### ⚡ Folia-26.2-Optimierungen & Clan-Suffix-Schutz
* **Versionierung:** Plugin auf Version `1.1.1` angehoben.
* **Asynchrones Deathchest-Speichern (`DeathChestManager`):** Das Schreiben von `deathchest/chests.yml` beim Schließen einer Todeskiste erfolgt im laufenden Betrieb nun asynchron über Folias `AsyncScheduler` (mit Snapshot auf dem Region-Thread und synchronem Fallback bei `onDisable()`).
* **Region-lokale Pose-Viewer (`StoneSitPose.getNearbyPlayers`):** Nutzt nun region-lokales `seatLoc.getNearbyPlayers(range)` statt `world.getPlayers()` für volle Folia-Sicherheit.
* **Farbcode-Sperre im Clan-Suffix (`/clan suffix` & `ClanSuffixGUI`):** Eingaben mit `&`-, `§`- oder `<...>`-Formatierungscodes werden ab sofort direkt blockiert (mit deutscher SmallCaps-Fehlermeldung).

---

## 12. Changelog v1.1.2

### 🛏️ StoneSit (`/lay`) Bugfix
* **Versionierung:** Plugin auf Version `1.1.2` (`+0.0.1` Patch) angehoben.
* **StoneSit `/lay`-Kopf-Fix (`StoneSitPose.java`):**
  * Fehlerhafte Kopfrotation in `updateDirection()` für Liegeposen (`LAY`, `LEGS_UP`) entfernt und NPC-Rotation beim Spawn auf `yaw = 0f, pitch = 0f` sowie `ClientboundRotateHeadPacket(0)` fixiert – der Kopf schaut beim Liegen nun immer sauber gerade nach oben ohne wegzubuggen.

---

## 13. Changelog v1.2.0

### 📦 Auslagerung von StoneSit als eigenständiges Folia-Plugin (`StonesitSMP`)
* **Versionierung:** Plugin auf Version `1.2.0` (`+0.1.0` Minor) angehoben.
* **StoneSit extrahiert:** Das StoneSit-Modul wurde vollständig aus ZtoneSMP entfernt und als eigenständiges Folia-26.2-Plugin **StonesitSMP** veröffentlicht.

---

## 14. Changelog v1.3.0

### 🛠️ Admin-Status, GitHub-Update-Checker & JUnit-Tests
* **Versionierung:** Plugin auf Version `1.3.0` (`+0.1.0` Minor) angehoben.
* **Neuer Diagnose-Befehl (`/ztonesmp status`):** Zeigt Admins aktive/inaktive Module, Datenbank-Typ & HikariCP-Pool-Auslastung, letztes Backup sowie erkannte Hooks.
* **Automatischer GitHub-Update-Checker (Folia-nativ):** Prüft beim Start über `AsyncScheduler` auf neue Releases (`Z7534/ZtoneSMP`) und benachrichtigt Admins (`ztonesmp.admin`) über `EntityScheduler`.
* **Automatisierte JUnit-5-Tests (`CoreLogicTest`):** Laufen automatisch bei jedem Build.

---

## 15. Changelog v1.3.1

### 🧹 Memory-Leak- & Shutdown-Fixes
* **Versionierung:** Plugin auf Version `1.3.1` (`+0.0.1` Patch) angehoben.
* **PlayRewards & DeathChest:** Quit-Eviction für `cachedPlayerData`, `cachedPlaytimeSeconds` & `lastClickTime`; `activeChestSnapshots`-Leak bei abgelaufener Todeskiste behoben.
* **Shutdown & Hygiene:** `ClanPlaceholders` werden bei `onDisable()` sauber `unregister()`-t, `AbstractGUI.openGuis` & `instance` werden aufgeräumt, `GlowManager` evictet stale Offline-Referenzen, und `HttpClient` in `GitHubUpdateChecker` nutzt `try-with-resources`.

---

## Changelog v1.3.2

* **Versionierung:** Patch-Update auf `1.3.2`.
* **Build-Fix:** Die Version in der `plugin.yml` wurde nicht neu erzeugt, daher zeigte `/pl` eine alte Version. `processResources` registriert Version und Beschreibung nun als Task-Inputs.

---

## Changelog v1.4.0

### 🥚 DragonEgg Wöchentliche Quest & Admin-Vault (Folia 26.2)
* **Versionierung:** Plugin auf Version `1.4.0` (`+0.1.0` Minor) angehoben.
* **Wöchentliche Quest (`/dragonquest`, Aliase: `/dq`, `/eggquest`):**
  * 100 % Folia-26.2-nativ (`GlobalRegionScheduler`, `EntityScheduler`, `AsyncScheduler`).
  * Zählt nur solange das Drachenei im Inventar liegt (Standard: 8h Spielzeit, 1.500 Blöcke, 150 Mobs in 7 Tagen; konfigurierbar in `dragonegg/config.yml`).
  * Anti-Exploit-Temp-Save pro Spieler in `dragonegg/quest-data.yml`: Droppen/Platzieren und Wiederaufheben setzt Zyklus und Fortschritt nicht zurück.
  * Aufgeräumtes 3×9-Quest-GUI ohne unnötige Lore; Fallback-Nachricht, falls der Spieler kein Drachenei trägt.
  * `/dragonegg bypass` pausiert Quest- und Offline-Timer; beim Tod landet das Ei weiterhin normal in der Deathchest.
* **7-Tage-Offline-/Ablauf-Einzug & Admin-Vault (`/dragonegg vault`):**
  * Ist der Träger 7 Tage offline oder erfüllt die Wochen-Quest nicht rechtzeitig, landet der **exakte Original-ItemStack** (inkl. Custom-Lore/Name/PDC) im Admin-Vault; Offline-Spielern wird das Ei beim nächsten Join automatisch entzogen.
  * Admins (OP / `*` / `dragonegg.admin`) erhalten sofort und bei jedem Join eine klickbare SmallCaps-Benachrichtigung für `/dragonegg vault`.
  * Ist der Vault leer, zeigt `/dragonegg vault` eine Fallback-Nachricht (inkl. aktuellem Träger, falls das Ei noch in einem Inventar ist).

---

## Changelog v1.5.0

### 🔄 Volle Ztone-Parität, ProtocolLib-Glow-Fixes & Folia-26.2-Härtung
* **Versionierung:** Plugin auf Version `1.5.0` (`+0.1.0` Minor) angehoben.
* **Clansystem-Parität mit Ztone:**
  * **Global-Chat-Broadcasts:** `broadcasts.member-kicked`, `broadcasts.alliance-formed` und `broadcasts.alliance-broken` ergänzt; Gründung, Auflösung, Beitritt, Austritt, Kick sowie Allianz geschlossen/aufgelöst erscheinen sauber global im Chat.
  * **Klickbare `[✔ Annehmen]` / `[✖ Ablehnen]` Chat-Buttons:** `MessageManager.sendClickableDecision()` für Clan-Einladungen (`/clan accept|deny`), Bewerbungen (`/clan applyaccept|applydeny`) und Allianz-Anfragen (`/clan ally accept|deny`).
  * **Kontextbezogene `/clan` Tab-Completion:** Vollständig auf Ztone-Stand (`deny`, `applyaccept`, `applydeny`, `home`/`delhome`, `ally invite|accept|deny|remove` kontextgefiltert, `rank delete|rename`, Case-Insensitive `warp`/`delwarp`, `/clan top [kills|balance]`).
  * **`ChatInputManager`:** SmallCaps + Prefix bei Abbruch angeglichen.
* **ProtocolLib-Glow & DragonEgg (Folia 26.2):**
  * `GlowPacketHook`: `packet.shallowClone()` + `event.setPacket(cloned)` verhindert Shared-Packet-Mutationen zwischen Viewern.
  * `GlowManager`: `externalGlowingPlayers` cached nur noch Potion-Glow (kein 5-Sekunden-Stale-Cache nach DragonEgg-Verlust).
  * `DragonEggManager`: Metadata-Refresh beim Aufheben, Verlieren und Bypass-Toggle bei aktivem Clan-Glow.
  * **Dupe- & Container-Fixes:** Cursor-Dupe & Bypass-Logout-Dupe in `DragonEggQuestManager` behoben, Mob-Pickup & MC-26.2-`*_SHELF`-Blöcke geblockt, `block-containers`-Toggle & `messages.only-players` ergänzt, Admin-Check & EventPriority im Vault-GUI gefixt, `onEntityDeathQuest` & `tick()` Folia-thread-safe gemacht.
* **Clansystem GUIs, DB, Deathchest, ClearLag & PlayRewards (Folia-Härtung & Bugfixes):**
  * **Exploit- & Bugfixes:** `ClanChestGUI` (Folia Cross-Region-Schutz, `COLLECT_TO_CURSOR`/`SWAP_OFFHAND`-Fix, Resize-Dupe-Fix), `ClanBankTransactionsGUI` (atomares Withdraw + Re-Auth), `ClanRankEditGUI` (Privilege-Escalation-Fix), `ClanSettingsGUI` (Admin-Rename), `ClanApplicationActionsGUI`, `ClanTopGUI`, `ClanIconGUI`, `ColorUtils` (`&x`-Hex + `stripColors`), `MessageManager.applyPlaceholders`, `EconomyManager` (`ThreadLocal`), `ClanTaxManager` (atomare Abbuchung + Doppel-`$$`-Fix), `GUIListener` (`getHolder(false)`), doppelten DB-Backup-Task entfernt, `SqliteDialect` (`busy_timeout=10000`).
  * `DeathChestManager` & `DeathChestListener`: Folia-Thread-Safety in `tick()`, `findSafePlacement()`, `cleanOrphanHolograms()` & `clearAll()`, `keepInventory`-Respekt, `persistence`-Check, `?`→`»`-Titel-Fix.
  * `ClearLagManager`: `/clearlag clear` über `GlobalRegionScheduler`, `interval-seconds`-Guard.
  * `PlayRewards`: MariaDB/MySQL-Upsert, `tier_1` (`0.5h`), `isStreakClaimedToday`, ungültige `/staffclaim addclaims`-Zeilen aus `playtime.yml` entfernt, MC-26.2-Sounds, `Text.line()` (keine kursiven GUIs), Prefix & `GitHubUpdateChecker` auf `»`-Standard gebracht.

---

## Changelog v1.5.1

### ⚰️ DeathChest End-Fix & Folia-Audit
* **Versionierung:** Plugin auf Version `1.5.1` (`+0.0.1` Patch) angehoben.
* **DeathChest (End-Verschwinden & Komplett-Audit, 100 % Folia-26.2-safe):**
  * **End-Void-Platzierung gefixt (`DeathChestManager.findSafePlacement`):** Sucht bei Void-Toden (`y < minHeight`) nun über die gesamte Bauhöhe inkl. Folia-region-sicherer Spiral-Suche (Radius 16) nach der nächsten sicheren Insel-Oberfläche; im offenen End-Void wird auf erreichbarer Höhe (`y = 50`) statt bei `y = 1` platziert.
  * **Automatische Block-Integrität (`ensureChestBlocks`):** `tick()`, `onChunkLoad()` und `loadActiveChests()` stellen zerstörte/überschriebene Kistenblöcke (z. B. durch Enderdrache, End-Portal-/Obsidian-Plattform-Regeneration oder Chunk-Reloads) automatisch wieder als verbundene Doppelkiste her.
  * **End-Portal-, Plattform- & Container-Schutz:** Schützt `END_PORTAL`, `END_PORTAL_FRAME`, `END_GATEWAY`, `NETHER_PORTAL`, `DRAGON_EGG`, `BEDROCK`, `SPAWNER`, `LAVA` sowie sämtliche Container (`InventoryHolder`); meidet die Vanilla-End-Spawn-Plattform (`x=98..102, y=48..52, z=-2..2`).
  * **Zusätzlicher Event-Schutz (`DeathChestListener`):** Blockiert `EntityChangeBlockEvent`, `BlockFadeEvent`, `BlockFromToEvent` und `StructureGrowEvent` auf Deathchest-Blöcken.
  * **Kein Item-Verlust, Persistenz & Shutdown-Hologramm-Fix:** Fallback-Drop bei `createDeathChest`-Fehler; beide Chunks (`loc1`/`loc2`) an Chunk-Grenzen geladen; `removeDeathChest()` persistiert sofort async nach `chests.yml`; `tick()` schließt leere Kisten nicht vor aktiven Viewern; `WorldLoadEvent` + Pending-Queue für spät geladene Welten; `removeAllHolograms()` räumt beim Shutdown nun tatsächlich alle aktiven Deathchest-Hologramme auf.

---

## Changelog v1.6.0

### 🔔 Live GitHub-Release-Update-Benachrichtigung im Chat (Folia 26.2)
* **Versionierung:** Plugin auf Version `1.6.0` (`+0.1.0` Minor) angehoben.
* **Live-Update-Checker (`GitHubUpdateChecker`):**
  * Prüft nun im laufenden Betrieb alle 5 Minuten über den Folia `AsyncScheduler` mit HTTP-`ETag`/`If-None-Match` (`304 Not Modified` schont das GitHub-Rate-Limit) auf neue GitHub Releases.
  * Sobald ein neues Release live erscheint, werden alle aktuell online befindlichen Admins (OP oder `ztonesmp.admin`) sofort über `GlobalRegionScheduler` + `EntityScheduler` per klickbarer SmallCaps-Chatnachricht inkl. Hover-URL informiert (1× pro neuer Version, Join-Hinweis bleibt erhalten).

---

## Changelog v1.7.0

### 🏰 Clansystem: Wöchentliche Quests, Aktivitäts-Log & Clan-Ping (100 % Folia 26.2)
* **Versionierung:** Plugin auf Version `1.7.0` (`+0.1.0` Minor) angehoben.
* **Wöchentliche Clan-Quests (`/clan quests`, `ClanQuestManager`, `ClanQuestsGUI`):**
  * 3 gemeinsame Wochen-Ziele pro Clan (Blöcke abbauen, Monster besiegen, gemeinsame Spielzeit, Erze abbauen, Angeln), persistent in `weekly_quests`, 100 % Folia-nativ (`GlobalRegionScheduler` + `EntityScheduler`).
  * Belohnungen: Clankassen-Bonus sowie automatischer **Steuer-Rabatt** (Standard: `-10 %` pro fertiger Quest, max. `-30 %`) beim nächsten Steuereinzug (`ClanTaxManager`).
  * Direkt im `ClanMainGUI` (Slot 11) und per `/clan quests` erreichbar.
* **Aktivitäts- & Truhen-Log (`/clan log`, `ClanActivityLogManager`, `ClanLogGUI`):**
  * Protokolliert exakte Item-Diffs beim Schließen der `/clan chest`, Mitglieder-Beitritte/-Austritte/-Transfers, Bank-Ein-/Auszahlungen und abgeschlossene Quests persistent in `activity_logs`.
  * Paginiertes GUI mit Kategorie-Filter (`Alle → Truhe → Mitglieder → Clankasse → Quests`) im `ClanMainGUI` (Slot 15) und per `/clan log`.
* **Clan-Ping (`/clan ping [Notiz]`, `ClanPingManager`):**
  * Markiert eine Position temporär (Standard: 25 s, 10 s Cooldown) für alle online Clan-Mitglieder mit Live-Actionbar-Richtungspfeil (`⬆ ↗ ➡ ↘ ⬇ ↙ ⬅ ↖`), Distanz in Blöcken, Sound und Partikel-Säule – 100 % Folia-region-safe via `EntityScheduler`.

---

## Changelog v1.8.0

### 🏰 Clansystem: 40-Tage-Inaktivitäts-Cleanup & Admin-Schutz (100 % Folia 26.2)
* **Versionierung:** Plugin auf Version `1.8.0` (`+0.1.0` Minor) angehoben.
* **Automatisches Clan-Inaktivitäts-Cleanup (`ClanInactivityManager`, Folia `GlobalRegionScheduler`):**
  * Überwacht die Aktivität jedes einzelnen Clan-Mitglieds (`members.last_seen`, automatisches Update bei Join & Quit, sichere Initialisierung alter Datensätze).
  * Erst wenn **wirklich ALLE Mitglieder** eines Clans länger als konfigurierbare **40 Tage** offline sind, wird der Clan automatisch aufgelöst (`inactivity-cleanup:` in `clansystem/config.yml`). Sobald sich auch nur ein einziges Mitglied einloggt, wird der Timer sofort zurückgesetzt.
* **Admin-Befehl zum Schützen bestimmter Clans (`/clanadmin inactivity ...`, Permission `clansystem.admin.inactivity`):**
  * `/clanadmin inactivity exempt <clan> [on|off]` & `unexempt <clan>` — schützt abgemeldete Clans dauerhaft vor dem automatischen Cleanup (persistent in `clans.inactivity_exempt`).
  * `/clanadmin inactivity list` — listet alle geschützten Clans.
  * `/clanadmin inactivity info <clan>` — zeigt Online-Status, zuletzt aktives Mitglied, Offline-Tage, Resttage & Schutzstatus.
  * `/clanadmin inactivity reset <clan>` — setzt die Aktivität aller Mitglieder des Clans manuell zurück.
  * `/clanadmin inactivity cleanup [tage] [confirm]` — Vorschau ohne `confirm`, Ausführung mit `confirm`.

---

## Changelog v1.8.1

### 🎨 Clansystem Farb- & Format-Isolation (Kein Ausbluten mehr)
* **Versionierung:** Plugin auf Version `1.8.1` (`+0.0.1` Patch) angehoben.
* **Clan-Name & Suffix sauber zurückgesetzt (`Clan.getColoredName`, `Clan.getColoredSuffix`):** Hängen nun stets `&r` am Ende an, sodass Gradient-Farben, Fett (`&l`) oder Durchgestrichen (`&m`) aus Clan-Namen/Suffixen niemals in nachfolgenden Text, Chat oder PlaceholderAPI-Ausgaben ausbluten.
* **Automatische Farbwiederherstellung (`MessageManager.applyPlaceholders`):** Stellt nach farbigen Platzhaltern (`%clan%`, `%suffix%`, etc.) automatisch die zuvor aktive Textfarbe wieder her, falls direkt dahinter kein neuer Farbcode steht.
* **`/clanadmin forcejoin` & `forceleave`:** Textfarbe (`&a`) nach dem farbigen Clan-Namen explizit wiederhergestellt.

---

## Changelog v1.8.2

### 🛡️ Clansystem Inaktivitäts-Absicherung (`last_seen`-Fix, 100 % Folia 26.2)
* **Versionierung:** Plugin auf Version `1.8.2` (`+0.0.1` Patch) angehoben.
* **Präzise `last_seen`-Ermittlung (`ClanInactivityManager`):** Nutzt nun `Math.max(dbLastSeen, offline.getLastSeen(), offline.getLastPlayed())` inkl. Sekunden/Millisekunden-Normalisierung und Plausibilitätsprüfung (`>= 2020-01-01`), sodass aktive Clans niemals wegen veralteter Datenbank-Zeitstempel fälschlich entfernt werden.
* **Shutdown-Flush & sicherer Start-Delay:** Sichert beim Server-Shutdown (`ZtoneSMP.onDisable()`) automatisch die aktuelle Aktivität aller online befindlichen Clan-Mitglieder (`touchAllOnlineMembers()`) und startet den Folia-`GlobalRegionScheduler`-Cleanup-Task erst nach dem regulären Prüf-Intervall (Standard: 60 Minuten) statt 60 Sekunden nach Boot.

---

## Changelog v1.9.0

### 👑 DragonEgg Admin-Commands, Quest-Urlaub & Container-Performance (100 % Folia-nativ)
* **Versionierung:** Plugin auf Version `1.9.0` (`+0.1.0` Minor) angehoben.
* **Quest-Urlaub & Befreiung (`/dragonegg quest exempt <spieler> <tage|perm|off>`):**
  * Befreit Spieler persistent (in `dragonegg/quest-data.yml`) für X Tage (1–365) oder dauerhaft (`perm`) von Wochen-Quest & Offline-Einzug – auch für Offline-Spieler.
  * Während aktivem Quest-Urlaub oder `/dragonegg bypass` pausieren Zyklus- & Offline-Timer automatisch; `/dragonquest` zeigt den Befreiungsstatus (inkl. Restdauer) in Slot 4 an.
* **Neue Admin-Commands (`dragonegg.admin`, volle Tab-Completion & Folia-`EntityScheduler`):**
  * `/dragonegg quest complete <spieler>` – schließt die aktuelle Wochen-Quest sofort ab.
  * `/dragonegg quest reset <spieler>` – setzt Fortschritt & Zyklus-Timer zurück.
  * `/dragonegg quest extend <spieler> <tage>` – verlängert die Wochenfrist um X Tage.
  * `/dragonegg info [spieler]` & `/dragonegg list` – vollständige Status- & Träger-/Urlaubs-/Vault-Übersicht.
  * `/dragonegg confiscate <spieler>` – zieht das Drachenei manuell (Folia-safe via `EntityScheduler` bzw. beim nächsten Join) in den Admin-Vault ein.
* **Performance-Fix (`DragonEggManager.isOrContainsEgg`):** Prüft vor `hasItemMeta()`/`getItemMeta()` erst per `isContainerMaterial(...)`, ob das Item ein Container ist, und vermeidet so unnötige `getItemMeta()`-Aufrufe auf Werkzeugen/Rüstungen.

---

## Changelog v1.10.0

### 📦 Neues Folia-Performance-Modul: `itemstacker` (Unbegrenztes Boden-Item-Stacking)
* **Versionierung:** Plugin auf Version `1.10.0` (`+0.1.0` Minor) angehoben.
* **100 % Folia-nativ (`GlobalRegionScheduler` + `RegionScheduler` + `Bukkit.isOwnedByCurrentRegion`):**
  * Fasst identische Boden-Items (`ItemStack.isSimilar(...)` inkl. Name, Lore, Verzauberungen, Haltbarkeit, Trank-Effekte, Shulker-Inhalt & PDC) zu einem einzigen `Item`-Entity zusammen – inklusive nicht-stackbarer Items (1er-Stacks wie Schwerter, Rüstungen, Tränke) und 16er-Stacks (z. B. Enderperlen, Schneebälle).
  * Unbegrenztes Stack-Limit standardmäßig (`max-stack-size: -1` in `itemstacker/config.yml`, optional begrenzbar).
  * Das schwebende Mengen-Display über dem Item nutzt den nativen CustomName des `Item`-Entities (0 Extra-Entities, automatische Bewegung, keine verwaisten Hologramme bei Despawn oder ClearLag).
  * Respektiert Item-Owner (`item.getOwner()`), Deko-/Shop-Items (`canPlayerPickup()`), konfigurierbare `disabled-worlds` und `blacklist`.
* **100 % dupe-freie Entnahme & Farm-Kompatibilität:**
  * Spieler-Pickup (`EntityPickupItemEvent`), Trichter/Hopper (`InventoryPickupItemEvent`) sowie Allays/Villager/Mobs entnehmen stets exakt so viele Items wie in das Ziel-Inventar passen und aktualisieren den Rest-Stack am Boden persistent per PDC (`ztonesmp:itemstacker_amount`).

---

## Changelog v1.10.1

### 🛡️ Folia-Performance-, Sicherheits- & Bug-Fixes
* **Versionierung:** Plugin auf Version `1.10.1` (`+0.0.1` Patch) angehoben.
* **Clankasse Race-Condition / Dupe-Fix (`ClanCommand`):** `handleWithdraw` zieht den Betrag nun zuerst atomar (`synchronized`) per `clan.withdraw(amount)` ab und führt erst danach `eco.depositPlayer(...)` aus; bei einem Vault-Fehler wird der Betrag sofort per `clan.deposit(amount)` zurückgebucht.
* **Non-Blocking Offline-Spieler-Auflösung (`ClanCommand`, `ClanAdminCommand`):** Synchron blockierende `Bukkit.getOfflinePlayer(String)`-Aufrufe durch direkte Clan-Member-Suche sowie `Bukkit.getOfflinePlayerIfCached(name)` ersetzt.
* **ClearLag Schutz (`ClearLagManager`):** Löscht niemals Deko-/Shop-Items (`!canPlayerPickup()` oder `pickupDelay >= 32000`) sowie `DRAGON_EGG`.
* **ItemStacker Folia-Performance & Fixes (`ItemStackerManager`, `ItemStackerListener`, `itemstacker/config.yml`):**
  * **Active-Chunk-Tracking:** Periodisches Merging (`merge-interval-ticks: 60`) plant `RegionScheduler`-Tasks nur noch für Chunks, in denen tatsächlich aktive Boden-Items liegen (0 unnötige Tasks für leere Chunks; `/itemstacker merge` scannt weiterhin alle geladenen Chunks).
  * `DRAGON_EGG` standardmäßig auf der `blacklist`.
  * Spieler-Pickup gestackter Items zählt `Statistic.PICKUP` korrekt hoch.
* **ClanChestGUI Sicherheit & Cleanup (`ClanChestGUI`, `ClanManager`):** Offene Clan-Truhen werden bei Kick/Entfernen oder Clan-Auflösung Folia-safe via `EntityScheduler` (inkl. Cursor-Rückgabe) geschlossen, `chestLocks` bei Clan-Auflösung aufgeräumt und DB-Saves beim Schließen nur noch bei Inhaltsänderung ausgelöst.
* **DragonEgg Memory-Leak-Prüfung (`DragonEggListener`):** `lastStoreWarning.remove(player.getUniqueId())` im `PlayerQuitEvent` verifiziert.
* **Admin-Command & Modul-Steuerung:**
  * Neuer Befehl `/itemstacker <merge|status|reload>` (Alias `/istack`, Permission `itemstacker.admin`) mit asynchronem Region-Scan, deutscher SmallCaps-Ausgabe und Tab-Completion.
  * Steuerbar über `modules.itemstacker: true` in `config.yml`, eingebunden in `/ztonesmp status`, `/ztonesmp reload` und `ModuleCommandFilterListener`. ClearLag bleibt unverändert erhalten.

---

## Changelog v1.11.0

### 💰 Clansystem Auto-Deletion: Clankassen-Auszahlung an zuletzt aktiven Spieler (100 % Folia 26.2)
* **Versionierung:** Plugin auf Version `1.11.0` (`+0.1.0` Minor) angehoben.
* **Automatische Kassen-Auszahlung bei Inaktivitäts-Löschung (`ClanInactivityManager`, `EconomyManager`, `ClanAdminCommand`):**
  * Wird ein inaktiver Clan nach Ablauf der 40-Tage-Frist (automatisch über `GlobalRegionScheduler` oder manuell via `/clanadmin inactivity cleanup`) aufgelöst und besitzt positives Guthaben in der Clankasse (`balance > 0`), wird der gesamte Betrag per Vault-Economy automatisch auf das Konto des **zuletzt online gewesenen Clan-Mitglieds** ausgezahlt (bei Gleichstand Priorität für den Leader, Fallback auf Leader-UUID).
  * `EconomyManager.deposit(...)` erstellt bei Bedarf automatisch ein fehlendes Offline-Spielerkonto in Vault und ignoriert ungültige/nicht-positive Beträge (Schulden werden niemals abgebucht).
  * Atomare Auszahlungsschutz-Logik: Schlägt Vault fehl oder ist keine Economy verfügbar, wird der Kontostand zurückgesetzt und die Clan-Löschung übersprungen, damit niemals Guthaben verloren geht.
  * `/clanadmin inactivity cleanup` zeigt in der Vorschau und Abschlussmeldung den auszuzahlenden Kassenbetrag sowie den Empfänger an.

---

## Changelog v1.11.1

### 🧹 ClearLag: Config-Option zum Deaktivieren der Auto-Clears (`auto-clear-enabled`, 100 % Folia 26.2)
* **Versionierung:** Plugin auf Version `1.11.1` (`+0.0.1` Patch) angehoben.
* **Auto-Clear abschaltbar (`clearlag/config.yml: auto-clear-enabled: true`):**
  * Mit `auto-clear-enabled: false` werden der automatische Folia-`GlobalRegionScheduler`-Clear-Timer sowie die 5m-/1m-Vorwarnungen vollständig deaktiviert – alle Befehle (`/clearlag clear`, `/clearlag time`, `/clearlag reload`) bleiben jedoch uneingeschränkt aktiv und nutzbar.
  * Live umschaltbar via `/clearlag reload` und `/ztonesmp reload` (inkl. `ClearLagModule.reload()` → `manager.syncWithConfig()`).
  * `/clearlag time` und PlaceholderAPI (`%clearlag_countdown_digital%` → `--:--`, `%clearlag_countdown_smallcaps%` → `ᴅᴇᴀᴋᴛɪᴠɪᴇʀᴛ`, neu `%clearlag_auto_enabled%`) spiegeln den deaktivierten Zustand sauber wider.

---

## Changelog v1.12.0

### 🛡️ Clansystem: Leave-Cooldown (Join & Create), `VIEW_LOGS`-Recht, Vollständiges Audit-Log & Clan-/Allianz-PvP (100 % Folia 26.2)
* **Versionierung:** Plugin auf Version `1.12.0` (`+0.1.0` Minor) angehoben.
* **Freiwilliger Leave-Cooldown (`ClanManager`, `ClanCommand`, `NoClanGUI`, `ClanApplicationActionsGUI`, `ClanAdminCommand`):**
  * Verlässt ein Spieler seinen Clan **selbstständig** (`/clan leave` oder GUI-Button, nicht bei Kick/Auflösung/Admin-`forceleave`), erhält er eine persistente Abklingzeit (`clansystem/config.yml: clan.leave-cooldown`, Standard `"24h"` – unterstützt Sekunden wie `3600`/`86400` sowie Einheiten wie `"24h"`, `"12h"`, `"1.5h"`, `"30m"`, `"1d"` oder optional `leave-cooldown-hours`; `0` = deaktiviert).
  * Während des aktiven Cooldowns (sofern kein `clansystem.bypass.cooldown`) sind **Beitritt** (`/clan join`), **Einladungs-Annahme** (`/clan accept`), **Einladen durch andere Clans** (`/clan invite`), **Bewerben** (`/clan apply`), **Bewerbungs-Annahme** (`/clan applyaccept` & GUI) sowie **Clan-Erstellung** (`/clan create` & `NoClanGUI`) atomar über In-Memory-Cache + DB-Persistenz gesperrt.
  * Neuer Admin-Befehl `/clanadmin cooldown <info|clear> <spieler>` zum Prüfen und Zurücksetzen.
* **Clan-Berechtigung `VIEW_LOGS` & vollständiges Aktivitäts-Log (`Permission`, `ClanActivityLog`, `ClanActivityLogManager`, `ClanLogGUI`, `ClanMainGUI`):**
  * Neues Rangrecht **`VIEW_LOGS`** (`Aktivitäts-Log einsehen`, Standard für Leader & `Co. Owner`, nicht für `Member`, frei konfigurierbar in der Rang-Verwaltung). `/clan log` und der Log-Button im `ClanMainGUI` prüfen das Recht strikt; Admins können Logs zusätzlich via `/clanadmin log <clan>` einsehen.
  * **Vollständige Protokollierung** aller Clan-Aktionen inkl. Akteur und Alt→Neu-Werten über 9 filterbare Kategorien (`Truhe`, `Mitglieder`, `Einstellungen`, `Ränge`, `Diplomatie`, `Homes & Warps`, `Clankasse`, `Quests`, `Sonstiges`) mit thread-safem `DateTimeFormatter`: Umbenennen, Farbe, Durchgestrichen, Farbverlauf & Start-/Endfarbe, Icon, Suffix, Glow, Beitrittsart, Clan-PvP, Allianz-PvP, Inaktivitäts-Schutz, Rang-Erstellung/-Löschung/-Umbenennung/-Rechte/-Priorität, Befördern/Degradieren/Rang setzen, Einladungen, Bewerbungen, getrennte Leave- vs. Kick-Logs, Leitungs-Übertragung, Homes, Warps & Allianz-Warp-Freigabe, Allianzen, Steuern, Admin-Bank-Aktionen & Pings.
* **Separates Clan-PvP & beidseitiges Allianz-PvP (`Clan`, `DatabaseManager`, `ClanSettingsGUI`, `ClanCommand`, `PvPListener`):**
  * Neue persistente Clan-Einstellungen (`clan_pvp_enabled`, `ally_pvp_enabled`, beide standardmäßig aus), umschaltbar im neuen 54-Slot-`ClanSettingsGUI` sowie per `/clan pvp [on|off]` und `/clan allypvp [on|off]` (inkl. Clan-Broadcast & Log-Eintrag).
  * **Clan-PvP** erlaubt Friendly Fire innerhalb des eigenen Clans; **Allianz-PvP** erlaubt PvP zwischen verbündeten Clans **ausschließlich dann, wenn BEIDE verbündeten Clans Allianz-PvP aktiviert haben** (inkl. Live-Statusanzeige im `ClanAlliesGUI` & `ClanSettingsGUI`).
  * `PvPListener` deckt Nahkampf, Projektile, AreaEffectClouds, Feuerwerk sowie schädliche Splash-/Lingering-Tränke ab; Kills an verbündeten Spielern zählen nicht als Clan-Kills.
* **Tests:** JUnit-5-Suite (`CoreLogicTest`) um Dauer-Parser, Clan-/Allianz-PvP-Regeln, `VIEW_LOGS`-Rechte, Filter-Zyklus & Config-/Message-Validierung erweitert.

---

## Changelog v1.12.1

### ⏱️ ItemStacker: Vanilla-Despawn-Timer bei jedem Stack-Update aktualisieren (100 % Folia 26.2)
* **Versionierung:** Plugin auf Version `1.12.1` (`+0.0.1` Patch) angehoben.
* **Automatisches Despawn-Timer-Reset beim Zusammenfassen & Teil-Aufsammeln (`ItemStackerManager`, `ItemStackerListener`, `ItemStackerConfig`):**
  * `reset-despawn-timer-on-merge` ist in `itemstacker/config.yml` nun standardmäßig **`true`** und wird für bestehende Server-Configs einmalig über `config-version: 2` automatisch von `false` auf `true` migriert (spätere manuelle Änderungen durch Admins bleiben dauerhaft erhalten).
  * Immer wenn weitere Items in einen bestehenden Stack zusammengefasst werden (z. B. `120x` → `121x` → …), wird der Vanilla-Item-Despawn-Timer (5 Minuten / `ItemEntity.age` via `setTicksLived(1)`) über `ItemStackerManager.resetDespawnTimer(...)` mit Folia-Region-Guard (`Bukkit.isOwnedByCurrentRegion`) frisch zurückgesetzt, sodass aktiv wachsende Stacks nicht mitten im Betrieb nach 5 Minuten verschwinden.
  * Neue Option `reset-despawn-timer-on-pickup: true` (Standard: aktiv): Auch bei einer Teil-Aufnahme eines Stacks durch Spieler, Hopper oder Mobs wird der Vanilla-Despawn-Timer des verbleibenden Rest-Stacks zurückgesetzt (bei vollem Inventar/Hopper ohne Entnahme bleibt der Timer unberührt). Items mit `unlimitedLifetime` oder deaktiviertem Aging (`!willAge()`) werden sicher übersprungen.
* **Folia Active-Chunk-Tracking Fix (`ItemStackerListener.onItemSpawn`):** Chunks neu gespawnter, nicht-geblacklisteter Items werden nun bereits im `ItemSpawnEvent` zuverlässig getrackt (da `item.isValid()` während `ItemSpawnEvent` noch `false` ist), sodass auch einzeln gedroppte Items außerhalb des Vanilla-Merge-Radius sicher im nächsten Region-Sweep zusammengefasst und aktualisiert werden.
* **Tests:** JUnit-5-Suite (`CoreLogicTest`) um ItemStacker-Config-Defaults, v1→v2-Migration und `resetDespawnTimer(...)`-Guards erweitert.

---

## Changelog v1.13.0

### 👑 PlayRewards: Wöchentliche Rang-Belohnungen (`rewards/ranks.yml`, direkte LuckPerms-Gruppe ohne Hierarchie, 100 % Folia 26.2)
* **Versionierung:** Plugin auf Version `1.13.0` (`+0.1.0` Minor) angehoben.
* **Separate Rang-Konfiguration (`playrewards/rewards/ranks.yml` & `RankConfig`):**
  * Wöchentliche Rang-Belohnungen werden wie gewohnt in einer eigenen YAML-Datei (`rewards/ranks.yml`) mit `slot`, `luckperms_group`, `name`, `material`, `custom_head_texture`, `lore_preview` und `commands` gepflegt.
* **Exakte LuckPerms-Gruppenprüfung ohne Hierarchie (`LuckPermsHook`, `softdepend: [..., LuckPerms, ...]`):**
  * Prüft ausschließlich die **direkte** Gruppenzugehörigkeit (Primary Group oder direkt zugewiesene, aktive, nicht abgelaufene und kontextgültige `InheritanceNode`). Geerbte Gruppen aus der Rang-Hierarchie schalten bewusst keine anderen Rang-Belohnungen frei.
* **Automatischer wöchentlicher Reset jeden Montag um 00:00 Uhr (`Europe/Berlin`):**
  * Persistiert über `last_rank_week_start` und `claimed_rank_tiers` in `playrewards_player_data` (automatische Spalten-Migration). Funktioniert zuverlässig sowohl für online befindliche Spieler um Montag 00:00 Uhr (`GlobalRegionScheduler`) als auch beim späteren Login nach einem Wochenwechsel oder Server-Neustart.
* **GUI, Join-Reminder, Admin-Command & PlaceholderAPI:**
  * Neues `RankRewardMenu` (erreichbar über Slot 23 im `MainRewardMenu`; Streak auf Slot 21), volle Integration in „Alle Belohnungen abholen" (Slot 13, inkl. Folia-sicherer `freeSlots`-Prüfung), neuer Join-Reminder (`join_reminder.message_rank`), neuer Admin-Befehl `/playrewards resetrank <spieler>` sowie neue Placeholder `%playrewards_rank_available%` und `%playrewards_next_weekly_reset%`.
* **Tests:** JUnit-5-Suite (`CoreLogicTest`) um direkte LuckPerms-Gruppenprüfung ohne Hierarchie, Montags-00:00-Wochenstart-Berechnung und `ranks.yml`-Parsing erweitert.
