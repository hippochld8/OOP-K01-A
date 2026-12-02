package nangorblast.core;

import nangorblast.contract.Position;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

public class MapValidator {
    private static final Logger logger = LoggerFactory.getLogger(MapValidator.class);

    public static final int EXPECTED_WIDTH = 14;
    public static final int EXPECTED_HEIGHT = 10;
    public static final int EXPECTED_NORMAL_ENEMIES = 5;

    private static final int[] DX = {0, 0, -1, 1};
    private static final int[] DY = {-1, 1, 0, 0};

    /**
     * Memvalidasi grid peta 10 baris x 14 kolom (grid[y][x]) sesuai spesifikasi F00.3.
     */
    public ValidatedMapData validate(char[][] grid) throws InvalidMapException {
        if (grid == null || grid.length != EXPECTED_HEIGHT) {
            throw new InvalidMapException(
                "Tinggi map tidak valid: harus " + EXPECTED_HEIGHT + " baris."
            );
        }

        Position playerSpawn = null;
        Position bossSpawn = null;
        Position exitPosition = null;
        List<Position> enemySpawns = new ArrayList<>();
        List<Position> destructiblePositions = new ArrayList<>();
        List<Position> reinforcedPositions = new ArrayList<>();

        for (int y = 0; y < EXPECTED_HEIGHT; y++) {
            if (grid[y] == null || grid[y].length != EXPECTED_WIDTH) {
                throw new InvalidMapException(
                    "Lebar map pada baris " + (y + 1) + " tidak valid: harus " + EXPECTED_WIDTH + " kolom."
                );
            }

            for (int x = 0; x < EXPECTED_WIDTH; x++) {
                char tile = grid[y][x];
                Position pos = new Position(x, y);

                switch (tile) {
                    case '#' -> { /* Indestructible block */ }
                    case 'D' -> destructiblePositions.add(pos);
                    case 'R' -> reinforcedPositions.add(pos);
                    case '.', ' ' -> { /* Walkable tile */ }
                    case 'P' -> {
                        if (playerSpawn != null) {
                            throw new InvalidMapException("Map memiliki lebih dari 1 titik spawn Player (P).");
                        }
                        playerSpawn = pos;
                    }
                    case 'E' -> enemySpawns.add(pos);
                    case 'B' -> {
                        if (bossSpawn != null) {
                            throw new InvalidMapException("Map memiliki lebih dari 1 titik spawn Boss (B).");
                        }
                        bossSpawn = pos;
                    }
                    case 'X' -> {
                        if (exitPosition != null) {
                            throw new InvalidMapException("Map memiliki lebih dari 1 pintu keluar (X).");
                        }
                        exitPosition = pos;
                    }
                    default -> throw new InvalidMapException(
                        "Karakter tidak dikenal '" + tile + "' pada posisi (" + x + ", " + y + ")."
                    );
                }
            }
        }

        if (playerSpawn == null) {
            throw new InvalidMapException("Map tidak memiliki titik spawn Player (P).");
        }
        if (enemySpawns.size() != EXPECTED_NORMAL_ENEMIES) {
            throw new InvalidMapException(
                "Jumlah titik spawn Normal Enemy (E) harus " + EXPECTED_NORMAL_ENEMIES
                    + ", ditemukan: " + enemySpawns.size()
            );
        }
        if (bossSpawn == null) {
            throw new InvalidMapException("Map tidak memiliki titik spawn Boss (B).");
        }
        if (exitPosition == null) {
            throw new InvalidMapException("Map tidak memiliki pintu keluar (X).");
        }

        verifyReachability(grid, playerSpawn, bossSpawn, exitPosition);

        logger.info("Validasi map berhasil: P={}, E={}, B={}, X={}",
            playerSpawn, enemySpawns.size(), bossSpawn, exitPosition);

        return new ValidatedMapData(
            copyGrid(grid),
            playerSpawn,
            List.copyOf(enemySpawns),
            bossSpawn,
            exitPosition,
            List.copyOf(destructiblePositions),
            List.copyOf(reinforcedPositions)
        );
    }

    private void verifyReachability(
        char[][] grid,
        Position start,
        Position bossPos,
        Position exitPos
    ) throws InvalidMapException {
        boolean[][] visited = new boolean[EXPECTED_HEIGHT][EXPECTED_WIDTH];
        Queue<Position> queue = new ArrayDeque<>();

        visited[start.y()][start.x()] = true;
        queue.add(start);

        while (!queue.isEmpty()) {
            Position current = queue.poll();

            for (int i = 0; i < 4; i++) {
                int nx = current.x() + DX[i];
                int ny = current.y() + DY[i];

                if (nx < 0 || nx >= EXPECTED_WIDTH || ny < 0 || ny >= EXPECTED_HEIGHT) {
                    continue;
                }
                if (visited[ny][nx] || grid[ny][nx] == '#') {
                    continue;
                }

                visited[ny][nx] = true;
                queue.add(new Position(nx, ny));
            }
        }

        if (!visited[bossPos.y()][bossPos.x()]) {
            throw new InvalidMapException("Tidak ada jalur yang dapat dilalui Player menuju Boss (B).");
        }
        if (!visited[exitPos.y()][exitPos.x()]) {
            throw new InvalidMapException("Tidak ada jalur yang dapat dilalui Player menuju pintu keluar (X).");
        }
    }

    private char[][] copyGrid(char[][] source) {
        char[][] copy = new char[EXPECTED_HEIGHT][EXPECTED_WIDTH];
        for (int y = 0; y < EXPECTED_HEIGHT; y++) {
            System.arraycopy(source[y], 0, copy[y], 0, EXPECTED_WIDTH);
        }
        return copy;
    }
}

