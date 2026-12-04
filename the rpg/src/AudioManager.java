import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;

/**
 * Reprodutor de música do RPG.
 * Procura as faixas em assets/audio e tenta primeiro tocar no formato WAV
 * original. Se o dispositivo não aceitar esse formato, converte para PCM
 * 44.1 kHz / 16-bit / estéreo. Inclui um modo de diagnóstico executável:
 * java -cp bin AudioManager [creation|exploration|battle|knight|snow]
 */
public final class AudioManager {
    private enum Track {
        CHARACTER_CREATION("character_creation.wav"),
        EXPLORATION("normal.wav"),
        NORMAL_BATTLE("battle_normal.wav"),
        KNIGHT_BATTLE("battle_knight.wav"),
        SNOW_FIGHT("snow_fight.wav");

        final String fileName;
        Track(String fileName) { this.fileName = fileName; }
    }

    private static final Object LOCK = new Object();
    private static final int BUFFER_SIZE = 16 * 1024;
    private static final int OUTPUT_BUFFER_SIZE = 64 * 1024;
    private static final AudioFormat FALLBACK_FORMAT = new AudioFormat(
            AudioFormat.Encoding.PCM_SIGNED, 44_100.0f, 16, 2, 4,
            44_100.0f, false);

    private static volatile long generation;
    private static volatile Track currentTrack;
    private static volatile SourceDataLine activeLine;

    private AudioManager() { }

    public static void playCharacterCreationMusic() { play(Track.CHARACTER_CREATION); }
    public static void playExplorationMusic() { play(Track.EXPLORATION); }
    public static void playBattleMusic(boolean knightBattle) {
        play(knightBattle ? Track.KNIGHT_BATTLE : Track.NORMAL_BATTLE);
    }
    public static void playSnowFightMusic() { play(Track.SNOW_FIGHT); }

    public static void stop() {
        synchronized (LOCK) {
            generation++;
            currentTrack = null;
            closeActiveLine();
            System.out.println("[RPG AUDIO] Reprodução interrompida.");
        }
    }

    private static void play(Track track) {
        synchronized (LOCK) {
            if (currentTrack == track) {
                // Não cria duas cópias da mesma faixa enquanto a primeira carrega.
                if (activeLine == null || activeLine.isOpen()) return;
            }
            generation++;
            long token = generation;
            currentTrack = track;
            closeActiveLine();
            Thread worker = new Thread(() -> streamTrack(track, token),
                    "RPG-Audio-" + track.name());
            worker.setDaemon(true);
            worker.start();
        }
    }

    private static void streamTrack(Track track, long token) {
        Path file = resolveTrack(track.fileName);
        if (file == null) {
            fail(token, "Arquivo não encontrado: " + track.fileName
                    + ". user.dir=" + System.getProperty("user.dir")
                    + ". Verifique se assets/audio está ao lado da pasta src.");
            return;
        }

        byte[] buffer = new byte[BUFFER_SIZE];
        while (isCurrent(token)) {
            SourceDataLine line = null;
            try (AudioInputStream source = AudioSystem.getAudioInputStream(file.toFile())) {
                AudioFormat sourceFormat = source.getFormat();
                AudioInputStream playbackStream = source;
                boolean converted = false;

                try {
                    line = openLine(sourceFormat);
                } catch (Exception originalFormatError) {
                    System.err.println("[RPG AUDIO] O dispositivo não aceitou o formato original "
                            + sourceFormat + ". Tentando converter. Motivo: "
                            + originalFormatError.getMessage());
                    if (!AudioSystem.isConversionSupported(FALLBACK_FORMAT, sourceFormat)) {
                        throw new IOException("O dispositivo não aceita o WAV original e o Java "
                                + "não oferece conversão para o formato alternativo.", originalFormatError);
                    }
                    playbackStream = AudioSystem.getAudioInputStream(FALLBACK_FORMAT, source);
                    line = openLine(FALLBACK_FORMAT);
                    converted = true;
                }

                try (AudioInputStream input = playbackStream == source ? null : playbackStream) {
                    synchronized (LOCK) {
                        if (generation != token) {
                            line.close();
                            return;
                        }
                        activeLine = line;
                    }
                    applyComfortableVolume(line, track);
                    line.start();
                    System.out.println("[RPG AUDIO] TOCANDO " + track.name()
                            + " | arquivo=" + file.toAbsolutePath()
                            + " | formato=" + (converted ? FALLBACK_FORMAT : sourceFormat)
                            + " | dispositivo=" + line.getLineInfo());

                    int read;
                    AudioInputStream stream = input == null ? source : input;
                    while (isCurrent(token) && (read = stream.read(buffer, 0, buffer.length)) != -1) {
                        if (read == 0) continue;
                        int offset = 0;
                        while (isCurrent(token) && offset < read) {
                            int written = line.write(buffer, offset, read - offset);
                            if (written <= 0) break;
                            offset += written;
                        }
                    }
                    if (isCurrent(token)) line.drain();
                }
            } catch (Exception exception) {
                if (isCurrent(token)) {
                    String message = exception.getClass().getSimpleName() + ": "
                            + (exception.getMessage() == null ? "sem mensagem" : exception.getMessage());
                    fail(token, "Falha ao reproduzir " + file.toAbsolutePath() + " — " + message);
                    exception.printStackTrace(System.err);
                }
                return;
            } finally {
                if (line != null) {
                    synchronized (LOCK) {
                        if (activeLine == line) activeLine = null;
                    }
                    try { line.stop(); } catch (Exception ignored) { }
                    try { line.flush(); } catch (Exception ignored) { }
                    try { line.close(); } catch (Exception ignored) { }
                }
            }
        }
    }

    private static SourceDataLine openLine(AudioFormat format) throws LineUnavailableException {
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
        Exception lastError = null;

        // Primeiro tenta o mixer padrão do Java.
        try {
            SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);
            line.open(format, OUTPUT_BUFFER_SIZE);
            return line;
        } catch (Exception exception) {
            lastError = exception;
        }

        // Depois tenta cada dispositivo listado pelo Windows/Java Sound.
        for (Mixer.Info mixerInfo : AudioSystem.getMixerInfo()) {
            Mixer mixer = AudioSystem.getMixer(mixerInfo);
            if (!mixer.isLineSupported(info)) continue;
            try {
                SourceDataLine line = (SourceDataLine) mixer.getLine(info);
                line.open(format, OUTPUT_BUFFER_SIZE);
                System.out.println("[RPG AUDIO] Mixer selecionado: " + mixerInfo.getName());
                return line;
            } catch (Exception exception) {
                lastError = exception;
            }
        }

        LineUnavailableException error = new LineUnavailableException(
                "Nenhum dispositivo de áudio abriu o formato " + format
                        + ". Mixers encontrados: " + AudioSystem.getMixerInfo().length);
        if (lastError != null) error.initCause(lastError);
        throw error;
    }

    private static void applyComfortableVolume(SourceDataLine line, Track track) {
        // A faixa de exploração original é bem mais baixa que as outras; o ganho
        // é aplicado somente se o mixer expuser o controle e sem exigir que ele exista.
        if (!line.isControlSupported(FloatControl.Type.MASTER_GAIN)) return;
        try {
            FloatControl gain = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
            float desired = track == Track.EXPLORATION ? 7.0f : 2.0f;
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), desired)));
        } catch (IllegalArgumentException ignored) { }
    }

    private static void fail(long token, String message) {
        if (!isCurrent(token)) return;
        System.err.println("[RPG AUDIO] ERRO: " + message);
        clearTrackIfCurrent(token);
    }

    private static boolean isCurrent(long token) {
        return generation == token && currentTrack != null;
    }

    private static void clearTrackIfCurrent(long token) {
        synchronized (LOCK) {
            if (generation == token) {
                currentTrack = null;
                closeActiveLine();
            }
        }
    }

    private static void closeActiveLine() {
        SourceDataLine line = activeLine;
        activeLine = null;
        if (line != null) {
            try { line.stop(); } catch (Exception ignored) { }
            try { line.flush(); } catch (Exception ignored) { }
            try { line.close(); } catch (Exception ignored) { }
        }
    }

    private static Path resolveTrack(String fileName) {
        Set<Path> bases = new LinkedHashSet<>();
        String configured = System.getProperty("rpg.music.dir");
        if (configured != null && !configured.isBlank()) {
            Path configuredPath = Path.of(configured).toAbsolutePath().normalize();
            Path direct = configuredPath.resolve(fileName);
            if (Files.isRegularFile(direct)) return direct;
            addBaseAndParents(bases, configuredPath);
        }
        addBaseAndParents(bases, Path.of(System.getProperty("user.dir", ".")));
        try {
            Path codeLocation = Path.of(AudioManager.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (!Files.isDirectory(codeLocation)) codeLocation = codeLocation.getParent();
            addBaseAndParents(bases, codeLocation);
        } catch (Exception exception) {
            System.err.println("[RPG AUDIO] Não foi possível localizar a pasta dos .class: "
                    + exception.getMessage());
        }
        for (Path base : bases) {
            Path direct = base.resolve("assets").resolve("audio").resolve(fileName).normalize();
            if (Files.isRegularFile(direct)) return direct;
            Path sourceLayout = base.resolve("src").resolve("assets")
                    .resolve("audio").resolve(fileName).normalize();
            if (Files.isRegularFile(sourceLayout)) return sourceLayout;
            Path besideApplication = base.resolve(fileName).normalize();
            if (Files.isRegularFile(besideApplication)) return besideApplication;
        }
        return null;
    }

    private static void addBaseAndParents(Set<Path> bases, Path start) {
        if (start == null) return;
        Path current = start.toAbsolutePath().normalize();
        for (int level = 0; current != null && level < 8; level++) {
            bases.add(current);
            current = current.getParent();
        }
    }

    /** Diagnóstico: java -cp bin AudioManager [creation|exploration|battle|knight|snow] */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== DIAGNÓSTICO DE ÁUDIO DO RPG ===");
        System.out.println("Java: " + System.getProperty("java.version"));
        System.out.println("Sistema: " + System.getProperty("os.name") + " / "
                + System.getProperty("os.arch"));
        System.out.println("Pasta de execução: " + System.getProperty("user.dir"));
        Mixer.Info[] mixers = AudioSystem.getMixerInfo();
        System.out.println("Dispositivos de áudio encontrados: " + mixers.length);
        for (Mixer.Info mixer : mixers) {
            System.out.println(" - " + mixer.getName() + " | " + mixer.getDescription());
        }
        for (Track track : Track.values()) {
            Path path = resolveTrack(track.fileName);
            if (path == null) {
                System.out.println("FAIXA AUSENTE: " + track.fileName);
            } else {
                try (AudioInputStream stream = AudioSystem.getAudioInputStream(path.toFile())) {
                    System.out.println("FAIXA OK: " + path.toAbsolutePath() + " | "
                            + stream.getFormat() + " | " + Files.size(path) + " bytes");
                } catch (Exception exception) {
                    System.out.println("FAIXA INVÁLIDA: " + track.fileName + " | " + exception);
                }
            }
        }

        Track[] tests;
        if (args.length == 0 || args[0].equalsIgnoreCase("all")) {
            tests = Track.values();
        } else {
            String requested = args[0].toLowerCase();
            Track selected = switch (requested) {
                case "exploration", "exploracao", "normal" -> Track.EXPLORATION;
                case "battle", "luta" -> Track.NORMAL_BATTLE;
                case "knight", "cavaleiro" -> Track.KNIGHT_BATTLE;
                case "snow", "snowfight", "snow_fight" -> Track.SNOW_FIGHT;
                case "creation", "criacao" -> Track.CHARACTER_CREATION;
                default -> Track.CHARACTER_CREATION;
            };
            tests = new Track[] { selected };
        }
        for (Track selected : tests) {
            System.out.println("\n--- TESTANDO " + selected.name() + " POR 6 SEGUNDOS ---");
            play(selected);
            Thread.sleep(6_000L);
            stop();
        }
        System.out.println("=== FIM DO DIAGNÓSTICO ===");
    }
}
