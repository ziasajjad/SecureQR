
package com.qrsecuremedia.app.utils;

import java.security.SecureRandom;
import java.security.spec.KeySpec;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public class CryptoUtil {

    private static final String ALGORITHM = "AES";
    private static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATION_COUNT = 65536;
    private static final int KEY_LENGTH = 256;
    private static final int SALT_SIZE = 16;

    public static byte[] encrypt(byte[] data, String password) throws Exception {
        byte[] salt = generateSalt();
        SecretKey secretKey = generateKey(password, salt);
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey);
        byte[] encryptedData = cipher.doFinal(data);

        byte[] result = new byte[salt.length + encryptedData.length];
        System.arraycopy(salt, 0, result, 0, salt.length);
        System.arraycopy(encryptedData, 0, result, salt.length, encryptedData.length);

        return result;
    }

    public static byte[] decrypt(byte[] data, String password) throws Exception {
        byte[] salt = new byte[SALT_SIZE];
        System.arraycopy(data, 0, salt, 0, SALT_SIZE);
        byte[] encryptedData = new byte[data.length - SALT_SIZE];
        System.arraycopy(data, SALT_SIZE, encryptedData, 0, encryptedData.length);

        SecretKey secretKey = generateKey(password, salt);
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, secretKey);
        return cipher.doFinal(encryptedData);
    }

    private static SecretKey generateKey(String password, byte[] salt) throws Exception {
        SecretKeyFactory factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM);
        KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATION_COUNT, KEY_LENGTH);
        SecretKey tmp = factory.generateSecret(spec);
        return new SecretKeySpec(tmp.getEncoded(), ALGORITHM);
    }

    private static byte[] generateSalt() {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[SALT_SIZE];
        random.nextBytes(salt);
        return salt;
    }
}
