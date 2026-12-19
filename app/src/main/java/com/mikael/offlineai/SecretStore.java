package com.mikael.offlineai;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypts API keys and GitHub tokens with a key protected by Android Keystore. */
public final class SecretStore {
    private static final String KEY_ALIAS = "MikaelOfflineAiSecrets";
    private static final String PREFS = "encrypted_secrets";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private final SharedPreferences preferences;
    private final KeyStore keyStore;

    public SecretStore(Context context) throws Exception {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        ensureKey();
    }

    private void ensureKey() throws Exception {
        if (keyStore.containsAlias(KEY_ALIAS)) return;
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build();
        generator.init(spec);
        generator.generateKey();
        keyStore.load(null);
    }

    private SecretKey key() throws Exception {
        return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
    }

    public synchronized void put(String name, String value) throws Exception {
        if (value == null || value.isEmpty()) {
            remove(name);
            return;
        }
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] encrypted = cipher.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        byte[] iv = cipher.getIV();
        ByteBuffer buffer = ByteBuffer.allocate(4 + iv.length + encrypted.length);
        buffer.putInt(iv.length);
        buffer.put(iv);
        buffer.put(encrypted);
        preferences.edit().putString(name,
                Base64.encodeToString(buffer.array(), Base64.NO_WRAP)).apply();
    }

    public synchronized String get(String name) {
        String stored = preferences.getString(name, null);
        if (stored == null) return "";
        try {
            byte[] bytes = Base64.decode(stored, Base64.NO_WRAP);
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            int ivLength = buffer.getInt();
            if (ivLength < 12 || ivLength > 16 || buffer.remaining() <= ivLength) {
                remove(name);
                return "";
            }
            byte[] iv = new byte[ivLength];
            buffer.get(iv);
            byte[] encrypted = new byte[buffer.remaining()];
            buffer.get(encrypted);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(encrypted),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception error) {
            remove(name);
            return "";
        }
    }

    public synchronized void remove(String name) {
        preferences.edit().remove(name).apply();
    }
}
