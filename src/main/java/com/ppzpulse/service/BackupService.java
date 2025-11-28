package com.ppzpulse.service;

import com.ppzpulse.db.Database;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Creates a daily ZIP of ~/PPZ_App_Data safely (temp + atomic replace). */
public class BackupService {

    private static final Path DATA_DIR = Paths.get(System.getProperty("user.home"), "PPZ_App_Data");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ISO_DATE;

    /** Call on app exit if enabled. Returns path to the ZIP or null if skipped. */
    public Path backupDailyTo(Path backupDir) {
        if (backupDir == null) return null;
        try { Files.createDirectories(backupDir); } catch (IOException ignore) {}

        // Ensure SQLite state is checkpointed so db + wal are consistent in ZIP
        checkpointWal();

        String fileName = "PPZ_Backup_" + LocalDate.now().format(DAY) + ".zip";
        Path target = backupDir.resolve(fileName);
        Path temp   = backupDir.resolve(fileName + ".tmp");

        try {
            // Write to temp first
            try (OutputStream fos = Files.newOutputStream(temp, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                 BufferedOutputStream bos = new BufferedOutputStream(fos);
                 ZipOutputStream zos = new ZipOutputStream(bos)) {
                zipDirectory(DATA_DIR, zos);
            }

            // Atomic replace if possible; otherwise REPLACE_EXISTING
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }

            return target;
        } catch (IOException e) {
            // Cleanup temp if something blew up
            try { Files.deleteIfExists(temp); } catch (IOException ignore) {}
            throw new RuntimeException("Backup failed: " + e.getMessage(), e);
        }
    }

    private void zipDirectory(Path root, ZipOutputStream zos) throws IOException {
        if (!Files.exists(root)) return;
        final int prefixLen = root.toAbsolutePath().toString().length() + 1;

        Files.walk(root)
            .filter(p -> !Files.isDirectory(p))
            .forEach(p -> {
                // Entry path relative to root
                String entryName = p.toAbsolutePath().toString().substring(prefixLen).replace(File.separatorChar, '/');
                ZipEntry entry = new ZipEntry(entryName);
                try (InputStream in = Files.newInputStream(p)) {
                    zos.putNextEntry(entry);
                    in.transferTo(zos);
                    zos.closeEntry();
                } catch (IOException ex) {
                    throw new UncheckedIOException(ex);
                }
            });
    }

    private void checkpointWal() {
        try (var c = Database.getInstance().getConnection();
             var s = c.createStatement()) {
            // Recommend FULL checkpoint so -wal is flushed into db file
            s.execute("PRAGMA wal_checkpoint(FULL)");
            // Optional: helps SQLite tidy indexes
            s.execute("PRAGMA optimize");
        } catch (Exception ignore) {
            // Non-fatal: we still attempt backup
        }
    }
}