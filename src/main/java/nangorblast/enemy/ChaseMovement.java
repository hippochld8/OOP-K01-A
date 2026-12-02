package nangorblast.enemy;

import nangorblast.contract.Position;
import nangorblast.world.WorldView;

import java.util.Optional;

/**
 * Dua kondisi (F05.2): PATROL saat player di luar jarak deteksi, CHASE saat player berjarak
 * &le; {@value #DETECTION_RANGE} tile. Jarak diukur sebagai jarak jalan kaki (BFS), bukan garis lurus,
 * sehingga player di balik tembok tidak terdeteksi dan enemy yang sedang mengejar tidak
 * bolak-balik antara CHASE dan PATROL ketika harus memutari penghalang.
 * Setelah player keluar jangkauan, enemy kembali ke jalur patrol lewat tile terdekat.
 */
public final class ChaseMovement implements MovementStrategy {
    public static final int DETECTION_RANGE = 3;

    private final PatrolMovement patrol;
    private volatile EnemyState state = EnemyState.PATROL;

    public ChaseMovement(PatrolMovement patrol) {
        this.patrol = patrol;
    }

    @Override
    public void observe(Position self, WorldView world) {
        boolean detected = world.playerPosition()
                .map(p -> Pathfinder.distance(self, p, world, DETECTION_RANGE).isPresent())
                .orElse(false);
        state = detected ? EnemyState.CHASE : EnemyState.PATROL;
    }

    @Override
    public Optional<Position> nextStep(Position self, WorldView world) {
        if (state == EnemyState.CHASE) {
            Optional<Position> player = world.playerPosition();
            if (player.isPresent()) {
                return Pathfinder.firstStep(self, java.util.List.of(player.get()), world);
            }
        }
        if (patrol.isOnRoute(self)) return patrol.nextStep(self, world);
        return Pathfinder.firstStep(self, patrol.routeTiles(), world); // kembali ke jalur
    }

    @Override
    public EnemyState state() { return state; }
}
