package com.cognicx.ivx.mail;


import com.cognicx.ivx.Request.EmailSettingRequest;
import org.springframework.mail.SimpleMailMessage;

import java.util.HashMap;

public interface EmailService {

    void sendSimpleMessage(String to, String subject, String text) throws Exception;

    void sendSimpleMessageUsingTemplate(String to, String subject, SimpleMailMessage template, String... templateArgs);

    void sendMessageWithAttachment(String to, String subject, String text, String pathToAttachment);

    void sendMultipleMessageWithAttachment(String[] to, String[] cc, String subject, String text,
                                           HashMap<String, String> filesList);

    void sendSimpleMessage(String to, String subject, String text, EmailSettingRequest email) throws Exception;

}
