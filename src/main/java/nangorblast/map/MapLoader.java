package nangorblast.map;

import nangorblast.core.InvalidMapException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * F07 Map Loader — bertanggung jawab khusus memuat file konfigurasi peta menjadi grid karakter.
 * Dipisahkan dari MapValidator untuk menerapkan Single Responsibility Principle (SRP).
 */
public class MapLoader {
    private static final Logger logger = LoggerFactory.getLogger(MapLoader.class);

    public static final Path DEFAULT_GREEN_GARDEN_PATH = Path.of("config", "green_garden.txt");

    /**
     * Layout baku Green Garden 14x10 sesuai spesifikasi F07.3.1 sebagai fallback jika file tidak ada.
     */
    private static final String[] FALLBACK_GREEN_GARDEN = {
        "##############",
        "#P..D...D...X#",
        "#.#.###.#.D..#",
        "#.#...#..E##.#",
        "#D..R...R....#",
        "###.###.###E.#",
        "#.E.D...#....#",
        "#.###.#...B..#",
        "#E....D.....E#",
        "##############"
    };

    public char[][] load(Path path) throws InvalidMapException {
        if (path == null) {
            throw new InvalidMapException("Path file konfigurasi map tidak boleh null.");
        }
        if (!Files.exists(path)) {
            throw new InvalidMapException("File konfigurasi map tidak ditemukan: " + path);
        }
        try {
            List<String> lines = Files.readAllLines(path).stream()
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .toList();
            if (lines.isEmpty()) {
                throw new InvalidMapException("File konfigurasi map kosong: " + path);
            }
            char[][] grid = new char[lines.size()][];
            for (int y = 0; y < lines.size(); y++) {
                grid[y] = lines.get(y).toCharArray();
            }
            logger.info("Berhasil memuat file konfigurasi map dari {}", path);
            return grid;
        } catch (IOException e) {
            throw new InvalidMapException("Gagal membaca file konfigurasi map: " + path, e);
        }
    }

    public char[][] loadOrFallback(Path path) throws InvalidMapException {
        if (path != null && Files.exists(path)) {
            return load(path);
        }
        logger.warn("File {} tidak ditemukan, menggunakan layout bawaan Green Garden (F07.3.1).", path);
        char[][] grid = new char[FALLBACK_GREEN_GARDEN.length][];
        for (int y = 0; y < FALLBACK_GREEN_GARDEN.length; y++) {
            grid[y] = FALLBACK_GREEN_GARDEN[y].toCharArray();
        }
        return grid;
    }
}
