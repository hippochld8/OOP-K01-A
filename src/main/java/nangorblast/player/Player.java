package nangorblast.player;

import nangorblast.contract.DamageSource;
import nangorblast.contract.Damageable;
import nangorblast.contract.Direction;
import nangorblast.contract.Entity;
import nangorblast.contract.Position;

import java.util.HashSet;
import java.util.Set;

/*
 * F01 Player (Member 3).
 * Player IS-A Entity (has a position) and IS-A Damageable (can take damage).
 * All limits (max 5 lives, 3 bombs, range 5, speed x2) live only in this class,
 * because the fields are private. GameEngine only calls methods.
 * All methods are called from the game-loop thread while holding the GameEngine lock.
 */
public class Player extends Entity implements Damageable {
    // Start values and limits (spec F01.1, F06.2)
    public static final int START_LIVES = 3;
    public static final int MAX_LIVES = 5;
    public static final int START_BOMB_CAPACITY = 1;
    public static final int MAX_BOMB_CAPACITY = 3;
    public static final int START_BLAST_RANGE = 1;
    public static final int MAX_BLAST_RANGE = 5;
    public static final double START_SPEED = 1.0;
    public static final double SPEED_CHANGE = 0.5;
    public static final double MAX_SPEED = 2.0;
    public static final double INVULNERABLE_DURATION = 1.5;
    public static final double MOVE_DELAY = 0.2; // seconds per tile at speed 1.0 (team decision)

    private int lives, bombCapacity, blastRange, activeBombs;
    private double speed;
    private boolean remoteUnlocked;
    private Direction direction;
    private double invulnerableTimer;              // > 0 means invulnerable
    private double moveCooldown;                   // > 0 means can't move yet
    private final Set<Long> hitBy = new HashSet<>(); // activationIds that already hit the player

    public Player(Position spawn) {
        super(spawn);
        this.lives = START_LIVES;
        this.bombCapacity = START_BOMB_CAPACITY;
        this.blastRange = START_BLAST_RANGE;
        this.speed = START_SPEED;
        this.direction = Direction.DOWN;
    }

    // timers: called every frame by GameEngine.update()
    public void tick(double deltaSeconds) {
        if (invulnerableTimer > 0) {
            invulnerableTimer = Math.max(0, invulnerableTimer - deltaSeconds);
        }
        if (moveCooldown > 0) {
            moveCooldown = Math.max(0, moveCooldown - deltaSeconds);
        }
    }

    // movement (F01.2.1)
    public void face(Direction direction) {
        this.direction = direction;
    }

    public boolean canMove() {
        return moveCooldown <= 0;
    }

    // GameEngine checks walls before calling this
    public void moveTo(Position next) {
        setPosition(next);
        moveCooldown = MOVE_DELAY / speed;
    }

    // limiter methods
    public boolean canPlaceBomb() {
        return activeBombs < bombCapacity;
    }

    public boolean canBeDamaged() {
        return invulnerableTimer <= 0 && lives > 0;
    }

    // bombs (F01.2.5)
    public void onBombPlaced() {
        activeBombs++;
    }

    public void onBombExploded() {
        if (activeBombs > 0) {
            activeBombs--;
        }
    }

    // damage and lives (F01.2.2): always -1 life, ignore repeats of the same activationId
    @Override
    public void takeDamage(DamageSource source) {
        if (!canBeDamaged()) {
            return;
        }
        if (!hitBy.add(source.getActivationId())) {
            return;
        }
        lives--;
        invulnerableTimer = INVULNERABLE_DURATION;
    }

    public boolean isDead() {
        return lives <= 0;
    }

    // power-up effects (F06.2)
    public void addLife() {
        lives = Math.min(MAX_LIVES, lives + 1);
    }

    public void increaseBombCapacity() {
        bombCapacity = Math.min(MAX_BOMB_CAPACITY, bombCapacity + 1);
    }

    public void increaseBlastRange() {
        blastRange = Math.min(MAX_BLAST_RANGE, blastRange + 1);
    }

    public void increaseSpeed() {
        speed = Math.min(MAX_SPEED, speed + SPEED_CHANGE);
    }

    public void unlockRemote() {
        remoteUnlocked = true;
    }

    // get methods
    public int getLives() {
        return lives;
    }

    public int getBombCapacity() {
        return bombCapacity;
    }

    public int getBlastRange() {
        return blastRange;
    }

    public int getActiveBombs() {
        return activeBombs;
    }

    public double getSpeed() {
        return speed;
    }

    public Direction getDirection() {
        return direction;
    }

    public boolean getInvulnerable() {
        return invulnerableTimer > 0;
    }

    public boolean isRemoteUnlocked() {
        return remoteUnlocked;
    }
}