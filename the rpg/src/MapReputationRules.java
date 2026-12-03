import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Persistência das regras de reputação de botões em relação a NPCs/inimigos personalizados. */
public final class MapReputationRules {
    private static final String SUFFIX = ".visibility.properties";
    private static final Pattern BUTTON_RULE = Pattern.compile(
            "^button\\.([1-9][0-9]*)\\.reputation\\.([A-Za-z][A-Za-z0-9]*)$");

    private MapReputationRules() { }

    public static final class ButtonRule {
        /** Em branco significa que não há limite inferior/superior de exibição. */
        public String minimumToShow = "";
        public String maximumToShow = "";
        public int reputationGiven;
        public int reputationRemoved;
        /** Quantidade perdida quando o teste de status deste botão falha. */
        public int reputationRemovedOnFailure;
        public String affectedEnemyId = "";
        /** Integer.MAX_VALUE significa sem teto. O valor é o máximo final após esta ação. */
        public int maximumAfterUse = Integer.MAX_VALUE;
    }

    public static Map<Integer, ButtonRule> loadButtonRules(Path mapFile) {
        Map<Integer, ButtonRule> result = new LinkedHashMap<>();
        Path file = sidecar(mapFile);
        if (file == null || !Files.isRegularFile(file)) return result;
        Properties properties = read(file);
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = BUTTON_RULE.matcher(key);
            if (!matcher.matches()) continue;
            try {
                int buttonId = Integer.parseInt(matcher.group(1));
                String property = matcher.group(2);
                ButtonRule rule = result.computeIfAbsent(buttonId, ignored -> new ButtonRule());
                String value = properties.getProperty(key, "");
                switch (property) {
                    case "minToShow" -> rule.minimumToShow = value;
                    case "maxToShow" -> rule.maximumToShow = value;
                    case "given" -> rule.reputationGiven = parseInt(value, 0);
                    case "removed" -> rule.reputationRemoved = parseInt(value, 0);
                    case "removedOnFailure" -> rule.reputationRemovedOnFailure = parseInt(value, 0);
                    case "npc" -> rule.affectedEnemyId = decode(value);
                    case "maximumAfterUse" -> rule.maximumAfterUse = value.isBlank()
                            ? Integer.MAX_VALUE : parseInt(value, Integer.MAX_VALUE);
                    default -> { }
                }
            } catch (RuntimeException ignored) {
                // Ignora apenas a propriedade malformada.
            }
        }
        result.entrySet().removeIf(entry -> !isConfigured(entry.getValue()));
        return result;
    }

    public static ButtonRule getButtonRule(Map<Integer, ButtonRule> rules, int buttonId) {
        if (rules == null) return new ButtonRule();
        ButtonRule rule = rules.get(buttonId);
        return rule == null ? new ButtonRule() : rule;
    }

    public static ButtonRule getButtonRule(Path mapFile, int buttonId) {
        return getButtonRule(loadButtonRules(mapFile), buttonId);
    }

    public static void saveButtonRule(Path mapFile, int buttonId, ButtonRule rule) throws IOException {
        if (mapFile == null || buttonId <= 0 || rule == null) return;
        Path file = sidecar(mapFile);
        if (file == null) return;
        Properties properties = read(file);
        String prefix = "button." + buttonId + ".reputation.";
        set(properties, prefix + "minToShow", rule.minimumToShow);
        set(properties, prefix + "maxToShow", rule.maximumToShow);
        set(properties, prefix + "given", rule.reputationGiven <= 0
                ? "" : Integer.toString(rule.reputationGiven));
        set(properties, prefix + "removed", rule.reputationRemoved <= 0
                ? "" : Integer.toString(rule.reputationRemoved));
        set(properties, prefix + "removedOnFailure", rule.reputationRemovedOnFailure <= 0
                ? "" : Integer.toString(rule.reputationRemovedOnFailure));
        set(properties, prefix + "npc", rule.affectedEnemyId == null || rule.affectedEnemyId.isBlank()
                ? "" : encode(rule.affectedEnemyId));
        set(properties, prefix + "maximumAfterUse",
                rule.maximumAfterUse == Integer.MAX_VALUE ? ""
                        : Integer.toString(rule.maximumAfterUse));
        write(file, properties);
    }

    public static boolean hasVisibilityLimits(ButtonRule rule) {
        return rule != null && (!rule.minimumToShow.isBlank() || !rule.maximumToShow.isBlank());
    }

    public static boolean isVisibleAtReputation(ButtonRule rule, int reputation) {
        if (rule == null) return true;
        return meets(rule.minimumToShow, reputation, true)
                && meets(rule.maximumToShow, reputation, false);
    }

    /** Aplica ambos limites; sem NPC selecionado, regras de reputação não podem ser ignoradas. */
    public static boolean isVisibleAtReputation(ButtonRule rule, int reputation, boolean npcSelected) {
        if (rule == null) return true;
        if (!npcSelected) return !hasVisibilityLimits(rule);
        return isVisibleAtReputation(rule, reputation);
    }

    public static int applySuccessfulUse(ButtonRule rule, int currentReputation) {
        if (rule == null) return currentReputation;
        long valueAfterRemoval = (long) currentReputation - Math.max(0, rule.reputationRemoved);
        long gain = Math.max(0, rule.reputationGiven);
        if (gain > 0 && rule.maximumAfterUse != Integer.MAX_VALUE
                && valueAfterRemoval < rule.maximumAfterUse) {
            gain = Math.min(gain, (long) rule.maximumAfterUse - valueAfterRemoval);
        } else if (gain > 0 && rule.maximumAfterUse != Integer.MAX_VALUE) {
            gain = 0;
        }
        long value = valueAfterRemoval + gain;
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value));
    }

    public static int applyFailedUse(ButtonRule rule, int currentReputation) {
        if (rule == null) return currentReputation;
        long value = (long) currentReputation - Math.max(0, rule.reputationRemovedOnFailure);
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value));
    }

    private static boolean isConfigured(ButtonRule rule) {
        return !rule.minimumToShow.isBlank() || !rule.maximumToShow.isBlank()
                || rule.reputationGiven > 0 || rule.reputationRemoved > 0
                || rule.reputationRemovedOnFailure > 0
                || !rule.affectedEnemyId.isBlank() || rule.maximumAfterUse != Integer.MAX_VALUE;
    }

    private static boolean meets(String raw, int reputation, boolean minimum) {
        if (raw == null || raw.isBlank()) return true;
        try {
            int threshold = Integer.parseInt(raw.trim());
            return minimum ? reputation >= threshold : reputation <= threshold;
        } catch (NumberFormatException ignored) {
            // Um limite inválido é ignorado para não ocultar ou bloquear ações por acidente.
            return true;
        }
    }

    private static void set(Properties properties, String key, String value) {
        if (value == null || value.isBlank()) properties.remove(key);
        else properties.setProperty(key, value.trim());
    }

    private static int parseInt(String value, int fallback) {
        try { return Integer.parseInt(value.trim()); }
        catch (RuntimeException ignored) { return fallback; }
    }

    private static Path sidecar(Path mapFile) {
        if (mapFile == null || mapFile.getFileName() == null) return null;
        return mapFile.resolveSibling(mapFile.getFileName().toString() + SUFFIX);
    }

    private static Properties read(Path file) {
        Properties properties = new Properties();
        if (file == null || !Files.isRegularFile(file)) return properties;
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        } catch (IOException | RuntimeException exception) {
            System.err.println("Não foi possível carregar reputações do mapa: " + exception.getMessage());
        }
        return properties;
    }

    private static void write(Path file, Properties properties) throws IOException {
        Path parent = file.getParent();
        if (parent != null) Files.createDirectories(parent);
        try (OutputStream output = Files.newOutputStream(file)) {
            properties.store(output, "Regras de reputação por inimigo/NPC e botão");
        }
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        if (value == null || value.isBlank()) return "";
        try {
            return new String(Base64.getUrlDecoder().decode(value),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            return value;
        }
    }
}
