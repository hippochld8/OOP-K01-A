package nangorblast.enemy;

import nangorblast.contract.Direction;
import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Queue;
import java.util.Set;

/** BFS pada grid 4 arah. Map hanya 14x10 sehingga biayanya dapat diabaikan per tick. */
public final class Pathfinder {
    private Pathfinder() { }

    /** Jarak jalan kaki (jumlah tile) dari {@code from} ke {@code to}; kosong jika lebih jauh dari {@code limit} atau tak terjangkau. */
    public static OptionalInt distance(Position from, Position to, WorldView world, int limit) {
        if (from.equals(to)) return OptionalInt.of(0);
        Map<Position, Integer> depth = new HashMap<>();
        Queue<Position> queue = new ArrayDeque<>();
        depth.put(from, 0);
        queue.add(from);
        while (!queue.isEmpty()) {
            Position cur = queue.remove();
            int d = depth.get(cur);
            if (d >= limit) continue;
            for (Direction dir : Direction.values()) {
                Position next = cur.move(dir);
                if (depth.containsKey(next) || !world.isWalkable(next)) continue;
                if (next.equals(to)) return OptionalInt.of(d + 1);
                depth.put(next, d + 1);
                queue.add(next);
            }
        }
        return OptionalInt.empty();
    }

    /** Langkah pertama menuju goal terdekat; kosong jika sudah di goal atau tidak terjangkau. */
    public static Optional<Position> firstStep(Position from, Collection<Position> goals, WorldView world) {
        Set<Position> goalSet = new HashSet<>(goals);
        if (goalSet.isEmpty() || goalSet.contains(from)) return Optional.empty();

        Map<Position, Position> parent = new HashMap<>();
        Queue<Position> queue = new ArrayDeque<>();
        parent.put(from, from);
        queue.add(from);

        while (!queue.isEmpty()) {
            Position cur = queue.remove();
            for (Direction d : Direction.values()) {
                Position next = cur.move(d);
                if (parent.containsKey(next) || !world.isWalkable(next)) continue;
                parent.put(next, cur);
                if (goalSet.contains(next)) {
                    Position step = next;
                    while (!parent.get(step).equals(from)) step = parent.get(step);
                    return Optional.of(step);
                }
                queue.add(next);
            }
        }
        return Optional.empty();
    }
}
