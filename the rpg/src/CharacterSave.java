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
    private static final Path SAVE_FILE = SAVE_DIRECTORY.resolve("character.properties");
    private static final Path SESSION_FILE = SAVE_DIRECTORY.resolve("session.properties");
    private static volatile String lastSaveError = "";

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
        return SAVE_DIRECTORY;
    }

    public static Path getSessionPath() {
        return SESSION_FILE;
    }

    public static String getLastSaveError() {
        return lastSaveError;
    }

    private CharacterSave() {
    }

    public static boolean hasSave() {
        return Files.isRegularFile(SAVE_FILE);
    }

    public static Path getSavePath() {
        return SAVE_FILE;
    }

    /** Indica se existe uma campanha salva durante um descanso. */
    public static boolean hasSession() {
        return Files.isRegularFile(SESSION_FILE);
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

        Path temporaryFile = SESSION_FILE.resolveSibling(SESSION_FILE.getFileName() + ".tmp");
        try {
            Files.createDirectories(SAVE_DIRECTORY);
            try (Writer writer = Files.newBufferedWriter(temporaryFile, StandardCharsets.UTF_8)) {
                properties.store(writer, "SYSTEM TERMINAL // CAMPAIGN SESSION SAVE");
            }
            try {
                Files.move(temporaryFile, SESSION_FILE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, SESSION_FILE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            lastSaveError = "";
            return true;
        } catch (IOException exception) {
            lastSaveError = exception.getClass().getSimpleName() + ": " + exception.getMessage()
                    + " (destino: " + SESSION_FILE.toAbsolutePath() + ")";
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
        try (Reader reader = Files.newBufferedReader(SESSION_FILE, StandardCharsets.UTF_8)) {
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
            return Files.deleteIfExists(SESSION_FILE);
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
        properties.setProperty("version", "2");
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
            Files.createDirectories(SAVE_FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(SAVE_FILE, StandardCharsets.UTF_8)) {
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
        try (Reader reader = Files.newBufferedReader(SAVE_FILE, StandardCharsets.UTF_8)) {
            properties.load(reader);
            int characterSaveVersion = readInt(properties, "version", 1);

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

            int savedMaxHp = Math.max(1, readInt(properties, "maxHp", 1));
            int savedMaxEnergy = Math.max(1, readInt(properties, "maxEnergy", 1));
            String savedClass = properties.getProperty("className", "Sem classe");
            int resistance = findNamedValue(statNames, statValues, "Resistência");
            int dexterity = findNamedValue(statNames, statValues, "Destreza");
            int classHpBonus = "Guarda".equalsIgnoreCase(savedClass) ? 3 : 0;
            int classEnergyBonus = "Sujeito de Teste".equalsIgnoreCase(savedClass) ? 8 : 0;
            int oldFormulaHp = 4 + resistance * 2 + classHpBonus;
            int newFormulaHp = 6 + resistance * 2 + classHpBonus;
            int oldFormulaEnergy = 6 + resistance * 3 + dexterity + classEnergyBonus;
            int newFormulaEnergy = 9 + resistance * 3 + dexterity + classEnergyBonus;
            boolean migratedBaseFormula = false;
            // Migração idempotente: só altera fichas cujos valores ainda correspondem
            // exatamente à fórmula antiga. Não duplica bônus em fichas já atualizadas.
            if (savedMaxHp == oldFormulaHp && oldFormulaHp != newFormulaHp) {
                savedMaxHp = newFormulaHp;
                migratedBaseFormula = true;
            }
            if (savedMaxEnergy == oldFormulaEnergy && oldFormulaEnergy != newFormulaEnergy) {
                savedMaxEnergy = newFormulaEnergy;
                migratedBaseFormula = true;
            }
            RpgScreen.CharacterSheet loadedCharacter = new RpgScreen.CharacterSheet(
                    properties.getProperty("name", "Personagem"),
                    properties.getProperty("age", "20"),
                    savedClass,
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
                    savedMaxHp,
                    savedMaxEnergy,
                    Math.max(1, readInt(properties, "maxInfection", 100)));
            if (migratedBaseFormula || characterSaveVersion < 2) {
                save(loadedCharacter);
            }
            return loadedCharacter;
        } catch (IOException | IllegalArgumentException exception) {
            exception.printStackTrace();
            return null;
        }
    }

    public static boolean deleteSave() {
        try {
            boolean characterDeleted = Files.deleteIfExists(SAVE_FILE);
            boolean sessionDeleted = Files.deleteIfExists(SESSION_FILE);
            return characterDeleted || sessionDeleted;
        } catch (IOException exception) {
            exception.printStackTrace();
            return false;
        }
    }

    private static int findNamedValue(String[] names, int[] values, String target) {
        for (int i = 0; i < names.length; i++) {
            if (target.equalsIgnoreCase(names[i])) {
                return i < values.length ? values[i] : 0;
            }
        }
        return 0;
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
