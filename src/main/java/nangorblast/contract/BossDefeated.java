package nangorblast.contract;

/**
 * Dikirim oleh Boss (Member 5) saat dikalahkan.
 *
 * @param scoreValue skor Boss (Spesifikasi F08.1: Draco = 500)
 */
public record BossDefeated(int scoreValue) implements GameEvent { }
