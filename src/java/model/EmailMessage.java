package model;

public record EmailMessage(String id, String threadId, String subject, String from, String body,
        boolean hasAttachments) {
}
