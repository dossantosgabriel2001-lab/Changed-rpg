import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import java.util.LinkedHashMap;
import java.util.Map;

/** Persistência local da ficha do personagem e do último progresso salvo da campanha. */
public final class CharacterSave {
    // O save deve ficar ao lado do RPG.jar, não na pasta de trabalho arbitrária
    // escolhida pelo RPG.exe/Windows ao iniciar o processo Java.
    private static final Path SAVE_DIRECTORY = resolveSaveDirectory();
    private static final int SLOT_COUNT = 3;
    // Slot 1 mantém os caminhos antigos diretamente em /save para preservar
    // todas as campanhas existentes. Os slots 2 e 3 usam subpastas próprias.
    private static volatile int activeSlot = 1;
    private static volatile String lastSaveError = "";

    private static Path slotDirectory(int slot) {
        int safeSlot = Math.max(1, Math.min(SLOT_COUNT, slot));
        return safeSlot == 1 ? SAVE_DIRECTORY : SAVE_DIRECTORY.resolve("slot" + safeSlot);
    }

    private static Path saveFile() {
        return slotDirectory(activeSlot).resolve("character.properties");
    }

    private static Path sessionFile() {
        return slotDirectory(activeSlot).resolve("session.properties");
    }

    public static int getSlotCount() {
        return SLOT_COUNT;
    }

    public static int getActiveSlot() {
        return activeSlot;
    }

    public static void setActiveSlot(int slot) {
        if (slot < 1 || slot > SLOT_COUNT) {
            throw new IllegalArgumentException("Slot inválido: " + slot);
        }
        activeSlot = slot;
    }

    private static Path resolveSaveDirectory() {
        String configured = System.getProperty("rpg.save.dir", "").trim();
        if (!configured.isEmpty()) {
            return Paths.get(configured).toAbsolutePath().normalize();
        }

        Path workingSave = Paths.get(System.getProperty("user.dir", "."))
                .toAbsolutePath().normalize().resolve("save");
        try {
            URI sourceUri = CharacterSave.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI();
            Path source = Paths.get(sourceUri).toAbsolutePath().normalize();
            if (Files.isRegularFile(source)
                    && source.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")) {
                Path jarSave = source.getParent().resolve("save");
                migrateLegacySaveFiles(workingSave, jarSave);
                return jarSave;
            }
        } catch (Exception exception) {
            // Em execução por IDE/classes soltas, conserva o comportamento local antigo.
            System.err.println("[RPG SAVE] Não foi possível localizar a pasta do JAR: "
                    + exception.getMessage());
        }
        return workingSave;
    }

    /** Copia saves do antigo user.dir apenas quando o destino ao lado do JAR ainda não existe. */
    private static void migrateLegacySaveFiles(Path legacyDirectory, Path jarDirectory) {
        if (legacyDirectory.equals(jarDirectory) || !Files.isDirectory(legacyDirectory)) {
            return;
        }
        String[] files = {"character.properties", "session.properties"};
        for (String fileName : files) {
            Path legacyFile = legacyDirectory.resolve(fileName);
            Path targetFile = jarDirectory.resolve(fileName);
            if (Files.isRegularFile(legacyFile) && !Files.exists(targetFile)) {
                try {
                    Files.createDirectories(jarDirectory);
                    Files.copy(legacyFile, targetFile);
                    System.out.println("[RPG SAVE] Save antigo migrado: " + targetFile);
                } catch (IOException exception) {
                    System.err.println("[RPG SAVE] Não foi possível migrar " + legacyFile
                            + ": " + exception.getMessage());
                }
            }
        }
    }

    public static Path getSaveDirectory() {
        return slotDirectory(activeSlot);
    }

    public static Path getRootSaveDirectory() {
        return SAVE_DIRECTORY;
    }

    public static Path getSessionPath() {
        return sessionFile();
    }

    public static String getLastSaveError() {
        return lastSaveError;
    }

    private CharacterSave() {
    }

    public static boolean hasSave() {
        return Files.isRegularFile(saveFile());
    }

    public static boolean hasSave(int slot) {
        setActiveSlot(slot);
        return hasSave();
    }

    public static Path getSavePath() {
        return saveFile();
    }

    /** Indica se existe uma campanha salva durante um descanso. */
    public static boolean hasSession() {
        return Files.isRegularFile(sessionFile());
    }

    public static boolean hasSession(int slot) {
        setActiveSlot(slot);
        return hasSession();
    }

    /** Grava o estado completo da campanha no último ponto de descanso. */
    public static boolean saveSession(Map<String, String> session) {
        if (session == null || session.isEmpty()) {
            lastSaveError = "O estado da campanha está vazio; nenhum arquivo foi gravado.";
            return false;
        }

        Properties properties = new Properties();
        properties.setProperty("version", "1");
        for (Map.Entry<String, String> entry : session.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                properties.setProperty(entry.getKey(), entry.getValue());
            }
        }

        Path temporaryFile = sessionFile().resolveSibling(sessionFile().getFileName() + ".tmp");
        try {
            Files.createDirectories(slotDirectory(activeSlot));
            try (Writer writer = Files.newBufferedWriter(temporaryFile, StandardCharsets.UTF_8)) {
                properties.store(writer, "SYSTEM TERMINAL // CAMPAIGN SESSION SAVE");
            }
            try {
                Files.move(temporaryFile, sessionFile(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, sessionFile(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            lastSaveError = "";
            return true;
        } catch (IOException exception) {
            lastSaveError = exception.getClass().getSimpleName() + ": " + exception.getMessage()
                    + " (destino: " + sessionFile().toAbsolutePath() + ")";
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException ignored) {
                // Mantém a exceção original como causa principal.
            }
            exception.printStackTrace();
            return false;
        }
    }

    /** Carrega o último estado de campanha salvo, se houver. */
    public static Map<String, String> loadSession() {
        if (!hasSession()) {
            return new LinkedHashMap<>();
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(sessionFile(), StandardCharsets.UTF_8)) {
            properties.load(reader);
            Map<String, String> session = new LinkedHashMap<>();
            for (String key : properties.stringPropertyNames()) {
                if (!"version".equals(key)) {
                    session.put(key, properties.getProperty(key, ""));
                }
            }
            return session;
        } catch (IOException | IllegalArgumentException exception) {
            exception.printStackTrace();
            return new LinkedHashMap<>();
        }
    }

    /** Apaga apenas o progresso da campanha, mantendo a ficha do personagem. */
    public static boolean deleteSession() {
        try {
            return Files.deleteIfExists(sessionFile());
        } catch (IOException exception) {
            exception.printStackTrace();
            return false;
        }
    }

    public static boolean save(RpgScreen.CharacterSheet character) {
        if (character == null) {
            return false;
        }

        Properties properties = new Properties();
        properties.setProperty("version", "1");
        properties.setProperty("name", character.name);
        properties.setProperty("age", character.age);
        properties.setProperty("className", character.className);
        properties.setProperty("classAbilities", character.classAbilities);
        properties.setProperty("firstCharacteristic", character.firstCharacteristic);
        properties.setProperty("firstCharacteristicDescription",
                character.firstCharacteristicDescription);
        properties.setProperty("secondCharacteristic", character.secondCharacteristic);
        properties.setProperty("secondCharacteristicDescription",
                character.secondCharacteristicDescription);
        properties.setProperty("trauma", character.trauma);
        properties.setProperty("traumaDescription", character.traumaDescription);
        properties.setProperty("maxHp", Integer.toString(character.maxHp));
        properties.setProperty("maxEnergy", Integer.toString(character.maxEnergy));
        properties.setProperty("maxInfection", Integer.toString(character.maxInfection));

        properties.setProperty("statCount", Integer.toString(character.statNames.length));
        for (int i = 0; i < character.statNames.length; i++) {
            properties.setProperty("statName." + i, character.statNames[i]);
            int value = i < character.statValues.length ? character.statValues[i] : 0;
            properties.setProperty("statValue." + i, Integer.toString(value));
        }

        properties.setProperty("skillCount", Integer.toString(character.skillNames.length));
        for (int i = 0; i < character.skillNames.length; i++) {
            properties.setProperty("skillName." + i, character.skillNames[i]);
            int value = i < character.skillValues.length ? character.skillValues[i] : 0;
            properties.setProperty("skillValue." + i, Integer.toString(value));
        }

        try {
            Files.createDirectories(saveFile().getParent());
            try (Writer writer = Files.newBufferedWriter(saveFile(), StandardCharsets.UTF_8)) {
                properties.store(writer, "SYSTEM TERMINAL // CHARACTER SAVE");
            }
            return true;
        } catch (IOException exception) {
            exception.printStackTrace();
            return false;
        }
    }

    public static RpgScreen.CharacterSheet load() {
        if (!hasSave()) {
            return null;
        }

        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(saveFile(), StandardCharsets.UTF_8)) {
            properties.load(reader);

            int statCount = readCount(properties, "statCount", 0, 100);
            int skillCount = readCount(properties, "skillCount", 0, 100);
            String[] statNames = new String[statCount];
            int[] statValues = new int[statCount];
            String[] skillNames = new String[skillCount];
            int[] skillValues = new int[skillCount];

            for (int i = 0; i < statCount; i++) {
                statNames[i] = properties.getProperty("statName." + i, "Atributo " + (i + 1));
                statValues[i] = readInt(properties, "statValue." + i, 0);
            }
            for (int i = 0; i < skillCount; i++) {
                skillNames[i] = properties.getProperty("skillName." + i, "Perícia " + (i + 1));
                skillValues[i] = readInt(properties, "skillValue." + i, 0);
            }

            // Migração automática de fichas antigas: Pontaria foi adicionada
            // depois das primeiras versões e começa com zero pontos.
            boolean hasPontaria = false;
            for (String skillName : skillNames) {
                if ("Pontaria".equalsIgnoreCase(skillName)) {
                    hasPontaria = true;
                    break;
                }
            }
            if (!hasPontaria) {
                String[] migratedNames = java.util.Arrays.copyOf(skillNames, skillNames.length + 1);
                int[] migratedValues = java.util.Arrays.copyOf(skillValues, skillValues.length + 1);
                migratedNames[migratedNames.length - 1] = "Pontaria";
                skillNames = migratedNames;
                skillValues = migratedValues;
            }

            return new RpgScreen.CharacterSheet(
                    properties.getProperty("name", "Personagem"),
                    properties.getProperty("age", "20"),
                    properties.getProperty("className", "Sem classe"),
                    properties.getProperty("classAbilities", ""),
                    statNames,
                    statValues,
                    skillNames,
                    skillValues,
                    properties.getProperty("firstCharacteristic", ""),
                    properties.getProperty("firstCharacteristicDescription", ""),
                    properties.getProperty("secondCharacteristic", ""),
                    properties.getProperty("secondCharacteristicDescription", ""),
                    properties.getProperty("trauma", ""),
                    properties.getProperty("traumaDescription", ""),
                    Math.max(1, readInt(properties, "maxHp", 1)),
                    Math.max(1, readInt(properties, "maxEnergy", 1)),
                    Math.max(1, readInt(properties, "maxInfection", 100)));
        } catch (IOException | IllegalArgumentException exception) {
            exception.printStackTrace();
            return null;
        }
    }

    public static boolean deleteSave() {
        try {
            boolean characterDeleted = Files.deleteIfExists(saveFile());
            boolean sessionDeleted = Files.deleteIfExists(sessionFile());
            return characterDeleted || sessionDeleted || !hasSave() && !hasSession();
        } catch (IOException exception) {
            lastSaveError = exception.getClass().getSimpleName() + ": " + exception.getMessage();
            exception.printStackTrace();
            return false;
        }
    }

    private static int readCount(Properties properties, String key, int fallback, int maximum) {
        return Math.max(0, Math.min(maximum, readInt(properties, key, fallback)));
    }

    private static int readInt(Properties properties, String key, int fallback) {
        try {
            return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }
}
