package com.cognicx.ivx.mail;

import com.cognicx.ivx.Request.EmailSettingRequest;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;


import java.io.File;
import java.util.HashMap;
import java.util.Map.Entry;
import java.util.Properties;

@Component
public class EmailServiceImpl implements EmailService {

	@Autowired
	public JavaMailSender emailSender;
	
	@Value("${spring.mail.username}")
	private String fromMail;

	private static final Logger logger = LogManager.getLogger(EmailServiceImpl.class);
	
	public void sendSimpleMessage(String to, String subject, String text) {
		try {
//			SimpleMailMessage message = new SimpleMailMessage();
//			//message.setFrom("no-reply.qms@isonxperiences.com");
//			message.setTo(to);
//			message.setSubject(subject);
//			message.setText(text);
			MimeMessage message=emailSender.createMimeMessage();
			MimeMessageHelper helper=new MimeMessageHelper(message, true);
			helper.setFrom(fromMail);
			helper.setTo(to);
			helper.setSubject(subject);
			helper.setText(text);
			emailSender.send(message);
		} catch (MessagingException exception) {
			logger.error("EmailserviceImpl.java-->sendSimpleMessage()"+exception);
	          exception.printStackTrace();
	        }catch (MailException exception) {
	        	logger.error("EmailserviceImpl.java-->sendSimpleMessage()"+exception);
			exception.printStackTrace();
		}
    }
	public void sendSimpleMessage(String to, String subject, String text, EmailSettingRequest email) {
		try {
			//EmailSettingRequest email=clientUserService.fetchEmailSetting();
			JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
	          mailSender.setHost(email.getHost());
	          mailSender.setPort(email.getPort());

	          mailSender.setUsername(email.getUsername());
	          mailSender.setPassword(email.getPassword());

	          Properties props = mailSender.getJavaMailProperties();
//	          props.put("mail.transport.protocol", "smtp");
	          props.put("mail.smtp.auth", "true");
	          props.put("mail.smtp.starttls.enable", "true");
//	          props.put("mail.debug", "true");
	          MimeMessage message=mailSender.createMimeMessage();
				MimeMessageHelper helper=new MimeMessageHelper(message, true);
				helper.setFrom(email.getSourceEmail());
				helper.setTo(to);
				helper.setSubject(subject);
				helper.setText(text,true);
				mailSender.send(message);
		}catch (MessagingException exception) {
			logger.error("EmailserviceImpl.java-->sendSimpleMessage()"+exception);
	          exception.printStackTrace();
	        }catch (MailException exception) {
	        	logger.error("EmailserviceImpl.java-->sendSimpleMessage()"+exception);
			exception.printStackTrace();
		} catch (Exception e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
	}
	@Override
	public void sendSimpleMessageUsingTemplate(String to, String subject, SimpleMailMessage template,
			String... templateArgs) {
		String text = String.format(template.getText(), templateArgs);
		sendSimpleMessage(to, subject, text);
	}

	@Override
	public void sendMessageWithAttachment(String to, String subject, String text, String pathToAttachment) {
		try {
			MimeMessage message = emailSender.createMimeMessage();
			// pass 'true' to the constructor to create a multipart message
			MimeMessageHelper helper = new MimeMessageHelper(message, true);

			helper.setTo(to);
			helper.setSubject(subject);
			helper.setText(text);

			FileSystemResource file = new FileSystemResource(new File(pathToAttachment));
			helper.addAttachment("Invoice", file);

			emailSender.send(message);
		} catch (MessagingException e) {
			e.printStackTrace();
		}
	}
	
	@Override
    public void sendMultipleMessageWithAttachment(String[] to, String[] cc, String subject, String text, HashMap<String, String> filesList) {
        
      String errorMsg = "";
    try {
      MimeMessage message = emailSender.createMimeMessage();
      // pass 'true' to the constructor to create a multipart message
      MimeMessageHelper helper = new MimeMessageHelper(message, true);
      helper.setFrom(fromMail);
      helper.setCc(cc);
      if (to.length > 0) {
        helper.setTo(to);
        helper.setCc(cc);
        helper.setSubject(subject);
        helper.setText(text);
        if (filesList != null) {
          for (Entry<String, String> filePath : filesList.entrySet()) {
            FileSystemResource file = new FileSystemResource(new File(filePath.getValue()));
            helper.addAttachment(filePath.getKey(), file);
          }
        }
        emailSender.send(message);
        errorMsg = "SUCCESS";
      } else {
        errorMsg = "MAILADDRESS-MISSING";
      }
    } catch (MessagingException exception) {
          errorMsg = exception.getMessage();
          exception.printStackTrace();
        }
      
    }
}
