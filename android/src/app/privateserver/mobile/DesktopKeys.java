package app.privateserver.mobile;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class DesktopKeys {
    private static final String ALIAS = "private-server-desktop";
    private static final String PREFS = "desktop-devices";

    static String get(Context context,String address) {
        try {
            return read(context,address,false);
        } catch (Exception error) {
            remove(context,address);
            return "";
        }
    }

    static void put(Context context,String address,String value) throws Exception {
        write(context,address,value,false);
    }

    static boolean hasWindowsPassword(Context context,String address) {
        return context.getSharedPreferences(PREFS,0).contains(address + "#windows-credentials");
    }

    static String windowsPassword(Context context,String address) throws Exception { return read(context,address + "#windows-credentials",true); }

    static void putWindowsPassword(Context context,String address,String value) throws Exception {
        write(context,address + "#windows-credentials",value,true);
    }

    private static String read(Context context,String address,boolean requireUnlock) throws Exception {
        String value = context.getSharedPreferences(PREFS,0).getString(address,"");
        if (value.isEmpty()) return "";
        ByteBuffer data = ByteBuffer.wrap(Base64.decode(value,Base64.NO_WRAP));
        byte[] nonce = new byte[12];
        data.get(nonce);
        byte[] encrypted = new byte[data.remaining()];
        data.get(encrypted);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,secret(requireUnlock),new GCMParameterSpec(128,nonce));
        cipher.updateAAD(address.getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(encrypted),StandardCharsets.UTF_8);
    }

    private static void write(Context context,String address,String value,boolean requireUnlock) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,secret(requireUnlock));
        cipher.updateAAD(address.getBytes(StandardCharsets.UTF_8));
        byte[] code = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        byte[] nonce = cipher.getIV();
        if (nonce.length != 12) throw new IllegalStateException("Unexpected nonce");
        String result = Base64.encodeToString(ByteBuffer.allocate(nonce.length+code.length).put(nonce).put(code).array(),Base64.NO_WRAP);
        if (!context.getSharedPreferences(PREFS,0).edit().putString(address,result).commit()) {
            throw new IllegalStateException("Could not save pairing");
        }
    }

    static void remove(Context context,String address) { context.getSharedPreferences(PREFS,0).edit().remove(address).apply(); }

    private static synchronized SecretKey secret(boolean requireUnlock) throws Exception {
        String alias = requireUnlock ? ALIAS + "-windows" : ALIAS;
        KeyStore storage = KeyStore.getInstance("AndroidKeyStore");
        storage.load(null);
        if (storage.containsAlias(alias)) return (SecretKey) storage.getKey(alias,null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE);
        if (requireUnlock) builder.setUserAuthenticationRequired(true).setUserAuthenticationValidityDurationSeconds(120);
        generator.init(builder.build());
        return generator.generateKey();
    }
}
