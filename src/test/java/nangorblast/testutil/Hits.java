package nangorblast.testutil;

import nangorblast.contract.BombType;
import nangorblast.contract.DamageSource;
import nangorblast.contract.DamageType;

/** Pembuat DamageSource uji; setiap pemanggilan memakai activationId baru (= Explosion baru). */
public final class Hits {
    private Hits() { }

    private static DamageSource bomb(BombType type) {
        return new DamageSource(DamageType.BOMB, type, DamageSource.nextActivationId());
    }

    public static DamageSource normal() { return bomb(BombType.NORMAL); }
    public static DamageSource remote() { return bomb(BombType.REMOTE); }
    public static DamageSource pumped() { return bomb(BombType.PUMPED); }

    public static DamageSource withId(BombType type, long activationId) {
        return new DamageSource(DamageType.BOMB, type, activationId);
    }
}
