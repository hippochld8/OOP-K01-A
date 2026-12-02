package nangorblast.world;

import nangorblast.contract.Position;

import java.util.Optional;

/**
 * Pandangan read-only atas dunia permainan yang dibutuhkan musuh.
 * Musuh hanya bergantung pada interface ini (DIP); {@link GameMapWorldView} membungkus {@code GameMap}.
 */
public interface WorldView {

    /** Tile berada di dalam map dan dapat dilalui musuh. */
    boolean isWalkable(Position p);

    /** Tile menghentikan serangan boss: di luar map atau berisi Block yang masih ada. */
    boolean blocksAttack(Position p);

    /** Posisi player saat ini; kosong jika player sedang tidak ada di map (mis. respawn). */
    Optional<Position> playerPosition();
}
