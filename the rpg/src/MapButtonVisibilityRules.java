import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Regras adicionais que controlam quando botões do mapa aparecem ou desaparecem. */
public final class MapButtonVisibilityRules {
    public static final String SIDECAR_SUFFIX = ".visibility.properties";
    private static final Pattern BUTTON_RULE = Pattern.compile(
            "^button\\.([1-9][0-9]*)\\.(hideWhenUsedUp|visibleAfterButtonId|hideAfterButtonId|visibleAfterButtonId2|hideAfterButtonId2|hideAfterEnemyId)$");

    private MapButtonVisibilityRules() { }

    public static final class Rule {
        public final boolean hideWhenUsedUp;
        public final int visibleAfterButtonId;
        public final int hideAfterButtonId;
        public final int visibleAfterButtonId2;
        public final int hideAfterButtonId2;
        public final String hideAfterEnemyId;

        public Rule(boolean hideWhenUsedUp, int visibleAfterButtonId, int hideAfterButtonId,
                int visibleAfterButtonId2, int hideAfterButtonId2, String hideAfterEnemyId) {
            this.hideWhenUsedUp = hideWhenUsedUp;
            this.visibleAfterButtonId = Math.max(0, visibleAfterButtonId);
            this.hideAfterButtonId = Math.max(0, hideAfterButtonId);
            this.visibleAfterButtonId2 = Math.max(0, visibleAfterButtonId2);
            this.hideAfterButtonId2 = Math.max(0, hideAfterButtonId2);
            this.hideAfterEnemyId = hideAfterEnemyId == null ? "" : hideAfterEnemyId;
        }
    }

    public static Map<Integer, Rule> load(Path mapFile) {
        if (mapFile == null) return Map.of();
        Path sidecar = sidecarPath(mapFile);
        if (!Files.isRegularFile(sidecar)) return Map.of();

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(sidecar)) {
            properties.load(input);
        } catch (IOException | RuntimeException exception) {
            System.err.println("Não foi possível carregar as regras de visibilidade: "
                    + exception.getMessage());
            return Map.of();
        }

        Map<Integer, MutableRule> mutable = new LinkedHashMap<>();
        for (String key : properties.stringPropertyNames()) {
            Matcher matcher = BUTTON_RULE.matcher(key);
            if (!matcher.matches()) continue;
            try {
                int buttonId = Integer.parseInt(matcher.group(1));
                String property = matcher.group(2);
                String value = properties.getProperty(key, "").trim();
                MutableRule rule = mutable.computeIfAbsent(buttonId, ignored -> new MutableRule());
                switch (property) {
                    case "hideWhenUsedUp" -> rule.hideWhenUsedUp = Boolean.parseBoolean(value);
                    case "visibleAfterButtonId" -> rule.visibleAfterButtonId = parseNonNegative(value);
                    case "hideAfterButtonId" -> rule.hideAfterButtonId = parseNonNegative(value);
                    case "visibleAfterButtonId2" -> rule.visibleAfterButtonId2 = parseNonNegative(value);
                    case "hideAfterButtonId2" -> rule.hideAfterButtonId2 = parseNonNegative(value);
                    case "hideAfterEnemyId" -> rule.hideAfterEnemyId = value;
                    default -> { }
                }
            } catch (NumberFormatException ignored) {
                // Ignora somente a regra inválida; as demais continuam disponíveis.
            }
        }

        Map<Integer, Rule> result = new LinkedHashMap<>();
        mutable.forEach((id, rule) -> {
            if (rule.hideWhenUsedUp || rule.visibleAfterButtonId > 0 || rule.hideAfterButtonId > 0
                    || rule.visibleAfterButtonId2 > 0 || rule.hideAfterButtonId2 > 0
                    || !rule.hideAfterEnemyId.isBlank()) {
                result.put(id, new Rule(rule.hideWhenUsedUp, rule.visibleAfterButtonId,
                        rule.hideAfterButtonId, rule.visibleAfterButtonId2,
                        rule.hideAfterButtonId2, rule.hideAfterEnemyId));
            }
        });
        return Map.copyOf(result);
    }

    public static Path sidecarPath(Path mapFile) {
        return mapFile.resolveSibling(mapFile.getFileName().toString() + SIDECAR_SUFFIX);
    }

    private static int parseNonNegative(String value) {
        try { return Math.max(0, Integer.parseInt(value)); }
        catch (RuntimeException ignored) { return 0; }
    }

    private static final class MutableRule {
        boolean hideWhenUsedUp;
        int visibleAfterButtonId;
        int hideAfterButtonId;
        int visibleAfterButtonId2;
        int hideAfterButtonId2;
        String hideAfterEnemyId = "";
    }
}
