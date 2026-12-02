package nangorblast.map.block;

import nangorblast.contract.Block;
import nangorblast.contract.BombType;
import nangorblast.contract.Position;

/**
 * F04.2.1: Indestructible Block (#) — tidak dapat dihancurkan oleh jenis bom apa pun.
 */
public class IndestructibleBlock extends Block {
    public IndestructibleBlock(Position position) {
        super(position);
    }

    @Override
    public boolean isDestroyedBy(BombType type) {
        return false;
    }

    @Override
    public void destroy() {
        // Tidak pernah hancur; tetap aktif pada peta.
    }
}
