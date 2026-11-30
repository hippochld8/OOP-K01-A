package nangorblast.contract;

/**
 * Dikirim oleh Normal Enemy (Member 5) saat dikalahkan.
 *
 * @param scoreValue skor dari atribut scoreValue milik Enemy (Spesifikasi F05.1, F08.1: 100)
 */
public record EnemyDefeated(int scoreValue) implements GameEvent { }
