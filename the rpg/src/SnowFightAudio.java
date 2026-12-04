/**
 * Compatibilidade com o controlador dedicado da luta Snow.
 * A reprodução usa o mesmo mecanismo de streaming e conversão WAV do AudioManager,
 * evitando depender de Clip ou de carregamento integral do arquivo na memória.
 */
public final class SnowFightAudio {
    private SnowFightAudio() { }

    public static void play(String fileName) {
        if (fileName == null || !"snow_fight.wav".equalsIgnoreCase(fileName.trim())) {
            System.err.println("[RPG AUDIO] Trilha Snow inválida: " + fileName);
            return;
        }
        AudioManager.playSnowFightMusic();
    }

    public static void stop() {
        AudioManager.stop();
    }
}
