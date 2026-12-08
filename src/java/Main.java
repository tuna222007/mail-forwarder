import config.AppConfig;
import gmail.GmailService;
import classifier.Classifier;
import db.Database;
import model.*;
import java.time.Instant;
import java.util.concurrent.*;

public class Main {
    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.load();
        GmailService gmail = new GmailService(config.appName());
        Classifier classifier = new Classifier();
        long startTime = Instant.now().getEpochSecond();
        String query = config.gmailQuery() + " after:" + startTime + " -in:sent";
        try (Database db = new Database(config.databaseFile())) {
            System.out.println("Mail Forwarder running. Cycle: " + config.pollMinutes() + " sec. Ctrl+C to exit.");
            ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
            Runnable job = () -> {
                try {
                    for (EmailMessage mail : gmail.fetch(query)) {
                        if (db.isProcessed(mail.id()))
                            continue;
                        Classification result = classifier.classify(mail);
                        System.out.printf("[%s] %s | %s%n", result, mail.subject(), mail.from());
                        if (result == Classification.FORWARD) {
                            gmail.forwardInline(mail.id(), config.recipients());
                            db.markProcessed(mail.id(), result.name());
                            System.out.println("  -> forwarding complete.");
                        } else if (result == Classification.IGNORE) {
                            db.markProcessed(mail.id(), result.name());
                        } else {
                            System.out.println("  -> pending, review");
                            db.markProcessed(mail.id(), result.name());
                        }
                        break;
                    }
                } catch (Exception e) {
                    System.err.println("Loi khi quet Gmail: " + e.getMessage());
                    e.printStackTrace();
                }
            };
            job.run();
            scheduler.scheduleWithFixedDelay(job, config.pollMinutes(), config.pollMinutes(), TimeUnit.SECONDS);
            Runtime.getRuntime().addShutdownHook(new Thread(scheduler::shutdown));
            new CountDownLatch(1).await();
        }
    }
}
