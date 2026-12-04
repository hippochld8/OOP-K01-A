package nangorblast.powerup;

import nangorblast.contract.Position;
import nangorblast.contract.PowerUpSpawner;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Implementasi kontrak PowerUpSpawner (Member 3), aturan F06.3.
 *
 * - Dibuat oleh GameEngine setiap map dimuat / restart, dengan daftar posisi Destructible Block.
 * - Saat dibuat, diam-diam memilih SATU blok D yang pasti menjatuhkan Remote Detonator
 *   (minimal satu Remote Detonator per map).
 * - Blok D lain: 30% peluang menjatuhkan salah satu dari 5 Power-Up secara acak.
 * - Reinforced Block tidak memanggil spawner ini (hanya DestructibleBlock yang memanggil).
 *
 * Power-Up yang sudah jatuh disimpan di sini sampai diambil player.
 * Thread: dipanggil dari dalam lock GameEngine, jadi HashMap biasa cukup.
 */
public class RandomPowerUpSpawner implements PowerUpSpawner {
    public static final double DROP_CHANCE = 0.30;

    private final Random random;
    private final Position guaranteedRemoteSpot;
    private final Map<Position, PowerUp> onGround = new HashMap<>();

    public RandomPowerUpSpawner(List<Position> destructiblePositions) {
        this(destructiblePositions, new Random());
    }

    /** Random bisa diberikan dari luar supaya hasil bisa diuji. */
    public RandomPowerUpSpawner(List<Position> destructiblePositions, Random random) {
        this.random = random;
        if (destructiblePositions.isEmpty()) {
            this.guaranteedRemoteSpot = null;
        } else {
            int pick = random.nextInt(destructiblePositions.size());
            this.guaranteedRemoteSpot = destructiblePositions.get(pick);
        }
    }

    /** Dipanggil DestructibleBlock.destroy() saat blok hancur. */
    @Override
    public void onBlockDestroyed(Position where) {
        if (where.equals(guaranteedRemoteSpot)) {
            onGround.put(where, new RemoteDetonator());
        } else if (random.nextDouble() < DROP_CHANCE) {
            onGround.put(where, randomPowerUp());
        }
    }

    private PowerUp randomPowerUp() {
        return switch (random.nextInt(5)) {
            case 0 -> new BombUp();
            case 1 -> new FireUp();
            case 2 -> new SpeedUp();
            case 3 -> new RemoteDetonator();
            default -> new Heart();
        };
    }

    /** Ambil Power-Up di petak ini (dan hapus dari peta). Null kalau tidak ada. */
    public PowerUp pickUpAt(Position position) {
        return onGround.remove(position);
    }

    /** Salinan isi peta Power-Up, untuk digambar di snapshot. */
    public Map<Position, PowerUp> getPowerUpsOnGround() {
        return Map.copyOf(onGround);
    }

    /** Untuk pengujian. */
    public Position getGuaranteedRemoteSpot() {
        return guaranteedRemoteSpot;
    }
}
