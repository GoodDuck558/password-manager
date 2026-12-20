package com.passwordmanager.ui;

import com.passwordmanager.vault.VaultManager;
import javax.swing.*;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

// Keeps expensive authentication and storage operations off the EDT.
final class VaultAccessTask {
    private VaultAccessTask() {}

    static void start(Path path, char[] password, boolean creating,
                      Runnable onSuccess, Consumer<String> onFailure) {
        // A previously authorized save may still be completing after a lock.
        if (VaultMutationTask.isRunning()) {
            Arrays.fill(password, '\0');
            onFailure.accept("A previous vault save is finishing. Try again shortly.");
            return;
        }
        // Takes ownership of the password array from the screen.
        new SwingWorker<VaultManager, Void>() {
            @Override protected VaultManager doInBackground() throws Exception {
                VaultManager vault = new VaultManager(path);
                if (creating) vault.createVault(password);
                else vault.unlockVault(password);
                return vault;
            }

            @Override protected void done() {
                boolean transferred = false;
                try {
                    VaultManager vault = get();
                    AppState.clear();
                    AppState.vault = vault;
                    AppState.masterPassword = password;
                    transferred = true;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    onFailure.accept("Vault operation interrupted.");
                } catch (ExecutionException e) {
                    onFailure.accept(creating
                            ? "Could not create vault. Check the destination and permissions."
                            : "Could not unlock vault. Check the password and vault file.");
                } finally {
                    if (!transferred) Arrays.fill(password, '\0');
                }
                if (transferred) onSuccess.run();
            }
        }.execute();
    }
}
