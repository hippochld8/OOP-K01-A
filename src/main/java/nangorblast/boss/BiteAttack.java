package nangorblast.boss;

import nangorblast.contract.Direction;
import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.Set;

/** Tile di depan Draco. 0,75 dtk; jangkauan 1 tile, fase 2: 2 tile. */
public final class BiteAttack implements AttackPattern {
    private Set<Position> tiles = Set.of();

    private static int range(Boss boss) { return boss.getCurrentPhase() == 1 ? 1 : 2; }

    @Override public String name() { return "Bite"; }
    @Override public boolean grantsVulnerability() { return false; }

    @Override
    public boolean canUse(Boss boss, WorldView world) {
        return Rays.clearLineToPlayer(boss, world, range(boss)).isPresent();
    }

    @Override
    public void lock(Boss boss, WorldView world) {
        int range = range(boss);
        Direction d = Rays.clearLineToPlayer(boss, world, range).orElseThrow();
        boss.face(d);
        tiles = Set.copyOf(Rays.ray(boss.getPosition(), d, range, world));
    }

    @Override public Set<Position> warningTiles() { return tiles; }
    @Override public Set<Position> dangerTiles() { return tiles; }
    @Override public double activeDuration() { return 0.75; }
}
