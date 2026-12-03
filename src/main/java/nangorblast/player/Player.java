package nangorblast.player;

import nangorblast.contract.Entity;
import nangorblast.contract.Position;

public class Player extends Entity {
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
    public static final double MOVE_DELAY = 0.2;
    
    private int lives, bombCapacity, blastRange, activeBombs;
    private double speed;
    private boolean invulnerable, remoteUnlocked;

    public Player(Position spawn) {
        super(spawn);
        this.lives = START_LIVES;
        this.bombCapacity = START_BOMB_CAPACITY;
        this.blastRange = START_BLAST_RANGE;
        this.speed = START_SPEED;
    }

    // limiter methods
    public boolean canAddLives() {
        if (lives = 5) {
            return false;
        } else {
            return true;
        }
    }

    public boolean canPutBomb() {
        if (activeBombs < bombCapacity) {
            true;
        } else {
            false;
        }
    }

    public boolean canBeDamaged() {
        if (invulnerable == false) {
            return 1;
        } else {
            return 0;
        }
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

    public boolean getInvulnerable() {
        return invulnerable;
    }

    public boolean getRemoteUnlocked() {
        return remoteUnlocked;
    }
}
