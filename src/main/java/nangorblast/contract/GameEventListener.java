package nangorblast.contract;

/**
 * Listener untuk satu jenis event (design pattern Observer).
 *
 * @param <T> jenis event yang didengarkan, misalnya Win atau EnemyDefeated
 */
public interface GameEventListener<T extends GameEvent> {
    void onEvent(T event);
}
