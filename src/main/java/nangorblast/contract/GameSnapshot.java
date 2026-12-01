package nangorblast.contract;

import java.util.List;
import java.util.Set;

public record GameSnapshot(
    GameState state,
    int width,
    int height,
    char[][] grid,             // simbol peta final sesuai legenda F07.2 (#, D, R, P, E, B, X, *, !, +, f, s, r, h)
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
