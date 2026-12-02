package nangorblast.boss;

import nangorblast.contract.Direction;
import nangorblast.contract.Position;
import nangorblast.world.Tiles;
import nangorblast.world.WorldView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Utilitas garis lurus yang berhenti sebelum Block / batas map (F05.3.1 poin 8). */
final class Rays {
    static final int UNLIMITED = 64;

    private Rays() { }

    static List<Position> ray(Position from, Direction d, int maxLength, WorldView world) {
        List<Position> tiles = new ArrayList<>();
        Position p = from;
        for (int i = 0; i < maxLength; i++) {
            p = p.move(d);
            if (world.blocksAttack(p)) break;
            tiles.add(p);
        }
        return tiles;
    }

    /** Arah ke player jika sebaris/sekolom, dalam jangkauan, dan garis tidak terhalang Block. */
    static Optional<Direction> clearLineToPlayer(Boss boss, WorldView world, int maxRange) {
        Optional<Position> player = world.playerPosition();
        if (player.isEmpty()) return Optional.empty();
        Position from = boss.getPosition();
        Optional<Direction> dir = Tiles.alignedDirection(from, player.get());
        if (dir.isEmpty() || Tiles.manhattan(from, player.get()) > maxRange) return Optional.empty();
        return ray(from, dir.get(), maxRange, world).contains(player.get()) ? dir : Optional.empty();
    }
}
