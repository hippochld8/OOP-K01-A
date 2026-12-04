package nangorblast.powerup;

import nangorblast.player.Player;

/** Speed Up: kecepatan +50% dari awal (maks +100%). Simbol 's'. */
public class SpeedUp implements PowerUp {
    @Override
    public char symbol() {
        return 's';
    }

    @Override
    public void applyTo(Player player) {
        player.increaseSpeed();
    }
}
