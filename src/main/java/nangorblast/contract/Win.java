package nangorblast.contract;

/**
 * Dikirim oleh alur game (Member 1) saat kondisi WIN tercapai.
 * Score memberi bonus 100 per nyawa dan 10 per detik tersisa (Spesifikasi F08.1).
 *
 * @param livesLeft   nyawa player yang tersisa
 * @param secondsLeft sisa timer dalam detik bulat
 */
public record Win(int livesLeft, int secondsLeft) implements GameEvent { }
