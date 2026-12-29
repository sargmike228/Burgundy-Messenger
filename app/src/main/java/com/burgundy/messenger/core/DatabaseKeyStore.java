package com.burgundy.messenger.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Keeps the TDLib database key encrypted by an Android Keystore AES key. */
public final class DatabaseKeyStore {
    private static final String ALIAS = "burgundy.tdlib.database-key";
    private static final String PREFS = "burgundy_secure_state";
    private static final String VALUE = "wrapped_tdlib_key";
    private DatabaseKeyStore() {}

    public static synchronized String getOrCreate(Context context) throws Exception {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        SecretKey key;
        if (keyStore.containsAlias(ALIAS)) {
            key = (SecretKey) keyStore.getKey(ALIAS, null);
        } else {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build());
            key = generator.generateKey();
        }

        String wrapped = prefs.getString(VALUE, null);
        byte[] raw;
        if (wrapped == null) {
            raw = new byte[32];
            new SecureRandom().nextBytes(raw);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] encrypted = cipher.doFinal(raw);
            byte[] iv = cipher.getIV();
            String stored = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
                    Base64.encodeToString(encrypted, Base64.NO_WRAP);
            if (!prefs.edit().putString(VALUE, stored).commit()) {
                throw new IllegalStateException("Unable to persist database key");
            }
        } else {
            String[] parts = wrapped.split(":", 2);
            if (parts.length != 2) throw new IllegalStateException("Stored database key is damaged");
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] encrypted = Base64.decode(parts[1], Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            raw = cipher.doFinal(encrypted);
        }
        return Base64.encodeToString(raw, Base64.NO_WRAP);
    }
}
