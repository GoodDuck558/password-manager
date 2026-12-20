package com.passwordmanager.vault;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.passwordmanager.crypto.CryptoManager;
import com.passwordmanager.util.MasterPasswordPolicy;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class VaultManager {
    private static final System.Logger LOG =
            System.getLogger(VaultManager.class.getName());
    private final Path vaultPath;
    private final ObjectMapper mapper = new ObjectMapper();
    private List<PasswordEntry> entries = new ArrayList<>();

    public VaultManager(Path vaultPath) {
        this.vaultPath = Objects.requireNonNull(vaultPath);
        if (!vaultPath.isAbsolute() || vaultPath.getParent() == null) {
            throw new IllegalArgumentException("Vault path must be an absolute file path.");
        }
    }

    public void createVault(char[] password) throws IOException {
        MasterPasswordPolicy.validate(password);
        if (!Files.notExists(vaultPath, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Vault already exists or cannot be inspected.");
        }
        byte[] encrypted = encryptEntries(List.of(), password);
        Files.createDirectories(vaultPath.getParent());
        publishEncrypted(encrypted, true);
        entries = new ArrayList<>();
    }

    public void unlockVault(char[] password) throws IOException {
        requireExistingVault();
        // NOFOLLOW_LINKS also applies to the open operation, not just the check.
        byte[] encrypted;
        try (var input = Files.newInputStream(vaultPath, LinkOption.NOFOLLOW_LINKS)) {
            encrypted = input.readAllBytes();
        }
        byte[] plaintext = CryptoManager.decrypt(encrypted, password);
        try {
            List<PasswordEntry> loaded = mapper.readValue(plaintext,
                    new TypeReference<List<PasswordEntry>>() {});
            if (loaded == null || loaded.stream().anyMatch(e -> e == null
                    || e.getSite() == null || e.getUsername() == null || e.getPassword() == null)) {
                throw new IOException("Invalid vault entries.");
            }
            entries = new ArrayList<>(loaded);
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    public List<PasswordEntry> getEntries() {
        return new ArrayList<>(entries);
    }

    public void addEntryAndSave(PasswordEntry entry, char[] password) throws IOException {
        List<PasswordEntry> next = new ArrayList<>(entries);
        next.add(Objects.requireNonNull(entry));
        saveReplacement(next, password);
        entries = next;
    }

    public void removeEntryAndSave(PasswordEntry selected, char[] password) throws IOException {
        List<PasswordEntry> next = new ArrayList<>(entries);
        // PasswordEntry currently uses object identity (no equals override).
        // Remove exactly the selected instance, not all matching site/user pairs.
        int index = -1;
        for (int i = 0; i < next.size(); i++) {
            if (next.get(i) == selected) { index = i; break; }
        }
        if (index < 0) throw new IOException("Selected entry no longer exists.");
        next.remove(index);
        saveReplacement(next, password);
        entries = next;
    }

    private void requireExistingVault() throws IOException {
        if (!Files.isRegularFile(vaultPath, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Vault is missing, inaccessible, or not a regular file.");
        }
    }

    private byte[] encryptEntries(List<PasswordEntry> data, char[] password) throws IOException {
        byte[] plaintext = mapper.writeValueAsBytes(data);
        try {
            return CryptoManager.encrypt(plaintext, password);
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    private void saveReplacement(List<PasswordEntry> next, char[] password) throws IOException {
        requireExistingVault();
        byte[] encrypted = encryptEntries(next, password);
        publishEncrypted(encrypted, false);
    }

    private Path createPrivateTempFile() throws IOException {
        Path directory = vaultPath.getParent();
        if (Files.getFileStore(directory)
                .supportsFileAttributeView(PosixFileAttributeView.class)) {
            return Files.createTempFile(directory, ".vault-", ".tmp",
                    PosixFilePermissions.asFileAttribute(
                            PosixFilePermissions.fromString("rw-------")));
        }
        // Non-POSIX providers (including Windows) use inherited/default ACLs.
        return Files.createTempFile(directory, ".vault-", ".tmp");
    }

    private void publishEncrypted(byte[] encrypted, boolean creating)
            throws IOException {
        Path temp = createPrivateTempFile();
        try {
            try (FileChannel channel = FileChannel.open(temp,
                    StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING,
                    LinkOption.NOFOLLOW_LINKS)) {
                ByteBuffer buffer = ByteBuffer.wrap(encrypted);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }

            if (creating) {
                // Publish a complete file without replacing any existing name.
                // Hard-link support is required; do not fall back to an unsafe move.
                try {
                    Files.createLink(vaultPath, temp);
                } catch (UnsupportedOperationException e) {
                    throw new IOException("Vault creation requires hard-link support.", e);
                }
            } else {
                requireExistingVault();
                // Fail on providers that cannot atomically replace the existing vault.
                Files.move(temp, vaultPath, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            // Cleanup must not mask an earlier failure or report a committed
            // publication as failed. An orphan contains only encrypted bytes.
            try {
                Files.deleteIfExists(temp);
            } catch (IOException | SecurityException e) {
                LOG.log(System.Logger.Level.WARNING,
                        "Could not remove a vault temporary file.");
            }
        }

        // The publication has committed. A failed directory sync is a durability
        // warning, not a failed mutation: callers must still update their memory state.
        forceDirectoryBestEffort();
    }

    private void forceDirectoryBestEffort() {
        try (FileChannel directory = FileChannel.open(vaultPath.getParent(),
                StandardOpenOption.READ)) {
            directory.force(true);
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            LOG.log(System.Logger.Level.WARNING,
                    "Vault published; directory synchronization could not be confirmed.");
        }
    }
}
