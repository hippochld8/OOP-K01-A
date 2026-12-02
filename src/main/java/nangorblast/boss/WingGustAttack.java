package nangorblast.boss;

import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Area di sekitar Draco: 8 tile (radius 1); fase 2: 24 tile (radius 2). 1 dtk. */
public final class WingGustAttack implements AttackPattern {
    private Set<Position> tiles = Set.of();

    @Override public String name() { return "Wing Gust"; }
    @Override public boolean grantsVulnerability() { return false; }
    @Override public boolean canUse(Boss boss, WorldView world) { return true; }

    @Override
    public void lock(Boss boss, WorldView world) {
        int radius = boss.getCurrentPhase() == 1 ? 1 : 2;
        Position c = boss.getPosition();
        List<Position> out = new ArrayList<>();
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx == 0 && dy == 0) continue;
                Position p = new Position(c.x() + dx, c.y() + dy);
                if (!world.blocksAttack(p)) out.add(p); // tile Block / luar map tidak ikut terkena
            }
        }
        tiles = Set.copyOf(out);
    }

    @Override public Set<Position> warningTiles() { return tiles; }
    @Override public Set<Position> dangerTiles() { return tiles; }
    @Override public double activeDuration() { return 1.0; }
}
