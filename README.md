# Student Conduct Mail Forwarder — Java 21

A background tool that checks Gmail at a configurable interval. It only considers messages received after the app starts and checks only the newest email on each polling cycle.

## How it works

- `FORWARD`: the subject matches `SUBJECT_HINT` and the message body matches `BODY_HINT`. The app sends the forwarded email to the configured recipients using BCC.
- `REVIEW`: the subject matches, but the body does not. The email is not sent and is marked as processed in SQLite.
- `IGNORE`: the subject does not match.
- SQLite stores each processed `message_id` and its classification to prevent duplicate processing. The search also excludes Sent messages so forwarded copies are not picked up and forwarded again.
- Emails with attachments are not excluded from automatic forwarding.
- The app creates a new email with the subject `Fwd: [original subject]`. It preserves the original message's MIME content and attachments, but the display may differ from Gmail's native Forward layout. It does not attach the original message as an `.eml` file.

> **Caution:** The filter uses keyword rules. Adjust `Classifier.java` to match the keywords from your organization.

## 1. Install the prerequisites

1. **JDK 21**.
2. **Apache Maven 3.9.16**.

## 2. Configure Gmail API access (OAuth)

1. Open the [Google Cloud Console](https://console.cloud.google.com/).
2. Download the client JSON, rename it to `credentials.json`, and place it in the same root as `pom.xml`.
3. On the first run, a browser opens for Google sign-in. Sign in with the Gmail account to scan and grant access. The token is stored in `tokens/` which will be generated in the first run so later runs do not require signing in again.

The app requests only two Gmail scopes: read email (`gmail.readonly`) and send email (`gmail.send`).

## 3. Configure recipients

Create the `config` directory, then copy the example file:

**Windows (Command Prompt):**

```bat
mkdir config
copy src\main\resources\app.properties.example config\app.properties
```

**macOS/Linux:**

```bash
mkdir -p config
cp src/main/resources/app.properties.example config/app.properties
```

Open `config/app.properties` and edit:

```properties
forward.recipients=email1@example.com,email2@example.com
```

Replace these with the actual recipient addresses. Separate multiple addresses with commas. Recipients are added as BCC so they cannot see one another's addresses.

Other settings:

```properties
poll.interval.seconds=xx (sec)
gmail.query=newer_than:7d -in:spam -in:trash -in:sent
database.file=data/mail-forwarder.db
oauth.application.name=Mail Forwarder
```

`poll.interval.seconds` is the polling interval in seconds. `gmail.query` uses Gmail search syntax. The app adds a time filter at startup to ignore messages that already exist, and requests only one result per polling cycle. If multiple emails arrive between polls, only the newest one will be checked, the older one will be skipped.

## 4. Build and run

From the project root:

```bash
mvn clean package
java -jar target/mail-forwarder-java21-1.0.0.jar
```

On the first run, a browser opens for OAuth authorization. After authorization, the app ignores existing messages, checks once immediately, then continues at the interval configured by `poll.interval.seconds`. If you restart the app, messages received while it was stopped are treated as old and skipped. Stop the app with `Ctrl+C`.

**Windows:** you can run `run.bat` after creating `config/app.properties` and adding `credentials.json`.

## 5. Check the results

- `FORWARD`: the email matched the filter. The log prints `forwarding complete` if sending succeeds.
- `REVIEW`: the email needs manual review. It is not sent and is marked as processed in SQLite.
- `IGNORE`: the email did not match the subject filter.
- `data/mail-forwarder.db`: the `processed` table stores `message_id`, `classification`, and `processed_at`. Keep this file if you want to prevent duplicate processing.

## 6. Adjust the filter

Edit `src/main/java/classifier/Classifier.java`:

- `SUBJECT_HINT`: keyword pattern for the subject.
- `BODY_HINT`: keyword pattern for the message body.

Both patterns must match for an email to be forwarded.

## 7. Security and troubleshooting

- Do not share `credentials.json`, the `tokens/` directory, `config/app.properties`, or the SQLite database if it contains private information.
- To revoke access, go to Google Account → Security → Third-party apps/connections and remove the app.
- `access_denied`: if the OAuth app is in Testing mode, make sure the Gmail account is listed as a Test user.
- `Gmail API has not been used` / `accessNotConfigured`: make sure Gmail API is enabled in the correct project.
- `FileNotFoundException credentials.json`: check the file name and location.
- To switch Gmail accounts, stop the app, remove `tokens/`, then run it again and sign in with the new account. SQLite keeps the previous account's processing history; back up and remove `data/mail-forwarder.db` if you want a clean history for the new account.

## Project structure

```text
mail-forwarder-java21/
├── pom.xml
├── credentials.json              # downloaded from Google Cloud; not included in the ZIP
├── config/app.properties          # created from the example file
├── src/main/java/
│   ├── Main.java
│   ├── config/AppConfig.java
│   ├── gmail/GmailService.java
│   ├── classifier/Classifier.java
│   ├── db/Database.java
│   └── model/
└── src/main/resources/app.properties.example
```
