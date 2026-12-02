package nangorblast.world;

import nangorblast.contract.Direction;
import nangorblast.contract.Position;

import java.util.Optional;

/** Utilitas jarak dan arah pada grid. Dipisah karena {@code contract.Position} hanya punya {@code move}. */
public final class Tiles {
    private Tiles() { }

    public static Position step(Position p, Direction d, int steps) {
        return new Position(p.x() + d.getDx() * steps, p.y() + d.getDy() * steps);
    }

    public static int manhattan(Position a, Position b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y());
    }

    /** Arah dari {@code from} ke {@code to} bila sebaris/sekolom (dan bukan tile yang sama). */
    public static Optional<Direction> alignedDirection(Position from, Position to) {
        if (from.equals(to)) return Optional.empty();
        if (from.y() == to.y()) return Optional.of(to.x() > from.x() ? Direction.RIGHT : Direction.LEFT);
        if (from.x() == to.x()) return Optional.of(to.y() > from.y() ? Direction.DOWN : Direction.UP);
        return Optional.empty();
    }
}
