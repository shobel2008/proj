package com.cognicx.ivx.util;

import org.jasypt.util.text.BasicTextEncryptor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Component;

@Component
public class JasyptUtil {

    private static final Logger logger = LogManager.getLogger(JasyptUtil.class);

    public String password(String encrypt){
        BasicTextEncryptor textEncryptor = new BasicTextEncryptor();
        String secretKey = "Cognicx@123CBM";
        textEncryptor.setPassword(secretKey);
        String decryptedPassword = textEncryptor.decrypt(encrypt);
        logger.info("Decrypted Password: " + decryptedPassword);
        return decryptedPassword;
    }
}
