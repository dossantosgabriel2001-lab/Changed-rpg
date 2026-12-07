import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;

/** Reproduz uma trilha WAV personalizada em loop durante encontros específicos. */
public final class SnowFightAudio {
    private static final Object LOCK = new Object();
    private static volatile Clip activeClip;
    private static volatile Thread worker;
    private static long generation;

    private SnowFightAudio() { }

    /** Inicia o WAV em loop, procurando-o nas mesmas pastas de áudio do RPG. */
    public static void play(String fileName) {
        synchronized (AudioManager.TRANSITION_LOCK) {
            AudioManager.stopForTrackChange();
            stopForTrackChange();
            synchronized (LOCK) {
                long token = ++generation;
                worker = new Thread(() -> playInternal(fileName, token), "Snow_Fight");
                worker.setDaemon(true);
                worker.start();
            }
        }
    }

    /** Interrompe a trilha personalizada e libera o dispositivo de áudio. */
    public static void stop() {
        synchronized (AudioManager.TRANSITION_LOCK) {
            stopForTrackChange();
        }
    }

    static void stopForTrackChange() {
        Clip clip;
        synchronized (LOCK) {
            generation++;
            worker = null;
            clip = activeClip;
            activeClip = null;
        }
        if (clip != null) {
            try { clip.stop(); } catch (RuntimeException ignored) { }
            try { clip.close(); } catch (RuntimeException ignored) { }
        }
    }

    private static void playInternal(String fileName, long token) {
        Path audioFile = resolve(fileName);
        if (audioFile == null) {
            System.err.println("[RPG AUDIO] Arquivo " + fileName
                    + " não encontrado. Coloque-o em assets/audio, src/assets/audio, "
                    + "na pasta do RPG ou configure -Drpg.music.dir.");
            return;
        }
        Clip clip = null;
        try (AudioInputStream input = AudioSystem.getAudioInputStream(audioFile.toFile())) {
            clip = AudioSystem.getClip();
            clip.open(input);
            synchronized (LOCK) {
                if (token != generation) {
                    clip.close();
                    return;
                }
                activeClip = clip;
            }
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            System.out.println("[RPG AUDIO] Reproduzindo " + audioFile.toAbsolutePath());
        } catch (Exception exception) {
            if (clip != null) {
                try { clip.close(); } catch (RuntimeException ignored) { }
            }
            synchronized (LOCK) {
                if (token == generation) activeClip = null;
            }
            System.err.println("[RPG AUDIO] Não foi possível reproduzir " + fileName
                    + ": " + exception.getMessage());
        }
    }

    private static Path resolve(String fileName) {
        Set<Path> bases = new LinkedHashSet<>();
        String configuredDirectory = System.getProperty("rpg.music.dir");
        if (configuredDirectory != null && !configuredDirectory.isBlank()) {
            Path configured = Path.of(configuredDirectory).toAbsolutePath().normalize();
            Path direct = configured.resolve(fileName);
            if (Files.isRegularFile(direct)) return direct;
            addBaseAndParents(bases, configured);
        }
        Path workingDirectory = Path.of(System.getProperty("user.dir", "."))
                .toAbsolutePath().normalize();
        addBaseAndParents(bases, workingDirectory);
        try {
            URI location = SnowFightAudio.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI();
            Path codeLocation = Path.of(location).toAbsolutePath().normalize();
            if (!Files.isDirectory(codeLocation) && codeLocation.getParent() != null) {
                codeLocation = codeLocation.getParent();
            }
            addBaseAndParents(bases, codeLocation);
        } catch (Exception ignored) { }

        for (Path base : bases) {
            Path candidate = base.resolve("assets").resolve("audio").resolve(fileName).normalize();
            if (Files.isRegularFile(candidate)) return candidate;
            candidate = base.resolve("src").resolve("assets").resolve("audio")
                    .resolve(fileName).normalize();
            if (Files.isRegularFile(candidate)) return candidate;
            candidate = base.resolve(fileName).normalize();
            if (Files.isRegularFile(candidate)) return candidate;
        }
        return null;
    }

    private static void addBaseAndParents(Set<Path> bases, Path base) {
        Path current = base;
        for (int depth = 0; current != null && depth < 6; depth++, current = current.getParent()) {
            bases.add(current);
        }
    }
}
