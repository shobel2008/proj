package com.cognicx.ivx.util;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

public class AES256Utils {
    private static final String ALGORITHM = "AES";
    private static final String STATIC_KEY_STRING = "Cognicx";
    private static final Logger logger = LogManager.getLogger(AES256Utils.class);

    public static SecretKey getStaticKey() throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] keyBytes = sha.digest(STATIC_KEY_STRING.getBytes(StandardCharsets.US_ASCII));
        byte[] keyBytes256 = Arrays.copyOf(keyBytes, 32); // 32 bytes = 256 bits
        return new SecretKeySpec(keyBytes256, ALGORITHM);
    }


    public static String encrypt(String data) throws Exception {
        if (data == null || data.isEmpty()) {
            logger.error("Encrypted data cannot be null or empty");
            return null;
        }
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, getStaticKey());
        byte[] encryptedBytes = cipher.doFinal(data.getBytes());
        return Base64.getEncoder().encodeToString(encryptedBytes);
    }

    public static String decrypt(String encryptedData) throws Exception {
        try {
            if (encryptedData == null || encryptedData.isEmpty()) {
                logger.error("Encrypted data cannot be null or empty");
                return null;
            }

            String extractedToken = extractToken(encryptedData);

            if (extractedToken == null || extractedToken.isEmpty()) {
                logger.error("Extracted token cannot be null or empty");
                return null;
            }

//            logger.info("Token : "+extractedToken);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, getStaticKey());

            byte[] decodedBytes = Base64.getDecoder().decode(extractedToken);
            return new String(cipher.doFinal(decodedBytes));
        } catch (IllegalArgumentException e) {
            logger.error("Invalid input provided for decryption", e);
            return null;
        } catch (Exception e) {
            logger.error("An error occurred during decryption", e);
            return null;
        }
    }



    public static String extractToken(String combinedString) throws Exception {
        try {

            if (combinedString == null || combinedString.length() < 2) {
                logger.error("Invalid combined string.");
            }

            String lengthString = combinedString.substring(combinedString.length() - 2);
            int encryptedLength = Integer.parseInt(lengthString);


            if (encryptedLength > combinedString.length() - 2) {
                logger.error("Invalid encrypted length in combined string.");
            }


            String token = combinedString.substring(encryptedLength, combinedString.length() - 2);

            return token;
        } catch (Exception e) {
            // Handle exception gracefully and rethrow for caller
            logger.error("Error extracting token from combined string", e);
            return "";
        }
    }
}
