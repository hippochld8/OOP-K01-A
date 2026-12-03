package nangorblast.map.block;

import nangorblast.contract.Block;
import nangorblast.contract.BombType;
import nangorblast.contract.Position;

/**
 * F04.2.3: Reinforced Block (R) — struktur batu kuno khas Green Garden
 * yang hanya dapat dihancurkan oleh Pumped Bomb.
 */
public class ReinforcedBlock extends Block {
    public ReinforcedBlock(Position position) {
        super(position);
    }

    @Override
    public boolean isDestroyedBy(BombType type) {
        return type == BombType.PUMPED;
    }

    @Override
    public void destroy() {
        if (!active) {
            return;
        }
        deactivate();
    }
}
