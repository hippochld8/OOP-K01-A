package nangorblast.powerup;

import nangorblast.player.Player;

/** Heart: nyawa +1 (maks 5). Simbol 'h'. */
public class Heart implements PowerUp {
    @Override
    public char symbol() {
        return 'h';
    }

    @Override
    public void applyTo(Player player) {
        player.addLife();
    }
}
