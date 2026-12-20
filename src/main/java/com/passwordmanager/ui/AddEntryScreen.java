package com.passwordmanager.ui;

import com.passwordmanager.util.PasswordStrengthEvaluator;
import com.passwordmanager.vault.PasswordEntry;
import com.passwordmanager.util.PasswordGenerator;


import javax.swing.*;
import java.awt.*;
import java.util.Arrays;

public class AddEntryScreen {

    private final JPanel panel = new JPanel();
    private boolean generatedPassword = false;

    public AddEntryScreen(Runnable onDone) {

        panel.setLayout(new GridLayout(10, 1));

        JTextField site = new JTextField();
        site.setBorder(BorderFactory.createTitledBorder("Website"));

        JTextField username = new JTextField();
        username.setBorder(BorderFactory.createTitledBorder("Username"));

        JPasswordField password = new JPasswordField();
        password.setBorder(BorderFactory.createTitledBorder("Password"));

        char defaultEcho = password.getEchoChar();

        boolean[] passwordVisible = {false};

        JButton toggleVisibility = new JButton("Show Password");

        toggleVisibility.addActionListener(e -> {

            if (passwordVisible[0]) {
                password.setEchoChar(defaultEcho);
                toggleVisibility.setText("Show Password");
            } else {
                password.setEchoChar((char) 0);
                toggleVisibility.setText("Hide Password");
            }

            passwordVisible[0] = !passwordVisible[0];
        });
        JButton save = new JButton("Save");
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(e -> { password.setText(""); onDone.run(); });
        save.addActionListener(e -> {
            char[] value = password.getPassword();
            PasswordEntry entry;
            try {
                if (site.getText().trim().isEmpty() || username.getText().trim().isEmpty() || value.length == 0) {
                    JOptionPane.showMessageDialog(panel, "All fields are required.");
                    return;
                }
                if (!generatedPassword && PasswordStrengthEvaluator.evaluate(value) < 2) {
                    if (JOptionPane.showConfirmDialog(panel, "This password appears weak. Save anyway?",
                            "Weak Password", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
                }
                entry = new PasswordEntry(site.getText(), username.getText(), new String(value));
            } finally {
                Arrays.fill(value, '\0');
            }
            for (Component component : panel.getComponents()) component.setEnabled(false);
            VaultMutationTask.start((vault, master) -> vault.addEntryAndSave(entry, master),
                    () -> { password.setText(""); onDone.run(); },
                    message -> {
                        for (Component component : panel.getComponents()) component.setEnabled(true);
                        JOptionPane.showMessageDialog(panel, message);
                    });
        });
        JLabel lengthLabel = new JLabel("Password Length: 16", SwingConstants.CENTER);

        JSlider lengthSlider = new JSlider(12, 128, 16);
        lengthSlider.setMajorTickSpacing(16);
        lengthSlider.setMinorTickSpacing(4);
        lengthSlider.setPaintTicks(true);
        lengthSlider.setPaintLabels(true);
        JLabel strengthLabel = new JLabel("", SwingConstants.CENTER);

        lengthSlider.addChangeListener(e ->
                lengthLabel.setText("Password Length: " + lengthSlider.getValue())
        );
        JButton generateBtn = new JButton("Generate Password");
        generateBtn.addActionListener(e -> {
            String generated = PasswordGenerator.generatePassword(lengthSlider.getValue());
            password.setText(generated);
            generatedPassword = true;
            strengthLabel.setText("✓ Generated Password");

        });

        password.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void evaluate() {
                generatedPassword = false;
                char[] value = password.getPassword();
                try {
                    int score = PasswordStrengthEvaluator.evaluate(value);
                    strengthLabel.setText(PasswordStrengthEvaluator.labelForScore(score));
                } finally {
                    Arrays.fill(value, '\0');
                }
            }

            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { evaluate(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { evaluate(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { evaluate(); }
        });


        panel.add(site);
        panel.add(username);
        panel.add(password);
        panel.add(toggleVisibility);
        panel.add(strengthLabel);


        panel.add(lengthLabel);
        panel.add(lengthSlider);

        panel.add(generateBtn);
        panel.add(save);
        panel.add(cancel);

    }

    public JPanel getPanel() {
        return panel;
    }
}