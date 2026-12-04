package nangorblast.powerup;

import nangorblast.player.Player;

/** Fire Up: jangkauan ledakan +1 (maks 5). Simbol 'f'. */
public class FireUp implements PowerUp {
    @Override
    public char symbol() {
        return 'f';
    }

    @Override
    public void applyTo(Player player) {
        player.increaseBlastRange();
    }
}
