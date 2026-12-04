package nangorblast.core;

import nangorblast.audio.RetroSoundEngine;
import nangorblast.bomb.Bomb;
import nangorblast.bomb.BombManager;
import nangorblast.bomb.Explosion;
import nangorblast.boss.Draco;
import nangorblast.contract.Block;
import nangorblast.contract.BombType;
import nangorblast.contract.Command;
import nangorblast.contract.DamageSource;
import nangorblast.contract.DamageType;
import nangorblast.contract.Direction;
import nangorblast.contract.Entity;
import nangorblast.contract.EventBus;
import nangorblast.contract.Game;
import nangorblast.contract.GameMap;
import nangorblast.contract.GameSnapshot;
import nangorblast.contract.GameState;
import nangorblast.contract.Position;
import nangorblast.contract.Win;
import nangorblast.enemy.NormalEnemy;
import nangorblast.map.GreenGardenMap;
import nangorblast.map.MapLoader;
import nangorblast.player.Player;
import nangorblast.powerup.PowerUp;
import nangorblast.powerup.RandomPowerUpSpawner;
import nangorblast.score.ComboTracker;
import nangorblast.score.Score;
import nangorblast.world.WorldView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private final Score score;
    private final ComboTracker comboTracker;
    private final RetroSoundEngine soundEngine;
    private final BombManager bombManager;
    private final Queue<Command> commandQueue = new ConcurrentLinkedQueue<>();
    private final ReentrantLock stateLock = new ReentrantLock();

    private final GameMap currentMap;
    private final WorldView worldView;
    private GreenGardenMap greenGardenMap;
    private ValidatedMapData validatedMap;

    private Player player;
    private RandomPowerUpSpawner powerUpSpawner;

    private final List<NormalEnemy> normalEnemies = new ArrayList<>();
    private Draco draco;
    private boolean bossDefeatAnnounced;
    private Position exitPos;

    private double timer;
    private GameState gameState;
    private List<String> statusMessages = List.of();

    public GameEngine(EventBus eventBus) {
        this.mapLoader = new MapLoader();
        this.mapValidator = new MapValidator();
        this.eventBus = eventBus;
        this.score = new Score(eventBus);
        this.comboTracker = new ComboTracker(eventBus);
        this.soundEngine = new RetroSoundEngine(eventBus);
        this.bombManager = new BombManager(MAP_WIDTH, MAP_HEIGHT);
        this.currentMap = new InternalGameMap();
        this.worldView = new EngineWorldView();
        this.gameState = GameState.MENU;
    }

    public RetroSoundEngine getSoundEngine() {
        return soundEngine;
    }

    public int getComboStreak() {
        return comboTracker.getStreak();
    }

    public boolean isPlayerInvulnerable() {
        stateLock.lock();
        try {
            return player != null && player.getInvulnerable();
        } finally {
            stateLock.unlock();
        }
    }

    public void enqueueCommand(Command command) {
        if (command != null) {
            commandQueue.offer(command);
        }
    }

    public void setStatusMessage(String message) {
        stateLock.lock();
        try {
            if (message == null || message.isBlank()) {
                this.statusMessages = List.of();
            } else {
                this.statusMessages = List.of(message);
            }
        } finally {
            stateLock.unlock();
        }
    }

    public void startGame() {
        startGame(DEFAULT_MAP_PATH);
    }

    public void startGame(Path mapPath) {
        stateLock.lock();
        try {
            char[][] rawGrid = mapLoader.loadOrFallback(mapPath != null ? mapPath : DEFAULT_MAP_PATH);
            this.validatedMap = mapValidator.validate(rawGrid);
            initializeEntitiesFromValidatedMap();
            this.gameState = GameState.PLAYING;
            this.statusMessages = List.of("Misi dimulai! Kalahkan semua musuh dan capai Exit (X).");
            logger.info("Permainan dimulai dari {}. State: PLAYING.", mapPath);
        } catch (InvalidMapException e) {
            this.gameState = GameState.MENU;
            this.statusMessages = List.of("Map tidak valid: " + e.getMessage());
            logger.error("Map tidak valid: {}", e.getMessage());
        } finally {
            stateLock.unlock();
        }
    }

    /**
     * B03 - Map Maker: memulai permainan langsung dari grid kustom yang sudah divalidasi.
     */
    public void startCustomMap(ValidatedMapData customValidated) {
        if (customValidated == null) {
            return;
        }
        stateLock.lock();
        try {
            this.validatedMap = customValidated;
            initializeEntitiesFromValidatedMap();
            this.gameState = GameState.PLAYING;
            this.statusMessages = List.of("Custom Map dimulai! Kalahkan semua musuh dan capai Exit (X).");
            logger.info("Permainan dimulai dengan Custom Map. State: PLAYING.");
        } finally {
            stateLock.unlock();
        }
    }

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
        // 1. Buat spawner power up dan peta Green Garden
        this.powerUpSpawner = new RandomPowerUpSpawner(validatedMap.destructiblePositions());
        if (this.greenGardenMap == null) {
            this.greenGardenMap = new GreenGardenMap(validatedMap, powerUpSpawner);
        } else {
            this.greenGardenMap.reset(validatedMap, powerUpSpawner);
        }

        // 2. Buat Player, Exit, BombManager, dan reset Score
        this.player = new Player(validatedMap.playerSpawn());
        this.exitPos = validatedMap.exitPosition();
        this.bombManager.reset();
        this.score.reset();
        this.comboTracker.reset();

        // 3. Buat 5 Normal Enemy, ada 3 patrol, 2 chaser
        this.normalEnemies.clear();
        List<Position> spawns = validatedMap.enemySpawns();
        for (int i = 0; i < spawns.size(); i++) {
            List<Position> route = buildSimpleRoute(spawns.get(i));
            if (i % 2 == 0) {
                this.normalEnemies.add(NormalEnemy.patrol(route, eventBus));
            } else {
                this.normalEnemies.add(NormalEnemy.chaser(route, eventBus));
            }
        }

        // 4. Buat Boss Draco
        this.draco = new Draco(validatedMap.bossSpawn(), eventBus);
        this.bossDefeatAnnounced = false;
        this.timer = INITIAL_TIMER_SECONDS;
    }

    private List<Position> buildSimpleRoute(Position start) {
        List<Position> route = new ArrayList<>();
        route.add(start);

        for (Direction dir : Direction.values()) {
            Position step1 = start.move(dir);
            if (greenGardenMap.isWalkable(step1)) {
                route.add(step1);
                Position step2 = step1.move(dir);
                if (greenGardenMap.isWalkable(step2)) {
                    route.add(step2);
                }
                break;
            }
        }
        return route;
    }

    public void update(double deltaTime) {
        stateLock.lock();
        try {
            // 1. Jalankan semua input yang antre
            Command cmd = commandQueue.poll();
            while (cmd != null) {
                cmd.execute(this);
                cmd = commandQueue.poll();
            }

            if (gameState != GameState.PLAYING || player == null) {
                return;
            }

            // 2. Kurangi timer permainan
            timer = timer - deltaTime;
            if (timer <= 0) {
                timer = 0;
                triggerLose("Waktu habis! Misi gagal.");
                return;
            }

            // 3. Update cooldown gerak dan kebal Player serta combo timer
            player.tick(deltaTime);
            comboTracker.tick(deltaTime);

            int livesBefore = player.getLives();
            int explosionsBefore = bombManager.getActiveExplosions().size();

            // 4. Update semua musuh dan Boss Draco
            updateEnemies(deltaTime);

            // 5. Update bom, ledakan, dan damage ke Player/musuh/boss
            bombManager.update(deltaTime, currentMap, powerUpSpawner, collectDamageableEntities());
            if (bombManager.getActiveExplosions().size() > explosionsBefore) {
                soundEngine.play(RetroSoundEngine.Sound.EXPLOSION);
            }
            syncPlayerActiveBombs();

            int comboBonus = comboTracker.consumeLastAwardedBonus();
            if (comboBonus > 0) {
                statusMessages = List.of("COMBO " + comboTracker.getStreak() + "x! Bonus +" + comboBonus + " poin");
            }

            // 6. Cek kontak Player dengan musuh dan serangan Boss Draco
            checkEnemyAndBossDamage();

            // 7. Jika nyawa Player berkurang, respawn atau kalah
            handlePlayerDamageResult(livesBefore);
            if (gameState != GameState.PLAYING) {
                return;
            }

            // 8. Pesan sekali saat Boss Draco kalah
            if (draco != null && !draco.isActive() && !bossDefeatAnnounced) {
                bossDefeatAnnounced = true;
                statusMessages = List.of("Boss Draco kalah! Habisi sisa musuh dan menuju Exit (X).");
            }

            // 9. Cek kondisi menang
            checkWinCondition();
        } finally {
            stateLock.unlock();
        }
    }

    private void updateEnemies(double deltaTime) {
        for (NormalEnemy enemy : normalEnemies) {
            if (enemy.isActive()) {
                enemy.update(deltaTime, worldView);
            }
        }
        if (draco != null && draco.isActive()) {
            draco.update(deltaTime, worldView);
        }
    }

    private List<Entity> collectDamageableEntities() {
        List<Entity> entities = new ArrayList<>();
        if (player != null && player.isActive()) {
            entities.add(player);
        }
        for (NormalEnemy enemy : normalEnemies) {
            if (enemy.isActive()) {
                entities.add(enemy);
            }
        }
        if (draco != null && draco.isActive()) {
            entities.add(draco);
        }
        return entities;
    }

    private void syncPlayerActiveBombs() {
        if (player == null) {
            return;
        }
        int activeOnMap = bombManager.getActiveBombCount();
        while (player.getActiveBombs() > activeOnMap) {
            player.onBombExploded();
        }
    }

    private void checkEnemyAndBossDamage() {
        if (player == null || !player.canBeDamaged()) {
            return;
        }
        Position pos = player.getPosition();

        // Kontak dengan Normal Enemy
        for (NormalEnemy enemy : normalEnemies) {
            if (enemy.isActive() && enemy.getPosition().equals(pos)) {
                DamageSource contact = new DamageSource(
                    DamageType.CONTACT, null, DamageSource.nextActivationId()
                );
                player.takeDamage(contact);
                return;
            }
        }

        // Kontak tubuh atau serangan aktif Boss Draco
        if (draco != null && draco.isActive() && draco.isDangerous(pos)) {
            DamageSource bossSource;
            if (draco.getDangerTiles().contains(pos) && draco.getActivationId() > 0) {
                bossSource = draco.currentAttackSource();
            } else {
                bossSource = new DamageSource(
                    DamageType.CONTACT, null, DamageSource.nextActivationId()
                );
            }
            player.takeDamage(bossSource);
        }
    }

    private void handlePlayerDamageResult(int livesBefore) {
        if (player == null || player.getLives() >= livesBefore) {
            return;
        }
        if (player.isDead()) {
            triggerLose("Nyawa habis! Misi gagal.");
            return;
        }
        Position safePos = findSafeRespawnPosition(validatedMap.playerSpawn());
        player.setPosition(safePos);
        soundEngine.play(RetroSoundEngine.Sound.PLAYER_HURT);
        statusMessages = List.of("Terkena damage! Respawn (kebal 1.5s). Sisa nyawa: " + player.getLives());
        logger.info("Player respawn di {}. Sisa nyawa: {}", safePos, player.getLives());
    }

    private Position findSafeRespawnPosition(Position spawn) {
        boolean[][] visited = new boolean[MAP_HEIGHT][MAP_WIDTH];
        Queue<Position> queue = new ArrayDeque<>();
        visited[spawn.y()][spawn.x()] = true;
        queue.add(spawn);

        while (!queue.isEmpty()) {
            Position curr = queue.poll();
            if (isTileSafeForRespawn(curr)) {
                return curr;
            }
            for (Direction dir : Direction.values()) {
                Position next = curr.move(dir);
                if (next.x() >= 0 && next.x() < MAP_WIDTH && next.y() >= 0 && next.y() < MAP_HEIGHT) {
                    if (!visited[next.y()][next.x()]) {
                        visited[next.y()][next.x()] = true;
                        queue.add(next);
                    }
                }
            }
        }
        return spawn;
    }

    private boolean isTileSafeForRespawn(Position pos) {
        if (!currentMap.isWalkable(pos)) {
            return false;
        }
        for (NormalEnemy enemy : normalEnemies) {
            if (enemy.isActive() && enemy.getPosition().equals(pos)) {
                return false;
            }
        }
        if (draco != null && draco.isActive() && draco.isDangerous(pos)) {
            return false;
        }
        for (Explosion exp : bombManager.getActiveExplosions()) {
            if (exp.isActive() && exp.containsPosition(pos)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void movePlayer(Direction direction) {
        stateLock.lock();
        try {
            if (gameState != GameState.PLAYING || direction == null || player == null) {
                return;
            }
            player.face(direction);
            if (!player.canMove()) {
                return;
            }

            Position next = player.getPosition().move(direction);
            // B02 - Bomb Kick: jika player berjalan menabrak bom aktif, tendang bom ke arah tersebut
            if (bombManager.hasBombAt(next)) {
                if (bombManager.kickBombAt(next, direction, currentMap, collectDamageableEntities())) {
                    soundEngine.play(RetroSoundEngine.Sound.BOMB_KICK);
                    statusMessages = List.of("Bomb Kick! Bom meluncur ke arah " + direction.name());
                }
                return;
            }
            if (!currentMap.isWalkable(next)) {
                return;
            }

            int livesBefore = player.getLives();
            player.moveTo(next);

            // Ambil Power-Up jika ada di petak tujuan
            if (powerUpSpawner != null) {
                PowerUp picked = powerUpSpawner.pickUpAt(next);
                if (picked != null) {
                    picked.applyTo(player);
                    soundEngine.play(RetroSoundEngine.Sound.POWERUP);
                    statusMessages = List.of("Power-Up diambil: " + picked.getClass().getSimpleName());
                    logger.info("Player mengambil Power-Up: {}", picked.getClass().getSimpleName());
                }
            }

            checkEnemyAndBossDamage();
            handlePlayerDamageResult(livesBefore);
            checkWinCondition();
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public void placeBomb() {
        stateLock.lock();
        try {
            if (gameState != GameState.PLAYING || player == null) {
                return;
            }
            if (!player.canPlaceBomb()) {
                this.statusMessages = List.of("Kapasitas bomb aktif sudah penuh!");
                return;
            }
            if (bombManager.getSelectedBombType() == BombType.REMOTE && !player.isRemoteUnlocked()) {
                this.statusMessages = List.of("Remote Bomb belum terbuka! Cari Power-Up 'r'.");
                return;
            }

            Bomb placed = bombManager.placeBomb(
                player.getPosition(),
                player,
                player.getBombCapacity(),
                player.getBlastRange(),
                player.isRemoteUnlocked(),
                currentMap
            );

            if (placed != null) {
                player.onBombPlaced();
                soundEngine.play(RetroSoundEngine.Sound.BOMB_PLACE);
                logger.debug("Bomb dipasang di {} tipe {}", placed.getPosition(), placed.getType());
            }
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public void selectBombType(BombType type) {
        stateLock.lock();
        try {
            if (type == null || player == null) {
                return;
            }
            boolean changed = bombManager.selectBombType(type, player.isRemoteUnlocked());
            if (changed) {
                this.statusMessages = List.of("Jenis bomb dipilih: " + bombManager.getSelectedBombType().name());
            } else if (type == BombType.REMOTE && !player.isRemoteUnlocked()) {
                this.statusMessages = List.of("Remote Bomb belum terbuka! Cari Power-Up 'r'.");
            }
        } finally {
            stateLock.unlock();
        }
    }

    public void cycleBombType() {
        stateLock.lock();
        try {
            boolean remoteReady = player != null && player.isRemoteUnlocked();
            BombType next = bombManager.cycleBombType(remoteReady);
            this.statusMessages = List.of("Jenis bomb dipilih: " + next.name());
        } finally {
            stateLock.unlock();
        }
    }

    @Override
    public void detonateRemoteBombs() {
        stateLock.lock();
        try {
            if (gameState != GameState.PLAYING || player == null) {
                return;
            }
            int livesBefore = player.getLives();
            int detonated = bombManager.detonateRemoteBombs(
                currentMap, powerUpSpawner, collectDamageableEntities()
            );
            if (detonated == 0) {
                this.statusMessages = List.of("Tidak ada Remote Bomb aktif.");
                return;
            }
            soundEngine.play(RetroSoundEngine.Sound.EXPLOSION);
            syncPlayerActiveBombs();
            handlePlayerDamageResult(livesBefore);
            checkWinCondition();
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

    // Dibiarkan kosong agar kompatibel jika ada pemanggil lama; Score mendengarkan EventBus langsung
    public void addScore(int delta) {
    }

    public GameSnapshot createSnapshot() {
        stateLock.lock();
        try {
            char[][] renderGrid = createBaseRenderGrid();

            // 1. Pintu keluar
            if (exitPos != null) {
                renderGrid[exitPos.y()][exitPos.x()] = 'X';
            }

            // 2. Power-Up di lantai
            if (powerUpSpawner != null) {
                Map<Position, PowerUp> items = powerUpSpawner.getPowerUpsOnGround();
                for (Map.Entry<Position, PowerUp> entry : items.entrySet()) {
                    Position pos = entry.getKey();
                    renderGrid[pos.y()][pos.x()] = entry.getValue().symbol();
                }
            }

            // 3. Normal Enemy aktif
            for (NormalEnemy enemy : normalEnemies) {
                if (enemy.isActive()) {
                    Position pos = enemy.getPosition();
                    renderGrid[pos.y()][pos.x()] = 'E';
                }
            }

            // 4. Boss Draco dan serangan aktifnya
            int bossHp = 0;
            boolean bossVuln = false;
            Set<Position> warnings = Set.of();

            if (draco != null && draco.isActive()) {
                bossHp = draco.getHealth();
                bossVuln = draco.isVulnerable();
                warnings = draco.getWarningTiles();

                for (Position danger : draco.getDangerTiles()) {
                    renderGrid[danger.y()][danger.x()] = '*';
                }
                Position bossPos = draco.getPosition();
                renderGrid[bossPos.y()][bossPos.x()] = 'B';
            }

            // 5. Bom aktif
            for (Bomb bomb : bombManager.getActiveBombs()) {
                if (bomb.isActive() && !bomb.isExploded()) {
                    Position pos = bomb.getPosition();
                    renderGrid[pos.y()][pos.x()] = bomb.getSymbol();
                }
            }

            // 6. Ledakan bom aktif
            for (Explosion exp : bombManager.getActiveExplosions()) {
                if (exp.isActive()) {
                    for (Position p : exp.getAffectedTiles()) {
                        renderGrid[p.y()][p.x()] = exp.getSymbol();
                    }
                }
            }

            // 7. Player
            int lives = Player.START_LIVES;
            boolean remoteReady = false;
            if (player != null) {
                lives = player.getLives();
                remoteReady = player.isRemoteUnlocked();
                Position pPos = player.getPosition();
                renderGrid[pPos.y()][pPos.x()] = 'P';
            }

            return new GameSnapshot(
                gameState,
                MAP_WIDTH,
                MAP_HEIGHT,
                renderGrid,
                lives,
                score.getTotal() + comboTracker.getTotalComboBonus(),
                (int) Math.ceil(timer),
                bombManager.getSelectedBombType(),
                remoteReady,
                bossHp,
                bossVuln,
                Set.copyOf(warnings),
                List.copyOf(statusMessages)
            );
        } finally {
            stateLock.unlock();
        }
    }

    private char[][] createBaseRenderGrid() {
        if (greenGardenMap != null) {
            return greenGardenMap.toCharGrid();
        }
        char[][] empty = new char[MAP_HEIGHT][MAP_WIDTH];
        for (int y = 0; y < MAP_HEIGHT; y++) {
            for (int x = 0; x < MAP_WIDTH; x++) {
                empty[y][x] = '.';
            }
        }
        return empty;
    }

    private boolean allEnemiesDefeated() {
        for (NormalEnemy enemy : normalEnemies) {
            if (enemy.isActive()) {
                return false;
            }
        }
        if (draco != null && draco.isActive()) {
            return false;
        }
        return true;
    }

    private void checkWinCondition() {
        if (gameState != GameState.PLAYING || player == null) {
            return;
        }
        if (allEnemiesDefeated() && player.getPosition().equals(exitPos)) {
            int livesLeft = player.getLives();
            int secondsLeft = (int) Math.floor(timer);
            int bonus = Score.winBonus(livesLeft, secondsLeft);
            gameState = GameState.WIN;
            statusMessages = List.of("WIN! Bonus nyawa & waktu: +" + bonus);
            eventBus.publish(new Win(livesLeft, secondsLeft));
            logger.info("Permainan dimenangkan (WIN)! Skor akhir: {}", score.getTotal());
        }
    }

    private void triggerLose(String reason) {
        this.gameState = GameState.LOSE;
        this.statusMessages = List.of(reason);
        soundEngine.play(RetroSoundEngine.Sound.LOSE);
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
            if (bombManager.hasBombAt(position)) {
                return false;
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

    private class EngineWorldView implements WorldView {
        @Override
        public boolean isWalkable(Position p) {
            return currentMap.isWalkable(p);
        }

        @Override
        public boolean blocksAttack(Position p) {
            if (p == null || greenGardenMap == null) {
                return true;
            }
            if (p.x() < 0 || p.x() >= MAP_WIDTH || p.y() < 0 || p.y() >= MAP_HEIGHT) {
                return true;
            }
            return greenGardenMap.getBlockAt(p) != null;
        }

        @Override
        public Optional<Position> playerPosition() {
            if (player == null || player.isDead()) {
                return Optional.empty();
            }
            return Optional.of(player.getPosition());
        }
    }
}
