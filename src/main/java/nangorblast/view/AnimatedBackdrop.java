package nangorblast.view;

import nangorblast.contract.Direction;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Latar belakang animasi sinematik Green Garden Ruins (gaya hero full-bleed):
 * - Komposisi kiri gelap tenang untuk tombol menu, kanan-tengah dipenuhi hero scene
 *   (Boss Draco raksasa mengepakkan sayap, Deeper beraksi dengan bom, reruntuhan kuno,
 *   sinar diagonal, percikan api & kunang-kunang) yang bereaksi terhadap kursor mouse.
 */
public final class AnimatedBackdrop {
    private static final int PARTICLE_COUNT = 34;

    private final SpriteAtlas atlas;
    private final float[] pX = new float[PARTICLE_COUNT];
    private final float[] pY = new float[PARTICLE_COUNT];
    private final float[] pSpeed = new float[PARTICLE_COUNT];
    private final float[] pPhase = new float[PARTICLE_COUNT];
    private final int[] pSize = new int[PARTICLE_COUNT];
    private final boolean[] pEmber = new boolean[PARTICLE_COUNT];

    private double elapsed = 0.0;
    private float mouseNormX = 0f;
    private float mouseNormY = 0f;

    private BufferedImage sceneBuffer;
    private BufferedImage blurSmall;

    public AnimatedBackdrop(SpriteAtlas atlas) {
        this.atlas = atlas;
        Random rng = new Random(202618224L);
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            pX[i] = rng.nextFloat();
            pY[i] = rng.nextFloat();
            pSpeed[i] = 0.018f + rng.nextFloat() * 0.042f;
            pPhase[i] = rng.nextFloat() * (float) (Math.PI * 2);
            pSize[i] = (i % 4 == 0) ? 4 : 2;
            pEmber[i] = (i % 3 == 0);
        }
    }

    public void update(double dtSeconds) {
        this.elapsed += dtSeconds;
    }

    public void setMouseNormalized(float nx, float ny) {
        this.mouseNormX = Math.max(-1f, Math.min(1f, nx));
        this.mouseNormY = Math.max(-1f, Math.min(1f, ny));
    }

    public void render(Graphics2D targetG2, int width, int height, int animTick) {
        if (width <= 0 || height <= 0) {
            return;
        }
        if (sceneBuffer == null || sceneBuffer.getWidth() != width || sceneBuffer.getHeight() != height) {
            sceneBuffer = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            blurSmall = new BufferedImage(Math.max(1, width / 6), Math.max(1, height / 6), BufferedImage.TYPE_INT_ARGB);
        }

        Graphics2D g2 = sceneBuffer.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            paintHeroScene(g2, width, height, animTick);
        } finally {
            g2.dispose();
        }

        Graphics2D bg = blurSmall.createGraphics();
        try {
            bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            bg.drawImage(sceneBuffer, 0, 0, blurSmall.getWidth(), blurSmall.getHeight(), null);
        } finally {
            bg.dispose();
        }

        targetG2.drawImage(sceneBuffer, 0, 0, null);
    }

    public void paintBlurredRegion(Graphics2D g2, int x, int y, int w, int h, int fullW, int fullH) {
        if (blurSmall == null || fullW <= 0 || fullH <= 0) {
            return;
        }
        Graphics2D clipped = (Graphics2D) g2.create();
        try {
            clipped.clipRect(x, y, w, h);
            clipped.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            clipped.drawImage(blurSmall, 0, 0, fullW, fullH, null);
        } finally {
            clipped.dispose();
        }
    }

    private void paintHeroScene(Graphics2D g2, int w, int h, int animTick) {
        // 1. Langit malam-senja hangat di reruntuhan Green Garden
        GradientPaint sky = new GradientPaint(
            0, 0, new Color(0x0D, 0x13, 0x11),
            w, h, new Color(0x1E, 0x2B, 0x1F)
        );
        g2.setPaint(sky);
        g2.fillRect(0, 0, w, h);

        // 2. Sorotan cahaya diagonal hijau zamrud dari belakang Boss Draco (kanan-tengah)
        int mxFar = (int) (-mouseNormX * 8);
        int myFar = (int) (-mouseNormY * 5);
        int rayShift = (int) (Math.sin(elapsed * 0.9) * 14);
        drawDiagonalLightBeam(g2, (int) (w * 0.52) + mxFar + rayShift, 0, 180, h, new Color(0x74, 0xC6, 0x67, 22));
        drawDiagonalLightBeam(g2, (int) (w * 0.68) + mxFar - rayShift, 0, 230, h, new Color(0x4F, 0xA8, 0x66, 24));
        drawDiagonalLightBeam(g2, (int) (w * 0.84) + mxFar + rayShift / 2, 0, 140, h, new Color(0xA8, 0xE6, 0x9A, 16));

        // 3. Siluet reruntuhan kuno & pepohonan jauh (parallax)
        int farScroll = (int) ((elapsed * 10) % 180) + (int) (mouseNormX * 10);
        g2.setColor(new Color(0x13, 0x1D, 0x17));
        for (int x = -180; x < w + 180; x += 180) {
            int px = x - farScroll;
            g2.fillRect(px + 24, h - 290, 44, 290);
            g2.fillRect(px + 14, h - 304, 64, 18);
            g2.fillRect(px + 116, h - 240, 14, 240);
            g2.fillRect(px + 94, h - 210, 58, 34);
            g2.fillRect(px + 104, h - 242, 38, 34);
        }

        // 4. Lantai arena reruntuhan di bagian bawah (scrolling lambat)
        int floorScroll = (int) ((elapsed * 26) % 48) + (int) (mouseNormX * 20);
        BufferedImage floor = atlas.get("floor");
        BufferedImage wall = atlas.get("wall");
        BufferedImage reinforced = atlas.get("reinforced");
        int groundY = h - 104;

        // Barisan pilar batu berlumut di latar tengah
        int midScroll = (int) ((elapsed * 16) % 240) + (int) (mouseNormX * 14);
        for (int x = -240; x < w + 240; x += 240) {
            int px = x - midScroll;
            if (wall != null) {
                g2.drawImage(wall, px, groundY - 48, 48, 48, null);
                g2.drawImage(wall, px, groundY - 96, 48, 48, null);
            }
            if (reinforced != null) {
                g2.drawImage(reinforced, px + 144, groundY - 48, 48, 48, null);
            }
        }
        g2.setColor(new Color(0x0E, 0x16, 0x12, 130));
        g2.fillRect(0, groundY - 104, w, 108);

        // Jalan batu lantai bawah
        for (int r = 0; r < 3; r++) {
            for (int x = -48; x < w + 48; x += 48) {
                if (floor != null) {
                    g2.drawImage(floor, x - floorScroll, groundY + r * 48, 48, 48, null);
                }
            }
        }

        // 5. HERO FOCAL POINT (Kanan-Tengah): Boss Draco raksasa beranimasi (menggantikan karakter hero di referensi!)
        int mxHero = (int) (-mouseNormX * 16);
        int myHero = (int) (-mouseNormY * 10);
        int dracoBob = (int) Math.round(Math.sin(elapsed * 2.8) * 10);
        int dracoSize = 312;
        int dracoX = (int) (w * 0.50) + mxHero;
        int dracoY = 64 + dracoBob + myHero;

        // Backlight aura hijau zamrud berbentuk pixel step di belakang Draco
        g2.setColor(new Color(0x74, 0xC6, 0x67, 24));
        g2.fillRect(dracoX + 36, dracoY + 24, dracoSize - 72, dracoSize - 64);
        g2.setColor(new Color(0x4A, 0xA8, 0x6B, 30));
        g2.fillRect(dracoX + 64, dracoY + 48, dracoSize - 128, dracoSize - 104);

        BufferedImage dracoHero = atlas.forTileSymbol('B', false, animTick);
        if (dracoHero != null) {
            g2.drawImage(dracoHero, dracoX, dracoY, dracoSize, dracoSize, null);
        }

        // 6. Deeper & Bom beraksi di foreground kanan-bawah (menghadapi Draco)
        int mxFore = (int) (-mouseNormX * 24);
        int myFore = (int) (-mouseNormY * 12);
        int deeperX = (int) (w * 0.44) + mxFore + (int) (Math.sin(elapsed * 1.4) * 14);
        int deeperY = groundY - 62 + myFore / 2;
        BufferedImage deeperHero = atlas.playerFrame(Direction.RIGHT, true, (animTick / 5) % 2);
        if (deeperHero != null) {
            g2.drawImage(deeperHero, deeperX, deeperY, 96, 96, null);
        }

        // Bom Pumped & ledakan periodik di antara Deeper dan Draco
        double bombCycle = elapsed % 3.6;
        int bombX = (int) (w * 0.78) + mxFore;
        int bombY = groundY - 38 + myFore / 2;
        if (bombCycle < 2.8) {
            BufferedImage pumped = atlas.forTileSymbol('O', false, animTick);
            if (pumped != null) {
                g2.drawImage(pumped, bombX, bombY, 72, 72, null);
            }
        } else {
            BufferedImage exp = atlas.forTileSymbol('*', false, animTick);
            if (exp != null) {
                g2.drawImage(exp, bombX - 18, bombY - 18, 108, 108, null);
                g2.drawImage(exp, bombX - 66, bombY - 4, 72, 72, null);
            }
        }

        // Normal Enemy berpatroli di jalur bawah kanan
        int enemyX = (int) (w * 0.62 + Math.cos(elapsed * 1.1) * 90) + mxFore;
        BufferedImage enemyImg = atlas.forTileSymbol('E', false, animTick);
        if (enemyImg != null) {
            g2.drawImage(enemyImg, enemyX, groundY - 18 + myFore / 2, 64, 64, null);
        }

        // 7. Partikel spora & kunang-kunang hijau beterbangan
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            float fy = (pY[i] - (float) (elapsed * pSpeed[i])) % 1.0f;
            if (fy < 0) {
                fy += 1.0f;
            }
            float fx = pX[i] + (float) Math.sin(elapsed * 1.6 + pPhase[i]) * 0.03f;
            int px = (int) (fx * w - mouseNormX * (8 + (i % 4) * 4));
            int py = (int) (fy * h - mouseNormY * 6);
            int alpha = 75 + (int) ((Math.sin(elapsed * 3.5 + pPhase[i]) + 1.0) * 85);
            Color c = pEmber[i]
                ? new Color(0x74, 0xD9, 0x8C, Math.min(225, alpha))
                : new Color(0xA6, 0xE6, 0x7A, Math.min(220, alpha));
            g2.setColor(c);
            g2.fillRect(px, py, pSize[i], pSize[i]);
        }

        // 8. Scrim gelap halus di sisi kiri (tempat tombol menu melayang) & tepi bawah
        GradientPaint leftScrim = new GradientPaint(
            0, 0, new Color(0x09, 0x0E, 0x0C, 215),
            (int) (w * 0.54), 0, new Color(0x09, 0x0E, 0x0C, 0)
        );
        g2.setPaint(leftScrim);
        g2.fillRect(0, 0, (int) (w * 0.56), h);

        GradientPaint bottomScrim = new GradientPaint(
            0, h - 130, new Color(0x09, 0x0E, 0x0C, 0),
            0, h, new Color(0x09, 0x0E, 0x0C, 210)
        );
        g2.setPaint(bottomScrim);
        g2.fillRect(0, h - 130, w, 130);
    }

    private void drawDiagonalLightBeam(Graphics2D g2, int topX, int topY, int beamW, int h, Color color) {
        Polygon poly = new Polygon();
        poly.addPoint(topX, topY);
        poly.addPoint(topX + beamW, topY);
        poly.addPoint(topX + beamW - 220, topY + h);
        poly.addPoint(topX - 220, topY + h);
        g2.setColor(color);
        g2.fillPolygon(poly);
    }
}
