package com.passwordmanager.ui;

import com.formdev.flatlaf.FlatLightLaf;
import com.passwordmanager.config.AppConfig;
import com.passwordmanager.vault.VaultInstanceLock;

import javax.swing.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

public class MainApp {
    private static VaultInstanceLock instanceLock;
    private final JFrame frame = new JFrame("Password Manager");
    private final Path vaultPath;

    private MainApp(Path vaultPath) {
        this.vaultPath = vaultPath;
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(800, 650);
        frame.setResizable(false);
        frame.setLocationRelativeTo(null);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { AppState.clear(); }
        });
    }

    public static void main(String[] args) {
        FlatLightLaf.setup();
        SwingUtilities.invokeLater(() -> {
            try {
                Path vaultPath = AppConfig.getVaultPath();
                instanceLock = VaultInstanceLock.acquire(vaultPath);
                MainApp app = new MainApp(vaultPath);
                app.showStartScreen();
                app.frame.setVisible(true);
            } catch (VaultInstanceLock.AlreadyRunningException e) {
                showStartupError(e.getMessage());
            } catch (IOException | UnsupportedOperationException e) {
                showStartupError("Could not acquire the vault lock. Check storage and permissions.");
            } catch (IllegalStateException | SecurityException e) {
                showStartupError("Invalid or inaccessible vault configuration.");
            }
        });
    }

    public void showStartScreen() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::showStartScreen);
            return;
        }
        AppState.clear();
        try {
            if (Files.isRegularFile(vaultPath, LinkOption.NOFOLLOW_LINKS)) {
                showScreen(new UnlockVaultScreen(vaultPath, this::showMainScreen).getPanel());
            } else if (Files.notExists(vaultPath, LinkOption.NOFOLLOW_LINKS)) {
                showScreen(new CreateVaultScreen(vaultPath, this::showMainScreen).getPanel());
            } else {
                showFatalError("Vault path is inaccessible or invalid.");
            }
        } catch (IllegalStateException | SecurityException e) {
            showFatalError("Invalid or inaccessible vault configuration.");
        }
    }

    private void showScreen(JPanel panel) {
        frame.setContentPane(panel);
        frame.revalidate();
        frame.repaint();
    }

    private void showMainScreen() {
        if (AppState.vault == null || AppState.masterPassword == null) {
            showStartScreen();
            return;
        }
        showScreen(new MainScreen(this::showAddEntryScreen, this::showStartScreen).getPanel());
    }

    private void showAddEntryScreen() {
        showScreen(new AddEntryScreen(this::showMainScreen).getPanel());
    }

    private static void showStartupError(String message) {
        JOptionPane.showMessageDialog(null, message, "Vault Error", JOptionPane.ERROR_MESSAGE);
        System.exit(1);
    }

    private void showFatalError(String message) {
        JOptionPane.showMessageDialog(frame, message, "Vault Error", JOptionPane.ERROR_MESSAGE);
        AppState.clear();
        frame.dispose();
        System.exit(1);
    }
}
