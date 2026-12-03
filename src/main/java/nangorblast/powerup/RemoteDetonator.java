package nangorblast.powerup;

import nangorblast.player.Player;

/** Remote Detonator: membuka Remote Bomb. Simbol 'r'. */
public class RemoteDetonator implements PowerUp {
    @Override
    public char symbol() {
        return 'r';
    }

    @Override
    public void applyTo(Player player) {
        player.unlockRemote();
    }
}
