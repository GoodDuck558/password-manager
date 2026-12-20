


package com.passwordmanager.ui;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.util.Objects;

public class UnlockVaultScreen {
    private final JPanel panel = new JPanel(new GridBagLayout());

    public UnlockVaultScreen(Path vaultPath, Runnable onSuccess) {
        Objects.requireNonNull(onSuccess);
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Unlock Vault");
        JPasswordField password = new JPasswordField(32);
        JButton unlock = new JButton("Unlock");
        JLabel status = new JLabel(" ");
        unlock.addActionListener(e -> {
            char[] value = password.getPassword();
            if (value.length == 0) {
                status.setText("Enter your master password.");
                return;
            }
            password.setText("");
            unlock.setEnabled(false);
            password.setEnabled(false);
            status.setText("Unlocking vault...");
            VaultAccessTask.start(vaultPath, value, false, onSuccess, message -> {
                status.setText(message);
                password.setEnabled(true);
                unlock.setEnabled(true);
            });
        });
        password.addActionListener(e -> unlock.doClick());
        content.add(title);
        content.add(new JLabel("Master password"));
        content.add(password);
        content.add(unlock);
        content.add(status);
        panel.add(content);
    }

    public JPanel getPanel() { return panel; }
}

