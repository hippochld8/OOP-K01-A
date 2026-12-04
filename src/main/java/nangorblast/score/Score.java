package nangorblast.score;

import nangorblast.contract.BossDefeated;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.EventBus;
import nangorblast.contract.Win;

/**
 * F08 Score (Member 3).
 *
 * Observer pattern: Score tidak dipanggil langsung oleh musuh atau GameEngine.
 * Score hanya "mendengarkan" event di EventBus, lalu menambah poin sendiri.
 *   - EnemyDefeated -> + scoreValue (Normal Enemy = 100)
 *   - BossDefeated  -> + scoreValue (Draco = 500)
 *   - Win           -> + 100 per nyawa tersisa + 10 per detik tersisa
 * (Spesifikasi F08.1.)
 *
 * Satu objek Score dibuat sekali di GameEngine dan di-reset() saat restart,
 * supaya listener tidak terdaftar dua kali.
 */
public class Score {
    public static final int BONUS_PER_LIFE = 100;
    public static final int BONUS_PER_SECOND = 10;

    private int total;

    public Score(EventBus eventBus) {
        // Tiap baris di bawah adalah listener (GameEventListener<T>) yang ditulis singkat (lambda):
        // "kalau event jenis ini datang, jalankan method ini".
        // Java tidak mengizinkan satu kelas implements GameEventListener<..> dua kali,
        // jadi tiap jenis event punya listener kecilnya sendiri.
        eventBus.subscribe(EnemyDefeated.class, event -> add(event.scoreValue()));
        eventBus.subscribe(BossDefeated.class, event -> add(event.scoreValue()));
        eventBus.subscribe(Win.class, event -> add(winBonus(event.livesLeft(), event.secondsLeft())));
    }

    /** Bonus WIN (F08.1): 100 per nyawa + 10 per detik tersisa. */
    public static int winBonus(int livesLeft, int secondsLeft) {
        return livesLeft * BONUS_PER_LIFE + secondsLeft * BONUS_PER_SECOND;
    }

    // synchronized: kalau dua thread menambah skor bersamaan, tidak ada poin yang hilang.
    private synchronized void add(int points) {
        total += points;
    }

    public synchronized int getTotal() {
        return total;
    }

    /** Dipanggil saat restart (F08.1: skor kembali ke 0). */
    public synchronized void reset() {
        total = 0;
    }
}
