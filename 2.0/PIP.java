import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Lato SERVER: recupera periodicamente l'IP pubblico, lo cifra
 * e lo salva in un file sincronizzato (es. Dropbox).
 */
public class PIP {
    private static final Logger LOG = Logger.getLogger(PIP.class.getName());
    private static final String[] IP_SERVICES = {
        "https://api.ipify.org",
        "https://checkip.amazonaws.com",
        "https://myexternalip.com/raw"
    };

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private String lastIp = "";
    private int serviceIndex = 0;

    public static void main(String[] args) {
        LOG.info("PIP avviato. Premi Ctrl+C per terminare.");
        new PIP().start();
    }

    public void start() {
        int intervalMinutes = Config.getInt("update.interval.minutes", 10);
        String secret = Config.getSecretKey();
        Path outputPath = Config.getOutputPath();

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "PIP-Scheduler");
            t.setDaemon(true);
            return t;
        });

        scheduler.scheduleAtFixedRate(() -> updateIp(secret, outputPath),
                0, intervalMinutes, TimeUnit.MINUTES);

        // Shutdown hook per terminare pulitamente
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("Chiusura in corso...");
            scheduler.shutdown();
        }));
    }

    private void updateIp(String secret, Path outputPath) {
        try {
            String ip = fetchPublicIp();
            if (ip == null || ip.equals(lastIp)) {
                LOG.fine("IP invariato o non disponibile, skip.");
                return;
            }

            String encrypted = AES.encrypt(ip, secret);
            Files.writeString(outputPath, encrypted, StandardCharsets.UTF_8);

            LOG.info("IP aggiornato: " + ip + " -> salvato in " + outputPath);
            lastIp = ip;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Errore durante l'aggiornamento IP", e);
        }
    }

    private String fetchPublicIp() {
        // Prova i servizi in round-robin finché uno non risponde
        for (int i = 0; i < IP_SERVICES.length; i++) {
            int idx = (serviceIndex + i) % IP_SERVICES.length;
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(IP_SERVICES[idx]))
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();
                HttpResponse<String> response = httpClient.send(request,
                        HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    serviceIndex = idx; // ricorda il servizio che ha funzionato
                    return response.body().trim();
                }
            } catch (IOException | InterruptedException e) {
                LOG.fine("Servizio " + IP_SERVICES[idx] + " non disponibile");
            }
        }
        return null;
    }
}