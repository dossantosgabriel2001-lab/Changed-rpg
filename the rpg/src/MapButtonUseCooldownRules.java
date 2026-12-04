import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** Cooldown em dias após o uso de um botão personalizado. */
public final class MapButtonUseCooldownRules {
    private MapButtonUseCooldownRules() { }

    public static Map<Integer, Integer> load(Path mapFile) {
        Map<Integer, Integer> result = new LinkedHashMap<>();
        Path sidecar = MapEnemyAbilityRules.sidecar(mapFile);
        if (sidecar == null || !Files.isRegularFile(sidecar)) return result;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(sidecar)) {
            properties.load(input);
        } catch (IOException exception) {
            System.err.println("[MAP COOLDOWN] Não foi possível ler " + sidecar + ": " + exception.getMessage());
            return result;
        }
        for (String key : properties.stringPropertyNames()) {
            if (!key.startsWith("button.") || !key.endsWith(".useCooldownDays")) continue;
            String idText = key.substring("button.".length(), key.length() - ".useCooldownDays".length());
            try {
                int id = Integer.parseInt(idText);
                int days = Integer.parseInt(properties.getProperty(key, "0").trim());
                if (id > 0 && days > 0) result.put(id, Math.min(3650, days));
            } catch (NumberFormatException ignored) {
                // Ignora propriedades inválidas sem comprometer as demais regras.
            }
        }
        return result;
    }

    public static int getDays(Path mapFile, int buttonId) {
        if (buttonId <= 0) return 0;
        return load(mapFile).getOrDefault(buttonId, 0);
    }

    public static void saveDays(Path mapFile, int buttonId, int days) throws IOException {
        if (mapFile == null || buttonId <= 0) return;
        Path sidecar = MapEnemyAbilityRules.sidecar(mapFile);
        if (sidecar == null) return;
        Path parent = sidecar.getParent();
        if (parent != null) Files.createDirectories(parent);
        Properties properties = new Properties();
        if (Files.isRegularFile(sidecar)) {
            try (InputStream input = Files.newInputStream(sidecar)) {
                properties.load(input);
            }
        }
        String key = "button." + buttonId + ".useCooldownDays";
        int safeDays = Math.max(0, Math.min(3650, days));
        if (safeDays == 0) properties.remove(key);
        else properties.setProperty(key, Integer.toString(safeDays));
        try (OutputStream output = Files.newOutputStream(sidecar)) {
            properties.store(output, "Regras avançadas do mapa - não apagar");
        }
    }
}
