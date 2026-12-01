package nangorblast.contract;

public interface EventBus {
    <T extends GameEvent> void subscribe(Class<T> eventType, GameEventListener<T> listener);
    <T extends GameEvent> void publish(T event);
}
