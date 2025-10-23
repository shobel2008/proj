package com.cognicx.ivx.configuration.mail;

import com.cognicx.ivx.Request.EmailSettingRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MailConfig {

    @Value("${spring.mail.host}")
    private String mailHost;

    @Value("${spring.mail.port}")
    private int mailPort;

    @Value("${spring.mail.username}")
    private String mailUsername;

    @Value("${spring.mail.password}")
    private String mailPassword;

    public EmailSettingRequest configureMail() {
        EmailSettingRequest response = new EmailSettingRequest();
        response.setHost(mailHost);
        response.setPort(mailPort);
        response.setSourceEmail(mailUsername);
        response.setDisplayName(mailUsername);
        response.setUsername(mailUsername);
        response.setPassword(mailPassword);
        return response;
    }
}

