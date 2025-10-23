package com.cognicx.ivx.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

import org.apache.poi.util.IOUtils;

public class Encryption {

    public byte[] get() {
        byte[] bytes = null;
        InputStream i = getClass().getResourceAsStream("/key_pvt");
        try {
            bytes = IOUtils.toByteArray(i);
        } catch (IOException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
        return bytes;
    }

    public static PrivateKey loadPrivateKeyFromFile(String keyFile) {

        PrivateKey privateKey = null;
        // Path path = Paths.get(keyFile);
        byte[] bytes;
        try {
            Encryption e = new Encryption();

            // File resource = new ClassPathResource("key_pvt").getFile();
            bytes = e.get();
            PKCS8EncodedKeySpec ks = new PKCS8EncodedKeySpec(bytes);
            KeyFactory kf;
            kf = KeyFactory.getInstance("RSA");

            privateKey = kf.generatePrivate(ks);

//		} catch (IOException e) {
//			// TODO Auto-generated catch block
//			e.printStackTrace();
        } catch (NoSuchAlgorithmException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        } catch (InvalidKeySpecException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }

        return privateKey;

    }

    public static String decrypt(String cipherText, PrivateKey privateKey) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(cipherText);

        Cipher decriptCipher = Cipher.getInstance("RSA");
        decriptCipher.init(Cipher.DECRYPT_MODE, privateKey);

        return new String(decriptCipher.doFinal(bytes), StandardCharsets.UTF_8);
    }


    public static String decryptDbandAMI(String encryptedText) throws Exception {
        // Get encryption key from environment variable
        String key = System.getenv("ENCRYPTION_KEY");
        if (key == null) {
            throw new IllegalArgumentException("Encryption key not found in environment variables");
        }
        byte[] decodedKey = Base64.getDecoder().decode(key);
        SecretKeySpec secretKey = new SecretKeySpec(decodedKey, "AES");

        Cipher cipher = Cipher.getInstance("AES");
        cipher.init(Cipher.DECRYPT_MODE, secretKey);

        byte[] decryptedBytes = cipher.doFinal(Base64.getDecoder().decode(encryptedText));
        return new String(decryptedBytes);
    }

    public static String encrypt(String plainText) throws Exception {
        String key = System.getenv("ENCRYPTION_KEY");
        if (key == null) {
            throw new IllegalArgumentException("Encryption key not found in environment variables");
        }
        byte[] decodedKey = Base64.getDecoder().decode(key);
        SecretKeySpec secretKey = new SecretKeySpec(decodedKey, "AES");
        Cipher cipher = Cipher.getInstance("AES");
        cipher.init(Cipher.ENCRYPT_MODE, secretKey);
        byte[] encryptedBytes = cipher.doFinal(plainText.getBytes());
        return Base64.getEncoder().encodeToString(encryptedBytes);
    }
}

