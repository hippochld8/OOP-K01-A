package nangorblast.world;

import nangorblast.contract.Block;
import nangorblast.contract.BombType;
import nangorblast.contract.GameMap;
import nangorblast.contract.Position;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GameMapWorldViewTest {

    private static final class FakeBlock extends Block {
        FakeBlock(Position p) { super(p); }
        @Override public boolean isDestroyedBy(BombType type) { return true; }
        @Override public void destroy() { deactivate(); }
    }

    private final FakeBlock block = new FakeBlock(new Position(3, 3));
    private final GameMap map = new GameMap() {
        @Override public boolean isWalkable(Position p) { return !p.equals(block.getPosition()) || !block.isActive(); }
        @Override public Block getBlockAt(Position p) { return p.equals(block.getPosition()) ? block : null; }
    };
    private Optional<Position> player = Optional.of(new Position(1, 1));
    private final WorldView view = new GameMapWorldView(map, 14, 10, () -> player);

    @Test
    void outsideTheMapIsNeverWalkableAndAlwaysBlocksAttacks() {
        for (Position p : new Position[] {new Position(-1, 0), new Position(0, -1), new Position(14, 0), new Position(0, 10)}) {
            assertFalse(view.isWalkable(p));
            assertTrue(view.blocksAttack(p));
        }
        assertTrue(view.isWalkable(new Position(13, 9)));
    }

    @Test
    void blockStopsAttacksUntilDestroyed() {
        assertTrue(view.blocksAttack(new Position(3, 3)));
        assertFalse(view.isWalkable(new Position(3, 3)));
        block.destroy();
        assertFalse(view.blocksAttack(new Position(3, 3)));
        assertTrue(view.isWalkable(new Position(3, 3)));
    }

    @Test
    void emptyTilesDoNotBlockAttacks() {
        assertFalse(view.blocksAttack(new Position(5, 5)));
    }

    @Test
    void playerPositionComesFromSupplierAndMayBeAbsent() {
        assertEquals(Optional.of(new Position(1, 1)), view.playerPosition());
        player = Optional.empty();
        assertTrue(view.playerPosition().isEmpty());
    }
}
