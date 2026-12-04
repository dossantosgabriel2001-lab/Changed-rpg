import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Regras auxiliares das habilidades personalizadas dos inimigos. */
public final class MapEnemyAbilityRules {
    private static final String SUFFIX = ".visibility.properties";
    private static final Pattern NEXT_KEY_PATTERN = Pattern.compile(
            "^enemy\\.([A-Za-z0-9_-]+)\\.ability\\.(\\d+)\\.next$");
    private static final Pattern DEFENDIBLE_KEY_PATTERN = Pattern.compile(
            "^enemy\\.([A-Za-z0-9_-]+)\\.ability\\.(\\d+)\\.defendible$");
    private static final Pattern RULE_KEY_PATTERN = Pattern.compile(
            "^enemy\\.([A-Za-z0-9_-]+)\\.ability\\.(\\d+)\\.([A-Za-z][A-Za-z0-9]*)$");
    private static final Pattern ABILITY_CONFIG_KEY_PATTERN = Pattern.compile(
            "^enemy\\.([A-Za-z0-9_-]+)\\.ability\\.(\\d+)\\.([A-Za-z][A-Za-z0-9]*)$");
    private static final Pattern VICTORY_DIALOGUE_KEY_PATTERN = Pattern.compile(
            "^enemy\\.([A-Za-z0-9_-]+)\\.victoryDialogue$");
    private static final Pattern CONVERSATION_CONFIG_KEY_PATTERN = Pattern.compile(
            "^enemy\\.([A-Za-z0-9_-]+)\\.conversation\\.([A-Za-z][A-Za-z0-9]*)$");
    private static final Pattern BUTTON_ENEMY_PROGRESS_KEY_PATTERN = Pattern.compile(
            "^button\\.([1-9][0-9]*)\\.requiresEnemyDefeated$");

    private MapEnemyAbilityRules() { }

    /** Configurações avançadas de uma habilidade personalizada. */
    public static final class AbilityConfig {
        public String minEnemyHp = "";
        public String minPlayerHp = "";
        public String maxEnemyHp = "";
        public String maxPlayerHp = "";
        public boolean grabEnabled;
        public String grabStartText = "";
        public String grabHeldText = "";
        public int grabReleaseDamage = 1;
        public int grabStartInfection;
        public int grabPerTurnInfection;
        /** Turnos completos que precisam passar antes de reutilizar a habilidade. */
        public int cooldownTurns;
        /** Zero significa ilimitado durante a luta. */
        public int usesPerFight;
    }

    /** Configuração da ação CONVERSAR contra um perfil de inimigo personalizado. */
    public static final class ConversationConfig {
        /** Resultado mínimo (1d20 + Adestrar) para a conversa funcionar. */
        public int minToWork = 16;
        /** Resultado mínimo para encerrar o combate por conversa. */
        public int minToEndFight = 22;
        public String failureText = "";
        public String successText = "";
        public String endFightText = "";
    }

    /** Carrega todas as configurações avançadas por inimigo e índice de habilidade. */
    public static Map<String, Map<Integer, AbilityConfig>> loadAbilityConfigs(Path mapFile) {
        Map<String, Map<Integer, AbilityConfig>> result = new LinkedHashMap<>();
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return result;
        Properties properties = read(path);
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = ABILITY_CONFIG_KEY_PATTERN.matcher(key);
            if (!matcher.matches()) continue;
            String property = matcher.group(3);
            if (!isAdvancedAbilityProperty(property)) continue;
            try {
                String enemyId = decode(matcher.group(1));
                int abilityIndex = Integer.parseInt(matcher.group(2));
                if (abilityIndex < 0) continue;
                AbilityConfig config = result
                        .computeIfAbsent(enemyId, ignored -> new LinkedHashMap<>())
                        .computeIfAbsent(abilityIndex, ignored -> new AbilityConfig());
                String value = properties.getProperty(key, "");
                applyAbilityConfigValue(config, property, value);
            } catch (IllegalArgumentException ignored) {
                // Uma entrada malformada não impede o carregamento das demais.
            }
        }
        return result;
    }

    public static AbilityConfig getAbilityConfig(
            Map<String, Map<Integer, AbilityConfig>> configs, String enemyId, int abilityIndex) {
        if (configs == null || enemyId == null || abilityIndex < 0) return new AbilityConfig();
        Map<Integer, AbilityConfig> enemyConfigs = configs.get(enemyId);
        if (enemyConfigs == null) return new AbilityConfig();
        AbilityConfig config = enemyConfigs.get(abilityIndex);
        return config == null ? new AbilityConfig() : config;
    }

    public static AbilityConfig getAbilityConfig(Path mapFile, String enemyId, int abilityIndex) {
        return getAbilityConfig(loadAbilityConfigs(mapFile), enemyId, abilityIndex);
    }

    /** Salva todas as condições e dados de agarrão sem alterar o JSON do mapa. */
    public static void saveAbilityConfig(Path mapFile, String enemyId, int abilityIndex,
            AbilityConfig config) throws IOException {
        if (mapFile == null || enemyId == null || enemyId.isBlank()
                || abilityIndex < 0 || config == null) return;
        Path path = sidecar(mapFile);
        if (path == null) return;
        Properties properties = read(path);
        setConfigProperty(properties, enemyId, abilityIndex, "minEnemyHp", config.minEnemyHp);
        setConfigProperty(properties, enemyId, abilityIndex, "minPlayerHp", config.minPlayerHp);
        setConfigProperty(properties, enemyId, abilityIndex, "maxEnemyHp", config.maxEnemyHp);
        setConfigProperty(properties, enemyId, abilityIndex, "maxPlayerHp", config.maxPlayerHp);
        setConfigProperty(properties, enemyId, abilityIndex, "grabEnabled",
                config.grabEnabled ? "true" : "");
        setConfigProperty(properties, enemyId, abilityIndex, "grabStartText", config.grabStartText);
        setConfigProperty(properties, enemyId, abilityIndex, "grabHeldText", config.grabHeldText);
        setConfigProperty(properties, enemyId, abilityIndex, "grabReleaseDamage",
                config.grabReleaseDamage <= 0 ? "" : Integer.toString(config.grabReleaseDamage));
        setConfigProperty(properties, enemyId, abilityIndex, "grabStartInfection",
                config.grabStartInfection <= 0 ? "" : Integer.toString(config.grabStartInfection));
        setConfigProperty(properties, enemyId, abilityIndex, "grabPerTurnInfection",
                config.grabPerTurnInfection <= 0 ? "" : Integer.toString(config.grabPerTurnInfection));
        setConfigProperty(properties, enemyId, abilityIndex, "cooldownTurns",
                config.cooldownTurns <= 0 ? "" : Integer.toString(config.cooldownTurns));
        setConfigProperty(properties, enemyId, abilityIndex, "usesPerFight",
                config.usesPerFight <= 0 ? "" : Integer.toString(config.usesPerFight));
        write(path, properties);
    }

    private static boolean isAdvancedAbilityProperty(String property) {
        return switch (property) {
            case "minEnemyHp", "minPlayerHp", "maxEnemyHp", "maxPlayerHp",
                    "grabEnabled", "grabStartText", "grabHeldText", "grabReleaseDamage",
                    "grabStartInfection", "grabPerTurnInfection", "cooldownTurns",
                    "usesPerFight" -> true;
            default -> false;
        };
    }

    private static void applyAbilityConfigValue(AbilityConfig config, String property, String value) {
        switch (property) {
            case "minEnemyHp" -> config.minEnemyHp = value;
            case "minPlayerHp" -> config.minPlayerHp = value;
            case "maxEnemyHp" -> config.maxEnemyHp = value;
            case "maxPlayerHp" -> config.maxPlayerHp = value;
            case "grabEnabled" -> config.grabEnabled = Boolean.parseBoolean(value.trim());
            case "grabStartText" -> config.grabStartText = value;
            case "grabHeldText" -> config.grabHeldText = value;
            case "grabReleaseDamage" -> config.grabReleaseDamage = parseNonNegative(value, 1);
            case "grabStartInfection" -> config.grabStartInfection = parseNonNegative(value, 0);
            case "grabPerTurnInfection" -> config.grabPerTurnInfection = parseNonNegative(value, 0);
            case "cooldownTurns" -> config.cooldownTurns = parseNonNegative(value, 0);
            case "usesPerFight" -> config.usesPerFight = parseNonNegative(value, 0);
            default -> { }
        }
    }

    private static int parseNonNegative(String value, int fallback) {
        try { return Math.max(0, Integer.parseInt(value.trim())); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private static void setConfigProperty(Properties properties, String enemyId, int abilityIndex,
            String property, String value) {
        String key = abilityConfigKey(enemyId, abilityIndex, property);
        if (value == null || value.isBlank()) properties.remove(key);
        else properties.setProperty(key, value);
    }

    private static String abilityConfigKey(String enemyId, int abilityIndex, String property) {
        return "enemy." + encode(enemyId) + ".ability." + abilityIndex + "." + property;
    }

    /** Configuração de um buff cumulativo, liberado a partir de um dia e sala. */
    public static final class DayBuffConfig {
        public int afterDay = 7;
        /** 0 significa qualquer sala. */
        public int roomId;
        public int chancePercent = 100;
        public int hpBonus;
        public int damageBonus;
        /** Bônus em pontos percentuais de infecção. */
        public int infectionBonusPercent;

        public DayBuffConfig() { }

        public DayBuffConfig(int afterDay, int roomId, int chancePercent,
                int hpBonus, int damageBonus, int infectionBonusPercent) {
            this.afterDay = Math.max(1, afterDay);
            this.roomId = Math.max(0, roomId);
            this.chancePercent = Math.max(0, Math.min(100, chancePercent));
            this.hpBonus = Math.max(0, hpBonus);
            this.damageBonus = Math.max(0, damageBonus);
            this.infectionBonusPercent = Math.max(0, infectionBonusPercent);
        }

        @Override public String toString() {
            return "Após dia " + afterDay + " | "
                    + (roomId <= 0 ? "qualquer sala" : "sala #" + roomId)
                    + " | " + chancePercent + "% | HP +" + hpBonus
                    + " | dano +" + damageBonus + " | infecção +" + infectionBonusPercent + "%";
        }
    }

    /** Carrega múltiplos buffs diários independentes de um inimigo. */
    public static Map<String, java.util.List<DayBuffConfig>> loadDayBuffConfigs(Path mapFile) {
        Map<String, java.util.List<DayBuffConfig>> result = new LinkedHashMap<>();
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return result;
        Properties properties = read(path);
        Pattern pattern = Pattern.compile("^enemy\\.([A-Za-z0-9_-]+)\\.dayBuff\\.(\\d+)\\.(day|room|chance|hp|damage|infection)$");
        Map<String, Map<Integer, DayBuffConfig>> grouped = new LinkedHashMap<>();
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = pattern.matcher(key);
            if (!matcher.matches()) continue;
            try {
                String enemyId = decode(matcher.group(1));
                int index = Integer.parseInt(matcher.group(2));
                String property = matcher.group(3);
                DayBuffConfig config = grouped.computeIfAbsent(enemyId, ignored -> new LinkedHashMap<>())
                        .computeIfAbsent(index, ignored -> new DayBuffConfig());
                String raw = properties.getProperty(key, "").trim();
                int value = parseNonNegative(raw, 0);
                switch (property) {
                    case "day" -> config.afterDay = Math.max(1, value);
                    case "room" -> config.roomId = value;
                    case "chance" -> config.chancePercent = Math.min(100, value);
                    case "hp" -> config.hpBonus = value;
                    case "damage" -> config.damageBonus = value;
                    case "infection" -> config.infectionBonusPercent = value;
                    default -> { }
                }
            } catch (IllegalArgumentException ignored) {
                // Uma regra inválida não impede carregar os demais buffs.
            }
        }
        grouped.forEach((enemyId, indexed) -> {
            java.util.List<DayBuffConfig> values = new java.util.ArrayList<>();
            indexed.entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .forEach(entry -> values.add(entry.getValue()));
            if (!values.isEmpty()) result.put(enemyId, java.util.List.copyOf(values));
        });
        return result;
    }

    public static java.util.List<DayBuffConfig> getDayBuffConfigs(
            Map<String, java.util.List<DayBuffConfig>> configs, String enemyId) {
        if (configs == null || enemyId == null) return java.util.List.of();
        return configs.getOrDefault(enemyId, java.util.List.of());
    }

    public static void saveDayBuffConfigs(Path mapFile, String enemyId,
            java.util.List<DayBuffConfig> configs) throws IOException {
        if (mapFile == null || enemyId == null || enemyId.isBlank()) return;
        Path path = sidecar(mapFile);
        if (path == null) return;
        Properties properties = read(path);
        String prefix = "enemy." + encode(enemyId) + ".dayBuff.";
        properties.stringPropertyNames().stream().filter(key -> key.startsWith(prefix))
                .toList().forEach(properties::remove);
        if (configs != null) {
            int index = 0;
            for (DayBuffConfig config : configs) {
                if (config == null) continue;
                String itemPrefix = prefix + index++ + ".";
                properties.setProperty(itemPrefix + "day", Integer.toString(Math.max(1, config.afterDay)));
                properties.setProperty(itemPrefix + "room", Integer.toString(Math.max(0, config.roomId)));
                properties.setProperty(itemPrefix + "chance", Integer.toString(Math.max(0, Math.min(100, config.chancePercent))));
                properties.setProperty(itemPrefix + "hp", Integer.toString(Math.max(0, config.hpBonus)));
                properties.setProperty(itemPrefix + "damage", Integer.toString(Math.max(0, config.damageBonus)));
                properties.setProperty(itemPrefix + "infection", Integer.toString(Math.max(0, config.infectionBonusPercent)));
            }
        }
        write(path, properties);
    }

    /** Carrega o cooldown diário definido para cada botão do mapa. */
    public static Map<Integer, Integer> loadButtonRetryCooldownDays(Path mapFile) {
        Map<Integer, Integer> result = new LinkedHashMap<>();
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return result;
        Properties properties = read(path);
        Pattern pattern = Pattern.compile("^button\\.([1-9][0-9]*)\\.retryCooldownDays$");
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = pattern.matcher(key);
            if (!matcher.matches()) continue;
            try {
                int id = Integer.parseInt(matcher.group(1));
                int days = parseNonNegative(properties.getProperty(key, "0"), 0);
                if (days > 0) result.put(id, days);
            } catch (NumberFormatException ignored) { }
        }
        return result;
    }

    public static int getButtonRetryCooldownDays(Path mapFile, int buttonId) {
        return loadButtonRetryCooldownDays(mapFile).getOrDefault(buttonId, 0);
    }

    public static void saveButtonRetryCooldownDays(Path mapFile, int buttonId, int days) throws IOException {
        if (mapFile == null || buttonId <= 0) return;
        Path path = sidecar(mapFile);
        if (path == null) return;
        Properties properties = read(path);
        String key = "button." + buttonId + ".retryCooldownDays";
        int safeDays = Math.max(0, days);
        if (safeDays == 0) properties.remove(key);
        else properties.setProperty(key, Integer.toString(safeDays));
        write(path, properties);
    }

    /** Carrega as regras de conversa específicas de cada inimigo. */
    public static Map<String, ConversationConfig> loadConversationConfigs(Path mapFile) {
        Map<String, ConversationConfig> result = new LinkedHashMap<>();
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return result;
        Properties properties = read(path);
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = CONVERSATION_CONFIG_KEY_PATTERN.matcher(key);
            if (!matcher.matches()) continue;
            try {
                String enemyId = decode(matcher.group(1));
                String property = matcher.group(2);
                ConversationConfig config = result.computeIfAbsent(enemyId,
                        ignored -> new ConversationConfig());
                String value = properties.getProperty(key, "");
                switch (property) {
                    case "minToWork" -> config.minToWork = parseNonNegative(value, 16);
                    case "minToEndFight" -> config.minToEndFight = parseNonNegative(value, 22);
                    case "failureText" -> config.failureText = value;
                    case "successText" -> config.successText = value;
                    case "endFightText" -> config.endFightText = value;
                    default -> { }
                }
            } catch (IllegalArgumentException ignored) {
                // Uma entrada malformada não impede carregar as demais.
            }
        }
        return result;
    }

    public static ConversationConfig getConversationConfig(
            Map<String, ConversationConfig> configs, String enemyId) {
        if (configs == null || enemyId == null) return new ConversationConfig();
        ConversationConfig config = configs.get(enemyId);
        return config == null ? new ConversationConfig() : config;
    }

    public static ConversationConfig getConversationConfig(Path mapFile, String enemyId) {
        return getConversationConfig(loadConversationConfigs(mapFile), enemyId);
    }

    /** Salva os limites e os três textos da conversa de um perfil. */
    public static void saveConversationConfig(Path mapFile, String enemyId,
            ConversationConfig config) throws IOException {
        if (mapFile == null || enemyId == null || enemyId.isBlank() || config == null) return;
        Path path = sidecar(mapFile);
        if (path == null) return;
        Properties properties = read(path);
        String prefix = "enemy." + encode(enemyId) + ".conversation.";
        setProperty(properties, prefix + "minToWork", Integer.toString(Math.max(0, config.minToWork)));
        setProperty(properties, prefix + "minToEndFight", Integer.toString(Math.max(0, config.minToEndFight)));
        setProperty(properties, prefix + "failureText", config.failureText);
        setProperty(properties, prefix + "successText", config.successText);
        setProperty(properties, prefix + "endFightText", config.endFightText);
        write(path, properties);
    }

    private static void setProperty(Properties properties, String key, String value) {
        if (value == null || value.isBlank()) properties.remove(key);
        else properties.setProperty(key, value);
    }

    /**
     * Carrega os requisitos de progresso por botão. Cada entrada associa o ID do
     * botão a um perfil de inimigo que precisa ter sido derrotado em combate.
     */
    public static Map<Integer, String> loadButtonEnemyProgressRequirements(Path mapFile) {
        Map<Integer, String> result = new LinkedHashMap<>();
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return result;
        Properties properties = read(path);
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = BUTTON_ENEMY_PROGRESS_KEY_PATTERN.matcher(key);
            if (!matcher.matches()) continue;
            try {
                int buttonId = Integer.parseInt(matcher.group(1));
                String enemyId = decode(properties.getProperty(key, "").trim());
                if (buttonId > 0 && !enemyId.isBlank()) result.put(buttonId, enemyId);
            } catch (IllegalArgumentException ignored) {
                // Ignora somente a regra inválida; as demais continuam disponíveis.
            }
        }
        return result;
    }

    public static String getButtonEnemyProgressRequirement(Path mapFile, int buttonId) {
        if (buttonId <= 0) return "";
        return loadButtonEnemyProgressRequirements(mapFile).getOrDefault(buttonId, "");
    }

    /**
     * Define qual inimigo personalizado precisa ser derrotado para liberar um
     * botão. ID vazio remove o requisito; demais propriedades do sidecar são
     * preservadas.
     */
    public static void saveButtonEnemyProgressRequirement(Path mapFile, int buttonId,
            String enemyId) throws IOException {
        if (mapFile == null || buttonId <= 0) return;
        Path path = sidecar(mapFile);
        if (path == null) return;
        Properties properties = read(path);
        String key = "button." + buttonId + ".requiresEnemyDefeated";
        if (enemyId == null || enemyId.isBlank()) properties.remove(key);
        else properties.setProperty(key, encode(enemyId.trim()));
        write(path, properties);
    }

    public static Path sidecar(Path mapFile) {
        if (mapFile == null || mapFile.getFileName() == null) return null;
        return mapFile.resolveSibling(mapFile.getFileName().toString() + SUFFIX);
    }

    public static Map<String, Map<Integer, Integer>> load(Path mapFile) {
        Map<String, Map<Integer, Integer>> result = new LinkedHashMap<>();
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return result;
        Properties properties = read(path);
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = NEXT_KEY_PATTERN.matcher(key);
            if (!matcher.matches()) continue;
            try {
                String enemyId = decode(matcher.group(1));
                int sourceIndex = Integer.parseInt(matcher.group(2));
                int targetIndex = Integer.parseInt(properties.getProperty(key, "-1").trim());
                if (sourceIndex < 0 || targetIndex < 0) continue;
                result.computeIfAbsent(enemyId, ignored -> new LinkedHashMap<>())
                        .put(sourceIndex, targetIndex);
            } catch (IllegalArgumentException ignored) {
                // Ignora somente entradas inválidas; as demais regras continuam disponíveis.
            }
        }
        return result;
    }

    /** Carrega o texto personalizado exibido quando cada inimigo é derrotado. */
    public static Map<String, String> loadVictoryDialogues(Path mapFile) {
        Map<String, String> result = new LinkedHashMap<>();
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return result;
        Properties properties = read(path);
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = VICTORY_DIALOGUE_KEY_PATTERN.matcher(key);
            if (!matcher.matches()) continue;
            try {
                String enemyId = decode(matcher.group(1));
                String dialogue = properties.getProperty(key, "");
                if (!dialogue.isBlank()) result.put(enemyId, dialogue);
            } catch (IllegalArgumentException ignored) {
                // Ignora apenas a entrada inválida.
            }
        }
        return result;
    }

    public static String getVictoryDialogue(Path mapFile, String enemyId) {
        if (enemyId == null || enemyId.isBlank()) return "";
        return loadVictoryDialogues(mapFile).getOrDefault(enemyId, "");
    }

    /** Salva o diálogo de vitória de um inimigo no mesmo arquivo auxiliar das regras. */
    public static void saveVictoryDialogue(Path mapFile, String enemyId, String dialogue)
            throws IOException {
        if (mapFile == null || enemyId == null || enemyId.isBlank()) return;
        Path path = sidecar(mapFile);
        if (path == null) return;
        Properties properties = read(path);
        String key = victoryDialogueKey(enemyId);
        String value = dialogue == null ? "" : dialogue;
        if (value.isBlank()) properties.remove(key);
        else properties.setProperty(key, value);
        write(path, properties);
    }

    /** Carrega a configuração "Defensível" de cada habilidade. Ausência significa Sim. */
    public static Map<String, Map<Integer, Boolean>> loadDefendibleRules(Path mapFile) {
        Map<String, Map<Integer, Boolean>> result = new LinkedHashMap<>();
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return result;
        Properties properties = read(path);
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = DEFENDIBLE_KEY_PATTERN.matcher(key);
            if (!matcher.matches()) continue;
            try {
                String enemyId = decode(matcher.group(1));
                int abilityIndex = Integer.parseInt(matcher.group(2));
                if (abilityIndex < 0) continue;
                boolean defendible = Boolean.parseBoolean(properties.getProperty(key, "true").trim());
                result.computeIfAbsent(enemyId, ignored -> new LinkedHashMap<>())
                        .put(abilityIndex, defendible);
            } catch (IllegalArgumentException ignored) {
                // Ignora somente entradas inválidas.
            }
        }
        return result;
    }

    public static boolean isAbilityDefendible(
            Map<String, Map<Integer, Boolean>> rules, String enemyId, int abilityIndex) {
        if (rules == null || enemyId == null || abilityIndex < 0) return true;
        Map<Integer, Boolean> enemyRules = rules.get(enemyId);
        return enemyRules == null ? true : enemyRules.getOrDefault(abilityIndex, true);
    }

    public static boolean isAbilityDefendible(Path mapFile, String enemyId, int abilityIndex) {
        return isAbilityDefendible(loadDefendibleRules(mapFile), enemyId, abilityIndex);
    }

    public static int getNextAbilityIndex(Map<String, Map<Integer, Integer>> rules,
            String enemyId, int sourceAbilityIndex) {
        if (rules == null || enemyId == null || sourceAbilityIndex < 0) return -1;
        Map<Integer, Integer> enemyRules = rules.get(enemyId);
        return enemyRules == null ? -1 : enemyRules.getOrDefault(sourceAbilityIndex, -1);
    }

    public static int getNextAbilityIndex(Path mapFile, String enemyId, int sourceAbilityIndex) {
        return getNextAbilityIndex(load(mapFile), enemyId, sourceAbilityIndex);
    }

    /** Habilita/desabilita se a habilidade pode ser escolhida pela seleção aleatória. */
    public static boolean isAbilityRandomEligible(Path mapFile, String enemyId, int abilityIndex) {
        if (mapFile == null || enemyId == null || abilityIndex < 0) return true;
        Properties properties = read(sidecar(mapFile));
        String key = abilityConfigKey(enemyId, abilityIndex, "randomEligible");
        return Boolean.parseBoolean(properties.getProperty(key, "true"));
    }

    public static void saveAbilityRandomEligible(Path mapFile, String enemyId,
            int abilityIndex, boolean eligible) throws IOException {
        if (mapFile == null || enemyId == null || enemyId.isBlank() || abilityIndex < 0) return;
        Path path = sidecar(mapFile);
        Properties properties = read(path);
        String key = abilityConfigKey(enemyId, abilityIndex, "randomEligible");
        if (eligible) properties.remove(key);
        else properties.setProperty(key, "false");
        write(path, properties);
    }

    public static void saveRule(Path mapFile, String enemyId, int sourceIndex, int targetIndex)
            throws IOException {
        if (mapFile == null || enemyId == null || enemyId.isBlank() || sourceIndex < 0) return;
        Path path = sidecar(mapFile);
        if (path == null) return;
        Properties properties = read(path);
        String key = nextKey(enemyId, sourceIndex);
        if (targetIndex < 0) properties.remove(key);
        else properties.setProperty(key, Integer.toString(targetIndex));
        write(path, properties);
    }

    /** Salva a regra de defesa; o padrão é Sim, então só grava Não quando necessário. */
    public static void saveDefendibleRule(Path mapFile, String enemyId, int abilityIndex,
            boolean defendible) throws IOException {
        if (mapFile == null || enemyId == null || enemyId.isBlank() || abilityIndex < 0) return;
        Path path = sidecar(mapFile);
        if (path == null) return;
        Properties properties = read(path);
        String key = defendibleKey(enemyId, abilityIndex);
        if (defendible) properties.remove(key);
        else properties.setProperty(key, "false");
        write(path, properties);
    }

    public static void removeEnemy(Path mapFile, String enemyId) throws IOException {
        if (mapFile == null || enemyId == null) return;
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return;
        Properties properties = read(path);
        String prefix = "enemy." + encode(enemyId) + ".";
        String encodedEnemyId = encode(enemyId);
        properties.stringPropertyNames().stream()
                .filter(name -> name.startsWith(prefix))
                .toList().forEach(properties::remove);
        // Também remove requisitos de botões que apontavam para este perfil.
        for (String name : properties.stringPropertyNames()) {
            if (BUTTON_ENEMY_PROGRESS_KEY_PATTERN.matcher(name).matches()
                    && encodedEnemyId.equals(properties.getProperty(name, "").trim())) {
                properties.remove(name);
            }
        }
        write(path, properties);
    }

    /** Reindexa todas as regras auxiliares depois que uma habilidade é removida. */
    public static void removeAbility(Path mapFile, String enemyId, int removedIndex)
            throws IOException {
        if (mapFile == null || enemyId == null || removedIndex < 0) return;
        Path path = sidecar(mapFile);
        if (path == null || !Files.isRegularFile(path)) return;
        Properties properties = read(path);
        String encodedId = encode(enemyId);
        String prefix = "enemy." + encodedId + ".ability.";
        Map<String, String> reindexed = new LinkedHashMap<>();

        for (String name : properties.stringPropertyNames()) {
            if (!name.startsWith(prefix)) continue;
            Matcher matcher = RULE_KEY_PATTERN.matcher(name);
            if (!matcher.matches()) continue;
            try {
                int source = Integer.parseInt(matcher.group(2));
                String property = matcher.group(3);
                String value = properties.getProperty(name, "");
                properties.remove(name);
                if (source == removedIndex) continue;
                if (source > removedIndex) source--;

                if ("next".equals(property)) {
                    int target = Integer.parseInt(value.trim());
                    if (target == removedIndex) continue;
                    if (target > removedIndex) target--;
                    if (target < 0) continue;
                    value = Integer.toString(target);
                }
                reindexed.put(abilityConfigKey(enemyId, source, property), value);
            } catch (NumberFormatException ignored) { }
        }
        for (Map.Entry<String, String> entry : reindexed.entrySet()) {
            properties.setProperty(entry.getKey(), entry.getValue());
        }
        write(path, properties);
    }

    /** Copia o sidecar completo, preservando visibilidade, sequência e defesa. */
    public static void copySidecar(Path sourceMap, Path targetMap) throws IOException {
        Path source = sidecar(sourceMap);
        Path target = sidecar(targetMap);
        if (source == null || target == null || source.equals(target) || !Files.isRegularFile(source)) return;
        Path parent = target.getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.copy(source, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    private static String nextKey(String enemyId, int sourceIndex) {
        return "enemy." + encode(enemyId) + ".ability." + sourceIndex + ".next";
    }

    private static String defendibleKey(String enemyId, int abilityIndex) {
        return "enemy." + encode(enemyId) + ".ability." + abilityIndex + ".defendible";
    }

    private static String victoryDialogueKey(String enemyId) {
        return "enemy." + encode(enemyId) + ".victoryDialogue";
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private static Properties read(Path path) {
        Properties properties = new Properties();
        if (path == null || !Files.isRegularFile(path)) return properties;
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        } catch (IOException ignored) { }
        return properties;
    }

    private static void write(Path path, Properties properties) throws IOException {
        if (properties.isEmpty()) {
            Files.deleteIfExists(path);
            return;
        }
        Path parent = path.getParent();
        if (parent != null) Files.createDirectories(parent);
        try (OutputStream output = Files.newOutputStream(path)) {
            properties.store(output, "Regras adicionais de visibilidade, progresso da campanha e habilidades dos inimigos");
        }
    }
}
