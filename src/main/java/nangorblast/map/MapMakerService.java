package nangorblast.map;

import nangorblast.core.InvalidMapException;
import nangorblast.core.MapValidator;
import nangorblast.core.ValidatedMapData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * B03 - Map Maker: layanan untuk membuat, memvalidasi, menyimpan, dan memuat ulang
 * peta kustom 14x10 menggunakan MapValidator & MapLoader yang sudah ada.
 */
public class MapMakerService {
    private static final Logger logger = LoggerFactory.getLogger(MapMakerService.class);

    public static final Path CUSTOM_MAP_PATH = Path.of("config", "custom_map.txt");

    private final MapLoader mapLoader;
    private final MapValidator mapValidator;

    public MapMakerService() {
        this(new MapLoader(), new MapValidator());
    }

    public MapMakerService(MapLoader mapLoader, MapValidator mapValidator) {
        this.mapLoader = mapLoader;
        this.mapValidator = mapValidator;
    }

    public boolean hasCustomMap() {
        return Files.exists(CUSTOM_MAP_PATH);
    }

    public char[][] loadDefaultGrid() {
        try {
            return copyGrid(mapLoader.loadOrFallback(MapLoader.DEFAULT_GREEN_GARDEN_PATH));
        } catch (InvalidMapException e) {
            return createBlankBorderedGrid();
        }
    }

    public char[][] loadCustomOrDefaultGrid() {
        if (hasCustomMap()) {
            try {
                return copyGrid(mapLoader.load(CUSTOM_MAP_PATH));
            } catch (InvalidMapException e) {
                logger.warn("Gagal memuat custom_map.txt ({}), fallback ke default.", e.getMessage());
            }
        }
        return loadDefaultGrid();
    }

    public ValidatedMapData validate(char[][] grid) throws InvalidMapException {
        return mapValidator.validate(grid);
    }

    public ValidatedMapData saveCustomMap(char[][] grid) throws InvalidMapException {
        ValidatedMapData validated = mapValidator.validate(grid);
        try {
            if (CUSTOM_MAP_PATH.getParent() != null) {
                Files.createDirectories(CUSTOM_MAP_PATH.getParent());
            }
            List<String> lines = new ArrayList<>(MapValidator.EXPECTED_HEIGHT);
            for (int y = 0; y < MapValidator.EXPECTED_HEIGHT; y++) {
                lines.add(new String(validated.grid()[y]));
            }
            Files.write(CUSTOM_MAP_PATH, lines);
            logger.info("Custom map berhasil disimpan ke {}", CUSTOM_MAP_PATH);
            return validated;
        } catch (IOException e) {
            throw new InvalidMapException("Gagal menyimpan custom map: " + e.getMessage(), e);
        }
    }

    public static char[][] createBlankBorderedGrid() {
        char[][] grid = new char[MapValidator.EXPECTED_HEIGHT][MapValidator.EXPECTED_WIDTH];
        for (int y = 0; y < MapValidator.EXPECTED_HEIGHT; y++) {
            for (int x = 0; x < MapValidator.EXPECTED_WIDTH; x++) {
                boolean border = (y == 0 || y == MapValidator.EXPECTED_HEIGHT - 1
                    || x == 0 || x == MapValidator.EXPECTED_WIDTH - 1);
                grid[y][x] = border ? '#' : '.';
            }
        }
        grid[1][1] = 'P';
        grid[1][12] = 'X';
        grid[7][10] = 'B';
        grid[3][9] = 'E';
        grid[5][11] = 'E';
        grid[6][2] = 'E';
        grid[8][1] = 'E';
        grid[8][12] = 'E';
        return grid;
    }

    public static char[][] copyGrid(char[][] src) {
        char[][] copy = new char[src.length][];
        for (int i = 0; i < src.length; i++) {
            copy[i] = src[i].clone();
        }
        return copy;
    }
}
