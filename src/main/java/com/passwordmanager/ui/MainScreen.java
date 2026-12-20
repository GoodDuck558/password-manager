package com.passwordmanager.ui;

import com.passwordmanager.util.ClipboardManager;
import com.passwordmanager.vault.PasswordEntry;
import javax.swing.*;
import java.awt.*;

public class MainScreen {
    private final JPanel panel = new JPanel(new BorderLayout());

    public MainScreen(Runnable onAdd, Runnable onLock) {
        JLabel title = new JLabel("Your Vault", SwingConstants.CENTER);
        DefaultListModel<PasswordEntry> model = new DefaultListModel<>();
        for (PasswordEntry entry : AppState.vault.getEntries()) model.addElement(entry);
        JList<PasswordEntry> list = new JList<>(model);
        JButton add = new JButton("Add Entry");
        JButton copy = new JButton("Copy Password");
        JButton delete = new JButton("Delete Entry");
        JButton lock = new JButton("Lock Vault");
        add.addActionListener(e -> onAdd.run());
        lock.addActionListener(e -> onLock.run());
        copy.addActionListener(e -> {
            PasswordEntry selected = list.getSelectedValue();
            if (selected != null) ClipboardManager.copyToClipboard(selected.getPassword());
        });
        delete.addActionListener(e -> {
            PasswordEntry selected = list.getSelectedValue();
            if (selected == null) {
                JOptionPane.showMessageDialog(panel, "No entry selected.");
                return;
            }
            if (JOptionPane.showConfirmDialog(panel, "Delete selected entry?", "Confirm Delete",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            add.setEnabled(false); copy.setEnabled(false); delete.setEnabled(false); lock.setEnabled(false);
            Runnable enable = () -> {
                add.setEnabled(true); copy.setEnabled(true); delete.setEnabled(true); lock.setEnabled(true);
            };
            VaultMutationTask.start((vault, password) -> vault.removeEntryAndSave(selected, password),
                    () -> { model.removeElement(selected); enable.run(); },
                    message -> { enable.run(); JOptionPane.showMessageDialog(panel, message); });
        });
        JPanel bottom = new JPanel();
        bottom.add(add); bottom.add(copy); bottom.add(delete); bottom.add(lock);
        panel.add(title, BorderLayout.NORTH);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);
    }

    public JPanel getPanel() { return panel; }
}
