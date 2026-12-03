package nangorblast.map;

import nangorblast.contract.Position;

import java.util.ArrayList;
import java.util.List;

/**
 * Struktur grid generik 2D berukuran width x height untuk menyimpan tile peta.
 * Menerapkan konsep Generics (tanggung jawab Member 2).
 */
public class Grid<T> {
    private final int width;
    private final int height;
    private final List<T> cells;

    public Grid(int width, int height, T defaultValue) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Ukuran grid harus positif: " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.cells = new ArrayList<>(width * height);
        for (int i = 0; i < width * height; i++) {
            this.cells.add(defaultValue);
        }
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean isInBounds(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    public boolean isInBounds(Position position) {
        return position != null && isInBounds(position.x(), position.y());
    }

    public T get(int x, int y) {
        validateBounds(x, y);
        return cells.get(indexOf(x, y));
    }

    public T get(Position position) {
        if (position == null) {
            throw new IllegalArgumentException("Position tidak boleh null.");
        }
        return get(position.x(), position.y());
    }

    public void set(int x, int y, T value) {
        validateBounds(x, y);
        cells.set(indexOf(x, y), value);
    }

    public void set(Position position, T value) {
        if (position == null) {
            throw new IllegalArgumentException("Position tidak boleh null.");
        }
        set(position.x(), position.y(), value);
    }

    private int indexOf(int x, int y) {
        return (y * width) + x;
    }

    private void validateBounds(int x, int y) {
        if (!isInBounds(x, y)) {
            throw new IndexOutOfBoundsException(
                "Koordinat (" + x + ", " + y + ") di luar batas grid " + width + "x" + height
            );
        }
    }
}
