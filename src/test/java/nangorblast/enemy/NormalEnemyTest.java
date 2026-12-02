package nangorblast.enemy;

import nangorblast.contract.DamageSource;
import nangorblast.contract.DamageType;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.EventBus;
import nangorblast.contract.Position;
import nangorblast.testutil.Hits;
import nangorblast.testutil.TestEventBus;
import nangorblast.testutil.TestWorld;
import nangorblast.world.Tiles;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class NormalEnemyTest {
    private EventBus bus;
    private final List<EnemyDefeated> defeated = new ArrayList<>();

    @BeforeEach
    void setUp() {
        bus = new TestEventBus();
        defeated.clear();
        bus.subscribe(EnemyDefeated.class, defeated::add);
    }

    /** p(baris, kolom) -> Position(x = kolom, y = baris). */
    private static Position p(int r, int c) { return new Position(c, r); }

    /** Speed 2 tile/dtk -> tepat 1 langkah per 0,5 dtk (nilai biner eksak, tanpa error floating point). */
    private static void step(NormalEnemy e, TestWorld w, int times) {
        for (int i = 0; i < times; i++) e.update(0.5, w);
    }

    // ------------------------------------------------------------ dasar
    @Test
    void normalEnemyHasOneHealthAndScore100() {
        NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1), p(1, 2)), bus);
        assertEquals(1, e.getHealth());
        assertEquals(100, e.getScoreValue());
        assertTrue(e.isActive());
    }

    @Test
    void takeDamageDefeatsEnemyAndPublishesEventOnce() {
        NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1), p(1, 2)), bus);
        e.takeDamage(Hits.normal());
        assertFalse(e.isActive());
        assertEquals(0, e.getHealth());
        e.takeDamage(Hits.normal()); // sudah kalah: tidak ada event kedua
        assertEquals(1, defeated.size());
        assertEquals(100, defeated.get(0).scoreValue());
    }

    @Test
    void onlyBombDamageHurtsEnemies() {
        NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1)), bus);
        e.takeDamage(new DamageSource(DamageType.BOSS_ATTACK, null, DamageSource.nextActivationId()));
        e.takeDamage(new DamageSource(DamageType.CONTACT, null, DamageSource.nextActivationId()));
        e.takeDamage(new DamageSource(DamageType.HAZARD, null, DamageSource.nextActivationId()));
        assertTrue(e.isActive());
        assertEquals(0, defeated.size());
    }

    @Test
    void nullDamageSourceIsRejected() {
        NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1)), bus);
        assertThrows(NullPointerException.class, () -> e.takeDamage(null));
    }

    @Test
    void defeatedEnemyNoLongerMoves() {
        TestWorld w = TestWorld.of(TestWorld.GREEN_GARDEN);
        NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1), p(1, 2), p(1, 3)), bus);
        e.takeDamage(Hits.normal());
        step(e, w, 3);
        assertEquals(p(1, 1), e.getPosition());
    }

    // ------------------------------------------------------------ patrol
    @Test
    void patrolEnemyBouncesBetweenRouteEnds() {
        TestWorld w = TestWorld.of(TestWorld.GREEN_GARDEN);
        NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1), p(1, 2), p(1, 3)), bus);
        List<Position> seen = new ArrayList<>();
        for (int i = 0; i < 4; i++) { step(e, w, 1); seen.add(e.getPosition()); }
        assertEquals(List.of(p(1, 2), p(1, 3), p(1, 2), p(1, 1)), seen);
    }

    @Test
    void patrolEnemyTurnsAroundWhenBlocked() {
        TestWorld w = TestWorld.of(TestWorld.GREEN_GARDEN); // (1,4) adalah Destructible Block
        NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1), p(1, 2), p(1, 3), p(1, 4)), bus);
        step(e, w, 3);
        assertEquals(p(1, 2), e.getPosition()); // (1,2) -> (1,3) -> terhalang -> balik ke (1,2)
    }

    @Test
    void patrolEnemyNeverEntersBlocks() {
        TestWorld w = TestWorld.of(TestWorld.GREEN_GARDEN);
        NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1), p(1, 2), p(1, 3), p(1, 4)), bus);
        for (int i = 0; i < 50; i++) {
            step(e, w, 1);
            assertTrue(w.isWalkable(e.getPosition()));
        }
    }

    @Test
    void patrolEnemyIgnoresPlayerEvenWhenAdjacent() {
        TestWorld w = TestWorld.open(10, 10);
        NormalEnemy e = NormalEnemy.patrol(List.of(p(2, 2), p(2, 3), p(2, 4)), bus);
        w.setPlayer(p(2, 3));
        step(e, w, 1);
        assertEquals(EnemyState.PATROL, e.getState());
    }

    @Test
    void routeMustBeContiguousAndNotEmpty() {
        assertThrows(IllegalArgumentException.class, () -> new PatrolMovement(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new PatrolMovement(List.of(p(1, 1), p(1, 3))));
    }

    @Test
    void deltaTimeSpikeDoesNotTeleportEnemy() {
        TestWorld w = TestWorld.open(10, 10);
        NormalEnemy e = NormalEnemy.patrol(List.of(p(2, 2), p(2, 3), p(2, 4), p(2, 5), p(2, 6), p(2, 7)), bus);
        e.update(100.0, w); // lag besar
        assertTrue(Tiles.manhattan(e.getPosition(), p(2, 2)) <= 4);
    }

    // ------------------------------------------------------------ chase
    private NormalEnemy chaser() {
        return NormalEnemy.chaser(List.of(p(2, 2), p(2, 3), p(2, 4), p(2, 5), p(2, 6)), bus);
    }

    @Test
    void chaseEnemyStartsInPatrolMode() {
        TestWorld w = TestWorld.open(10, 10);
        w.setPlayer(p(8, 8));
        NormalEnemy e = chaser();
        step(e, w, 1);
        assertEquals(EnemyState.PATROL, e.getState());
    }

    @Test
    void chaseEnemySwitchesToChaseWithinThreeTiles() {
        TestWorld w = TestWorld.open(10, 10);
        NormalEnemy e = chaser();
        w.setPlayer(p(2, 5)); // jarak 3 dari (2,2)
        e.update(0.1, w);
        assertEquals(EnemyState.CHASE, e.getState());
    }

    @Test
    void chaseEnemyStaysPatrolAtDistanceFour() {
        TestWorld w = TestWorld.open(10, 10);
        NormalEnemy e = chaser();
        w.setPlayer(p(2, 6)); // jarak 4
        e.update(0.1, w);
        assertEquals(EnemyState.PATROL, e.getState());
    }

    @Test
    void chaseEnemyMovesTowardPlayerAndCanReachIt() {
        TestWorld w = TestWorld.open(10, 10);
        NormalEnemy e = chaser();
        w.setPlayer(p(4, 3)); // jarak 3, di bawah jalur
        for (int i = 0; i < 6; i++) step(e, w, 1);
        assertEquals(p(4, 3), e.getPosition());
    }

    @Test
    void chaseEnemyReturnsToPatrolRouteAfterPlayerLeaves() {
        TestWorld w = TestWorld.open(10, 10);
        NormalEnemy e = chaser();
        w.setPlayer(p(4, 3));
        step(e, w, 2); // keluar dari jalur
        assertFalse(e.getPosition().y() == 2);

        w.setPlayer(p(8, 8)); // jauh
        step(e, w, 1);
        assertEquals(EnemyState.PATROL, e.getState());
        for (int i = 0; i < 6; i++) step(e, w, 1);
        assertEquals(2, e.getPosition().y()); // sudah kembali ke baris jalur
    }

    @Test
    void chaseEnemyDetoursAroundObstacleWithinDetectionRange() {
        TestWorld w = TestWorld.open(10, 10);
        w.set(p(3, 3), '#'); // garis lurus (3,2)->(3,4) terhalang
        NormalEnemy e = NormalEnemy.chaser(List.of(p(3, 2), p(3, 1)), bus);
        w.setPlayer(p(4, 4)); // jarak jalan kaki 3
        for (int i = 0; i < 6; i++) {
            step(e, w, 1);
            assertTrue(w.isWalkable(e.getPosition()));
        }
        assertEquals(p(4, 4), e.getPosition());
    }

    @Test
    void detectionUsesWalkingDistanceNotStraightLine() {
        TestWorld w = TestWorld.open(10, 10);
        w.set(p(2, 3), '#');
        NormalEnemy e = NormalEnemy.chaser(List.of(p(2, 2), p(2, 1)), bus);
        w.setPlayer(p(2, 4)); // garis lurus 2 tile, tetapi harus memutar 4 tile
        e.update(0.1, w);
        assertEquals(EnemyState.PATROL, e.getState());
    }

    @Test
    void chaseEnemyDoesNotFlipFlopWhileDetouringAroundWall() {
        TestWorld w = TestWorld.open(10, 10);
        w.set(p(3, 3), '#');
        NormalEnemy e = NormalEnemy.chaser(List.of(p(3, 2), p(3, 1)), bus);
        w.setPlayer(p(4, 4));
        for (int i = 0; i < 3; i++) {
            step(e, w, 1);
            assertEquals(EnemyState.CHASE, e.getState()); // tetap CHASE di sepanjang jalan memutar
        }
    }

    @Test
    void chaseEnemyFallsBackToPatrolWhenPlayerDisappears() {
        TestWorld w = TestWorld.open(10, 10);
        NormalEnemy e = chaser();
        w.setPlayer(p(2, 4));
        e.update(0.1, w);
        assertEquals(EnemyState.CHASE, e.getState());
        w.clearPlayer(); // mis. sedang respawn
        e.update(0.1, w);
        assertEquals(EnemyState.PATROL, e.getState());
    }

    // ------------------------------------------------------------ pathfinder
    @Test
    void pathfinderReturnsEmptyWhenUnreachable() {
        TestWorld w = TestWorld.open(7, 7);
        for (int c = 1; c < 6; c++) w.set(p(3, c), '#'); // dinding penuh
        assertTrue(Pathfinder.firstStep(p(1, 1), List.of(p(5, 5)), w).isEmpty());
    }

    // ------------------------------------------------------------ concurrency
    @Test
    void concurrentDamagePublishesDefeatExactlyOnce() throws Exception {
        for (int round = 0; round < 50; round++) {
            EventBus localBus = new TestEventBus();
            AtomicInteger events = new AtomicInteger();
            localBus.subscribe(EnemyDefeated.class, ev -> events.incrementAndGet());
            NormalEnemy e = NormalEnemy.patrol(List.of(p(1, 1)), localBus);

            int threads = 8;
            CountDownLatch start = new CountDownLatch(1);
            CountDownLatch done = new CountDownLatch(threads);
            for (int i = 0; i < threads; i++) {
                new Thread(() -> {
                    try {
                        start.await();
                        e.takeDamage(Hits.normal()); // id berbeda: dua Explosion terpisah
                    } catch (InterruptedException ignored) {
                    } finally {
                        done.countDown();
                    }
                }).start();
            }
            start.countDown();
            done.await();
            assertEquals(1, events.get());
            assertFalse(e.isActive());
        }
    }
}
