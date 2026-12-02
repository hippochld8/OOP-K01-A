package nangorblast.boss;

import nangorblast.contract.DamageSource;
import nangorblast.contract.EventBus;
import nangorblast.contract.Position;

import java.util.List;
import java.util.Random;

/** Boss Green Garden (F05.3.2): 8 health, 2 fase, 4 serangan, skor 500. */
public final class Draco extends Boss {
    public static final String NAME = "Draco";
    public static final int MAX_HEALTH = 8;
    public static final int SCORE_VALUE = 500;

    public Draco(Position start, EventBus bus) {
        this(start, bus, new Random(), defaultPatterns());
    }

    /** Konstruktor injeksi: Random dan daftar pola dapat diganti, terutama untuk pengujian deterministik. */
    public Draco(Position start, EventBus bus, Random random, List<AttackPattern> patterns) {
        super(NAME, start, MAX_HEALTH, SCORE_VALUE, bus, random, patterns);
    }

    @Override
    public void takeDamage(DamageSource source) { applyDamage(source); }

    /** Empat pola standar Draco. */
    public static List<AttackPattern> defaultPatterns() {
        return List.of(new FireBreathAttack(), new BiteAttack(), new SwoopAttack(), new WingGustAttack());
    }
}
