package nangorblast.boss;

import nangorblast.contract.Direction;
import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.Set;

/** Garis lurus ke arah player. 1 dtk, fase 2: 0,5 dtk. Boss rentan setelahnya. */
public final class FireBreathAttack implements AttackPattern {
    private Set<Position> tiles = Set.of();
    private double duration = 1.0;

    @Override public String name() { return "Fire Breath"; }
    @Override public boolean grantsVulnerability() { return true; }

    @Override
    public boolean canUse(Boss boss, WorldView world) {
        return Rays.clearLineToPlayer(boss, world, Rays.UNLIMITED).isPresent();
    }

    @Override
    public void lock(Boss boss, WorldView world) {
        Direction d = Rays.clearLineToPlayer(boss, world, Rays.UNLIMITED).orElseThrow();
        boss.face(d);
        tiles = Set.copyOf(Rays.ray(boss.getPosition(), d, Rays.UNLIMITED, world));
        duration = boss.getCurrentPhase() == 1 ? 1.0 : 0.5;
    }

    @Override public Set<Position> warningTiles() { return tiles; }
    @Override public Set<Position> dangerTiles() { return tiles; }
    @Override public double activeDuration() { return duration; }
}
