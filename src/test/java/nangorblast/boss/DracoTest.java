package nangorblast.boss;

import nangorblast.contract.BombType;
import nangorblast.contract.BossDefeated;
import nangorblast.contract.DamageSource;
import nangorblast.contract.DamageType;
import nangorblast.contract.Direction;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.EventBus;
import nangorblast.contract.Position;
import nangorblast.testutil.Hits;
import nangorblast.testutil.TestEventBus;
import nangorblast.testutil.TestWorld;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DracoTest {
    private static final double DT = 0.25; // pecahan biner eksak -> timing deterministik

    private EventBus bus;
    private TestWorld world;
    private Position bossPos;
    private final List<BossDefeated> bossEvents = new ArrayList<>();
    private final List<EnemyDefeated> enemyEvents = new ArrayList<>();

    @BeforeEach
    void setUp() {
        bus = new TestEventBus();
        bossEvents.clear();
        enemyEvents.clear();
        bus.subscribe(BossDefeated.class, bossEvents::add);
        bus.subscribe(EnemyDefeated.class, enemyEvents::add);
        world = TestWorld.of(TestWorld.GREEN_GARDEN);
        bossPos = world.find('B'); // (7,10)
    }

    /** p(baris, kolom) -> Position(x = kolom, y = baris). */
    private static Position p(int r, int c) { return new Position(c, r); }

    private Draco draco(AttackPattern... patterns) {
        return new Draco(bossPos, bus, new Random(42), List.of(patterns));
    }

    private void tick(Draco d, double seconds) {
        int n = (int) Math.round(seconds / DT);
        for (int i = 0; i < n; i++) d.update(DT, world);
    }

    /** Menjalankan satu siklus penuh sampai boss kembali ke COOLDOWN setelah menyerang. */
    private void runOneAttack(Draco d) {
        for (int i = 0; i < 400 && d.getState() != Boss.State.WARNING; i++) d.update(DT, world);
        for (int i = 0; i < 400 && d.getState() != Boss.State.COOLDOWN; i++) d.update(DT, world);
    }

    // ------------------------------------------------------------ atribut dasar
    @Test
    void dracoHasEightHealthPhaseOneAndStartsInvulnerable() {
        Draco d = draco(new WingGustAttack());
        assertEquals(8, d.getMaxHealth());
        assertEquals(8, d.getHealth());
        assertEquals(1, d.getCurrentPhase());
        assertFalse(d.isVulnerable());
        assertEquals(500, d.getScoreValue());
        assertEquals(4, Draco.defaultPatterns().size());
    }

    @Test
    void damageIsIgnoredWhileNotVulnerable() {
        Draco d = draco(new WingGustAttack());
        d.takeDamage(Hits.pumped());
        assertEquals(8, d.getHealth());
    }

    // ------------------------------------------------------------ siklus serangan
    @Test
    void attackFollowsCooldownWarningActiveCooldownCycle() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());

        tick(d, 4.75);
        assertEquals(Boss.State.COOLDOWN, d.getState());
        tick(d, 0.25); // cooldown 5 dtk selesai
        assertEquals(Boss.State.WARNING, d.getState());
        assertEquals(Set.of(p(7, 9), p(7, 8), p(7, 7)), d.getWarningTiles());
        assertEquals(Direction.LEFT, d.getDirection());
        assertTrue(d.getDangerTiles().isEmpty());

        tick(d, 0.75);
        assertEquals(Boss.State.WARNING, d.getState()); // warning 1 dtk
        tick(d, 0.25);
        assertEquals(Boss.State.ACTIVE, d.getState());
        assertTrue(d.isDangerous(p(7, 7)));
        assertTrue(d.getWarningTiles().isEmpty());

        tick(d, 1.0); // Fire Breath fase 1 = 1 dtk
        assertEquals(Boss.State.COOLDOWN, d.getState());
        assertFalse(d.isDangerous(p(7, 7)));
        assertEquals(5.0, d.getAttackCooldown(), 0.0001);
    }

    @Test
    void targetAndDirectionAreLockedWhenWarningStarts() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        tick(d, 5.0);
        Set<Position> warned = d.getWarningTiles();
        Direction dir = d.getDirection();

        world.setPlayer(p(2, 2)); // player kabur saat warning
        tick(d, 1.0);
        assertEquals(warned, d.getDangerTiles());
        assertEquals(dir, d.getDirection());
    }

    @Test
    void activationIdChangesForEveryAttack() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        assertEquals(0L, d.getActivationId()); // belum pernah menyerang
        runOneAttack(d);
        long first = d.getActivationId();
        assertTrue(first > 0);
        runOneAttack(d);
        assertTrue(d.getActivationId() > first); // id baru untuk setiap serangan
    }

    @Test
    void bossWaitsWhenNoPatternIsUsable() {
        world.setPlayer(p(6, 7)); // tidak sebaris/sekolom -> Fire Breath tidak bisa dipakai
        Draco d = draco(new FireBreathAttack());
        tick(d, 8.0);
        assertEquals(Boss.State.COOLDOWN, d.getState());
    }

    @Test
    void noPatternUsableWhenPlayerAbsent() {
        world.clearPlayer();
        Draco d = draco(new FireBreathAttack());
        tick(d, 8.0);
        assertEquals(Boss.State.COOLDOWN, d.getState());
    }

    @Test
    void sameAttackIsNotChosenTwiceInARowWhileAlternativesExist() {
        world.setPlayer(p(7, 7)); // Fire Breath dan Wing Gust sama-sama bisa
        Draco d = draco(new FireBreathAttack(), new WingGustAttack());
        String previous = null;
        for (int i = 0; i < 12; i++) {
            for (int k = 0; k < 400 && d.getState() != Boss.State.WARNING; k++) d.update(DT, world);
            String current = d.getAttackPattern().name();
            assertNotEquals(previous, current);
            previous = current;
            for (int k = 0; k < 400 && d.getState() != Boss.State.COOLDOWN; k++) d.update(DT, world);
        }
    }

    @Test
    void sameAttackMayRepeatWhenItIsTheOnlyOption() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        runOneAttack(d);
        assertEquals("Fire Breath", d.getAttackPattern().name());
    }

    // ------------------------------------------------------------ kerentanan
    @Test
    void bossIsVulnerableForFirstFourSecondsAfterFireBreath() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        assertTrue(d.isVulnerable());
        tick(d, 3.75);
        assertTrue(d.isVulnerable());
        tick(d, 0.25);
        assertFalse(d.isVulnerable()); // 4 dtk habis; sisa 1 dtk cooldown tidak rentan
        int before = d.getHealth();
        d.takeDamage(Hits.normal());
        assertEquals(before, d.getHealth());
    }

    @Test
    void bossIsVulnerableAfterSwoop() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new SwoopAttack());
        runOneAttack(d);
        assertTrue(d.isVulnerable());
    }

    @Test
    void bossIsNotVulnerableAfterWingGustOrBite() {
        world.setPlayer(p(7, 9)); // dalam jangkauan gigitan
        Draco gust = draco(new WingGustAttack());
        runOneAttack(gust);
        assertFalse(gust.isVulnerable());

        Draco bite = draco(new BiteAttack());
        runOneAttack(bite);
        assertFalse(bite.isVulnerable());
    }

    @Test
    void bossIsNotVulnerableDuringWarningOrActive() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);        // rentan
        tick(d, 5.0);           // masuk serangan berikutnya (WARNING)
        assertEquals(Boss.State.WARNING, d.getState());
        assertFalse(d.isVulnerable());
    }

    // ------------------------------------------------------------ damage, fase, kalah
    @Test
    void normalAndRemoteDealOneDamagePumpedDealsTwo() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        d.takeDamage(Hits.normal());
        assertEquals(7, d.getHealth());
        d.takeDamage(Hits.pumped());
        assertEquals(5, d.getHealth());
        assertEquals(1, d.getCurrentPhase());
    }

    @Test
    void entersPhaseTwoWhenHealthReachesHalf() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        d.takeDamage(Hits.pumped());
        d.takeDamage(Hits.normal());
        assertEquals(1, d.getCurrentPhase()); // health 5
        d.takeDamage(Hits.normal());
        assertEquals(4, d.getHealth());
        assertEquals(2, d.getCurrentPhase()); // tepat setengah
    }

    @Test
    void fireBreathIsFasterInPhaseTwo() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        d.takeDamage(Hits.pumped());
        d.takeDamage(Hits.pumped()); // health 4 -> fase 2
        tick(d, 5.0 + 1.0); // cooldown + warning -> ACTIVE
        assertEquals(Boss.State.ACTIVE, d.getState());
        tick(d, 0.5);
        assertEquals(Boss.State.COOLDOWN, d.getState()); // aktif hanya 0,5 dtk
    }

    @Test
    void defeatPublishesBossDefeatedOnceAndNoEnemyDefeated() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        for (int i = 0; i < 3; i++) {
            d.takeDamage(Hits.pumped());
            assertTrue(d.isActive());
        }
        d.takeDamage(Hits.pumped());
        assertFalse(d.isActive());
        d.takeDamage(Hits.pumped()); // sudah kalah

        assertEquals(1, bossEvents.size());
        assertEquals(500, bossEvents.get(0).scoreValue());
        assertEquals(0, enemyEvents.size());
    }

    @Test
    void defeatedBossStopsAttackingAndHasNoDangerTiles() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        for (int i = 0; i < 4; i++) d.takeDamage(Hits.pumped());
        tick(d, 10.0);
        assertEquals(Boss.State.COOLDOWN, d.getState());
        assertTrue(d.getDangerTiles().isEmpty());
        assertFalse(d.isDangerous(p(7, 7)));
    }

    // ------------------------------------------------------------ pola serangan
    @Test
    void fireBreathStopsAtBlocks() {
        world.setPlayer(p(7, 5)); // (7,6) adalah block -> player terlindungi
        FireBreathAttack fb = new FireBreathAttack();
        assertFalse(fb.canUse(draco(fb), world));
    }

    @Test
    void fireBreathRayStopsBeforeBlockWhenPlayerIsClose() {
        world.setPlayer(p(7, 7));
        FireBreathAttack fb = new FireBreathAttack();
        Draco d = draco(fb);
        fb.lock(d, world);
        assertEquals(Set.of(p(7, 9), p(7, 8), p(7, 7)), fb.dangerTiles());
        assertFalse(fb.dangerTiles().contains(p(7, 6))); // (7,6) = block, tidak ikut terkena
    }

    @Test
    void biteRangeGrowsFromOneToTwoInPhaseTwo() {
        BiteAttack bite = new BiteAttack();

        world.setPlayer(p(7, 8)); // jarak 2
        Draco phase1 = draco(new FireBreathAttack());
        assertFalse(bite.canUse(phase1, world));
        world.setPlayer(p(7, 9)); // jarak 1
        assertTrue(bite.canUse(phase1, world));

        world.setPlayer(p(7, 7));
        Draco phase2 = draco(new FireBreathAttack());
        runOneAttack(phase2);
        phase2.takeDamage(Hits.pumped());
        phase2.takeDamage(Hits.pumped());
        assertEquals(2, phase2.getCurrentPhase());
        world.setPlayer(p(7, 8)); // jarak 2
        assertTrue(bite.canUse(phase2, world));
        bite.lock(phase2, world);
        assertEquals(Set.of(p(7, 9), p(7, 8)), bite.dangerTiles());
        assertEquals(0.75, bite.activeDuration(), 0.0001);
    }

    @Test
    void biteIsNotUsableWhenPlayerIsDiagonalOrFar() {
        BiteAttack bite = new BiteAttack();
        Draco d = draco(bite);
        world.setPlayer(p(6, 9)); // diagonal
        assertFalse(bite.canUse(d, world));
        world.setPlayer(p(7, 7)); // jarak 3
        assertFalse(bite.canUse(d, world));
    }

    @Test
    void swoopSlidesToPlayerPositionAndStopsThere() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new SwoopAttack());
        tick(d, 5.0 + 1.0); // cooldown + warning -> ACTIVE
        assertEquals(Boss.State.ACTIVE, d.getState());
        assertEquals(p(7, 10), d.getPosition()); // belum bergerak saat baru aktif
        tick(d, 0.25);
        assertEquals(p(7, 9), d.getPosition());
        tick(d, 0.25);
        assertEquals(p(7, 8), d.getPosition());
        tick(d, 0.5);
        assertEquals(Boss.State.COOLDOWN, d.getState());
        assertEquals(p(7, 7), d.getPosition());
    }

    @Test
    void swoopOnlyWhenAlignedAndTargetIsLockedAtWarning() {
        SwoopAttack swoop = new SwoopAttack();
        Draco d = draco(swoop);
        world.setPlayer(p(6, 7));
        assertFalse(swoop.canUse(d, world)); // tidak sebaris/sekolom

        world.setPlayer(p(7, 8));
        tick(d, 5.0); // WARNING dimulai, target (7,8)
        world.setPlayer(p(7, 7)); // player bergeser setelah target dikunci
        tick(d, 2.0);
        assertEquals(p(7, 8), d.getPosition());
    }

    @Test
    void swoopIsFasterInPhaseTwo() {
        SwoopAttack swoop = new SwoopAttack();
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        d.takeDamage(Hits.pumped());
        d.takeDamage(Hits.pumped());
        swoop.lock(d, world);
        assertEquals(0.5, swoop.activeDuration(), 0.0001);
    }

    @Test
    void wingGustCoversEightTilesInPhaseOneAndTwentyFourInPhaseTwo() {
        TestWorld open = TestWorld.open(9, 9);
        open.setPlayer(p(4, 7));
        Position center = p(4, 4);
        Draco d = new Draco(center, bus, new Random(1), List.of(new FireBreathAttack()));

        WingGustAttack gust = new WingGustAttack();
        gust.lock(d, open);
        assertEquals(8, gust.dangerTiles().size());
        assertTrue(gust.dangerTiles().contains(p(3, 3))); // diagonal ikut
        assertFalse(gust.dangerTiles().contains(center));

        // dorong ke fase 2 melalui Fire Breath
        for (int i = 0; i < 400 && d.getState() != Boss.State.COOLDOWN
                || d.getAttackPattern() == null; i++) d.update(DT, open);
        for (int i = 0; i < 400 && d.getState() != Boss.State.WARNING; i++) d.update(DT, open);
        for (int i = 0; i < 400 && d.getState() != Boss.State.COOLDOWN; i++) d.update(DT, open);
        d.takeDamage(Hits.pumped());
        d.takeDamage(Hits.pumped());
        assertEquals(2, d.getCurrentPhase());
        gust.lock(d, open);
        assertEquals(24, gust.dangerTiles().size());
    }

    @Test
    void wingGustSkipsBlockTilesAndMapEdges() {
        // boss di (7,10): fase 1 sekelilingnya bebas block -> 8 tile
        WingGustAttack gust = new WingGustAttack();
        gust.lock(draco(gust), world);
        assertEquals(8, gust.dangerTiles().size());

        // boss di pojok: tile di luar map / dinding tidak dihitung
        TestWorld open = TestWorld.open(9, 9);
        Draco corner = new Draco(p(1, 1), bus, new Random(1), List.of(gust));
        gust.lock(corner, open);
        assertEquals(3, gust.dangerTiles().size());
    }

    @Test
    void dangerTilesNeverIncludeBlocks() {
        // serangan tidak merusak block: tile block tidak pernah masuk danger tiles
        world.setPlayer(p(7, 7));
        Draco d = draco(new WingGustAttack());
        tick(d, 6.0);
        for (Position t : d.getDangerTiles()) assertTrue(world.isWalkable(t));
    }

    @Test
    void bossBodyContactIsDangerousOnlyWhileAlive() {
        Draco d = draco(new WingGustAttack());
        assertTrue(d.isDangerous(d.getPosition()));
    }

    @Test
    void emptyPatternListIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new Draco(bossPos, bus, new Random(), List.of()));
    }

    @Test
    void damageDependsOnBombType() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        d.takeDamage(Hits.normal());
        assertEquals(7, d.getHealth());
        d.takeDamage(Hits.remote());
        assertEquals(6, d.getHealth());
        d.takeDamage(Hits.pumped());
        assertEquals(4, d.getHealth());
    }

    @Test
    void sameExplosionActivationOnlyHurtsOnce() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        DamageSource explosion = Hits.pumped();
        for (int i = 0; i < 5; i++) d.takeDamage(explosion); // Explosion menyentuh boss selama 0,5 dtk
        assertEquals(6, d.getHealth());
        d.takeDamage(Hits.pumped()); // Explosion lain
        assertEquals(4, d.getHealth());
    }

    @Test
    void damageRejectedWhileInvulnerableDoesNotConsumeTheActivationId() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        DamageSource explosion = Hits.normal();
        d.takeDamage(explosion); // boss belum rentan -> diabaikan
        runOneAttack(d);
        d.takeDamage(explosion); // id yang sama, kini boss rentan -> tetap berlaku
        assertEquals(7, d.getHealth());
    }

    @Test
    void currentAttackSourceCarriesBossAttackTypeAndActivationId() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        runOneAttack(d);
        DamageSource s = d.currentAttackSource();
        assertEquals(DamageType.BOSS_ATTACK, s.getType());
        assertEquals(d.getActivationId(), s.getActivationId());
    }

    @Test
    void bossActivationIdsNeverCollideWithBombActivationIds() {
        world.setPlayer(p(7, 7));
        Draco d = draco(new FireBreathAttack());
        long bomb = Hits.normal().getActivationId();
        runOneAttack(d);
        assertNotEquals(bomb, d.getActivationId());
        assertTrue(d.getActivationId() > bomb); // generator global yang sama
        assertEquals(BombType.NORMAL, Hits.normal().getBombType());
    }
}
