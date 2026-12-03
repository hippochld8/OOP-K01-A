package nangorblast;

import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;
import nangorblast.contract.BossDefeated;
import nangorblast.contract.Direction;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.EventBus;
import nangorblast.contract.Game;
import nangorblast.contract.GameState;
import nangorblast.contract.GameView;
import nangorblast.core.GameEngine;
import nangorblast.core.SimpleEventBus;
import nangorblast.view.CliView;
import nangorblast.view.SwingView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Entry point utama Nangor Blast (mendukung mode CLI default dan mode GUI via --gui).
 */
public class Main {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);
    private static final long TICK_MILLIS = 50L; // ~20 FPS

    public static void main(String[] args) {
        Thread.currentThread().setName("game-loop");
        boolean useGui = false;
        for (String arg : args) {
            if ("--gui".equalsIgnoreCase(arg)) {
                useGui = true;
                break;
            }
        }
        logger.info("Nangor Blast starting (mode={})", useGui ? "GUI" : "CLI");

        EventBus eventBus = new SimpleEventBus();
        GameEngine engine = new GameEngine(eventBus);
        AtomicBoolean running = new AtomicBoolean(true);

        GameView view = useGui ? new SwingView(engine, running) : new CliView();

        // Listener sementara, nunggu implement faisal
        eventBus.subscribe(EnemyDefeated.class, e -> engine.addScore(e.scoreValue()));
        eventBus.subscribe(BossDefeated.class, e -> engine.addScore(e.scoreValue()));

        try {
            view.init();

            if (view instanceof CliView cliView) {
                Thread inputThread = new Thread(() -> runInputLoop(cliView, engine, running), "cli-input");
                inputThread.setDaemon(true);
                inputThread.start();
            }

            logger.info("Memulai main game loop Nangor Blast.");
            long lastTimeNanos = System.nanoTime();

            while (running.get()) {
                long nowNanos = System.nanoTime();
                double deltaTime = (nowNanos - lastTimeNanos) / 1_000_000_000.0;
                lastTimeNanos = nowNanos;

                engine.update(deltaTime);
                view.render(engine.createSnapshot());

                Thread.sleep(TICK_MILLIS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("Thread game-loop terinterupsi.", e);
        } finally {
            running.set(false);
            view.close();
            logger.info("Nangor Blast stopped");
        }
    }

    private static void runInputLoop(CliView cliView, GameEngine engine, AtomicBoolean running) {
        logger.info("Thread pembaca input CLI aktif.");
        while (running.get()) {
            KeyStroke key = cliView.pollInput();
            if (key == null) {
                try {
                    Thread.sleep(15L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
                continue;
            }

            KeyType type = key.getKeyType();
            if (type == KeyType.EOF) {
                running.set(false);
                break;
            }

            GameState state = engine.getState();
            Character ch = key.getCharacter();

            switch (state) {
                case MENU -> handleMenuInput(cliView, engine, running, ch, type);
                case PLAYING -> handlePlayingInput(engine, ch, type);
                case PAUSED -> handlePausedInput(engine, ch);
                case WIN, LOSE -> handleGameOverInput(engine, running, ch, type);
            }
        }
    }

    private static void handleMenuInput(
        CliView cliView,
        GameEngine engine,
        AtomicBoolean running,
        Character ch,
        KeyType type
    ) {
        if (cliView.isShowingHowToPlay()) {
            if (type == KeyType.Escape || (ch != null && Character.toLowerCase(ch) == 'b')) {
                cliView.setShowingHowToPlay(false);
            }
            return;
        }

        if (ch == null) {
            engine.setStatusMessage("Pilihan tidak valid! Tekan 1, 2, atau 3.");
            return;
        }

        switch (ch) {
            case '1' -> engine.startGame();
            case '2' -> {
                cliView.setShowingHowToPlay(true);
                engine.setStatusMessage("");
            }
            case '3' -> running.set(false);
            default -> engine.setStatusMessage("Pilihan tidak valid! Tekan 1 (Start), 2 (How to Play), atau 3 (Exit).");
        }
    }

    private static void handlePlayingInput(GameEngine engine, Character ch, KeyType type) {
        if (type == KeyType.ArrowUp) {
            engine.enqueueCommand(g -> g.movePlayer(Direction.UP));
            return;
        }
        if (type == KeyType.ArrowDown) {
            engine.enqueueCommand(g -> g.movePlayer(Direction.DOWN));
            return;
        }
        if (type == KeyType.ArrowLeft) {
            engine.enqueueCommand(g -> g.movePlayer(Direction.LEFT));
            return;
        }
        if (type == KeyType.ArrowRight) {
            engine.enqueueCommand(g -> g.movePlayer(Direction.RIGHT));
            return;
        }

        if (ch == null) {
            return;
        }

        switch (Character.toLowerCase(ch)) {
            case 'w' -> engine.enqueueCommand(g -> g.movePlayer(Direction.UP));
            case 's' -> engine.enqueueCommand(g -> g.movePlayer(Direction.DOWN));
            case 'a' -> engine.enqueueCommand(g -> g.movePlayer(Direction.LEFT));
            case 'd' -> engine.enqueueCommand(g -> g.movePlayer(Direction.RIGHT));
            case 'b', ' ' -> engine.enqueueCommand(Game::placeBomb);
            case 'e' -> engine.cycleBombType();
            case 'q' -> engine.enqueueCommand(Game::detonateRemoteBombs);
            case 'p' -> engine.enqueueCommand(Game::togglePause);
            default -> { /* Abaikan tombol lain selama bermain */ }
        }
    }

    private static void handlePausedInput(GameEngine engine, Character ch) {
        if (ch == null) {
            return;
        }
        switch (Character.toLowerCase(ch)) {
            case 'p' -> engine.enqueueCommand(Game::togglePause);
            case 'r' -> engine.enqueueCommand(Game::restart);
            case 'm' -> engine.returnToMenu();
            default -> { /* Abaikan tombol lain saat pause */ }
        }
    }

    private static void handleGameOverInput(
        GameEngine engine,
        AtomicBoolean running,
        Character ch,
        KeyType type
    ) {
        if (type == KeyType.Escape) {
            running.set(false);
            return;
        }
        if (ch == null) {
            return;
        }
        switch (Character.toLowerCase(ch)) {
            case 'r' -> engine.enqueueCommand(Game::restart);
            case 'm' -> engine.returnToMenu();
            default -> { /* Abaikan tombol lain */ }
        }
    }
}
