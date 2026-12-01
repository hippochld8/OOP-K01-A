package nangorblast.contract;

public interface GameView {
    void init();
    void render(GameSnapshot snapshot);
    void close();
}
