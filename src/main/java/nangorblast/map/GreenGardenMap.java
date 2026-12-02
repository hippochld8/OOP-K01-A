package nangorblast.map;

import nangorblast.contract.Block;
import nangorblast.contract.BombType;
import nangorblast.contract.GameMap;
import nangorblast.contract.Position;
import nangorblast.contract.PowerUpSpawner;
import nangorblast.core.MapValidator;
import nangorblast.core.ValidatedMapData;
import nangorblast.map.block.BlockFactory;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * F07.3.1: Implementasi GameMap untuk MAP TYPE A: Green Garden (14x10).
 * Menggunakan Grid<TileType> (Generics), Map<Position, Block> (Collections),
 * serta BlockFactory (Factory Pattern).
 */
public class GreenGardenMap implements GameMap {
    private final int width;
    private final int height;
    private final Grid<TileType> tileGrid;
    private final Map<Position, Block> blocks;
    private Position exitPosition;

    public GreenGardenMap(ValidatedMapData mapData) {
        this(mapData, null);
    }

    public GreenGardenMap(ValidatedMapData mapData, PowerUpSpawner powerUpSpawner) {
        this.width = MapValidator.EXPECTED_WIDTH;
        this.height = MapValidator.EXPECTED_HEIGHT;
        this.tileGrid = new Grid<>(width, height, TileType.FLOOR);
        this.blocks = new HashMap<>();
        populateFrom(mapData, powerUpSpawner);
    }

    public void reset(ValidatedMapData mapData, PowerUpSpawner powerUpSpawner) {
        this.blocks.clear();
        populateFrom(mapData, powerUpSpawner);
    }

    private void populateFrom(ValidatedMapData mapData, PowerUpSpawner powerUpSpawner) {
        char[][] rawGrid = mapData.grid();
        this.exitPosition = mapData.exitPosition();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Position pos = new Position(x, y);
                char symbol = rawGrid[y][x];
                TileType tileType = TileType.fromMapSymbol(symbol);
                tileGrid.set(pos, tileType);

                Optional<Block> created = BlockFactory.createFromSymbol(symbol, pos, powerUpSpawner);
                created.ifPresent(block -> blocks.put(pos, block));
            }
        }
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public Position getExitPosition() {
        return exitPosition;
    }

    public TileType getTileType(Position position) {
        if (!tileGrid.isInBounds(position)) {
            return null;
        }
        return tileGrid.get(position);
    }

    public Collection<Block> getActiveBlocks() {
        return Collections.unmodifiableCollection(blocks.values());
    }

    @Override
    public boolean isWalkable(Position position) {
        if (!tileGrid.isInBounds(position)) {
            return false;
        }
        Block block = blocks.get(position);
        return block == null || !block.isActive();
    }

    @Override
    public Block getBlockAt(Position position) {
        if (!tileGrid.isInBounds(position)) {
            return null;
        }
        Block block = blocks.get(position);
        if (block != null && !block.isActive()) {
            blocks.remove(position);
            tileGrid.set(position, TileType.FLOOR);
            return null;
        }
        return block;
    }

    /**
     * Mencoba menghancurkan blok di posisi tertentu dengan jenis bom tertentu.
     * Mengembalikan true jika ada blok yang berhasil dihancurkan.
     */
    public boolean tryDestroyBlockAt(Position position, BombType bombType) {
        Block block = getBlockAt(position);
        if (block == null) {
            return false;
        }
        if (!block.isDestroyedBy(bombType)) {
            return false;
        }
        block.destroy();
        if (!block.isActive()) {
            blocks.remove(position);
            tileGrid.set(position, TileType.FLOOR);
            return true;
        }
        return false;
    }

    /**
     * Menghasilkan salinan char[][] statis peta (floor, exit, dan blok aktif) untuk snapshot render.
     */
    public char[][] toCharGrid() {
        char[][] out = new char[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Position pos = new Position(x, y);
                Block block = getBlockAt(pos);
                if (block != null) {
                    out[y][x] = BlockFactory.symbolFor(block);
                } else {
                    TileType tile = tileGrid.get(pos);
                    out[y][x] = (tile == TileType.EXIT) ? 'X' : '.';
                }
            }
        }
        return out;
    }
}
