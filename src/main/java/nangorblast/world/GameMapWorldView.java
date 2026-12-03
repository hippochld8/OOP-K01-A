package nangorblast.world;

import nangorblast.contract.Block;
import nangorblast.contract.GameMap;
import nangorblast.contract.Position;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Adapter {@link GameMap} (milik Map) menjadi {@link WorldView}. {@code GameMap} tidak punya batas map
 * dan posisi player, jadi keduanya diberikan lewat konstruktor. Koordinat dianggap 0-based:
 * 0 <= x < width dan 0 <= y < height (Map 14x10 -> width 14, height 10).
 */
public final class GameMapWorldView implements WorldView {
    private final GameMap map;
    private final int width;
    private final int height;
    private final Supplier<Optional<Position>> player;

    public GameMapWorldView(GameMap map, int width, int height, Supplier<Optional<Position>> player) {
        this.map = Objects.requireNonNull(map);
        this.player = Objects.requireNonNull(player);
        this.width = width;
        this.height = height;
    }

    private boolean inBounds(Position p) {
        return p.x() >= 0 && p.x() < width && p.y() >= 0 && p.y() < height;
    }

    @Override
    public boolean isWalkable(Position p) {
        return inBounds(p) && map.isWalkable(p);
    }

    @Override
    public boolean blocksAttack(Position p) {
        if (!inBounds(p)) return true;
        Block b = map.getBlockAt(p);
        return b != null && b.isActive();
    }

    @Override
    public Optional<Position> playerPosition() {
        return player.get();
    }
}
