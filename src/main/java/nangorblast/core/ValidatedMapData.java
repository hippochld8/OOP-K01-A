package nangorblast.core;

import nangorblast.contract.Position;
import java.util.List;

public record ValidatedMapData(
    char[][] grid,
    Position playerSpawn,
    List<Position> enemySpawns,
    Position bossSpawn,
    Position exitPosition,
    List<Position> destructiblePositions,
    List<Position> reinforcedPositions
) {}
