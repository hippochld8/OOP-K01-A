package nangorblast.contract;

public interface Game {
    void movePlayer(Direction direction);
    void placeBomb();
    void selectBombType(BombType type);
    void detonateRemoteBombs();
    void togglePause();
    void restart();
    GameState getState();
    GameMap getMap();
}
