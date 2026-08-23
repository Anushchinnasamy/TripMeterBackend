package com.tripmeter.common.crypto.tools;

import com.tripmeter.common.crypto.AesGcmCipher;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;

/**
 * Re-encrypts every {@code EncryptedStringConverter}-backed column from
 * {@code ROTATE_OLD_KEY} to {@code ROTATE_NEW_KEY} - the actual re-encryption
 * pass {@code docs/KEY_ROTATION.md} calls for, since rotating
 * {@code TRIPMETER_ENCRYPTION_KEY} without one permanently strands every row
 * already encrypted under the old key.
 *
 * <p><b>Deliberately not a Spring bean, not on the app's startup path, not
 * wired into any endpoint or job.</b> Run by hand, once, during a maintenance
 * window: {@code mvn -q dependency:build-classpath -Dmdep.outputFile=/tmp/cp.txt}
 * then {@code java -cp target/classes:$(cat /tmp/cp.txt)
 * com.tripmeter.common.crypto.tools.RotateEncryptionKeyTool}. See
 * {@code docs/KEY_ROTATION.md} for the full runbook, including why this
 * needs its own direct JDBC connection rather than going through the app's
 * normal Hibernate/JPA path (the live {@code EncryptedStringConverter} only
 * ever holds one key at a time - this tool needs two, at once, to move
 * between them).
 *
 * <p><b>Defaults to dry-run.</b> Reads every row and verifies it decrypts
 * cleanly under the old key and re-encrypts cleanly under the new one,
 * reporting counts, but writes nothing unless {@code ROTATE_DRY_RUN=false}
 * is set explicitly. Never exercised against a real database from this
 * environment - reviewed code, not a proven-safe one; run the dry-run first
 * regardless, and take a database snapshot/backup before the real pass.
 */
public final class RotateEncryptionKeyTool {

    private record EncryptedColumn(String table, String idColumn, String column) {
    }

    // rider_profile's primary key is rider_id (it IS the rider, one row per
    // rider, not its own generated id) - every other encrypted table here
    // extends BaseEntity and uses the usual "id".
    private static final List<EncryptedColumn> ENCRYPTED_COLUMNS = List.of(
            new EncryptedColumn("rider_profile", "rider_id", "recovery_phone"),
            new EncryptedColumn("rider_profile", "rider_id", "licence_number"),
            new EncryptedColumn("emergency_contact", "id", "phone"),
            new EncryptedColumn("vehicle", "id", "registration_no"),
            new EncryptedColumn("loan", "id", "account_number"),
            new EncryptedColumn("rider_document", "id", "storage_key"));

    private RotateEncryptionKeyTool() {
    }

    public static void main(String[] args) throws SQLException {
        String oldKeyBase64 = requireEnv("ROTATE_OLD_KEY");
        String newKeyBase64 = requireEnv("ROTATE_NEW_KEY");
        String jdbcUrl = requireEnv("ROTATE_JDBC_URL");
        String jdbcUser = requireEnv("ROTATE_JDBC_USER");
        String jdbcPassword = requireEnv("ROTATE_JDBC_PASSWORD");
        boolean dryRun = !"false".equalsIgnoreCase(System.getenv("ROTATE_DRY_RUN"));

        SecretKeySpec oldKey = AesGcmCipher.keyFromBase64(oldKeyBase64);
        SecretKeySpec newKey = AesGcmCipher.keyFromBase64(newKeyBase64);
        if (oldKeyBase64.equals(newKeyBase64)) {
            throw new IllegalStateException("ROTATE_OLD_KEY and ROTATE_NEW_KEY are identical - nothing to rotate");
        }

        System.out.printf("Rotation starting - mode: %s%n", dryRun ? "DRY RUN (no writes)" : "LIVE (will write)");
        try (Connection connection = DriverManager.getConnection(jdbcUrl, jdbcUser, jdbcPassword)) {
            connection.setAutoCommit(false);
            int totalRotated = 0;
            for (EncryptedColumn column : ENCRYPTED_COLUMNS) {
                totalRotated += rotateColumn(connection, column, oldKey, newKey, dryRun);
            }
            if (dryRun) {
                connection.rollback();
                System.out.printf("Dry run complete - %d rows would be re-encrypted. No changes written.%n", totalRotated);
            } else {
                connection.commit();
                System.out.printf("Rotation complete - %d rows re-encrypted and committed.%n", totalRotated);
            }
        }
    }

    private static int rotateColumn(
            Connection connection, EncryptedColumn column, SecretKeySpec oldKey, SecretKeySpec newKey, boolean dryRun)
            throws SQLException {
        int rotated = 0;
        String selectSql = "SELECT " + column.idColumn() + ", " + column.column() + " FROM " + column.table()
                + " WHERE " + column.column() + " IS NOT NULL";
        String updateSql = "UPDATE " + column.table() + " SET " + column.column()
                + " = ? WHERE " + column.idColumn() + " = ?";

        try (PreparedStatement select = connection.prepareStatement(selectSql);
                ResultSet rows = select.executeQuery();
                PreparedStatement update = connection.prepareStatement(updateSql)) {
            while (rows.next()) {
                UUID id = (UUID) rows.getObject(column.idColumn());
                String oldEncrypted = rows.getString(column.column());

                String plaintext = AesGcmCipher.decrypt(oldKey, oldEncrypted);
                String newEncrypted = AesGcmCipher.encrypt(newKey, plaintext);

                if (!dryRun) {
                    update.setString(1, newEncrypted);
                    update.setObject(2, id);
                    update.addBatch();
                }
                rotated++;
            }
            if (!dryRun) {
                update.executeBatch();
            }
        }
        System.out.printf("  %s.%s: %d row(s)%n", column.table(), column.column(), rotated);
        return rotated;
    }

    private static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required");
        }
        return value;
    }
}
