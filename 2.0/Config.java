import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Gestisce la configurazione esterna del progetto.
 * Evita hardcoded values e rende il codice cross-platform.
 */
public class Config {
    private static final Logger LOG = Logger.getLogger(Config.class.getName());
    private static final Properties props = new Properties();

    static {
        // Prova a caricare da file esterno, altrimenti dalle risorse
        Path externalConfig = Paths.get("config.properties");
        try (InputStream in = Files.exists(externalConfig) 
                ? Files.newInputStream(externalConfig)
                : Config.class.getResourceAsStream("/config.properties")) {
            if (in != null) {
                props.load(in);
            } else {
                LOG.warning("config.properties non trovato, uso valori di default");
            }
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Errore nel caricamento della configurazione", e);
        }
    }

    public static String get(String key, String defaultValue) {
        return props.getProperty(key, defaultValue);
    }

    public static int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(props.getProperty(key));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * Costruisce il percorso del file di output in modo cross-platform.
     * Cerca di individuare automaticamente la cartella Dropbox.
     */
    public static Path getOutputPath() {
        String home = System.getProperty("user.home");
        String relativePath = get("dropbox.relative.path", "Dropbox");
        String filename = get("output.filename", "output.txt");

        // Prova prima il percorso standard, poi varianti comuni
        Path[] candidates = {
            Paths.get(home, relativePath, filename),
            Paths.get(home, "Dropbox", filename),
            Paths.get(home, "OneDrive", filename)
        };

        for (Path p : candidates) {
            if (Files.exists(p.getParent())) {
                return p;
            }
        }
        // Fallback: usa il primo percorso (verrà creato se necessario)
        return candidates[0];
    }

    public static String getSecretKey() {
        return get("secret.key", "DefaultKey1234567890!");
    }
}