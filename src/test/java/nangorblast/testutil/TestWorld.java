package nangorblast.testutil;

import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Dunia uji berbasis teks. '#', 'D', 'R' = block; karakter lain = tile yang dapat dilalui. */
public final class TestWorld implements WorldView {

    /** Teks ditulis per baris; Position(x = kolom, y = baris). Layout Green Garden (F07.3.1), 14 x 10. */
    public static final String[] GREEN_GARDEN = {
            "##############",
            "#P..D...D...X#",
            "#.#.###.#.D..#",
            "#.#...#..E##.#",
            "#D..R...R....#",
            "###.###.###E.#",
            "#.E.D...#....#",
            "#.###.#...B..#",
            "#E....D.....E#",
            "##############"};

    private final char[][] grid;
    private volatile Position player;

    private TestWorld(char[][] grid) { this.grid = grid; }

    public static TestWorld of(String... rows) {
        char[][] g = new char[rows.length][];
        for (int i = 0; i < rows.length; i++) g[i] = rows[i].toCharArray();
        return new TestWorld(g);
    }

    /** Ruang terbuka dikelilingi dinding. */
    public static TestWorld open(int rows, int cols) {
        char[][] g = new char[rows][cols];
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                g[r][c] = (r == 0 || c == 0 || r == rows - 1 || c == cols - 1) ? '#' : '.';
        return new TestWorld(g);
    }

    public List<Position> findAll(char ch) {
        List<Position> out = new ArrayList<>();
        for (int r = 0; r < grid.length; r++)
            for (int c = 0; c < grid[r].length; c++)
                if (grid[r][c] == ch) out.add(new Position(c, r));
        return out;
    }

    public Position find(char ch) { return findAll(ch).get(0); }

    public void set(Position p, char ch) { grid[p.y()][p.x()] = ch; }

    public void setPlayer(Position p) { player = p; }

    public void clearPlayer() { player = null; }

    private boolean inBounds(Position p) {
        return p.y() >= 0 && p.y() < grid.length && p.x() >= 0 && p.x() < grid[p.y()].length;
    }

    private boolean isBlock(Position p) {
        char ch = grid[p.y()][p.x()];
        return ch == '#' || ch == 'D' || ch == 'R';
    }

    @Override public boolean isWalkable(Position p) { return inBounds(p) && !isBlock(p); }

    @Override public boolean blocksAttack(Position p) { return !inBounds(p) || isBlock(p); }

    @Override public Optional<Position> playerPosition() { return Optional.ofNullable(player); }
}
