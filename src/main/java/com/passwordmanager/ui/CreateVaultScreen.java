package com.passwordmanager.ui;

import com.passwordmanager.util.MasterPasswordPolicy;
import com.passwordmanager.util.PasswordStrengthEvaluator;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;

public class CreateVaultScreen {
    private final JPanel panel = new JPanel(new GridBagLayout());

    public CreateVaultScreen(Path vaultPath, Runnable onSuccess) {
        Objects.requireNonNull(onSuccess);
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Create Your Vault");
        JPasswordField password = new JPasswordField(32);
        JPasswordField confirm = new JPasswordField(32);
        JTextArea warning = new JTextArea(
                "Your master password cannot be recovered or reset. "
                        + "If you forget it, you will permanently lose access to your encrypted vault.\n\n"
                        + "Vault destination:\n" + vaultPath, 7, 40);
        warning.setEditable(false);
        warning.setLineWrap(true);
        warning.setWrapStyleWord(true);
        JCheckBox accepted = new JCheckBox("I understand the warning and confirm the location.");
        JButton create = new JButton("Create Vault");
        create.setEnabled(false);
        JLabel status = new JLabel(" ");
        JLabel strength = new JLabel("Strength estimate: ");
        password.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void update() {
                char[] value = password.getPassword();
                try {
                    strength.setText("Estimate only: " + PasswordStrengthEvaluator.labelForScore(
                            PasswordStrengthEvaluator.evaluate(value)));
                } finally {
                    Arrays.fill(value, '\0');
                }
            }
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
        });
        accepted.addActionListener(e -> create.setEnabled(accepted.isSelected()));
        create.addActionListener(e -> {
            if (!accepted.isSelected()) return;
            char[] first = password.getPassword();
            char[] second = confirm.getPassword();
            boolean handedOff = false;
            try {
                if (!Arrays.equals(first, second)) {
                    status.setText("Passwords must match.");
                    return;
                }
                try {
                    MasterPasswordPolicy.validate(first);
                } catch (IllegalArgumentException e1) {
                    status.setText(e1.getMessage());
                    return;
                }
                password.setText("");
                confirm.setText("");
                create.setEnabled(false);
                accepted.setEnabled(false);
                password.setEnabled(false);
                confirm.setEnabled(false);
                status.setText("Creating vault...");
                VaultAccessTask.start(vaultPath, first, true, onSuccess, message -> {
                    status.setText(message);
                    accepted.setEnabled(true);
                    password.setEnabled(true);
                    confirm.setEnabled(true);
                    create.setEnabled(accepted.isSelected());
                });
                handedOff = true;
            } finally {
                Arrays.fill(second, '\0');
                if (!handedOff) Arrays.fill(first, '\0');
            }
        });
        content.add(title);
        content.add(new JLabel("Master password"));
        content.add(password);
        content.add(new JLabel("At least 20 characters; prefer randomly chosen words."));
        content.add(strength);
        content.add(new JLabel("Confirm master password"));
        content.add(confirm);
        content.add(Box.createVerticalStrut(12));
        content.add(new JScrollPane(warning));
        content.add(accepted);
        content.add(create);
        content.add(status);
        panel.add(content);
    }

    public JPanel getPanel() { return panel; }
}
