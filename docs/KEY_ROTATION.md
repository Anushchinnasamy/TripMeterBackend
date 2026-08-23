# Encryption key rotation

`TRIPMETER_ENCRYPTION_KEY` (AES-256, base64, 32 bytes) encrypts six columns
at rest via `common.crypto.EncryptedStringConverter`:

- `rider_profile.recovery_phone`
- `rider_profile.licence_number`
- `emergency_contact.phone`
- `vehicle.registration_no`
- `loan.account_number`
- `rider_document.storage_key`

**Rotating this env var alone, without re-encrypting existing rows first,
permanently strands every one of those columns.** The app only ever holds
one key at a time - the moment `TRIPMETER_ENCRYPTION_KEY` changes, every row
still encrypted under the old key fails to decrypt (`AEADBadTagException`,
surfaced as a `500`), and there is no way to recover the old key from the
new one. This isn't a hypothetical: it's exactly what's demonstrated (and
guarded against) below.

## The tool

`common.crypto.tools.RotateEncryptionKeyTool` does the actual re-encryption
pass. It's a plain class with a `main()` method - not a Spring bean, not
wired into the app's startup path, any endpoint, or any job. It connects to
the database directly over JDBC (not through Hibernate/JPA - the live
`EncryptedStringConverter` only ever holds one key, and this needs two, old
and new, at once) and, per table:

1. Reads every non-null row of the encrypted column.
2. Decrypts each value with `ROTATE_OLD_KEY`.
3. Re-encrypts the plaintext with `ROTATE_NEW_KEY`.
4. Writes the new ciphertext back, one transaction per table (all-or-nothing
   per table - a mid-table failure rolls back that table's changes).

**Defaults to dry-run.** Without `ROTATE_DRY_RUN=false` set explicitly, it
reads and verifies every row (decrypts under the old key, re-encrypts under
the new one, confirming both keys are valid and every value is readable)
but writes nothing and rolls back at the end, reporting exactly what it
would have changed.

## Running it

```bash
# 1. Build a classpath once (or reuse target/classes + your usual dependency jars)
mvn -q dependency:build-classpath -Dmdep.outputFile=/tmp/cp.txt
mvn -q -DskipTests compile

# 2. Generate the new key
NEW_KEY=$(openssl rand -base64 32)

# 3. Dry run first - always. Confirms both keys are valid and every row
#    in every encrypted column round-trips cleanly before anything is written.
ROTATE_OLD_KEY="<current TRIPMETER_ENCRYPTION_KEY>" \
ROTATE_NEW_KEY="$NEW_KEY" \
ROTATE_JDBC_URL="jdbc:postgresql://<host>/<db>" \
ROTATE_JDBC_USER="<user>" \
ROTATE_JDBC_PASSWORD="<password>" \
java -cp "target/classes:$(cat /tmp/cp.txt)" com.tripmeter.common.crypto.tools.RotateEncryptionKeyTool

# 4. Take a database snapshot/backup. Then run for real:
ROTATE_OLD_KEY="<current TRIPMETER_ENCRYPTION_KEY>" \
ROTATE_NEW_KEY="$NEW_KEY" \
ROTATE_DRY_RUN=false \
ROTATE_JDBC_URL="jdbc:postgresql://<host>/<db>" \
ROTATE_JDBC_USER="<user>" \
ROTATE_JDBC_PASSWORD="<password>" \
java -cp "target/classes:$(cat /tmp/cp.txt)" com.tripmeter.common.crypto.tools.RotateEncryptionKeyTool

# 5. Only after step 4 succeeds: update TRIPMETER_ENCRYPTION_KEY to $NEW_KEY
#    everywhere the app reads it from (Render env var, local .env, etc.) and
#    restart/redeploy the app.
```

## Maintenance window

The app must not be writing to any of the six encrypted columns while the
tool runs - a row saved by the live app (under the *old* key, since it
hasn't been redeployed with the new one yet) after the tool has already
read that table would get silently skipped this pass. On Render, that means
either a brief scheduled-downtime window or, for a more careful rotation,
scaling to zero / pausing traffic before step 4 and resuming only after
step 5's redeploy has picked up the new key. This project's scale (a
free-tier single instance) makes a short full-downtime window the simplest
correct option - there's no second instance to keep serving old-key data
mid-rotation regardless.

## If something goes wrong

- **Dry run fails to decrypt a row under `ROTATE_OLD_KEY`:** that's not the
  right old key, or the row is already encrypted under something else (see
  below) - stop, don't proceed to a live run.
- **Live run fails partway through a table:** that table's transaction
  rolls back automatically (per-table, not per-database), so a partial
  failure never leaves that table half-old-key/half-new-key. Tables
  processed *before* the failure are already committed, though - re-running
  the tool is safe and idempotent as long as you re-run it with the
  **same** `ROTATE_OLD_KEY`/`ROTATE_NEW_KEY` pair (rows already rotated to
  the new key will simply decrypt correctly and get rotated again to the
  same new key, a no-op).
- **Discovered after the fact that some rows were encrypted under a
  *different* key than expected** (e.g. a local sandbox reused across
  unrelated test runs, or a `TRIPMETER_ENCRYPTION_KEY` change that happened
  without a proper rotation before this tool existed): the dry run will
  fail on the first such row with `AEADBadTagException`. There's no
  automatic recovery from this - it means the table already contains a mix
  of keys, and whoever runs the rotation needs to know (or reconstruct)
  which rows are under which key before proceeding, table by table if
  necessary.

## Verified, not just written

Unlike most of this project's "prepared but not yet run against live infra"
items, this one has actually been exercised end-to-end against a real
Postgres database (this project's own local sandbox, not Testcontainers -
see `PROGRESS.md`'s note on why Testcontainers hasn't been runnable in that
environment): a real rider profile and vehicle were created with an old
key, `RotateEncryptionKeyTool` was run in dry-run then live mode, and the
app was rebooted with the new key to confirm every field decrypted
correctly - and, as a negative check, rebooted with the *old* key
afterward to confirm it now fails exactly as this document warns it would.
That run caught one real bug before it could ship: the tool originally
assumed every encrypted table's primary key column is `id`, which is true
for five of the six but not `rider_profile` (`rider_id` - it *is* the
rider, one row per rider, not its own generated id).
