package nangorblast.map.block;

import nangorblast.contract.Block;
import nangorblast.contract.BombType;
import nangorblast.contract.Position;
import nangorblast.contract.PowerUpSpawner;

/**
 * F04.2.2: Destructible Block (D) — dapat dihancurkan oleh semua jenis bom
 * dan dapat memicu kemunculan Power-Up ketika hancur.
 */
public class DestructibleBlock extends Block {
    private final PowerUpSpawner powerUpSpawner;

    public DestructibleBlock(Position position) {
        this(position, null);
    }

    public DestructibleBlock(Position position, PowerUpSpawner powerUpSpawner) {
        super(position);
        this.powerUpSpawner = powerUpSpawner;
    }

    @Override
    public boolean isDestroyedBy(BombType type) {
        return type != null;
    }

    @Override
    public void destroy() {
        if (!active) {
            return;
        }
        deactivate();
        if (powerUpSpawner != null) {
            powerUpSpawner.onBlockDestroyed(position);
        }
    }
}
