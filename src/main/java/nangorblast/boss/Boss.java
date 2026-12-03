package nangorblast.boss;

import nangorblast.contract.BossDefeated;
import nangorblast.contract.DamageSource;
import nangorblast.contract.DamageType;
import nangorblast.contract.Direction;
import nangorblast.contract.EventBus;
import nangorblast.contract.GameEvent;
import nangorblast.contract.Position;
import nangorblast.enemy.Enemy;
import nangorblast.world.WorldView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Kerangka umum Boss (F05.3.1). Subclass (Draco, Leviathan, ...) cukup menyediakan daftar
 * {@link AttackPattern} dan memanggil {@code applyDamage} dari {@code takeDamage}.
 * Mesin state COOLDOWN -> WARNING -> ACTIVE -> COOLDOWN ada di sini.
 */
public abstract class Boss extends Enemy {
    public enum State { COOLDOWN, WARNING, ACTIVE }

    public static final double WARNING_SECONDS = 1.0;
    public static final double COOLDOWN_SECONDS = 5.0;
    public static final double VULNERABLE_SECONDS = 4.0;
    private static final double RETRY_SECONDS = 0.5; // bila tidak ada pola yang bisa dipakai

    private final String name;
    protected final int maxHealth;
    private final Random random;
    private final List<AttackPattern> patterns;

    protected volatile int currentPhase = 1;
    protected volatile Direction direction = Direction.DOWN;
    protected volatile AttackPattern attackPattern;
    protected volatile boolean vulnerable;
    private volatile double attackCooldown = COOLDOWN_SECONDS;
    private volatile State state = State.COOLDOWN;
    private volatile Set<Position> warningTiles = Set.of();
    private volatile Set<Position> dangerTiles = Set.of();
    private volatile long lastActivationId; // 0 = belum pernah menyerang

    // hanya diakses thread Enemy Loop
    private AttackPattern lastPattern;
    private double vulnerableLeft;
    private double stateTimer;
    private double activeDuration;

    protected Boss(String name, Position start, int maxHealth, int scoreValue,
                   EventBus bus, Random random, List<AttackPattern> patterns) {
        super(start, maxHealth, 0.0, scoreValue, bus);
        if (patterns == null || patterns.isEmpty()) throw new IllegalArgumentException("boss butuh minimal 1 pola serangan");
        this.name = name;
        this.maxHealth = maxHealth;
        this.random = random;
        this.patterns = List.copyOf(patterns);
    }

    @Override
    public void update(double dt, WorldView world) {
        if (!isActive()) return;
        switch (state) {
            case COOLDOWN -> tickCooldown(dt, world);
            case WARNING -> {
                stateTimer -= dt;
                if (stateTimer <= 0) activate();
            }
            case ACTIVE -> {
                stateTimer += dt;
                double elapsed = Math.min(stateTimer, activeDuration);
                attackPattern.onActiveTick(this, elapsed, activeDuration);
                if (stateTimer >= activeDuration) finishAttack();
            }
        }
    }

    private void tickCooldown(double dt, WorldView world) {
        attackCooldown -= dt;
        if (vulnerableLeft > 0) {
            vulnerableLeft -= dt;
            vulnerable = vulnerableLeft > 0;
        }
        if (attackCooldown <= 0) beginAttack(world);
    }

    private void beginAttack(WorldView world) {
        List<AttackPattern> usable = new ArrayList<>();
        for (AttackPattern p : patterns) if (p.canUse(this, world)) usable.add(p);
        if (usable.isEmpty()) {
            attackCooldown = RETRY_SECONDS;
            return;
        }
        // tidak mengulang serangan yang sama selama masih ada alternatif
        List<AttackPattern> candidates = new ArrayList<>(usable);
        if (candidates.size() > 1) candidates.remove(lastPattern);

        AttackPattern chosen = candidates.get(random.nextInt(candidates.size()));
        chosen.lock(this, world);
        attackPattern = chosen;
        vulnerable = false;
        vulnerableLeft = 0;
        warningTiles = Set.copyOf(chosen.warningTiles());
        stateTimer = WARNING_SECONDS;
        state = State.WARNING;
    }

    private void activate() {
        activeDuration = attackPattern.activeDuration();
        stateTimer = 0;
        warningTiles = Set.of();
        dangerTiles = Set.copyOf(attackPattern.dangerTiles());
        lastActivationId = DamageSource.nextActivationId(); // id global agar tidak kembar dengan ledakan bom
        state = State.ACTIVE;
        attackPattern.onActivate(this);
    }

    private void finishAttack() {
        dangerTiles = Set.of();
        lastPattern = attackPattern;
        attackCooldown = COOLDOWN_SECONDS;
        vulnerableLeft = lastPattern.grantsVulnerability() ? VULNERABLE_SECONDS : 0;
        vulnerable = vulnerableLeft > 0;
        state = State.COOLDOWN;
    }

    // ---- hook dari Enemy.applyDamage ----

    @Override
    protected boolean canTakeDamage() { return vulnerable; }

    @Override
    protected void afterDamage(int remaining) {
        if (remaining > 0 && remaining * 2 <= maxHealth) currentPhase = 2;
    }

    @Override
    protected void onDefeated() {
        vulnerable = false;
        warningTiles = Set.of();
        dangerTiles = Set.of();
    }

    @Override
    protected GameEvent createDefeatEvent() {
        return new BossDefeated(getScoreValue());
    }

    // ---- dipakai AttackPattern (satu package) ----

    void relocate(Position p) { moveTo(p); }

    void face(Direction d) { this.direction = d; }

    // ---- query untuk collision system dan renderer ----

    /** True jika p terkena serangan yang sedang aktif atau kontak langsung dengan tubuh boss. */
    public boolean isDangerous(Position p) {
        return isActive() && (p.equals(getPosition()) || (state == State.ACTIVE && dangerTiles.contains(p)));
    }

    /** activationId serangan yang sedang/terakhir berjalan (0 bila boss belum pernah menyerang). */
    public long getActivationId() { return lastActivationId; }

    /**
     * Sumber damage untuk serangan yang sedang aktif. Player cukup memanggil
     * {@code player.takeDamage(boss.currentAttackSource())} bila {@link #isDangerous} bernilai true;
     * activationId yang sama tidak akan melukai Player dua kali dalam satu serangan.
     */
    public DamageSource currentAttackSource() {
        return new DamageSource(DamageType.BOSS_ATTACK, null, lastActivationId);
    }

    public String getName() { return name; }
    public int getMaxHealth() { return maxHealth; }
    public int getCurrentPhase() { return currentPhase; }
    public Direction getDirection() { return direction; }
    public boolean isVulnerable() { return vulnerable; }
    public State getState() { return state; }
    public AttackPattern getAttackPattern() { return attackPattern; }
    public double getAttackCooldown() { return Math.max(0, attackCooldown); }
    public Set<Position> getWarningTiles() { return warningTiles; }
    public Set<Position> getDangerTiles() { return dangerTiles; }
}
