package nangorblast.enemy;

import nangorblast.contract.Position;
import nangorblast.world.Tiles;
import nangorblast.world.WorldView;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Berjalan bolak-balik (ping-pong) pada jalur tile berurutan; berbalik bila ujung jalur atau terhalang. */
public final class PatrolMovement implements MovementStrategy {
    private final List<Position> route;
    private int step = 1;

    public PatrolMovement(List<Position> route) {
        if (route == null || route.isEmpty()) throw new IllegalArgumentException("jalur patrol kosong");
        for (int i = 1; i < route.size(); i++) {
            if (Tiles.manhattan(route.get(i - 1), route.get(i)) != 1) {
                throw new IllegalArgumentException("tile jalur patrol harus bersebelahan: indeks " + i);
            }
        }
        this.route = List.copyOf(route);
    }

    public boolean isOnRoute(Position p) { return route.contains(p); }

    public Set<Position> routeTiles() { return Set.copyOf(route); }

    @Override
    public Optional<Position> nextStep(Position self, WorldView world) {
        int index = route.indexOf(self);
        if (index < 0 || route.size() == 1) return Optional.empty();

        for (int attempt = 0; attempt < 2; attempt++) {
            int next = index + step;
            if (next >= 0 && next < route.size() && world.isWalkable(route.get(next))) {
                return Optional.of(route.get(next));
            }
            step = -step; // ujung jalur atau terhalang -> berbalik
        }
        return Optional.empty();
    }
}
