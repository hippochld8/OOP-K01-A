package nangorblast.bonus;

import nangorblast.audio.RetroSoundEngine;
import nangorblast.bomb.Bomb;
import nangorblast.bomb.BombManager;
import nangorblast.contract.Direction;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.EventBus;
import nangorblast.contract.Position;
import nangorblast.core.InvalidMapException;
import nangorblast.core.MapValidator;
import nangorblast.core.SimpleEventBus;
import nangorblast.core.ValidatedMapData;
import nangorblast.map.GreenGardenMap;
import nangorblast.map.MapMakerService;
import nangorblast.player.Player;
import nangorblast.score.ComboTracker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BonusFeaturesTest {

    @Test
    void bombKickSlidesUntilObstacleAndStillExplodes() throws Exception {
        MapMakerService maker = new MapMakerService();
        char[][] grid = maker.loadDefaultGrid();
        ValidatedMapData data = maker.validate(grid);
        GreenGardenMap map = new GreenGardenMap(data);

        // Row 1: #P..D...D...X# -> (1,1) walkable, (2,1) walkable, (3,1) walkable, (4,1) DestructibleBlock
        BombManager bm = new BombManager(14, 10);
        Player player = new Player(new Position(1, 1));
        Bomb bomb = bm.placeBomb(new Position(2, 1), player, 1, 1, false, map);
        assertNotNull(bomb);

        // Player kicks bomb RIGHT from (2,1): immediately moves to (3,1), blocked by D at (4,1)
        boolean kicked = bm.kickBombAt(new Position(2, 1), Direction.RIGHT, map, List.of(player));
        assertTrue(kicked);
        assertEquals(new Position(3, 1), bomb.getPosition());

        // Advance simulation: bomb hits D at (4,1), stops sliding, and fuse still detonates at 3.0s
        for (int i = 0; i < 35; i++) {
            bm.update(0.1, map, null, List.of(player));
        }
        assertTrue(bomb.isExploded(), "Kicked bomb must still explode when fuse reaches 0");
        assertNull(map.getBlockAt(new Position(4, 1)), "Destructible block next to stopped bomb must be destroyed");
    }

    @Test
    void mapMakerValidatesValidAndRejectsInvalidGrid() throws Exception {
        MapMakerService maker = new MapMakerService();
        char[][] valid = MapMakerService.createBlankBorderedGrid();
        ValidatedMapData validated = maker.validate(valid);
        assertEquals(MapValidator.EXPECTED_NORMAL_ENEMIES, validated.enemySpawns().size());

        // Remove Exit 'X' -> must throw InvalidMapException
        valid[1][12] = '.';
        assertThrows(InvalidMapException.class, () -> maker.validate(valid));
    }

    @Test
    void comboTrackerAwardsBonusForQuickKillsAndResetsAfterWindow() {
        EventBus bus = new SimpleEventBus();
        ComboTracker combo = new ComboTracker(bus);

        bus.publish(new EnemyDefeated(100));
        assertEquals(1, combo.getStreak());
        assertEquals(0, combo.getTotalComboBonus());

        combo.tick(1.5);
        bus.publish(new EnemyDefeated(100));
        assertEquals(2, combo.getStreak());
        assertEquals(50, combo.getTotalComboBonus());

        combo.tick(1.0);
        bus.publish(new EnemyDefeated(100));
        assertEquals(3, combo.getStreak());
        assertEquals(150, combo.getTotalComboBonus()); // 50 + 100

        // After 4s window expires, streak resets to 0
        combo.tick(4.5);
        assertEquals(0, combo.getStreak());
    }

    @Test
    void retroSoundEngineMuteToggleWorksSafely() {
        RetroSoundEngine sound = new RetroSoundEngine();
        assertFalse(sound.isMuted());
        assertTrue(sound.toggleMute());
        assertTrue(sound.isMuted());
        assertFalse(sound.toggleMute());
        sound.shutdown();
    }
}
