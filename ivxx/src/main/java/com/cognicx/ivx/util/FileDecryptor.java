package com.cognicx.ivx.util;

import com.cognicx.ivx.service.impl.UserManagementServiceImpl;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.Key;
@Component
public class FileDecryptor {

    private static final Logger logger = LogManager.getLogger(FileDecryptor.class);

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/ECB/PKCS5Padding";
    private static final String SECRET_KEY = "ThisIsASecretKey";
    private static final String BASE_PATH;

    static {
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) {
            BASE_PATH = "C:\\CBM_LicenseKey";
        } else {
            BASE_PATH = "/opt/IVX_licenseKey";
        }

        logger.info("Operating System Detected: {}", os);
        logger.info("Base Path Set To: {}", BASE_PATH);
    }

    public static String decrypt(String tenantId) throws Exception {
    	if (tenantId == null || tenantId.isEmpty()) {
            throw new IllegalArgumentException("Tenant ID cannot be null or empty.");
        }

        // ✅ Fixed: Use File to construct path
        String fileName = tenantId + "_LicenseKey";
        String filePath = new File(BASE_PATH, fileName).getAbsolutePath();
         byte[] encryptedData = readFile(filePath);
        Key secretKey = generateKey();
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, secretKey);
        byte[] decryptedBytes = cipher.doFinal(encryptedData);
        return new String(decryptedBytes);
    }
    private static Key generateKey() {
        return new SecretKeySpec(SECRET_KEY.getBytes(), ALGORITHM);
    }
    private static byte[] readFile(String fileName) throws IOException {
        try (FileInputStream fis = new FileInputStream(fileName)) {
            byte[] data = new byte[fis.available()];
            fis.read(data);
            return data;
        }
    }
}
