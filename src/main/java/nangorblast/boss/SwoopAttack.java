package nangorblast.boss;

import nangorblast.contract.Direction;
import nangorblast.contract.Position;
import nangorblast.world.Tiles;
import nangorblast.world.WorldView;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Draco meluncur ke posisi player pada saat serangan dimulai (target dikunci di awal WARNING).
 * Hanya bila sebaris/sekolom. 1 dtk, fase 2: 0,5 dtk. Boss rentan setelahnya.
 */
public final class SwoopAttack implements AttackPattern {
    private List<Position> path = List.of();
    private double duration = 1.0;

    @Override public String name() { return "Swoop"; }
    @Override public boolean grantsVulnerability() { return true; }

    @Override
    public boolean canUse(Boss boss, WorldView world) {
        return Rays.clearLineToPlayer(boss, world, Rays.UNLIMITED).isPresent();
    }

    @Override
    public void lock(Boss boss, WorldView world) {
        Position target = world.playerPosition().orElseThrow();
        Direction d = Tiles.alignedDirection(boss.getPosition(), target).orElseThrow();
        boss.face(d);
        path = List.copyOf(Rays.ray(boss.getPosition(), d, Tiles.manhattan(boss.getPosition(), target), world));
        duration = boss.getCurrentPhase() == 1 ? 1.0 : 0.5;
    }

    @Override public Set<Position> warningTiles() { return new LinkedHashSet<>(path); }
    @Override public Set<Position> dangerTiles() { return new LinkedHashSet<>(path); }
    @Override public double activeDuration() { return duration; }

    @Override
    public void onActiveTick(Boss boss, double elapsed, double total) {
        if (path.isEmpty()) return;
        int idx = Math.min(path.size() - 1, (int) Math.floor(elapsed / total * path.size()));
        boss.relocate(path.get(idx)); // berhenti di target atau tile terakhir sebelum Block
    }
}
