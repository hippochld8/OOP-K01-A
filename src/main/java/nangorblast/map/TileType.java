package nangorblast.map;

/**
 * Jenis tile dasar pada peta Green Garden sesuai F07.2 dan F07.3.1.
 */
public enum TileType {
    FLOOR('.'),
    EXIT('X'),
    INDESTRUCTIBLE_BLOCK('#'),
    DESTRUCTIBLE_BLOCK('D'),
    REINFORCED_BLOCK('R');

    private final char symbol;

    TileType(char symbol) {
        this.symbol = symbol;
    }

    public char getSymbol() {
        return symbol;
    }

    public static TileType fromMapSymbol(char symbol) {
        return switch (symbol) {
            case '#' -> INDESTRUCTIBLE_BLOCK;
            case 'D' -> DESTRUCTIBLE_BLOCK;
            case 'R' -> REINFORCED_BLOCK;
            case 'X' -> EXIT;
            default -> FLOOR;
        };
    }
}
