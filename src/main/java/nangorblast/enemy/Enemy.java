package nangorblast.enemy;

import nangorblast.contract.BombType;
import nangorblast.contract.DamageSource;
import nangorblast.contract.DamageType;
import nangorblast.contract.Damageable;
import nangorblast.contract.Entity;
import nangorblast.contract.EventBus;
import nangorblast.contract.GameEvent;
import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dasar semua musuh (F05.1): {@code Enemy extends Entity implements Damageable}.
 *
 * <p>Threading: {@link #update} hanya dipanggil dari thread Enemy Loop, sedangkan {@link #takeDamage}
 * dipanggil dari thread Bomb dan Map Loop. {@code Entity.position} dan {@code Entity.active} tidak volatile,
 * jadi Enemy menimpa getter/setter-nya dengan salinan volatile agar perubahan terlihat antar-thread.
 * Tidak ada lock yang dipegang saat memanggil kode luar (menghindari deadlock).
 *
 * <p>Template Method: {@link #applyDamage} menetapkan alur baku; subclass mengisi hook
 * {@link #canTakeDamage()}, {@link #afterDamage(int)}, {@link #onDefeated()}, {@link #createDefeatEvent()}.
 */
public abstract class Enemy extends Entity implements Damageable {
    protected final AtomicInteger health;
    protected final double speed;
    protected final int scoreValue;
    protected final EventBus eventBus;

    private volatile Position currentPosition;
    private volatile boolean alive = true;
    private final AtomicBoolean defeated = new AtomicBoolean();
    private final Set<Long> appliedActivations = ConcurrentHashMap.newKeySet();

    protected Enemy(Position start, int health, double speed, int scoreValue, EventBus eventBus) {
        super(Objects.requireNonNull(start));
        if (health <= 0) throw new IllegalArgumentException("health harus > 0");
        if (speed < 0) throw new IllegalArgumentException("speed tidak boleh negatif");
        this.currentPosition = start;
        this.health = new AtomicInteger(health);
        this.speed = speed;
        this.scoreValue = scoreValue;
        this.eventBus = Objects.requireNonNull(eventBus);
    }

    /** Memajukan perilaku enemy sebesar {@code dt} detik. */
    public abstract void update(double dt, WorldView world);

    @Override
    public abstract void takeDamage(DamageSource source);

    /**
     * Alur damage bersama. Hanya damage bertipe BOMB yang berlaku untuk musuh, tiap activationId
     * dihitung sekali, dan event defeat dipublikasikan tepat sekali walau dipanggil bersamaan.
     */
    protected final void applyDamage(DamageSource source) {
        Objects.requireNonNull(source);
        if (source.getType() != DamageType.BOMB) return;
        if (!isActive() || !canTakeDamage()) return;
        if (!appliedActivations.add(source.getActivationId())) return; // aktivasi yang sama sudah mengenai

        int remaining = health.addAndGet(-damageOf(source));
        afterDamage(remaining);
        if (remaining <= 0 && defeated.compareAndSet(false, true)) {
            deactivate();
            onDefeated();
            eventBus.publish(createDefeatEvent());
        }
    }

    /** Pumped Bomb = 2 damage, bomb lain = 1 (F02.2, F05.3.1 poin 5). */
    private static int damageOf(DamageSource source) {
        return source.getBombType() == BombType.PUMPED ? 2 : 1;
    }

    /** Normal Enemy selalu menerima damage; Boss hanya saat rentan. */
    protected boolean canTakeDamage() { return true; }

    protected void afterDamage(int remainingHealth) { }

    protected void onDefeated() { }

    protected abstract GameEvent createDefeatEvent();

    protected final void moveTo(Position p) { setPosition(p); }

    @Override
    public Position getPosition() { return currentPosition; }

    @Override
    public void setPosition(Position position) {
        this.currentPosition = Objects.requireNonNull(position);
        super.setPosition(position);
    }

    @Override
    public boolean isActive() { return alive; }

    @Override
    public void deactivate() {
        alive = false;
        super.deactivate();
    }

    public int getHealth() { return Math.max(0, health.get()); }
    public double getSpeed() { return speed; }
    public int getScoreValue() { return scoreValue; }
}
