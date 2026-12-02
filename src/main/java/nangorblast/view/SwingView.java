package nangorblast.view;

import nangorblast.contract.BombType;
import nangorblast.contract.Direction;
import nangorblast.contract.Game;
import nangorblast.contract.GameSnapshot;
import nangorblast.contract.GameState;
import nangorblast.contract.GameView;
import nangorblast.contract.Position;
import nangorblast.core.GameEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * B01 GUI: Implementasi GameView berbasis Java Swing dengan tema Pixel Art penuh
 * (pixel font, pixel-bevel UI, dan animasi multi-frame untuk seluruh entitas bergerak).
 * Thread game-loop hanya mengirim GameSnapshot immutable melalui AtomicReference;
 * seluruh rendering berlangsung aman di Swing EDT.
 */
public class SwingView implements GameView {
    private static final Logger logger = LoggerFactory.getLogger(SwingView.class);

    // Dimensi berbasis grid 4px
    private static final int TILE_SIZE = 48;
    private static final int GRID_COLS = 14;
    private static final int GRID_ROWS = 10;
    private static final int ARENA_W = GRID_COLS * TILE_SIZE; // 672
    private static final int ARENA_H = GRID_ROWS * TILE_SIZE; // 480
    private static final int SIDEBAR_W = 296;
    private static final int PAD = 24;
    private static final int GAP = 20;
    private static final int STATUS_H = 44;
    private static final int WINDOW_W = PAD + ARENA_W + GAP + SIDEBAR_W + PAD; // 1036
    private static final int WINDOW_H = PAD + ARENA_H + 16 + STATUS_H + PAD;   // 588

    // Green Garden slate-moss neutral ramp + single moss accent (unslop palette)
    private static final Color BG_CANVAS = new Color(0x13, 0x17, 0x15);
    private static final Color BG_PANEL = new Color(0x1B, 0x21, 0x1D);
    private static final Color BG_CARD = new Color(0x23, 0x2A, 0x25);
    private static final Color BG_CARD_HOVER = new Color(0x2C, 0x35, 0x2F);
    private static final Color BG_KEYCAP = new Color(0x2B, 0x33, 0x2E);

    private static final Color PIXEL_OUTLINE = new Color(0x0B, 0x0E, 0x0C);
    private static final Color PIXEL_HILITE = new Color(0x3B, 0x47, 0x3F);
    private static final Color PIXEL_SHADOW = new Color(0x10, 0x14, 0x12);
    private static final Color PIXEL_BORDER_ACCENT = new Color(0x5E, 0x7A, 0x45);

    private static final Color TEXT_PRIMARY = new Color(0xEC, 0xEF, 0xE9);
    private static final Color TEXT_SECONDARY = new Color(0xA4, 0xAE, 0xA7);
    private static final Color TEXT_MUTED = new Color(0x6E, 0x7A, 0x72);

    private static final Color ACCENT = new Color(0x95, 0xBD, 0x62);
    private static final Color ACCENT_HILITE = new Color(0xBA, 0xDC, 0x8B);
    private static final Color ACCENT_SHADOW = new Color(0x61, 0x82, 0x3A);
    private static final Color ACCENT_HOVER = new Color(0xA6, 0xCC, 0x74);
    private static final Color ACCENT_INK = new Color(0x13, 0x17, 0x15);

    private static final Color SEMANTIC_DANGER = new Color(0xD6, 0x5A, 0x52);
    private static final Color SEMANTIC_DANGER_HI = new Color(0xED, 0x86, 0x7E);
    private static final Color SEMANTIC_WARN = new Color(0xE0, 0xB4, 0x4C);
    private static final Color SEMANTIC_VULN = new Color(0x6C, 0xC8, 0xBC);
    private static final Color SEMANTIC_VULN_HI = new Color(0x9E, 0xE5, 0xDC);

    private final GameEngine engine;
    private final AtomicBoolean running;
    private final SpriteAtlas atlas;
    private final AtomicReference<GameSnapshot> latestSnapshot = new AtomicReference<>();
    private final AtomicBoolean showingHowToPlay = new AtomicBoolean(false);

    // Pixel Fonts
    private final Font fontDisplay;
    private final Font fontTitle;
    private final Font fontBody;
    private final Font fontBodyBold;
    private final Font fontSmall;
    private final Font fontTiny;
    private final Font fontStatLg;
    private final Font fontKeycap;

    // State animasi lokal (hanya visual di SwingView, tidak mengubah kontrak GameSnapshot)
    private volatile Direction playerFacing = Direction.DOWN;
    private volatile Position lastPlayerPos = null;
    private volatile long walkUntilMillis = 0L;
    private volatile int walkStepToggle = 0;
    private volatile int animTick = 0;

    private JFrame frame;
    private CanvasPanel canvas;
    private Timer animTimer;

    public SwingView(GameEngine engine, AtomicBoolean running) {
        this.engine = engine;
        this.running = running;
        this.atlas = new SpriteAtlas();

        this.fontDisplay = atlas.pixelDisplayFont(20f);
        this.fontTitle = atlas.pixelBoldFont(15f);
        this.fontBody = atlas.pixelBodyFont(12f);
        this.fontBodyBold = atlas.pixelBoldFont(12f);
        this.fontSmall = atlas.pixelBodyFont(10.5f);
        this.fontTiny = atlas.pixelBodyFont(9.5f);
        this.fontStatLg = atlas.pixelBoldFont(18f);
        this.fontKeycap = atlas.pixelBoldFont(10f);
    }

    @Override
    public void init() {
        try {
            SwingUtilities.invokeAndWait(this::createWindowOnEdt);
            logger.info("SwingView (Pixel UI) berhasil diinisialisasi.");
        } catch (Exception e) {
            logger.error("Gagal menginisialisasi jendela SwingView", e);
            throw new IllegalStateException("Tidak dapat memulai tampilan GUI Swing", e);
        }
    }

    private void createWindowOnEdt() {
        frame = new JFrame("Nangor Blast — Green Garden");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setResizable(false);
        frame.setBackground(BG_CANVAS);

        canvas = new CanvasPanel();
        canvas.setPreferredSize(new Dimension(WINDOW_W, WINDOW_H));
        canvas.setFocusable(true);
        canvas.setFocusTraversalKeysEnabled(false);

        canvas.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKeyPress(e.getKeyCode());
            }
        });

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                running.set(false);
            }
        });

        // Timer ringan di EDT agar animasi idle/diorama tetap mulus di semua layar
        animTimer = new Timer(50, e -> {
            animTick++;
            if (canvas != null) {
                canvas.repaint();
            }
        });
        animTimer.start();

        frame.setContentPane(canvas);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        canvas.requestFocusInWindow();
    }

    @Override
    public void render(GameSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        updatePlayerAnimationState(snapshot);
        latestSnapshot.set(snapshot);
        if (canvas != null) {
            SwingUtilities.invokeLater(canvas::repaint);
        }
    }

    private void updatePlayerAnimationState(GameSnapshot snapshot) {
        if (snapshot.state() != GameState.PLAYING || snapshot.grid() == null) {
            if (snapshot.state() == GameState.MENU) {
                lastPlayerPos = null;
                playerFacing = Direction.DOWN;
            }
            return;
        }
        Position found = findPlayerInGrid(snapshot.grid(), snapshot.width(), snapshot.height());
        if (found == null) {
            return;
        }
        Position prev = lastPlayerPos;
        if (prev != null && !prev.equals(found)) {
            int dx = found.x() - prev.x();
            int dy = found.y() - prev.y();
            if (Math.abs(dx) >= Math.abs(dy)) {
                playerFacing = dx > 0 ? Direction.RIGHT : Direction.LEFT;
            } else {
                playerFacing = dy > 0 ? Direction.DOWN : Direction.UP;
            }
            walkStepToggle = 1 - walkStepToggle;
            walkUntilMillis = System.currentTimeMillis() + 240L;
        }
        lastPlayerPos = found;
    }

    private Position findPlayerInGrid(char[][] grid, int width, int height) {
        int rows = Math.min(height, grid.length);
        for (int y = 0; y < rows; y++) {
            int cols = Math.min(width, grid[y].length);
            for (int x = 0; x < cols; x++) {
                if (grid[y][x] == 'P') {
                    return new Position(x, y);
                }
            }
        }
        return null;
    }

    @Override
    public void close() {
        SwingUtilities.invokeLater(() -> {
            if (animTimer != null) {
                animTimer.stop();
            }
            if (frame != null) {
                frame.setVisible(false);
                frame.dispose();
            }
        });
        logger.info("Jendela SwingView ditutup.");
    }

    private void handleKeyPress(int keyCode) {
        GameState state = engine.getState();
        switch (state) {
            case MENU -> handleMenuKey(keyCode);
            case PLAYING -> handlePlayingKey(keyCode);
            case PAUSED -> handlePausedKey(keyCode);
            case WIN, LOSE -> handleGameOverKey(keyCode);
        }
    }

    private void handleMenuKey(int keyCode) {
        if (showingHowToPlay.get()) {
            if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_B) {
                showingHowToPlay.set(false);
                if (canvas != null) {
                    canvas.repaint();
                }
            }
            return;
        }
        switch (keyCode) {
            case KeyEvent.VK_1, KeyEvent.VK_ENTER -> engine.startGame();
            case KeyEvent.VK_2 -> {
                showingHowToPlay.set(true);
                engine.setStatusMessage("");
                if (canvas != null) {
                    canvas.repaint();
                }
            }
            case KeyEvent.VK_3, KeyEvent.VK_ESCAPE -> running.set(false);
            default -> engine.setStatusMessage("Tekan 1 mulai, 2 panduan, atau 3 keluar");
        }
    }

    private void handlePlayingKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_W, KeyEvent.VK_UP -> {
                playerFacing = Direction.UP;
                engine.enqueueCommand(g -> g.movePlayer(Direction.UP));
            }
            case KeyEvent.VK_S, KeyEvent.VK_DOWN -> {
                playerFacing = Direction.DOWN;
                engine.enqueueCommand(g -> g.movePlayer(Direction.DOWN));
            }
            case KeyEvent.VK_A, KeyEvent.VK_LEFT -> {
                playerFacing = Direction.LEFT;
                engine.enqueueCommand(g -> g.movePlayer(Direction.LEFT));
            }
            case KeyEvent.VK_D, KeyEvent.VK_RIGHT -> {
                playerFacing = Direction.RIGHT;
                engine.enqueueCommand(g -> g.movePlayer(Direction.RIGHT));
            }
            case KeyEvent.VK_B, KeyEvent.VK_SPACE -> engine.enqueueCommand(Game::placeBomb);
            case KeyEvent.VK_E -> engine.cycleBombType();
            case KeyEvent.VK_Q -> engine.enqueueCommand(Game::detonateRemoteBombs);
            case KeyEvent.VK_P, KeyEvent.VK_ESCAPE -> engine.enqueueCommand(Game::togglePause);
            default -> { /* abaikan tombol lain */ }
        }
    }

    private void handlePausedKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_P, KeyEvent.VK_ESCAPE -> engine.enqueueCommand(Game::togglePause);
            case KeyEvent.VK_R -> engine.enqueueCommand(Game::restart);
            case KeyEvent.VK_M -> engine.returnToMenu();
            default -> { /* abaikan tombol lain */ }
        }
    }

    private void handleGameOverKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_R, KeyEvent.VK_ENTER -> engine.enqueueCommand(Game::restart);
            case KeyEvent.VK_M -> engine.returnToMenu();
            case KeyEvent.VK_ESCAPE -> running.set(false);
            default -> { /* abaikan tombol lain */ }
        }
    }

    private record UiButton(Rectangle bounds, String label, String keycap, boolean primary, Runnable action) {}

    private final class CanvasPanel extends JPanel {
        private final List<UiButton> activeButtons = new ArrayList<>();
        private int hoverIndex = -1;
        private int pressedIndex = -1;

        CanvasPanel() {
            setDoubleBuffered(true);
            MouseAdapter mouseHandler = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int idx = findButtonAt(e.getX(), e.getY());
                    if (idx != hoverIndex) {
                        hoverIndex = idx;
                        repaint();
                    }
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    pressedIndex = findButtonAt(e.getX(), e.getY());
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    int idx = findButtonAt(e.getX(), e.getY());
                    int wasPressed = pressedIndex;
                    pressedIndex = -1;
                    if (idx >= 0 && idx == wasPressed && idx < activeButtons.size()) {
                        activeButtons.get(idx).action().run();
                    }
                    repaint();
                    requestFocusInWindow();
                }
            };
            addMouseListener(mouseHandler);
            addMouseMotionListener(mouseHandler);
        }

        private int findButtonAt(int mx, int my) {
            for (int i = 0; i < activeButtons.size(); i++) {
                if (activeButtons.get(i).bounds().contains(mx, my)) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                // Mode pixel tajam untuk seluruh UI & sprite
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

                g2.setColor(BG_CANVAS);
                g2.fillRect(0, 0, getWidth(), getHeight());

                // Latar tekstur titik pixel halus (quiet world texture)
                drawSubtlePixelGridBackdrop(g2);

                activeButtons.clear();
                GameSnapshot snapshot = latestSnapshot.get();
                if (snapshot == null) {
                    drawLoadingState(g2);
                    return;
                }

                switch (snapshot.state()) {
                    case MENU -> {
                        if (showingHowToPlay.get()) {
                            drawHowToPlayScreen(g2);
                        } else {
                            drawMenuScreen(g2, snapshot);
                        }
                    }
                    case PLAYING -> drawPlayingScreen(g2, snapshot);
                    case PAUSED -> {
                        drawPlayingScreen(g2, snapshot);
                        drawPausedOverlay(g2, snapshot);
                    }
                    case WIN -> {
                        drawPlayingScreen(g2, snapshot);
                        drawEndOverlay(g2, snapshot, true);
                    }
                    case LOSE -> {
                        drawPlayingScreen(g2, snapshot);
                        drawEndOverlay(g2, snapshot, false);
                    }
                }
            } finally {
                g2.dispose();
            }
        }

        private void drawSubtlePixelGridBackdrop(Graphics2D g2) {
            g2.setColor(new Color(0x18, 0x1D, 0x1A));
            for (int y = 8; y < getHeight(); y += 16) {
                for (int x = 8; x < getWidth(); x += 16) {
                    g2.fillRect(x, y, 2, 2);
                }
            }
        }

        private void drawLoadingState(Graphics2D g2) {
            g2.setFont(fontBody);
            g2.setColor(TEXT_SECONDARY);
            drawCenteredString(g2, "Menyiapkan Green Garden...", 0, 0, getWidth(), getHeight());
        }

        // ==================== MENU SCREEN ====================

        private void drawMenuScreen(Graphics2D g2, GameSnapshot snapshot) {
            int leftX = 48;
            int leftW = 412;
            int rightX = leftX + leftW + 36;
            int rightY = 44;
            int rightW = getWidth() - rightX - 48;
            int rightH = getHeight() - 88;

            // Quiet eyebrow
            g2.setFont(fontSmall);
            g2.setColor(ACCENT);
            g2.drawString("Green Garden  /  Sector A", leftX, 108);

            // Pixel display headline
            g2.setFont(fontDisplay);
            g2.setColor(PIXEL_OUTLINE);
            g2.drawString("NANGOR BLAST", leftX + 3, 149);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("NANGOR BLAST", leftX, 146);

            // Plain description
            g2.setFont(fontSmall);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString("Kendalikan Deeper di reruntuhan batu kuno.", leftX, 184);
            g2.drawString("Kalahkan 5 anomali dan Boss Draco, lalu", leftX, 206);
            g2.drawString("capai pintu keluar sebelum waktu habis.", leftX, 228);

            // Pixel buttons
            int btnY = 268;
            int btnW = 304;
            int btnH = 44;
            addAndDrawPixelButton(g2, new Rectangle(leftX, btnY, btnW, btnH),
                "Mulai permainan", "1", true, engine::startGame);
            addAndDrawPixelButton(g2, new Rectangle(leftX, btnY + 56, btnW, btnH),
                "Cara bermain", "2", false, () -> {
                    showingHowToPlay.set(true);
                    engine.setStatusMessage("");
                    repaint();
                });
            addAndDrawPixelButton(g2, new Rectangle(leftX, btnY + 112, btnW, btnH),
                "Keluar", "3", false, () -> running.set(false));

            // Status / error message
            if (snapshot.statusMessages() != null && !snapshot.statusMessages().isEmpty()) {
                drawPixelBox(g2, leftX, btnY + 172, leftW - 24, 36, BG_CARD, PIXEL_OUTLINE, SEMANTIC_WARN, PIXEL_SHADOW);
                g2.setFont(fontTiny);
                g2.setColor(SEMANTIC_WARN);
                g2.drawString(snapshot.statusMessages().get(0), leftX + 12, btnY + 194);
            }

            // Right side: Live Animated Green Garden Pixel Diorama
            drawPixelBox(g2, rightX, rightY, rightW, rightH, BG_PANEL, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);

            int previewCols = 7;
            int previewRows = 5;
            int pTile = 52;
            int gridW = previewCols * pTile;
            int gridH = previewRows * pTile;
            int gx = rightX + (rightW - gridW) / 2;
            int gy = rightY + 32;

            // Inner pixel inset frame around diorama
            drawPixelBox(g2, gx - 4, gy - 4, gridW + 8, gridH + 8, PIXEL_OUTLINE, PIXEL_OUTLINE, PIXEL_SHADOW, PIXEL_HILITE);

            char[][] diorama = {
                {'#', '#', '#', '#', '#', '#', '#'},
                {'#', 'P', '.', 'o', 'D', '.', 'X'},
                {'#', '.', '#', '.', 'R', '.', '#'},
                {'#', '.', 'E', '.', 'O', 'B', '#'},
                {'#', '#', '#', '#', '#', '#', '#'}
            };

            BufferedImage floorImg = atlas.get("floor");
            for (int r = 0; r < previewRows; r++) {
                for (int c = 0; c < previewCols; c++) {
                    int tx = gx + c * pTile;
                    int ty = gy + r * pTile;
                    if (floorImg != null) {
                        g2.drawImage(floorImg, tx, ty, pTile, pTile, null);
                    }
                    char ch = diorama[r][c];
                    if (ch != '.') {
                        BufferedImage sp = (ch == 'P')
                            ? atlas.playerFrame(Direction.DOWN, false, (animTick / 8) % 2)
                            : atlas.forTileSymbol(ch, false, animTick);
                        if (sp != null) {
                            g2.drawImage(sp, tx, ty, pTile, pTile, null);
                        }
                    }
                }
            }

            // Animated sprite legend strip inside diorama panel
            int legendY = gy + gridH + 28;
            drawSpriteCaption(g2, gx, legendY,
                atlas.playerFrame(Direction.DOWN, false, (animTick / 8) % 2), "Deeper");
            drawSpriteCaption(g2, gx + 128, legendY,
                atlas.forTileSymbol('B', false, animTick), "Draco");
            drawSpriteCaption(g2, gx + 248, legendY,
                atlas.get("reinforced"), "Batu R");

            drawSpriteCaption(g2, gx, legendY + 48,
                atlas.forTileSymbol('o', false, animTick), "Normal");
            drawSpriteCaption(g2, gx + 128, legendY + 48,
                atlas.forTileSymbol('O', false, animTick), "Pumped");
            drawSpriteCaption(g2, gx + 248, legendY + 48,
                atlas.forTileSymbol('@', false, animTick), "Remote");
        }

        private void drawSpriteCaption(Graphics2D g2, int x, int y, BufferedImage img, String label) {
            drawPixelBox(g2, x, y, 36, 36, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            if (img != null) {
                g2.drawImage(img, x + 2, y + 2, 32, 32, null);
            }
            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(label, x + 44, y + 22);
        }

        // ==================== HOW TO PLAY (PIXEL RULES) ====================

        private void drawHowToPlayScreen(Graphics2D g2) {
            int cardX = 56;
            int cardY = 36;
            int cardW = getWidth() - 112;
            int cardH = getHeight() - 72;
            drawPixelBox(g2, cardX, cardY, cardW, cardH, BG_PANEL, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);

            int padX = cardX + 28;
            int y = cardY + 40;

            g2.setFont(fontDisplay);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("CARA BERMAIN", padX, y);

            g2.setFont(fontTiny);
            g2.setColor(ACCENT);
            g2.drawString("Green Garden  /  14x10  /  300 detik", padX, y + 20);

            // Pixel divider line
            g2.setColor(PIXEL_OUTLINE);
            g2.fillRect(padX, y + 32, cardW - 56, 2);
            g2.setColor(PIXEL_HILITE);
            g2.fillRect(padX, y + 34, cardW - 56, 2);

            // Two pixel-boxed sections: Controls (left) & Rules (right)
            int colY = y + 48;
            int col1W = 360;
            int col2X = padX + col1W + 20;
            int col2W = (cardW - 56) - col1W - 20;
            int colH = 224;

            // Left box: Controls
            drawPixelBox(g2, padX, colY, col1W, colH, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontBodyBold);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("Kontrol", padX + 16, colY + 26);

            int rowY = colY + 54;
            drawControlRow(g2, padX + 16, rowY, "WASD", "Bergerak 4 arah");
            drawControlRow(g2, padX + 16, rowY + 34, "B / SPC", "Pasang bom");
            drawControlRow(g2, padX + 16, rowY + 68, "E", "Ganti jenis bom");
            drawControlRow(g2, padX + 16, rowY + 102, "Q", "Detonate Remote");
            drawControlRow(g2, padX + 16, rowY + 136, "P", "Jeda permainan");

            // Right box: Rules
            drawPixelBox(g2, col2X, colY, col2W, colH, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontBodyBold);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("Aturan Green Garden", col2X + 16, colY + 26);

            String[] rules = {
                "Kalahkan 5 Normal Enemy & Boss Draco,",
                "lalu masuk ke pintu keluar (Exit).",
                "Blok D hancur oleh semua bom (30% item).",
                "Batu kuno R hanya hancur oleh Pumped Bomb.",
                "Draco hanya bisa dilukai saat rentan."
            };
            g2.setFont(fontTiny);
            int ry = colY + 54;
            for (int i = 0; i < rules.length; i++) {
                // Pixel bullet square
                if (i != 1) {
                    g2.setColor(ACCENT);
                    g2.fillRect(col2X + 16, ry - 7, 6, 6);
                }
                g2.setColor(TEXT_SECONDARY);
                g2.drawString(rules[i], col2X + 30, ry);
                ry += (i == 0 ? 22 : 34);
            }

            // Bottom Power-Up strip inside pixel box
            int puY = colY + colH + 16;
            drawPixelBox(g2, padX, puY, cardW - 56, 72, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Power-Up", padX + 16, puY + 20);

            int bob = ((animTick / 6) % 2 == 0) ? 0 : -2;
            drawPowerUpMini(g2, padX + 16, puY + 28 + bob, "powerup_bomb", "Bomb Up");
            drawPowerUpMini(g2, padX + 180, puY + 28 + bob, "powerup_fire", "Fire Up");
            drawPowerUpMini(g2, padX + 344, puY + 28 + bob, "powerup_speed", "Speed Up");
            drawPowerUpMini(g2, padX + 516, puY + 28 + bob, "powerup_remote", "Remote");
            drawPowerUpMini(g2, padX + 676, puY + 28 + bob, "powerup_heart", "Heart");

            // Back pixel button
            addAndDrawPixelButton(g2, new Rectangle(padX, cardY + cardH - 60, 240, 42),
                "Kembali ke menu", "ESC", false, () -> {
                    showingHowToPlay.set(false);
                    repaint();
                });
        }

        private void drawPowerUpMini(Graphics2D g2, int x, int y, String spriteKey, String label) {
            BufferedImage img = atlas.get(spriteKey);
            if (img != null) {
                g2.drawImage(img, x, y, 30, 30, null);
            }
            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(label, x + 38, y + 20);
        }

        // ==================== PLAYING SCREEN ====================

        private void drawPlayingScreen(Graphics2D g2, GameSnapshot snapshot) {
            int arenaX = PAD;
            int arenaY = PAD;

            // Pixel beveled frame around arena
            drawPixelBox(g2, arenaX - 6, arenaY - 6, ARENA_W + 12, ARENA_H + 12,
                BG_PANEL, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            drawArenaGrid(g2, snapshot, arenaX, arenaY);

            // Pixel status bar below arena
            int statusY = arenaY + ARENA_H + 16;
            drawPixelBox(g2, arenaX, statusY, ARENA_W, STATUS_H, BG_PANEL, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setColor(ACCENT);
            g2.fillRect(arenaX + 12, statusY + 18, 6, 6);

            String statusText = (snapshot.statusMessages() != null && !snapshot.statusMessages().isEmpty())
                ? snapshot.statusMessages().get(0)
                : "Kalahkan semua musuh dan capai Exit";
            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(statusText, arenaX + 26, statusY + 25);

            // Right Sidebar Pixel HUD
            int sideX = arenaX + ARENA_W + GAP;
            int sideY = PAD;
            int sideH = ARENA_H + 16 + STATUS_H;
            drawSidebarHud(g2, snapshot, sideX, sideY, SIDEBAR_W, sideH);
        }

        private void drawArenaGrid(Graphics2D g2, GameSnapshot snapshot, int ox, int oy) {
            BufferedImage floorImg = atlas.get("floor");
            BufferedImage warningImg = atlas.forTileSymbol('!', false, animTick);
            char[][] grid = snapshot.grid();
            Set<Position> warnings = snapshot.warningTiles();

            int rows = Math.min(GRID_ROWS, snapshot.height());
            int cols = Math.min(GRID_COLS, snapshot.width());

            boolean isWalking = System.currentTimeMillis() < walkUntilMillis;
            int playerAnimFrame = isWalking ? walkStepToggle : (animTick / 9) % 2;
            int powerUpBobY = ((animTick / 7) % 2 == 0) ? 0 : -3;

            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < cols; x++) {
                    int px = ox + x * TILE_SIZE;
                    int py = oy + y * TILE_SIZE;

                    if (floorImg != null) {
                        g2.drawImage(floorImg, px, py, TILE_SIZE, TILE_SIZE, null);
                    } else {
                        g2.setColor(new Color(0x34, 0x40, 0x35));
                        g2.fillRect(px, py, TILE_SIZE, TILE_SIZE);
                    }

                    char symbol = grid[y][x];
                    if (symbol != '.') {
                        BufferedImage sprite;
                        int dy = 0;
                        if (symbol == 'P') {
                            sprite = atlas.playerFrame(playerFacing, isWalking, playerAnimFrame);
                        } else {
                            sprite = atlas.forTileSymbol(symbol, snapshot.bossVulnerable(), animTick);
                            if (atlas.isFloatingPowerUp(symbol)) {
                                dy = powerUpBobY;
                            }
                        }

                        if (sprite != null) {
                            g2.drawImage(sprite, px, py + dy, TILE_SIZE, TILE_SIZE, null);
                        } else {
                            drawFallbackTile(g2, symbol, px, py);
                        }
                    }

                    // Boss warning animated overlay
                    if (warnings != null && warnings.contains(new Position(x, y)) && symbol != '#') {
                        if (warningImg != null) {
                            g2.drawImage(warningImg, px, py, TILE_SIZE, TILE_SIZE, null);
                        } else {
                            g2.setColor(new Color(214, 90, 82, 100));
                            g2.fillRect(px + 2, py + 2, TILE_SIZE - 4, TILE_SIZE - 4);
                        }
                    }
                }
            }
        }

        private void drawFallbackTile(Graphics2D g2, char symbol, int px, int py) {
            drawPixelBox(g2, px + 4, py + 4, TILE_SIZE - 8, TILE_SIZE - 8,
                BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontTitle);
            g2.setColor(TEXT_PRIMARY);
            drawCenteredString(g2, String.valueOf(symbol), px, py, TILE_SIZE, TILE_SIZE);
        }

        private void drawSidebarHud(Graphics2D g2, GameSnapshot snapshot, int x, int y, int w, int h) {
            drawPixelBox(g2, x, y, w, h, BG_PANEL, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);

            int innerX = x + 16;
            int innerW = w - 32;
            int curY = y + 28;

            // Header
            g2.setFont(fontTitle);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("Green Garden", innerX, curY);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Nangor Blast", innerX, curY + 16);

            // Time & Score pixel stat cards
            curY += 28;
            int halfW = (innerW - 12) / 2;
            drawStatCard(g2, innerX, curY, halfW, 64, "Waktu",
                formatTime(snapshot.remainingSeconds()),
                snapshot.remainingSeconds() <= 30 ? SEMANTIC_DANGER : TEXT_PRIMARY);
            drawStatCard(g2, innerX + halfW + 12, curY, halfW, 64, "Skor",
                String.valueOf(snapshot.score()), TEXT_PRIMARY);

            // Lives pixel card
            curY += 76;
            drawPixelBox(g2, innerX, curY, innerW, 56, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Nyawa", innerX + 12, curY + 18);

            BufferedImage heartImg = atlas.get("powerup_heart");
            int maxDisplayLives = Math.max(3, Math.min(5, snapshot.lives()));
            for (int i = 0; i < maxDisplayLives; i++) {
                int hx = innerX + 12 + i * 26;
                int hy = curY + 26;
                if (heartImg != null) {
                    if (i >= snapshot.lives()) {
                        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.22f));
                    }
                    g2.drawImage(heartImg, hx, hy, 22, 22, null);
                    g2.setComposite(AlphaComposite.SrcOver);
                }
            }
            g2.setFont(fontSmall);
            g2.setColor(TEXT_SECONDARY);
            String livesText = snapshot.lives() + "/5";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(livesText, innerX + innerW - 12 - fm.stringWidth(livesText), curY + 42);

            // Active Bomb pixel card (with animated bomb sprite!)
            curY += 68;
            drawPixelBox(g2, innerX, curY, innerW, 78, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Bom aktif", innerX + 12, curY + 18);

            BombType selected = snapshot.selectedBombType() != null ? snapshot.selectedBombType() : BombType.NORMAL;
            drawPixelBox(g2, innerX + 12, curY + 26, 40, 40, BG_CANVAS, PIXEL_OUTLINE, PIXEL_SHADOW, PIXEL_HILITE);
            BufferedImage bombImg = atlas.forBombType(selected, animTick);
            if (bombImg != null) {
                g2.drawImage(bombImg, innerX + 14, curY + 28, 36, 36, null);
            }

            String bombName = switch (selected) {
                case NORMAL -> "Normal";
                case PUMPED -> "Pumped";
                case REMOTE -> "Remote";
            };
            String bombSub = switch (selected) {
                case NORMAL -> "Fuse 3.0s";
                case PUMPED -> "4.5s / Batu R";
                case REMOTE -> snapshot.remoteUnlocked() ? "Tekan Q" : "Terkunci";
            };
            g2.setFont(fontBodyBold);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString(bombName, innerX + 62, curY + 43);
            g2.setFont(fontTiny);
            g2.setColor(selected == BombType.REMOTE && !snapshot.remoteUnlocked() ? SEMANTIC_WARN : TEXT_SECONDARY);
            g2.drawString(bombSub, innerX + 62, curY + 60);

            // Boss Draco segmented pixel HP card
            curY += 90;
            drawPixelBox(g2, innerX, curY, innerW, 76, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Boss Draco", innerX + 12, curY + 18);

            String bossTag;
            Color bossTagColor;
            if (snapshot.bossHealth() <= 0) {
                bossTag = "Kalah";
                bossTagColor = ACCENT;
            } else if (snapshot.bossVulnerable()) {
                bossTag = "Rentan";
                bossTagColor = SEMANTIC_VULN;
            } else {
                bossTag = "Kebal";
                bossTagColor = TEXT_SECONDARY;
            }
            g2.setFont(fontTiny);
            g2.setColor(bossTagColor);
            fm = g2.getFontMetrics();
            g2.drawString(bossTag, innerX + innerW - 12 - fm.stringWidth(bossTag), curY + 18);

            // 8 segmented pixel HP cells
            int maxHp = 8;
            int hp = Math.max(0, Math.min(maxHp, snapshot.bossHealth()));
            int barX = innerX + 12;
            int barY = curY + 30;
            int cellGap = 4;
            int cellW = (innerW - 24 - (maxHp - 1) * cellGap) / maxHp;
            int cellH = 16;
            for (int i = 0; i < maxHp; i++) {
                int cx = barX + i * (cellW + cellGap);
                boolean filled = i < hp;
                Color cFill = filled
                    ? (snapshot.bossVulnerable() ? SEMANTIC_VULN : SEMANTIC_DANGER)
                    : BG_CANVAS;
                Color cHi = filled
                    ? (snapshot.bossVulnerable() ? SEMANTIC_VULN_HI : SEMANTIC_DANGER_HI)
                    : PIXEL_SHADOW;
                drawPixelBox(g2, cx, barY, cellW, cellH, cFill, PIXEL_OUTLINE, cHi, PIXEL_SHADOW);
            }
            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(hp + " / " + maxHp + " HP", barX, curY + 64);

            // Compact Pixel Keycap Controls
            curY += 90;
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Kontrol", innerX, curY);

            int kcY = curY + 14;
            drawMiniControl(g2, innerX, kcY, "WASD", "Gerak");
            drawMiniControl(g2, innerX + 132, kcY, "B", "Bom");
            drawMiniControl(g2, innerX, kcY + 28, "E", "Tipe");
            drawMiniControl(g2, innerX + 132, kcY + 28, "Q", "Remote");
            drawMiniControl(g2, innerX, kcY + 56, "P", "Pause");
        }

        private void drawStatCard(
            Graphics2D g2,
            int x,
            int y,
            int w,
            int h,
            String label,
            String value,
            Color valueColor
        ) {
            drawPixelBox(g2, x, y, w, h, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString(label, x + 12, y + 18);

            g2.setFont(fontStatLg);
            g2.setColor(valueColor);
            g2.drawString(value, x + 12, y + 48);
        }

        // ==================== PIXEL OVERLAYS (PAUSED / WIN / LOSE) ====================

        private void drawPausedOverlay(Graphics2D g2, GameSnapshot snapshot) {
            g2.setColor(new Color(10, 14, 12, 195));
            g2.fillRect(0, 0, getWidth(), getHeight());

            int modalW = 384;
            int modalH = 304;
            int mx = (getWidth() - modalW) / 2;
            int my = (getHeight() - modalH) / 2;
            drawPixelBox(g2, mx, my, modalW, modalH, BG_PANEL, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);

            int pad = mx + 24;
            int btnW = modalW - 48;
            g2.setFont(fontDisplay);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("PAUSED", pad, my + 48);

            g2.setFont(fontSmall);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString("Skor " + snapshot.score() + "  /  " + formatTime(snapshot.remainingSeconds()),
                pad, my + 74);

            addAndDrawPixelButton(g2, new Rectangle(pad, my + 100, btnW, 44),
                "Lanjutkan", "P", true, () -> engine.enqueueCommand(Game::togglePause));
            addAndDrawPixelButton(g2, new Rectangle(pad, my + 156, btnW, 44),
                "Mulai ulang", "R", false, () -> engine.enqueueCommand(Game::restart));
            addAndDrawPixelButton(g2, new Rectangle(pad, my + 212, btnW, 44),
                "Menu utama", "M", false, engine::returnToMenu);
        }

        private void drawEndOverlay(Graphics2D g2, GameSnapshot snapshot, boolean isWin) {
            g2.setColor(new Color(10, 14, 12, 205));
            g2.fillRect(0, 0, getWidth(), getHeight());

            int modalW = 432;
            int modalH = 340;
            int mx = (getWidth() - modalW) / 2;
            int my = (getHeight() - modalH) / 2;
            drawPixelBox(g2, mx, my, modalW, modalH, BG_PANEL, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);

            int pad = mx + 24;
            int btnW = modalW - 48;

            g2.setFont(fontSmall);
            g2.setColor(isWin ? ACCENT : SEMANTIC_DANGER);
            g2.drawString(isWin ? "Misi selesai" : "Misi gagal", pad, my + 34);

            g2.setFont(fontDisplay);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString(isWin ? "VICTORY" : "GAME OVER", pad, my + 68);

            // Final stats pixel box
            drawPixelBox(g2, pad, my + 88, btnW, 68, BG_CARD, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Skor", pad + 16, my + 110);
            g2.drawString("Nyawa", pad + 156, my + 110);
            g2.drawString("Waktu", pad + 264, my + 110);

            g2.setFont(fontStatLg);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString(String.valueOf(snapshot.score()), pad + 16, my + 140);
            g2.drawString(String.valueOf(snapshot.lives()), pad + 156, my + 140);
            g2.drawString(formatTime(snapshot.remainingSeconds()), pad + 264, my + 140);

            addAndDrawPixelButton(g2, new Rectangle(pad, my + 176, btnW, 44),
                "Main lagi", "R", true, () -> engine.enqueueCommand(Game::restart));
            addAndDrawPixelButton(g2, new Rectangle(pad, my + 232, btnW, 44),
                "Menu utama", "M", false, engine::returnToMenu);

            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Tekan ESC untuk keluar", pad, my + 308);
        }

        // ==================== PIXEL ART UI PRIMITIVES ====================

        /**
         * Menggambar kotak bergaya 16-bit pixel art dengan sudut patah (notched corners)
         * dan bevel highlight/shadow 2px tanpa anti-aliasing.
         */
        private void drawPixelBox(
            Graphics2D g2,
            int x,
            int y,
            int w,
            int h,
            Color fill,
            Color outline,
            Color hilite,
            Color shadow
        ) {
            if (w < 8 || h < 8) {
                g2.setColor(fill);
                g2.fillRect(x, y, w, h);
                return;
            }
            // Outer notched silhouette (2px notch)
            g2.setColor(outline);
            g2.fillRect(x + 2, y, w - 4, h);
            g2.fillRect(x, y + 2, w, h - 4);

            // Inner fill
            g2.setColor(fill);
            g2.fillRect(x + 2, y + 2, w - 4, h - 4);

            // Top & left pixel bevel highlight
            if (hilite != null) {
                g2.setColor(hilite);
                g2.fillRect(x + 4, y + 2, w - 8, 2);
                g2.fillRect(x + 2, y + 4, 2, h - 8);
            }
            // Bottom & right pixel bevel shadow
            if (shadow != null) {
                g2.setColor(shadow);
                g2.fillRect(x + 4, y + h - 4, w - 8, 2);
                g2.fillRect(x + w - 4, y + 4, 2, h - 8);
            }
        }

        private void addAndDrawPixelButton(
            Graphics2D g2,
            Rectangle bounds,
            String label,
            String keycap,
            boolean primary,
            Runnable action
        ) {
            int idx = activeButtons.size();
            activeButtons.add(new UiButton(bounds, label, keycap, primary, action));
            boolean hovered = (idx == hoverIndex);
            boolean pressed = (idx == pressedIndex);

            int pyOffset = pressed ? 2 : 0;
            int bx = bounds.x;
            int by = bounds.y + pyOffset;
            int bw = bounds.width;
            int bh = bounds.height - pyOffset;

            Color fill = primary
                ? (hovered ? ACCENT_HOVER : ACCENT)
                : (hovered ? BG_CARD_HOVER : BG_CARD);
            Color hi = primary
                ? ACCENT_HILITE
                : (hovered ? PIXEL_BORDER_ACCENT : PIXEL_HILITE);
            Color sh = primary ? ACCENT_SHADOW : PIXEL_SHADOW;
            Color fg = primary ? ACCENT_INK : TEXT_PRIMARY;

            // Drop pixel shadow under button when unpressed
            if (!pressed) {
                g2.setColor(PIXEL_OUTLINE);
                g2.fillRect(bx + 2, by + bh, bw - 4, 2);
            }

            drawPixelBox(g2, bx, by, bw, bh, fill, PIXEL_OUTLINE, hi, sh);

            g2.setFont(fontBodyBold);
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            int textY = by + (bh + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(label, bx + 16, textY);

            if (keycap != null && !keycap.isEmpty()) {
                drawPixelKeycap(g2, bx + bw - 14, by + bh / 2, keycap, primary);
            }
        }

        private void drawPixelKeycap(Graphics2D g2, int rightEdgeX, int centerY, String text, boolean onAccent) {
            g2.setFont(fontKeycap);
            FontMetrics fm = g2.getFontMetrics();
            int kw = Math.max(26, fm.stringWidth(text) + 12);
            int kh = 22;
            int kx = rightEdgeX - kw;
            int ky = centerY - kh / 2;

            Color fill = onAccent ? new Color(0x76, 0x9C, 0x4A) : BG_KEYCAP;
            Color hi = onAccent ? ACCENT_HILITE : PIXEL_HILITE;
            Color sh = onAccent ? ACCENT_SHADOW : PIXEL_SHADOW;

            drawPixelBox(g2, kx, ky, kw, kh, fill, PIXEL_OUTLINE, hi, sh);

            g2.setColor(onAccent ? ACCENT_INK : TEXT_PRIMARY);
            int ty = ky + (kh + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(text, kx + (kw - fm.stringWidth(text)) / 2, ty);
        }

        private void drawControlRow(Graphics2D g2, int x, int y, String keyText, String desc) {
            g2.setFont(fontKeycap);
            FontMetrics fm = g2.getFontMetrics();
            int kw = Math.max(30, fm.stringWidth(keyText) + 12);
            int kh = 22;
            int ky = y - 16;

            drawPixelBox(g2, x, ky, kw, kh, BG_KEYCAP, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setColor(TEXT_PRIMARY);
            int ty = ky + (kh + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(keyText, x + (kw - fm.stringWidth(keyText)) / 2, ty);

            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(desc, x + 92, y - 2);
        }

        private void drawMiniControl(Graphics2D g2, int x, int y, String keyText, String desc) {
            g2.setFont(fontKeycap);
            FontMetrics fm = g2.getFontMetrics();
            int kw = Math.max(24, fm.stringWidth(keyText) + 10);
            int kh = 20;

            drawPixelBox(g2, x, y, kw, kh, BG_KEYCAP, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setColor(TEXT_PRIMARY);
            int ty = y + (kh + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(keyText, x + (kw - fm.stringWidth(keyText)) / 2, ty);

            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(desc, x + kw + 8, y + 14);
        }

        private void drawCenteredString(Graphics2D g2, String text, int x, int y, int w, int h) {
            FontMetrics fm = g2.getFontMetrics();
            int tx = x + (w - fm.stringWidth(text)) / 2;
            int ty = y + (h + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(text, tx, ty);
        }

        private String formatTime(int totalSeconds) {
            int clamped = Math.max(0, totalSeconds);
            int mins = clamped / 60;
            int secs = clamped % 60;
            return String.format("%02d:%02d", mins, secs);
        }
    }
}
