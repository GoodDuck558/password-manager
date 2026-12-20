
package com.passwordmanager.ui;

import com.passwordmanager.vault.VaultManager;
import java.util.Arrays;

public final class AppState {
    private AppState() {}
    static VaultManager vault;
    static char[] masterPassword;

    static void clear() {
        if (masterPassword != null) Arrays.fill(masterPassword, '\0');
        masterPassword = null;
        vault = null;
    }
}

