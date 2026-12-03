package nangorblast.boss;

import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.Set;

/**
 * Strategy pattern: satu pola serangan boss. Siklus: canUse -> lock (awal WARNING, arah &amp; target
 * dikunci) -> onActivate -> onActiveTick* -> selesai. Boss lain cukup menyediakan implementasi baru.
 */
public interface AttackPattern {
    String name();

    /** True jika setelah serangan ini boss rentan selama 4 detik pertama cooldown. */
    boolean grantsVulnerability();

    /** Apakah pola ini dapat dipakai pada kondisi/jangkauan saat ini. */
    boolean canUse(Boss boss, WorldView world);

    /** Dipanggil saat WARNING dimulai: mengunci arah, target, dan fase. Tidak berubah hingga selesai. */
    void lock(Boss boss, WorldView world);

    /** Tile yang ditandai '!' selama WARNING. */
    Set<Position> warningTiles();

    /** Tile berbahaya selama serangan aktif. */
    Set<Position> dangerTiles();

    /** Durasi aktif (detik), mengikuti fase saat {@link #lock}. */
    double activeDuration();

    default void onActivate(Boss boss) { }

    default void onActiveTick(Boss boss, double elapsed, double duration) { }
}
