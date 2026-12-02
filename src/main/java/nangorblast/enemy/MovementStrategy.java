package nangorblast.enemy;

import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.Optional;

/** Strategy pattern: cara Normal Enemy memilih langkah berikutnya. */
public interface MovementStrategy {

    /** Dipanggil setiap tick agar strategi dapat memperbarui kondisinya (mis. deteksi player). */
    default void observe(Position self, WorldView world) { }

    /** Tile tetangga yang dituju pada langkah berikutnya; kosong jika diam. */
    Optional<Position> nextStep(Position self, WorldView world);

    default EnemyState state() { return EnemyState.PATROL; }
}
