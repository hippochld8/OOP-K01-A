# Nangor Blast

> Tugas Besar IF2010 Pemrograman Berorientasi Objek 2026 · Kelompok K01-A · Map: Green Garden (Boss Draco)

Nangor Blast is a single-player Bomberman-style game written in Java. The player controls
Deeper, places bombs to clear blocks, defeats all 5 Normal Enemies and the Boss Draco, and
then reaches the exit (`X`) before the 300-second timer runs out.

The game runs in the terminal (CLI, Lanterna) by default, with an optional Swing GUI (`--gui`).

---

## Requirements

| Tool | Version | Notes |
|---|---|---|
| JDK | **21 or newer** (25 LTS recommended) | `java -version` must show 21+. |
| GNU Make | any | Optional. Without it, use the `gradlew` commands below. |
| Internet | first build only | Gradle downloads itself and the libraries once, then caches them. |

You do **not** need to install Gradle. The project includes the Gradle Wrapper
(`gradlew` / `gradlew.bat`), which downloads the correct Gradle version automatically.

Libraries (downloaded by Gradle):
- [Lanterna](https://github.com/mabe02/lanterna) 3.1.5: terminal screen and keyboard input (CLI)
- [SLF4J](https://www.slf4j.org/) 2.0.20: logging (logs go to `nangor-blast.log`)
- JUnit 5: unit tests
- Java Swing and Sound API (built into the JDK): GUI and sound effects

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
make run      # compile if needed, then start the game (CLI)
make clean    # delete build output
```

### Without Make
**Linux / macOS**
```bash
sh ./gradlew installDist
java -cp "build/install/nangor-blast/lib/*" nangorblast.Main          # CLI
java -cp "build/install/nangor-blast/lib/*" nangorblast.Main --gui    # GUI (bonus B01)
```
**Windows (PowerShell or cmd)**
```bat
gradlew.bat installDist
java -cp "build/install/nangor-blast/lib/*" nangorblast.Main
java -cp "build/install/nangor-blast/lib/*" nangorblast.Main --gui
```

To start the GUI after `make build`, use the `--gui` command above (`make run` starts the CLI).

### Run the tests
```bash
sh ./gradlew test        # Linux / macOS
gradlew.bat test         # Windows
```

> On Windows the CLI version opens in its own Lanterna window, because the Windows
> console isn't a terminal Lanterna can control directly. On Linux/macOS it runs
> inside your current terminal.

Logs are written to `nangor-blast.log` in the folder where you started the game.

---

## How to Play

**Goal:** defeat every Normal Enemy (`E`) and Boss Draco (`B`), then step on the exit (`X`).
You lose if your lives reach 0 or the timer reaches 0.

### Main menu
| Key | Action |
|---|---|
| `1` | Start Game |
| `2` | How to Play |
| `3` | Exit |

### In game (CLI and GUI)
| Key | Action |
|---|---|
| `W` `A` `S` `D` / arrow keys | Move; walking into an active bomb kicks it (Bomb Kick, B02) |
| `B` / `Space` | Place the selected bomb on your tile |
| `E` | Switch bomb type: Normal → Pumped → Remote (Remote only after picking up `r`) |
| `Q` | Detonate all your active Remote Bombs |
| `P` | Pause / resume (`Esc` also works in the GUI) |
| `R` | Restart (while paused or after game over) |
| `M` | Back to main menu (while paused or after game over) |

### Map legend
| Symbol | Meaning | Symbol | Meaning |
|---|---|---|---|
| `#` | Indestructible Block | `P` | Player |
| `D` | Destructible Block | `E` | Normal Enemy |
| `R` | Reinforced Block (only a Pumped Bomb breaks it) | `B` | Boss Draco |
| `.` | Floor | `X` | Exit |
| `*` | Explosion | `!` | Boss attack warning |

### Power-Ups
Each destroyed Destructible Block has a 30% chance to drop one random Power-Up.
One Destructible Block per map always drops a Remote Detonator.

| Symbol | Power-Up | Effect |
|---|---|---|
| `+` | Bomb Up | Bomb capacity +1 (max 3) |
| `f` | Fire Up | Blast range +1 (max 5) |
| `s` | Speed Up | Speed +50% of base (max +100%) |
| `r` | Remote Detonator | Unlocks Remote Bomb |
| `h` | Heart | Lives +1 (max 5) |

### Score
| Source | Points |
|---|---|
| Normal Enemy defeated | 100 |
| Boss Draco defeated | 500 |
| Lives left on WIN | 100 per life |
| Time left on WIN | 10 per second |
| Combo (bonus): kills less than 4 s apart | +50 × (streak − 1) |

---

## Project Structure

```
.
├── src/main/java/nangorblast/
│   ├── contract/   shared interfaces (Entity, Damageable, Command, GameView, EventBus, ...)
│   ├── core/       GameEngine, MapValidator, SimpleEventBus
│   ├── map/        MapLoader, GreenGardenMap, Grid<T>, blocks, Map Maker
│   ├── player/     Player
│   ├── bomb/       Normal / Pumped / Remote Bomb, Explosion, BombManager
│   ├── enemy/      NormalEnemy (patrol / chase)
│   ├── boss/       Draco and its 4 attack patterns
│   ├── powerup/    5 Power-Ups, RandomPowerUpSpawner
│   ├── score/      Score, ComboTracker
│   ├── view/       CliView (Lanterna), SwingView (GUI)
│   ├── audio/      RetroSoundEngine
│   └── Main.java   entry point
├── src/main/resources/  sprites, fonts, logger config
├── src/test/java/       JUnit 5 tests
├── config/              map files (14x10)
├── doc/                 booklet (PDF) and design notes
├── build.gradle, settings.gradle, gradle/wrapper/
├── Makefile
└── README.md
```

---

## Task Division

| Member | Name | NIM | Role |
|---|---|---|---|
| Member 1 | Putu Nasya Adfarizka Winarta | 18225111 | Game Core & Flow (F00, F09, CLI view) |
| Member 2 | Irghi Satya Priangga | 18224041 | Map, Block & GUI (F04, F07, B01, B02, B03) |
| Member 3 | Muhammad Faisal Ramadhan | 18225085 | Player, Input, Power-Up & Score (F01, F06, F08, build, README) |
| Member 4 | Rijal Kholis Al-Ausath | 18225047 | Bomb & Explosion (F02, F03) |
| Member 5 | Mouristio R. A. K. L. Praing | 18225119 | Enemy & Boss (F05, Boss Draco), testing |

---

## Features

| Code | Feature | Status |
|---|---|---|
| F00 | Initialization (load data, validate map, restart) | ✅ |
| F01 | Player (movement, collision, lives, invulnerability, respawn) | ✅ |
| F02 | Bomb (Normal, Pumped, Remote) | ✅ |
| F03 | Explosion (4-direction spread, limited chain reaction) | ✅ |
| F04 | Block (Indestructible, Destructible, Reinforced) | ✅ |
| F05 | Normal Enemy (patrol / chase) | ✅ |
| —   | Boss Draco (2 phases, 4 attack patterns) | ✅ |
| F06 | Power-Up (5 types) | ✅ |
| F07 | Map (load 14x10 map from config/) | ✅ |
| F08 | Score | ✅ |
| F09 | Game Flow (states, game loop, timer, pause) | ✅ |
| B01 | GUI (Swing, `--gui`) | ✅ |
| B02 | Bomb Kick | ✅ |
| B03 | Map Maker (GUI) | ✅ |
| B05 | Design Patterns (see `doc/DESIGN_PATTERNS_B05.md`) | ✅ |
| —   | Extra: retro sound effects, combo score bonus | ✅ |
