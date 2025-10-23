package com.cognicx.ivx.util;

import com.cognicx.ivx.configuration.mail.MailConfig;
import com.cognicx.ivx.mail.EmailService;
import com.cognicx.ivx.service.CampaignService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Component
public class LogsFileTransferScheduler {

    @Value("${SOURCE_DIRECTORY}")
    private String SOURCE_DIRECTORY;

//    @Value("${DESTINATION_DIRECTORY}")
//    private String DESTINATION_DIRECTORY;

    @Value("${MAX_FILES_TO_KEEP}")
    private int MAX_FILES_TO_KEEP;

    @Value("${cbm.mail.to}")
    private String emailsTO;

    @Value("${FILE_PREFIX}")
    private String FILE_PREFIX;


    @Autowired
    CampaignService campaignService;

    @Autowired
    EmailService emailService;

    @Autowired
    MailConfig mailConfig;
    private static final Logger logger = LogManager.getLogger(LogsFileTransferScheduler.class);

//    @Scheduled(cron = "0 10 0 * * *")// schedule a task to run daily at 12:10 AM
//    public void transferFiles() {
//
//        logger.info("Scheduled task started at " + LocalDateTime.now());
//
//        File sourceDir = new File(SOURCE_DIRECTORY);
//        File destinationDir = new File(DESTINATION_DIRECTORY);
//
//        if (sourceDir.exists() && sourceDir.isDirectory()) {
//            File[] gzFiles = sourceDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".gz") && name.toLowerCase().startsWith(PREFIX_NAME));
//
//            if (gzFiles != null && gzFiles.length > 0) {
//
//                Arrays.stream(gzFiles).forEach(gzFile -> {
//                    try {
//                        FileUtils.copyFileToDirectory(gzFile, destinationDir);
//                        if (gzFile.delete()) {
//                            logger.info("Deleted source file: " + gzFile.getName());
//                        } else {
//                            logger.error("Failed to delete source file: " + gzFile.getName());
//                        }
//                    } catch (IOException e) {
//                        logger.error("Error copying file " + gzFile.getName() + ": " + e.getMessage());
//                    }
//                });
//
//                logger.info(".gz file transfer completed successfully.");
//            } else {
//                logger.error("No .gz files found in the source directory.");
//            }
//        } else {
//            logger.error("Source directory does not exist or is not a directory.");
//        }
//        logger.info("Scheduled task completed at " + LocalDateTime.now());
//    }

    
    //today
    //@Scheduled(cron = "0 10 0 * * *") // Run daily at 12.10Am
    public void transferFiles() throws Exception {
        logger.info("Scheduled task started at " + LocalDateTime.now());
        File sourceDir = new File(SOURCE_DIRECTORY);

        if (sourceDir.exists() && sourceDir.isDirectory()) {
            File[] gzFiles = sourceDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".gz") && name.toLowerCase().startsWith(FILE_PREFIX));
            if (gzFiles != null && gzFiles.length > 0) {
                Arrays.sort(gzFiles, (f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()));
                int filesDeleted = 0;
                for (int i = MAX_FILES_TO_KEEP; i < gzFiles.length; i++) {
                    if (gzFiles[i].delete()) {
                        filesDeleted++;
                        logger.info("Deleted source file: " + gzFiles[i].getName());
                    } else {
                        logger.error("Failed to delete source file: " + gzFiles[i].getName());
                    }
                }
                logger.info(filesDeleted + " files deleted from the source directory.");
            } else {
                logger.info("No .gz files found in the source directory.");
            }
        } else {
            logger.info("Source directory does not exist or is not a directory.");
        }

//        logger.info("Scheduler on the database table purging daily at : " + LocalDateTime.now());
//        Map<String, String> result = campaignService.tablePurge();
//        logger.info("Response for purge functions : " + result);
//        String mailBody = formatResultsForEmail(result);
//        emailService.sendSimpleMessage(emailsTO, "CBM Purging DB Status", mailBody, mailConfig.configureMail());
//        logger.info("Mail Sended for move to history database ");
//        result.clear();
//        logger.info("Old Records delete SP status : " + exec());
//        logger.info("Scheduled task completed at " + LocalDateTime.now());
        try {
            logger.info("Scheduler on the database table purging daily at : " + LocalDateTime.now());


            Map<String, String> result = campaignService.tablePurge();
            logger.info("Response for purge functions : " + result);


            String mailBody = formatResultsForEmail(result);


            emailService.sendSimpleMessage(emailsTO, "CBM 3.0 Purging DB Status from UAT ", mailBody, mailConfig.configureMail());
            logger.info("Mail Sent for move to history database");


            result.clear();

            // Execute stored procedure (SP) and log status
            logger.info("Old Records delete SP status : " + exec());

        } catch (Exception e) {
            logger.error("Error occurred during scheduled task execution: ", e);
        } finally {
            logger.info("Scheduled task completed at " + LocalDateTime.now());
        }

    }

    //    @Scheduled(cron = "0/60 * * * * *")

    @Value("${purging.schedule.interval.millis}")
    private long EXECUTION_INTERVAL; // 3 months
    private static long lastExecutionTime = 0;

    public boolean exec() throws Exception {
        long currentTime = System.currentTimeMillis();
        List<Map<String, Object>> deleteOldRecords = null;
        if (lastExecutionTime == 0) {
            lastExecutionTime = campaignService.getLastExecutionTimeFromDB();
        }
        if (currentTime - lastExecutionTime < EXECUTION_INTERVAL) {
            long remainingMillis = EXECUTION_INTERVAL - (currentTime - lastExecutionTime);
            LocalDateTime nextExecutionTime = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(currentTime + remainingMillis),
                    ZoneId.systemDefault()
            );

            long seconds = remainingMillis / 1000;
            long minutes = seconds / 60;
            long hours = minutes / 60;
            String readableDuration = String.format("%02d:%02d:%02d", hours, minutes % 60, seconds % 60);

            logger.info("Skipping execution. Next execution at: {}",
                    nextExecutionTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

            logger.info("Time remaining before next execution: {} hours {} minutes {} seconds",
                    hours, minutes % 60, seconds % 60);

            logger.info("Readable Duration: {}", readableDuration);
            return false;
        }

        try {
            deleteOldRecords = campaignService.deleteOldRecords();
            logger.info("On Deleting old records on the historical : " + LocalDateTime.now());
            String mailBody = generatePurgingReport(deleteOldRecords);
            emailService.sendSimpleMessage(emailsTO, "CBM Delete Old Records Status", mailBody, mailConfig.configureMail());
            logger.info("Mail Send for Deleting old records on the historical : " + LocalDateTime.now());
            lastExecutionTime = currentTime; // Update last execution time
            campaignService.updateLastExecutionTimeInDB(currentTime);
        } catch (Exception e) {
            logger.error("Error on Exec old records delete sp : " + e.getMessage());
            deleteOldRecords.clear();
            return false;
        }
        return true;
    }

    private static final SimpleDateFormat easyDateTimeFormatter = new SimpleDateFormat("EEEE, MMMM dd, yyyy hh:mm a");

    private String generatePurgingReport(List<Map<String, Object>> results) {
        StringBuilder mailBody = new StringBuilder();
        mailBody.append("<h2>Database Purging Report</h2>");
        mailBody.append("<table border='1'><tr><th>Table Name</th><th>Deleted Count</th><th>First Record Date</th><th>Last Record Date</th><th>Execution Time</th></tr>");

        for (Map<String, Object> row : results) {
            mailBody.append("<tr>")
                    .append("<td>").append(row.get("TableName")).append("</td>")
                    .append("<td>").append(row.get("DeletedCount")).append("</td>")
                    .append("<td>").append(formatDate(row.get("FirstRecordDate"))).append("</td>")
                    .append("<td>").append(formatDate(row.get("LastRecordDate"))).append("</td>")
                    .append("<td>").append(formatDate(row.get("ExecutionTime"))).append("</td>")
                    .append("</tr>");
        }
        mailBody.append("</table>");
        return mailBody.toString();
    }

    private String formatDate(Object dateObj) {
        if (dateObj instanceof Date) {
            return easyDateTimeFormatter.format((Date) dateObj);
        }
        return dateObj != null ? dateObj.toString() : "N/A";
    }

    public String formatResultsForEmail(Map<String, String> results) {
        StringBuilder html = new StringBuilder();
        html.append("<h2 style='color: #333;'>Stored Procedure Execution Results</h2>");
        html.append("<p><b>Total Procedures Processed:</b> ").append(results.size()).append("</p>");

        // Table structure for better readability
        html.append("<table border='1' cellpadding='5' cellspacing='0' style='border-collapse: collapse; width: 100%;'>")
                .append("<tr>")
                .append("<th style='background-color: #f2f2f2; padding: 8px;'>#</th>")
                .append("<th style='background-color: #f2f2f2; padding: 8px;'>Procedure Name</th>")
                .append("<th style='background-color: #f2f2f2; padding: 8px;'>Message</th>")
                .append("</tr>");

        int count = 1;
        for (Map.Entry<String, String> entry : results.entrySet()) {
            String procedureName = entry.getKey();
            String message = entry.getValue();

            // Determine color based on message type
            String color;
            if (message.startsWith("Error")) {
                color = "red"; // Error messages
            } else if (message.toLowerCase().contains("no records found")) {
                color = "orange"; // No data messages
            } else {
                color = "green"; // Success messages
            }

            // Truncate message if too long
            String displayMessage = message.length() > 150 ? message.substring(0, 150) + "..." : message;

            html.append("<tr>")
                    .append("<td style='text-align: center;'>").append(count++).append("</td>")
                    .append("<td><b style='color:").append(color).append(";'>").append(procedureName).append("</b></td>")
                    .append("<td>").append(displayMessage).append("</td>")
                    .append("</tr>");
        }

        html.append("</table>");

        // Add a reference at the bottom
        html.append("<p style='margin-top: 15px; font-size: 12px; color: #666;'>For more details, visit: ")
                .append("<a href='' target='_blank'>Execution Logs</a></p>");

        return html.toString();
    }
}

