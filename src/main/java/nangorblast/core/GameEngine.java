package nangorblast.core;

import nangorblast.contract.Block;
import nangorblast.contract.BombType;
import nangorblast.contract.Command;
import nangorblast.contract.Direction;
import nangorblast.contract.EventBus;
import nangorblast.contract.Game;
import nangorblast.contract.GameMap;
import nangorblast.contract.GameSnapshot;
import nangorblast.contract.GameState;
import nangorblast.contract.Position;
import nangorblast.contract.Win;
import nangorblast.map.GreenGardenMap;
import nangorblast.map.MapLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.ReentrantLock;

public class GameEngine implements Game {
    private static final Logger logger = LoggerFactory.getLogger(GameEngine.class);

    public static final int MAP_WIDTH = 14;
    public static final int MAP_HEIGHT = 10;
    private static final int INITIAL_LIVES = 3;
    private static final int INITIAL_BOMB_CAPACITY = 1;
    private static final int INITIAL_BLAST_RANGE = 1;
    private static final double INITIAL_TIMER_SECONDS = 300.0;
    private static final Path DEFAULT_MAP_PATH = MapLoader.DEFAULT_GREEN_GARDEN_PATH;

    private final MapLoader mapLoader;
    private final MapValidator mapValidator;
    private final EventBus eventBus;
    private final Queue<Command> commandQueue = new ConcurrentLinkedQueue<>();
    private final ReentrantLock stateLock = new ReentrantLock();

    private final GameMap currentMap;
    private GreenGardenMap greenGardenMap;
    private ValidatedMapData validatedMap;

    private Position playerPos;
    private int lives;
    private int bombCapacity;
    private int blastRange;
    private BombType selectedBombType;
    private boolean remoteUnlocked;

    private final List<Position> enemyPositions = new ArrayList<>();
    private Position bossPos;
    private int bossHealth;
    private boolean bossVulnerable;
    private Position exitPos;

    private final List<ActiveBomb> bombs = new ArrayList<>();
    private final List<ActiveExplosion> explosions = new ArrayList<>();
    private final Set<Position> warningTiles = new HashSet<>();

    private int score;
    private double timer;
    private GameState gameState;
    private List<String> statusMessages = List.of();

    public GameEngine(EventBus eventBus) {
        this.mapLoader = new MapLoader();
        this.mapValidator = new MapValidator();
        this.eventBus = eventBus;
        this.currentMap = new InternalGameMap();
        this.gameState = GameState.MENU;
    }

    /**
     * Memasukkan Command dari thread input ke antrean agar dieksekusi aman di game-loop.
     */
    public void enqueueCommand(Command command) {
        if (command != null) {
            commandQueue.offer(command);
        }
    }

    public void setStatusMessage(String message) {
        stateLock.lock();
        try {
            this.statusMessages = (message == null || message.isBlank())
                ? List.of()
                : List.of(message);
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * F00.2 & F00.3: Memuat peta, memvalidasi aturan 14x10, dan memulai permainan.
     */
    public void startGame() {
        stateLock.lock();
        try {
            char[][] rawGrid = mapLoader.loadOrFallback(DEFAULT_MAP_PATH);
            this.validatedMap = mapValidator.validate(rawGrid);
            initializeEntitiesFromValidatedMap();
            this.gameState = GameState.PLAYING;
            this.statusMessages = List.of("Misi Green Garden dimulai! Kalahkan semua musuh dan capai Exit (X).");
            logger.info("Permainan dimulai. State berpindah ke PLAYING.");
        } catch (InvalidMapException e) {
            this.gameState = GameState.MENU;
            this.statusMessages = List.of("Map tidak valid: " + e.getMessage());
            logger.error("Inisialisasi gagal karena map tidak valid: {}", e.getMessage());
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * F00.4: Mengembalikan seluruh posisi entitas, peta, nyawa, bomb, skor, dan timer ke awal.
     */
    @Override
    public void restart() {
        stateLock.lock();
        try {
            if (this.validatedMap == null) {
                startGame();
                return;
            }
            commandQueue.clear();
            initializeEntitiesFromValidatedMap();
            this.gameState = GameState.PLAYING;
            this.statusMessages = List.of("Permainan di-restart ke kondisi awal.");
            logger.info("Permainan di-restart.");
        } finally {
            stateLock.unlock();
        }
    }

    public void returnToMenu() {
        stateLock.lock();
        try {
            commandQueue.clear();
            this.gameState = GameState.MENU;
            this.statusMessages = List.of();
            logger.info("Kembali ke MENU utama.");
        } finally {
            stateLock.unlock();
        }
    }

    private void initializeEntitiesFromValidatedMap() {
        if (this.greenGardenMap == null) {
            this.greenGardenMap = new GreenGardenMap(validatedMap);
        } else {
            this.greenGardenMap.reset(validatedMap, null);
        }

        this.playerPos = validatedMap.playerSpawn();
        this.enemyPositions.clear();
        this.enemyPositions.addAll(validatedMap.enemySpawns());
        this.bossPos = validatedMap.bossSpawn();
        this.exitPos = validatedMap.exitPosition();

        this.bombs.clear();
        this.explosions.clear();
        this.warningTiles.clear();

        this.lives = INITIAL_LIVES;
        this.bombCapacity = INITIAL_BOMB_CAPACITY;
        this.blastRange = INITIAL_BLAST_RANGE;
        BombType[] types = BombType.values();
        this.selectedBombType = types.length > 0 ? types[0] : null;
        this.remoteUnlocked = false;

        this.bossHealth = 8; 
        this.bossVulnerable = false;
        this.score = 0;
        this.timer = INITIAL_TIMER_SECONDS;

        // TODO INTEGRASI:
        // - Inisialisasi RandomPowerUpSpawner(validatedMap.destructiblePositions()) dari Faisal
        // - Inisialisasi Player, NormalEnemy (5), Draco, BombManager, dan Score baru
    }

    /**
     * F09.3: Satu siklus Game Process yang dipanggil oleh thread game-loop.
     */
    public void update(double deltaTime) {
        stateLock.lock();
        try {
            // Proses seluruh Command yang masuk dari antrean input
            Command cmd;
            while ((cmd = commandQueue.poll()) != null) {
                cmd.execute(this);
            }

            if (gameState != GameState.PLAYING) {
                return;
            }

            // 1. Kurangi timer permainan 
            timer -= deltaTime;
            if (timer <= 0) {
                timer = 0;
                triggerLose("Waktu habis! Misi gagal.");
                return;
            }

            // 2. Update fuse bomb & durasi ledakan 
            updateBombsAndExplosions(deltaTime);

            // 3. Cek kondisi akhir permainan 
            checkWinCondition();
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public void movePlayer(Direction direction) {
        stateLock.lock();
        try {
            if (gameState != GameState.PLAYING || direction == null) {
                return;
            }
            Position next = playerPos.move(direction);
            if (currentMap.isWalkable(next)) {
                this.playerPos = next;
                checkWinCondition();
            }
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public void placeBomb() {
        stateLock.lock();
        try {
            if (gameState != GameState.PLAYING) {
                return;
            }
            if (bombs.size() >= bombCapacity) {
                this.statusMessages = List.of("Kapasitas bomb aktif sudah penuh!");
                return;
            }
            boolean alreadyOccupied = bombs.stream().anyMatch(b -> b.pos.equals(playerPos));
            if (alreadyOccupied) {
                return;
            }

            boolean isPumped = selectedBombType != null && selectedBombType.name().equals("PUMPED");
            boolean isRemote = selectedBombType != null && selectedBombType.name().equals("REMOTE");

            if (isRemote && !remoteUnlocked) {
                this.statusMessages = List.of("Remote Bomb belum terbuka! Cari Power-Up 'r'.");
                return;
            }

            double fuse = isPumped ? 4.5 : (isRemote ? Double.POSITIVE_INFINITY : 3.0);
            int range = isPumped ? Math.min(7, blastRange + 2) : blastRange;
            bombs.add(new ActiveBomb(playerPos, selectedBombType, fuse, range, isRemote));
            logger.debug("Bomb dipasang di {} tipe {}", playerPos, selectedBombType);
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public void selectBombType(BombType type) {
        stateLock.lock();
        try {
            if (type != null) {
                this.selectedBombType = type;
                this.statusMessages = List.of("Jenis bomb dipilih: " + type.name());
            }
        } finally {
            stateLock.unlock();
        }
    }

    public void cycleBombType() {
        stateLock.lock();
        try {
            BombType[] types = BombType.values();
            if (types.length == 0) {
                return;
            }
            int currentIdx = 0;
            for (int i = 0; i < types.length; i++) {
                if (types[i] == selectedBombType) {
                    currentIdx = i;
                    break;
                }
            }
            BombType next = types[(currentIdx + 1) % types.length];
            selectBombType(next);
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public void detonateRemoteBombs() {
        stateLock.lock();
        try {
            if (gameState != GameState.PLAYING) {
                return;
            }
            List<ActiveBomb> toDetonate = new ArrayList<>();
            Iterator<ActiveBomb> it = bombs.iterator();
            while (it.hasNext()) {
                ActiveBomb b = it.next();
                if (b.remote) {
                    toDetonate.add(b);
                    it.remove();
                }
            }
            if (toDetonate.isEmpty()) {
                this.statusMessages = List.of("Tidak ada Remote Bomb aktif.");
                return;
            }
            for (ActiveBomb b : toDetonate) {
                detonateBomb(b);
            }
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public void togglePause() {
        stateLock.lock();
        try {
            if (gameState == GameState.PLAYING) {
                gameState = GameState.PAUSED;
                logger.info("Permainan dijeda (PAUSED).");
            } else if (gameState == GameState.PAUSED) {
                gameState = GameState.PLAYING;
                logger.info("Permainan dilanjutkan (PLAYING).");
            }
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public GameState getState() {
        stateLock.lock();
        try {
            return gameState;
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public GameMap getMap() {
        return currentMap;
    }

    public void addScore(int delta) {
        stateLock.lock();
        try {
            this.score += delta;
        } finally {
            stateLock.unlock();
        }
    }

    public GameSnapshot createSnapshot() {
        stateLock.lock();
        try {
            char[][] renderGrid;
            if (greenGardenMap != null) {
                renderGrid = greenGardenMap.toCharGrid();
            } else {
                renderGrid = new char[MAP_HEIGHT][MAP_WIDTH];
                for (int y = 0; y < MAP_HEIGHT; y++) {
                    for (int x = 0; x < MAP_WIDTH; x++) {
                        renderGrid[y][x] = '.';
                    }
                }
            }

            if (exitPos != null) {
                renderGrid[exitPos.y()][exitPos.x()] = 'X';
            }
            for (Position enemy : enemyPositions) {
                renderGrid[enemy.y()][enemy.x()] = 'E';
            }
            if (bossPos != null && bossHealth > 0) {
                renderGrid[bossPos.y()][bossPos.x()] = 'B';
            }
            for (ActiveBomb bomb : bombs) {
                char bombChar = switch (bomb.type != null ? bomb.type : BombType.NORMAL) {
                    case PUMPED -> 'O';
                    case REMOTE -> '@';
                    case NORMAL -> 'o';
                };
                renderGrid[bomb.pos.y()][bomb.pos.x()] = bombChar;
            }
            for (ActiveExplosion exp : explosions) {
                for (Position p : exp.tiles) {
                    renderGrid[p.y()][p.x()] = '*';
                }
            }
            if (playerPos != null) {
                renderGrid[playerPos.y()][playerPos.x()] = 'P';
            }

            return new GameSnapshot(
                gameState,
                MAP_WIDTH,
                MAP_HEIGHT,
                renderGrid,
                lives,
                score,
                (int) Math.ceil(timer),
                selectedBombType,
                remoteUnlocked,
                bossHealth,
                bossVulnerable,
                Set.copyOf(warningTiles),
                List.copyOf(statusMessages)
            );
        } finally {
            stateLock.unlock();
        }
    }

    private void updateBombsAndExplosions(double deltaTime) {
        Iterator<ActiveBomb> bombIt = bombs.iterator();
        List<ActiveBomb> explodedNow = new ArrayList<>();
        while (bombIt.hasNext()) {
            ActiveBomb b = bombIt.next();
            if (!b.remote) {
                b.fuse -= deltaTime;
                if (b.fuse <= 0) {
                    explodedNow.add(b);
                    bombIt.remove();
                }
            }
        }
        for (ActiveBomb b : explodedNow) {
            detonateBomb(b);
        }

        Iterator<ActiveExplosion> expIt = explosions.iterator();
        while (expIt.hasNext()) {
            ActiveExplosion exp = expIt.next();
            exp.duration -= deltaTime;
            if (exp.duration <= 0) {
                expIt.remove();
            }
        }
    }

    private void detonateBomb(ActiveBomb bomb) {
        Set<Position> affected = new HashSet<>();
        affected.add(bomb.pos);
        boolean isPumped = bomb.type != null && bomb.type.name().equals("PUMPED");

        for (Direction dir : Direction.values()) {
            Position curr = bomb.pos;
            for (int step = 1; step <= bomb.range; step++) {
                curr = curr.move(dir);
                if (curr.x() < 0 || curr.x() >= MAP_WIDTH || curr.y() < 0 || curr.y() >= MAP_HEIGHT) {
                    break;
                }
                Block block = greenGardenMap != null ? greenGardenMap.getBlockAt(curr) : null;
                if (block != null) {
                    BombType effectiveType = bomb.type != null ? bomb.type : BombType.NORMAL;
                    greenGardenMap.tryDestroyBlockAt(curr, effectiveType);
                    break;
                }
                affected.add(curr);
            }
        }

        explosions.add(new ActiveExplosion(affected, 0.5));

        // Cek dampak ledakan terhadap Normal Enemy dan Boss
        Iterator<Position> enemyIt = enemyPositions.iterator();
        while (enemyIt.hasNext()) {
            Position enemy = enemyIt.next();
            if (affected.contains(enemy)) {
                enemyIt.remove();
                score += 100;
            }
        }

        if (bossPos != null && bossHealth > 0 && affected.contains(bossPos)) {
            int dmg = isPumped ? 2 : 1;
            bossHealth = Math.max(0, bossHealth - dmg);
            if (bossHealth == 0) {
                score += 500;
                statusMessages = List.of("Boss Draco dikalahkan! Segera menuju Exit (X).");
            }
        }
    }

    private void checkWinCondition() {
        if (gameState != GameState.PLAYING) {
            return;
        }
        boolean allEnemiesDefeated = enemyPositions.isEmpty() && bossHealth <= 0;
        if (allEnemiesDefeated && playerPos != null && playerPos.equals(exitPos)) {
            int secondsLeft = (int) Math.floor(timer);
            int bonus = (lives * 100) + (secondsLeft * 10);
            score += bonus;
            gameState = GameState.WIN;
            statusMessages = List.of("WIN! Bonus nyawa & waktu: +" + bonus);
            eventBus.publish(new Win(lives, secondsLeft));
            logger.info("Permainan dimenangkan (WIN)! Skor akhir: {}", score);
        }
    }

    private void triggerLose(String reason) {
        this.gameState = GameState.LOSE;
        this.statusMessages = List.of(reason);
        logger.info("Permainan berakhir (LOSE): {}", reason);
    }

    private class InternalGameMap implements GameMap {
        @Override
        public boolean isWalkable(Position position) {
            if (position == null || greenGardenMap == null) {
                return false;
            }
            if (!greenGardenMap.isWalkable(position)) {
                return false;
            }
            for (ActiveBomb b : bombs) {
                if (b.pos.equals(position)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public Block getBlockAt(Position position) {
            if (position == null || greenGardenMap == null) {
                return null;
            }
            return greenGardenMap.getBlockAt(position);
        }
    }

    private static class ActiveBomb {
        final Position pos;
        final BombType type;
        double fuse;
        final int range;
        final boolean remote;

        ActiveBomb(Position pos, BombType type, double fuse, int range, boolean remote) {
            this.pos = pos;
            this.type = type;
            this.fuse = fuse;
            this.range = range;
            this.remote = remote;
        }
    }

    private static class ActiveExplosion {
        final Set<Position> tiles;
        double duration;

        ActiveExplosion(Set<Position> tiles, double duration) {
            this.tiles = tiles;
            this.duration = duration;
        }
    }
}
