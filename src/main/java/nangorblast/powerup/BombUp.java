package nangorblast.powerup;

import nangorblast.player.Player;

/** Bomb Up: kapasitas bomb +1 (maks 3). Simbol '+'. */
public class BombUp implements PowerUp {
    @Override
    public char symbol() {
        return '+';
    }

    @Override
    public void applyTo(Player player) {
        player.increaseBombCapacity();
    }
}
