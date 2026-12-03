import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Configurações de troca de itens por botão, armazenadas no sidecar do mapa. */
public final class MapButtonTradeRules {
    public static final String SIDECAR_SUFFIX = ".visibility.properties";
    private static final String PREFIX = "button.";

    private MapButtonTradeRules() { }

    public static final class TradeItem {
        public final String itemName;
        public final int quantity;

        public TradeItem(String itemName, int quantity) {
            this.itemName = itemName == null ? "" : itemName.trim();
            this.quantity = Math.max(1, quantity);
        }

        @Override public String toString() {
            return quantity + "x " + itemName;
        }
    }

    public static final class TradeRule {
        public final Map<String, Integer> costs;
        public final Map<String, Integer> rewards;

        public TradeRule(Map<String, Integer> costs, Map<String, Integer> rewards) {
            this.costs = immutablePositiveMap(costs);
            this.rewards = immutablePositiveMap(rewards);
        }

        public boolean isConfigured() {
            return !costs.isEmpty() && !rewards.isEmpty();
        }

        public boolean canAfford(Map<String, Integer> inventory) {
            if (!isConfigured() || inventory == null) return false;
            for (Map.Entry<String, Integer> entry : costs.entrySet()) {
                if (inventory.getOrDefault(entry.getKey(), 0) < entry.getValue()) return false;
            }
            return true;
        }

        private static Map<String, Integer> immutablePositiveMap(Map<String, Integer> source) {
            Map<String, Integer> result = new LinkedHashMap<>();
            if (source != null) {
                source.forEach((name, amount) -> {
                    if (name != null && !name.isBlank() && amount != null && amount > 0) {
                        result.merge(name.trim(), amount, Integer::sum);
                    }
                });
            }
            return Collections.unmodifiableMap(result);
        }
    }

    public static Path sidecarPath(Path mapFile) {
        if (mapFile == null) return null;
        return mapFile.resolveSibling(mapFile.getFileName().toString() + SIDECAR_SUFFIX);
    }

    public static Map<Integer, TradeRule> load(Path mapFile) {
        Properties properties = read(sidecarPath(mapFile));
        Map<Integer, TradeRule> result = new LinkedHashMap<>();
        for (String key : properties.stringPropertyNames()) {
            if (!key.startsWith(PREFIX) || !key.endsWith(".trade.enabled")) continue;
            int buttonId = parseInt(key.substring(PREFIX.length(), key.length() - ".trade.enabled".length()));
            if (buttonId <= 0 || !Boolean.parseBoolean(properties.getProperty(key, "false"))) continue;
            // Mantém a regra mesmo incompleta para o RPG bloquear o botão em vez
            // de tratá-lo acidentalmente como uma ação comum de inventário.
            TradeRule rule = loadRule(properties, buttonId);
            result.put(buttonId, rule);
        }
        return Collections.unmodifiableMap(result);
    }

    public static TradeRule loadForButton(Path mapFile, int buttonId) {
        if (buttonId <= 0) return new TradeRule(Map.of(), Map.of());
        // O editor também pode consultar uma configuração desativada para que
        // os itens não desapareçam ao trocar Troca por outro tipo e voltar depois.
        Properties properties = read(sidecarPath(mapFile));
        return loadRule(properties, buttonId);
    }

    public static boolean isEnabled(Path mapFile, int buttonId) {
        if (buttonId <= 0) return false;
        return Boolean.parseBoolean(read(sidecarPath(mapFile))
                .getProperty(key(buttonId, "trade.enabled"), "false"));
    }

    /** Altera somente o sinalizador, preservando itens e todas as outras regras do sidecar. */
    public static void setEnabled(Path mapFile, int buttonId, boolean enabled) throws IOException {
        if (mapFile == null || buttonId <= 0) return;
        Path sidecar = sidecarPath(mapFile);
        Properties properties = read(sidecar);
        String enabledKey = key(buttonId, "trade.enabled");
        if (enabled) properties.setProperty(enabledKey, "true");
        else properties.remove(enabledKey);
        write(sidecar, properties);
    }

    /** Substitui as duas listas de itens de uma troca, preservando as demais regras. */
    public static void save(Path mapFile, int buttonId,
            List<TradeItem> costs, List<TradeItem> rewards) throws IOException {
        if (mapFile == null || buttonId <= 0) return;
        Path sidecar = sidecarPath(mapFile);
        Properties properties = read(sidecar);
        clearList(properties, buttonId, "cost");
        clearList(properties, buttonId, "reward");
        List<TradeItem> normalizedCosts = normalize(costs);
        List<TradeItem> normalizedRewards = normalize(rewards);
        if (normalizedCosts.isEmpty() || normalizedRewards.isEmpty()) {
            properties.remove(key(buttonId, "trade.enabled"));
        } else {
            properties.setProperty(key(buttonId, "trade.enabled"), "true");
            saveList(properties, buttonId, "cost", normalizedCosts);
            saveList(properties, buttonId, "reward", normalizedRewards);
        }
        write(sidecar, properties);
    }

    private static TradeRule loadRule(Properties properties, int buttonId) {
        return new TradeRule(loadList(properties, buttonId, "cost"),
                loadList(properties, buttonId, "reward"));
    }

    private static Map<String, Integer> loadList(Properties properties, int buttonId, String side) {
        Map<String, Integer> result = new LinkedHashMap<>();
        String prefix = key(buttonId, "trade." + side + ".");
        int count = clamp(parseInt(properties.getProperty(prefix + "count", "0")), 0, 200);
        for (int index = 0; index < count; index++) {
            String item = properties.getProperty(prefix + index + ".item", "").trim();
            int quantity = clamp(parseInt(properties.getProperty(prefix + index + ".quantity", "0")), 0, 999999);
            if (!item.isEmpty() && quantity > 0) result.merge(item, quantity, Integer::sum);
        }
        return result;
    }

    private static void saveList(Properties properties, int buttonId, String side,
            List<TradeItem> entries) {
        String prefix = key(buttonId, "trade." + side + ".");
        properties.setProperty(prefix + "count", Integer.toString(entries.size()));
        for (int index = 0; index < entries.size(); index++) {
            TradeItem entry = entries.get(index);
            properties.setProperty(prefix + index + ".item", entry.itemName);
            properties.setProperty(prefix + index + ".quantity", Integer.toString(entry.quantity));
        }
    }

    private static void clearList(Properties properties, int buttonId, String side) {
        String prefix = key(buttonId, "trade." + side + ".");
        List<String> keys = new ArrayList<>(properties.stringPropertyNames());
        for (String property : keys) if (property.startsWith(prefix)) properties.remove(property);
    }

    private static List<TradeItem> normalize(List<TradeItem> entries) {
        Map<String, Integer> merged = new LinkedHashMap<>();
        if (entries != null) {
            for (TradeItem entry : entries) {
                if (entry == null || entry.itemName.isBlank() || entry.quantity <= 0) continue;
                merged.merge(entry.itemName, entry.quantity, Integer::sum);
            }
        }
        List<TradeItem> result = new ArrayList<>();
        merged.forEach((name, amount) -> result.add(new TradeItem(name, amount)));
        return result;
    }

    private static Properties read(Path sidecar) {
        Properties properties = new Properties();
        if (sidecar == null || !Files.isRegularFile(sidecar)) return properties;
        try (InputStream input = Files.newInputStream(sidecar)) {
            properties.load(input);
        } catch (IOException | RuntimeException exception) {
            System.err.println("Não foi possível ler as regras de troca: " + exception.getMessage());
        }
        return properties;
    }

    private static void write(Path sidecar, Properties properties) throws IOException {
        if (sidecar == null) return;
        if (properties.isEmpty()) {
            Files.deleteIfExists(sidecar);
            return;
        }
        Path parent = sidecar.getParent();
        if (parent != null) Files.createDirectories(parent);
        try (OutputStream output = Files.newOutputStream(sidecar)) {
            properties.store(output, "Configurações adicionais dos botões do mapa");
        }
    }

    private static String key(int buttonId, String property) {
        return PREFIX + buttonId + "." + property;
    }

    private static int parseInt(String value) {
        try { return Integer.parseInt(value == null ? "0" : value.trim()); }
        catch (RuntimeException ignored) { return 0; }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
