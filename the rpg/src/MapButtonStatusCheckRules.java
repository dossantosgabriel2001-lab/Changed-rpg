import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** Teste de atributo exigido antes da execução de um botão, independente da ação. */
public final class MapButtonStatusCheckRules {
    public static final String SIDECAR_SUFFIX = ".visibility.properties";
    private static final String PREFIX = "button.";
    private static final String RULE_SUFFIX = ".statusCheck.";
    private static final String[] VALID_STATS = {
        "Força", "Resistência", "Inteligência", "Carisma", "Destreza", "Sorte"
    };

    private MapButtonStatusCheckRules() { }

    public static final class Rule {
        public boolean enabled;
        public String statusName = "Força";
        public int difficulty = 10;
        public boolean consumeUseOnFailure;
    }

    public static Path sidecarPath(Path mapFile) {
        if (mapFile == null || mapFile.getFileName() == null) return null;
        return mapFile.resolveSibling(mapFile.getFileName().toString() + SIDECAR_SUFFIX);
    }

    public static Map<Integer, Rule> load(Path mapFile) {
        Map<Integer, Rule> result = new LinkedHashMap<>();
        Properties properties = read(sidecarPath(mapFile));
        for (String key : properties.stringPropertyNames()) {
            if (!key.startsWith(PREFIX) || !key.contains(RULE_SUFFIX)) continue;
            int marker = key.indexOf(RULE_SUFFIX);
            if (marker < 0) continue;
            int buttonId = parseInt(key.substring(PREFIX.length(), marker), -1);
            if (buttonId <= 0) continue;
            Rule rule = result.computeIfAbsent(buttonId, ignored -> new Rule());
            String field = key.substring(marker + RULE_SUFFIX.length());
            String value = properties.getProperty(key, "");
            switch (field) {
                case "enabled": rule.enabled = Boolean.parseBoolean(value); break;
                case "status": rule.statusName = validStat(value); break;
                case "difficulty": rule.difficulty = clamp(parseInt(value, 10), 1, 40); break;
                case "consumeOnFailure": rule.consumeUseOnFailure = Boolean.parseBoolean(value); break;
                default: break;
            }
        }
        return result;
    }

    public static Rule get(Map<Integer, Rule> rules, int buttonId) {
        if (rules == null) return new Rule();
        Rule rule = rules.get(buttonId);
        return rule == null ? new Rule() : copy(rule);
    }

    public static Rule get(Path mapFile, int buttonId) {
        return get(load(mapFile), buttonId);
    }

    /** Salva apenas as quatro propriedades desta regra, preservando o restante do sidecar. */
    public static void save(Path mapFile, int buttonId, Rule rule) throws IOException {
        if (mapFile == null || buttonId <= 0 || rule == null) return;
        Path file = sidecarPath(mapFile);
        if (file == null) return;
        Properties properties = read(file);
        String prefix = PREFIX + buttonId + RULE_SUFFIX;
        properties.setProperty(prefix + "enabled", Boolean.toString(rule.enabled));
        properties.setProperty(prefix + "status", validStat(rule.statusName));
        properties.setProperty(prefix + "difficulty", Integer.toString(clamp(rule.difficulty, 1, 40)));
        properties.setProperty(prefix + "consumeOnFailure", Boolean.toString(rule.consumeUseOnFailure));
        write(file, properties);
    }

    public static int modifierForStatValue(int value) {
        return Math.max(0, value) - 3;
    }

    public static boolean isSuccess(int dieResult, int modifier, int difficulty) {
        return dieResult + modifier >= clamp(difficulty, 1, 40);
    }

    public static String validStat(String value) {
        if (value != null) {
            for (String stat : VALID_STATS) if (stat.equalsIgnoreCase(value.trim())) return stat;
        }
        return "Força";
    }

    private static Rule copy(Rule source) {
        Rule result = new Rule();
        result.enabled = source.enabled;
        result.statusName = validStat(source.statusName);
        result.difficulty = clamp(source.difficulty, 1, 40);
        result.consumeUseOnFailure = source.consumeUseOnFailure;
        return result;
    }

    private static Properties read(Path file) {
        Properties properties = new Properties();
        if (file == null || !Files.isRegularFile(file)) return properties;
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        } catch (IOException | RuntimeException exception) {
            System.err.println("Não foi possível carregar testes de status dos botões: " + exception.getMessage());
        }
        return properties;
    }

    private static void write(Path file, Properties properties) throws IOException {
        Path parent = file.getParent();
        if (parent != null) Files.createDirectories(parent);
        try (OutputStream output = Files.newOutputStream(file)) {
            properties.store(output, "Testes de status obrigatórios dos botões");
        }
    }

    private static int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value.trim()); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
