# Nangor Blast

> Tugas Besar IF2010 Pemrograman Berorientasi Objek 2026 · Kelompok K1A · Map: Green Garden (Boss Draco)

Nangor Blast is a single-player terminal (CLI) game written in Java. The player controls
Deeper, places bombs to clear blocks, defeats every Normal Enemy and the Boss Draco, and
then reaches the exit before the 300-second timer runs out.

<!-- TODO: expand this description once the game is playable. -->

---

## Requirements

| Tool | Version | Notes |
|---|---|---|
| JDK | **21 or newer** (25 LTS recommended) | `java -version` must show 21+. Gradle 9 runs on JDK 17–25. |
| GNU Make | any | Optional. Without it, use the `gradlew` commands below. |
| Internet | first build only | Gradle downloads itself and the libraries once, then caches them. |

You do **not** need to install Gradle. The project includes the Gradle Wrapper
(`gradlew` / `gradlew.bat`), which downloads the correct Gradle version automatically.

Libraries (downloaded by Gradle):
- [Lanterna](https://github.com/mabe02/lanterna) 3.1.5: terminal screen and keyboard input
- [SLF4J](https://www.slf4j.org/) 2.0.20: logging (logs go to `nangor-blast.log`)

### Installing on Windows
```powershell
winget install EclipseAdoptium.Temurin.25.JDK   # Java 25
winget install ezwinports.make                  # make (optional)
```
Restart the terminal after installing so the new commands are found.

---

## Build and Run

### With Make
```bash
make build    # compile
make run      # compile if needed, then start the game
make clean    # delete build output
```

### Without Make
**Linux / macOS**
```bash
sh ./gradlew installDist
java -cp "build/install/nangor-blast/lib/*" nangorblast.Main
```
**Windows (PowerShell or cmd)**
```bat
gradlew.bat installDist
java -cp "build/install/nangor-blast/lib/*" nangorblast.Main
```

> On Windows the game opens in its own Lanterna window, because the Windows
> console isn't a terminal Lanterna can control directly. On Linux/macOS it runs
> inside your current terminal.

Logs are written to `nangor-blast.log` in the folder where you started the game.

---

## Project Structure

```
.
├── src/main/java/       Java source code
├── src/main/resources/  files bundled into the jar (logger config)
├── config/              map files (14x10)
├── doc/                 booklet and other documents (PDF)
├── gradle/wrapper/      Gradle Wrapper files (do not edit)
├── build.gradle         build configuration
├── settings.gradle      project name
├── Makefile             build / run / clean shortcuts
└── README.md
```

---

## Task Division

| Member | Name | NIM | Role |
|---|---|---|---|
| Member 1 | TODO | TODO | Game Core & Flow (F00, F09, CLI view) |
| Member 2 | TODO | TODO | Map, Block & GUI (F04, F07, B01) |
| Member 3 | TODO | TODO | Player, Input, Power-Up & Score (F01, F06, F08, build, README) |
| Member 4 | TODO | TODO | Bomb & Explosion (F02, F03) |
| Member 5 | TODO | TODO | Enemy & Boss (F05, Boss Draco) |

---

## Features

Status: ✅ Done · 🚧 In progress · ⬜ Not started

| Code | Feature | Status |
|---|---|---|
| F00 | Initialization (load data, validate map, restart) | ⬜ |
| F01 | Player (movement, collision, lives, invulnerability, respawn) | ⬜ |
| F02 | Bomb (Normal, Pumped, Remote) | ⬜ |
| F03 | Explosion (4-direction spread, chain reaction) | ⬜ |
| F04 | Block (Indestructible, Destructible, Reinforced) | ⬜ |
| F05 | Normal Enemy (patrol / chase) | ⬜ |
| —   | Boss Draco (2 phases, 4 attack patterns) | ⬜ |
| F06 | Power-Up (5 types) | ⬜ |
| F07 | Map (load 14x10 map from config/) | ⬜ |
| F08 | Score | ⬜ |
| F09 | Game Flow (states, game loop, timer, pause) | ⬜ |
| B01 | GUI (bonus) | ⬜ |
| —   | Build system (Gradle + Makefile) | ✅ |
