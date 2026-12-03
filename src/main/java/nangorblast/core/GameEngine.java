package nangorblast.core;

import nangorblast.contract.Block;
import nangorblast.contract.BossDefeated;
import nangorblast.contract.DamageSource;
import nangorblast.contract.DamageType;
import nangorblast.contract.EnemyDefeated;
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
import nangorblast.player.Player;          // [M3]
import nangorblast.powerup.PowerUp;         // [M3]
import nangorblast.powerup.RandomPowerUpSpawner; // [M3]
import nangorblast.score.Score;            // [M3]
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.ReentrantLock;

public class GameEngine implements Game {
    private static final Logger logger = LoggerFactory.getLogger(GameEngine.class);

    public static final int MAP_WIDTH = 14;
    public static final int MAP_HEIGHT = 10;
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

    // [M3] Data player (nyawa, kapasitas, jangkauan, speed, remote) sekarang ada di kelas Player.
    private Player player;
    private RandomPowerUpSpawner powerUpSpawner; // [M3]
    private BombType selectedBombType;

    private final List<Position> enemyPositions = new ArrayList<>();
    private Position bossPos;
    private int bossHealth;
    private boolean bossVulnerable;
    private Position exitPos;

    private final List<ActiveBomb> bombs = new ArrayList<>();
    private final List<ActiveExplosion> explosions = new ArrayList<>();
    private final Set<Position> warningTiles = new HashSet<>();

    private final Score score; // [M3] skor dihitung oleh Score lewat EventBus (Observer)
    private double timer;
    private GameState gameState;
    private List<String> statusMessages = List.of();

    public GameEngine(EventBus eventBus) {
        this.mapLoader = new MapLoader();
        this.mapValidator = new MapValidator();
        this.eventBus = eventBus;
        this.currentMap = new InternalGameMap();
        this.gameState = GameState.MENU;
        this.score = new Score(eventBus); // [M3] dibuat sekali, supaya listener tidak terdaftar dua kali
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
        // [M3] Spawner baru tiap map dimuat/restart; DestructibleBlock memanggilnya saat hancur (F06.3).
        this.powerUpSpawner = new RandomPowerUpSpawner(validatedMap.destructiblePositions());
        if (this.greenGardenMap == null) {
            this.greenGardenMap = new GreenGardenMap(validatedMap, powerUpSpawner);
        } else {
            this.greenGardenMap.reset(validatedMap, powerUpSpawner);
        }

        this.player = new Player(validatedMap.playerSpawn()); // [M3] nyawa 3, kapasitas 1, jangkauan 1
        this.enemyPositions.clear();
        this.enemyPositions.addAll(validatedMap.enemySpawns());
        this.bossPos = validatedMap.bossSpawn();
        this.exitPos = validatedMap.exitPosition();

        this.bombs.clear();
        this.explosions.clear();
        this.warningTiles.clear();

        BombType[] types = BombType.values();
        this.selectedBombType = types.length > 0 ? types[0] : null;

        this.bossHealth = 8; 
        this.bossVulnerable = false;
        this.score.reset(); // [M3] F08.1: skor kembali 0 saat restart
        this.timer = INITIAL_TIMER_SECONDS;

        // TODO INTEGRASI (sisa): NormalEnemy (5), Draco, BombManager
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

            player.tick(deltaTime); // [M3] timer kebal & jeda jalan

            // 2. Update fuse bomb & durasi ledakan 
            updateBombsAndExplosions(deltaTime);

            // [M3] Player yang berdiri di api kehilangan nyawa; nyawa 0 = LOSE (F01.2.2)
            applyExplosionDamageToPlayer();
            if (player.isDead()) {
                triggerLose("Nyawa habis! Misi gagal.");
                return;
            }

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
            // [M3] Gerak lewat Player: menghadap dulu, lalu jalan kalau jeda (speed) sudah habis
            player.face(direction);
            if (!player.canMove()) {
                return;
            }
            Position next = player.getPosition().move(direction);
            if (currentMap.isWalkable(next)) {
                player.moveTo(next);
                pickUpPowerUp();
                applyExplosionDamageToPlayer();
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
            Position playerPos = player.getPosition(); // [M3]
            if (!player.canPlaceBomb()) { // [M3] F01.2.5: activeBombs < bombCapacity
                this.statusMessages = List.of("Kapasitas bomb aktif sudah penuh!");
                return;
            }
            boolean alreadyOccupied = bombs.stream().anyMatch(b -> b.pos.equals(playerPos));
            if (alreadyOccupied) {
                return;
            }

            boolean isPumped = selectedBombType != null && selectedBombType.name().equals("PUMPED");
            boolean isRemote = selectedBombType != null && selectedBombType.name().equals("REMOTE");

            if (isRemote && !player.isRemoteUnlocked()) { // [M3]
                this.statusMessages = List.of("Remote Bomb belum terbuka! Cari Power-Up 'r'.");
                return;
            }

            double fuse = isPumped ? 4.5 : (isRemote ? Double.POSITIVE_INFINITY : 3.0);
            int blastRange = player.getBlastRange(); // [M3]
            int range = isPumped ? Math.min(7, blastRange + 2) : blastRange;
            bombs.add(new ActiveBomb(playerPos, selectedBombType, fuse, range, isRemote));
            player.onBombPlaced(); // [M3]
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
            // [M3] Lewati REMOTE kalau belum dapat Power-Up Remote Detonator
            if (next == BombType.REMOTE && !player.isRemoteUnlocked()) {
                next = types[(currentIdx + 2) % types.length];
            }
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

            // [M3] Gambar Power-Up yang ada di lantai (+, f, s, r, h)
            if (powerUpSpawner != null) {
                for (Map.Entry<Position, PowerUp> item : powerUpSpawner.getPowerUpsOnGround().entrySet()) {
                    Position p = item.getKey();
                    renderGrid[p.y()][p.x()] = item.getValue().symbol();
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
            if (player != null) { // [M3]
                Position pp = player.getPosition();
                renderGrid[pp.y()][pp.x()] = 'P';
            }

            return new GameSnapshot(
                gameState,
                MAP_WIDTH,
                MAP_HEIGHT,
                renderGrid,
                player != null ? player.getLives() : Player.START_LIVES, // [M3]
                score.getTotal(), // [M3]
                (int) Math.ceil(timer),
                selectedBombType,
                player != null && player.isRemoteUnlocked(), // [M3]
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

        player.onBombExploded(); // [M3] slot bomb kembali (F01.2.5)
        // [M3] tiap ledakan punya activationId sendiri, supaya player hanya kena sekali per ledakan
        explosions.add(new ActiveExplosion(affected, 0.5, DamageSource.nextActivationId(), bomb.type));

        // Cek dampak ledakan terhadap Normal Enemy dan Boss
        Iterator<Position> enemyIt = enemyPositions.iterator();
        while (enemyIt.hasNext()) {
            Position enemy = enemyIt.next();
            if (affected.contains(enemy)) {
                enemyIt.remove();
                // [M3] Tidak menambah skor langsung: kirim event, Score yang menambah (Observer).
                // Nanti saat NormalEnemy asli (M5) dipakai, event ini dikirim oleh Enemy sendiri.
                eventBus.publish(new EnemyDefeated(100));
            }
        }

        if (bossPos != null && bossHealth > 0 && affected.contains(bossPos)) {
            int dmg = isPumped ? 2 : 1;
            bossHealth = Math.max(0, bossHealth - dmg);
            if (bossHealth == 0) {
                eventBus.publish(new BossDefeated(500)); // [M3] lihat catatan EnemyDefeated di atas
                statusMessages = List.of("Boss Draco dikalahkan! Segera menuju Exit (X).");
            }
        }
    }

    private void checkWinCondition() {
        if (gameState != GameState.PLAYING) {
            return;
        }
        boolean allEnemiesDefeated = enemyPositions.isEmpty() && bossHealth <= 0;
        if (allEnemiesDefeated && player != null && player.getPosition().equals(exitPos)) {
            int secondsLeft = (int) Math.floor(timer);
            int lives = player.getLives();
            gameState = GameState.WIN;
            // [M3] Bonus ditambahkan oleh Score saat menerima event Win (tidak dihitung dua kali di sini)
            statusMessages = List.of("WIN! Bonus nyawa & waktu: +" + Score.winBonus(lives, secondsLeft));
            eventBus.publish(new Win(lives, secondsLeft));
            logger.info("Permainan dimenangkan (WIN)! Skor akhir: {}", score.getTotal());
        }
    }

    /** [M3] Ambil Power-Up di petak player, lalu terapkan efeknya (polymorphism: applyTo). */
    private void pickUpPowerUp() {
        PowerUp item = powerUpSpawner.pickUpAt(player.getPosition());
        if (item != null) {
            item.applyTo(player);
            statusMessages = List.of("Dapat Power-Up '" + item.symbol() + "'!");
            logger.info("Player mengambil Power-Up {}", item.getClass().getSimpleName());
        }
    }

    /** [M3] Kalau player berdiri di petak api yang masih menyala, player menerima damage. */
    private void applyExplosionDamageToPlayer() {
        Position pp = player.getPosition();
        for (ActiveExplosion exp : explosions) {
            if (exp.tiles.contains(pp)) {
                player.takeDamage(new DamageSource(DamageType.BOMB, exp.bombType, exp.activationId));
            }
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
        final long activationId;  // [M3]
        final BombType bombType;  // [M3]

        ActiveExplosion(Set<Position> tiles, double duration, long activationId, BombType bombType) {
            this.tiles = tiles;
            this.duration = duration;
            this.activationId = activationId;
            this.bombType = bombType;
        }
    }
}
