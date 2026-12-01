package nangorblast.view;

import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.TextColor;
import com.googlecode.lanterna.graphics.TextGraphics;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.screen.TerminalScreen;
import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import com.googlecode.lanterna.terminal.Terminal;
import nangorblast.contract.GameSnapshot;
import nangorblast.contract.GameState;
import nangorblast.contract.GameView;
import nangorblast.contract.Position;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Set;

public class CliView implements GameView {
    private static final Logger logger = LoggerFactory.getLogger(CliView.class);

    private Screen screen;
    private boolean showingHowToPlay = false;

    @Override
    public void init() {
        try {
            this.screen = openScreen();
            this.screen.startScreen();
            this.screen.setCursorPosition(null);
            logger.info("Lanterna Screen berhasil diinisialisasi.");
        } catch (IOException e) {
            logger.error("Gagal menginisialisasi Lanterna Screen", e);
            throw new IllegalStateException("Tidak dapat memulai tampilan terminal Lanterna", e);
        }
    }

    private Screen openScreen() throws IOException {
        TerminalSize size = new TerminalSize(84, 26);
        try {
            return new DefaultTerminalFactory()
                .setInitialTerminalSize(size)
                .createScreen();
        } catch (IOException e) {
            logger.warn("Terminal teks tidak tersedia ({}), membuka emulator Lanterna.", e.getMessage());
            return new DefaultTerminalFactory()
                .setInitialTerminalSize(size)
                .setPreferTerminalEmulator(true)
                .createScreen();
        }
    }
    public void setShowingHowToPlay(boolean showingHowToPlay) {
        this.showingHowToPlay = showingHowToPlay;
    }

    public boolean isShowingHowToPlay() {
        return showingHowToPlay;
    }

    /**
     * Membaca input keyboard secara non-blocking.
     * Hanya dipanggil oleh thread input milik Member 1.
     */
    public KeyStroke pollInput() {
        if (screen == null) {
            return null;
        }
        try {
            return screen.pollInput();
        } catch (IOException e) {
            logger.warn("Gagal membaca input keyboard dari Lanterna", e);
            return null;
        }
    }

    @Override
    public void render(GameSnapshot snapshot) {
        if (screen == null || snapshot == null) {
            return;
        }

        try {
            screen.doResizeIfNecessary();
            screen.clear();
            TextGraphics tg = screen.newTextGraphics();

            GameState state = snapshot.state();
            switch (state) {
                case MENU -> {
                    if (showingHowToPlay) {
                        renderHowToPlay(tg);
                    } else {
                        renderMenu(tg, snapshot.statusMessages());
                    }
                }
                case PLAYING -> renderPlaying(tg, snapshot);
                case PAUSED -> renderPaused(tg, snapshot);
                case WIN -> renderGameOver(tg, snapshot, true);
                case LOSE -> renderGameOver(tg, snapshot, false);
            }

            screen.refresh();
        } catch (IOException e) {
            logger.error("Gagal melakukan render frame di Lanterna", e);
        }
    }

    private void renderMenu(TextGraphics tg, List<String> messages) {
        tg.setForegroundColor(TextColor.ANSI.GREEN_BRIGHT);
        tg.putString(4, 2, "==============================================");
        tg.putString(4, 3, "       NANGOR BLAST - GREEN GARDEN (CLI)      ");
        tg.putString(4, 4, "==============================================");

        tg.setForegroundColor(TextColor.ANSI.WHITE);
        tg.putString(6, 7, "[1] Start Game");
        tg.putString(6, 8, "[2] How to Play");
        tg.putString(6, 9, "[3] Exit");

        tg.setForegroundColor(TextColor.ANSI.YELLOW);
        tg.putString(4, 12, "Tekan angka 1, 2, atau 3 pada keyboard.");

        renderMessages(tg, messages, 14);
    }

    private void renderHowToPlay(TextGraphics tg) {
        tg.setForegroundColor(TextColor.ANSI.CYAN_BRIGHT);
        tg.putString(4, 2, "=== HOW TO PLAY - NANGOR BLAST ===");

        tg.setForegroundColor(TextColor.ANSI.WHITE);
        tg.putString(4, 4, "Tujuan:");
        tg.putString(6, 5, "- Kalahkan 5 Normal Enemy (E) dan Boss Draco (B).");
        tg.putString(6, 6, "- Capai pintu keluar (X) sebelum waktu 300 detik habis.");
        tg.putString(6, 7, "- Reinforced Block (R) hanya hancur dengan Pumped Bomb.");

        tg.putString(4, 9, "Kontrol Permainan:");
        tg.putString(6, 10, "W / A / S / D  : Bergerak Atas / Kiri / Bawah / Kanan");
        tg.putString(6, 11, "B / Spasi      : Pasang Bomb");
        tg.putString(6, 12, "E              : Ganti tipe Bomb (Normal / Pumped / Remote)");
        tg.putString(6, 13, "Q              : Ledakkan Remote Bomb (setelah dapat item 'r')");
        tg.putString(6, 14, "P              : Pause permainan");

        tg.setForegroundColor(TextColor.ANSI.YELLOW);
        tg.putString(4, 17, "Tekan [B] atau [ESC] untuk kembali ke Menu Utama.");
    }

    private void renderPlaying(TextGraphics tg, GameSnapshot snapshot) {
        // Header & HUD (F09.3 & F02.3)
        tg.setForegroundColor(TextColor.ANSI.GREEN_BRIGHT);
        tg.putString(2, 1, "NANGOR BLAST - GREEN GARDEN");

        tg.setForegroundColor(TextColor.ANSI.WHITE);
        String hudLine1 = String.format(
            "Nyawa: %d  |  Skor: %d  |  Waktu: %ds",
            snapshot.lives(),
            snapshot.score(),
            snapshot.remainingSeconds()
        );
        tg.putString(2, 2, hudLine1);

        String bombInfo = snapshot.selectedBombType() != null
            ? snapshot.selectedBombType().name()
            : "NORMAL";
        String remoteStatus = snapshot.remoteUnlocked() ? "AKTIF" : "TERKUNCI";
        String bossStatus = snapshot.bossHealth() > 0
            ? snapshot.bossHealth() + (snapshot.bossVulnerable() ? " (RENTAN!)" : " (KEBAL)")
            : "KALAH";
        String hudLine2 = String.format(
            "Bomb: %s  |  Remote: %s  |  Boss Draco: %s",
            bombInfo,
            remoteStatus,
            bossStatus
        );
        tg.putString(2, 3, hudLine2);

        // Render Grid Peta 14x10
        int startX = 2;
        int startY = 5;
        char[][] grid = snapshot.grid();
        Set<Position> warnings = snapshot.warningTiles();

        for (int y = 0; y < snapshot.height(); y++) {
            for (int x = 0; x < snapshot.width(); x++) {
                char symbol = grid[y][x];
                if (warnings != null && warnings.contains(new Position(x, y))
                    && symbol != '#' && symbol != 'B' && symbol != 'P') {
                    symbol = '!';
                }
                tg.setForegroundColor(colorForSymbol(symbol));
                tg.putString(startX + (x * 2), startY + y, String.valueOf(symbol));
            }
        }

        // Legenda ringkas di sisi kanan peta
        int legendX = startX + (snapshot.width() * 2) + 4;
        tg.setForegroundColor(TextColor.ANSI.CYAN_BRIGHT);
        tg.putString(legendX, 5, "LEGENDA:");
        tg.setForegroundColor(TextColor.ANSI.WHITE);
        tg.putString(legendX, 6,  "P : Player       X : Exit");
        tg.putString(legendX, 7,  "E : Enemy        B : Boss Draco");
        tg.putString(legendX, 8,  "# : Tembok       D : Blok Hancur");
        tg.putString(legendX, 9,  "R : Batu Kuno (butuh Pumped Bomb)");
        tg.putString(legendX, 10, "* : Ledakan      ! : Area Serang Boss");
        tg.putString(legendX, 11, "+/f/s/r/h : Power-Up");
        tg.putString(legendX, 13, "[P] Pause");

        renderMessages(tg, snapshot.statusMessages(), startY + snapshot.height() + 1);
    }

    private void renderPaused(TextGraphics tg, GameSnapshot snapshot) {
        tg.setForegroundColor(TextColor.ANSI.YELLOW_BRIGHT);
        tg.putString(6, 4, "===============================");
        tg.putString(6, 5, "       PERMAINAN DIJEDA        ");
        tg.putString(6, 6, "===============================");

        tg.setForegroundColor(TextColor.ANSI.WHITE);
        tg.putString(6, 8, String.format("Skor saat ini: %d | Sisa waktu: %ds",
            snapshot.score(), snapshot.remainingSeconds()));
        tg.putString(6, 10, "[P] Lanjutkan Permainan (Resume)");
        tg.putString(6, 11, "[R] Ulangi Permainan (Restart)");
        tg.putString(6, 12, "[M] Kembali ke Menu Utama");
    }

    private void renderGameOver(TextGraphics tg, GameSnapshot snapshot, boolean isWin) {
        if (isWin) {
            tg.setForegroundColor(TextColor.ANSI.GREEN_BRIGHT);
            tg.putString(6, 4, "=====================================");
            tg.putString(6, 5, "   SELAMAT! MISI GREEN GARDEN WIN!   ");
            tg.putString(6, 6, "=====================================");
        } else {
            tg.setForegroundColor(TextColor.ANSI.RED_BRIGHT);
            tg.putString(6, 4, "=====================================");
            tg.putString(6, 5, "        GAME OVER - KAMU KALAH       ");
            tg.putString(6, 6, "=====================================");
        }

        tg.setForegroundColor(TextColor.ANSI.WHITE);
        tg.putString(6, 8, "Skor Akhir : " + snapshot.score());
        tg.putString(6, 9, "Sisa Nyawa : " + snapshot.lives());
        tg.putString(6, 10, "Sisa Waktu : " + snapshot.remainingSeconds() + " detik");

        tg.setForegroundColor(TextColor.ANSI.YELLOW);
        tg.putString(6, 12, "[R] Main Lagi (Restart)");
        tg.putString(6, 13, "[M] Menu Utama");
        tg.putString(6, 14, "[ESC] Keluar");
    }

    private void renderMessages(TextGraphics tg, List<String> messages, int startRow) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        tg.setForegroundColor(TextColor.ANSI.YELLOW_BRIGHT);
        int row = startRow;
        for (String msg : messages) {
            tg.putString(2, row++, "> " + msg);
        }
    }

    private TextColor colorForSymbol(char symbol) {
        return switch (symbol) {
            case 'P' -> TextColor.ANSI.GREEN_BRIGHT;
            case 'E' -> TextColor.ANSI.RED;
            case 'B' -> TextColor.ANSI.MAGENTA_BRIGHT;
            case 'X' -> TextColor.ANSI.GREEN;
            case 'D' -> TextColor.ANSI.YELLOW;
            case 'R' -> TextColor.ANSI.CYAN_BRIGHT;
            case '*' -> TextColor.ANSI.YELLOW_BRIGHT;
            case '!' -> TextColor.ANSI.RED_BRIGHT;
            case '+', 'f', 's', 'r', 'h' -> TextColor.ANSI.CYAN;
            default -> TextColor.ANSI.WHITE;
        };
    }

    @Override
    public void close() {
        if (screen != null) {
            try {
                screen.stopScreen();
                logger.info("Lanterna Screen ditutup dengan aman.");
            } catch (IOException e) {
                logger.warn("Error saat menutup Lanterna Screen", e);
            }
        }
    }
}
