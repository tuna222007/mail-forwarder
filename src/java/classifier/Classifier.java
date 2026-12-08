package classifier;

import model.*;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public class Classifier {
    private static final Pattern SUBJECT_HINT = Pattern.compile("hoat dong");
    private static final Pattern BODY_HINT = Pattern.compile("diem ren luyen");

    public Classification classify(EmailMessage mail) {
        String subject = normalize(mail.subject());
        String body = normalize(mail.body());
        if (!SUBJECT_HINT.matcher(subject).find())
            return Classification.IGNORE;
        if (BODY_HINT.matcher(body).find())
            return Classification.FORWARD;
        return Classification.REVIEW;
    }

    private String normalize(String s) {
        if (s == null)
            return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT)
                .replace('đ', 'd').replaceAll("\\s+", " ");
    }
}
