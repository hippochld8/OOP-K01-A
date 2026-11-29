package nangorblast;

import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/**
 * TEMPORARY smoke test, not the real game.
 *
 * It only proves the build setup works: Gradle found Lanterna and SLF4J,
 * compiled them in, and the game can open a screen and read a key.
 *
 * Member 1 will replace this with the real entry point (game loop, CliView).
 * If the class or package name changes, update:
 *   - build.gradle : application { mainClass = ... }
 *   - Makefile     : MAIN := ...
 */
public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws IOException {
        log.info("Nangor Blast starting");

        Screen screen = openScreen();
        screen.startScreen();
        try {
            screen.newTextGraphics().putString(2, 1, "Nangor Blast - build OK!");
            screen.newTextGraphics().putString(2, 3, "Press any key to exit.");
            screen.refresh();

            KeyStroke key = screen.readInput();   // waits for one key
            log.info("Key pressed: {}", key);
        } finally {
            screen.stopScreen();                  // always restore the terminal
        }

        log.info("Nangor Blast stopped");
    }

    /**
     * Opens a Lanterna screen.
     *
     * On Linux/macOS this uses the real terminal.
     * On Windows, cmd/PowerShell is not a terminal Lanterna can control, so
     * createScreen() throws IOException. In that case we fall back to
     * Lanterna's built-in terminal emulator, which opens its own window.
     * (Member 1 owns the Screen; this is here so the smoke test runs on Windows.)
     */
    private static Screen openScreen() throws IOException {
        try {
            return new DefaultTerminalFactory().createScreen();
        } catch (IOException e) {
            log.warn("No usable text terminal ({}), opening Lanterna emulator window", e.getMessage());
            return new DefaultTerminalFactory()
                    .setPreferTerminalEmulator(true)
                    .createScreen();
        }
    }
}
