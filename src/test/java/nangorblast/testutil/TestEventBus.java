package nangorblast.testutil;

import nangorblast.contract.EventBus;
import nangorblast.contract.GameEvent;
import nangorblast.contract.GameEventListener;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** EventBus sederhana khusus tes (dispatch per kelas event) agar tes F05 tidak bergantung pada SimpleEventBus milik core. */
public final class TestEventBus implements EventBus {
    private final Map<Class<?>, List<GameEventListener<?>>> listeners = new ConcurrentHashMap<>();
    private final List<GameEvent> published = new CopyOnWriteArrayList<>();

    @Override
    public <T extends GameEvent> void subscribe(Class<T> type, GameEventListener<T> listener) {
        listeners.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>()).add(listener);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends GameEvent> void publish(T event) {
        published.add(event);
        for (GameEventListener<?> l : listeners.getOrDefault(event.getClass(), List.of())) {
            ((GameEventListener<T>) l).onEvent(event);
        }
    }

    public List<GameEvent> published() { return published; }
}
