package nangorblast.core;

import nangorblast.contract.EventBus;
import nangorblast.contract.GameEvent;
import nangorblast.contract.GameEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class SimpleEventBus implements EventBus {
    private static final Logger logger = LoggerFactory.getLogger(SimpleEventBus.class);
    private final Map<Class<? extends GameEvent>, List<GameEventListener<?>>> listeners = new ConcurrentHashMap<>();

    @Override
    public <T extends GameEvent> void subscribe(Class<T> eventType, GameEventListener<T> listener) {
        listeners.computeIfAbsent(eventType, k -> new CopyOnWriteArrayList<>()).add(listener);
        logger.debug("Listener terdaftar untuk event: {}", eventType.getSimpleName());
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends GameEvent> void publish(T event) {
        if (event == null) {
            return;
        }
        logger.info("Event diterbitkan: {}", event);
        List<GameEventListener<?>> eventListeners = listeners.get(event.getClass());
        if (eventListeners != null) {
            for (GameEventListener<?> listener : eventListeners) {
                ((GameEventListener<T>) listener).onEvent(event);
            }
        }
    }
}
