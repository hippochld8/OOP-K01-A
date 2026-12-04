package nangorblast.audio;

import nangorblast.contract.BossDefeated;
import nangorblast.contract.EnemyDefeated;
import nangorblast.contract.EventBus;
import nangorblast.contract.Win;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * BXX Kreativitas + Observer Pattern: Synthesizer efek suara retro 8-bit chiptune
 * murni memakai javax.sound.sampled tanpa aset file audio eksternal.
 * Berjalan di satu daemon thread terpisah sehingga tidak pernah memblokir game loop atau EDT.
 */
public final class RetroSoundEngine {
    private static final Logger logger = LoggerFactory.getLogger(RetroSoundEngine.class);
    private static final float SAMPLE_RATE = 22050f;

    public enum Sound {
        MENU_MOVE,
        MENU_CONFIRM,
        BOMB_PLACE,
        BOMB_KICK,
        EXPLOSION,
        POWERUP,
        ENEMY_DEFEATED,
        BOSS_DEFEATED,
        PLAYER_HURT,
        WIN,
        LOSE
    }

    private final AtomicBoolean muted = new AtomicBoolean(false);
    private final AtomicBoolean audioAvailable = new AtomicBoolean(true);
    private final ExecutorService audioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "retro-audio");
        t.setDaemon(true);
        return t;
    });

    public RetroSoundEngine() {
    }

    public RetroSoundEngine(EventBus eventBus) {
        attachToEventBus(eventBus);
    }

    public void attachToEventBus(EventBus eventBus) {
        if (eventBus == null) {
            return;
        }
        eventBus.subscribe(EnemyDefeated.class, e -> play(Sound.ENEMY_DEFEATED));
        eventBus.subscribe(BossDefeated.class, e -> play(Sound.BOSS_DEFEATED));
        eventBus.subscribe(Win.class, e -> play(Sound.WIN));
    }

    public boolean isMuted() {
        return muted.get();
    }

    public boolean toggleMute() {
        boolean next = !muted.get();
        muted.set(next);
        return next;
    }

    public void setMuted(boolean value) {
        muted.set(value);
    }

    public void play(Sound sound) {
        if (sound == null || muted.get() || !audioAvailable.get()) {
            return;
        }
        audioExecutor.submit(() -> synthesizeAndPlay(sound));
    }

    public void shutdown() {
        audioExecutor.shutdownNow();
    }

    private void synthesizeAndPlay(Sound sound) {
        byte[] pcm = switch (sound) {
            case MENU_MOVE -> squareTone(660, 28, 0.16);
            case MENU_CONFIRM -> concat(squareTone(523, 45, 0.22), squareTone(784, 70, 0.22));
            case BOMB_PLACE -> sweepTone(210, 95, 75, 0.26);
            case BOMB_KICK -> sweepTone(260, 560, 85, 0.26);
            case EXPLOSION -> noiseBoom(230, 0.34);
            case POWERUP -> concat(
                squareTone(523, 55, 0.22),
                squareTone(659, 55, 0.22),
                squareTone(784, 90, 0.24)
            );
            case ENEMY_DEFEATED -> concat(squareTone(440, 50, 0.22), squareTone(660, 80, 0.24));
            case BOSS_DEFEATED -> concat(
                squareTone(523, 70, 0.25),
                squareTone(659, 70, 0.25),
                squareTone(784, 70, 0.25),
                squareTone(1046, 170, 0.28)
            );
            case PLAYER_HURT -> sweepTone(380, 110, 170, 0.28);
            case WIN -> concat(
                squareTone(523, 80, 0.24),
                squareTone(659, 80, 0.24),
                squareTone(784, 80, 0.24),
                squareTone(1046, 220, 0.28)
            );
            case LOSE -> concat(
                squareTone(330, 110, 0.24),
                squareTone(277, 110, 0.24),
                squareTone(220, 220, 0.26)
            );
        };

        AudioFormat format = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format, Math.max(1024, pcm.length));
            line.start();
            line.write(pcm, 0, pcm.length);
            line.drain();
        } catch (Exception e) {
            audioAvailable.set(false);
            logger.debug("Audio device tidak tersedia, RetroSoundEngine beralih ke mode senyap: {}", e.getMessage());
        }
    }

    private static byte[] squareTone(double freqHz, int durationMs, double volume) {
        int samples = (int) (SAMPLE_RATE * durationMs / 1000.0);
        byte[] buf = new byte[samples];
        double period = SAMPLE_RATE / freqHz;
        for (int i = 0; i < samples; i++) {
            double env = 1.0 - (i / (double) samples) * 0.35;
            double wave = ((i % period) < (period / 2.0)) ? 1.0 : -1.0;
            buf[i] = (byte) (wave * 127.0 * volume * env);
        }
        return buf;
    }

    private static byte[] sweepTone(double startHz, double endHz, int durationMs, double volume) {
        int samples = (int) (SAMPLE_RATE * durationMs / 1000.0);
        byte[] buf = new byte[samples];
        double phase = 0.0;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) samples;
            double freq = startHz + (endHz - startHz) * t;
            phase += freq / SAMPLE_RATE;
            double wave = (phase - Math.floor(phase)) < 0.5 ? 1.0 : -1.0;
            double env = 1.0 - t * 0.5;
            buf[i] = (byte) (wave * 127.0 * volume * env);
        }
        return buf;
    }

    private static byte[] noiseBoom(int durationMs, double volume) {
        int samples = (int) (SAMPLE_RATE * durationMs / 1000.0);
        byte[] buf = new byte[samples];
        Random rng = new Random(42);
        byte held = 0;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) samples;
            // Sample-and-hold noise period grows over time for crunchy 8-bit boom
            int hold = 3 + (int) (t * 14);
            if (i % hold == 0) {
                held = (byte) ((rng.nextDouble() * 2.0 - 1.0) * 127.0);
            }
            double env = Math.pow(1.0 - t, 1.5);
            buf[i] = (byte) (held * volume * env);
        }
        return buf;
    }

    private static byte[] concat(byte[]... parts) {
        int total = 0;
        for (byte[] p : parts) {
            total += p.length;
        }
        byte[] out = new byte[total];
        int offset = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, out, offset, p.length);
            offset += p.length;
        }
        return out;
    }
}
