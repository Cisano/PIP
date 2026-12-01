import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Lato CLIENT: legge l'IP cifrato dal file sincronizzato,
 * lo decifra e lancia la connessione RDP.
 */
public class ShowRD {
    private static final Logger LOG = Logger.getLogger(ShowRD.class.getName());

    public static void main(String[] args) {
        try {
            String ip = readAndDecryptIp();
            if (ip == null || ip.isBlank()) {
                LOG.severe("Nessun IP valido trovato. Uscita.");
                return;
            }

            int port = Config.getInt("rdp.port", 3389);
            launchRdp(ip, port);

        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Errore fatale", e);
        }
    }

    private static String readAndDecryptIp() {
        Path path = Config.getOutputPath();
        LOG.info("Lettura file: " + path);

        if (!Files.exists(path)) {
            LOG.severe("File non trovato: " + path);
            return null;
        }

        try {
            String encrypted = Files.readString(path, StandardCharsets.UTF_8).trim();
            String secret = Config.getSecretKey();
            return AES.decrypt(encrypted, secret);
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Errore lettura file", e);
            return null;
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Errore decrittazione (chiave sbagliata?)", e);
            return null;
        }
    }

    private static void launchRdp(String ip, int port) throws IOException {
        String os = System.getProperty("os.name").toLowerCase();
        ProcessBuilder pb;

        if (os.contains("win")) {
            pb = new ProcessBuilder("cmd", "/c", "mstsc.exe", "/v:" + ip + ":" + port);
        } else if (os.contains("mac")) {
            // Richiede Microsoft Remote Desktop installato
            pb = new ProcessBuilder("open", 
                    "-a", "Microsoft Remote Desktop",
                    "rdp://full%20address=s:" + ip + ":" + port);
        } else {
            // Linux: prova xfreerdp o rdesktop
            pb = new ProcessBuilder("xfreerdp", "/v:" + ip + ":" + port);
        }

        pb.inheritIO();
        LOG.info("Avvio RDP verso " + ip + ":" + port);
        pb.start();
    }
}