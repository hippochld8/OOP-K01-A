package nangorblast.view;

import nangorblast.contract.BombType;
import nangorblast.contract.Direction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Memuat seluruh aset pixel-art PNG (statis & animasi multi-frame) serta font pixel TTF
 * dari resources sekali saat inisialisasi GUI.
 */
public final class SpriteAtlas {
    private static final Logger logger = LoggerFactory.getLogger(SpriteAtlas.class);
    private static final String ASSET_BASE = "/assets/";
    private static final String FONT_BASE = "/fonts/";

    private final Map<String, BufferedImage> sprites = new HashMap<>();
    private final Font displayBaseFont;
    private final Font bodyBaseFont;
    private final Font boldBaseFont;

    public SpriteAtlas() {
        String[] keys = {
            "floor",
            "wall",
            "destructible",
            "reinforced",
            "exit", "exit_0", "exit_1",
            "player",
            "player_down_idle_0", "player_down_idle_1", "player_down_walk_0", "player_down_walk_1",
            "player_up_idle_0", "player_up_idle_1", "player_up_walk_0", "player_up_walk_1",
            "player_left_idle_0", "player_left_idle_1", "player_left_walk_0", "player_left_walk_1",
            "player_right_idle_0", "player_right_idle_1", "player_right_walk_0", "player_right_walk_1",
            "enemy", "enemy_0", "enemy_1",
            "boss", "boss_0", "boss_1",
            "boss_vulnerable", "boss_vulnerable_0", "boss_vulnerable_1",
            "bomb_normal", "bomb_normal_0", "bomb_normal_1",
            "bomb_pumped", "bomb_pumped_0", "bomb_pumped_1",
            "bomb_remote", "bomb_remote_0", "bomb_remote_1",
            "explosion", "explosion_0", "explosion_1",
            "warning", "warning_0", "warning_1",
            "powerup_bomb",
            "powerup_fire",
            "powerup_speed",
            "powerup_remote",
            "powerup_heart"
        };
        for (String key : keys) {
            loadSprite(key);
        }

        this.displayBaseFont = loadPixelFont("PressStart2P-Regular.ttf", Font.BOLD);
        this.bodyBaseFont = loadPixelFont("Silkscreen-Regular.ttf", Font.PLAIN);
        this.boldBaseFont = loadPixelFont("Silkscreen-Bold.ttf", Font.BOLD);

        logger.info("SpriteAtlas memuat {}/{} sprite pixel art dan font pixel.", sprites.size(), keys.length);
    }

    private void loadSprite(String key) {
        String path = ASSET_BASE + key + ".png";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) {
                logger.warn("Aset sprite tidak ditemukan: {}", path);
                return;
            }
            BufferedImage img = ImageIO.read(is);
            if (img != null) {
                sprites.put(key, img);
            }
        } catch (IOException e) {
            logger.warn("Gagal memuat sprite {}: {}", path, e.getMessage());
        }
    }

    private Font loadPixelFont(String fileName, int fallbackStyle) {
        String path = FONT_BASE + fileName;
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is != null) {
                return Font.createFont(Font.TRUETYPE_FONT, is);
            }
            logger.warn("Font pixel tidak ditemukan: {}, menggunakan Monospaced.", path);
        } catch (IOException | FontFormatException e) {
            logger.warn("Gagal memuat font pixel {}: {}", path, e.getMessage());
        }
        return new Font(Font.MONOSPACED, fallbackStyle, 14);
    }

    public Font pixelDisplayFont(float size) {
        return displayBaseFont.deriveFont(size);
    }

    public Font pixelBodyFont(float size) {
        return bodyBaseFont.deriveFont(size);
    }

    public Font pixelBoldFont(float size) {
        return boldBaseFont.deriveFont(size);
    }

    public BufferedImage get(String key) {
        return sprites.get(key);
    }

    public BufferedImage playerFrame(Direction facing, boolean walking, int frameIndex) {
        Direction dir = facing != null ? facing : Direction.DOWN;
        String dirKey = switch (dir) {
            case UP -> "up";
            case DOWN -> "down";
            case LEFT -> "left";
            case RIGHT -> "right";
        };
        String mode = walking ? "walk" : "idle";
        int frame = Math.abs(frameIndex) % 2;
        BufferedImage img = sprites.get("player_" + dirKey + "_" + mode + "_" + frame);
        return img != null ? img : sprites.get("player");
    }

    public BufferedImage forTileSymbol(char symbol, boolean bossVulnerable, int animTick) {
        int slowFrame = (animTick / 8) % 2;   // ~0.4s per frame
        int medFrame = (animTick / 5) % 2;    // ~0.25s per frame
        int fastFrame = (animTick / 3) % 2;   // ~0.15s per frame

        return switch (symbol) {
            case '#' -> sprites.get("wall");
            case 'D' -> sprites.get("destructible");
            case 'R' -> sprites.get("reinforced");
            case 'X' -> sprites.get("exit_" + slowFrame);
            case 'P' -> sprites.get("player_down_idle_" + slowFrame);
            case 'E' -> sprites.get("enemy_" + medFrame);
            case 'B' -> bossVulnerable
                ? sprites.get("boss_vulnerable_" + medFrame)
                : sprites.get("boss_" + slowFrame);
            case 'o' -> sprites.get("bomb_normal_" + medFrame);
            case 'O' -> sprites.get("bomb_pumped_" + fastFrame);
            case '@' -> sprites.get("bomb_remote_" + slowFrame);
            case '*' -> sprites.get("explosion_" + fastFrame);
            case '!' -> sprites.get("warning_" + fastFrame);
            case '+' -> sprites.get("powerup_bomb");
            case 'f' -> sprites.get("powerup_fire");
            case 's' -> sprites.get("powerup_speed");
            case 'r' -> sprites.get("powerup_remote");
            case 'h' -> sprites.get("powerup_heart");
            default -> null;
        };
    }

    public BufferedImage forBombType(BombType type, int animTick) {
        int frame = (animTick / 5) % 2;
        if (type == null) {
            return sprites.get("bomb_normal_" + frame);
        }
        return switch (type) {
            case PUMPED -> sprites.get("bomb_pumped_" + frame);
            case REMOTE -> sprites.get("bomb_remote_" + frame);
            case NORMAL -> sprites.get("bomb_normal_" + frame);
        };
    }

    public boolean isFloatingPowerUp(char symbol) {
        return symbol == '+' || symbol == 'f' || symbol == 's' || symbol == 'r' || symbol == 'h';
    }
}
