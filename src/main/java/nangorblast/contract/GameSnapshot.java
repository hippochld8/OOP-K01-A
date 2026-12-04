package nangorblast.contract;

import java.util.List;
import java.util.Set;

public record GameSnapshot(
    GameState state,
    int width,
    int height,
    char[][] grid,            
    int lives,
    int score,
    int remainingSeconds,
    BombType selectedBombType,
    boolean remoteUnlocked,
    int bossHealth,
    boolean bossVulnerable,
    Set<Position> warningTiles,
    List<String> statusMessages
) {}
