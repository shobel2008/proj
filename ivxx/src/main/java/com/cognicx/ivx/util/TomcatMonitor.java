package com.cognicx.ivx.util;

import jakarta.mail.*;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.*;
import java.lang.management.*;
import java.net.InetAddress;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.TimeUnit;

import javax.management.*;
import java.util.logging.*;

public class TomcatMonitor {
    private static final Logger LOGGER = Logger.getLogger(TomcatMonitor.class.getName());
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    private MBeanServer mBeanServer;
    private final Runtime runtime = Runtime.getRuntime();
    private final OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();
    private int refreshInterval = 60; // Check every 60 seconds
    private boolean saveToFile = true;
    private String outputFilePath = "tomcat-monitor.log";

    public static void main(String[] args) {
        TomcatMonitor monitor = new TomcatMonitor();
        monitor.setupLogging();
        monitor.start();
    }

    public TomcatMonitor() {
        this.mBeanServer = ManagementFactory.getPlatformMBeanServer();
    }

    private void setupLogging() {
        if (saveToFile) {
            try {
                FileHandler fileHandler = new FileHandler(outputFilePath, true);
                fileHandler.setFormatter(new SimpleFormatter());
                LOGGER.addHandler(fileHandler);
                LOGGER.setLevel(Level.INFO);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void start() {
        System.out.println("Starting Tomcat monitoring...");
        while (true) {
            if (!isTomcatRunning()) {
                sendEmail("naresh.kumar@cognicx.com", "Tomcat Down Alert", "Tomcat is not running!");
            }
            try {
                TimeUnit.SECONDS.sleep(refreshInterval);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    private boolean isTomcatRunning() {
        try {
            Set<ObjectName> connectors = mBeanServer.queryNames(new ObjectName("Catalina:type=Connector,*"), null);
            if (!connectors.isEmpty()) {
                return true;
            }
        } catch (Exception ignored) {}

        // Secondary check using process listing
        try {
            Process process;
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                process = Runtime.getRuntime().exec("tasklist");
            } else {
                process = Runtime.getRuntime().exec("ps -ef");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("tomcat")) {
                    return true;
                }
            }
        } catch (IOException ignored) {}
        return false;
    }

    private void sendEmail(String to, String subject, String body) {
        final String from = "naresh.cognicx@gmail.com";
        final String password = "jspp ojyi wcee oget";

        Properties props = new Properties();
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");

        Session session = Session.getInstance(props, new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(from, password);
            }
        });

        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
            message.setSubject(subject);
            message.setText(body);

            Transport.send(message);
            System.out.println("Email alert sent.");
        } catch (MessagingException e) {
            e.printStackTrace();
        }
    }
}
