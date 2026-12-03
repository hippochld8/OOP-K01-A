// belom 2 atribut lagi

public class Player {
    private int lives, bombCapacity, blastRange, activeBombs;
    private double speed;
    private boolean invulnerable, remoteUnlocked;

    public Player() {
        this.lives = 3;
        this.bombCapacity = 1;
        this.blastRange = 1;
        this.speed = 1.0;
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
