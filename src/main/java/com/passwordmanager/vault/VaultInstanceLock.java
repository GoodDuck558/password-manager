package com.passwordmanager.vault;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

public final class VaultInstanceLock implements AutoCloseable {
    private static VaultInstanceLock active;
    private final FileChannel channel;
    private final FileLock lock;

    private VaultInstanceLock(FileChannel channel, FileLock lock) {
        this.channel = channel;
        this.lock = lock;
    }

    public static synchronized VaultInstanceLock acquire(Path vaultPath) throws IOException {
        if (active != null) throw new AlreadyRunningException();
        if (!vaultPath.isAbsolute() || vaultPath.getParent() == null) {
            throw new IllegalArgumentException("Vault path must be an absolute file path.");
        }
        Path directory = vaultPath.getParent();
        Files.createDirectories(directory);
        Path lockPath = directory.resolve(vaultPath.getFileName() + ".lock");

        if (!Files.notExists(lockPath, LinkOption.NOFOLLOW_LINKS)
                && !Files.isRegularFile(lockPath, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Vault lock path is inaccessible or not a regular file.");
        }

        Set<OpenOption> options = Set.of(StandardOpenOption.CREATE,
                StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
        FileChannel channel;
        if (Files.getFileStore(directory).supportsFileAttributeView(PosixFileAttributeView.class)) {
            channel = FileChannel.open(lockPath, options,
                    PosixFilePermissions.asFileAttribute(
                            PosixFilePermissions.fromString("rw-------")));
        } else {
            channel = FileChannel.open(lockPath, options);
        }

        try {
            FileLock lock;
            try {
                lock = channel.tryLock();
            } catch (OverlappingFileLockException e) {
                throw new AlreadyRunningException();
            }
            if (lock == null) throw new AlreadyRunningException();
            active = new VaultInstanceLock(channel, lock);
            return active;
        } catch (IOException | RuntimeException | Error e) {
            try {
                channel.close();
            } catch (IOException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }
    }

    @Override public void close() throws IOException {
        synchronized (VaultInstanceLock.class) {
            if (active != this) return;
            try {
                if (lock.isValid()) lock.release();
            } finally {
                channel.close();
            }
            active = null;
        }
    }

    public static final class AlreadyRunningException extends IOException {
        public AlreadyRunningException() {
            super("Another Password Manager instance is using this vault. Close it first.");
        }
    }
}
