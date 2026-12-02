package nangorblast.enemy;

import nangorblast.boss.Draco;
import nangorblast.boss.FireBreathAttack;
import nangorblast.contract.BossDefeated;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.GameEvent;
import nangorblast.contract.Position;
import nangorblast.testutil.Hits;
import nangorblast.testutil.TestEventBus;
import nangorblast.testutil.TestWorld;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DefeatEventTest {

    @Test
    void fiveNormalEnemiesOnGreenGardenPublishFiveEventsWorth500() {
        TestEventBus bus = new TestEventBus();
        int[] total = {0};
        bus.subscribe(EnemyDefeated.class, e -> total[0] += e.scoreValue());

        TestWorld world = TestWorld.of(TestWorld.GREEN_GARDEN);
        List<NormalEnemy> enemies = new ArrayList<>();
        for (Position spawn : world.findAll('E')) enemies.add(NormalEnemy.patrol(List.of(spawn), bus));
        assertEquals(5, enemies.size());

        for (NormalEnemy e : enemies) e.takeDamage(Hits.normal());
        assertEquals(500, total[0]);
        assertEquals(5, bus.published().size());
    }

    @Test
    void normalEnemyPublishesEnemyDefeatedNotBossDefeated() {
        TestEventBus bus = new TestEventBus();
        NormalEnemy e = NormalEnemy.patrol(List.of(new Position(1, 1)), bus);
        e.takeDamage(Hits.normal());
        GameEvent only = bus.published().get(0);
        assertTrue(only instanceof EnemyDefeated);
        assertEquals(100, ((EnemyDefeated) only).scoreValue());
    }

    @Test
    void dracoPublishesBossDefeatedWithScore500() {
        TestEventBus bus = new TestEventBus();
        TestWorld world = TestWorld.of(TestWorld.GREEN_GARDEN);
        world.setPlayer(new Position(7, 7));
        Draco d = new Draco(world.find('B'), bus, new Random(1), List.of(new FireBreathAttack()));
        for (int i = 0; i < 400 && !d.isVulnerable(); i++) d.update(0.25, world);
        assertTrue(d.isVulnerable());
        for (int i = 0; i < 4; i++) d.takeDamage(Hits.pumped());
        assertEquals(1, bus.published().size());
        assertEquals(500, ((BossDefeated) bus.published().get(0)).scoreValue());
    }
}
