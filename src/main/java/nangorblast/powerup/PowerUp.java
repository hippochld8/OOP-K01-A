package nangorblast.powerup;

import nangorblast.player.Player;

/**
 * F06 Power-Up (Member 3).
 *
 * Interface = janji: setiap Power-Up punya simbol di peta dan efek ke Player.
 * Tiap kelas (BombUp, FireUp, SpeedUp, RemoteDetonator, Heart) menulis efeknya sendiri.
 *
 * Polymorphism: GameEngine cukup memanggil powerUp.applyTo(player) tanpa tahu jenisnya;
 * Java menjalankan versi milik objek aslinya.
 */
public interface PowerUp {
    /** Simbol di peta sesuai legenda F07.2. */
    char symbol();

    /** Efek saat diambil player. */
    void applyTo(Player player);
}
