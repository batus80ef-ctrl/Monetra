package com.fatura.storage;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Portable single-file (.monetra ZIP) backup & restore archive containing all CSVs,
 * config.properties, and dekontlar/ receipt attachments.
 */
public final class BackupArchiveManager {
    private static final String[] DATA_FILES = {
            "faturalar.csv",
            "butce_limitleri.csv",
            "gelirler.csv",
            "abonelikler.csv",
            "hesaplar.csv",
            "hedefler.csv",
            "hesap_hareketleri.csv",
            "borc_alacak.csv",
            "otomasyon_kurallari.csv",
            "config.properties"
    };

    private BackupArchiveManager() {}

    public static void exportArchive(CsvRepository repository, File destZip) throws IOException {
        if (repository == null || destZip == null) return;
        File base = repository.getBaseDir();
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(destZip))) {
            for (String rel : DATA_FILES) {
                File f = new File(base, rel);
                if (f.exists() && f.isFile()) {
                    addFileToZip(zos, f, rel);
                }
            }
            File receiptsDir = repository.getReceiptsDir();
            if (receiptsDir != null && receiptsDir.exists() && receiptsDir.isDirectory()) {
                File[] recs = receiptsDir.listFiles();
                if (recs != null) {
                    for (File rf : recs) {
                        if (rf.isFile()) {
                            addFileToZip(zos, rf, "dekontlar/" + rf.getName());
                        }
                    }
                }
            }
        }
    }

    private static void addFileToZip(ZipOutputStream zos, File file, String entryName) throws IOException {
        zos.putNextEntry(new ZipEntry(entryName));
        Files.copy(file.toPath(), zos);
        zos.closeEntry();
    }

    public static int importArchive(CsvRepository repository, File srcZip) throws IOException {
        if (repository == null || srcZip == null || !srcZip.exists()) {
            throw new FileNotFoundException("Yedek paketi bulunamadı.");
        }
        Path basePath = repository.getBaseDir().toPath().toAbsolutePath().normalize();
        int restoredFiles = 0;

        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(srcZip))) {
            ZipEntry entry;
            byte[] buf = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    zis.closeEntry();
                    continue;
                }
                Path outPath = basePath.resolve(entry.getName()).normalize();
                if (!outPath.startsWith(basePath)) {
                    throw new IOException("Geçersiz arşiv yolu: " + entry.getName());
                }
                File parent = outPath.toFile().getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();

                try (FileOutputStream fos = new FileOutputStream(outPath.toFile())) {
                    int len;
                    while ((len = zis.read(buf)) > 0) {
                        fos.write(buf, 0, len);
                    }
                }
                restoredFiles++;
                zis.closeEntry();
            }
        }
        repository.reloadAllData();
        return restoredFiles;
    }
}
