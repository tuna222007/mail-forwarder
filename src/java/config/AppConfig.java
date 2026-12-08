package config;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public record AppConfig(List<String> recipients, int pollMinutes, String gmailQuery, String databaseFile,
        String appName) {
    public static AppConfig load() throws IOException {
        Path path = Path.of("config", "app.properties");
        if (!Files.exists(path))
            throw new FileNotFoundException(
                    "config/app.properties is not exist. Look for app.properties.example and add app.properties.");
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
        }
        List<String> recipients = Arrays.stream(p.getProperty("forward.recipients", "").split(","))
                .map(String::trim).filter(s -> !s.isBlank()).toList();
        if (recipients.isEmpty())
            throw new IllegalArgumentException("please configure at least 1 mail in forward.recipients");
        int interval = Integer.parseInt(p.getProperty("poll.interval.seconds", "30"));
        if (interval < 1)
            throw new IllegalArgumentException("poll.interval.seconds phai >= 1");
        return new AppConfig(recipients, interval, p.getProperty("gmail.query", "newer_than:7d -in:spam -in:trash"),
                p.getProperty("database.file", "data/mail-forwarder.db"),
                p.getProperty("oauth.application.name", "Mail Forwarder"));
    }
}
