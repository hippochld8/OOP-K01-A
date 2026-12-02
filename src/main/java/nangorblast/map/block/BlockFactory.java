package nangorblast.map.block;

import nangorblast.contract.Block;
import nangorblast.contract.Position;
import nangorblast.contract.PowerUpSpawner;

import java.util.Optional;

/**
 * Factory Pattern untuk membuat instansi Block dari simbol peta F07.2.
 */
public final class BlockFactory {
    private BlockFactory() {}

    public static Optional<Block> createFromSymbol(
        char symbol,
        Position position,
        PowerUpSpawner powerUpSpawner
    ) {
        return switch (symbol) {
            case '#' -> Optional.of(new IndestructibleBlock(position));
            case 'D' -> Optional.of(new DestructibleBlock(position, powerUpSpawner));
            case 'R' -> Optional.of(new ReinforcedBlock(position));
            default -> Optional.empty();
        };
    }

    public static char symbolFor(Block block) {
        if (block instanceof IndestructibleBlock) {
            return '#';
        }
        if (block instanceof DestructibleBlock) {
            return 'D';
        }
        if (block instanceof ReinforcedBlock) {
            return 'R';
        }
        return '.';
    }
}
