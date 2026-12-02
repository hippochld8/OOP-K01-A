package nangorblast.enemy;

import nangorblast.contract.DamageSource;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.EventBus;
import nangorblast.contract.GameEvent;
import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.List;
import java.util.Objects;

/** Normal Enemy (F05.2): 1 nyawa, skor 100, perilaku ditentukan oleh {@link MovementStrategy}. */
public final class NormalEnemy extends Enemy {
    public static final int HEALTH = 1;
    public static final int SCORE_VALUE = 100;
    public static final double DEFAULT_SPEED = 2.0; // tile per detik
    private static final int MAX_STEPS_PER_UPDATE = 4;

    private final MovementStrategy movement;
    private double moveProgress;

    public NormalEnemy(Position start, double speed, MovementStrategy movement, EventBus bus) {
        super(start, HEALTH, speed, SCORE_VALUE, bus);
        this.movement = Objects.requireNonNull(movement);
    }

    /** Patrol Enemy: hanya mengikuti jalur. */
    public static NormalEnemy patrol(List<Position> route, EventBus bus) {
        return new NormalEnemy(route.get(0), DEFAULT_SPEED, new PatrolMovement(route), bus);
    }

    /** Chase Enemy: patrol, lalu mengejar saat player masuk jarak deteksi. */
    public static NormalEnemy chaser(List<Position> route, EventBus bus) {
        return new NormalEnemy(route.get(0), DEFAULT_SPEED, new ChaseMovement(new PatrolMovement(route)), bus);
    }

    @Override
    public void update(double dt, WorldView world) {
        if (!isActive()) return;
        movement.observe(getPosition(), world);

        moveProgress += dt * getSpeed();
        int steps = 0;
        while (moveProgress >= 1.0 && steps++ < MAX_STEPS_PER_UPDATE) {
            moveProgress -= 1.0;
            movement.nextStep(getPosition(), world).ifPresent(this::moveTo);
            movement.observe(getPosition(), world);
        }
        if (moveProgress >= 1.0) moveProgress = 0; // buang sisa jika dt terlalu besar (mis. lag)
    }

    @Override
    public void takeDamage(DamageSource source) { applyDamage(source); }

    public EnemyState getState() { return movement.state(); }

    @Override
    protected GameEvent createDefeatEvent() {
        return new EnemyDefeated(getScoreValue());
    }
}
