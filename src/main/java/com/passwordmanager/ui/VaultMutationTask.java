package com.passwordmanager.ui;

import com.passwordmanager.vault.VaultManager;
import javax.swing.*;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

final class VaultMutationTask {
    private VaultMutationTask() {}
    // All accesses occur on the EDT.
    private static boolean running;

    static boolean isRunning() {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Vault task state must be accessed on the EDT.");
        }
        return running;
    }

    @FunctionalInterface
    interface Operation {
        void run(VaultManager vault, char[] password) throws Exception;
    }

    static void start(Operation operation, Runnable onSuccess, Consumer<String> onFailure) {
        if (isRunning()) {
            onFailure.accept("Another vault save is already running.");
            return;
        }
        VaultManager vault = AppState.vault;
        char[] sessionPassword = AppState.masterPassword;
        if (vault == null || sessionPassword == null) {
            onFailure.accept("Vault is locked. Unlock it before making changes.");
            return;
        }
        char[] password = sessionPassword.clone();
        running = true;
        try {
            new SwingWorker<Void, Void>() {
                @Override protected Void doInBackground() throws Exception {
                    try {
                        operation.run(vault, password);
                        return null;
                    } finally {
                        Arrays.fill(password, '\0');
                    }
                }
                @Override protected void done() {
                    running = false;
                    // Do not update a stale screen or navigate after a lock.
                    boolean sameSession = AppState.vault == vault
                            && AppState.masterPassword == sessionPassword;
                    try {
                        get();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        if (sameSession) onFailure.accept("Vault save interrupted.");
                        return;
                    } catch (ExecutionException e) {
                        if (sameSession) onFailure.accept("Failed to save vault. Check storage and permissions.");
                        return;
                    }
                    if (sameSession) onSuccess.run();
                }
            }.execute();
        } catch (RuntimeException e) {
            running = false;
            Arrays.fill(password, '\0');
            onFailure.accept("Could not start vault save.");
        }
    }
}
