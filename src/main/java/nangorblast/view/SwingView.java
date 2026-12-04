package nangorblast.view;

import nangorblast.audio.RetroSoundEngine;
import nangorblast.contract.BombType;
import nangorblast.contract.Direction;
import nangorblast.contract.Game;
import nangorblast.contract.GameSnapshot;
import nangorblast.contract.GameState;
import nangorblast.contract.GameView;
import nangorblast.contract.Position;
import nangorblast.core.GameEngine;
import nangorblast.core.InvalidMapException;
import nangorblast.core.ValidatedMapData;
import nangorblast.map.MapMakerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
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
 * B01 GUI: Implementasi GameView berbasis Java Swing dengan tema Pixel Art + Glassmorphism,
 * latar belakang animasi Green Garden, loading screen, transisi antar-halaman,
 * serta elemen HUD & menu yang interaktif.
 */
public class SwingView implements GameView {
    private static final Logger logger = LoggerFactory.getLogger(SwingView.class);

    // Dimensi berbasis grid 4px
    private static final int TILE_SIZE = 48;
    private static final int GRID_COLS = 14;
    private static final int GRID_ROWS = 10;
    private static final int ARENA_W = GRID_COLS * TILE_SIZE; // 672
    private static final int ARENA_H = GRID_ROWS * TILE_SIZE; // 480
    private static final int SIDEBAR_W = 304;
    private static final int PAD = 24;
    private static final int GAP = 20;
    private static final int STATUS_H = 44;
    private static final int WINDOW_W = PAD + ARENA_W + GAP + SIDEBAR_W + PAD; // 1044
    private static final int WINDOW_H = PAD + ARENA_H + 16 + STATUS_H + PAD;   // 588

    // Green Garden Glassmorphism + Pixel Palette
    private static final Color BG_CANVAS = new Color(0x10, 0x16, 0x13);
    private static final Color GLASS_PANEL_TINT = new Color(0x16, 0x20, 0x1B, 178);
    private static final Color GLASS_CARD_TINT = new Color(0x1E, 0x2A, 0x24, 172);
    private static final Color GLASS_CARD_HOVER = new Color(0x2A, 0x3A, 0x31, 198);
    private static final Color GLASS_SHEEN_TOP = new Color(255, 255, 255, 34);
    private static final Color GLASS_SHEEN_BOT = new Color(255, 255, 255, 4);
    private static final Color GLASS_RIM_HI = new Color(0xBE, 0xDF, 0xB4, 110);
    private static final Color GLASS_RIM_LO = new Color(255, 255, 255, 28);

    private static final Color BG_KEYCAP = new Color(0x26, 0x33, 0x2C, 220);
    private static final Color PIXEL_OUTLINE = new Color(0x09, 0x0D, 0x0B, 220);
    private static final Color PIXEL_HILITE = new Color(0x4A, 0x60, 0x52, 160);
    private static final Color PIXEL_SHADOW = new Color(0x0C, 0x11, 0x0E, 180);

    private static final Color TEXT_PRIMARY = new Color(0xF0, 0xF5, 0xEE);
    private static final Color TEXT_SECONDARY = new Color(0xB3, 0xC2, 0xB7);
    private static final Color TEXT_MUTED = new Color(0x7B, 0x8D, 0x81);

    private static final Color ACCENT = new Color(0x95, 0xBD, 0x62);
    private static final Color ACCENT_HILITE = new Color(0xC2, 0xE3, 0x94);
    private static final Color ACCENT_SHADOW = new Color(0x5E, 0x7E, 0x38);
    private static final Color ACCENT_HOVER = new Color(0xA8, 0xCE, 0x76);
    private static final Color ACCENT_INK = new Color(0x11, 0x17, 0x13);

    // Green Garden emerald highlight for active slanted menu item
    private static final Color MENU_GREEN = new Color(0x6E, 0xC4, 0x62);
    private static final Color MENU_GREEN_HI = new Color(0xA8, 0xE8, 0x9B);
    private static final Color MENU_GREEN_SH = new Color(0x3E, 0x82, 0x39);
    private static final Color MENU_GREEN_RIM = new Color(0x74, 0xC6, 0x67, 118);
    private static final Color MENU_GLASS = new Color(0x12, 0x18, 0x15, 188);
    private static final Color MENU_GLASS_HOVER = new Color(0x1E, 0x2B, 0x22, 210);

    private static final Color SEMANTIC_DANGER = new Color(0xD9, 0x5A, 0x52);
    private static final Color SEMANTIC_DANGER_HI = new Color(0xF2, 0x8A, 0x82);
    private static final Color SEMANTIC_WARN = new Color(0xE8, 0xBC, 0x52);
    private static final Color SEMANTIC_VULN = new Color(0x6C, 0xCC, 0xBF);
    private static final Color SEMANTIC_VULN_HI = new Color(0xA2, 0xEB, 0xE1);

    private enum VisualPage {
        BOOT_LOADING,
        TITLE_INTRO,
        MISSION_LOADING,
        MENU,
        MAP_MAKER,
        HOW_TO_PLAY,
        CREDITS,
        PLAYING,
        PAUSED,
        WIN,
        LOSE
    }

    private final GameEngine engine;
    private final AtomicBoolean running;
    private final SpriteAtlas atlas;
    private final AnimatedBackdrop backdrop;
    private final MapMakerService mapMakerService = new MapMakerService();
    private final AtomicReference<GameSnapshot> latestSnapshot = new AtomicReference<>();
    private final AtomicBoolean showingHowToPlay = new AtomicBoolean(false);
    private final AtomicBoolean showingCredits = new AtomicBoolean(false);
    private final AtomicBoolean showingMapMaker = new AtomicBoolean(false);

    // State B03 Map Maker
    private char[][] editorGrid;
    private char editorBrush = 'D';
    private String editorMessage = "Klik/drag grid untuk menggambar. Klik kanan untuk hapus.";
    private boolean editorMessageError = false;
    private boolean editorDragging = false;
    private boolean editorErasing = false;

    // State BXX Visual Juice (Screen Shake & Explosion Sparks)
    private double shakeTimer = 0.0;
    private int lastExplosionTileCount = 0;
    private final List<Spark> sparks = new ArrayList<>();

    private static final class Spark {
        float x, y, vx, vy, life, maxLife;
        Color color;

        Spark(float x, float y, float vx, float vy, float life, Color color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.life = life;
            this.maxLife = life;
            this.color = color;
        }
    }

    // Pixel Fonts
    private final Font fontDisplay;
    private final Font fontTitle;
    private final Font fontBody;
    private final Font fontBodyBold;
    private final Font fontSmall;
    private final Font fontTiny;
    private final Font fontStatLg;
    private final Font fontKeycap;

    // State animasi entitas
    private volatile Direction playerFacing = Direction.DOWN;
    private volatile Position lastPlayerPos = null;
    private volatile long walkUntilMillis = 0L;
    private volatile int walkStepToggle = 0;
    private volatile int animTick = 0;

    // State loading & transisi antar-halaman (hanya di EDT)
    private VisualPage currentPage = VisualPage.BOOT_LOADING;
    private float pageEnterProgress = 0f;     // 0..1 animasi masuk halaman
    private float curtainProgress = 1f;       // 0..1 animasi tirai pixel saat pindah mode
    private double bootLoadingElapsed = 0.0;
    private static final double BOOT_LOADING_DURATION = 0.85;
    private double titleIntroElapsed = 0.0;
    private double missionLoadingElapsed = 0.0;
    private static final double MISSION_LOADING_DURATION = 0.55;
    private Runnable pendingAfterMissionLoad = null;

    // Interaktif: tab How to Play (0=Kontrol, 1=Aturan & Blok, 2=Bom & Item) & seleksi menu utama
    private int howToPlayTab = 0;
    private float tabAnimProgress = 1f;
    private int menuSelectedIndex = 0;
    private static final int MENU_ITEM_COUNT = 5;

    private JFrame frame;
    private CanvasPanel canvas;
    private Timer animTimer;
    private long lastTimerNanos;

    public SwingView(GameEngine engine, AtomicBoolean running) {
        this.engine = engine;
        this.running = running;
        this.atlas = new SpriteAtlas();
        this.backdrop = new AnimatedBackdrop(atlas);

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
            logger.info("SwingView (Pixel Glassmorphism UI) berhasil diinisialisasi.");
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

        lastTimerNanos = System.nanoTime();
        // ~30 FPS EDT animation loop untuk background, transisi, dan loading mulus
        animTimer = new Timer(33, e -> onAnimationFrame());
        animTimer.start();

        frame.setContentPane(canvas);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        canvas.requestFocusInWindow();
    }

    private void onAnimationFrame() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastTimerNanos) / 1_000_000_000.0);
        lastTimerNanos = now;

        animTick++;
        backdrop.update(dt);
        updateVisualJuice(dt);

        if (pageEnterProgress < 1f) {
            pageEnterProgress = Math.min(1f, pageEnterProgress + (float) (dt / 0.28));
        }
        if (curtainProgress < 1f) {
            curtainProgress = Math.min(1f, curtainProgress + (float) (dt / 0.34));
        }
        if (tabAnimProgress < 1f) {
            tabAnimProgress = Math.min(1f, tabAnimProgress + (float) (dt / 0.20));
        }

        // Handle boot loading -> minimalist title intro ("CLICK TO PLAY")
        if (currentPage == VisualPage.BOOT_LOADING) {
            bootLoadingElapsed += dt;
            if (bootLoadingElapsed >= BOOT_LOADING_DURATION) {
                titleIntroElapsed = 0.0;
                transitionTo(VisualPage.TITLE_INTRO, false);
            }
        } else if (currentPage == VisualPage.TITLE_INTRO) {
            titleIntroElapsed += dt;
        } else if (currentPage == VisualPage.MISSION_LOADING) {
            missionLoadingElapsed += dt;
            if (missionLoadingElapsed >= MISSION_LOADING_DURATION) {
                Runnable action = pendingAfterMissionLoad;
                pendingAfterMissionLoad = null;
                if (action != null) {
                    action.run();
                }
                transitionTo(VisualPage.PLAYING, true);
            }
        } else {
            syncPageWithSnapshot();
        }

        if (canvas != null) {
            canvas.repaint();
        }
    }

    private void updateVisualJuice(double dt) {
        if (shakeTimer > 0) {
            shakeTimer = Math.max(0.0, shakeTimer - dt);
        }
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark s = sparks.get(i);
            s.x += s.vx * (float) dt;
            s.y += s.vy * (float) dt;
            s.life -= (float) dt;
            if (s.life <= 0) {
                sparks.remove(i);
            }
        }
    }

    private void spawnExplosionSparks(int tileX, int tileY) {
        float cx = PAD + tileX * TILE_SIZE + TILE_SIZE / 2f;
        float cy = PAD + tileY * TILE_SIZE + TILE_SIZE / 2f;
        Color[] palette = {new Color(0xFF, 0xF5, 0xB8), new Color(0xFF, 0xD2, 0x4C), new Color(0xF2, 0x7D, 0x24)};
        for (int i = 0; i < 4; i++) {
            double angle = (Math.PI * 2 * i / 4.0) + (animTick % 7) * 0.45;
            float speed = 55f + (i % 3) * 32f;
            sparks.add(new Spark(cx, cy, (float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed,
                0.32f, palette[i % palette.length]));
        }
        if (sparks.size() > 80) {
            sparks.subList(0, sparks.size() - 80).clear();
        }
    }

    private void syncPageWithSnapshot() {
        GameSnapshot snap = latestSnapshot.get();
        if (snap == null) {
            return;
        }
        VisualPage desired = switch (snap.state()) {
            case MENU -> {
                if (showingMapMaker.get()) {
                    yield VisualPage.MAP_MAKER;
                }
                if (showingHowToPlay.get()) {
                    yield VisualPage.HOW_TO_PLAY;
                }
                if (showingCredits.get()) {
                    yield VisualPage.CREDITS;
                }
                yield VisualPage.MENU;
            }
            case PLAYING -> VisualPage.PLAYING;
            case PAUSED -> VisualPage.PAUSED;
            case WIN -> VisualPage.WIN;
            case LOSE -> VisualPage.LOSE;
        };
        if (desired != currentPage) {
            boolean majorSwitch = (desired == VisualPage.PLAYING && currentPage == VisualPage.MENU)
                || (desired == VisualPage.MENU && currentPage != VisualPage.HOW_TO_PLAY);
            transitionTo(desired, majorSwitch);
        }
    }

    private void transitionTo(VisualPage next, boolean withCurtain) {
        currentPage = next;
        pageEnterProgress = 0f;
        if (withCurtain) {
            curtainProgress = 0f;
        }
    }

    private void triggerStartWithLoading(Runnable engineAction) {
        if (currentPage == VisualPage.MISSION_LOADING) {
            return;
        }
        missionLoadingElapsed = 0.0;
        pendingAfterMissionLoad = engineAction;
        transitionTo(VisualPage.MISSION_LOADING, true);
    }

    @Override
    public void render(GameSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        updatePlayerAnimationState(snapshot);
        latestSnapshot.set(snapshot);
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
        if (currentPage == VisualPage.BOOT_LOADING || currentPage == VisualPage.MISSION_LOADING) {
            return;
        }
        if (currentPage == VisualPage.TITLE_INTRO) {
            if (keyCode == KeyEvent.VK_ESCAPE) {
                running.set(false);
            } else {
                enterMenuFromIntro();
            }
            return;
        }
        if (currentPage == VisualPage.CREDITS) {
            if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_B || keyCode == KeyEvent.VK_ENTER) {
                showingCredits.set(false);
                transitionTo(VisualPage.MENU, false);
            }
            return;
        }
        if (currentPage == VisualPage.MAP_MAKER) {
            if (keyCode == KeyEvent.VK_ESCAPE) {
                showingMapMaker.set(false);
                transitionTo(VisualPage.MENU, false);
            }
            return;
        }
        GameState state = engine.getState();
        switch (state) {
            case MENU -> handleMenuKey(keyCode);
            case PLAYING -> handlePlayingKey(keyCode);
            case PAUSED -> handlePausedKey(keyCode);
            case WIN, LOSE -> handleGameOverKey(keyCode);
        }
    }

    private void enterMenuFromIntro() {
        showingHowToPlay.set(false);
        showingCredits.set(false);
        transitionTo(VisualPage.MENU, true);
    }

    private void handleMenuKey(int keyCode) {
        if (showingHowToPlay.get()) {
            if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_B) {
                showingHowToPlay.set(false);
                transitionTo(VisualPage.MENU, false);
            } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
                howToPlayTab = (howToPlayTab + 2) % 3;
                tabAnimProgress = 0f;
            } else if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
                howToPlayTab = (howToPlayTab + 1) % 3;
                tabAnimProgress = 0f;
            }
            return;
        }
        switch (keyCode) {
            case KeyEvent.VK_UP, KeyEvent.VK_W -> {
                menuSelectedIndex = (menuSelectedIndex + MENU_ITEM_COUNT - 1) % MENU_ITEM_COUNT;
                engine.getSoundEngine().play(RetroSoundEngine.Sound.MENU_MOVE);
            }
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> {
                menuSelectedIndex = (menuSelectedIndex + 1) % MENU_ITEM_COUNT;
                engine.getSoundEngine().play(RetroSoundEngine.Sound.MENU_MOVE);
            }
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> activateMenuItem(menuSelectedIndex);
            case KeyEvent.VK_1 -> {
                menuSelectedIndex = 0;
                activateMenuItem(0);
            }
            case KeyEvent.VK_2 -> {
                menuSelectedIndex = 1;
                activateMenuItem(1);
            }
            case KeyEvent.VK_3 -> {
                menuSelectedIndex = 2;
                activateMenuItem(2);
            }
            case KeyEvent.VK_ESCAPE -> running.set(false);
            default -> engine.setStatusMessage("Gunakan W/S atau Panah untuk pilih, Enter untuk konfirmasi");
        }
    }

    private void activateMenuItem(int index) {
        engine.getSoundEngine().play(RetroSoundEngine.Sound.MENU_CONFIRM);
        switch (index) {
            case 0 -> triggerStartWithLoading(engine::startGame);
            case 1 -> openMapMaker();
            case 2 -> openHowToPlayTab(0);
            case 3 -> openHowToPlayTab(2);
            case 4 -> running.set(false);
            default -> { /* ignore */ }
        }
    }

    private void openMapMaker() {
        if (editorGrid == null) {
            editorGrid = mapMakerService.loadCustomOrDefaultGrid();
        }
        showingHowToPlay.set(false);
        showingCredits.set(false);
        showingMapMaker.set(true);
        editorMessage = "Klik/drag grid untuk edit peta 14x10. Klik kanan hapus ke floor.";
        editorMessageError = false;
        transitionTo(VisualPage.MAP_MAKER, true);
    }

    private void openHowToPlayTab(int tab) {
        showingHowToPlay.set(true);
        howToPlayTab = tab;
        tabAnimProgress = 0f;
        engine.setStatusMessage("");
        transitionTo(VisualPage.HOW_TO_PLAY, false);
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
            case KeyEvent.VK_R -> triggerStartWithLoading(() -> engine.enqueueCommand(Game::restart));
            case KeyEvent.VK_M -> {
                showingHowToPlay.set(false);
                engine.returnToMenu();
            }
            default -> { /* abaikan tombol lain */ }
        }
    }

    private void handleGameOverKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_R, KeyEvent.VK_ENTER ->
                triggerStartWithLoading(() -> engine.enqueueCommand(Game::restart));
            case KeyEvent.VK_M -> {
                showingHowToPlay.set(false);
                engine.returnToMenu();
            }
            case KeyEvent.VK_ESCAPE -> running.set(false);
            default -> { /* abaikan tombol lain */ }
        }
    }

    private static float easeOutCubic(float t) {
        float inv = 1f - Math.max(0f, Math.min(1f, t));
        return 1f - inv * inv * inv;
    }

    private record UiButton(Rectangle bounds, String label, String keycap, boolean primary, Runnable action) {}
    private record HoverZone(Rectangle bounds, String title, String detail) {}

    private final class CanvasPanel extends JPanel {
        private final List<UiButton> activeButtons = new ArrayList<>();
        private final List<HoverZone> hoverZones = new ArrayList<>();
        private int hoverIndex = -1;
        private int pressedIndex = -1;
        private int mouseX = -1;
        private int mouseY = -1;

        CanvasPanel() {
            setDoubleBuffered(true);
            MouseAdapter mouseHandler = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    mouseX = e.getX();
                    mouseY = e.getY();
                    float nx = (getWidth() > 0) ? ((mouseX / (float) getWidth()) * 2f - 1f) : 0f;
                    float ny = (getHeight() > 0) ? ((mouseY / (float) getHeight()) * 2f - 1f) : 0f;
                    backdrop.setMouseNormalized(nx, ny);

                    int idx = findButtonAt(mouseX, mouseY);
                    hoverIndex = idx;
                    setCursor((idx >= 0 || currentPage == VisualPage.TITLE_INTRO)
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getDefaultCursor());
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    mouseX = e.getX();
                    mouseY = e.getY();
                    if (currentPage == VisualPage.MAP_MAKER && isInsideEditorGrid(mouseX, mouseY)) {
                        editorDragging = true;
                        editorErasing = SwingUtilities.isRightMouseButton(e);
                        paintEditorCellAt(mouseX, mouseY, editorErasing ? '.' : editorBrush);
                        return;
                    }
                    pressedIndex = findButtonAt(mouseX, mouseY);
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    mouseX = e.getX();
                    mouseY = e.getY();
                    if (currentPage == VisualPage.MAP_MAKER && editorDragging && isInsideEditorGrid(mouseX, mouseY)) {
                        paintEditorCellAt(mouseX, mouseY, editorErasing ? '.' : editorBrush);
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    mouseX = e.getX();
                    mouseY = e.getY();
                    editorDragging = false;
                    if (currentPage == VisualPage.TITLE_INTRO) {
                        engine.getSoundEngine().play(RetroSoundEngine.Sound.MENU_CONFIRM);
                        enterMenuFromIntro();
                        requestFocusInWindow();
                        return;
                    }
                    int idx = findButtonAt(mouseX, mouseY);
                    int wasPressed = pressedIndex;
                    pressedIndex = -1;
                    if (idx >= 0 && idx == wasPressed && idx < activeButtons.size()) {
                        activeButtons.get(idx).action().run();
                    }
                    requestFocusInWindow();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    mouseX = -1;
                    mouseY = -1;
                    hoverIndex = -1;
                    pressedIndex = -1;
                    setCursor(Cursor.getDefaultCursor());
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
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

                // Selalu render latar belakang animasi Green Garden terlebih dulu (untuk glassmorphism)
                backdrop.render(g2, getWidth(), getHeight(), animTick);

                activeButtons.clear();
                hoverZones.clear();

                GameSnapshot snapshot = latestSnapshot.get();
                float ease = easeOutCubic(pageEnterProgress);

                switch (currentPage) {
                    case BOOT_LOADING -> drawLoadingScreen(
                        g2,
                        bootLoadingElapsed / BOOT_LOADING_DURATION,
                        "NANGOR BLAST",
                        bootLoadingElapsed < 0.45 ? "Memuat aset pixel Green Garden..." : "Menyiapkan arena 14x10..."
                    );
                    case TITLE_INTRO -> drawTitleIntroScreen(g2, ease);
                    case MISSION_LOADING -> drawLoadingScreen(
                        g2,
                        missionLoadingElapsed / MISSION_LOADING_DURATION,
                        "GREEN GARDEN",
                        missionLoadingElapsed < 0.28 ? "Memvalidasi peta 14x10..." : "Menempatkan karakter & Boss Draco..."
                    );
                    case MENU -> {
                        if (snapshot != null) {
                            drawMenuScreen(g2, snapshot, ease);
                        }
                    }
                    case MAP_MAKER -> drawMapMakerScreen(g2, ease);
                    case HOW_TO_PLAY -> drawHowToPlayScreen(g2, ease);
                    case CREDITS -> drawCreditsScreen(g2, ease);
                    case PLAYING -> {
                        if (snapshot != null) {
                            drawPlayingScreen(g2, snapshot, ease);
                        }
                    }
                    case PAUSED -> {
                        if (snapshot != null) {
                            drawPlayingScreen(g2, snapshot, 1f);
                            drawPausedOverlay(g2, snapshot, ease);
                        }
                    }
                    case WIN -> {
                        if (snapshot != null) {
                            drawPlayingScreen(g2, snapshot, 1f);
                            drawEndOverlay(g2, snapshot, true, ease);
                        }
                    }
                    case LOSE -> {
                        if (snapshot != null) {
                            drawPlayingScreen(g2, snapshot, 1f);
                            drawEndOverlay(g2, snapshot, false, ease);
                        }
                    }
                }

                // Interactive tooltip jika mouse di atas aset showcase
                drawActiveHoverTooltip(g2);

                // Pixel curtain transition wipe saat perpindahan halaman utama
                if (curtainProgress < 1f) {
                    drawPixelCurtainTransition(g2, curtainProgress);
                }
            } finally {
                g2.dispose();
            }
        }

        // ==================== LOADING SCREEN ====================

        private void drawLoadingScreen(Graphics2D g2, double progressRaw, String title, String subtitle) {
            double progress = Math.max(0.0, Math.min(1.0, progressRaw));
            int cardW = 480;
            int cardH = 224;
            int cx = (getWidth() - cardW) / 2;
            int cy = (getHeight() - cardH) / 2 - 12;

            drawGlassPanel(g2, cx, cy, cardW, cardH, GLASS_PANEL_TINT);

            g2.setFont(fontDisplay);
            g2.setColor(PIXEL_OUTLINE);
            drawCenteredString(g2, title, cx + 2, cy + 28, cardW, 32);
            g2.setColor(TEXT_PRIMARY);
            drawCenteredString(g2, title, cx, cy + 26, cardW, 32);

            g2.setFont(fontTiny);
            g2.setColor(ACCENT);
            drawCenteredString(g2, "Sector A  /  Green Garden Ruins", cx, cy + 56, cardW, 20);

            // Animated Deeper walking across the loading bar!
            int barX = cx + 36;
            int barW = cardW - 72;
            int barY = cy + 126;
            int barH = 22;

            int walkerX = barX + (int) ((barW - 36) * progress);
            BufferedImage deeperWalk = atlas.playerFrame(Direction.RIGHT, true, (animTick / 3) % 2);
            if (deeperWalk != null) {
                g2.drawImage(deeperWalk, walkerX, barY - 40, 36, 36, null);
            }

            // Segmented pixel progress bar
            drawPixelBox(g2, barX, barY, barW, barH, BG_CANVAS, PIXEL_OUTLINE, PIXEL_SHADOW, PIXEL_HILITE);
            int totalCells = 16;
            int filledCells = (int) Math.round(progress * totalCells);
            int cellGap = 3;
            int cellW = (barW - 12 - (totalCells - 1) * cellGap) / totalCells;
            for (int i = 0; i < totalCells; i++) {
                int bx = barX + 6 + i * (cellW + cellGap);
                boolean filled = i < filledCells;
                g2.setColor(filled ? ACCENT : new Color(0x1E, 0x28, 0x22));
                g2.fillRect(bx, barY + 5, cellW, barH - 10);
                if (filled) {
                    g2.setColor(ACCENT_HILITE);
                    g2.fillRect(bx, barY + 5, cellW, 2);
                }
            }

            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(subtitle, barX, barY + 46);

            String pct = ((int) Math.round(progress * 100)) + "%";
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(TEXT_PRIMARY);
            g2.drawString(pct, barX + barW - fm.stringWidth(pct), barY + 46);
        }

        // ==================== MINIMALIST TITLE INTRO (CLICK TO PLAY) ====================

        private void drawTitleIntroScreen(Graphics2D g2, float ease) {
            // Minimalist dark emerald veil over the living background so it stays calm & uncluttered
            g2.setColor(new Color(0x0A, 0x10, 0x0D, 212));
            g2.fillRect(0, 0, getWidth(), getHeight());

            int centerX = getWidth() / 2;
            int centerY = getHeight() / 2;
            int riseY = (int) ((1f - ease) * 24);

            // Minimalist animated Anak ITB pixel character breathing in the center
            BufferedImage playerIdle = atlas.playerFrame(Direction.DOWN, false, (animTick / 10) % 2);
            if (playerIdle != null) {
                int pSize = 84;
                // Subtle emerald pedestal shadow
                g2.setColor(new Color(0x74, 0xC6, 0x67, 28));
                g2.fillRect(centerX - 32, centerY - 62 + riseY, 64, 8);
                g2.drawImage(playerIdle, centerX - pSize / 2, centerY - 142 + riseY, pSize, pSize, null);
            }

            // Minimalist stacked pixel title
            g2.setFont(fontDisplay.deriveFont(30f));
            g2.setColor(PIXEL_OUTLINE);
            drawCenteredString(g2, "NANGOR", 0, centerY - 38 + riseY + 3, getWidth(), 36);
            g2.setColor(TEXT_PRIMARY);
            drawCenteredString(g2, "NANGOR", 0, centerY - 38 + riseY, getWidth(), 36);

            g2.setFont(fontDisplay.deriveFont(26f));
            g2.setColor(PIXEL_OUTLINE);
            drawCenteredString(g2, "BLAST", 0, centerY + 2 + riseY + 3, getWidth(), 32);
            g2.setColor(MENU_GREEN);
            drawCenteredString(g2, "BLAST", 0, centerY + 2 + riseY, getWidth(), 32);

            // Thin emerald pixel accent line expanding outward on entrance
            int lineW = (int) (160 * ease);
            g2.setColor(MENU_GREEN);
            g2.fillRect(centerX - lineW / 2, centerY + 46 + riseY, lineW, 2);

            // Quiet subtitle
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            drawCenteredString(g2, "GREEN GARDEN  /  IF2010 OOP", 0, centerY + 58 + riseY, getWidth(), 20);

            // Pulsing minimalist "CLICK TO PLAY" prompt at the bottom
            float pulse = 0.45f + 0.55f * (float) ((Math.sin(titleIntroElapsed * 3.4) + 1.0) * 0.5);
            int alpha = Math.max(90, Math.min(255, (int) (pulse * 255 * ease)));
            int promptY = getHeight() - 96;

            g2.setFont(fontBodyBold);
            g2.setColor(new Color(MENU_GREEN_HI.getRed(), MENU_GREEN_HI.getGreen(), MENU_GREEN_HI.getBlue(), alpha));
            drawCenteredString(g2, "CLICK TO PLAY", 0, promptY, getWidth(), 24);

            g2.setFont(fontTiny);
            g2.setColor(new Color(TEXT_MUTED.getRed(), TEXT_MUTED.getGreen(), TEXT_MUTED.getBlue(), alpha));
            drawCenteredString(g2, "atau tekan tombol apa saja", 0, promptY + 24, getWidth(), 18);
        }

        // ==================== CREDITS OVERLAY (K01-A) ====================

        private void drawCreditsScreen(Graphics2D g2, float ease) {
            int slideY = (int) ((1f - ease) * 16);
            int cardW = 540;
            int cardH = 380;
            int cx = (getWidth() - cardW) / 2;
            int cy = (getHeight() - cardH) / 2 + slideY;
            drawGlassPanel(g2, cx, cy, cardW, cardH, GLASS_PANEL_TINT);

            int padX = cx + 28;
            g2.setFont(fontDisplay);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("CREDITS", padX, cy + 44);

            g2.setFont(fontTiny);
            g2.setColor(MENU_GREEN_HI);
            g2.drawString("Kelompok K01-A  /  IF2010 OOP 2026", padX, cy + 64);

            String[][] members = {
                {"Putu Nasya Adfarizka W.", "Game Core & Flow"},
                {"Irghi Satya Priangga", "Map, Block & GUI"},
                {"Muhammad Faisal R.", "Player, Power-Up & Score"},
                {"Rijal Kholis Al-Ausath", "Bomb & Explosion"},
                {"Mouristio R. A. K. L. P.", "Enemy & Boss Draco"}
            };

            int ry = cy + 96;
            for (String[] m : members) {
                drawGlassCard(g2, padX, ry, cardW - 56, 36, false);
                g2.setFont(fontSmall);
                g2.setColor(TEXT_PRIMARY);
                g2.drawString(m[0], padX + 12, ry + 22);
                g2.setFont(fontTiny);
                g2.setColor(MENU_GREEN_HI);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(m[1], padX + cardW - 68 - fm.stringWidth(m[1]), ry + 22);
                ry += 44;
            }

            addAndDrawPixelButton(g2, new Rectangle(padX, cy + cardH - 56, 220, 40),
                "Kembali ke menu", "ESC", false, () -> {
                    showingCredits.set(false);
                    transitionTo(VisualPage.MENU, false);
                });
        }

        // ==================== MENU SCREEN (CINEMATIC FIGHTER LAYOUT + GREEN GLASSMORPHISM) ====================

        private void drawMenuScreen(Graphics2D g2, GameSnapshot snapshot, float ease) {
            int slideX = (int) ((1f - ease) * -22);
            int slideY = (int) ((1f - ease) * 14);
            int marginX = 52;

            // 1. Top-Left Stacked Pixel Logo (hijau Green Garden)
            int logoX = marginX + slideX;
            int logoY = 54;
            g2.setFont(fontDisplay.deriveFont(24f));
            g2.setColor(PIXEL_OUTLINE);
            g2.drawString("NANGOR", logoX + 3, logoY + 3);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("NANGOR", logoX, logoY);

            g2.setFont(fontDisplay.deriveFont(20f));
            g2.setColor(PIXEL_OUTLINE);
            g2.drawString("BLAST", logoX + 3, logoY + 29);
            g2.setColor(MENU_GREEN);
            g2.drawString("BLAST", logoX, logoY + 26);

            g2.setFont(fontTiny);
            g2.setColor(MENU_GREEN_HI);
            g2.drawString("GREEN GARDEN  /  SECTOR A", logoX, logoY + 46);

            // 2. Top-Right Slanted Glassmorphism Utility Tabs (unik, tanpa duplikat menu kiri!)
            int topBtnH = 34;
            int topBtnW = 112;
            int topGap = 10;
            int topStartX = getWidth() - marginX - (topBtnW * 3 + topGap * 2);
            int topY = 30 - (int) ((1f - ease) * 12);

            addAndDrawSlantedTab(g2, new Rectangle(topStartX, topY, topBtnW, topBtnH),
                engine.getSoundEngine().isMuted() ? "SFX: OFF" : "SFX: ON",
                () -> engine.getSoundEngine().toggleMute());
            addAndDrawSlantedTab(g2, new Rectangle(topStartX + topBtnW + topGap, topY, topBtnW, topBtnH),
                "TITLE", () -> {
                    titleIntroElapsed = 0.0;
                    transitionTo(VisualPage.TITLE_INTRO, true);
                });
            addAndDrawSlantedTab(g2, new Rectangle(topStartX + (topBtnW + topGap) * 2, topY, topBtnW, topBtnH),
                "CREDITS", () -> {
                    showingCredits.set(true);
                    transitionTo(VisualPage.CREDITS, false);
                });

            // 3. Left Floating Vertical Stack of Slanted Glassmorphism Menu Buttons
            String[] menuLabels = {
                "START - GREEN GARDEN",
                "MAP MAKER",
                "HOW TO PLAY",
                "BOMBS & POWER-UPS",
                "EXIT"
            };
            String[] menuDescriptions = {
                "Mulai misi Green Garden 14x10. Kalahkan 5 Normal Enemy & Boss Draco, lalu capai Exit.",
                "B03 Map Maker: rancang, validasi, simpan, dan mainkan peta Green Garden kustom 14x10.",
                "Pelajari kontrol gerak, Bomb Kick (B02), aturan blok, dan mekanisme Green Garden.",
                "Kenali Normal, Pumped, dan Remote Bomb serta seluruh 5 jenis Power-Up.",
                "Keluar dari Nangor Blast dan tutup jendela permainan."
            };

            int listX = marginX + slideX;
            int listY = 148;
            int itemW = 312;
            int itemH = 42;
            int itemGap = 14;

            for (int i = 0; i < menuLabels.length; i++) {
                final int idx = i;
                int iy = listY + i * (itemH + itemGap);
                Rectangle bounds = new Rectangle(listX, iy, itemW, itemH);

                if (bounds.contains(mouseX, mouseY)) {
                    menuSelectedIndex = idx;
                }
                boolean isSelected = (menuSelectedIndex == idx);
                addAndDrawSlantedMenuButton(g2, bounds, menuLabels[i], isSelected, () -> activateMenuItem(idx));
            }

            // 4. Bottom Full-Width Slim Glassmorphism Description Bar
            int descW = getWidth() - marginX * 2;
            int descH = 38;
            int descX = marginX;
            int descY = getHeight() - 102 + slideY;

            drawSlantedGlassBar(g2, descX, descY, descW, descH, 10, MENU_GLASS, MENU_GREEN_RIM);

            boolean hasCustomMsg = snapshot.statusMessages() != null && !snapshot.statusMessages().isEmpty();
            String descText = hasCustomMsg
                ? snapshot.statusMessages().get(0)
                : menuDescriptions[Math.max(0, Math.min(menuDescriptions.length - 1, menuSelectedIndex))];

            g2.setFont(fontTiny);
            g2.setColor(hasCustomMsg ? SEMANTIC_WARN : TEXT_PRIMARY);
            FontMetrics fm = g2.getFontMetrics();
            int dTextY = descY + (descH + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(descText, descX + 20, dTextY);

            // 5. Bottom-Left Control Hints
            int hintY = descY + descH + 16;
            drawMiniControl(g2, descX, hintY, "W/S", "SELECT");
            drawMiniControl(g2, descX + 116, hintY, "ENTER", "CONFIRM");
            drawMiniControl(g2, descX + 264, hintY, "ESC", "EXIT");
        }

        private void addAndDrawSlantedMenuButton(
            Graphics2D g2,
            Rectangle bounds,
            String label,
            boolean selected,
            Runnable action
        ) {
            int idx = activeButtons.size();
            activeButtons.add(new UiButton(bounds, label, "", selected, action));
            boolean pressed = (idx == pressedIndex);

            int slant = 12;
            int bx = bounds.x + (selected ? 8 : 0);
            int by = bounds.y + (pressed ? 2 : 0);
            int bw = bounds.width;
            int bh = bounds.height;

            if (selected) {
                // Solid emerald Green Garden highlight bar
                Polygon shadowPoly = slantedRect(bx + 2, by + 3, bw, bh, slant);
                g2.setColor(new Color(0, 0, 0, 125));
                g2.fillPolygon(shadowPoly);

                Polygon poly = slantedRect(bx, by, bw, bh, slant);
                g2.setColor(MENU_GREEN);
                g2.fillPolygon(poly);

                g2.setColor(MENU_GREEN_HI);
                g2.drawLine(bx + slant, by + 1, bx + bw - 2, by + 1);
                g2.setColor(MENU_GREEN_SH);
                g2.drawLine(bx + 1, by + bh - 1, bx + bw - slant, by + bh - 1);
                g2.setColor(PIXEL_OUTLINE);
                g2.drawPolygon(poly);

                g2.setFont(fontBodyBold);
                g2.setColor(ACCENT_INK);
                FontMetrics fm = g2.getFontMetrics();
                int ty = by + (bh + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(label, bx + 22, ty);
            } else {
                // Frosted dark glassmorphism slanted bar dengan rim hijau
                drawSlantedGlassBar(g2, bx, by, bw, bh, slant, MENU_GLASS, MENU_GREEN_RIM);

                g2.setFont(fontSmall);
                g2.setColor(TEXT_PRIMARY);
                FontMetrics fm = g2.getFontMetrics();
                int ty = by + (bh + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(label, bx + 22, ty);
            }
        }

        private void addAndDrawSlantedTab(
            Graphics2D g2,
            Rectangle bounds,
            String label,
            Runnable action
        ) {
            int idx = activeButtons.size();
            activeButtons.add(new UiButton(bounds, label, "", false, action));
            boolean hovered = (idx == hoverIndex);
            boolean pressed = (idx == pressedIndex);

            int slant = 10;
            int bx = bounds.x;
            int by = bounds.y + (pressed ? 2 : 0);
            int bw = bounds.width;
            int bh = bounds.height;

            Color fill = hovered ? MENU_GLASS_HOVER : MENU_GLASS;
            Color rim = hovered ? MENU_GREEN : MENU_GREEN_RIM;
            drawSlantedGlassBar(g2, bx, by, bw, bh, slant, fill, rim);

            g2.setFont(fontTiny);
            g2.setColor(hovered ? MENU_GREEN_HI : TEXT_PRIMARY);
            drawCenteredString(g2, label, bx, by, bw, bh);
        }

        private void drawSlantedGlassBar(
            Graphics2D g2,
            int x,
            int y,
            int w,
            int h,
            int slant,
            Color tint,
            Color rimColor
        ) {
            Polygon poly = slantedRect(x, y, w, h, slant);

            // Soft drop shadow
            g2.setColor(new Color(0, 0, 0, 80));
            g2.fillPolygon(slantedRect(x + 2, y + 3, w, h, slant));

            // Real blurred frosted backdrop clipped to parallelogram
            Graphics2D clipped = (Graphics2D) g2.create();
            try {
                clipped.setClip(poly);
                backdrop.paintBlurredRegion(clipped, x, y, w, h, getWidth(), getHeight());
                clipped.setColor(tint);
                clipped.fillPolygon(poly);

                // Top glass sheen
                GradientPaint sheen = new GradientPaint(x, y, GLASS_SHEEN_TOP, x, y + h / 2, GLASS_SHEEN_BOT);
                clipped.setPaint(sheen);
                clipped.fillRect(x, y, w, Math.max(6, h / 2));
            } finally {
                clipped.dispose();
            }

            // Crisp rim border
            g2.setColor(rimColor);
            g2.drawPolygon(poly);
        }

        private Polygon slantedRect(int x, int y, int w, int h, int slant) {
            Polygon p = new Polygon();
            p.addPoint(x + slant, y);
            p.addPoint(x + w, y);
            p.addPoint(x + w - slant, y + h);
            p.addPoint(x, y + h);
            return p;
        }

        private void drawInteractiveAssetBadge(
            Graphics2D g2,
            int x,
            int y,
            int w,
            BufferedImage img,
            String label,
            String detail
        ) {
            Rectangle rect = new Rectangle(x, y, w, 46);
            boolean hovered = rect.contains(mouseX, mouseY);
            drawGlassCard(g2, x, y, w, 46, hovered);
            if (img != null) {
                g2.drawImage(img, x + 7, y + 7, 32, 32, null);
            }
            g2.setFont(fontTiny);
            g2.setColor(hovered ? ACCENT_HILITE : TEXT_PRIMARY);
            g2.drawString(label, x + 46, y + 27);
            hoverZones.add(new HoverZone(rect, label, detail));
        }

        // ==================== HOW TO PLAY (INTERACTIVE TABS + GLASSMORPHISM) ====================

        private void drawHowToPlayScreen(Graphics2D g2, float ease) {
            int slideY = (int) ((1f - ease) * 16);
            int cardX = 56;
            int cardY = 36 + slideY;
            int cardW = getWidth() - 112;
            int cardH = getHeight() - 80;
            drawGlassPanel(g2, cardX, cardY, cardW, cardH, GLASS_PANEL_TINT);

            int padX = cardX + 28;
            int innerW = cardW - 56;
            int y = cardY + 40;

            g2.setFont(fontDisplay);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("CARA BERMAIN", padX, y);

            g2.setFont(fontTiny);
            g2.setColor(ACCENT);
            g2.drawString("Green Garden  /  14x10  /  300 detik", padX, y + 20);

            // Interactive 3-Tab Switcher
            int tabY = y + 36;
            int tabW = (innerW - 16) / 3;
            String[] tabLabels = {"Kontrol", "Aturan & Blok", "Bom & Item"};
            for (int i = 0; i < 3; i++) {
                final int tabIdx = i;
                Rectangle tb = new Rectangle(padX + i * (tabW + 8), tabY, tabW, 38);
                boolean selected = (howToPlayTab == i);
                addAndDrawPixelButton(g2, tb, tabLabels[i], String.valueOf(i + 1), selected, () -> {
                    howToPlayTab = tabIdx;
                    tabAnimProgress = 0f;
                });
            }

            // Tab content area with slide-in animation
            int contentY = tabY + 52;
            int contentH = cardH - 224;
            int tabSlide = (int) ((1f - easeOutCubic(tabAnimProgress)) * 12);
            drawGlassCard(g2, padX, contentY + tabSlide, innerW, contentH, false);

            int cx = padX + 20;
            int cy = contentY + 28 + tabSlide;

            if (howToPlayTab == 0) {
                g2.setFont(fontBodyBold);
                g2.setColor(TEXT_PRIMARY);
                g2.drawString("Kontrol Keyboard & Mouse", cx, cy);

                int rowY = cy + 34;
                drawControlRow(g2, cx, rowY, "WASD / PANAH", "Bergerak 4 arah (atas, bawah, kiri, kanan)");
                drawControlRow(g2, cx, rowY + 38, "B / SPASI", "Pasang bom pada posisi Deeper");
                drawControlRow(g2, cx, rowY + 76, "E / KLIK HUD", "Ganti tipe bom (Normal / Pumped / Remote)");
                drawControlRow(g2, cx, rowY + 114, "Q", "Ledakkan seluruh Remote Bomb aktif");
                drawControlRow(g2, cx, rowY + 152, "P / ESC", "Jeda permainan (Pause)");
            } else if (howToPlayTab == 1) {
                g2.setFont(fontBodyBold);
                g2.setColor(TEXT_PRIMARY);
                g2.drawString("Aturan Misi & Jenis Blok Green Garden", cx, cy);

                String[] rules = {
                    "Kalahkan 5 Normal Enemy (E) dan Boss Draco (B), lalu masuk ke Exit (X).",
                    "Indestructible Block (#): tidak dapat dihancurkan, menghentikan ledakan.",
                    "Destructible Block (D): hancur oleh semua bom, 30% drop Power-Up.",
                    "Reinforced Block (R): batu kuno khas Green Garden, hanya hancur oleh Pumped Bomb.",
                    "Boss Draco punya 8 HP (2 fase) dan hanya bisa dilukai saat dalam kondisi rentan."
                };
                g2.setFont(fontTiny);
                int ry = cy + 34;
                for (String rule : rules) {
                    g2.setColor(ACCENT);
                    g2.fillRect(cx, ry - 7, 6, 6);
                    g2.setColor(TEXT_SECONDARY);
                    g2.drawString(rule, cx + 16, ry);
                    ry += 34;
                }
            } else {
                g2.setFont(fontBodyBold);
                g2.setColor(TEXT_PRIMARY);
                g2.drawString("Jenis Bom & 5 Power-Up", cx, cy);

                int by = cy + 20;
                int bw = (innerW - 60) / 3;
                drawInteractiveAssetBadge(g2, cx, by, bw,
                    atlas.forTileSymbol('o', false, animTick),
                    "Normal (3s)", "Bom standar. Fuse 3 detik, 1 damage Boss.");
                drawInteractiveAssetBadge(g2, cx + bw + 10, by, bw,
                    atlas.forTileSymbol('O', false, animTick),
                    "Pumped (4.5s)", "Jangkauan +2 tile, hancurkan Batu R, 2 damage Boss.");
                drawInteractiveAssetBadge(g2, cx + (bw + 10) * 2, by, bw,
                    atlas.forTileSymbol('@', false, animTick),
                    "Remote (Q)", "Aktif setelah dapat Remote Detonator.");

                int puY = by + 70;
                int bob = ((animTick / 6) % 2 == 0) ? 0 : -2;
                int pw = (innerW - 56) / 3;
                drawInteractiveAssetBadge(g2, cx, puY + bob, pw, atlas.get("powerup_bomb"),
                    "Bomb Up", "Tambah kapasitas bom aktif +1 (maks 3).");
                drawInteractiveAssetBadge(g2, cx + pw + 8, puY + bob, pw, atlas.get("powerup_fire"),
                    "Fire Up", "Tambah jangkauan ledakan +1 tile (maks 5).");
                drawInteractiveAssetBadge(g2, cx + (pw + 8) * 2, puY + bob, pw, atlas.get("powerup_speed"),
                    "Speed Up", "Tambah kecepatan gerak +50% (maks +100%).");
                drawInteractiveAssetBadge(g2, cx, puY + 56 + bob, pw, atlas.get("powerup_remote"),
                    "Remote", "Membuka kemampuan menggunakan Remote Bomb.");
                drawInteractiveAssetBadge(g2, cx + pw + 8, puY + 56 + bob, pw, atlas.get("powerup_heart"),
                    "Heart", "Tambah 1 nyawa player (maks 5).");
            }

            // Back button
            addAndDrawPixelButton(g2, new Rectangle(padX, cardY + cardH - 58, 240, 42),
                "Kembali ke menu", "ESC", false, () -> {
                    showingHowToPlay.set(false);
                    transitionTo(VisualPage.MENU, false);
                });
        }

        // ==================== B03 MAP MAKER SCREEN ====================

        private boolean isInsideEditorGrid(int mx, int my) {
            return mx >= PAD && mx < PAD + ARENA_W && my >= PAD && my < PAD + ARENA_H;
        }

        private void paintEditorCellAt(int mx, int my, char symbol) {
            if (editorGrid == null) {
                return;
            }
            int col = (mx - PAD) / TILE_SIZE;
            int row = (my - PAD) / TILE_SIZE;
            if (col < 0 || col >= GRID_COLS || row < 0 || row >= GRID_ROWS) {
                return;
            }
            // Pastikan tepat 1 P, B, X jika user menggambar simbol unik tersebut
            if (symbol == 'P' || symbol == 'B' || symbol == 'X') {
                for (int y = 0; y < GRID_ROWS; y++) {
                    for (int x = 0; x < GRID_COLS; x++) {
                        if (editorGrid[y][x] == symbol) {
                            editorGrid[y][x] = '.';
                        }
                    }
                }
            }
            editorGrid[row][col] = symbol;
        }

        private void drawMapMakerScreen(Graphics2D g2, float ease) {
            if (editorGrid == null) {
                editorGrid = mapMakerService.loadCustomOrDefaultGrid();
            }

            g2.setColor(new Color(0x0B, 0x10, 0x0D, 155));
            g2.fillRect(0, 0, getWidth(), getHeight());

            // 1. Left: Interactive 14x10 Pixel Grid
            drawGlassPanel(g2, PAD - 6, PAD - 6, ARENA_W + 12, ARENA_H + 12, GLASS_PANEL_TINT);
            BufferedImage floorImg = atlas.get("floor");

            int countP = 0, countE = 0, countB = 0, countX = 0;
            for (int y = 0; y < GRID_ROWS; y++) {
                for (int x = 0; x < GRID_COLS; x++) {
                    int px = PAD + x * TILE_SIZE;
                    int py = PAD + y * TILE_SIZE;
                    if (floorImg != null) {
                        g2.drawImage(floorImg, px, py, TILE_SIZE, TILE_SIZE, null);
                    }
                    char sym = editorGrid[y][x];
                    if (sym == 'P') countP++;
                    else if (sym == 'E') countE++;
                    else if (sym == 'B') countB++;
                    else if (sym == 'X') countX++;

                    if (sym != '.') {
                        BufferedImage sp = (sym == 'P')
                            ? atlas.playerFrame(Direction.DOWN, false, (animTick / 9) % 2)
                            : atlas.forTileSymbol(sym, false, animTick);
                        if (sp != null) {
                            g2.drawImage(sp, px, py, TILE_SIZE, TILE_SIZE, null);
                        }
                    }
                    // Subtle pixel grid line
                    g2.setColor(new Color(255, 255, 255, 18));
                    g2.drawRect(px, py, TILE_SIZE, TILE_SIZE);
                }
            }

            // Hover tile reticle
            if (isInsideEditorGrid(mouseX, mouseY)) {
                int hc = (mouseX - PAD) / TILE_SIZE;
                int hr = (mouseY - PAD) / TILE_SIZE;
                g2.setColor(MENU_GREEN_HI);
                g2.drawRect(PAD + hc * TILE_SIZE + 1, PAD + hr * TILE_SIZE + 1, TILE_SIZE - 2, TILE_SIZE - 2);
                g2.drawRect(PAD + hc * TILE_SIZE + 2, PAD + hr * TILE_SIZE + 2, TILE_SIZE - 4, TILE_SIZE - 4);
            }

            // 2. Bottom Status Bar
            int statusY = PAD + ARENA_H + 16;
            drawGlassPanel(g2, PAD, statusY, ARENA_W, STATUS_H, GLASS_PANEL_TINT);
            g2.setColor(editorMessageError ? SEMANTIC_DANGER : MENU_GREEN);
            g2.fillRect(PAD + 14, statusY + 19, 6, 6);
            g2.setFont(fontTiny);
            g2.setColor(editorMessageError ? SEMANTIC_DANGER_HI : TEXT_PRIMARY);
            g2.drawString(editorMessage, PAD + 28, statusY + 26);

            // 3. Right Sidebar: Brush Palette + Actions
            int sideX = PAD + ARENA_W + GAP;
            int sideY = PAD;
            int sideH = ARENA_H + 16 + STATUS_H;
            drawGlassPanel(g2, sideX, sideY, SIDEBAR_W, sideH, GLASS_PANEL_TINT);

            int ix = sideX + 16;
            int iw = SIDEBAR_W - 32;
            g2.setFont(fontTitle);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("Map Maker", ix, sideY + 26);

            // Entity count summary
            boolean countsOk = (countP == 1 && countE == 5 && countB == 1 && countX == 1);
            g2.setFont(fontTiny);
            g2.setColor(countsOk ? MENU_GREEN_HI : SEMANTIC_WARN);
            g2.drawString(String.format("P:%d/1  E:%d/5  B:%d/1  X:%d/1", countP, countE, countB, countX),
                ix, sideY + 46);

            // 8 Brush Buttons (2 cols x 4 rows)
            char[] brushChars = {'.', '#', 'D', 'R', 'P', 'E', 'B', 'X'};
            String[] brushNames = {"Floor", "Wall #", "Destr D", "Reinf R", "Player", "Enemy", "Boss", "Exit"};
            int bw = (iw - 8) / 2;
            int bh = 42;
            int by0 = sideY + 60;
            for (int i = 0; i < brushChars.length; i++) {
                final char ch = brushChars[i];
                int col = i % 2;
                int row = i / 2;
                int bx = ix + col * (bw + 8);
                int by = by0 + row * (bh + 8);
                Rectangle rect = new Rectangle(bx, by, bw, bh);
                boolean sel = (editorBrush == ch);

                int btnIdx = activeButtons.size();
                activeButtons.add(new UiButton(rect, brushNames[i], "", sel, () -> {
                    editorBrush = ch;
                    engine.getSoundEngine().play(RetroSoundEngine.Sound.MENU_MOVE);
                }));
                boolean hov = (btnIdx == hoverIndex);

                Color fill = sel ? new Color(0x6E, 0xC4, 0x62, 85)
                    : (hov ? GLASS_CARD_HOVER : GLASS_CARD_TINT);
                Color hi = sel ? MENU_GREEN_HI : (hov ? GLASS_RIM_HI : PIXEL_HILITE);
                drawPixelBox(g2, bx, by, bw, bh, fill, PIXEL_OUTLINE, hi, PIXEL_SHADOW);

                BufferedImage icon = (ch == '.') ? atlas.get("floor")
                    : (ch == 'P' ? atlas.playerFrame(Direction.DOWN, false, 0) : atlas.forTileSymbol(ch, false, animTick));
                if (icon != null) {
                    g2.drawImage(icon, bx + 6, by + 7, 28, 28, null);
                }
                g2.setFont(fontTiny);
                g2.setColor(sel ? MENU_GREEN_HI : TEXT_PRIMARY);
                g2.drawString(brushNames[i], bx + 40, by + 25);
            }

            // Action Buttons
            int actY = by0 + 4 * (bh + 8) + 12;
            addAndDrawPixelButton(g2, new Rectangle(ix, actY, iw, 40),
                "Play Custom Map", "GO", true, () -> {
                    try {
                        ValidatedMapData data = mapMakerService.saveCustomMap(editorGrid);
                        showingMapMaker.set(false);
                        engine.getSoundEngine().play(RetroSoundEngine.Sound.MENU_CONFIRM);
                        triggerStartWithLoading(() -> engine.startCustomMap(data));
                    } catch (InvalidMapException ex) {
                        editorMessage = "Tidak valid: " + ex.getMessage();
                        editorMessageError = true;
                        engine.getSoundEngine().play(RetroSoundEngine.Sound.PLAYER_HURT);
                    }
                });

            int halfW = (iw - 8) / 2;
            addAndDrawCompactButton(g2, new Rectangle(ix, actY + 48, halfW, 34), "VALIDATE", false, () -> {
                try {
                    mapMakerService.validate(editorGrid);
                    editorMessage = "Map 14x10 valid! Siap disimpan atau dimainkan.";
                    editorMessageError = false;
                    engine.getSoundEngine().play(RetroSoundEngine.Sound.POWERUP);
                } catch (InvalidMapException ex) {
                    editorMessage = "Error: " + ex.getMessage();
                    editorMessageError = true;
                    engine.getSoundEngine().play(RetroSoundEngine.Sound.PLAYER_HURT);
                }
            });
            addAndDrawCompactButton(g2, new Rectangle(ix + halfW + 8, actY + 48, halfW, 34), "SAVE", false, () -> {
                try {
                    mapMakerService.saveCustomMap(editorGrid);
                    editorMessage = "Tersimpan ke config/custom_map.txt!";
                    editorMessageError = false;
                    engine.getSoundEngine().play(RetroSoundEngine.Sound.MENU_CONFIRM);
                } catch (InvalidMapException ex) {
                    editorMessage = "Gagal simpan: " + ex.getMessage();
                    editorMessageError = true;
                }
            });

            addAndDrawCompactButton(g2, new Rectangle(ix, actY + 90, halfW, 34), "LOAD", false, () -> {
                editorGrid = mapMakerService.loadCustomOrDefaultGrid();
                editorMessage = mapMakerService.hasCustomMap()
                    ? "Memuat config/custom_map.txt."
                    : "Belum ada custom map, memuat Green Garden default.";
                editorMessageError = false;
            });
            addAndDrawCompactButton(g2, new Rectangle(ix + halfW + 8, actY + 90, halfW, 34), "RESET", false, () -> {
                editorGrid = mapMakerService.loadDefaultGrid();
                editorMessage = "Grid dikembalikan ke layout baku Green Garden.";
                editorMessageError = false;
            });

            addAndDrawCompactButton(g2, new Rectangle(ix, actY + 132, iw, 34), "KEMBALI KE MENU (ESC)", false, () -> {
                showingMapMaker.set(false);
                transitionTo(VisualPage.MENU, false);
            });
        }

        // ==================== PLAYING SCREEN ====================

        private void drawPlayingScreen(Graphics2D g2, GameSnapshot snapshot, float ease) {
            int shakeX = 0;
            int shakeY = 0;
            if (shakeTimer > 0) {
                int mag = (int) Math.ceil(shakeTimer * 18.0);
                shakeX = ((animTick % 2 == 0) ? mag : -mag);
                shakeY = (((animTick / 2) % 2 == 0) ? mag / 2 : -mag / 2);
            }
            int arenaX = PAD + shakeX;
            int arenaY = PAD + shakeY;

            // Dim background slightly so the active 14x10 pixel arena pops sharply
            g2.setColor(new Color(0x0B, 0x10, 0x0D, 145));
            g2.fillRect(0, 0, getWidth(), getHeight());

            // Glassmorphism frame around the crisp 14x10 pixel arena
            drawGlassPanel(g2, arenaX - 6, arenaY - 6, ARENA_W + 12, ARENA_H + 12, GLASS_PANEL_TINT);
            drawArenaGrid(g2, snapshot, arenaX, arenaY);

            // Render BXX explosion spark particles above arena
            for (Spark s : sparks) {
                int alpha = Math.max(0, Math.min(255, (int) ((s.life / s.maxLife) * 255)));
                g2.setColor(new Color(s.color.getRed(), s.color.getGreen(), s.color.getBlue(), alpha));
                g2.fillRect((int) s.x - 2, (int) s.y - 2, 4, 4);
            }

            // Glass status bar below arena
            int statusY = arenaY + ARENA_H + 16;
            drawGlassPanel(g2, arenaX, statusY, ARENA_W, STATUS_H, GLASS_PANEL_TINT);
            g2.setColor(ACCENT);
            g2.fillRect(arenaX + 14, statusY + 19, 6, 6);

            String statusText = (snapshot.statusMessages() != null && !snapshot.statusMessages().isEmpty())
                ? snapshot.statusMessages().get(0)
                : "Kalahkan semua musuh dan capai Exit";
            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(statusText, arenaX + 28, statusY + 26);

            // Right Glassmorphism Interactive HUD Sidebar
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
            boolean playerBlinkHide = engine.isPlayerInvulnerable() && ((animTick / 2) % 2 == 1);

            int currentExplosions = 0;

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
                    if (symbol == '*') {
                        currentExplosions++;
                        if (lastExplosionTileCount == 0) {
                            spawnExplosionSparks(x, y);
                        }
                    }
                    if (symbol != '.') {
                        BufferedImage sprite;
                        int dy = 0;
                        if (symbol == 'P') {
                            if (playerBlinkHide) {
                                continue;
                            }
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

                    if (warnings != null && warnings.contains(new Position(x, y)) && symbol != '#') {
                        if (warningImg != null) {
                            g2.drawImage(warningImg, px, py, TILE_SIZE, TILE_SIZE, null);
                        }
                    }
                }
            }

            if (currentExplosions > lastExplosionTileCount) {
                shakeTimer = 0.18;
            }
            lastExplosionTileCount = currentExplosions;
        }

        private void drawFallbackTile(Graphics2D g2, char symbol, int px, int py) {
            drawPixelBox(g2, px + 4, py + 4, TILE_SIZE - 8, TILE_SIZE - 8,
                GLASS_CARD_TINT, PIXEL_OUTLINE, PIXEL_HILITE, PIXEL_SHADOW);
            g2.setFont(fontTitle);
            g2.setColor(TEXT_PRIMARY);
            drawCenteredString(g2, String.valueOf(symbol), px, py, TILE_SIZE, TILE_SIZE);
        }

        private void drawSidebarHud(Graphics2D g2, GameSnapshot snapshot, int x, int y, int w, int h) {
            drawGlassPanel(g2, x, y, w, h, GLASS_PANEL_TINT);

            int innerX = x + 16;
            int innerW = w - 32;
            int curY = y + 26;

            // Header + clickable Pause button
            g2.setFont(fontTitle);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("Green Garden", innerX, curY);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Nangor Blast", innerX, curY + 16);

            addAndDrawCompactButton(g2, new Rectangle(innerX + innerW - 122, y + 14, 52, 28),
                engine.getSoundEngine().isMuted() ? "MUTE" : "SFX", false,
                () -> engine.getSoundEngine().toggleMute());
            addAndDrawCompactButton(g2, new Rectangle(innerX + innerW - 64, y + 14, 64, 28),
                "PAUSE", false, () -> engine.enqueueCommand(Game::togglePause));

            // Time & Score glass cards (+ BXX Combo badge)
            curY += 28;
            int halfW = (innerW - 10) / 2;
            drawStatCard(g2, innerX, curY, halfW, 62, "Waktu",
                formatTime(snapshot.remainingSeconds()),
                snapshot.remainingSeconds() <= 30 ? SEMANTIC_DANGER : TEXT_PRIMARY);
            int combo = engine.getComboStreak();
            String scoreLabel = combo >= 2 ? ("Skor " + combo + "x") : "Skor";
            drawStatCard(g2, innerX + halfW + 10, curY, halfW, 62, scoreLabel,
                String.valueOf(snapshot.score()), combo >= 2 ? MENU_GREEN_HI : TEXT_PRIMARY);

            // Lives glass card
            curY += 72;
            drawGlassCard(g2, innerX, curY, innerW, 54, false);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Nyawa", innerX + 12, curY + 18);

            BufferedImage heartImg = atlas.get("powerup_heart");
            int maxDisplayLives = Math.max(3, Math.min(5, snapshot.lives()));
            for (int i = 0; i < maxDisplayLives; i++) {
                int hx = innerX + 12 + i * 26;
                int hy = curY + 24;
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
            g2.drawString(livesText, innerX + innerW - 12 - fm.stringWidth(livesText), curY + 40);

            // Interactive Bomb Selector (klik langsung untuk ganti bom!)
            curY += 64;
            drawGlassCard(g2, innerX, curY, innerW, 96, false);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Pilih bom (klik / E)", innerX + 12, curY + 18);

            BombType selected = snapshot.selectedBombType() != null ? snapshot.selectedBombType() : BombType.NORMAL;
            int slotW = (innerW - 24 - 12) / 3;
            int slotY = curY + 26;
            BombType[] types = {BombType.NORMAL, BombType.PUMPED, BombType.REMOTE};
            String[] shortLabels = {"Normal", "Pumped", "Remote"};
            for (int i = 0; i < 3; i++) {
                final BombType bt = types[i];
                int sx = innerX + 12 + i * (slotW + 6);
                Rectangle slotRect = new Rectangle(sx, slotY, slotW, 60);
                boolean isSel = (selected == bt);
                boolean locked = (bt == BombType.REMOTE && !snapshot.remoteUnlocked());

                int btnIdx = activeButtons.size();
                activeButtons.add(new UiButton(slotRect, shortLabels[i], "", isSel,
                    () -> engine.enqueueCommand(g -> g.selectBombType(bt))));
                boolean hov = (btnIdx == hoverIndex);

                Color fill = isSel
                    ? new Color(0x95, 0xBD, 0x62, 65)
                    : (hov ? GLASS_CARD_HOVER : new Color(0x13, 0x1A, 0x16, 170));
                Color hi = isSel ? ACCENT_HILITE : (hov ? GLASS_RIM_HI : PIXEL_HILITE);
                drawPixelBox(g2, sx, slotY, slotW, 60, fill, PIXEL_OUTLINE, hi, PIXEL_SHADOW);

                BufferedImage bImg = atlas.forBombType(bt, animTick);
                if (bImg != null) {
                    if (locked) {
                        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
                    }
                    g2.drawImage(bImg, sx + (slotW - 30) / 2, slotY + 6, 30, 30, null);
                    g2.setComposite(AlphaComposite.SrcOver);
                }

                g2.setFont(fontTiny);
                g2.setColor(isSel ? ACCENT_HILITE : (locked ? TEXT_MUTED : TEXT_SECONDARY));
                drawCenteredString(g2, shortLabels[i], sx, slotY + 38, slotW, 18);
            }

            // Boss Draco segmented pixel HP card
            curY += 106;
            drawGlassCard(g2, innerX, curY, innerW, 74, false);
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

            int maxHp = 8;
            int hp = Math.max(0, Math.min(maxHp, snapshot.bossHealth()));
            int barX = innerX + 12;
            int barY = curY + 28;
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
            g2.drawString(hp + " / " + maxHp + " HP", barX, curY + 62);

            // Compact Controls
            curY += 88;
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Kontrol cepat", innerX, curY);

            int kcY = curY + 12;
            drawMiniControl(g2, innerX, kcY, "WASD", "Gerak");
            drawMiniControl(g2, innerX + 138, kcY, "B", "Bom");
            drawMiniControl(g2, innerX, kcY + 26, "E", "Tipe");
            drawMiniControl(g2, innerX + 138, kcY + 26, "Q", "Remote");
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
            drawGlassCard(g2, x, y, w, h, false);
            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString(label, x + 12, y + 18);

            g2.setFont(fontStatLg);
            g2.setColor(valueColor);
            g2.drawString(value, x + 12, y + 48);
        }

        // ==================== OVERLAYS (PAUSED / WIN / LOSE) ====================

        private void drawPausedOverlay(Graphics2D g2, GameSnapshot snapshot, float ease) {
            int alpha = (int) (ease * 175);
            g2.setColor(new Color(8, 13, 11, alpha));
            g2.fillRect(0, 0, getWidth(), getHeight());

            int modalW = 392;
            int modalH = 308;
            int mx = (getWidth() - modalW) / 2;
            int my = (getHeight() - modalH) / 2 + (int) ((1f - ease) * 20);
            drawGlassPanel(g2, mx, my, modalW, modalH, new Color(0x16, 0x22, 0x1C, 215));

            int pad = mx + 24;
            int btnW = modalW - 48;
            g2.setFont(fontDisplay);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString("PAUSED", pad, my + 48);

            g2.setFont(fontSmall);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString("Skor " + snapshot.score() + "  /  " + formatTime(snapshot.remainingSeconds()),
                pad, my + 74);

            addAndDrawPixelButton(g2, new Rectangle(pad, my + 102, btnW, 44),
                "Lanjutkan", "P", true, () -> engine.enqueueCommand(Game::togglePause));
            addAndDrawPixelButton(g2, new Rectangle(pad, my + 158, btnW, 44),
                "Mulai ulang", "R", false,
                () -> triggerStartWithLoading(() -> engine.enqueueCommand(Game::restart)));
            addAndDrawPixelButton(g2, new Rectangle(pad, my + 214, btnW, 44),
                "Menu utama", "M", false, () -> {
                    showingHowToPlay.set(false);
                    engine.returnToMenu();
                });
        }

        private void drawEndOverlay(Graphics2D g2, GameSnapshot snapshot, boolean isWin, float ease) {
            int alpha = (int) (ease * 185);
            g2.setColor(new Color(8, 13, 11, alpha));
            g2.fillRect(0, 0, getWidth(), getHeight());

            int modalW = 436;
            int modalH = 344;
            int mx = (getWidth() - modalW) / 2;
            int my = (getHeight() - modalH) / 2 + (int) ((1f - ease) * 20);
            drawGlassPanel(g2, mx, my, modalW, modalH, new Color(0x16, 0x22, 0x1C, 220));

            int pad = mx + 24;
            int btnW = modalW - 48;

            g2.setFont(fontSmall);
            g2.setColor(isWin ? ACCENT : SEMANTIC_DANGER);
            g2.drawString(isWin ? "Misi selesai" : "Misi gagal", pad, my + 34);

            g2.setFont(fontDisplay);
            g2.setColor(TEXT_PRIMARY);
            g2.drawString(isWin ? "VICTORY" : "GAME OVER", pad, my + 68);

            drawGlassCard(g2, pad, my + 88, btnW, 68, false);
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

            addAndDrawPixelButton(g2, new Rectangle(pad, my + 178, btnW, 44),
                "Main lagi", "R", true,
                () -> triggerStartWithLoading(() -> engine.enqueueCommand(Game::restart)));
            addAndDrawPixelButton(g2, new Rectangle(pad, my + 234, btnW, 44),
                "Menu utama", "M", false, () -> {
                    showingHowToPlay.set(false);
                    engine.returnToMenu();
                });

            g2.setFont(fontTiny);
            g2.setColor(TEXT_MUTED);
            g2.drawString("Tekan ESC untuk keluar", pad, my + 312);
        }

        // ==================== TOOLTIP & PAGE TRANSITION ====================

        private void drawActiveHoverTooltip(Graphics2D g2) {
            if (mouseX < 0 || mouseY < 0) {
                return;
            }
            for (HoverZone zone : hoverZones) {
                if (zone.bounds().contains(mouseX, mouseY)) {
                    g2.setFont(fontTiny);
                    FontMetrics fm = g2.getFontMetrics();
                    int tw = Math.max(fm.stringWidth(zone.title()), fm.stringWidth(zone.detail())) + 24;
                    int th = 48;
                    int tx = Math.min(getWidth() - tw - 12, mouseX + 14);
                    int ty = Math.max(12, mouseY - th - 10);

                    drawGlassPanel(g2, tx, ty, tw, th, new Color(0x11, 0x1A, 0x15, 225));
                    g2.setFont(fontSmall);
                    g2.setColor(ACCENT_HILITE);
                    g2.drawString(zone.title(), tx + 12, ty + 19);
                    g2.setFont(fontTiny);
                    g2.setColor(TEXT_SECONDARY);
                    g2.drawString(zone.detail(), tx + 12, ty + 37);
                    break;
                }
            }
        }

        /**
         * Animasi tirai pixel (stepped pixel stripes wipe) saat transisi antar halaman utama.
         */
        private void drawPixelCurtainTransition(Graphics2D g2, float progress) {
            float eased = easeOutCubic(progress);
            int stripes = 12;
            int stripeH = (getHeight() + stripes - 1) / stripes;
            g2.setColor(new Color(0x0D, 0x13, 0x10, (int) ((1f - eased) * 235)));
            for (int i = 0; i < stripes; i++) {
                float local = Math.max(0f, Math.min(1f, eased * 1.35f - (i * 0.03f)));
                int coverW = (int) ((1f - local) * getWidth());
                if (coverW > 0) {
                    int sx = (i % 2 == 0) ? 0 : (getWidth() - coverW);
                    g2.fillRect(sx, i * stripeH, coverW, stripeH);
                }
            }
        }

        // ==================== GLASSMORPHISM + PIXEL PRIMITIVES ====================

        /**
         * Panel Glassmorphism bergaya pixel: mengambil potongan background yang di-blur,
         * melapisi tint kaca buram + kilau atas (specular sheen) + rim pixel bercahaya halus.
         */
        private void drawGlassPanel(Graphics2D g2, int x, int y, int w, int h, Color tint) {
            // Soft outer elevation shadow
            g2.setColor(new Color(0, 0, 0, 72));
            g2.fillRect(x + 4, y + 6, w - 4, h - 2);

            // Real blurred frosted backdrop inside the panel
            backdrop.paintBlurredRegion(g2, x + 2, y + 2, w - 4, h - 4, getWidth(), getHeight());

            // Translucent glass tint
            g2.setColor(tint);
            g2.fillRect(x + 2, y + 2, w - 4, h - 4);

            // Top-to-bottom subtle frosted glass sheen
            GradientPaint sheen = new GradientPaint(x, y, GLASS_SHEEN_TOP, x, y + h / 2, GLASS_SHEEN_BOT);
            g2.setPaint(sheen);
            g2.fillRect(x + 2, y + 2, w - 4, Math.max(8, h / 2));

            // Pixel notched outline & luminous glass rim
            g2.setColor(PIXEL_OUTLINE);
            g2.fillRect(x + 2, y, w - 4, 2);
            g2.fillRect(x + 2, y + h - 2, w - 4, 2);
            g2.fillRect(x, y + 2, 2, h - 4);
            g2.fillRect(x + w - 2, y + 2, 2, h - 4);

            g2.setColor(GLASS_RIM_HI);
            g2.fillRect(x + 4, y + 2, w - 8, 2);
            g2.fillRect(x + 2, y + 4, 2, h - 8);

            g2.setColor(GLASS_RIM_LO);
            g2.fillRect(x + 4, y + h - 4, w - 8, 2);
            g2.fillRect(x + w - 4, y + 4, 2, h - 8);
        }

        private void drawGlassCard(Graphics2D g2, int x, int y, int w, int h, boolean hovered) {
            Color fill = hovered ? GLASS_CARD_HOVER : GLASS_CARD_TINT;
            Color rimHi = hovered ? ACCENT_HILITE : GLASS_RIM_HI;
            drawPixelBox(g2, x, y, w, h, fill, PIXEL_OUTLINE, rimHi, GLASS_RIM_LO);
            g2.setColor(new Color(255, 255, 255, hovered ? 22 : 12));
            g2.fillRect(x + 4, y + 4, w - 8, Math.max(4, h / 3));
        }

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
            g2.setColor(outline);
            g2.fillRect(x + 2, y, w - 4, h);
            g2.fillRect(x, y + 2, w, h - 4);

            g2.setColor(fill);
            g2.fillRect(x + 2, y + 2, w - 4, h - 4);

            if (hilite != null) {
                g2.setColor(hilite);
                g2.fillRect(x + 4, y + 2, w - 8, 2);
                g2.fillRect(x + 2, y + 4, 2, h - 8);
            }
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
                : (hovered ? GLASS_CARD_HOVER : GLASS_CARD_TINT);
            Color hi = primary
                ? ACCENT_HILITE
                : (hovered ? ACCENT_HILITE : GLASS_RIM_HI);
            Color sh = primary ? ACCENT_SHADOW : PIXEL_SHADOW;
            Color fg = primary ? ACCENT_INK : TEXT_PRIMARY;

            if (!pressed) {
                g2.setColor(new Color(0, 0, 0, 110));
                g2.fillRect(bx + 2, by + bh, bw - 4, 3);
            }

            drawPixelBox(g2, bx, by, bw, bh, fill, PIXEL_OUTLINE, hi, sh);

            // Subtle top glass sheen on button
            g2.setColor(new Color(255, 255, 255, primary ? 30 : (hovered ? 26 : 14)));
            g2.fillRect(bx + 4, by + 4, bw - 8, bh / 3);

            // Animated pixel arrow '>' when hovered
            int textStartX = bx + 16;
            if (hovered) {
                int arrowNudge = ((animTick / 6) % 2 == 0) ? 0 : 2;
                g2.setFont(fontBodyBold);
                g2.setColor(primary ? ACCENT_INK : ACCENT_HILITE);
                FontMetrics fmA = g2.getFontMetrics();
                int ay = by + (bh + fmA.getAscent() - fmA.getDescent()) / 2;
                g2.drawString(">", bx + 12 + arrowNudge, ay);
                textStartX = bx + 28;
            }

            g2.setFont(fontBodyBold);
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            int textY = by + (bh + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(label, textStartX, textY);

            if (keycap != null && !keycap.isEmpty()) {
                drawPixelKeycap(g2, bx + bw - 14, by + bh / 2, keycap, primary);
            }
        }

        private void addAndDrawCompactButton(
            Graphics2D g2,
            Rectangle bounds,
            String label,
            boolean primary,
            Runnable action
        ) {
            int idx = activeButtons.size();
            activeButtons.add(new UiButton(bounds, label, "", primary, action));
            boolean hovered = (idx == hoverIndex);
            Color fill = hovered ? GLASS_CARD_HOVER : BG_KEYCAP;
            Color hi = hovered ? ACCENT_HILITE : GLASS_RIM_HI;
            drawPixelBox(g2, bounds.x, bounds.y, bounds.width, bounds.height,
                fill, PIXEL_OUTLINE, hi, PIXEL_SHADOW);
            g2.setFont(fontKeycap);
            g2.setColor(hovered ? ACCENT_HILITE : TEXT_PRIMARY);
            drawCenteredString(g2, label, bounds.x, bounds.y, bounds.width, bounds.height);
        }

        private void drawPixelKeycap(Graphics2D g2, int rightEdgeX, int centerY, String text, boolean onAccent) {
            g2.setFont(fontKeycap);
            FontMetrics fm = g2.getFontMetrics();
            int kw = Math.max(26, fm.stringWidth(text) + 12);
            int kh = 22;
            int kx = rightEdgeX - kw;
            int ky = centerY - kh / 2;

            Color fill = onAccent ? new Color(0x76, 0x9C, 0x4A) : BG_KEYCAP;
            Color hi = onAccent ? ACCENT_HILITE : GLASS_RIM_HI;
            Color sh = onAccent ? ACCENT_SHADOW : PIXEL_SHADOW;

            drawPixelBox(g2, kx, ky, kw, kh, fill, PIXEL_OUTLINE, hi, sh);

            g2.setColor(onAccent ? ACCENT_INK : TEXT_PRIMARY);
            int ty = ky + (kh + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(text, kx + (kw - fm.stringWidth(text)) / 2, ty);
        }

        private void drawControlRow(Graphics2D g2, int x, int y, String keyText, String desc) {
            g2.setFont(fontKeycap);
            FontMetrics fm = g2.getFontMetrics();
            int kw = Math.max(36, fm.stringWidth(keyText) + 14);
            int kh = 24;
            int ky = y - 16;

            drawPixelBox(g2, x, ky, kw, kh, BG_KEYCAP, PIXEL_OUTLINE, GLASS_RIM_HI, PIXEL_SHADOW);
            g2.setColor(TEXT_PRIMARY);
            int ty = ky + (kh + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(keyText, x + (kw - fm.stringWidth(keyText)) / 2, ty);

            g2.setFont(fontTiny);
            g2.setColor(TEXT_SECONDARY);
            g2.drawString(desc, x + 150, y - 1);
        }

        private void drawMiniControl(Graphics2D g2, int x, int y, String keyText, String desc) {
            g2.setFont(fontKeycap);
            FontMetrics fm = g2.getFontMetrics();
            int kw = Math.max(24, fm.stringWidth(keyText) + 10);
            int kh = 20;

            drawPixelBox(g2, x, y, kw, kh, BG_KEYCAP, PIXEL_OUTLINE, GLASS_RIM_HI, PIXEL_SHADOW);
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
