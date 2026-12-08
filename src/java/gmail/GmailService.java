package gmail;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.api.services.gmail.model.*;
import model.EmailMessage;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class GmailService {
    private static final GsonFactory JSON = GsonFactory.getDefaultInstance();
    private final Gmail gmail;

    public GmailService(String appName) throws Exception {
        NetHttpTransport http = GoogleNetHttpTransport.newTrustedTransport();
        Credential credential = authorize(http);
        gmail = new Gmail.Builder(http, JSON, credential).setApplicationName(appName).build();
    }

    private Credential authorize(NetHttpTransport http) throws Exception {
        Path secret = Path.of("credentials.json");
        if (!Files.exists(secret))
            throw new FileNotFoundException(
                    "Missing credentials.json.");
        GoogleClientSecrets secrets = GoogleClientSecrets.load(JSON, Files.newBufferedReader(secret));
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(http, JSON, secrets,
                List.of(GmailScopes.GMAIL_READONLY, GmailScopes.GMAIL_SEND))
                .setDataStoreFactory(new FileDataStoreFactory(new File("tokens"))).setAccessType("offline").build();
        return new AuthorizationCodeInstalledApp(flow, new LocalServerReceiver.Builder().setPort(8888).build())
                .authorize("user");
    }

    public List<EmailMessage> fetch(String query) throws Exception {
        ListMessagesResponse response = gmail.users().messages().list("me").setQ(query).setMaxResults(1L).execute();
        List<EmailMessage> result = new ArrayList<>();
        if (response.getMessages() == null)
            return result;
        for (Message ref : response.getMessages()) {
            Message m = gmail.users().messages().get("me", ref.getId()).setFormat("full").execute();
            MessagePart payload = m.getPayload();
            String subject = header(payload, "Subject"), from = header(payload, "From");
            StringBuilder body = new StringBuilder();
            boolean attachments = false;
            collect(payload, body);
            attachments = hasAttachment(payload);
            result.add(new EmailMessage(m.getId(), m.getThreadId(), subject, from, body.toString(), attachments));
        }
        return result;
    }

    private String header(MessagePart p, String name) {
        if (p.getHeaders() == null)
            return "";
        return p.getHeaders().stream().filter(h -> name.equalsIgnoreCase(h.getName())).map(MessagePartHeader::getValue)
                .findFirst().orElse("");
    }

    private void collect(MessagePart p, StringBuilder out) {
        if (p == null)
            return;
        if (p.getBody() != null && p.getBody().getData() != null
                && ("text/plain".equalsIgnoreCase(p.getMimeType()) || "text/html".equalsIgnoreCase(p.getMimeType()))) {
            try {
                out.append(new String(Base64.getUrlDecoder().decode(p.getBody().getData()),
                        java.nio.charset.StandardCharsets.UTF_8)).append('\n');
            } catch (Exception ignored) {
            }
        }
        if (p.getParts() != null)
            for (MessagePart child : p.getParts())
                collect(child, out);
    }

    private boolean hasAttachment(MessagePart p) {
        if (p == null)
            return false;
        if (p.getFilename() != null && !p.getFilename().isBlank())
            return true;
        if (p.getParts() != null)
            for (MessagePart child : p.getParts())
                if (hasAttachment(child))
                    return true;
        return false;
    }

    public void forwardInline(String messageId, List<String> recipients) throws Exception {

        Message originalMessage = gmail.users().messages().get("me", messageId).setFormat("raw").execute();

        byte[] raw = Base64.getUrlDecoder().decode(originalMessage.getRaw());

        jakarta.mail.Session session = jakarta.mail.Session.getInstance(new Properties());

        jakarta.mail.internet.MimeMessage original = new jakarta.mail.internet.MimeMessage(session,
                new ByteArrayInputStream(raw));

        jakarta.mail.internet.MimeMessage forward = new jakarta.mail.internet.MimeMessage(session);

        String sender = gmail.users().getProfile("me").execute().getEmailAddress();

        forward.setFrom(new jakarta.mail.internet.InternetAddress(sender));

        for (String recipient : recipients) {
            forward.addRecipient(
                    jakarta.mail.Message.RecipientType.BCC,
                    new jakarta.mail.internet.InternetAddress(recipient));
        }
        forward.setSubject("Fwd: " + original.getSubject(), "UTF-8");

        jakarta.mail.Multipart multipart = new jakarta.mail.internet.MimeMultipart("mixed");

        StringBuilder header = new StringBuilder();

        header.append("Subject: ").append(original.getSubject()).append("\n");
        header.append("\n");

        jakarta.mail.internet.MimeBodyPart headerPart = new jakarta.mail.internet.MimeBodyPart();

        headerPart.setText(header.toString(), "UTF-8");

        multipart.addBodyPart(headerPart);

        jakarta.mail.internet.MimeBodyPart originalPart = new jakarta.mail.internet.MimeBodyPart();

        originalPart.setDataHandler(
                new jakarta.activation.DataHandler(
                        new jakarta.mail.util.ByteArrayDataSource(
                                original.getInputStream(),
                                original.getContentType())));

        multipart.addBodyPart(originalPart);

        forward.setContent(multipart);
        forward.saveChanges();

        ByteArrayOutputStream out = new ByteArrayOutputStream();

        forward.writeTo(out);

        Message send = new Message().setRaw(
                Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(out.toByteArray()));

        gmail.users().messages().send("me", send).execute();
    }
}
