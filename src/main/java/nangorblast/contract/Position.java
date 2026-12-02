package nangorblast.contract;

public record Position(int x, int y) {
    public Position move(Direction direction) {
        return new Position(x + direction.getDx(), y + direction.getDy());
    }
}
