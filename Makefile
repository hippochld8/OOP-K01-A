# Makefile
# ---------------------------------------------------------------------------
# Short commands for the long ones. Required by the spec (Milestone 1, 3d):
# rules to automate compile/build, run, and clean.
#
# How make reads a rule:
#
#   target: prerequisites
#   <TAB>command
#
# "make run" means: first make sure 'build' is done (the prerequisite),
# then run the command under 'run'.
#
# !! The indented command lines MUST start with a real TAB character,
# !! not spaces. If you get "missing separator", that's why.
#
# Make does NOT replace Gradle. Make is the remote control, Gradle is the TV.
# All the real work (downloading libraries, compiling) is still done by Gradle.
# ---------------------------------------------------------------------------

# --- Variables -------------------------------------------------------------
# Windows sets the environment variable OS=Windows_NT in every shell.
# We use it to choose the right wrapper script:
#   Windows     -> gradlew.bat
#   Linux/macOS -> sh ./gradlew
#
# Why "sh ./gradlew" and not just "./gradlew"?
# Linux/macOS only run a file directly if it's marked "executable".
# Uploading through the GitHub website loses that mark, and even an admin
# (root) can't run an unmarked file. "sh" is the program that runs here;
# it only READS gradlew, which needs no mark. So it works either way.
ifeq ($(OS),Windows_NT)
    GRADLEW := gradlew.bat
else
    GRADLEW := sh ./gradlew
endif

APP  := nangor-blast
MAIN := nangorblast.Main

# Every jar that installDist copied (our game + Lanterna + SLF4J).
# "lib/*" is Java's own classpath wildcard, so it works the same on
# Windows and Linux. The quotes stop the shell from expanding * itself.
CP   := build/install/$(APP)/lib/*

# .PHONY = "these targets are command names, not files".
# Without it, a file named 'build' in the folder would make
# 'make build' think there's nothing to do.
.PHONY: all build run clean help

# The first target is the default one, so plain 'make' runs 'make build'.
all: build

## build : compile the code and collect all jars into build/install/
build:
	$(GRADLEW) installDist

## run   : build (if needed), then start the game
# We start the game with plain 'java', NOT 'gradlew run'. Under
# 'gradlew run', Gradle sits between you and the game and prints its own
# progress text, which garbles Lanterna's screen.
run: build
	java -cp "$(CP)" $(MAIN)

## clean : delete everything Gradle generated (the build/ folder)
clean:
	$(GRADLEW) clean

## help  : list the commands
help:
	@echo "make build  - compile the game"
	@echo "make run    - compile (if needed) and run the game"
	@echo "make clean  - delete build output"
