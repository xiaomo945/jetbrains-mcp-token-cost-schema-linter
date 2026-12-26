package com.tryouraitools.mcptoken;

import com.intellij.credentialStore.CredentialAttributes;
import com.intellij.credentialStore.Credentials;
import com.intellij.ide.passwordSafe.PasswordSafe;

public final class McpFinopsKeyStore {

    private static final CredentialAttributes ATTR =
            new CredentialAttributes("com.tryouraitools.mcptoken.ProApiKey", "pro_api_key");

    private McpFinopsKeyStore() {}

    public static void saveKey(String key) {
        if (key == null || key.isBlank()) {
            PasswordSafe.getInstance().set(ATTR, null);
        } else {
            PasswordSafe.getInstance().set(ATTR, new Credentials("pro_api_key", key.trim()));
        }
    }

    public static String loadKey() {
        return PasswordSafe.getInstance().getPassword(ATTR);
    }
}
