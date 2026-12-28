package com.fatura.storage;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.Callable;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe, crash-resilient storage engine guarded by a fair ReentrantReadWriteLock.
 * Uses FileOutputStream + FileDescriptor.sync() + ATOMIC_MOVE tmp replacement to prevent
 * partial writes or cloud-sync corruption.
 */
public final class StorageEngine {
    private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock(true);

    public ReentrantReadWriteLock getLock() {
        return rwLock;
    }

    public void runUnderReadLock(Runnable task) {
        rwLock.readLock().lock();
        try {
            task.run();
        } finally {
            rwLock.readLock().unlock();
        }
    }

    public <T> T readLocked(Callable<T> task) throws IOException {
        rwLock.readLock().lock();
        try {
            return task.call();
        } catch (IOException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException(ex.getMessage(), ex);
        } finally {
            rwLock.readLock().unlock();
        }
    }

    public void runUnderWriteLock(Runnable task) {
        rwLock.writeLock().lock();
        try {
            task.run();
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    public <T> T writeLocked(Callable<T> task) throws IOException {
        rwLock.writeLock().lock();
        try {
            return task.call();
        } catch (IOException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException(ex.getMessage(), ex);
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    public byte[] readAtomicBytes(File targetFile) throws IOException {
        return readLocked(() -> {
            if (targetFile == null || !targetFile.exists()) {
                return new byte[0];
            }
            return Files.readAllBytes(targetFile.toPath());
        });
    }

    public void writeAtomicUtf8WithBom(File targetFile, String content) throws IOException {
        byte[] bom = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] body = (content != null ? content : "").getBytes(StandardCharsets.UTF_8);
        byte[] combined = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, combined, 0, bom.length);
        System.arraycopy(body, 0, combined, bom.length, body.length);
        writeAtomicBytes(targetFile, combined);
    }

    public void writeAtomicUtf8(File targetFile, String content) throws IOException {
        byte[] body = (content != null ? content : "").getBytes(StandardCharsets.UTF_8);
        writeAtomicBytes(targetFile, body);
    }

    public void writeAtomicBytes(File targetFile, byte[] data) throws IOException {
        if (targetFile == null) return;
        writeLocked(() -> {
            File abs = targetFile.getAbsoluteFile();
            File parent = abs.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            File tempFile = new File(parent, abs.getName() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                fos.write(data != null ? data : new byte[0]);
                fos.flush();
                fos.getFD().sync();
            }

            Path src = tempFile.toPath();
            Path dest = abs.toPath();
            try {
                Files.move(src, dest, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(src, dest, StandardCopyOption.REPLACE_EXISTING);
            }
            return null;
        });
    }
}
