package nangorblast.score;

import nangorblast.contract.BossDefeated;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.EventBus;

/**
 * BXX Kreativitas (Combo Kill Streak Multiplier) + Observer Pattern:
 * Mengalahkan lebih dari satu musuh dalam rentang 4 detik (atau lewat ledakan berantai)
 * menghasilkan bonus skor combo (+50 x (combo - 1)).
 */
public class ComboTracker {
    public static final double COMBO_WINDOW_SECONDS = 4.0;
    public static final int BONUS_PER_COMBO_STEP = 50;

    private int streak;
    private double remainingWindow;
    private int totalComboBonus;
    private int lastAwardedBonus;

    public ComboTracker(EventBus eventBus) {
        if (eventBus != null) {
            eventBus.subscribe(EnemyDefeated.class, e -> registerKill());
            eventBus.subscribe(BossDefeated.class, e -> registerKill());
        }
    }

    private synchronized void registerKill() {
        if (remainingWindow > 0) {
            streak++;
        } else {
            streak = 1;
        }
        remainingWindow = COMBO_WINDOW_SECONDS;
        if (streak >= 2) {
            lastAwardedBonus = BONUS_PER_COMBO_STEP * (streak - 1);
            totalComboBonus += lastAwardedBonus;
        } else {
            lastAwardedBonus = 0;
        }
    }

    public synchronized void tick(double deltaSeconds) {
        if (remainingWindow > 0 && deltaSeconds > 0) {
            remainingWindow = Math.max(0.0, remainingWindow - deltaSeconds);
            if (remainingWindow == 0.0) {
                streak = 0;
            }
        }
    }

    public synchronized int getStreak() {
        return streak;
    }

    public synchronized double getRemainingWindow() {
        return remainingWindow;
    }

    public synchronized int getTotalComboBonus() {
        return totalComboBonus;
    }

    public synchronized int consumeLastAwardedBonus() {
        int val = lastAwardedBonus;
        lastAwardedBonus = 0;
        return val;
    }

    public synchronized void reset() {
        streak = 0;
        remainingWindow = 0.0;
        totalComboBonus = 0;
        lastAwardedBonus = 0;
    }
}
