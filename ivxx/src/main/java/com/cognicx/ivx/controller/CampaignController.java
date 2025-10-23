package com.cognicx.ivx.controller;

import com.cognicx.ivx.Dto.*;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.asterisk.customEvent.direct_inbound_call;
import com.cognicx.ivx.dao.CampaignDao;
import com.cognicx.ivx.queue.QueueService;
import com.cognicx.ivx.response.FeatureResponse;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.response.GenericResponseReport;
import com.cognicx.ivx.service.CampaignService;
import com.cognicx.ivx.service.impl.ConferenceTransferService;
import com.cognicx.ivx.util.AES256Utils;
import com.cognicx.ivx.util.LicenseUtil;
import com.cognicx.ivx.util.SingletonCache;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jcraft.jsch.*;
import com.mashape.unirest.http.HttpResponse;
import com.mashape.unirest.http.Unirest;
import com.mashape.unirest.http.exceptions.UnirestException;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.output.ByteArrayOutputStream;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.tomcat.util.http.fileupload.FileUploadException;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerConnectionState;
import org.asteriskjava.manager.ManagerEventListener;
import org.asteriskjava.manager.TimeoutException;
import org.asteriskjava.manager.action.AgiAction;
import org.asteriskjava.manager.action.OriginateAction;
import org.asteriskjava.manager.event.DialEndEvent;
import org.asteriskjava.manager.event.ManagerEvent;
import org.asteriskjava.manager.response.ManagerResponse;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.math.BigInteger;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;


@RestController
@CrossOrigin
@RequestMapping("/campaign")
public class CampaignController {

    @Autowired
    CampaignService campaignService;

    @Autowired
    CampaignDao campaignDao;

    @Value("${app.isFTP}")
    private String isFTP;

    @Value("${app.fileDirectory}")
    private String fileDirectory;

    @Value("${call.apiurl.autocalls}")
    private String callApiAutoCall;

    @Value("${recording.base.url}")
    private String recordingUrl;

    @Value("${call.apiurl.SurveyApi}")
    private String SurveyApi;
    @Value("${call.apiurl.progressiveautocalls}")
    private String progressivecallApiAutoCall;


    @Value("${call.apiurl.token.url}")
    private String tokenurl;

    private final long MAX_FILE_SIZE = 30 * 1024 * 1024; // 10 MB
    @Value("${call.apiurl.token.username}")
    private String userName;

    @Value("${call.apiurl.token.password}")
    private String password;

    @Value("${defaultCampaign}")
    private String defaultcampaign;

    @Value("${PROGRESSIVE_DIALPLAN}")
    private String progressiveDialplan;
    @Value("${PREDICTIVE_DIALPLAN}")
    private String predictiveDialplan;
    @Value("${SIPTRUCK}")
    private String sipTruck;
    @Value("${TRUCKTYPE}")
    private String truckType;

    @Value("${BATCH_SIZE}")
    private int batchsize;
    private final ManagerConnection managerConnection;

    @Autowired
    private ConferenceTransferService conferenceTransferService;


    @Value("${ivrFields}")
    private String ivrFields;

    //	@Value("${license.key}")
    private String licenseKey;

    @Autowired
    private LicenseUtil licenseUtil;

    private LocalDate expireDate;
    private CampaignDetRequest campaignDetRequest;

    private static final List<String> remListforRetry = new CopyOnWriteArrayList<>();
    private static final List<String> callBackSchedulerList = new CopyOnWriteArrayList<>();
    private static final List<String> newRemList = new CopyOnWriteArrayList<>();
    private static final List<String> newRemListPredictive = new CopyOnWriteArrayList<>();
    private static final List<String> schedulerActionId = new CopyOnWriteArrayList<>();
    private static final List<String> RemListPredictiveRetry = new CopyOnWriteArrayList<>();

    private static final Map<String, String> AgentAlreadyInCall = new ConcurrentHashMap<>();

    private static final Map<String, String> customerDetailJson = new ConcurrentHashMap<>();

    @Value("${failure.filediectory}")
    private String failureDirectory;

    @Value("${staticFields}")
    private String staticFields;

    @Value("${account}")
    private String account;


    private static final Logger logger = LogManager.getLogger(CampaignController.class);

    public CampaignController(ManagerConnection managerConnection) {
        this.managerConnection = managerConnection;
    }

    //    private static final Logger logger = LogManager.getLogger(CampaignController.class);
    // @Scheduled(cron = "0 0/2 * * * *")
    @PostMapping("/uploadSftpContact")
    public void setupJsch() throws JSchException, SftpException, IOException {
        JSch jsch = new JSch();
        Session session = null;
        ChannelSftp sftpChannel = null;
        boolean isFileFound = true;
        try {
            String fileTimestamp = new SimpleDateFormat("yyyyMMddhhmmss").format(new Date());
            List<CampaignDetRequest> campaignDetList = campaignService.getCampaignDetList();
            if (campaignDetList != null && !campaignDetList.isEmpty()) {
                for (CampaignDetRequest campaignDetRequest : campaignDetList) {
                    isFileFound = true;
                    String fileName = campaignDetRequest.getFileName();
                    logger.info("****Getting SFTP session****");
                    session = jsch.getSession(campaignDetRequest.getFtpUsername(), campaignDetRequest.getFtpLocation(), 22);
                    session.setConfig("StrictHostKeyChecking", "no");
                    session.setPassword(campaignDetRequest.getFtpPassword());
                    InputStream stream = null;
                    if (isFTP != null && "true".equalsIgnoreCase(isFTP)) {
                        session.connect();
                        Channel channel = session.openChannel("sftp");
                        channel.connect();
                        sftpChannel = (ChannelSftp) channel;
                        logger.info("****Got SFTP channel ****");
                        // sftpChannel.cd("/www/eappzz.com/reminder1");
                        logger.info("****Getting '" + campaignDetRequest.getFileName() + "' file from SFTP channel ****");
                        try {
                            stream = sftpChannel.get(campaignDetRequest.getFileName());
                        } catch (SftpException e) {
                            logger.error("SftpException occurred in Retriving" + campaignDetRequest.getFileName() + "file from SFTP");
                            isFileFound = false;
                        } catch (Exception e) {
                            logger.error("Exception occurred in Retriving" + campaignDetRequest.getFileName() + "file from SFTP");
                            isFileFound = false;
                        }
                    } else {
                        stream = null;
                    }
                    if (isFileFound) {


                        BigInteger historyId = getUploadHistoryid(campaignDetRequest, fileName);

                        List<ContactDetDto> contactDetList = csvToData(stream, historyId, isFTP, fileDirectory, fileTimestamp, failureDirectory, campaignDetList, new ArrayList<>(), "", "");
                        logger.info("****Converted CSV DATA to Object****");
                        if (stream != null) stream.close();
                        logger.info("****Inserting contact details to DB Table****");
                        for (ContactDetDto contactDetDto : contactDetList) {
                            campaignService.createContact(contactDetDto);
                        }


                        String[] file = fileName.split("\\.");
                        if (sftpChannel != null) {
                            sftpChannel.rename(fileName, file[0] + "_" + fileTimestamp + "." + file[1]);
                            sftpChannel.exit();
                        }
                    }
                    session.disconnect();
                }
            }
        } catch (IOException io) {
            logger.error("IO Exception occurred file upload from SFTP server due to " + io.getMessage());
        } catch (JSchException e) {
            logger.error("JSchException occurred file upload from SFTP server due to " + e.getMessage());
            e.printStackTrace();
        } catch (SftpException e) {
            logger.error("SftpException occurred file upload from SFTP server due to " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            logger.error("Exception occurred during file upload from SFTP server due to " + e.getMessage());
        } finally {
            if (sftpChannel != null) sftpChannel.exit();
            session.disconnect();
        }
    }

    private BigInteger getUploadHistoryid(CampaignDetRequest campaignDetRequest, String fileName) {
        UploadHistoryDto uploadHistoryDto = new UploadHistoryDto();
        uploadHistoryDto.setCampaignId(campaignDetRequest.getCampaignId());
        uploadHistoryDto.setCampaignName(campaignDetRequest.getCampaignName());
        uploadHistoryDto.setTenantid(campaignDetRequest.getTenantId());
        uploadHistoryDto.setFilename(fileName);
        BigInteger historyId = campaignService.insertUploadHistory(uploadHistoryDto);
        return historyId;
    }

    // @Scheduled(cron = "0 0/2 * * * *")
    @PostMapping("/uploadContact")
    public void uploadContact() {
        FTPClient client = new FTPClient();
        InputStream in;
        try {
            List<CampaignDetRequest> campaignDetList = campaignService.getCampaignDetList();
            if (campaignDetList != null && !campaignDetList.isEmpty()) {
                for (CampaignDetRequest campaignDetRequest : campaignDetList) {
                    client.connect(campaignDetRequest.getFtpLocation(), 21);
                    boolean isSuccess = client.login(campaignDetRequest.getFtpUsername(), campaignDetRequest.getFtpPassword());
                    //					List<ContactDetDto> contactDetList = csvToData(null);
                    //					for (ContactDetDto contactDetDto : contactDetList) {
                    //						campaignService.createContact(contactDetDto);
                    //					}
                    if (isSuccess) {
                        List<String> fileName = new ArrayList<>();
                        // client.changeWorkingDirectory("/eappzz.com/reminder1");
                        FTPFile[] files = client.listFiles();
                        for (FTPFile file : files) {
                            if (file.isFile()) {
                                fileName.add(file.getName());
                                logger.info("File Names file.getName()");
                            }
                        }
                        if (fileName.contains(campaignDetRequest.getFileName())) {
                            logger.info("Inside If condition");
                            in = client.retrieveFileStream(campaignDetRequest.getFileName());
                            // List<ContactDetDto> contactDetList = csvToData(in, null);
                            boolean store = client.storeFile("tez.csv", in);
                            in.close();
                            String newFileName = "campaign_new.csv";
                            boolean isRenamed = client.rename(campaignDetRequest.getFileName(), "test.csv");
                            logger.info("Renamed Status:: " + isRenamed);
                            client.disconnect();
                            //							for (ContactDetDto contactDetDto : contactDetList) {
                            //								campaignService.createContact(contactDetDto);
                            //							}
                        } else {
                            logger.info("In ftp Fileupload:: expected file '" + campaignDetRequest.getFileName() + "' is not there");
                            client.disconnect();
                        }

                    }
                }
            }
            //			client.connect("eappzz.com", 21);
            //			boolean isSuccess = client.login("test1@eappzz.com", "2u42*(1t5#to");
            //			client.changeWorkingDirectory("/eappzz.com/reminder1");
            //
            //			String filename = "campaign.csv";
            //			InputStream in = client.retrieveFileStream(filename);

            // List<ContactDetDto> contactDetList = csvToData(in);
            // client.disconnect();
            // in.close();
            // for (ContactDetDto contactDetDto : contactDetList) {
            // campaignService.createContact(contactDetDto);
            // }
            // retrieveFile("/" + filename, in);
        } catch (Exception e) {
            logger.error("Error occured in FTP File upload:: " + e);
            e.printStackTrace();
        } finally {
            try {
                client.disconnect();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        // return null;
    }

    private static List<ContactDetDto> csvToData(InputStream is, BigInteger historyId, String isFTP, String fileDirectory, String fileTimestamp, String failureDirectory, List<CampaignDetRequest> campaignDetList, List<ContactDetDto> failureList, String campaignId, String campaignName) {
        List<ContactDetDto> contactList = null;
        CSVPrinter csvPrinter = null;
        CSVParser csvParser = null;
        BufferedReader fileReader = null;
        try {
            StringBuilder reason = null;
            if (isFTP != null && "true".equalsIgnoreCase(isFTP)) {
                fileReader = new BufferedReader(new InputStreamReader(is));
            } else {
                fileReader = new BufferedReader(new FileReader(fileDirectory));
            }
            csvParser = new CSVParser(fileReader, CSVFormat.DEFAULT.withFirstRecordAsHeader().withIgnoreHeaderCase().withTrim());

            contactList = new ArrayList<>();
            // failureList = new ArrayList<>();
            Iterable<CSVRecord> csvRecords = csvParser.getRecords();
            for (CSVRecord csvRecord : csvRecords) {
                reason = new StringBuilder();
                ContactDetDto contactDet = new ContactDetDto();
                contactDet.setCampaignId(campaignId);
                contactDet.setCampaignName(campaignName);
                contactDet.setSubskill_set(csvRecord.get("Sub Skillset"));
                contactDet.setLastFourDigits(csvRecord.get("Last 4 Digits"));
                contactDet.setCustomerMobileNumber(csvRecord.get("PhoneNumber"));
                contactDet.setOuterCallerId(csvRecord.get("OuterCallerId"));
                contactDet.setTotalDue(csvRecord.get("Total Due"));
                contactDet.setMinPayment(csvRecord.get("Minimum Payment"));
                contactDet.setDueDate(csvRecord.get("Due Date"));
                // contactDet.setContactId(csvRecord.get("contact_id"));
                contactDet.setHistoryId(historyId);
//                logger.info("Contact Details Data : " + contactDet.toString());
                if (validateFileData(csvRecord, reason, campaignDetList, contactDet)) {
                    contactList.add(contactDet);
                } else {
                    contactDet.setFailureReason(reason.toString());
                    failureList.add(contactDet);
                }
            }
            csvParser.close();
            if (!failureList.isEmpty()) {
                // csvPrinter = failureCsvData(fileTimestamp, failureList, failureDirectory);
            }
        } catch (IOException e) {
            logger.error("fail to parse CSV file: " + e.getMessage());
        } catch (Exception e) {
            logger.error("fail to parse CSV file: " + e.getMessage());
        } finally {
            try {
                csvParser.close();
                if (csvPrinter != null) csvPrinter.close();
            } catch (IOException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }
        }
        return contactList;
    }

    public List<DynamicContactDetDto> dynamiccsvToData(InputStream is, BigInteger historyId, String isFTP, String fileDirectory, String fileTimestamp, String failureDirectory, List<CampaignDetRequest> campaignDetList, List<DynamicContactDetDto> failureList, String campaignId, String campaignName) throws Exception {
        List<DynamicContactDetDto> dynamiccontactList = new ArrayList<>();
        CSVParser csvParser = null;
        BufferedReader fileReader = null;
        StringBuilder exceptionMessages = new StringBuilder(); // To collect exception messages


        try {
            if (isFTP != null && "true".equalsIgnoreCase(isFTP)) {
                fileReader = new BufferedReader(new InputStreamReader(is));
            } else {
                fileReader = new BufferedReader(new FileReader(fileDirectory));
            }
            csvParser = new CSVParser(fileReader, CSVFormat.DEFAULT.withFirstRecordAsHeader().withIgnoreHeaderCase().withTrim());

            logger.info("Header Names :" + csvParser.getHeaderMap());
            List<String> headerNames = csvParser.getHeaderNames();

            //staticFields = PhoneNumber|OuterCallerId
            String[] arrstaticFields = staticFields.split("\\|");
            List<String> listStaticFields = arrstaticFields != null ? Arrays.asList(arrstaticFields) : null;


            if (campaignService.isIVRCampaign(campaignId).contains("IVR based CBM")) {
                if (!headerNames.contains(ivrFields)) {
                    exceptionMessages.append("This Campaign is an IVR Based Campaign, Check file format");
                }
            }

            
            for (CSVRecord csvRecord : csvParser) {
                StringBuilder reason = new StringBuilder();

                
                if (!validateDynamicContactFileDataDynamicHeaders(csvRecord, reason, dynamiccontactList, null, headerNames)) {
                    exceptionMessages.append(reason.toString()).append("\n");
                    continue;
                }

                DynamicContactDetDto dynacontactDet = new DynamicContactDetDto();
                dynacontactDet.setCampaignId(campaignId);
                dynacontactDet.setCampaignName(campaignName);
                dynacontactDet.setCustomerMobileNumber(csvRecord.get("PhoneNumber"));
                dynacontactDet.setOuterCallerId(csvRecord.get("OuterCallerId"));

//                logger.info("static field : " + staticFields);
//                logger.info("dynamic contact det :: " + dynacontactDet.toString());

                Map<String, String> mapDynamicValues = new LinkedHashMap<>();
                for (String header : headerNames) {
                    if (listStaticFields == null || !listStaticFields.contains(header)) {
                        mapDynamicValues.put(header, csvRecord.get(header));
                    }
                }
                dynacontactDet.setMapDynamicFields(mapDynamicValues);
                dynacontactDet.setHistoryId(historyId);

//                logger.info("Dynamic Contacts :" + dynacontactDet.getMapDynamicFields() + " :: Campaign ID " + dynacontactDet.getCampaignId());
                dynamiccontactList.add(dynacontactDet);
            }

            if (exceptionMessages.length() > 0) {
                throw new Exception(exceptionMessages.toString());
            }


        } catch (IOException e) {
            logger.error("Failed to parse CSV file: " + e.getMessage());
            throw new Exception("Failed to parse CSV file: " + e.getMessage(), e);
        } finally {
            try {
                if (csvParser != null) {
                    csvParser.close();
                }
            } catch (IOException e) {
                logger.error("Failed to close CSV parser: " + e.getMessage());
            }
        }
        return dynamiccontactList;
    }


    private boolean validateDynamicContactFileDataDynamicHeaders(CSVRecord csvRecord, StringBuilder reason, List<DynamicContactDetDto> dynamiccontactList, Object object, List<String> DynamicHeaders) throws Exception {
        boolean isValid = true;
        logger.info("DynamicContent: " + DynamicHeaders);
        String custMobileNumber = csvRecord.get("PhoneNumber");
        String outerCallerId = csvRecord.get("OuterCallerId");
        for (String header : DynamicHeaders) {
            if (!csvRecord.isSet(header)) {
                reason.append("Missing required header: ").append(header).append("; ");
                isValid = false;
            } else {
                String value = csvRecord.get(header);
                if (value == null || value.trim().isEmpty()) {
                    throw new Exception("Value for header '" + header + "' is empty or null. for this contact no : " + custMobileNumber);
                }
            }
        }

//        String custMobileNumber = csvRecord.get("CUST_MOBILE_NUMBER");
        if (custMobileNumber == null || custMobileNumber.trim().isEmpty() || custMobileNumber.equalsIgnoreCase("null")) {
            reason.append("CustMobileNumber is missing; ").append("For this Customer No: ").append(custMobileNumber).append("; ");
            isValid = false;
        } else if (!custMobileNumber.matches("\\+?\\d+")) { // Accept only + sign optionally followed by digits
            reason.append("CustMobileNumber contains invalid characters; ").append(custMobileNumber).append("; ");
            isValid = false;
        } else if (custMobileNumber.length() < 10) {
            reason.append("CustMobileNumber is Invalid; ").append(custMobileNumber).append("; ");
            isValid = false;
        } else if (custMobileNumber.contains(".") || custMobileNumber.toUpperCase().contains("E")) {
            reason.append("CustMobileNumber contains invalid characters (e.g., '.' or 'E'); ").append(custMobileNumber).append("; ");
            isValid = false;
        }

        if (outerCallerId == null || outerCallerId.trim().isEmpty() || outerCallerId.equalsIgnoreCase("null")) {
            reason.append("OuterCallerId No is missing; ").append("For this OuterCallerId No : ").append(outerCallerId).append("; ");
            isValid = false;
        } else if (!outerCallerId.matches("\\+?\\d+")) { // Accept only + sign optionally followed by digits
            reason.append("OuterCallerId No contains invalid characters; ").append(outerCallerId).append("; ");
            isValid = false;
        } else if (outerCallerId.contains(".") || outerCallerId.toUpperCase().contains("E")) {
            reason.append("OuterCallerId No contains invalid characters (e.g., '.' or 'E'); ").append(outerCallerId).append("; ");
            isValid = false;
        }


        // Log validation failure reasons if any
        if (!isValid) {
            logger.info("Validation failed: " + reason.toString());
        }

        return isValid;
    }


    private static CSVPrinter failureCsvData(String fileTimestamp, List<ContactDetDto> failureList, String failureDirectory) throws IOException {
        CSVPrinter csvPrinter;
        List<String> headerlist = new ArrayList<>(Arrays.asList("campaign id", "campaign name", "PhoneNumber", "reason"));
        //        List<String> headerlist = new ArrayList<>(Arrays.asList("campaign id", "campaign name", "subskill_set",
        //                "language", "customer_mobile_number", "reason"));
        final CSVFormat format = CSVFormat.DEFAULT.withHeader(headerlist.toArray(new String[0]));
        Writer writer = Files.newBufferedWriter(Paths.get(failureDirectory + fileTimestamp + ".csv"));
        csvPrinter = new CSVPrinter(writer, format);

        for (ContactDetDto contactDet : failureList) {
            csvPrinter.printRecord(new ArrayList<>(Arrays.asList(contactDet.getCampaignId(), contactDet.getCampaignName(), contactDet.getLastFourDigits(), contactDet.getCustomerMobileNumber(), contactDet.getTotalDue(), contactDet.getMinPayment(), contactDet.getDueDate(), contactDet.getFailureReason())));
        }
        csvPrinter.flush();
        return csvPrinter;
    }
   

    /*
     * private static boolean validateFileData(CSVRecord csvRecord, StringBuilder
     * reason, List<CampaignDetRequest> campaignDetList, ContactDetDto contactDet) {
     * boolean isValid = true; if (csvRecord.get("campaign id") == null ||
     * csvRecord.get("campaign id").isEmpty()) {
     * reason.append("Campaign ID is missing;"); isValid = false; } else {
     * CampaignDetRequest commonDetail = campaignDetList.stream() .filter(x ->
     * csvRecord.get("campaign id").equalsIgnoreCase(x.getCampaignId())).findAny()
     * .orElse(null); if (commonDetail == null) {
     * reason.append("Campaign Id is Incorrect;"); isValid = false; } } if
     * (csvRecord.get("campaign name") == null ||
     * csvRecord.get("campaign name").isEmpty()) {
     * reason.append("Campaign name is missing;"); isValid = false; } if
     * (csvRecord.get("doctor name") == null ||
     * csvRecord.get("doctor name").isEmpty()) {
     * reason.append("Doctor name is missing;"); isValid = false; } if
     * (csvRecord.get("Patient name") == null ||
     * csvRecord.get("Patient name").isEmpty()) {
     * reason.append("Patient name is missing;"); isValid = false; } if
     * (csvRecord.get("contact number") == null ||
     * csvRecord.get("contact number").isEmpty()) {
     * reason.append("Contact name is missing;"); isValid = false; } if
     * (csvRecord.get("language") == null || csvRecord.get("language").isEmpty()) {
     * reason.append("language is missing;"); isValid = false; } if
     * (csvRecord.get("appointment date") == null &&
     * csvRecord.get("appointment date").isEmpty()) {
     * reason.append("Appointment date is missing;"); isValid = false; } else { try
     * { new SimpleDateFormat("yyyy-mm-dd HH:mm:ss").parse(csvRecord.
     * get("appointment date")); } catch (Exception e) {
     * reason.append("Appointment date format is incorrect;"); isValid = false; } }
     * return isValid; }
     */

    private static boolean validateFileData(CSVRecord csvRecord, StringBuilder reason, List<CampaignDetRequest> campaignDetList, ContactDetDto contactDet) {
        boolean isValid = true;
        /*
         * if (csvRecord.get("Last 4 Digits") == null ||
         * csvRecord.get("Last 4 Digits").isEmpty()) {
         * reason.append("Last 4 Digits is missing;"); isValid = false; }
         */
        if (csvRecord.get("PhoneNumber") == null || csvRecord.get("PhoneNumber").isEmpty()) {
            reason.append("Customer Mobile Number is missing;");
            isValid = false;
        }
        /*
         * if (csvRecord.get("Total Due") == null ||
         * csvRecord.get("Total Due").isEmpty()) {
         * reason.append("Total Due is missing;"); isValid = false; } if
         * (csvRecord.get("Minimum Payment") == null ||
         * csvRecord.get("Minimum Payment").isEmpty()) {
         * reason.append("Minimum Payment is missing;"); isValid = false; } if
         * (csvRecord.get("Due Date") == null && csvRecord.get("Due Date").isEmpty()) {
         * reason.append("Due Date is missing;"); isValid = false; }
         */
        else {
            try {
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(csvRecord.get("Due Date"));
            } catch (Exception e) {
                reason.append(" Date format is incorrect;");
                isValid = false;
            }
        }


        if (!isValid) logger.info("validateFileData : " + reason);
        return isValid;
    }


    //	@Scheduled(cron = "0 0/30 * * * *")
    //	@PostMapping("/httpurl")
    //	public void executeFailure() {
    //
    //		try {
    //			int concurrent;
    //			long timeDifference;
    //			long timeDifference1;
    //			long retryDifference;
    //			boolean isMaxAdvTime = true;
    //			Date currentDate = new Date();
    //			Date weekStartDate = null;
    //			Date weekEndDate = null;
    //			DateFormat dateTimeformat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    //			DateFormat dateformat = new SimpleDateFormat("yyyy-MM-dd");
    //			DateFormat time = new SimpleDateFormat("hh:mm a");
    //			DateFormat WeekDaytimeFormat = new SimpleDateFormat("HH:mm:ss");
    //			DateFormat weekDayFormat = new SimpleDateFormat("EEEE");
    //			String weekDay = String.valueOf(weekDayFormat.format(currentDate));
    //			logger.info("**** Scheduler Started ****");
    //			List<CampaignDetRequest> campaignDetList = campaignService.getCampaignDetList();
    //			Map<String, List<ContactDetDto>> contactDetMap = campaignService.getContactDet();
    //			logger.info("**** Campaign and Contact details fetched ****");
    //			if (campaignDetList != null && !campaignDetList.isEmpty()) {
    //				logger.info("**** Campaign details not empty ****");
    //				for (CampaignDetRequest campaignDetRequest : campaignDetList) {
    //					//currentDate = new Date();
    //
    //					logger.info("New :: Contact Details Keys :"+contactDetMap.keySet().toString());
    //					logger.info("New :: Campaign ID :"+campaignDetRequest.getCampaignId());
    //
    //					//Added on 05/02/2024
    //					CampaignStatus campaignStatus=new CampaignStatus();
    //					campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
    //					boolean campStatus=campaignService.getCampaignStatus(campaignStatus);
    //					logger.info("New :: Campaign status :"+campStatus);
    //					if (campStatus) {
    //						logger.info("Campaign status is enabled . Hence Campaaign scheduler is called");
    //						if (contactDetMap != null && contactDetMap.containsKey(campaignDetRequest.getCampaignId())) {
    //							logger.info("**** Contact details contain campaign key ****");
    //							if (campaignDetRequest.getConcurrentCall() != null
    //									&& !campaignDetRequest.getConcurrentCall().isEmpty())
    //								concurrent = Integer.parseInt(campaignDetRequest.getConcurrentCall());
    //							else
    //								concurrent = 5;
    //							String campaignDateStr = campaignDetRequest.getStartDate() + " "
    //									+ campaignDetRequest.getStartTime();
    //							Date campaignStartdate = dateTimeformat.parse(campaignDateStr);
    //							Date campaignEndDate = dateTimeformat
    //									.parse(campaignDetRequest.getEndDate() + " " + campaignDetRequest.getEndTime());
    //							for (CampaignWeekDetRequest campaignWeekDetRequest : campaignDetRequest.getWeekDaysTime()) {
    //								if (weekDay.equalsIgnoreCase(campaignWeekDetRequest.getDay())) {
    //									weekStartDate = WeekDaytimeFormat.parse(campaignWeekDetRequest.getStartTime());
    //									weekEndDate = WeekDaytimeFormat.parse(campaignWeekDetRequest.getEndTime());
    //								}
    //							}
    //							List<ContactDetDto> contactDetList = contactDetMap.get(campaignDetRequest.getCampaignId());
    //							if (contactDetList != null && !contactDetList.isEmpty()) {
    //								logger.info("**** Contact details condition  ****");
    //								int i = 1, j = 1;
    //								for (ContactDetDto contactDetDto : contactDetList) {
    //									logger.info("**** inside contact details loop  ****");
    //									logger.info("**** Contact ID : ****"+contactDetDto.getContactId());
    //									isMaxAdvTime = true;
    //
    //									// Added on 13th March
    //									String dncID=campaignDetRequest.getDncId();
    //									List<String> dncContacts=campaignService.getDNSDetList(dncID);
    //									String contactNumber=contactDetDto.getContactNo();
    //									if(!(contactNumber!=null && dncContacts!=null && dncContacts.contains(contactNumber))) {
    //										Date appdate = dateTimeformat.parse(contactDetDto.getDueDate());
    //										Date appdateCallBefore = dateformat.parse(contactDetDto.getDueDate());
    //										logger.info("CampaignId: " + campaignDetRequest.getCampaignId() + "   **** outside date condition  **** "+ "  appdate:"+ appdate + " campaignStartdate :"+ campaignStartdate+ "  campaignEndDate: "+ campaignEndDate);
    //
    //										if (appdate.after(campaignStartdate) && appdate.before(campaignEndDate)) {
    //											logger.info("CampaignId: " + campaignDetRequest.getCampaignId() + "   **** inside contact details loop  **** "+"customer mobile number:"+contactDetDto.getCustomerMobileNumber()+ "  appdate:"+ appdate + " campaignStartdate :"+ campaignStartdate+ "  campaignEndDate: "+ campaignEndDate);
    //											timeDifference = appdate.getTime() - currentDate.getTime();
    //											timeDifference1 = appdateCallBefore.getDate() - currentDate.getDate();
    //
    //
    //											LocalDate start = LocalDate.of(currentDate.getYear(), (currentDate.getMonth()+1), currentDate.getDate());
    //											LocalDate end = LocalDate.of(appdateCallBefore.getYear(), (appdateCallBefore.getMonth()+1), appdateCallBefore.getDate());
    //											long dayDifference = start.until(end, ChronoUnit.DAYS);
    //
    //											logger.info("**** currentDate "+ " Year :" +currentDate.getYear()+ " Month :" + currentDate.getMonth()+ "Date :" + currentDate.getDate());
    //											logger.info("**** DueDate "+ " Year :" +appdateCallBefore.getYear()+ " Month :" + appdateCallBefore.getMonth()+ "Date :" + appdateCallBefore.getDate());
    //
    //
    //											logger.info("**** inside contact details loop  ****timeDifference: " + timeDifference +  "  Time difference1:  " + timeDifference1 + "  dayDifference:" + dayDifference + "  currentDate: " + currentDate  +
    //													"**** inside contact details loop  ****  CampaignId:  " + campaignDetRequest.getCampaignId() + "  CallBefore:" + campaignDetRequest.getCallBefore() + "  CampaignName: " + campaignDetRequest.getCampaignName()  );
    //											logger.info("New ::  call Before ="+campaignDetRequest.getCallBefore());
    //
    //											if (dayDifference == Integer.parseInt(campaignDetRequest.getCallBefore())) {
    //												if ("0".equalsIgnoreCase(campaignDetRequest.getCallBefore())) {
    //													long minutesDifference = TimeUnit.MILLISECONDS.toMinutes(timeDifference);
    //													String[] hourMin = campaignDetRequest.getMaxAdvNotice().split(":");
    //													long minutes = (Integer.parseInt(hourMin[0]) * 60)
    //															+ Integer.parseInt(hourMin[1]);
    //													logger.info("CampaignId: " + campaignDetRequest.getCampaignId() + "   **** minutesDifference :"+  minutesDifference + " contact details loop  **** minutes:"+ minutes);
    //													if (minutesDifference < minutes) {
    //														isMaxAdvTime = false;
    //													}
    //												}
    //												logger.info("CampaignId: " + campaignDetRequest.getCampaignId() + "   **** isMaxAdvTime :"+  isMaxAdvTime + " contact details loop  **** appdate:"+ appdate + " campaignStartdate :"+ campaignStartdate+ "  campaignEndDate: "+ campaignEndDate);
    //												if (isMaxAdvTime) {
    //													currentDate = new Date(); //Code added by SK Praveen Kumar for bug fix
    //
    //													logger.info("New :: Week Start Date :"+weekStartDate);
    //													logger.info("New :: Week End Date :"+weekEndDate);
    //													logger.info("New :: Currend Date :"+currentDate);
    //													if (WeekDaytimeFormat.parse(WeekDaytimeFormat.format(currentDate))
    //															.after(weekStartDate)
    //															&& WeekDaytimeFormat.parse(WeekDaytimeFormat.format(currentDate))
    //															.before(weekEndDate)) {
    //														logger.info("CampaignId: " + campaignDetRequest.getCampaignId() + "    **** WeekDaytimeFormat weekEndDate:"+  weekEndDate + " contact details loop  **** appdate:"+ appdate + " campaignStartdate :"+ campaignStartdate+ "  campaignEndDate: "+ campaignEndDate);
    //														if (contactDetDto.getCallRetryCount() != null && (Integer
    //																.parseInt(contactDetDto.getCallRetryCount()) <= Integer
    //																.parseInt(campaignDetRequest.getRetryCount()))) {
    //															Date updateddate = dateTimeformat
    //																	.parse(contactDetDto.getUpdatedDate());
    //															retryDifference = TimeUnit.MILLISECONDS
    //																	.toMinutes(currentDate.getTime() - updateddate.getTime());
    //															if ("New".equalsIgnoreCase(contactDetDto.getCallStatus())
    //																	|| retryDifference > Integer
    //																	.parseInt(campaignDetRequest.getRetryDelay())) {
    //																logger.info(
    //																		"**** All Conditions are satisfied going to make call For the contact ID : "+contactDetDto.getContactId()+"****");
    //																Date dueDate = dateTimeformat.parse(contactDetDto.getDueDate());
    //																Long dueUnixTime = dueDate.getTime() / 1000;
    //																Runnable obj1 = () -> {
    //
    //																	logger.info(
    //																			"**** Inside Thread API Thread API request****" );
    //
    //
    //																	Unirest.setTimeouts(0, 0);
    //																	try {
    //																		ContactDetDto dummycontact = new ContactDetDto();
    //																		dummycontact.setCampaignId(contactDetDto.getCampaignId());
    //																		dummycontact.setCampaignName(contactDetDto.getCustomerMobileNumber());
    //																		dummycontact.setContactNo(Long.toString(dueUnixTime));
    //																		dummycontact.setAppointmentDate(contactDetDto.getDueDate());
    //																		dummycontact.setCallStatus(contactDetDto.getContactId());
    //																		campaignService.createDummyContact(dummycontact);
    //
    //																		logger.info("*************Dummy Contact*********");
    //																		logger.info("*************Contact ID : *********"+contactDetDto.getContactId());
    //																		logger.info("campaignId"+dummycontact.getCampaignId());
    //																		logger.info("getCustomerMobileNumber"+ dummycontact.getCampaignName());
    //																		logger.info("language"+dummycontact.getLanguage());
    //																		logger.info("UnixTime"+ dummycontact.getContactNo());
    //																		logger.info("DueDate"+ dummycontact.getAppointmentDate());
    //																		logger.info("ContactId"+ dummycontact.getCallStatus());
    //
    //
    //
    //																		String request = "{\r\n    \"outcallerid\": \"044288407\",\r\n    \"siptrunk\": \"Avaya\",\r\n  "
    //																				+ "  \"phone\": \""+contactDetDto.getCustomerMobileNumber()+"\",\r\n   "
    //																				+ "  \"productid\": \""+contactDetDto.getProductID()+"\",\r\n   "
    //																				+ " \"language\": \""+contactDetDto.getMinPayment()+"\",\r\n    "
    //																				+"\",\r\n    \"dialplan\": \"\"nas-neuro\",\r\n "
    //																				+ " \"actionid\": \""+contactDetDto.getContactId()+"\"\r\n}";
    //																		logger.info(request);
    //
    //
    //
    //																		HttpResponse<String> response = Unirest.post(callApiAutoCall)
    //																				.header("Content-Type", "application/json")
    //																				.body("{\r\n    \"outcallerid\": \"044288407\",\r\n    \"siptrunk\": \"Avaya\",\r\n  "
    //																						+ "  \"phone\": \""+contactDetDto.getCustomerMobileNumber()+"\",\r\n   "
    //																						+ "  \"productid\": \""+contactDetDto.getProductID()+"\",\r\n   "
    //																						+ " \"language\": \""+contactDetDto.getMinPayment()+"\",\r\n    "
    //																						+ "  \"unixtime\": \""+dueUnixTime+"\",\r\n    \"timezone\": \"GST\",\r\n    \"dialplan\": \"nas-neuro\",\r\n   "
    //																						+ " \"actionid\": \""+contactDetDto.getContactId()+"\"\r\n}")
    //																				.asString();
    //																		logger.info(
    //																				"**** Inside Thread API Thread API response****" );
    //																		logger.info(response.getBody());
    //
    //																	} catch (UnirestException e1) {
    //																		logger.info(
    //																				"**** Inside Exception clause API Thread API ****" );
    //																		logger.error(e1.getMessage());
    //																		// TODO Auto-generated catch block
    //																		e1.printStackTrace();
    //																	}
    //
    //
    //																	logger.info("Request Success");
    //																	CloseableHttpClient httpclient = HttpClients
    //																			.createDefault();
    //																	HttpPost httppost = new HttpPost(callApiAutoCall);
    //																	List<NameValuePair> nvps = new ArrayList<NameValuePair>();
    //																	nvps.add(new BasicNameValuePair("outcallerid", "044288407"));
    //																	nvps.add(new BasicNameValuePair("siptrunk", "Avaya"));
    //																	nvps.add(new BasicNameValuePair("phone", contactDetDto.getCustomerMobileNumber()));
    //																	nvps.add(new BasicNameValuePair("language", contactDetDto.getLanguage()));
    //																	nvps.add(new BasicNameValuePair("productID", contactDetDto.getProductID()));
    //																	nvps.add(new BasicNameValuePair("unixtime", "1695454737"));
    //																	nvps.add(new BasicNameValuePair("timezone", "GST"));
    //																	nvps.add(new BasicNameValuePair("dialplan", "nas-neuro"));
    //																	long number = (long) Math.floor(Math.random() * 9_000_000_000L) + 1_000_000_000L;
    //																	nvps.add(new BasicNameValuePair("actionid", contactDetDto.getContactId()));
    //																	for (NameValuePair name : nvps) {
    //																		logger.info("**** Call Request Parameters executeFailureAutoCalls****");
    //																		logger.info("Name value pair :"+ name.getValue());
    //																	}
    //
    //																	try {
    //																		httppost.setEntity(
    //																				new UrlEncodedFormEntity(nvps, HTTP.UTF_8));
    //																	} catch (UnsupportedEncodingException e) {
    //																		e.printStackTrace();
    //																	}
    //																	/*
    //																	 * HttpResponse httpresponse; try { httpresponse =
    //																	 * httpclient.execute(httppost); logger.
    //																	 * info("**** Call made successfully for below details executeFailureAutoCalls****"
    //																	 * ); logger.info("custphone===== " +
    //																	 * contactDetDto.getCampaignName());
    //																	 * logger.info("docname===== " +
    //																	 * contactDetDto.getDueDate()); logger.info("docname===== "
    //																	 * + contactDetDto.getLastFourDigits());
    //																	 * logger.info("docname===== " +
    //																	 * contactDetDto.getMinPayment());
    //																	 * logger.info("docname===== " +
    //																	 * contactDetDto.getCustomerMobileNumber());
    //																	 * logger.info("docname===== " +
    //																	 * contactDetDto.getCallStatus());
    //																	 * logger.info("docname===== " +
    //																	 * contactDetDto.getTotalDue()); logger.info(
    //																	 * "Time for " + System.currentTimeMillis() + " : " +
    //																	 * contactDetDto.getCustomerMobileNumber()); Scanner sc =
    //																	 * new Scanner( httpresponse.getEntity().getContent());
    //																	 * logger.info(httpresponse.getEntity().getContent()
    //																	 * .toString()); while (sc.hasNext()) {
    //																	 * logger.info("***Call response***");
    //																	 * logger.info(sc.nextLine()); } } catch (IOException e) {
    //																	 * e.printStackTrace(); }
    //																	 *
    //																	 * try { httpclient.close(); } catch (IOException e) {
    //																	 * e.printStackTrace(); }
    //																	 */
    //																};
    //																//														updateCallDet(i, contactDetDto.getContactId(),
    //																//																contactDetDto.getCallRetryCount());
    //
    //																Thread t = new Thread(obj1);
    //																logger.info("New :: Thread Started :");
    //																logger.info("New :: Concurrent Value :"+concurrent);
    //																t.start();
    //																if (j > concurrent) {
    //																	logger.info("New :: Thread is going to Sleep");
    //																	Thread.sleep(25000 * concurrent);
    //																	logger.info("New :: Thread Resumed");
    //																	j = 0;
    //																}
    //																i++;
    //																j++;
    //															}else {
    //																logger.info("New :: contact details status is either not new or retry difference is greater than campaing retry difference for the contact ID : "+contactDetDto.getContactId());
    //																logger.info("New :: contact details status :"+contactDetDto.getCallStatus()+" :: Campaign Retry  :"+ campaignDetRequest.getRetryCount()+" Retry Difference :"+retryDifference);
    //															}
    //														}
    //													}
    //												}
    //											}
    //										}
    //									}else {
    //										logger.info("Contact is in DNC list, Hence not invoking campaign API");
    //									}
    //								}
    //							}
    //						}
    //					}
    //					else
    //					{
    //						logger.info("New :: Campaign Status is not true. Hence campaign API scheduler is not invoked");
    //					}
    //				}
    //			}
    //		}
    //		//		catch (MalformedURLException e) {
    //		//			e.printStackTrace();
    //		//		} catch (IOException e) {
    //		//			e.printStackTrace();
    //		//		}
    //		catch (Exception e) {
    //			logger.info("Error Occured in call Making due to : " + e.getMessage());
    //			e.printStackTrace();
    //		}
    //		// return null;
    //	}

    //    @Scheduled(cron = "0 0/2 * * * *")

    //    @Scheduled(cron = "0/5 * * * * *")
    //    public void test(){
    //        List<String> list = new ArrayList<>();
    //
    //        // Add elements to the list
    //        list.add("1");
    //        list.add("2");
    //        list.add("3");
    //
    //        // Output a message to the console
    //        Iterator<String> it = list.iterator();
    //        while (it.hasNext()) {
    //            String value = it.next();
    //            if ("2".equals(value)) {
    //                // Direct removal using iterator is not supported in CopyOnWriteArrayList
    //                list.remove("2");
    //            }
    //        }
    //
    //        // Print the list and a message
    //        System.out.println(list); // Should not contain "2"
    //        System.out.println("Modified list in scheduler using CopyOnWriteArrayList");
    //    }


    //CBM 1.1

//    @Scheduled(cron = "${scheduling.job.cron}")
//    @PostMapping("/httpurl")
//    public void scheduledAPIInvoker() {
//        // if (expireDate != null || !expireDate.toString().isEmpty()) {
//        // if (expireDate.equals(LocalDate.now()) ||
//        // expireDate.isBefore(LocalDate.now())) {
//        // logger.info("License Key has expired, Date: " + expireDate);
//        // } else {
//        try {
//            int concurrent;
//            int availAgentCount;
//            int val;
//            long timeDifference = 0;
//            long timeDifference1 = 0;
//            long retryDifference = 0;
//            boolean isMaxAdvTime = true;
//            Date currentDate = new Date();
//            Date weekStartDate = null;
//            Date weekEndDate = null;
//            Date weekStartDate1 = null;
//            Date weekEndDate1 = null;
//            LocalDate date = null;
//            DateFormat dateTimeformat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
//            DateFormat dateformat = new SimpleDateFormat("yyyy-MM-dd");
//            DateFormat time = new SimpleDateFormat("hh:mm a");
//            DateFormat WeekDaytimeFormat = new SimpleDateFormat("HH:mm:ss");
//            DateFormat weekDayFormat = new SimpleDateFormat("EEEE");
//            String weekDay = String.valueOf(weekDayFormat.format(currentDate));
//            logger.info("**** Dialer Scheduler Started ****");
//            //Only active = 1
//            List<CampaignDetRequest> campaignDetList = campaignService.getCampaignDetActiveStatus();
////            Map<String, List<SurveyContactDetDto>> surveyContactDet = campaignService.getSurveyContDet();
//            logger.info("**** Campaign and Contact details fetched ****");
//            String tenantId = "tenant001";
//            
//            if (campaignDetList != null && !campaignDetList.isEmpty()) {
//                logger.info("**** Campaign details not empty ****");
//                for (CampaignDetRequest campaignDetRequest : campaignDetList) {
//                    String value = getExpireDate(tenantId);
//                    logger.info("Expire date " + value);
//                    if (!value.isEmpty() && value != null) {
//                        date = LocalDate.parse(Objects.requireNonNull(value));
//                    }
//                    if (date.isEqual(LocalDate.now()) || date.isBefore(LocalDate.now())) {
//                        logger.info("License Key has expired and, Date : " + date);
//                    } else {
////                        logger.info("New :: Contact Details Keys :" + surveyContactDet.keySet().toString());
////                        CampaignStatus campaignStatus = new CampaignStatus();
////                        campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
////                        boolean campStatus = campaignService.getCampaignStatus(campaignStatus);
//                        boolean campStatus = campaignService.getCampaignStatus(campaignDetRequest.getCampaignId());
//                        // logger.info("New :: Campaign status :" + campStatus); boolean campStatus = campaignService.getCampaignStatus(campaignStatus);
//                        logger.info("New :: Campaign ID : {} , Campaign Status : {}", campaignDetRequest.getCampaignId(), campStatus);
//                        if (campStatus) {
//                            logger.info("Campaign status is enabled for this campaign Name : " + campaignDetRequest.getCampaignName() + ". Hence Campaign scheduler is called");
//                            String campid = campaignDetRequest.getCampaignId();
//                            /*if(campid.equalsIgnoreCase("C_64"))
//                            {
//                            	logger.info("in campaign C_58");*/
//
//                            logger.info("**** Contact details contain campaign key ****");
//
//                            if (campaignDetRequest.getConcurrentCall() != null && !campaignDetRequest.getConcurrentCall().isEmpty() && campaignDetRequest.getConcurrentCall() != "null") {
//                                concurrent = Integer.parseInt(campaignDetRequest.getConcurrentCall());
//                                logger.info("Concurrency Value for campaign Id : " + campaignDetRequest.getCampaignId() + ", Value : " + campaignDetRequest.getConcurrentCall());
//                            } else {
//                                if (getConcurrency(tenantId) != 0 || getConcurrency(tenantId) != null) {
//                                    concurrent = getConcurrency(tenantId); //
//                                    logger.info("ConCurrency Count for TenantId :" + getTenantIDfromLicense(tenantId) + ": " + concurrent);
//                                } else {
//                                    concurrent = 5;
//                                }
//                            }
//
//                            // CBM 2.0campaignDetRequest.getConcurrentCall() != null
//                            if (campaignDetRequest.getQueueName() != null && !campaignDetRequest.getQueueName().isEmpty()) {
//                                availAgentCount = campaignService.getAgentAvailableCount(campaignDetRequest);
//
//                            } else {
//                                availAgentCount = 0;
//                            }
//
//                            String campaignDateStr = campaignDetRequest.getStartDate() + " " + campaignDetRequest.getStartTime();
//                            Date campaignStartdate = dateTimeformat.parse(campaignDateStr);
//                            Date campaignEndDate = dateTimeformat.parse(campaignDetRequest.getEndDate() + " " + campaignDetRequest.getEndTime());
//                            // logger.info("Campaign DET Weeks Days Time :" +
//                            // campaignDetRequest.getWeekDaysTime().toString());
//                            String strCurrentDat = dateTimeformat.format(new Date());
//                            Date currentDat = dateTimeformat.parse(strCurrentDat);
//                            // Default campaign check
//
//                            logger.info("Default campaign set to property is :: " + defaultcampaign + " and Campaign name::" + campaignDetRequest.getCampaignName());
//                            if (((currentDat.after(campaignStartdate) || currentDat.equals(campaignStartdate)) && (currentDat.before(campaignEndDate) || currentDat.equals(campaignEndDate))) || defaultcampaign.contains(campaignDetRequest.getCampaignName())) {
//                                // campaignDetRequest.getCampaignName().contains(defaultcampaign)){
//                                logger.info("Success -default campaign list inside start and end date check :: " + defaultcampaign.contains(campaignDetRequest.getCampaignName()));
//                                if (campaignDetRequest.getWeekDaysTime() != null) {
//                                    for (CampaignWeekDetRequest campaignWeekDetRequest : campaignDetRequest.getWeekDaysTime()) {
//                                        if (weekDay.equalsIgnoreCase(campaignWeekDetRequest.getDay())) {
//                                            weekStartDate = WeekDaytimeFormat.parse(campaignWeekDetRequest.getStartTime());
//                                            weekEndDate = WeekDaytimeFormat.parse(campaignWeekDetRequest.getEndTime());
//                                        }
//                                    }
//                                    logger.info("Campaign ID : " + campaignDetRequest.getCampaignId() + ", Week Start Date :" + weekStartDate + ", Week End Date :" + weekEndDate);
//                                }
//                                // int countOfDialNo = surveyContDetList.size();
//
//                                if (campaignService.makeInprogressintoNoAnswer(campaignDetRequest.getCampaignId())) {
//                                    logger.info("Inprogress for this campaignId {} ", campaignDetRequest.getCampaignId(), " change to NO ANSWER");
//                                } else {
//                                    logger.info("No InProgress call status to change");
//                                }
//                                List<DynamicContactDetDto> scheduledList = campaignService.getDynContactscheduledList(campaignDetRequest.getCampaignId(), campaignDetRequest.getRetryCount());
//
//                                logger.info("Campaign Id : " + campaignDetRequest.getCampaignId() + ", Scheduled call list : " + scheduledList.toString());
//                                //
//                                List<DynamicContactDetDto> contactDetListRetry = campaignService.getDynContactDetRetry(campaignDetRequest.getCampaignId(), campaignDetRequest.getRetryCount());
//                                logger.info("For this Campaign Id : {}  and for retry contact Count: {}", campaignDetRequest.getCampaignId(), contactDetListRetry.size());
//                                int i = 0;
//                                int isValidCount = 0;
//                                int retryCallCount = 0;
//
//                                String dialingMode = campaignDetRequest.getDailingMode();
//                                String dialingOption = campaignDetRequest.getDailingoption();
//                                logger.info(" dialingMode and dialingOption for the campaign : " + campaignDetRequest.getCampaignId() + " is " + dialingMode + " " + dialingOption);
//                                if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("progressive") && dialingOption.equalsIgnoreCase("Agent Based")) {
//                                    logger.info("dialingMode  for the campaign : " + campaignDetRequest.getCampaignId() + " is " + dialingMode);
//
//                                    try {
//                                        if (scheduledList != null && !scheduledList.isEmpty()) {
//                                            for (DynamicContactDetDto surveyContactDetDto : scheduledList) {
//                                                logger.info("Scheduled Call List : " + scheduledList.toString());
//                                                logger.info("Remove list for Scheduled Call list : " + schedulerActionId + " ,Current ActionID : " + surveyContactDetDto.getActionId());
//                                                if (!schedulerActionId.contains(surveyContactDetDto.getActionId())) {
//                                                    boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
//                                                    if (isValid) {
//                                                        int availableAgent = campaignService.getAgentAvailableCount(campaignDetRequest);
////                                                        if (availableAgent < 0) {
//                                                        try {
//                                                            String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
//                                                            logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In isValidCount : " + isValidCount);
//                                                            logger.info("Process call API function call for list of scheduledList");
//                                                            String response = processCallApiforScheduled(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
//                                                            if (response.contains("Success")) {
//                                                                schedulerActionId.add(surveyContactDetDto.getActionId());
//                                                                if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
//                                                                    isValidCount++;
//                                                                }
//                                                            }
//                                                        } catch (Exception e) {
//                                                            logger.error("Error on process call api for Scheduled Call back " + e.getMessage());
//                                                        }
////                                                        } else {
////                                                            logger.info(
////                                                                    "Reached the maximum concurrent in-progress calls for retry list");
////                                                            break;
////                                                        }
//                                                    } else {
//                                                        logger.info("Action id is not valid conditions");
//                                                    }
//                                                }
//                                                logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
//                                            }
//                                        } else {
//                                            logger.info("Scheduled call Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
//                                            isValidCount = 0;
//                                        }
//                                    } catch (Exception e) {
//                                        logger.error("Error in Scheduled call list " + e.getMessage());
//                                    }
//                                    try {
//                                        if (contactDetListRetry != null && !contactDetListRetry.isEmpty()) {
//                                            for (DynamicContactDetDto surveyContactDetDto : contactDetListRetry) {
//                                                logger.info("Remove list for Retry list : " + remListforRetry + " ,Current ActionID : " + surveyContactDetDto.getActionId());
//                                                if (!remListforRetry.contains(surveyContactDetDto.getActionId())) {
//                                                    boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
//                                                    if (isValid) {
//                                                        int availableAgent = campaignService.getAgentAvailableCount(campaignDetRequest);
//                                                        int inprogresscount = campaignService.getinProgressCallCount(campaignDetRequest.getCampaignId());
//                                                        if (availableAgent > 0 && availableAgent > inprogresscount) {
//                                                            try {
//                                                                String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
//                                                                logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
//                                                                logger.info("Process call API function call for contactDetListRetry");
//                                                                String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
//                                                                if (response.contains("Success")) {
//                                                                    remListforRetry.add(surveyContactDetDto.getActionId());
//                                                                    if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
//                                                                        retryCallCount++;
//                                                                    }
//                                                                } else {
//                                                                    logger.info("Response from api, if not success : " + response);
//                                                                }
//                                                            } catch (Exception e) {
//                                                                logger.error("Error on process call api for retry list" + e.getMessage());
//                                                            }
//                                                        } else {
//                                                            logger.info("Reached the maximum concurrent in-progress calls for retry list");
//                                                            break;
//                                                        }
//                                                    } else {
//                                                        logger.info("Action id is not valid conditions");
//                                                    }
//                                                }
//                                                logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
//                                            }
//                                        } else {
//                                            logger.info("Retry Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
//                                            retryCallCount = 0;
//                                        }
//                                    } catch (Exception e) {
//                                        logger.error("Error in retry api process list " + e.getMessage());
//                                    }
//
//                                    try {
//
//
//                                        List<DynamicContactDetDto> surveyDynContDetList = campaignService.getDynamicContactDet(campaignDetRequest.getCampaignId());
//                                        // List<SurveyContactDetDto> surveyContDetList =
//                                        // surveyContactDet.get(campaignDetRequest.getCampaignName());
//                                        logger.info("**** To Delete Survey Contact List for the campaign : " + campaignDetRequest.getCampaignName());
//                                        if (surveyDynContDetList != null && !surveyDynContDetList.isEmpty()) {
//                                            logger.info("Total Contact: " + surveyDynContDetList.size());
//                                            for (DynamicContactDetDto surveyContactDetDto : surveyDynContDetList) {
//                                                if (!newRemList.contains(surveyContactDetDto.getActionId())) {
//                                                    logger.info("Inside the loop of list of new surveyContactDetDto  and Current Action Id  ; " + surveyContactDetDto.getActionId());
//                                                    if (surveyContactDetDto == null) {
//                                                        logger.info("Contact Detail is null");
//                                                    } else {
//                                                        boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
//                                                        isValidCount = campaignService.getinProgressCallCount(campaignDetRequest.getCampaignId());
//                                                        if (isValid) {
//                                                            int availableAgent = campaignService.getAgentAvailableCount(campaignDetRequest);
//                                                            //0307
//                                                            int inprogresscount = campaignService.getinProgressCallCount(campaignDetRequest.getCampaignId());
//                                                            if (availableAgent > 0 && availableAgent > inprogresscount) {
////                                                        if (isValid) {
////                                                            int availableAgent = campaignService.getAgentAvailableCount(
////                                                                    campaignDetRequest.getQueueName());
////
////                                                            logger.info("Agent : " + availableAgent);
////                                                            if (availableAgent > 0) {
//                                                                logger.info("All Conditions Satisfied for this ContactId : " + surveyContactDetDto.getActionId() + ", Current Call In : " + isValidCount);
//                                                                try {
//                                                                    String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
//                                                                    logger.info("Process call API function call for list of new surveyContactDetDto");
//                                                                    String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
//                                                                    if (response.contains("Success")) {
//                                                                        newRemList.add(surveyContactDetDto.getActionId());
//
//                                                                        if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
//
//                                                                        }
//
//                                                                        logger.info("Valid Count : " + isValidCount);
//                                                                    } else {
//                                                                        logger.info("Response from api, if not success : " + response);
//                                                                    }
//                                                                } catch (Exception e) {
//                                                                    logger.error("Error on process call api for new " + e.getMessage());
//                                                                }
//                                                            } else {
//                                                                logger.info("No Agent Available");
//                                                                break;
//                                                            }
//                                                        }
//                                                    }
//                                                } else {
//                                                    logger.info("Current Action Id is already in progress " + surveyContactDetDto.getActionId());
//                                                }
//                                            }
//                                        } else {
//                                            logger.info("Contact List is Null or Empty");
//                                        }
//
//                                    } catch (Exception e) {
//                                        logger.error("Error in New api process list : " + e.getMessage());
//                                    }
//                                } else if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("predictive")) {
////                                    logger.info(" dialingMode  for the campaign : " + campaignDetRequest.getCampaignId() + " is " + dialingMode);
//                                    logger.info(" dialingMode  for the campaign : " + campaignDetRequest.getCampaignId() + " is " + dialingMode);
//                                    List<DynamicContactDetDto> surveyContDetListPred = campaignService.getDynamicContactDet(campaignDetRequest.getCampaignId());
//                                    List<DynamicContactDetDto> contactDetListRetryPred = campaignService.getDynContactDetRetry(campaignDetRequest.getCampaignId(), campaignDetRequest.getRetryCount());
//
//                                    /** Added Newly */
//                                    {
//                                        int numberOfCalls = 0;
//                                        int pacing = 0;
//                                        int availableAgent = campaignService.getAgentAvailableCount(campaignDetRequest);
//                                        if (availableAgent > 0) {
//                                            if (dialingOption != null && dialingOption.contains(":")) {
//                                                String[] arrCalls = dialingOption.split(":");
//                                                if (arrCalls.length > 1) {
//                                                    pacing = Integer.parseInt(arrCalls[1]);
//                                                    logger.info("number of calls ratio :" + pacing);
//                                                } else {
//                                                    pacing = 1;
//                                                    logger.info("Dialing Option ratio value is incorrect from UI, Hence setting default value as 1");
//                                                }
//                                            } else {
//                                                logger.info("Dialing Option value is incorrect from UI, Hence setting default value as 1");
//                                                pacing = 1;
//                                            }
//                                            int inProgressCallCount = campaignService.getinProgressCallCount(campaignDetRequest.getCampaignId());
//                                            logger.info("Available Agent in Predictive :" + availableAgent);
//                                            logger.info("pacing count :" + pacing);
//                                            logger.info("In Progress Call Count :" + inProgressCallCount);
//
//                                            numberOfCalls = (availableAgent * pacing) - inProgressCallCount;
//                                            //concurrent=10;
//                                            logger.info("no of call to initiate based on available agent and in progress count:: " + numberOfCalls);
//                                            logger.info("concurrency count :: " + concurrent);
//                                            /*
//                                             * if(numberOfCalls>concurrent) { numberOfCalls=concurrent; logger.
//                                             * info("no of call count is greater then concurrency. hence setting no of call count to concurrency count"
//                                             * ); logger.info("num of call initiated based on concurrency is :: "
//                                             * +numberOfCalls); }
//                                             */
//
//                                            try {
//                                                if (contactDetListRetryPred != null && !contactDetListRetryPred.isEmpty()) {
//                                                    for (DynamicContactDetDto surveyContactDetDto : contactDetListRetryPred) {
//                                                        if (!RemListPredictiveRetry.contains(surveyContactDetDto.getActionId())) {
//                                                            boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
//                                                            if (isValid) {
//                                                                if (numberOfCalls > 0) {
//                                                                    try {
//                                                                        String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
//
//                                                                        logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
//                                                                        logger.info("Process call API function call for list of contactDetListRetryPred");
//                                                                        String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
//                                                                        if (response.contains("Success")) {
//                                                                            RemListPredictiveRetry.add(surveyContactDetDto.getActionId());
//                                                                            numberOfCalls--;
//                                                                            if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
//                                                                                logger.info("Action ID :" + surveyContactDetDto.getActionId() + " status updated as In Progress in the  DB");
//                                                                                retryCallCount++;
//                                                                            }
//                                                                        } else {
//                                                                            logger.info("Response from api, if not success : " + response);
//                                                                        }
//                                                                    } catch (Exception e) {
//                                                                        logger.error("Error on process call api for retry" + e.getMessage());
//                                                                    }
//                                                                } else {
//                                                                    logger.info("Reached the max limit of Available agent * pacing, Hence breaking the loop");
//                                                                    break;
//                                                                }
//                                                            } else {
//                                                                logger.info("Action id is not valid conditions");
//                                                            }
//                                                        } else {
//                                                            logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
//                                                        }
//                                                    }
//                                                } else {
//                                                    logger.info("Retry Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
//                                                    retryCallCount = 0;
//                                                }
//
//                                                if (surveyContDetListPred != null && !surveyContDetListPred.isEmpty()) {
//                                                    for (DynamicContactDetDto surveyContactDetDto : surveyContDetListPred) {
//                                                        if (!newRemListPredictive.contains(surveyContactDetDto.getActionId())) {
//                                                            boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
//                                                            if (isValid) {
//                                                                if (numberOfCalls > 0) {
//                                                                    try {
//                                                                        String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
//
//                                                                        logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
//                                                                        logger.info("Process call API function call for list of surveyContDetListPred");
//                                                                        String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
//                                                                        if (response.contains("Success")) {
//                                                                            newRemListPredictive.add(surveyContactDetDto.getActionId());
//                                                                            numberOfCalls--;
//                                                                            if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
//                                                                                logger.info("Action ID :" + surveyContactDetDto.getActionId() + " status updated as In Progress in the  DB");
//                                                                            }
//                                                                        } else {
//                                                                            logger.info("Response from api, if not success : " + response);
//                                                                        }
//                                                                    } catch (Exception e) {
//                                                                        logger.error("Error on process call api for new " + e.getMessage());
//                                                                    }
//                                                                } else {
//                                                                    logger.info("Reached the max limit of Available agent * pacing, Hence breaking the loop");
//                                                                    break;
//                                                                }
//                                                            } else {
//                                                                logger.info("Action id is not valid conditions");
//                                                            }
//                                                        } else {
//                                                            logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
//                                                        }
//                                                    }
//                                                } else {
//                                                    logger.info("Predictive Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
//                                                    retryCallCount = 0;
//                                                }
//                                            } catch (Exception e) {
//                                                logger.error("Error in retry api process list " + e.getMessage());
//                                            }
//                                        } else {
//                                            logger.info("Available agent is zero, Hence breaking the loop");
////                                            break;
//                                        }
//                                    }
//                                    /** Old
//                                     try {
//                                     int numberOfCalls = 0;
//                                     int pacing = 0;
//                                     int availableAgent = campaignService.getAgentAvailableCount(campaignDetRequest.getQueueName());
//
//                                     if (availableAgent > 0) {
//                                     if (dialingOption != null && dialingOption.contains(":")) {
//                                     String[] arrCalls = dialingOption.split(":");
//                                     if (arrCalls.length > 1) {
//                                     pacing = Integer.parseInt(arrCalls[1]);
//                                     logger.info("number of calls ratio :" + pacing);
//                                     } else {
//                                     pacing = 1;
//                                     logger.info("Dialing Option ratio value is incorrect from UI, Hence setting default value as 1");
//                                     }
//                                     } else {
//                                     logger.info("Dialing Option value is incorrect from UI, Hence setting default value as 1");
//                                     pacing = 1;
//                                     }
//                                     int inProgressCallCount = campaignService.getinProgressCallCount(campaignDetRequest.getCampaignId());
//                                     logger.info("Available Agent in Predictive :" + availableAgent);
//                                     logger.info("pacing count :" + pacing);
//                                     logger.info("In Progress Call Count :" + inProgressCallCount);
//
//                                     numberOfCalls = (availableAgent * pacing) - inProgressCallCount;
//                                     //concurrent=10;
//                                     logger.info("no of call to initiate based on available agent and in progress count:: "+numberOfCalls);
//                                     logger.info("concurrency count :: "+concurrent);
//                                     if(numberOfCalls>concurrent)
//                                     {
//                                     numberOfCalls=concurrent;
//                                     logger.info("no of call count is greater then concurrency. hence setting no of call count to concurrency count");
//                                     logger.info("num of call initiated based on concurrency is :: "+numberOfCalls);
//                                     }
//                                     if (surveyContDetListPred != null && !surveyContDetListPred.isEmpty()) {
//                                     for (DynamicContactDetDto surveyContactDetDto : surveyContDetListPred) {
//                                     if (!newRemListPredictive.contains(surveyContactDetDto.getActionId())) {
//                                     boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
//                                     if (isValid) {
//                                     if (numberOfCalls > 0) {
//                                     try {
//                                     String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
//
//                                     logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
//                                     String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
//                                     if (response.contains("Success")) {
//                                     newRemListPredictive.add(surveyContactDetDto.getActionId());
//                                     numberOfCalls--;
//                                     if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
//                                     logger.info("Action ID :" + surveyContactDetDto.getActionId() + " status updated as In Progress in the  DB");
//                                     }
//                                     }
//                                     } catch (Exception e) {
//                                     logger.error("Error on process call api " + e.getMessage());
//                                     }
//                                     } else {
//                                     logger.info("Reached the max limit of Available agent * pacing, Hence breaking the loop");
//                                     break;
//                                     }
//                                     } else {
//                                     logger.info("Action id is not valid conditions");
//                                     }
//                                     }
//
//                                     else {
//                                     logger.info("Current Action ID is already in Inprogress : " +
//                                     surveyContactDetDto.getActionId()); }
//                                     }
//                                     } else {
//                                     logger.info("Retry Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
//                                     retryCallCount = 0;
//                                     }
//                                     } else {
//                                     logger.info("Available agent is zero, Hence breaking the loop");
//                                     break;
//                                     }
//                                     } catch (Exception e) {
//                                     StringWriter str = new StringWriter();
//                                     e.printStackTrace(new PrintWriter(str));
//                                     logger.error("Error in retry api process list " + str.toString());
//                                     }
//
//                                     */
//
//
////                                    ----------------
//                                } else {
//                                    try {
//                                        if (contactDetListRetry != null && !contactDetListRetry.isEmpty()) {
//                                            for (DynamicContactDetDto surveyContactDetDto : contactDetListRetry) {
//                                                logger.info("Remove list for Retry list : " + remListforRetry + " ,Current ActionID : " + surveyContactDetDto.getActionId());
//                                                if (!remListforRetry.contains(surveyContactDetDto.getActionId())) {
//                                                    boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
//                                                    // logger.info("ValidContact is checked in retry list");
//                                                    retryCallCount = campaignService.getinProgressCallCount(campaignDetRequest.getCampaignId());
//                                                    if (isValid) {
//                                                        if (retryCallCount < concurrent) {
//                                                            String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
//                                                            try {
//                                                                logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
//                                                                logger.info("Process call API function call for list of contactDetListRetry");
//                                                                String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
//                                                                if (response.contains("Success")) {
//                                                                    remListforRetry.add(surveyContactDetDto.getActionId());
//                                                                    if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
//                                                                        retryCallCount++;
//                                                                    }
//                                                                } else {
//                                                                    logger.info("Response from api, if not success : " + response);
//                                                                }
//                                                            } catch (Exception e) {
//                                                                logger.error("Error on process call api retry" + e.getMessage());
//                                                            }
//                                                        } else {
//                                                            logger.info("Reached the maximum concurrent in-progress calls for retry list");
//                                                            break;
//                                                        }
//                                                    } else {
//                                                        logger.info("Action id is not valid conditions");
//                                                    }
//                                                }
//                                                logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
//                                            }
//                                        } else {
//                                            logger.info("Retry Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
//                                            retryCallCount = 0;
//                                        }
//                                    } catch (Exception e) {
//                                        logger.error("Error in retry api process list " + e.getMessage());
//                                    }
//
//                                    try {
//                                        List<DynamicContactDetDto> surveyContDetList = campaignService.getDynamicContactDet(campaignDetRequest.getCampaignId());
//                                        logger.info("**** To Delete Survey Contact List for the campaign : " + campaignDetRequest.getCampaignName());
//                                        if (surveyContDetList != null && !surveyContDetList.isEmpty()) {
//                                            logger.info("Total Contact: " + surveyContDetList.size());
//                                            for (DynamicContactDetDto surveyContactDetDto : surveyContDetList) {
//                                                if (!newRemList.contains(surveyContactDetDto.getActionId())) {
//                                                    logger.info("Inside the loop of list of new surveyContactDetDto  and Current Action Id  ; " + surveyContactDetDto.getActionId());
//                                                    if (surveyContactDetDto == null) {
//                                                        logger.info("Contact Detail is null");
//                                                    } else {
//                                                        boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
//                                                        isValidCount = campaignService.getinProgressCallCount(campaignDetRequest.getCampaignId());
//                                                        if (isValid) {
//                                                            if (isValidCount != concurrent && isValidCount < concurrent) {
//                                                                logger.info("All Conditions Satisfied for this ContactId : " + surveyContactDetDto.getActionId() + ", Current Call In : " + isValidCount);
//                                                                try {
//                                                                    String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
//                                                                    logger.info("Process call API function call for list of surveyContDetList");
//                                                                    String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
//                                                                    if (response.contains("Success")) {
//                                                                        newRemList.add(surveyContactDetDto.getActionId());
//                                                                        if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
//                                                                            isValidCount++;
//                                                                            // if
//                                                                            // (campaignService.checkContactIsHangUp(surveyContactDetDto.getActionId(),
//                                                                            // surveyContactDetDto.getPhone())) {
//                                                                        }
//                                                                        logger.info("Valid Count : " + isValidCount);
//                                                                    } else {
//                                                                        logger.info("Response from api, if not success : " + response);
//                                                                    }
//                                                                    // }
//                                                                } catch (Exception e) {
//                                                                    logger.error("Error on process call api for new " + e.getMessage());
//                                                                }
//                                                            } else {
//                                                                logger.info("Reached the maximum concurrent in-progress calls. for new list");
//                                                                break;
//                                                            }
//                                                        }
//                                                    }
//                                                } else {
//                                                    logger.info("Current Action Id is already in progress " + surveyContactDetDto.getActionId());
//                                                }
//                                            }
//                                        } else {
//                                            logger.info("Contact List is Null or Empty");
//                                        }
//                                    } catch (Exception e) {
//                                        logger.error("Error in New api process list : " + e.getMessage());
//                                    }
//                                }
//                            } else {
//                                logger.info("Current Date ::" + currentDat + " Not falls between Campaign Start date :" + campaignStartdate + " and End Date" + campaignEndDate);
//                            }
//                        } else {
//                            logger.info("New :: Campaign Status is not true. Hence campaign API scheduler is not invoked");
//                        }
//                        //remove it
//                        //}
//                    }
//                }
//
//
//            } else {
//                logger.info("Campaign List Is Null ");
//            }
//        } catch (ParseException ex) {
//
//            throw new RuntimeException(ex);
//        }
//    }

    @GetMapping("/getC")
    public List<CampaignDetRequest> getall() {
        return campaignService.getCampaignDetActiveStatus_T();
    }

   //today
 @Scheduled(cron = "${scheduling.job.cron}")
    @PostMapping("/httpurl")
    public void scheduledAPIInvoker_T() {
        // if (expireDate != null || !expireDate.toString().isEmpty()) {
        // if (expireDate.equals(LocalDate.now()) ||
        // expireDate.isBefore(LocalDate.now())) {
        // logger.info("License Key has expired, Date: " + expireDate);
        // } else {
        try {
            int concurrent;
            int availAgentCount;
            int val;
            long timeDifference = 0;
            long timeDifference1 = 0;
            long retryDifference = 0;
            boolean isMaxAdvTime = true;
            Date currentDate = new Date();
            Date weekStartDate = null;
            Date weekEndDate = null;
            Date weekStartDate1 = null;
            Date weekEndDate1 = null;
            LocalDate date = null;
            DateFormat dateTimeformat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            DateFormat dateformat = new SimpleDateFormat("yyyy-MM-dd");
            DateFormat time = new SimpleDateFormat("hh:mm a");
            DateFormat WeekDaytimeFormat = new SimpleDateFormat("HH:mm:ss");
            DateFormat weekDayFormat = new SimpleDateFormat("EEEE");

            String weekDay = String.valueOf(weekDayFormat.format(currentDate));
            logger.info("**** Dialer Scheduler Started ****");
            //Only active = 1
            List<CampaignDetRequest> campaignDetList = campaignService.getCampaignDetActiveStatus_T();
//            Map<String, List<SurveyContactDetDto>> surveyContactDet = campaignService.getSurveyContDet();
            logger.info("**** Campaign and Contact details fetched ****");
//            String tenantId = "tenant001";

            if (campaignDetList != null && !campaignDetList.isEmpty()) {
                logger.info("**** Campaign details not empty ****");
                for (CampaignDetRequest campaignDetRequest : campaignDetList) {
                    String tenantId = campaignDetRequest.getTenantId();

//                    String timeZoneDisplay = getTimeZone(tenantId); // e.g., "(UTC +4)Dubai, United Arab Emirates"
//                    TimeZone timeZone = TimeZone.getTimeZone("Asia/Dubai"); // Default for now                    
//                    
//                    if ("(UTC +4)Dubai, United Arab Emirates".equals(timeZoneDisplay)) {
//                        timeZone = TimeZone.getTimeZone("Asia/Dubai");
//                    }
//                    
//                    DateFormat dateTimeformat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
//                    dateTimeformat.setTimeZone(timeZone);
//
//                    DateFormat dateformat = new SimpleDateFormat("yyyy-MM-dd");
//                    dateformat.setTimeZone(timeZone);
//
//                    DateFormat time = new SimpleDateFormat("hh:mm a");
//                    time.setTimeZone(timeZone);
//
//                    DateFormat WeekDaytimeFormat = new SimpleDateFormat("HH:mm:ss");
//                    WeekDaytimeFormat.setTimeZone(timeZone);
//
//                    DateFormat weekDayFormat = new SimpleDateFormat("EEEE");
//                    weekDayFormat.setTimeZone(timeZone);
//
//                    String weekDay =String.valueOf( weekDayFormat.format(currentDate));


                    logger.info("Tenant: {} | Timezone: {} | Current Weekday: {}", tenantId, weekDay);

                    if (tenantId == null || tenantId.trim().isEmpty()) {
                        logger.warn("Missing tenantId for campaign: " + campaignDetRequest.getCampaignId());
                        continue; // skip to next
                    }
                    String value = getExpireDate(tenantId);
                    if (value != null && !value.isEmpty()) {
                        date = LocalDate.parse(value);
                    }
                    logger.info("Expire date " + value);
                    if (value != null && !value.isEmpty()) {
                        date = LocalDate.parse(Objects.requireNonNull(value));
                    }
                    if (date != null && (date.isEqual(LocalDate.now()) || date.isBefore(LocalDate.now()))) {
                        logger.info("License Key has expired and, Date : " + date);
                    } else {
//                        logger.info("New :: Contact Details Keys :" + surveyContactDet.keySet().toString());
//                        CampaignStatus campaignStatus = new CampaignStatus();
//                        campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
//                        boolean campStatus = campaignService.getCampaignStatus(campaignStatus);
                        boolean campStatus = campaignService.getCampaignStatus_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                        // logger.info("New :: Campaign status :" + campStatus); boolean campStatus = campaignService.getCampaignStatus(campaignStatus);
                        logger.info("New :: Campaign ID : {} ,Tenant ID:{}, Campaign Status : {}", campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), campStatus);
                        if (campStatus) {
                            logger.info("Campaign status is enabled for this campaign Name : " + campaignDetRequest.getCampaignName() + " and Tenant Id" + campaignDetRequest.getTenantId() + ". Hence Campaign scheduler is called");
                            String campid = campaignDetRequest.getCampaignId();
                            /*if(campid.equalsIgnoreCase("C_64"))
                            {
                            	logger.info("in campaign C_58");*/

                            logger.info("**** Contact details contain campaign key ****");

                            if (campaignDetRequest.getConcurrentCall() != null && !campaignDetRequest.getConcurrentCall().isEmpty() && campaignDetRequest.getConcurrentCall() != "null") {
                                concurrent = Integer.parseInt(campaignDetRequest.getConcurrentCall());
                                logger.info("Concurrency Value for campaign Id : " + campaignDetRequest.getCampaignId() + ", Value : " + campaignDetRequest.getConcurrentCall());
                            } else {
                                if (getConcurrency(tenantId) != 0 || getConcurrency(tenantId) != null) {
                                    concurrent = getConcurrency(tenantId); //
                                    logger.info("ConCurrency Count for TenantId :" + getTenantIDfromLicense(tenantId) + ": " + concurrent);
                                } else {
                                    concurrent = 5;
                                }
                            }

                            // CBM 2.0campaignDetRequest.getConcurrentCall() != null
                            if (campaignDetRequest.getQueueName() != null && !campaignDetRequest.getQueueName().isEmpty()) {
                                availAgentCount = campaignService.getAgentAvailableCount_T(campaignDetRequest);
                            } else {
                                availAgentCount = 0;
                            }

                            String campaignDateStr = campaignDetRequest.getStartDate() + " " + campaignDetRequest.getStartTime();
                            Date campaignStartdate = dateTimeformat.parse(campaignDateStr);
                            Date campaignEndDate = dateTimeformat.parse(campaignDetRequest.getEndDate() + " " + campaignDetRequest.getEndTime());
                            // logger.info("Campaign DET Weeks Days Time :" +
                            // campaignDetRequest.getWeekDaysTime().toString());
                            String strCurrentDat = dateTimeformat.format(new Date());
//                            String strCurrentDat = dateTimeformat.format(currentDate);

                            Date currentDat = dateTimeformat.parse(strCurrentDat);
                            String today = LocalDate.now().getDayOfWeek().name();
                            // Default campaign check

                            logger.info("Default campaign set to property is :: " + defaultcampaign + " and Campaign name::" + campaignDetRequest.getCampaignName());
                            if (((currentDat.after(campaignStartdate) || currentDat.equals(campaignStartdate)) && (currentDat.before(campaignEndDate) || currentDat.equals(campaignEndDate))) || defaultcampaign.contains(campaignDetRequest.getCampaignName())) {
                                // campaignDetRequest.getCampaignName().contains(defaultcampaign)){

                                logger.info("Success -default campaign list inside start and end date check :: " + defaultcampaign.contains(campaignDetRequest.getCampaignName()));
                                if (campaignDetRequest.getWeekDaysTime() != null) {
                                    for (CampaignWeekDetRequest campaignWeekDetRequest : campaignDetRequest.getWeekDaysTime()) {
                                        System.out.println("Request: " + campaignWeekDetRequest);
                                        System.out.println("StartTime: " + campaignWeekDetRequest.getStartTime());
                                        System.out.println("EndTime: " + campaignWeekDetRequest.getEndTime());

                                        logger.info("Campaign Week Day Request: {}", campaignWeekDetRequest);
                                        logger.info("Start Time: {}", campaignWeekDetRequest.getStartTime());
                                        logger.info("End Time: {}", campaignWeekDetRequest.getEndTime());

                                        String configDay = campaignWeekDetRequest.getDay();
                                        if (weekDay.equalsIgnoreCase(campaignWeekDetRequest.getDay())) {
                                            weekStartDate = WeekDaytimeFormat.parse(campaignWeekDetRequest.getStartTime());
                                            weekEndDate = WeekDaytimeFormat.parse(campaignWeekDetRequest.getEndTime());
                                        }
//                                    	 if ("1".equals(campaignWeekDetRequest.getActive()) &&
//                                    		        today.equalsIgnoreCase(configDay != null ? configDay.trim().toUpperCase() : "")) {
//
//                                    		        String startTimeStr = campaignWeekDetRequest.getStartTime();
//                                    		        String endTimeStr = campaignWeekDetRequest.getEndTime();
//
//                                    		        if (startTimeStr != null && !startTimeStr.isEmpty() &&
//                                    		            endTimeStr != null && !endTimeStr.isEmpty()) {
//                                    		            try {
//                                    		                weekStartDate = WeekDaytimeFormat.parse(startTimeStr);
//                                    		                weekEndDate = WeekDaytimeFormat.parse(endTimeStr);
//                                    		            } catch (ParseException e) {
//                                    		                logger.error("Failed to parse time for campaign {} on day {}: {}", campaignDetRequest.getCampaignId(), today, e.getMessage());
//                                    		            }
//                                    		        } else {
//                                    		            logger.warn("Empty startTime or endTime for campaign {} on day {}", campaignDetRequest.getCampaignId(), today);
//                                    		        }
//                                    	}
                                    }
                                    logger.info("Campaign ID : " + campaignDetRequest.getCampaignId() + ", Week Start Date :" + weekStartDate + ", Week End Date :" + weekEndDate);
                                }
                                // int countOfDialNo = surveyContDetList.size();

                                if (campaignService.makeInprogressintoNoAnswer_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId())) {
                                    logger.info("Inprogress for this campaignId {} ", campaignDetRequest.getCampaignId(), " change to NO ANSWER");
                                } else {
                                    logger.info("No InProgress call status to change");
                                }
                                List<DynamicContactDetDto> scheduledList = campaignService.getDynContactscheduledList_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), campaignDetRequest.getRetryCount());

                                logger.info("Campaign Id : " + campaignDetRequest.getCampaignId() + ", Scheduled call list : " + scheduledList.toString());
                                //
                                List<DynamicContactDetDto> contactDetListRetry = campaignService.getDynContactDetRetry_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), campaignDetRequest.getRetryCount());
                                logger.info("For this Campaign Id : {}  and for retry contact Count: {}", campaignDetRequest.getCampaignId(), contactDetListRetry.size());
                                int i = 0;
                                int isValidCount = 0;
                                int retryCallCount = 0;

                                String dialingMode = campaignDetRequest.getDailingMode();
                                String dialingOption = campaignDetRequest.getDailingoption();
                                logger.info(" dialingMode and dialingOption for the campaign : " + campaignDetRequest.getCampaignId() + " is " + dialingMode + " " + dialingOption);
                                if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("progressive") && dialingOption.equalsIgnoreCase("Agent Based")) {
                                    logger.info("dialingMode  for the campaign : " + campaignDetRequest.getCampaignId() + " is " + dialingMode);

                                    try {
                                        if (scheduledList != null && !scheduledList.isEmpty()) {
                                            for (DynamicContactDetDto surveyContactDetDto : scheduledList) {
                                                logger.info("Scheduled Call List : " + scheduledList.toString());
                                                logger.info("Remove list for Scheduled Call list : " + schedulerActionId + " ,Current ActionID : " + surveyContactDetDto.getActionId());
                                                if (!schedulerActionId.contains(surveyContactDetDto.getActionId())) {
                                                    boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
                                                    if (isValid) {
//                                                        int availableAgent = campaignService.getAgentAvailableCount_T(campaignDetRequest);
//                                                        if (availableAgent < 0) {
                                                        try {
                                                            String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
                                                            logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In isValidCount : " + isValidCount);
                                                            logger.info("Process call API function call for list of scheduledList");
                                                            String response = processCallApiforScheduled(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
                                                            if (response.contains("Success")) {
                                                                schedulerActionId.add(surveyContactDetDto.getActionId());
                                                                if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
                                                                    isValidCount++;
                                                                }
                                                            } else {
                                                                if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "FAILED", uniqueID)) {
                                                                    logger.info("After update FAILED status , on Response from api, if not success : " + response);
                                                                }
                                                            }
                                                        } catch (Exception e) {
                                                            logger.error("Error on process call api for Scheduled Call back " + e.getMessage());
                                                        }
//                                                        } else {
//                                                            logger.info(
//                                                                    "Reached the maximum concurrent in-progress calls for retry list");
//                                                            break;
//                                                        }
                                                    } else {
                                                        logger.info("Action id is not valid conditions");
                                                    }
                                                }
                                                logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
                                            }
                                        } else {
                                            logger.info("Scheduled call Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
                                            isValidCount = 0;
                                        }
                                    } catch (Exception e) {
                                        logger.error("Error in Scheduled call list " + e.getMessage());
                                    }
                                    try {
                                        if (contactDetListRetry != null && !contactDetListRetry.isEmpty()) {
                                            for (DynamicContactDetDto surveyContactDetDto : contactDetListRetry) {
                                                logger.info("Remove list for Retry list : " + remListforRetry + " ,Current ActionID : " + surveyContactDetDto.getActionId());
                                                if (!remListforRetry.contains(surveyContactDetDto.getActionId())) {
                                                    boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
                                                    if (isValid) {
                                                        int availableAgent = campaignService.getAgentAvailableCount_T(campaignDetRequest);
                                                        int inprogresscount = campaignService.getinProgressCallCount_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                                        if (availableAgent > 0 && availableAgent > inprogresscount) {
                                                            try {
                                                                String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
                                                                logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
                                                                logger.info("Process call API function call for contactDetListRetry");
                                                                String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
                                                                if (response.contains("Success")) {
                                                                    remListforRetry.add(surveyContactDetDto.getActionId());
                                                                    if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
                                                                        retryCallCount++;
                                                                    }
                                                                } else {
                                                                    if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "FAILED", uniqueID)) {
                                                                        logger.info("After update FAILED status , on Response from api, if not success : " + response);
                                                                    }
                                                                    logger.info("Response from api, if not success : " + response);
                                                                }
                                                            } catch (Exception e) {
                                                                logger.error("Error on process call api for retry list" + e.getMessage());
                                                            }
                                                        } else {
                                                            logger.info("Reached the maximum concurrent in-progress calls for retry list");
                                                            break;
                                                        }
                                                    } else {
                                                        logger.info("Action id is not valid conditions");
                                                    }
                                                }
                                                logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
                                            }
                                        } else {
                                            logger.info("Retry Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
                                            retryCallCount = 0;
                                        }
                                    } catch (Exception e) {
                                        logger.error("Error in retry api process list " + e.getMessage());
                                    }

                                    try {


                                        List<DynamicContactDetDto> surveyDynContDetList = campaignService.getDynamicContactDet_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                        // List<SurveyContactDetDto> surveyContDetList =
                                        // surveyContactDet.get(campaignDetRequest.getCampaignName());
                                        logger.info("**** To Delete Survey Contact List for the campaign : " + campaignDetRequest.getCampaignName());
                                        if (surveyDynContDetList != null && !surveyDynContDetList.isEmpty()) {
                                            logger.info("Total Contact: " + surveyDynContDetList.size());
                                            for (DynamicContactDetDto surveyContactDetDto : surveyDynContDetList) {
                                                if (!newRemList.contains(surveyContactDetDto.getActionId())) {
                                                    logger.info("Inside the loop of list of new surveyContactDetDto  and Current Action Id  ; " + surveyContactDetDto.getActionId());
                                                    if (surveyContactDetDto == null) {
                                                        logger.info("Contact Detail is null");
                                                    } else {
                                                        boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
                                                        isValidCount = campaignService.getinProgressCallCount_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                                        if (isValid) {
                                                            int availableAgent = campaignService.getAgentAvailableCount_T(campaignDetRequest);
                                                            //0307
                                                            int inprogresscount = campaignService.getinProgressCallCount_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                                            if (availableAgent > 0 && availableAgent > inprogresscount) { // 4 > 6
//                                                        if (isValid) {
//                                                            int availableAgent = campaignService.getAgentAvailableCount(
//                                                                    campaignDetRequest.getQueueName());
//
//                                                            logger.info("Agent : " + availableAgent);
//                                                            if (availableAgent > 0) {

                                                                logger.info("All Conditions Satisfied for this ContactId : " + surveyContactDetDto.getActionId() + ", Current Call In : " + isValidCount);
                                                                try {
                                                                    String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
                                                                    logger.info("Process call API function call for list of new surveyContactDetDto");
                                                                    String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
                                                                    if (response.contains("Success")) {
                                                                        newRemList.add(surveyContactDetDto.getActionId());

                                                                        if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {

                                                                        }

                                                                        logger.info("Valid Count : " + isValidCount);
                                                                    } else {
                                                                        if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "FAILED", uniqueID)) {
                                                                            logger.info("After update FAILED status , on Response from api, if not success : " + response);
                                                                        }
                                                                        logger.info("Response from api, if not success : " + response);
                                                                    }
                                                                } catch (Exception e) {
                                                                    logger.error("Error on process call api for new " + e.getMessage());
                                                                }
                                                            } else {
                                                                logger.info("No Agent Available");
                                                                break;
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    logger.info("Current Action Id is already in progress " + surveyContactDetDto.getActionId());
                                                }
                                            }
                                        } else {
                                            logger.info("Contact List is Null or Empty");
                                        }

                                    } catch (Exception e) {
                                        logger.error("Error in New api process list : " + e.getMessage());
                                    }
                                } else if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("predictive")) {
//                                    logger.info(" dialingMode  for the campaign : " + campaignDetRequest.getCampaignId() + " is " + dialingMode);
                                    logger.info(" dialingMode  for the campaign : " + campaignDetRequest.getCampaignId() + " is " + dialingMode);
                                    List<DynamicContactDetDto> surveyContDetListPred = campaignService.getDynamicContactDet_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                    List<DynamicContactDetDto> contactDetListRetryPred = campaignService.getDynContactDetRetry_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), campaignDetRequest.getRetryCount());

                                    /** Added Newly */
                                    {
                                        int numberOfCalls = 0;
                                        int pacing = 0;
                                        int availableAgent = campaignService.getAgentAvailableCount_T(campaignDetRequest);
                                        if (availableAgent > 0) {
                                            if (dialingOption != null && dialingOption.contains(":")) {
                                                String[] arrCalls = dialingOption.split(":");
                                                if (arrCalls.length > 1) {
                                                    pacing = Integer.parseInt(arrCalls[1]);
                                                    logger.info("number of calls ratio :" + pacing);
                                                } else {
                                                    pacing = 1;
                                                    logger.info("Dialing Option ratio value is incorrect from UI, Hence setting default value as 1");
                                                }
                                            } else {
                                                logger.info("Dialing Option value is incorrect from UI, Hence setting default value as 1");
                                                pacing = 1;
                                            }
                                            int inProgressCallCount = campaignService.getinProgressCallCount_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                            logger.info("Available Agent in Predictive :" + availableAgent);
                                            logger.info("pacing count :" + pacing);
                                            logger.info("In Progress Call Count :" + inProgressCallCount);

                                            numberOfCalls = (availableAgent * pacing) - inProgressCallCount;
                                            //concurrent=10;
                                            logger.info("no of call to initiate based on available agent and in progress count:: " + numberOfCalls);
                                            logger.info("concurrency count :: " + concurrent);
                                            /*
                                             * if(numberOfCalls>concurrent) { numberOfCalls=concurrent; logger.
                                             * info("no of call count is greater then concurrency. hence setting no of call count to concurrency count"
                                             * ); logger.info("num of call initiated based on concurrency is :: "
                                             * +numberOfCalls); }
                                             */

                                            try {
                                                if (contactDetListRetryPred != null && !contactDetListRetryPred.isEmpty()) {
                                                    for (DynamicContactDetDto surveyContactDetDto : contactDetListRetryPred) {
                                                        if (!RemListPredictiveRetry.contains(surveyContactDetDto.getActionId())) {
                                                            boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
                                                            if (isValid) {
                                                                if (numberOfCalls > 0) {
                                                                    try {
                                                                        String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());

                                                                        logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
                                                                        logger.info("Process call API function call for list of contactDetListRetryPred");
                                                                        String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
                                                                        if (response.contains("Success")) {
                                                                            RemListPredictiveRetry.add(surveyContactDetDto.getActionId());
                                                                            numberOfCalls--;
                                                                            if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
                                                                                logger.info("Action ID :" + surveyContactDetDto.getActionId() + " status updated as In Progress in the  DB");
                                                                                retryCallCount++;
                                                                            }
                                                                        } else {
                                                                            if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "FAILED", uniqueID)) {
                                                                                logger.info("After update FAILED status , on Response from api, if not success : " + response);
                                                                            }
                                                                            logger.info("Response from api, if not success : " + response);
                                                                        }
                                                                    } catch (Exception e) {
                                                                        logger.error("Error on process call api for retry" + e.getMessage());
                                                                    }
                                                                } else {
                                                                    logger.info("Reached the max limit of Available agent * pacing, Hence breaking the loop");
                                                                    break;
                                                                }
                                                            } else {
                                                                logger.info("Action id is not valid conditions");
                                                            }
                                                        } else {
                                                            logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
                                                        }
                                                    }
                                                } else {
                                                    logger.info("Retry Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
                                                    retryCallCount = 0;
                                                }

                                                if (surveyContDetListPred != null && !surveyContDetListPred.isEmpty()) {
                                                    for (DynamicContactDetDto surveyContactDetDto : surveyContDetListPred) {
                                                        if (!newRemListPredictive.contains(surveyContactDetDto.getActionId())) {
                                                            boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
                                                            if (isValid) {
                                                                if (numberOfCalls > 0) {
                                                                    try {
                                                                        String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());

                                                                        logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
                                                                        logger.info("Process call API function call for list of surveyContDetListPred");
                                                                        String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
                                                                        if (response.contains("Success")) {
                                                                            newRemListPredictive.add(surveyContactDetDto.getActionId());
                                                                            numberOfCalls--;
                                                                            if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
                                                                                logger.info("Action ID :" + surveyContactDetDto.getActionId() + " status updated as In Progress in the  DB");
                                                                            }
                                                                        } else {
                                                                            if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "FAILED", uniqueID)) {
                                                                                logger.info("After update FAILED status , on Response from api, if not success : " + response);
                                                                            }
                                                                            logger.info("Response from api, if not success : " + response);
                                                                        }
                                                                    } catch (Exception e) {
                                                                        logger.error("Error on process call api for new " + e.getMessage());
                                                                    }
                                                                } else {
                                                                    logger.info("Reached the max limit of Available agent * pacing, Hence breaking the loop");
                                                                    break;
                                                                }
                                                            } else {
                                                                logger.info("Action id is not valid conditions");
                                                            }
                                                        } else {
                                                            logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
                                                        }
                                                    }
                                                } else {
                                                    logger.info("surveyContDetListPred is null? " + (surveyContDetListPred == null));
                                                    logger.info("surveyContDetListPred size: " + (surveyContDetListPred != null ? surveyContDetListPred.size() : 0));

                                                    logger.info("Predictive Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
                                                    retryCallCount = 0;
                                                }
                                            } catch (Exception e) {
                                                logger.error("Error in retry api process list " + e.getMessage());
                                            }
                                        } else {
                                            logger.info("Available agent is zero, Hence breaking the loop");
//                                            break;
                                        }
                                    }
                                    /** Old
                                     try {
                                     int numberOfCalls = 0;
                                     int pacing = 0;
                                     int availableAgent = campaignService.getAgentAvailableCount(campaignDetRequest.getQueueName());

                                     if (availableAgent > 0) {
                                     if (dialingOption != null && dialingOption.contains(":")) {
                                     String[] arrCalls = dialingOption.split(":");
                                     if (arrCalls.length > 1) {
                                     pacing = Integer.parseInt(arrCalls[1]);
                                     logger.info("number of calls ratio :" + pacing);
                                     } else {
                                     pacing = 1;
                                     logger.info("Dialing Option ratio value is incorrect from UI, Hence setting default value as 1");
                                     }
                                     } else {
                                     logger.info("Dialing Option value is incorrect from UI, Hence setting default value as 1");
                                     pacing = 1;
                                     }
                                     int inProgressCallCount = campaignService.getinProgressCallCount(campaignDetRequest.getCampaignId());
                                     logger.info("Available Agent in Predictive :" + availableAgent);
                                     logger.info("pacing count :" + pacing);
                                     logger.info("In Progress Call Count :" + inProgressCallCount);

                                     numberOfCalls = (availableAgent * pacing) - inProgressCallCount;
                                     //concurrent=10;
                                     logger.info("no of call to initiate based on available agent and in progress count:: "+numberOfCalls);
                                     logger.info("concurrency count :: "+concurrent);
                                     if(numberOfCalls>concurrent)
                                     {
                                     numberOfCalls=concurrent;
                                     logger.info("no of call count is greater then concurrency. hence setting no of call count to concurrency count");
                                     logger.info("num of call initiated based on concurrency is :: "+numberOfCalls);
                                     }
                                     if (surveyContDetListPred != null && !surveyContDetListPred.isEmpty()) {
                                     for (DynamicContactDetDto surveyContactDetDto : surveyContDetListPred) {
                                     if (!newRemListPredictive.contains(surveyContactDetDto.getActionId())) {
                                     boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
                                     if (isValid) {
                                     if (numberOfCalls > 0) {
                                     try {
                                     String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());

                                     logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
                                     String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
                                     if (response.contains("Success")) {
                                     newRemListPredictive.add(surveyContactDetDto.getActionId());
                                     numberOfCalls--;
                                     if (campaignService.updateDynContactDetail(campaignDetRequest.getCampaignId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
                                     logger.info("Action ID :" + surveyContactDetDto.getActionId() + " status updated as In Progress in the  DB");
                                     }
                                     }
                                     } catch (Exception e) {
                                     logger.error("Error on process call api " + e.getMessage());
                                     }
                                     } else {
                                     logger.info("Reached the max limit of Available agent * pacing, Hence breaking the loop");
                                     break;
                                     }
                                     } else {
                                     logger.info("Action id is not valid conditions");
                                     }
                                     }

                                     else {
                                     logger.info("Current Action ID is already in Inprogress : " +
                                     surveyContactDetDto.getActionId()); }
                                     }
                                     } else {
                                     logger.info("Retry Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
                                     retryCallCount = 0;
                                     }
                                     } else {
                                     logger.info("Available agent is zero, Hence breaking the loop");
                                     break;
                                     }
                                     } catch (Exception e) {
                                     StringWriter str = new StringWriter();
                                     e.printStackTrace(new PrintWriter(str));
                                     logger.error("Error in retry api process list " + str.toString());
                                     }

                                     */


//                                    ----------------
                                } else {
                                    try {
                                        if (contactDetListRetry != null && !contactDetListRetry.isEmpty()) {
                                            for (DynamicContactDetDto surveyContactDetDto : contactDetListRetry) {
                                                logger.info("Remove list for Retry list : " + remListforRetry + " ,Current ActionID : " + surveyContactDetDto.getActionId());
                                                if (!remListforRetry.contains(surveyContactDetDto.getActionId())) {
                                                    boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
                                                    // logger.info("ValidContact is checked in retry list");
                                                    retryCallCount = campaignService.getinProgressCallCount_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                                    if (isValid) {
                                                        if (retryCallCount < concurrent) {
                                                            String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
                                                            try {
                                                                logger.info("Current ActionID : " + surveyContactDetDto.getActionId() + ", In Retry Count : " + retryCallCount);
                                                                logger.info("Process call API function call for list of contactDetListRetry");
                                                                String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
                                                                if (response.contains("Success")) {
                                                                    remListforRetry.add(surveyContactDetDto.getActionId());
                                                                    if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
                                                                        retryCallCount++;
                                                                    }
                                                                } else {
                                                                    if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "FAILED", uniqueID)) {
                                                                        logger.info("After update FAILED status , on Response from api, if not success : " + response);
                                                                    }
                                                                    logger.info("Response from api, if not success : " + response);
                                                                }
                                                            } catch (Exception e) {
                                                                logger.error("Error on process call api retry" + e.getMessage());
                                                            }
                                                        } else {
                                                            logger.info("Reached the maximum concurrent in-progress calls for retry list");
                                                            break;
                                                        }
                                                    } else {
                                                        logger.info("Action id is not valid conditions");
                                                    }
                                                }
                                                logger.info("Current Action ID is already in Inprogress : " + surveyContactDetDto.getActionId());
                                            }
                                        } else {
                                            logger.info("Retry Contact list is empty for this campaign ID" + campaignDetRequest.getCampaignId());
                                            retryCallCount = 0;
                                        }
                                    } catch (Exception e) {
                                        logger.error("Error in retry api process list " + e.getMessage());
                                    }

                                    try {
                                        List<DynamicContactDetDto> surveyContDetList = campaignService.getDynamicContactDet_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                        logger.info("**** To Delete Survey Contact List for the campaign : " + campaignDetRequest.getCampaignName());
                                        if (surveyContDetList != null && !surveyContDetList.isEmpty()) {
                                            logger.info("Total Contact: " + surveyContDetList.size());
                                            for (DynamicContactDetDto surveyContactDetDto : surveyContDetList) {
                                                if (!newRemList.contains(surveyContactDetDto.getActionId())) {
                                                    logger.info("Inside the loop of list of new surveyContactDetDto  and Current Action Id  ; " + surveyContactDetDto.getActionId());
                                                    if (surveyContactDetDto == null) {
                                                        logger.info("Contact Detail is null");
                                                    } else {
                                                        boolean isValid = validContact(campaignStartdate, campaignEndDate, weekStartDate, weekEndDate, weekDay, dateformat, dateTimeformat, currentDate, weekDayFormat, time, WeekDaytimeFormat, isMaxAdvTime, surveyContactDetDto, campaignDetRequest, retryDifference);
                                                        isValidCount = campaignService.getinProgressCallCount_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
                                                        if (isValid) {
                                                            if (isValidCount != concurrent && isValidCount < concurrent) {
                                                                logger.info("All Conditions Satisfied for this ContactId : " + surveyContactDetDto.getActionId() + ", Current Call In : " + isValidCount);
                                                                try {
                                                                    String uniqueID = generateUniqueID(surveyContactDetDto.getCustomerMobileNumber());
                                                                    logger.info("Process call API function call for list of surveyContDetList");
                                                                    String response = processCallApi(surveyContactDetDto, campaignDetRequest, dateTimeformat, uniqueID);
                                                                    if (response.contains("Success")) {
                                                                        newRemList.add(surveyContactDetDto.getActionId());
                                                                        if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "InProgress", uniqueID)) {
                                                                            isValidCount++;
                                                                            // if
                                                                            // (campaignService.checkContactIsHangUp(surveyContactDetDto.getActionId(),
                                                                            // surveyContactDetDto.getPhone())) {
                                                                        }
                                                                        logger.info("Valid Count : " + isValidCount);
                                                                    } else {
                                                                        if (campaignService.updateDynContactDetail_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId(), surveyContactDetDto.getCustomerMobileNumber(), surveyContactDetDto.getActionId(), "FAILED", uniqueID)) {
                                                                            logger.info("After update FAILED status , on Response from api, if not success : " + response);
                                                                        }
                                                                        logger.info("Response from api, if not success : " + response);
                                                                    }
                                                                    // }
                                                                } catch (Exception e) {
                                                                    logger.error("Error on process call api for new " + e.getMessage());
                                                                }
                                                            } else {
                                                                logger.info("Reached the maximum concurrent in-progress calls. for new list");
                                                                break;
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    logger.info("Current Action Id is already in progress " + surveyContactDetDto.getActionId());
                                                }
                                            }
                                        } else {
                                            logger.info("Contact List is Null or Empty");
                                        }
                                    } catch (Exception e) {
                                        logger.error("Error in New api process list : " + e.getMessage());
                                    }
                                }
                            } else {
                                logger.info("Current Date ::" + currentDat + " Not falls between Campaign Start date :" + campaignStartdate + " and End Date" + campaignEndDate);
                            }
                        } else {
                            logger.info("New :: Campaign Status is not true. Hence campaign API scheduler is not invoked");
                        }
                        //remove it
                        //}
                    }
                }


            } else {
                logger.info("Campaign List Is Null ");
            }
        } catch (ParseException ex) {

            throw new RuntimeException(ex);
        }
    }


    private boolean validContact(Date campaignStartdate, Date campaignEndDate, Date weekStartDate, Date weekEndDate, String weekDay, DateFormat dateformat, DateFormat dateTimeformat, Date currentDate, DateFormat weekDayFormat, DateFormat time, DateFormat WeekDaytimeFormat, boolean isMaxAdvTime, DynamicContactDetDto surveycontDetDto, CampaignDetRequest campaignDetRequest, long retryDifference) {
        boolean isValid = false;
        logger.info("Action Id : " + surveycontDetDto.getActionId() + " : call_status :: " + surveycontDetDto.getCallStatus() + ", retry COunt :: " + surveycontDetDto.getCallRetryCount() + "Campaign Retry count : " + campaignDetRequest.getRetryCount() + ", Contact last retry time : " + surveycontDetDto.getUpdatedDate() + ", Current time : " + currentDate);
        try {
            String call_status = surveycontDetDto.getCallStatus();
            //            logger.info("Call status is :: " + call_status);
            if (surveycontDetDto.getCallRetryCount() != null && Integer.parseInt(surveycontDetDto.getCallRetryCount()) > Integer.parseInt(campaignDetRequest.getRetryCount())) {
                return false;
            }
            isMaxAdvTime = true;
            String dncID = campaignDetRequest.getDncId();
            List<String> dncContacts = new ArrayList<>();
            if (dncID != null) {
                dncContacts = campaignService.getDNSDetList(dncID);
            }
            String contactNumber = surveycontDetDto.getCustomerMobileNumber();
            logger.debug("contact number :" + contactNumber);
            logger.info("Dnc Contacts list for campaignID : " + campaignDetRequest.getCampaignId());
            logger.debug("Dnc Contacts list for campaignID : " + campaignDetRequest.getCampaignId() + " : " + dncContacts.toString());
//            if (contactNumber != null && dncContacts != null && !dncContacts.contains(contactNumber)) {
            if (contactNumber != null && dncContacts != null && dncContacts.stream().noneMatch(contactNumber::endsWith)) {
                //                logger.info("call_status :: " + call_status + "Survey contact retry count is  ::" + surveycontDetDto.getRetryCount() + "Campaign contact retry count :: " + campaignDetRequest.getRetryCount());
                if (surveycontDetDto.getCallRetryCount() != null && (Integer.parseInt(surveycontDetDto.getCallRetryCount()) <= Integer.parseInt(campaignDetRequest.getRetryCount()))) {
                    Date updateddate = dateTimeformat.parse(surveycontDetDto.getUpdatedDate());
                    retryDifference = TimeUnit.MILLISECONDS.toMinutes(currentDate.getTime() - updateddate.getTime());
                    //
                    //Added on 27
                    if ("New".equalsIgnoreCase(call_status) || retryDifference >= Integer.parseInt(campaignDetRequest.getRetryDelay())) {
                        String productID = surveycontDetDto.getLanguage() + "_" + surveycontDetDto.getSubskill_set();
                        String Queue = campaignDetRequest.getQueue();
                        logger.info("Queue : " + Queue);

                        if (isMaxAdvTime) {
                            currentDate = new Date(); //Code added by SK Praveen Kumar for bug fix
                            //                            logger.info("New :: Week Start Date :" + weekStartDate);
                            //                            logger.info("New :: Week Start Date :" + weekStartDate+", "+"New :: Week End Date :" + weekEndDate+", New :: Current Date :" + currentDate+", Current Time :" + currentDate.getTime());
                            //                            logger.info("New :: Currend Date :" + currentDate);
                            if (weekStartDate != null && (WeekDaytimeFormat.parse(WeekDaytimeFormat.format(currentDate)).after(weekStartDate)) && weekEndDate != null && (WeekDaytimeFormat.parse(WeekDaytimeFormat.format(currentDate)).before(weekEndDate))) {
                                isValid = true;
                                logger.info("**** All Conditions are satisfied going to make call For the Action ID : " + surveycontDetDto.getActionId() + "****");
                            } else {
                                logger.info("If Condition False  in : New :: Week Start Date :" + weekStartDate + ", " + "New :: Week End Date :" + weekEndDate + ", New :: Current Date :" + currentDate + ", Current Time :" + currentDate.getTime());
                                logger.info("Week Start is not after current date or Week end date is not before current date");
                                return false;
                            }
                        } else {
                            logger.info("Is MaxAdv Time is false");
                            return false;
                        }

                    } else {
                        logger.info("If Condition False in : call_status :: " + call_status + ", retryDifference :: " + retryDifference + "Campaign Retry delay :: " + campaignDetRequest.getRetryDelay());
                        return false;
                    }
                } else {
                    //                    logger.info("Contact status is Neither NULL nor NEW, Hence not invoking Campaign API");
                    logger.info("If Condition False in : Survey contact retry count is  ::" + surveycontDetDto.getCallRetryCount() + "Campaign contact retry count :: " + campaignDetRequest.getRetryCount());
                    return false;
                }
            } else {
                logger.info("Contact is in DNC list, Hence not invoking campaign API");
                return false;
            }
        } catch (Exception e) {

            logger.error("Error occur on the valid contact " + e.getMessage());
            return false;
        }
        return isValid;
    }

    private String processCallApiforScheduled(DynamicContactDetDto surveycontDetDto, CampaignDetRequest campaignDetRequest, DateFormat dateTimeformat, String uniqueId) throws Exception {
        logger.info("****Inside API Processing****");

        logger.info("Campaign : " + campaignDetRequest.toString());
        String campaignName = campaignDetRequest.getCampaignName();
        String Queue = campaignDetRequest.getQueueName();
//        CompletableFuture<String> responseValue = null;
        String responseValue = null;
//        Unirest.setTimeouts(0, 0);
        //            CampaignStatus campaignStatus = new CampaignStatus();
//            campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
//            boolean campStatus = campaignService.getCampaignStatus(campaignStatus);
        boolean campStatus = campaignService.getCampaignStatus_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
        String frontCampStatus = null;
        String dialingMode = campaignDetRequest.getDailingMode();
        String dialingOption = campaignDetRequest.getDailingoption();
        try {
            frontCampStatus = campaignService.getFrontCampStatus_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
        } catch (Exception e) {
            e.printStackTrace();
        }
        logger.info("New :: Campaign status :" + campStatus);
        if (campStatus) {
            if (frontCampStatus != null && frontCampStatus.equalsIgnoreCase("running")) {

                String request = null;
                if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("progressive") && dialingOption.equalsIgnoreCase("Agent Based")) {
//                    		String agentExtn = getProgressiveExtn(campaignDetRequest.getQueueName());
                    String agentExtn = surveycontDetDto.getAgent_userid();
                    logger.info("🔍 Raw Agent Extension for scheduled callback: '{}'", agentExtn);

                    if (agentExtn == null
                            || agentExtn.trim().isEmpty()
                            || agentExtn.trim().equalsIgnoreCase("null")
                            || agentExtn.matches(".*[a-zA-Z].*")) {

                        logger.warn("⚠️ Invalid agentExtn value encountered: '{}'. Setting it to null.", agentExtn);
                        agentExtn = null;

                        try {
                            agentExtn = campaignService.getAvailableAgentforScheduled(campaignDetRequest.getTenantId());
                            logger.info("Pbx is null, so non-stickly agent available find so it's idle agent " + agentExtn);
                        } catch (Exception e) {
                            logger.info("Error on getting available agent ext on progressive {} ", e.getMessage());
                            throw new Exception("Failure get agents available");
                        }
                    }

                    surveycontDetDto.setCallUniqueId(uniqueId);
//                    responseValue = progressiveDialforScheduled(campaignDetRequest, surveycontDetDto, request, agentExtn);
//                    logger.info("Response on the scheduler : " + responseValue);
                        if (true) {
                            request = getAgentBasedString(surveycontDetDto, campaignDetRequest, campaignName, campaignDetRequest.getQueueName(), dateTimeformat, agentExtn, uniqueId);
                            String actionId = surveycontDetDto.getActionId();
                            logger.debug("Campaign Name :" + campaignName + "It's Request :" + request);
                            Unirest.setTimeouts(30000, 60000);
                            HttpResponse<String> response = Unirest.post(progressivecallApiAutoCall)
                                    .header("Content-Type", "application/json")
                                    .body(request)
                                    .asString();
                            logger.info("**** Inside Thread API Thread API response****");
                            logger.debug("OutBound API Response :" + response.getBody());
                            responseValue = response.getBody();
                                }
                    boolean status = false;
//                    response = responseValue.get();
                    if (responseValue.contains("success") || responseValue.equalsIgnoreCase("Success")) {
                        try {
                            status = insertCDR(campaignDetRequest, surveycontDetDto, uniqueId);
                        } catch (Exception e) {
                            logger.error("error on Insert CDR Status ");
                        }
                        logger.info("Insert CDR Status: " + status);
                    } else {
                        logger.error("API call failed with status code: " + responseValue);
                    }
//                        } else {
//                            logger.info("Agent In Not Ready or not Login in : " + agentExtn);
//                        }
                } else {
                    logger.error("Campaign is not in agentBased");
                }
            } else {
                logger.info("Front Camp Status is in " + frontCampStatus + " state, hence not invoking API");
            }
        } else {
            logger.info("Campaign status is disabled..");
        }
        return responseValue;
    }

    private boolean getAgentStatus(String agentExtn) {
        return campaignService.getAgentStatus(agentExtn);
    }


    private String processCallApi(DynamicContactDetDto surveycontDetDto, CampaignDetRequest campaignDetRequest, DateFormat dateTimeformat, String uniqueID) {
        logger.info("****Inside API Processing****");

        logger.info(" Campaign : " + campaignDetRequest.toString());
        String campaignName = campaignDetRequest.getCampaignName();
        String Queue = campaignDetRequest.getQueueName();
//        CompletableFuture<String> responseValue = null;
        String responseValue = null;
//        Unirest.setTimeouts(0, 0);


        try {
//            CampaignStatus campaignStatus = new CampaignStatus();
//            campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
//            boolean campStatus = campaignService.getCampaignStatus(campaignStatus);
            boolean campStatus = campaignService.getCampaignStatus_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
            String frontCampStatus = null;
            String dialingMode = campaignDetRequest.getDailingMode();
            String dialingOption = campaignDetRequest.getDailingoption();
            String agentExtn = null;

            try {
                frontCampStatus = campaignService.getFrontCampStatus_T(campaignDetRequest.getCampaignId(), campaignDetRequest.getTenantId());
            } catch (Exception e) {
                e.printStackTrace();
            }

            String campId = campaignDetRequest.getCampaignId();
            if (campStatus) {
                if (frontCampStatus != null && frontCampStatus.equalsIgnoreCase("running")) {
                    logger.info("Option : " + dialingOption + " Mode : " + dialingMode);
                    String request = null;
                    if (dialingMode.equalsIgnoreCase("Preview")) {
                        logger.info("Preview Dialing Campaign ...");
                        return "Preview";
                    } else if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("progressive") && dialingOption.equalsIgnoreCase("Agent Based")) {

                        try {
                            agentExtn = getAvailableAgent(campaignDetRequest.getSkillName(), campaignDetRequest.getRoutingStrategy(), campaignDetRequest.getCampaignId(),
                                    campaignDetRequest.getTenantId()
                            );
                        } catch (Exception e) {
                            logger.error("error on getAvailableAgent : " + e.getMessage());
                            return "error on getAvailableAgent";
                        }


                        if (agentExtn != null && !agentExtn.isEmpty()) {
                            if (AgentAlreadyInCall.containsKey(agentExtn)) {
                                logger.info("Those Agents are in call : " + AgentAlreadyInCall.toString());
                            } else {
                                AgentAlreadyInCall.put(agentExtn, surveycontDetDto.getActionId());
                                logger.info("This Agent ID : " + agentExtn + " available to take this call , Agent Already In Call : " + AgentAlreadyInCall.toString());
                                request = getAgentBasedString(surveycontDetDto, campaignDetRequest, campaignName, campaignDetRequest.getQueueName(), dateTimeformat, agentExtn, uniqueID);
                            }
                        } else {
                            logger.warn("agentExtn is null or empty" + agentExtn);
                        }
//                        request = getAgentBasedString(surveycontDetDto, campaignDetRequest, campaignName, campaignDetRequest.getQueueName(), dateTimeformat, agentExtn, uniqueID);


//                        agentExtn = getProgressiveExtn(campaignDetRequest.getQueueName());
//                        logger.info("Agent ID : " + agentExtn + " , ActionId : " + surveycontDetDto.getActionId());
//                        if (campaignDetRequest.getCampaignName().equalsIgnoreCase(defaultcampaign)) {
//                            agentExtn = getProgressiveExtnforCallBack(campaignDetRequest.getQueueName());
//                            logger.info("Agent Ext for call Back is going to " + agentExtn);
//                        }
//                        if (agentExtn != null && !agentExtn.isEmpty()) {
//                            if (AgentAlreadyInCall.containsKey(agentExtn)) {
//                                logger.info("Those Agents are in call : " + AgentAlreadyInCall.toString());
//                            } else {
//                                AgentAlreadyInCall.put(agentExtn, surveycontDetDto.getActionId());
//                                logger.info("This Agent ID : " + agentExtn + " available to take this call , Agent Already In Call : " + AgentAlreadyInCall.toString());
//                                request = getAgentBasedString(surveycontDetDto, campaignDetRequest, campaignName, campaignDetRequest.getQueueName(), dateTimeformat, agentExtn, uniqueID);
//                            }
//                        } else {
//                            logger.warn("agentExtn is null or empty" + agentExtn);
//                        }
                    } else if (dialingMode != null && dialingMode.equalsIgnoreCase("predictive")) {
                        agentExtn = getPredictiveExtn(campaignDetRequest.getQueueName());
//                        if (agentExtn != null && !agentExtn.isEmpty()) {
                        request = getPredictiveString(surveycontDetDto, campaignDetRequest, campaignName, campaignDetRequest.getQueueName(), dateTimeformat, agentExtn, uniqueID);
//                        } else {
//                            logger.warn("Queue is null or empty" + agentExtn);
//                            responseValue = "No Avail Agent";
//                        }
                    } else if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("Progressive") && dialingOption.equalsIgnoreCase("Agent Less")) {
                        request = getString(surveycontDetDto, campaignName, campaignDetRequest, Queue, dateTimeformat, uniqueID);
                        logger.info("An IVR Campaign");
                    } else {
                        logger.info("In Process Call Api Campaign Details : " + campaignDetRequest.toString());
                    }

                    String actionId = surveycontDetDto.getActionId();
                    logger.info(" Campaign Name :" + campaignName + " It's Request :" + request + "surveycontDetDto" + surveycontDetDto);

                    surveycontDetDto.setCallUniqueId(uniqueID);
                    if (request != null) {
                        if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("progressive") && dialingOption.equalsIgnoreCase("Agent Based")) {

                            try {
                                Unirest.setTimeouts(30000, 60000);
                                HttpResponse<String> response = Unirest.post(progressivecallApiAutoCall)
                                        .header("Content-Type", "application/json")
                                        .body(request)
                                        .asString();
                                logger.info("**** Inside Thread API Thread API response****");
                                logger.info("OutBound API Response :" + response.getBody());
                                responseValue = response.getBody();

                            } catch (Exception e) {
                                logger.error("error on Unirest post : " + e.getMessage());
                            }
                        } else {
                            responseValue = dialfromCampaign(campaignDetRequest, request, surveycontDetDto);
                            logger.info("Response on dialing : " + responseValue);
                        }
                    }

//                 if(response.equalsIgnoreCase("Success")){
//
//                 }
//


                    boolean status = false;
//                    response = responseValue.get();
                    if (responseValue.contains("success") || responseValue.equalsIgnoreCase("Success")) {
                        try {
                            status = insertCDR(campaignDetRequest, surveycontDetDto, uniqueID);
                        } catch (Exception e) {
                            logger.error("error on Insert CDR Status ");
                        }
                        logger.info("Insert CDR Status: " + status);
                    } else {
                        logger.error("API call failed with status code: " + responseValue);
                    }
                } else {
                    logger.info("Front Camp Status is in " + frontCampStatus + " state, hence not invoking API");
                }
            }
            //remove

        } catch (ParseException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (TimeoutException e) {
            throw new RuntimeException(e);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return responseValue;
    }


//    private String getAvailableAgent() {
//        String ext = null;
//        try {
//            ext = campaignService.
//        } catch (Exception e) {
//            logger.error("Error getting available agent: {}", e.getMessage(), e);
//        }
//        return ext;
//    }


    public void progressiveDial(CampaignDetRequest campaignDetRequest, DynamicContactDetDto surveycontDetDto, String json) throws Exception {

        String pbx = null;
        String tenantId = campaignDetRequest.getTenantId();

        try {
            pbx = getAvailableAgent(campaignDetRequest.getSkillName(), campaignDetRequest.getRoutingStrategy(), campaignDetRequest.getCampaignId(),
                    campaignDetRequest.getTenantId()
            );
        } catch (Exception e) {
            logger.info("Error on getting availabe agent ext on progressive {} ", e.getMessage());
            throw new Exception("Failure get agents available");

        }
        String dialstring = "PJSIP/" + pbx;


        if (pbx == null || pbx.trim().isEmpty() || pbx.equalsIgnoreCase("null")) {
            logger.info("No agents available");
            throw new Exception("Failure No agents available");
        } else {
            logger.info("Dial string: {}", dialstring);
        }
        String conferenceRoom = "ConfRoomID_" + UUID.randomUUID().toString();
        logger.info("Conference Room : " + conferenceRoom);
        ManagerEventListener dialEndListener = new ManagerEventListener() {
            @Override
            public void onManagerEvent(ManagerEvent event) {
                if (event instanceof DialEndEvent dialEndEvent) {
                    String destinationChannel = dialEndEvent.getDestination();
                    String dialStatus = dialEndEvent.getDialStatus();
                    logger.info("DialEndEvent received. DialStatus: {} and channel {} and conference {} ",
                            dialStatus, destinationChannel, conferenceRoom);

                    if ("ANSWER".equalsIgnoreCase(dialStatus) && destinationChannel != null) {
                        logger.info("Progressive Dial Call answered, routing to customer.");
                        try {
                            callCustomer(destinationChannel, surveycontDetDto, conferenceRoom);

                        } catch (Exception e) {
                            logger.error("Error calling customer: {}", e.getMessage(), e);
                        } finally {
                            // Remove this listener after handling the event
                            logger.info("Scheduled Call , Removing event listener...");
                            managerConnection.removeEventListener(this);
                        }
                    } else {
                        logger.warn("Call was not answered. Status: {}", dialStatus);
                        // Maybe also remove the listener here after some timeout
                    }
                }
            }
        };

        managerConnection.addEventListener(dialEndListener);

        // ORIGINATE CALL setup
        OriginateAction originateAction = new OriginateAction();
        originateAction.setChannel(dialstring);
        originateAction.setCallerId(surveycontDetDto.getCustomerMobileNumber());
        originateAction.setApplication("AGI");
        originateAction.setData("AGI:async");
        originateAction.setActionId(surveycontDetDto.getActionId());
        originateAction.setAsync(true);
        originateAction.setAccount(surveycontDetDto.getCustomerMobileNumber());
        originateAction.setVariable("campaignType", "progressive");
        originateAction.setVariable("phone", surveycontDetDto.getCustomerMobileNumber());
        originateAction.setVariable("callStart", LocalDateTime.now().toString());
        originateAction.setVariable("queueName", campaignDetRequest.getSkillName());
        originateAction.setVariable("actionId", surveycontDetDto.getActionId() + "_" + surveycontDetDto.getCallUniqueId());
        originateAction.setVariable("campaignId", campaignDetRequest.getCampaignId());
        originateAction.setVariable("strategy", campaignDetRequest.getRoutingStrategy());
        originateAction.setVariable("campaignName", campaignDetRequest.getCampaignName());
        originateAction.setVariable("customerNo", surveycontDetDto.getCustomerMobileNumber());
        originateAction.setVariable("callUniqueId", surveycontDetDto.getCallUniqueId());
        originateAction.setVariable("actionidforUI", surveycontDetDto.getActionId());
        originateAction.setVariable("callStartTime", LocalDateTime.now().toString());
        originateAction.setVariable("TenantId", tenantId);

        originateAction.setVariable("conferenceId", conferenceRoom);
        originateAction.setVariable("callMode", "Progressive");
        originateAction.setVariable("PJSIP_HEADER(add,X-actionId)", surveycontDetDto.getActionId());
        originateAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", surveycontDetDto.getCustomerMobileNumber());
        originateAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
        originateAction.setVariable("PJSIP_HEADER(add,X-callUniqueId)", surveycontDetDto.getCallUniqueId());
        originateAction.setVariable("PJSIP_HEADER(add,X-CallType)", "Progressive");

        setCrmHeader(originateAction, json, surveycontDetDto.getActionId());

        if (managerConnection.getState() == ManagerConnectionState.CONNECTED) {
            logger.info("Manager connection is active. Sending originate action...");
            ManagerResponse response = managerConnection.sendAction(originateAction);

            if (response == null) {
                logger.error("Response from Asterisk is null. Action might not have been sent correctly.");
                // Remove the listener we added earlier since we're returning
                managerConnection.removeEventListener(dialEndListener);
                return;
            }

            logger.info("Response received: {}", response.getResponse());
            logger.info("Message: {}", response.getMessage());

            if (!"Success".equals(response.getResponse())) {
                logger.warn("Failed to originate the call. Response: {}", response.getResponse());
                // Remove the listener since the call didn't succeed
                managerConnection.removeEventListener(dialEndListener);
            } else {
                logger.info("Call initiated successfully.");
                // Now we wait for the DialEndEvent which will be handled by our listener
            }
        } else {
            logger.warn("Manager connection is not connected.");
            // Remove the listener since we can't proceed
            managerConnection.removeEventListener(dialEndListener);
        }
    }
//        logger.info("Dial string: {} and actionId : {}", dialstring, surveycontDetDto.getActionId());
//        String outcallerid = "+911213105627";
//        // ORIGINATE CALL
//        OriginateAction originateAction = new OriginateAction();
//        originateAction.setChannel(dialstring);
//        originateAction.setCallerId(surveycontDetDto.getCustomerMobileNumber());
//        originateAction.setApplication("AGI");
//        originateAction.setData("AGI:async");
//        originateAction.setActionId(surveycontDetDto.getActionId());
//        originateAction.setAsync(true);
//        originateAction.setAccount(surveycontDetDto.getCustomerMobileNumber());
//        originateAction.setVariable("campaignType", "progressive");
//        originateAction.setVariable("phone", surveycontDetDto.getCustomerMobileNumber());
//        originateAction.setVariable("callStart", LocalDateTime.now().toString());
//        originateAction.setVariable("queueName", campaignDetRequest.getSkillName());
//        originateAction.setVariable("actionId", surveycontDetDto.getActionId() + "_" + surveycontDetDto.getCallUniqueId());
//        originateAction.setVariable("campaignId", campaignDetRequest.getCampaignId());
//        originateAction.setVariable("strategy", campaignDetRequest.getRoutingStrategy());
//        originateAction.setVariable("campaignName", campaignDetRequest.getCampaignName());
//        originateAction.setVariable("customerNo", surveycontDetDto.getCustomerMobileNumber());
//        originateAction.setVariable("callUniqueId", surveycontDetDto.getCallUniqueId());
//        originateAction.setVariable("actionidforUI", surveycontDetDto.getActionId());
//        originateAction.setVariable("conferenceId", conferenceRoom);
//        originateAction.setVariable("callMode", "Progressive");
//        originateAction.setVariable("PJSIP_HEADER(add,X-actionId)", surveycontDetDto.getActionId());
//        originateAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", surveycontDetDto.getCustomerMobileNumber());
//        originateAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
//        originateAction.setVariable("PJSIP_HEADER(add,X-callUniqueId)", surveycontDetDto.getCallUniqueId());
//        setCrmHeader(originateAction, json, surveycontDetDto.getActionId());
////        originateAction.setVariable("PJSIP_HEADER(add,Crmdata)","{\"actionid\":\"50_0636911790720250423004620\",\"CIF\": \"R0006852\",\"CustomerName\": \"Naresh\",\"Bucket\": \"VVIP\",\"TotalOverdueAmount\": \"59855.31\",\"Outstanding\": \"4514.79\",\"Nationality\": \"India\",\"calluniqueid\": \"0636911790720250423004620\",\"queue\": \"131313\",\"queueName\": \"FinanceLoan\",\"campaingnname\":\"Promotion_April_01\",\"actionid\":\"50\",\"actionidforUI\":\"50\",\"actionidforHangUp\":\"50_0636911790720250423004620\"}");
//        if (managerConnection.getState() == ManagerConnectionState.CONNECTED) {
//            logger.info("Manager connection is active. Sending originate action...");
//            ManagerResponse response = managerConnection.sendAction(originateAction, 30000);
//            logger.info("Message: {}", response.toString());
//            if (response == null) {
//                logger.error("Response from Asterisk is null. Action might not have been sent correctly.");
//                return;
//            }
//            logger.info("Response received: {}", response.getResponse());
//            logger.info("Message: {}", response.getMessage());
//            if ("Success".equals(response.getResponse())) {
//
//                logger.info("Call initiated successfully.");
//                String finalPbx = pbx;
//                managerConnection.addEventListener(event -> {
//                    if (event instanceof DialEndEvent dialEndEvent) {
//                        String destinationChannel = dialEndEvent.getDestination();
//                        String dialStatus = dialEndEvent.getDialStatus();
//                        logger.info("DialEndEvent received. DialStatus: {} and channel {} and conference {} ", dialStatus, destinationChannel, conferenceRoom);
//                        if ("ANSWER".equalsIgnoreCase(dialStatus) && destinationChannel != null && destinationChannel.contains(finalPbx)) {
//                            logger.info("Progressive Call answered, routing to customer.");
//                            callCustomer(destinationChannel, surveycontDetDto, conferenceRoom);
//                        } else {
//                            logger.warn("Call was not answered. Status: {}", dialStatus);
//                        }
//                    }
//                });
//
//
//            } else {
//                logger.warn("Failed to originate the call. Response: {}", response.getResponse());
//
//            }
//        } else {
//            logger.warn("Manager connection is not connected.");
//
//        }
//    }

    public String progressiveDialforScheduled(CampaignDetRequest campaignDetRequest, DynamicContactDetDto surveycontDetDto, String json, String pbx) throws Exception {
        try {
            progressiveDialScheduled(campaignDetRequest, surveycontDetDto, json, pbx);
            return "Success";
        } catch (Exception e) {
            logger.error("Error on getting available agent ext on progressive {} ", e.getMessage());
            throw new Exception("Failure get agents available");
        }
    }

    @GetMapping("/getAvailableAgentforScheduled")
    public String getavailableAgentforScheduled() {

        return campaignService.getAvailableAgentforScheduled(TenantContext.getTenantId());
    }

    public void progressiveDialScheduled(CampaignDetRequest campaignDetRequest, DynamicContactDetDto surveycontDetDto, String json, String pbx) throws Exception {

        String tenantId = campaignDetRequest.getTenantId();
        if (pbx == null || pbx.trim().isEmpty() || pbx.equalsIgnoreCase("null")) {
            logger.info("📞 PBX is null or invalid — assigning a non-sticky idle agent.");

            try {
                pbx = campaignService.getAvailableAgentforScheduled(tenantId);
                logger.info("Pbx is null, so non-stickly agent available find so it's idle agent " + pbx);
            } catch (Exception e) {
                logger.info("Error on getting available agent ext on progressive {} ", e.getMessage());
                throw new Exception("Failure get agents available");
            }
        }

        if (pbx == null || pbx.trim().isEmpty() || pbx.equalsIgnoreCase("null")) {
            logger.info("No agents available");
            throw new Exception("Failure get agents available");
        }

        String dialstring = "PJSIP/" + pbx;


        logger.info("Dial string: {}", dialstring);

        String conferenceRoom = "ConfRoomID_" + UUID.randomUUID().toString();
        logger.info("Conference Room : " + conferenceRoom);

        logger.info("Dial string: {} and actionId : {}", dialstring, surveycontDetDto.getActionId());

        // Set up the event listener BEFORE sending the originate action
        String finalPbx = pbx;
        ManagerEventListener dialEndListener = new ManagerEventListener() {
            @Override
            public void onManagerEvent(ManagerEvent event) {
                if (event instanceof DialEndEvent dialEndEvent) {
                    String destinationChannel = dialEndEvent.getDestination();
                    String dialStatus = dialEndEvent.getDialStatus();
                    logger.info("DialEndEvent received. DialStatus: {} and channel {} and conference {} ",
                            dialStatus, destinationChannel, conferenceRoom);

                    if ("ANSWER".equalsIgnoreCase(dialStatus) && destinationChannel != null &&
                            destinationChannel.contains(finalPbx)) {
                        logger.info("Scheduled Call answered, routing to customer.");
                        try {
                            callCustomer(destinationChannel, surveycontDetDto, conferenceRoom);
                        } catch (Exception e) {
                            logger.error("Error calling customer: {}", e.getMessage(), e);
                        } finally {
                            // Remove this listener after handling the event
                            logger.info("Scheduled Call , Removing event listener...");
                            managerConnection.removeEventListener(this);
                        }
                    } else {
                        logger.warn("Call was not answered. Status: {}", dialStatus);
                        // Maybe also remove the listener here after some timeout
                    }
                }
            }
        };

        managerConnection.addEventListener(dialEndListener);

        // ORIGINATE CALL setup
        OriginateAction originateAction = new OriginateAction();
        originateAction.setChannel(dialstring);
        originateAction.setCallerId(surveycontDetDto.getCustomerMobileNumber());
        originateAction.setApplication("AGI");
        originateAction.setData("AGI:async");
        originateAction.setActionId(surveycontDetDto.getActionId());
        originateAction.setAsync(true);
        originateAction.setAccount(surveycontDetDto.getCustomerMobileNumber());
        originateAction.setVariable("campaignType", "progressive");
        originateAction.setVariable("phone", surveycontDetDto.getCustomerMobileNumber());
        originateAction.setVariable("callStart", LocalDateTime.now().toString());
        originateAction.setVariable("queueName", campaignDetRequest.getSkillName());
        originateAction.setVariable("actionId", surveycontDetDto.getActionId() + "_" + surveycontDetDto.getCallUniqueId());
        originateAction.setVariable("campaignId", campaignDetRequest.getCampaignId());
        originateAction.setVariable("strategy", campaignDetRequest.getRoutingStrategy());
        originateAction.setVariable("campaignName", campaignDetRequest.getCampaignName());
        originateAction.setVariable("customerNo", surveycontDetDto.getCustomerMobileNumber());
        originateAction.setVariable("callUniqueId", surveycontDetDto.getCallUniqueId());
        originateAction.setVariable("actionidforUI", surveycontDetDto.getActionId());
        originateAction.setVariable("tenantId", tenantId);
        originateAction.setVariable("callStartTime", LocalDateTime.now().toString());
        originateAction.setVariable("AMI", "AMI");
        originateAction.setVariable("conferenceId", conferenceRoom);
        originateAction.setVariable("callMode", "Progressive");
        originateAction.setVariable("PJSIP_HEADER(add,X-actionId)", surveycontDetDto.getActionId());
        originateAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", surveycontDetDto.getCustomerMobileNumber());
        originateAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
        originateAction.setVariable("PJSIP_HEADER(add,X-callUniqueId)", surveycontDetDto.getCallUniqueId());
        setCrmHeader(originateAction, json, surveycontDetDto.getActionId());
        originateAction.setVariable("PJSIP_HEADER(add,X-CallType)", "Progressive");


        if (managerConnection.getState() == ManagerConnectionState.CONNECTED) {
            logger.info("Manager connection is active. Sending originate action...");
            ManagerResponse response = managerConnection.sendAction(originateAction);

            if (response == null) {
                logger.error("Response from Asterisk is null. Action might not have been sent correctly.");
                // Remove the listener we added earlier since we're returning
                managerConnection.removeEventListener(dialEndListener);
                return;
            }

            logger.info("Response received: {}", response.getResponse());
            logger.info("Message: {}", response.getMessage());

            if (!"Success".equals(response.getResponse())) {
                logger.warn("Failed to originate the call. Response: {}", response.getResponse());
                // Remove the listener since the call didn't succeed
                managerConnection.removeEventListener(dialEndListener);
            } else {
                logger.info("Call initiated successfully.");
                // Now we wait for the DialEndEvent which will be handled by our listener
            }
        } else {
            logger.warn("Manager connection is not connected.");
            // Remove the listener since we can't proceed
            managerConnection.removeEventListener(dialEndListener);
        }
    }

    private String getAvailableAgent(String skillName, String routingStrategy, String campaignId, String tenantId) {
        String ext = null;
        try {
            ext = campaignService.getAvailableAgent(skillName, routingStrategy, campaignId, tenantId);
        } catch (Exception e) {
            logger.error("Error getting available agent: {}", e.getMessage(), e);
        }
        return ext;

    }

    public void setCrmHeader(OriginateAction originateAction, String rawJson, String json2, String actionId) {
        try {
            if (originateAction == null) {
                logger.warn("❌ OriginateAction is null. Cannot proceed.");
                return;
            }

            // Attempt fallback if rawJson is missing
            if ((rawJson == null || rawJson.trim().isEmpty()) && actionId != null) {
                logger.warn("🔄 rawJson is null or empty. Trying fallback lookup for actionId: {}", actionId);
                rawJson = getJson(actionId);
            }

            if (rawJson == null || rawJson.trim().isEmpty()) {
                logger.warn("❗ rawJson is still null or empty for actionId: {}", actionId);
                return;
            }

            ObjectMapper mapper = new ObjectMapper();
            ObjectNode mergedNode = mapper.createObjectNode();

            // Parse and flatten rawJson
            JsonNode rootNode1 = mapper.readTree(rawJson.trim());
            if (rootNode1.has("var1") && rootNode1.get("var1").isObject()) {
                rootNode1 = mergeVar1IntoRoot(rootNode1);
            }
            if (rootNode1.isObject()) {
                mergedNode.setAll((ObjectNode) rootNode1);
            } else {
                logger.warn("⚠️ rawJson is not a valid JSON object. Skipping rawJson merge.");
            }

            // Parse and merge json2 only if it's a valid object
            if (json2 != null && !json2.trim().isEmpty()) {
                try {
                    JsonNode rootNode2 = mapper.readTree(json2.trim());

                    if (rootNode2.has("var1") && rootNode2.get("var1").isObject()) {
                        rootNode2 = mergeVar1IntoRoot(rootNode2);
                    }

                    if (rootNode2.isObject()) {
                        mergedNode.setAll((ObjectNode) rootNode2); // Override rawJson if duplicate keys
                    } else {
                        logger.warn("⚠️ json2 is not a JSON object. Skipping merge. Input: {}", json2);
                    }
                } catch (JsonProcessingException je) {
                    logger.error("❌ Failed to parse json2: '{}', error: {}", json2, je.getMessage());
                }
            }

            // Convert to compact and double-escaped JSON for SIP header
            String compactJson = mapper.writeValueAsString(mergedNode);
            String doubleEncodedJson = mapper.writeValueAsString(compactJson);

            originateAction.setVariable("PJSIP_HEADER(add,Crmdata)", doubleEncodedJson);
            logger.info("✅ CRM header set successfully for actionId: {} with merged JSON", actionId);

        } catch (JsonProcessingException e) {
            logger.error("❌ JSON processing error while setting CRM header for actionId: {}", actionId, e);
        } catch (Exception e) {
            logger.error("❌ Unexpected error while setting CRM header for actionId: {}", actionId, e);
        }
    }

    private JsonNode mergeVar1IntoRoot(JsonNode rootNode) {
        if (rootNode instanceof ObjectNode) {
            ObjectNode rootObj = (ObjectNode) rootNode;
            JsonNode var1Node = rootNode.get("var1");

            if (var1Node != null && var1Node.isObject()) {
                var1Node.fields().forEachRemaining(entry -> {
                    rootObj.set(entry.getKey(), entry.getValue());
                });
                rootObj.remove("var1");
            }
        }
        return rootNode;
    }


    public void setCrmHeader(OriginateAction originateAction, String rawJson, String actionId) {
        try {
            if (originateAction == null) {
                logger.warn("OriginateAction is null. Cannot proceed.");
                return;
            }

            if (rawJson == null) {
                logger.warn("Raw JSON is null or empty. Attempting to retrieve from actionId: {}", actionId);
                rawJson = getJson(actionId);
            }

            if (rawJson == null || rawJson.isEmpty()) {
                logger.warn("JSON is still null or empty after attempting retrieval for actionId: {}", actionId);
                return;
            }

            ObjectMapper mapper = new ObjectMapper();
            JsonNode rootNode = mapper.readTree(rawJson);

            if (rootNode.has("var1") && rootNode.get("var1").isObject()) {
                ObjectNode rootObject = (ObjectNode) rootNode;
                JsonNode var1Node = rootNode.get("var1");

                var1Node.fields().forEachRemaining(entry -> {
                    rootObject.set(entry.getKey(), entry.getValue());
                });

                rootObject.remove("var1");
            }

            // First compact string (flat object), then escape it once more for safe header setting
            String compactJson = mapper.writeValueAsString(rootNode);
            String doubleEncodedJson = mapper.writeValueAsString(compactJson); // escape quotes, etc.

            originateAction.setVariable("PJSIP_HEADER(add,Crmdata)", doubleEncodedJson);
            logger.info("CRM header set successfully for actionId: {}", actionId);

        } catch (JsonProcessingException e) {
            logger.error("JSON processing error while setting CRM header for actionId: {}", actionId, e);
        } catch (Exception e) {
            logger.error("Unexpected error while setting CRM header for actionId: {}", actionId, e);
        }
    }


    private String getJson(String actionId) {
        if (customerDetailJson != null && customerDetailJson.containsKey(actionId)) {
            return customerDetailJson.get(actionId);
        }
        return null;
    }

    public synchronized void callCustomer(String destinationChannel, DynamicContactDetDto contactDet, String conferenceId) {
        logger.info("Initiating call to agent. DestinationChannel: {}, customer: {}", destinationChannel, contactDet.getCustomerMobileNumber());


//        String siptrunk = "callanywhere-jio";
//        String trunktype = "sip";

        try {

            String dialstring = getTruckType(contactDet.getTenantId()).equalsIgnoreCase("pjsip") ? "PJSIP/" + contactDet.getCustomerMobileNumber() + "@" + getSipTruck(contactDet.getTenantId()) : "SIP/" +  getSipTruck(contactDet.getTenantId())  + "/" + contactDet.getCustomerMobileNumber();
            logger.info("Dial string: {} and actionId : {}", dialstring, contactDet.getActionId());

//            AgiAction setVarAction = new AgiAction();
//            setVarAction.setChannel(destinationChannel);
//            setVarAction.setCommand("SET VARIABLE conferenceId \"" + conferenceId + "\"");
//            setVarAction.setActionId(UUID.randomUUID().toString());
//            managerConnection.sendAction(setVarAction);

            conferenceTransferService.progressiveCallHangup(destinationChannel, conferenceId);
            AgiAction agiAction = new AgiAction();
            agiAction.setChannel(destinationChannel);
            agiAction.setCommand("Exec Dial " + dialstring);
            agiAction.setActionId(contactDet.getActionId() + "_" + contactDet.getCallUniqueId());
            agiAction.setCommandId(UUID.randomUUID().toString());
            logger.info("Dialing the customer...");
            ManagerResponse response = managerConnection.sendAction(agiAction);

//            conferenceTransferService.progressiveCallForConference(destinationChannel,conferenceId);
            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                logger.warn("Async AGI command failed. Consider enabling Async AGI in the dial plan.");
            } else {
                logger.info("Async AGI command executed successfully.");
            }
        } catch (Exception e) {
            logger.error("Error executing Async AGI command: {}", e.getMessage(), e);
        }
    }


    @Async
    protected String dialfromCampaign(CampaignDetRequest campaignDetRequest, String request, DynamicContactDetDto surveycontDetDto) throws Exception {
        logger.info("Dial Request : " + request.toString());

        customerDetailJson.put(surveycontDetDto.getActionId(), request);
        customerDetailJson.put(surveycontDetDto.getCustomerMobileNumber(), request);
        String dialingMode = campaignDetRequest.getDailingMode();
        String tenantId = campaignDetRequest.getTenantId();

        String dialingOption = campaignDetRequest.getDailingoption();
        if (dialingMode != null && dialingOption != null && dialingMode.equalsIgnoreCase("progressive") && dialingOption.equalsIgnoreCase("Agent Based")) {
            try {
//                progressiveDial(campaignDetRequest, surveycontDetDto, request);
                logger.info("On Progressive Dial : " + request);
                return "Success";
            } catch (Exception e) {
                logger.info("Prgressive Dial : " + e.getMessage());
                return "Failure";
            }
        } else {
            logger.info("This Call for Predictive Continue ...");
        }

        try {
            logger.info("Dialing customer phone number: {}", surveycontDetDto.getCustomerMobileNumber());
            String dialstring = getTruckType(tenantId).equalsIgnoreCase("pjsip") ? "PJSIP/" + surveycontDetDto.getCustomerMobileNumber() + "@" + getSipTruck(tenantId) : "SIP/" + getSipTruck(tenantId) + "/" + surveycontDetDto.getCustomerMobileNumber();
            logger.info("Dial string: {} and actionId : {}", dialstring, surveycontDetDto.getActionId());

            // ORIGINATE CALL
            OriginateAction originateAction = new OriginateAction();
            originateAction.setChannel(dialstring);
            originateAction.setCallerId(surveycontDetDto.getOuterCallerId());
            originateAction.setApplication("AGI");
            originateAction.setData("AGI:async");
            originateAction.setActionId(surveycontDetDto.getActionId());
            originateAction.setAsync(true);
            originateAction.setAccount(surveycontDetDto.getCustomerMobileNumber());
            originateAction.setVariable("campaignType", "predictive");
            originateAction.setVariable("queueName", campaignDetRequest.getSkillName());
            originateAction.setVariable("actionId", surveycontDetDto.getActionId() + "_" + surveycontDetDto.getCallUniqueId());
            originateAction.setVariable("campaignId", campaignDetRequest.getCampaignId());
            originateAction.setVariable("strategy", campaignDetRequest.getRoutingStrategy());
            originateAction.setVariable("campaignName", campaignDetRequest.getCampaignName());
            originateAction.setVariable("customerNo", surveycontDetDto.getCustomerMobileNumber());
            originateAction.setVariable("callUniqueId", surveycontDetDto.getCallUniqueId());
            originateAction.setVariable("actionidforUI", surveycontDetDto.getActionId());
            originateAction.setVariable("callMode", campaignDetRequest.getDailingMode());
            originateAction.setVariable("callStartTime", LocalDateTime.now().toString());
            originateAction.setVariable("tenantId", tenantId);
            originateAction.setVariable("AMI", "AMI");

            if (campaignDetRequest.getRoutingStrategy().equalsIgnoreCase("ringall")) {
                originateAction.setVariable("ringall", "ringall");
            } else {
                logger.info("Not Ring All and Strategy {} ", campaignDetRequest.getRoutingStrategy());
            }

            if (managerConnection.getState() == ManagerConnectionState.CONNECTED) {
                logger.info("Manager connection is active. Sending originate action...");
                ManagerResponse response = managerConnection.sendAction(originateAction);

                if (response == null) {
                    logger.error("Response from Asterisk is null. Action might not have been sent correctly.");
                    return "Failure";
                }


                logger.info("Response received: {}", response.getResponse());
                logger.info("Message: {}", response.getMessage());
                if ("Success".equals(response.getResponse())) {
                    logger.info("Call initiated successfully.");
                    return "Success";
//                    final String expectedActionId = originateAction.getActionId();
//                    final CompletableFuture<String> originateResult = new CompletableFuture<>();
//                    ManagerEventListener listener = event -> {
//                        if (event instanceof OriginateResponseEvent) {
//                            OriginateResponseEvent ore = (OriginateResponseEvent) event;
//                            // Match only our originate
//                            if (expectedActionId != null && expectedActionId.equals(ore.getActionId())) {
//                                String res = ore.getResponse();
//                                String reason = String.valueOf(ore.getReason());
//                                String chan = ore.getChannel();
//
//                                logger.info("OriginateResponseEvent for actionId {} => response={}, reason={}, channel={}",
//                                        ore.getActionId(), res, reason, chan);
//
//                                if (!originateResult.isDone()) {
//                                    if ("Success".equalsIgnoreCase(res)) {
//                                        originateResult.complete("Success");
//                                    } else {
//                                        // include more context if available
//                                        String detail = ore.getReason() != null ? (" reason=" + ore.getReason()) : "";
//                                        originateResult.complete("Failure" + detail);
//                                    }
//                                }
//                            }
//                        }
//                    };
//
//                    try {
//                        managerConnection.addEventListener(listener);
//                        return originateResult.get(5, java.util.concurrent.TimeUnit.SECONDS);
//                    } catch (java.util.concurrent.TimeoutException te) {
//                        logger.warn("Timed out waiting for OriginateResponseEvent for actionId {}", expectedActionId);
//                        return "Failure:Timeout";
//                    } finally {
//                        try {
//                            managerConnection.removeEventListener(listener);
//                        } catch (Exception ignore) {
//                            logger.warn("removeEventListener for OriginateResponseEvent for actionId {}", expectedActionId);
//                        }
//                    }
                } else {
                    logger.warn("Failed to originate the call. Response: {}", response.getResponse());

                    return "Failure";
                }
            } else {
                logger.warn("Manager connection is not connected.");
                return "Failure";
            }
        } catch (Exception e) {
            logger.error("An error occurred during the dial process: {}", e.getMessage(), e);

            return "Failure";
        }

    }


    private String getProgressiveExtn(String queue) {
        String extn = null;
        try {
            extn = campaignService.getAvailAgentFromQueueProgressive(queue);
            logger.info("Progressive Agent Ext : " + extn);
        } catch (Exception e) {
            logger.error(e.getMessage());
            e.printStackTrace();
        }
        return extn;
    }

    private String getProgressiveExtnforCallBack(String queue) {
        String extn = null;
        try {
            extn = campaignService.getAvailAgentFromQueueProgressiveScheduled(queue);
            logger.info("Agent Ext for Call Back : " + extn);
        } catch (Exception e) {
            logger.error(e.getMessage());
            e.printStackTrace();
        }
        return extn;
    }

    //08/07
    private String getPredictiveExtn(String queue) {
        String extn = null;
        try {
            extn = campaignService.getAvailAgentFromQueue(queue);
            logger.info("Agent Ext : " + extn);
        } catch (Exception e) {
            logger.error(e.getMessage());
            e.printStackTrace();
        }
        return extn;
    }


//    private void processCallApi(SurveyContactDetDto surveycontDetDto, String campaignName, String Queue) {
//        logger.info(
//                "**** Inside Thread API Thread API request****");
//        Unirest.setTimeouts(0, 0);
//        try {
//            String request = getString(surveycontDetDto, campaignName, Queue);
//            String actionId = surveycontDetDto.getActionId();
//            logger.info("Request :" + request);
//            HttpResponse<String> response = Unirest.post(callApiAutoCall)
//                    .header("Content-Type", "application/json")
//                    .body(request)
//                    .asString();
//            listOfActionIdStore.add(actionId);
//            if (response.getBody().contains(actionId) && response.getBody().contains("success")) {
//                if (listOfActionIdStore.contains(actionId)) {
//                    logger.info("Response for this : " + surveycontDetDto.getActionId() + " " + surveycontDetDto.getPhone() + " : call done..");
//                }
//            } else if (response.getBody().contains("error")) {
//                logger.info("Response : " + response.getBody());
//            }
//            logger.info("**** Inside Thread API Thread API response****");
//            logger.info("OutBound API Response :" + response.getBody());
//        } catch (UnirestException e1) {
//            logger.info("**** Inside Exception clause API Thread API ****");
//            logger.error(e1.getMessage());
//            e1.printStackTrace();
//        }
//    }

    private String getString(DynamicContactDetDto surveycontDetDto, String campaignName, CampaignDetRequest campaigndetRequest, String Queue, DateFormat dateTimeformat, String uniqueId) throws ParseException {

        String productID = surveycontDetDto.getLanguage() + "_" + surveycontDetDto.getSubskill_set();
//        String uniqueId = generateUniqueID(surveycontDetDto.getCustomerMobileNumber());
        Map<String, String> mapDynamicFields = surveycontDetDto.getMapDynamicFields();

        String actionIdPlusUniqueId = surveycontDetDto.getActionId() + "_" + uniqueId;

// Iterate over the map and print key-value pairs
//        mapDynamicFields.forEach((key, value) -> {
//            System.out.println("Key: " + key + ", Value: " + value);
//        });

//        mapDynamicFields.put("calluniqueid", uniqueId);
//        String queueId = campaigndetRequest.getQueueName();
//        mapDynamicFields.put("queue", queueId);
//        mapDynamicFields.put("queueName", getSkillsetName(queueId));
//        mapDynamicFields.put("campaingnname", campaigndetRequest.getCampaignName());
//        mapDynamicFields.put("actionid", surveycontDetDto.getActionId());
//        mapDynamicFields.put("actionidforUI", surveycontDetDto.getActionId());
//        String actionIdPlusUniqueId = surveycontDetDto.getActionId() + "_" + uniqueId;
//        mapDynamicFields.put("actionidforHangUp", actionIdPlusUniqueId);


//Last 4 Digits	Total Due	Minimum Payment	Due Date	Sub Skillset

        Map<String, String> newMap = new HashMap<>();


        String lastDigits = mapDynamicFields.get("Last 4 Digits"); // Retrieve last 4 digits
        String amount = mapDynamicFields.get("Minimum Payment"); // Retrieve total due amount
        String payment = mapDynamicFields.get("Total Due");  // Retrieve minimum payment
        String duedate = mapDynamicFields.get("Due Date"); // Retrieve due date
        Date dueDate = dateTimeformat.parse(duedate);
        Long dueUnixTime = dueDate.getTime() / 1000;


        newMap.put("amount", amount); // Total Due
        newMap.put("payment", payment); // Minimum Payment
        newMap.put("productid", mapDynamicFields.get("Sub Skillset")); // Sub Skillset
        newMap.put("unixtime", String.valueOf(dueUnixTime));
        newMap.put("duedate", duedate); // DUE Date
        newMap.put("timezone", "GST");
        newMap.put("lastdigits", lastDigits); // Last 4 Digits




/*
        "amount": "15.67",
		"productid": "CreditCard",
		"duedate": "2024-05-05  23:30:00 PM",
		"unixtime": "1714937400",
		"timezone": "GST",
		"last4digit": "5783"
 */



        /*
         * Date dueDate = dateTimeformat.parse(surveycontDetDto.getDueDate()); Long
         * dueUnixTime = dueDate.getTime() / 1000;
         */
/*		return "{\r\n    \"outcallerid\": \"044288407\",\r\n    \"siptrunk\": \"Avaya\",\r\n  "
		+ "  \"phone\": \"" + surveycontDetDto.getCustomerMobileNumber() + "\",\r\n   "
		+ "\"language\": \"" + surveycontDetDto.getLanguage() + "\",\r\n "
		+ "  \"productid\": \"" + productID + "\",\r\n   "
		+ " \"amount\": \"" + surveycontDetDto.getMinPayment() + "\",\r\n    "
		+ " \"last4digit\": \"" + surveycontDetDto.getLastFourDigits() + "\",\r\n "
		+ "   \"duedate\": \"" + surveycontDetDto.getDueDate() + "\",\r\n   "
		+ " \"campaingnname\": \"" + campaignName + "\",\r\n"
		+ "  \"unixtime\": \"" + dueUnixTime + "\",\r\n    \"timezone\": \"GST\",\r\n    \"dialplan\": \"" + Queue + "\",\r\n   "
		+ " \"actionid\": \"" + surveycontDetDto.getActionId() + "\"\r\n}";
		*/


//        String data = "{\r\n \"actionid\":\"" + actionIdPlusUniqueId + "\",\r\n"
//                + "\"outcallerid\":\"" + surveycontDetDto.getOuterCallerId() + "\",\r\n"
//                + "\"siptrunk\":\"" + sipTruck + "\",\r\n"
//                + "\"trunktype\":\"" + truckType + "\",\r\n"
//                + "\"phone\":\"" + surveycontDetDto.getCustomerMobileNumber() + "\",\r\n"
//                + "\"agent\":\"" + "" + "\",\r\n"
//                + "\"dialplan\":\"" + campaigndetRequest.getQueue() + "\",\r\n"
//                + "\"callmode\":\"" + campaigndetRequest.getDailingMode() + "\",\r\n"
//                + " \"campaingnname\": \"" + campaigndetRequest.getCampaignName() + "\",\r\n"
////                + "}";
//                + "\"var1\":" + getDynamicString
//                (mapDynamicFields) + "\r\n"
//                + "}";


//                "    \"var1\": {\r\n" +
//                "        \"amount\": \"" + mapDynamicFields.get("amount") + "\",\r\n" +
//                "        \"productid\": \"" + mapDynamicFields.get("productid") + "\",\r\n" +
//                "        \"duedate\": \"" + mapDynamicFields.get("duedate") + "\",\r\n" +
//                "        \"unixtime\": \"" + mapDynamicFields.get("unixtime") + "\",\r\n" +
//                "        \"timezone\": \"" + mapDynamicFields.get("timezone") + "\",\r\n" +
//                "        \"last4digit\": \"" + mapDynamicFields.get("last4digit") + "\"\r\n" +
//                "    }\r\n" +
//                "}";


        return "{\r\n" + "    \"actionid\": \"" + actionIdPlusUniqueId + "\",\r\n" + "    \"outcallerid\": \"" + surveycontDetDto.getOuterCallerId() + "\",\r\n" + "    \"siptrunk\": \"" + getSipTruck(campaigndetRequest.getTenantId()) + "\",\r\n" + "    \"trunktype\": \"" + getTruckType(campaigndetRequest.getTenantId()) + "\",\r\n" + "    \"phone\": \"" + surveycontDetDto.getCustomerMobileNumber() + "\",\r\n" + "    \"agent\": \"\",\r\n" + "    \"dialplan\": \"" + campaigndetRequest.getQueue() + "\",\r\n" +
                //\"timezone\": \"GST\"
                "    \"callmode\": \"ivr\",\r\n" + "    \"campaingnname\": \"" + campaigndetRequest.getCampaignName() + "\",\r\n" + "\"var1\":" + getDynamicString(newMap) + "\r\n" + "}";

    }

    private String getAgentBasedString(DynamicContactDetDto surveycontDetDto, CampaignDetRequest campaigndetRequest, String campaignName, String Queue, DateFormat dateTimeformat, String extn, String uniqueId) throws ParseException {
        String productID = surveycontDetDto.getLanguage() + "_" + surveycontDetDto.getSubskill_set();

//        String uniqueId = generateUniqueID(surveycontDetDto.getCustomerMobileNumber());
        Map<String, String> mapDynamicFields = surveycontDetDto.getMapDynamicFields();

        String queueId = campaigndetRequest.getQueueName();
        mapDynamicFields.put("queue", queueId);
        mapDynamicFields.put("queueName", campaigndetRequest.getSkillName());
        mapDynamicFields.put("campaingnname", campaigndetRequest.getCampaignName());
        mapDynamicFields.put("actionid", surveycontDetDto.getActionId());
        mapDynamicFields.put("actionidforUI", surveycontDetDto.getActionId());
        mapDynamicFields.put("calluniqueid", uniqueId);
        String actionIdPlusUniqueId = surveycontDetDto.getActionId() + "_" + uniqueId;
        mapDynamicFields.put("actionidforHangUp", actionIdPlusUniqueId);
        String tenantName = getTenantName(campaigndetRequest.getTenantId());
        mapDynamicFields.put("tenantName", tenantName);

        String data = "{\r\n \"actionid\":\"" + actionIdPlusUniqueId + "\",\r\n" + "\"outcallerid\":\"" + surveycontDetDto.getOuterCallerId() + "\",\r\n" + "\"siptrunk\":\"" + getSipTruck(campaigndetRequest.getTenantId()) + "\",\r\n" + "\"trunktype\":\"" + getTruckType(campaigndetRequest.getTenantId()) + "\",\r\n" + "\"phone\":\"" + surveycontDetDto.getCustomerMobileNumber() + "\",\r\n" + "\"agent\":\"" + extn + "\",\r\n" + "\"dialplan\":\"" + getPredictiveDialplan(campaigndetRequest.getTenantId()) + "\",\r\n" + "\"callmode\":\"" + campaigndetRequest.getDailingMode() + "\",\r\n" + " \"campaingnname\": \"" + campaigndetRequest.getCampaignName() + "\",\r\n" + " \"tenantName\": \"" + tenantName + "\",\r\n"
//                + "}";
                + "\"var1\":" + getDynamicString(mapDynamicFields) + "\r\n" + "}";
        return data;
    }

    private String getSkillsetName(String queueId) {
        return campaignService.getSkillSetName(queueId);
    }

    public static String generateUniqueID(String mobileNumber) {
        String cleanedMobile = mobileNumber.replaceAll("[^\\d]", "");

        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMddHHmmss");
        String currentDateTime = dateFormat.format(new Date());
        String uniqueId = cleanedMobile + currentDateTime;
        logger.debug("Generated Unique ID: " + uniqueId);
        //  System.out.println("Generated Unique ID: " + uniqueId);
        return uniqueId;
    }

    private String getPredictiveString(DynamicContactDetDto surveycontDetDto, CampaignDetRequest campaigndetRequest, String campaignName, String Queue, DateFormat dateTimeformat, String extn, String uniqueId) throws ParseException {
//        String productID = surveycontDetDto.getLanguage() + "_" + surveycontDetDto.getSubskill_set();
//
//        Map<String, String> mapDynamicFields = surveycontDetDto.getMapDynamicFields();

        String productID = surveycontDetDto.getLanguage() + "_" + surveycontDetDto.getSubskill_set();
        //  String uniqueId = generateUniqueID(surveycontDetDto.getCustomerMobileNumber());
        Map<String, String> mapDynamicFields = surveycontDetDto.getMapDynamicFields();
        mapDynamicFields.put("calluniqueid", uniqueId);
        String queueId = campaigndetRequest.getQueueName();
        mapDynamicFields.put("queue", queueId);
        mapDynamicFields.put("queueName", campaigndetRequest.getSkillName());
        mapDynamicFields.put("campaingnname", campaigndetRequest.getCampaignName());
        mapDynamicFields.put("actionid", surveycontDetDto.getActionId());
        mapDynamicFields.put("actionidforUI", surveycontDetDto.getActionId());
        String actionIdPlusUniqueId = surveycontDetDto.getActionId() + "_" + uniqueId;
        mapDynamicFields.put("actionidforHangUp", actionIdPlusUniqueId);
        String data = "{\r\n" + "  \"actionid\":\"" + actionIdPlusUniqueId + "\",\r\n" + "  \"outcallerid\":\"" + surveycontDetDto.getOuterCallerId() + "\",\r\n" + "  \"siptrunk\":\"" + getSipTruck(campaigndetRequest.getTenantId()) + "\",\r\n" + "  \"trunktype\":\"" + getTruckType(campaigndetRequest.getTenantId()) + "\",\r\n" + "  \"phone\":\"" + surveycontDetDto.getCustomerMobileNumber() + "\",\r\n" + "  \"agent\":\"" + Queue + "\",\r\n" + "  \"dialplan\":\"" + getPredictiveDialplan(campaigndetRequest.getTenantId()) + "\",\r\n" + "  \"callmode\":\"" + campaigndetRequest.getDailingMode() + "\",\r\n" + "  \"campaingnname\":\"" + campaigndetRequest.getCampaignName() + "\",\r\n" + "  \"var1\":" + getDynamicString(mapDynamicFields) + "\r\n" + "}";


//        "{\r\n \"actionid\":\"" + actionIdPlusUniqueId + "\",\r\n"
//                + "\"outcallerid\":\""+surveycontDetDto.getOuterCallerId()+"\",\r\n"
//                + "\"siptrunk\":\""+sipTruck+"\",\r\n"
//                + "\"trunktype\":\""+truckType+"\",\r\n"
//                + "\"phone\":\"" + surveycontDetDto.getCustomerMobileNumber() + "\",\r\n"
//                + "\"agent\":\"" + Queue + "\",\r\n"
//                + "\"dialplan\":\"" + predictiveDialplan + "\",\r\n"
//                + "\"callmode\":\"" + campaigndetRequest.getDailingMode() + "\",\r\n"
//                + " \"campaingnname\": \"" + campaigndetRequest.getCampaignName() + "\",\r\n"
//                + "\"var1\":" + getDynamicString
//                (mapDynamicFields) + "\r\n"
//                + "}";
//                + " \"var1\":\" \"\r\n"
//                + "}";

        logger.debug("Get Predictive String Request Body : " + data);
//
        return data;
    }


    public static String getDynamicString(Map<String, String> mapDynamicFields) {
        String dynamicdata = null;
        StringBuilder str = new StringBuilder();
        try {
            int j = mapDynamicFields.size();
            int i = 0;
            str.append("{");
            for (Iterator<Map.Entry<String, String>> it = mapDynamicFields.entrySet().iterator(); it.hasNext(); ) {
                i++;
                Map.Entry<String, String> entry = it.next();
                str.append("\"" + entry.getKey() + "\"");
                str.append(":");
                str.append("\"" + entry.getValue() + "\"");
                if (i < j) {
                    str.append(",");
                }
            }
            str.append("}");
            dynamicdata = str.toString();
        } catch (Exception e) {

        }
        return dynamicdata;
    }


    @PostMapping("/createCampaign")
    public ResponseEntity<GenericResponse> createCampaign(@RequestBody CampaignDetRequest campaignDetRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.createCampaign(campaignDetRequest);
    }

    @GetMapping("/getCampaignDetail")
    public ResponseEntity<GenericResponse> getCampaignDetail(@RequestParam String userGroup) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking Get Campaign Detail for the User Group ID :" + userGroup);
        return campaignService.getCampaignDetail(userGroup);
    }

    @GetMapping("/getCampaignDetailAll")
    public ResponseEntity<GenericResponse> getCampaignDetailAll() throws ParseException, JsonParseException, JsonMappingException, IOException {
        GenericResponse genericResponse = new GenericResponse();
        List<CampaignDetRequest> campaignDetList = null;
        try {
            campaignDetList = campaignService.getCampaignDetList();
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getCampaignDetailAll " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @PostMapping("/updateCampaign")
    public ResponseEntity<GenericResponse> updateCampaign(@RequestBody CampaignDetRequest campaignDetRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Updating Campaign Detail");
        return campaignService.updateCampaign(campaignDetRequest);
    }


    //    @PostMapping("/updateCallDetail")
//    public ResponseEntity<GenericResponse> updateCallDetail(@RequestBody UpdateAutoCallRequest updateAutoCallRequest)
//            throws ParseException, JsonParseException, JsonMappingException, IOException {
//        logger.info("**********UPDATE CALL DETAILS INPUT**********");
//        logger.info("getActionid: " + updateAutoCallRequest.getActionid());
//        logger.info("getPhone: " + updateAutoCallRequest.getPhone());
//        logger.info("getCallstart: " + updateAutoCallRequest.getCallstart());
//        logger.info("getCallanswer: " + updateAutoCallRequest.getCallanswer());
//        logger.info("getCallend: " + updateAutoCallRequest.getCallend());
//        logger.info("getCalltalktime: " + updateAutoCallRequest.getCalltalktime());
//        logger.info("getCallduration: " + updateAutoCallRequest.getCallduration());
//        logger.info("getDisposition: " + updateAutoCallRequest.getDisposition());
//        logger.info("getDialstatus: " + updateAutoCallRequest.getDialstatus());
//        logger.info("getHangupcode: " + updateAutoCallRequest.getHangupcode());
//        logger.info("getHangupreason: " + updateAutoCallRequest.getHangupreason());
//        logger.info("getHanguptext: " + updateAutoCallRequest.getHanguptext());
//
//
//        UpdateCallDetRequest updateCallDetRequest = new UpdateCallDetRequest();
//        updateCallDetRequest.setCallDuration(updateAutoCallRequest.getCallduration());
//        updateCallDetRequest.setContactId(updateAutoCallRequest.getActionid());
//        updateCallDetRequest.setCallerResponse("0");
//        //Added on 28022024
//        if (updateAutoCallRequest.getDisposition() != null)
//            updateCallDetRequest.setCallStatus(updateAutoCallRequest.getDisposition());
//
//        else if (updateAutoCallRequest.getDialstatus() != null)
//            updateCallDetRequest.setCallStatus(updateAutoCallRequest.getDialstatus());
//            //
//
//            //	if("ANSWER".equalsIgnoreCase(updateAutoCallRequest.getDialstatus()))
//            //	updateCallDetRequest.setCallStatus("ANSWERED");
//        else
//            updateCallDetRequest.setCallStatus(updateAutoCallRequest.getDialstatus());
//        updateCallDetRequest.setHangupcode(updateAutoCallRequest.getHangupcode());
//        return campaignService.updateCallDetail(updateCallDetRequest);
//    }

    @PostMapping("/updateCallDetail")
    public ResponseEntity<GenericResponse> updateCallDetail(@RequestBody UpdateAutoCallRequest updateAutoCallRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {

        logger.info("********** UPDATE CALL DETAILS INPUT **********");
        UpdateCallDetRequest updateCallDetRequest = new UpdateCallDetRequest();
        logger.info(updateAutoCallRequest.toString());
        updateCallDetRequest.setCallduration(String.valueOf(updateAutoCallRequest.getCallduration()));
        logger.debug("ActionId + CallUniqueId : " + updateAutoCallRequest.getActionid());
        String[] parts = updateAutoCallRequest.getActionid().split("_");
        String actionID = parts[0];
        String extractedUniqueId = parts[1];
        updateCallDetRequest.setActionid(actionID);
        logger.debug("ActionId : " + actionID + ", Call UniqueId : " + extractedUniqueId);
        if (updateAutoCallRequest.getCalluniqueid() == null || updateAutoCallRequest.getCalluniqueid().equalsIgnoreCase(null) || updateAutoCallRequest.getCalluniqueid().isEmpty()) {
            logger.info("ActionId : " + actionID + ", Call UniqueId : " + extractedUniqueId);
            updateCallDetRequest.setUniqueid(extractedUniqueId);
        } else {
            updateCallDetRequest.setUniqueid(updateAutoCallRequest.getCalluniqueid());
        }


//        updateCallDetRequest.setActionid(updateAutoCallRequest.getActionid());
        updateCallDetRequest.setPhone(updateAutoCallRequest.getPhone());
        String answeredBy = updateAutoCallRequest.getPbxExtn();
        logger.info("This call was answered for actionId {} by {}", actionID, updateAutoCallRequest.getPbxExtn());
        if (answeredBy != null && !answeredBy.equalsIgnoreCase("null") && answeredBy.equalsIgnoreCase("MACHINE")) {
            updateCallDetRequest.setDisposition("VOICE MAIL");
        } else {
            updateCallDetRequest.setDisposition(updateAutoCallRequest.getDisposition());
        }
        updateCallDetRequest.setDialstatus(updateAutoCallRequest.getDialstatus());
        updateCallDetRequest.setHangupcode(updateAutoCallRequest.getHangupcode());
        updateCallDetRequest.setSurveyrating(updateAutoCallRequest.getSurveyrating());
        updateCallDetRequest.setCallStartTime(updateAutoCallRequest.getCallstart());
        updateCallDetRequest.setCallEndTime(updateAutoCallRequest.getCallend());
        updateCallDetRequest.setHangupreason(updateAutoCallRequest.getHangupreason());
        updateCallDetRequest.setHanguptext(updateAutoCallRequest.getHanguptext());
        updateCallDetRequest.setCallduration(updateAutoCallRequest.getCallduration());
        updateCallDetRequest.setCallanswer(updateAutoCallRequest.getCallanswer());
        updateCallDetRequest.setSurveyrating(updateAutoCallRequest.getSurveyrating());
        updateCallDetRequest.setCalltalktime(updateAutoCallRequest.getCalltalktime());
        updateCallDetRequest.setDispositionSide(updateAutoCallRequest.getDispositionSide());
        if (!actionID.equals("0")) {
            String tenantId = campaignService.getTenantIdbyActionId(actionID);
            logger.info("Tenant Id for this ActionId : {} is : {}", actionID, tenantId);
            updateCallDetRequest.setTenantId(tenantId);
        } else {
            updateCallDetRequest.setTenantId("");
        }

//        String actionID = updateAutoCallRequest.getActionid();

//        if (callBackSchedulerList.contains(actionID)) {
//            updateCallDetRequest.setDisposition("RESCHEDULE");
//            logger.info("For this ActionId : {} is RESCHEDULE for Call Back and remove from callBack Scheduler List", actionID);
//            callBackSchedulerList.remove(actionID);
//        } else {
//            logger.info("This Action Id not in callBack Scheduler List : {}", actionID);
//        }


        if (AgentAlreadyInCall.containsValue(actionID)) {
            AgentAlreadyInCall.values().remove(actionID);
            logger.info("Remaining Agent still in call : " + AgentAlreadyInCall.toString());
        } else {
            logger.info("This is not a progressive call : " + AgentAlreadyInCall.toString());
        }

        if (remListforRetry.contains(actionID)) {
            remListforRetry.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from rem List for Retry", actionID);
        } else {
            logger.info("This Action Id not in retry contact list : {}", actionID);
        }

        if (newRemList.contains(actionID)) {
            newRemList.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from remove List for New", actionID);
        } else {
            logger.info("This Action Id not in New contact list : {}", actionID);
        }

        if (schedulerActionId.contains(actionID)) {
            schedulerActionId.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from remove List for Scheduled Call", actionID);
        } else {
            logger.info("This Action Id not in Scheduled Call contact list : {}", actionID);
        }

        if (newRemListPredictive.contains(actionID)) {
            newRemListPredictive.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from Predictive List", actionID);
        } else {
            logger.info("This Action Id not in Predictive Call contact list : {}", actionID);
        }
        if (RemListPredictiveRetry.contains(actionID)) {
            RemListPredictiveRetry.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from Predictive Retry List", actionID);
        } else {
            logger.info("This Action Id not in availble in Retry Predictive Call contact list : {}", actionID);
        }


        if (customerDetailJson.containsValue(actionID)) {
            customerDetailJson.remove(actionID);
            logger.info("This Action Id is remove from customerDetailJson map : {}", actionID);
        } else {
            logger.info("This Action Id not in availble in customerDetailJson map : {}", actionID);
        }

//        return campaignService.updateCallDetail(updateCallDetRequest)

        return campaignService.updateCallDetailbySP(updateCallDetRequest);
    }

    public void updateCallDetailSP(UpdateAutoCallRequest updateAutoCallRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {

        logger.info("********** UPDATE CALL DETAILS INPUT FROM AMI **********");
        UpdateCallDetRequest updateCallDetRequest = new UpdateCallDetRequest();
        logger.info(updateAutoCallRequest.toString());
        updateCallDetRequest.setCallduration(String.valueOf(updateAutoCallRequest.getCallduration()));
        logger.debug("ActionId + CallUniqueId : " + updateAutoCallRequest.getActionid());
        String[] parts = updateAutoCallRequest.getActionid().split("_");
        String actionID = parts[0];
        String extractedUniqueId = parts[1];
        updateCallDetRequest.setActionid(actionID);
        logger.debug("ActionId : " + actionID + ", Call UniqueId : " + extractedUniqueId);
        if (updateAutoCallRequest.getCalluniqueid() == null || updateAutoCallRequest.getCalluniqueid().equalsIgnoreCase(null) || updateAutoCallRequest.getCalluniqueid().isEmpty()) {
            logger.info("ActionId : " + actionID + ", Call UniqueId : " + extractedUniqueId);
            updateCallDetRequest.setUniqueid(extractedUniqueId);
        } else {
            updateCallDetRequest.setUniqueid(updateAutoCallRequest.getCalluniqueid());
        }


//        updateCallDetRequest.setActionid(updateAutoCallRequest.getActionid());
        updateCallDetRequest.setPhone(updateAutoCallRequest.getPhone());
        String answeredBy = updateAutoCallRequest.getPbxExtn();
        logger.info("This call was answered for actionId {} by {}", actionID, updateAutoCallRequest.getPbxExtn());
        if (answeredBy != null && !answeredBy.equalsIgnoreCase("null") && answeredBy.equalsIgnoreCase("MACHINE")) {
            updateCallDetRequest.setDisposition("VOICE MAIL");
        } else {
            updateCallDetRequest.setDisposition(updateAutoCallRequest.getDisposition());
        }
        updateCallDetRequest.setDialstatus(updateAutoCallRequest.getDialstatus());
        updateCallDetRequest.setHangupcode(updateAutoCallRequest.getHangupcode());
        updateCallDetRequest.setSurveyrating(updateAutoCallRequest.getSurveyrating());
        updateCallDetRequest.setCallStartTime(updateAutoCallRequest.getCallstart());
        updateCallDetRequest.setCallEndTime(updateAutoCallRequest.getCallend());
        updateCallDetRequest.setHangupreason(updateAutoCallRequest.getHangupreason());
        updateCallDetRequest.setHanguptext(updateAutoCallRequest.getHanguptext());
        updateCallDetRequest.setCallduration(updateAutoCallRequest.getCallduration());
        updateCallDetRequest.setCallanswer(updateAutoCallRequest.getCallanswer());
        updateCallDetRequest.setSurveyrating(updateAutoCallRequest.getSurveyrating());
        updateCallDetRequest.setCalltalktime(updateAutoCallRequest.getCalltalktime());

        updateCallDetRequest.setTenantId(updateAutoCallRequest.getTenantid());

//        String actionID = updateAutoCallRequest.getActionid();

//        if (callBackSchedulerList.contains(actionID)) {
//            updateCallDetRequest.setDisposition("RESCHEDULE");
//            logger.info("For this ActionId : {} is RESCHEDULE for Call Back and remove from callBack Scheduler List", actionID);
//            callBackSchedulerList.remove(actionID);
//        } else {
//            logger.info("This Action Id not in callBack Scheduler List : {}", actionID);
//        }


        if (AgentAlreadyInCall.containsValue(actionID)) {
            AgentAlreadyInCall.values().remove(actionID);
            logger.info("Remaining Agent still in call : " + AgentAlreadyInCall.toString());
        } else {
            logger.info("This is not a progressive call : " + AgentAlreadyInCall.toString());
        }

        if (remListforRetry.contains(actionID)) {
            remListforRetry.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from rem List for Retry", actionID);
        } else {
            logger.info("This Action Id not in retry contact list : {}", actionID);
        }

        if (newRemList.contains(actionID)) {
            newRemList.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from remove List for New", actionID);
        } else {
            logger.info("This Action Id not in New contact list : {}", actionID);
        }

        if (schedulerActionId.contains(actionID)) {
            schedulerActionId.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from remove List for Scheduled Call", actionID);
        } else {
            logger.info("This Action Id not in Scheduled Call contact list : {}", actionID);
        }

        if (newRemListPredictive.contains(actionID)) {
            newRemListPredictive.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from Predictive List", actionID);
        } else {
            logger.info("This Action Id not in Predictive Call contact list : {}", actionID);
        }
        if (RemListPredictiveRetry.contains(actionID)) {
            RemListPredictiveRetry.remove(actionID);
            logger.info("This ActionId : {} is updated in database and remove from Predictive Retry List", actionID);
        } else {
            logger.info("This Action Id not in availble in Retry Predictive Call contact list : {}", actionID);
        }
//        return campaignService.updateCallDetail(updateCallDetRequest);


        logger.info("Updating : {}", updateCallDetRequest.toString());
        campaignService.updateCallDetailbySP(updateCallDetRequest);

    }


    @PostMapping("/validateCampaignName")
    public ResponseEntity<GenericResponse> validateCampaignName(@RequestBody CampaignDetRequest campaignDetRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.validateCampaignName(campaignDetRequest);
    }

    @PostMapping("/updateContact")
    public ResponseEntity<GenericResponse> updateContact(@RequestBody DncContactDto contactDetDto) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("updateContact Campaign Detail");
        return campaignService.updateContact(contactDetDto);
    }

    @PostMapping("/DeleteContact")
    public ResponseEntity<GenericResponse> DeleteContact(@RequestBody DncContactDto contactDetDto) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("DeleteContact ****** Campaign Detail");
        return campaignService.DeleteContact(contactDetDto);
    }


    // Report 4
    @PostMapping("/summaryReport")
    public ResponseEntity<GenericResponseReport> summaryReport(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.summaryReport(reportRequest);
    }

    @PostMapping("/smsReport")
    public ResponseEntity<GenericResponseReport> smsReport(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.smsReport(reportRequest);
    }

    @PostMapping("/downloadsmsReport")
    public ResponseEntity<InputStreamResource> downloadsmsReport(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.downloadsmsReport(reportRequest);
    }


    // Report 5
    @PostMapping("/detailReport")
    public ResponseEntity<GenericResponseReport> detailReport(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.detailReport(reportRequest);
    }

    @PostMapping("/downloadSummaryReport")
    public ResponseEntity<InputStreamResource> downloadSummaryReport(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.downloadSummaryReport(reportRequest);
    }

    @PostMapping("/downloadDetailReport")
    public ResponseEntity<InputStreamResource> downloadDetailReport(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.downloadDetailReport(reportRequest);
    }

    @PostMapping("/getUploadhistory")
    public ResponseEntity<GenericResponse> getUploadHistory(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.getUploadHistory(reportRequest);
    }

    @PostMapping("/deleteContactByHistory")
    public ResponseEntity<GenericResponse> deleteContactByHistory(@RequestBody UpdateCallDetRequest updateCallDetRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.deleteContactByHistory(updateCallDetRequest);
    }

    @PostMapping("/uploadContactDetail")
    public ResponseEntity<GenericResponse> uploadContactDetail(@RequestParam("file") MultipartFile file, @RequestParam(name = "campaignId", required = false) String campaignId, @RequestParam(name = "campaignName", required = false) String campaignName) throws ParseException, JsonParseException, JsonMappingException, IOException {
        String message = null;
        CSVPrinter csvPrinter = null;
        boolean isUploaded = true;
        List<ContactDetDto> failureList = null;
        if ("text/csv".equalsIgnoreCase(file.getContentType()) || file.getOriginalFilename().endsWith(".csv")) {
            try {
                failureList = new ArrayList<>();
                CampaignDetRequest campaignDetRequest = new CampaignDetRequest();
                campaignDetRequest.setCampaignId(campaignId);
                campaignDetRequest.setCampaignName(campaignName);
                campaignDetRequest.setTenantId(TenantContext.getTenantId());
                List<CampaignDetRequest> campaignDetList = campaignService.getCampaignDetList("default");
                BigInteger historyId = getUploadHistoryid(campaignDetRequest, file.getOriginalFilename());
                List<ContactDetDto> contactDetList = csvToData(file.getInputStream(), historyId, isFTP, fileDirectory, new SimpleDateFormat("yyyyMMddhhmmss").format(new Date()), failureDirectory, campaignDetList, failureList, campaignId, campaignName);
                ContactDetDto commonDetail = contactDetList.stream().filter(x -> campaignId.equalsIgnoreCase(x.getCampaignId())).findAny().orElse(null);
                logger.info("****Converted CSV DATA to Object****");
                if (contactDetList.isEmpty()) {
                    message = "Upload failed! Invalid data or Contact details already exist for same Appointment date and time ";
                    return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
                }
                if (commonDetail != null) {
                    List<String> dncList = null;
                    String dncID = campaignService.getDNCIDusingCampaignID(campaignId);
                    logger.debug("Dnc ID : " + dncID);
                    if (dncID != null) {
                        dncList = campaignService.getDNSDetList(dncID);
                        logger.debug("Dnc list : " + dncList);
                    }
                    logger.info("****Inserting contact details to DB Table****");

//                    CampaignStatus campaignStatus = new CampaignStatus();
//                    campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
                    String status = campaignService.getFrontCampStatus(campaignDetRequest.getCampaignId());
                    if (status.equalsIgnoreCase("Completed") || status.equalsIgnoreCase("Stop")) {
                        campaignService.updateNTCStatus(campaignDetRequest.getCampaignId());
                    } else {
                        logger.info("NO UpdateNTC status is required");
                    }
                    for (ContactDetDto contactDetDto : contactDetList) {
                        if (dncList != null && dncList.contains(contactDetDto.getCustomerMobileNumber())) {
                            contactDetDto.setCallStatus("DNC");
                            //							isUploaded = campaignService.createContact(contactDetDto);
                            logger.info("**** This contact is in DNC List :" + contactDetDto.getCustomerMobileNumber() + "Hence setting status as DNC****");
                        } else {
                            contactDetDto.setCallStatus("NEW");
                        }

                        isUploaded = campaignService.createContact(contactDetDto);

                        if (!isUploaded) {
                            contactDetDto.setFailureReason("Contact details already exist for same Appointment Date and Time");
                            failureList.add(contactDetDto);
                        }

                    }
                    message = "Uploaded the file successfully: " + file.getOriginalFilename();
                    //				if (commonDetail != null) {
                    //					logger.info("****Inserting contact details to DB Table****");
                    //					for (ContactDetDto contactDetDto : contactDetList) {
                    ////						if (contactDetDto!=null) {
                    ////							logger.info("Contact : "+contactDetDto.getCustomerMobileNumber());
                    //							isUploaded = campaignService.createContact(contactDetDto);
                    ////						}else {
                    ////							logger.info("It's seems the upload list has some null values ...");
                    ////							continue;
                    ////						}
                    //						if (!isUploaded) {
                    //							contactDetDto.setFailureReason(
                    //									"Contact details already exist for same Appointment Date and Time");
                    //							failureList.add(contactDetDto);
                    //						}
                    //					}
                    //					message = "Uploaded the file successfully: " + file.getOriginalFilename();
                    campaignService.updateCampaignStatusUploadContact(campaignId);
                    logger.info(message);
                    logger.info(failureList.toString());
                    if (!failureList.isEmpty()) {
                        csvPrinter = failureCsvData(new SimpleDateFormat("yyyy-MM-dd-hhmmss").format(new Date()), failureList, failureDirectory);
                        message = "One or more Contacts not uploaded due to some invalid data!";
                        logger.info(message);
                    }
                    logger.info("2");
                    return ResponseEntity.status(HttpStatus.OK).body(new GenericResponse(message, "Success"));
                } else if (commonDetail == null && !contactDetList.isEmpty()) {
                    message = "Upload failed. Identified incorrect Campaign id, expected Id is " + campaignId;
                    logger.info(message);
                    return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
                }
            } catch (Exception e) {
                message = "Could not upload the file: " + file.getOriginalFilename() + "!";
                logger.error("Error occured in uploadContactDetail:: " + e.getMessage());
                return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
            } finally {
                if (csvPrinter != null) csvPrinter.close();
            }
        }

        message = "Please upload a csv file!";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).

                body(new GenericResponse(message, "Failed"));
    }


    @PostMapping("/dynamicuploadContactDetail")
    public ResponseEntity<GenericResponse> dynamicuploadContactDetail(@RequestParam("file") MultipartFile file, @RequestParam(name = "campaignId", required = false) String campaignId, @RequestParam(name = "campaignName", required = false) String campaignName, HttpServletRequest header) throws Exception {
        String message = null;
        CSVPrinter csvPrinter = null;
        boolean isUploaded = true;
        List<DynamicContactDetDto> failureList = null;
        long size = file.getSize();
        logger.info("File Name and Size: {} Size: {} bytes", file.getOriginalFilename(), size);


        if (size > MAX_FILE_SIZE) {
            message = "Upload failed! File should be within 10 MB.";
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));
        } else {
            logger.info("File Name and Size: {} Size: {} bytes", file.getOriginalFilename(), size);
        }

        try {
            String val = validateUploadedFile(file);
            if (val.equalsIgnoreCase("okay")) {
                logger.info("Val : " + val);
            } else {

                return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(val, "Failed", header.getRequestURI()));
            }
        } catch (Exception e) {
            logger.error("Validate Uploaded File : " + e.getMessage());
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(e.getMessage(), "Failed", header.getRequestURI()));
        }

//        String cookie = header.getHeader("Cookie");
////        String session = header.getSession().getId();
//        String session = cookie.split("=")[1];
        try {
            String authorizationHeader = header.getHeader("Authorization");
            if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
                String token = authorizationHeader.substring(7); // Remove "Bearer " prefix

                // Decrypt the token
                token = AES256Utils.decrypt(token);

                int count = 0;
                logger.error("Token value campaign : " + token.length() + ", upload file count : " + count);

                if (uploadCount.containsKey(token)) {
                    count = uploadCount.get(token);
                    if (count >= 10) { // Changed condition to correctly enforce limit
                        message = "Upload failed! You have reached the maximum upload limit of " + count + " per session.";
                        logger.info(message);
                        return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));
                    } else {
                        uploadCount.put(token, count + 1);
                    }
                } else {
                    uploadCount.put(token, 1); // Start with the first upload
                }
            } else {
                logger.warn("Invalid or missing Authorization header");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new GenericResponse("Unauthorized request: Missing or invalid token", "Failed", header.getRequestURI()));
            }
        } catch (Exception e) {
            logger.info("Error in upload file count : " + e.getMessage());
            logger.info("Error : " + e.getMessage());
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));

        }


        if ("text/csv".equalsIgnoreCase(file.getContentType()) || file.getOriginalFilename().endsWith(".csv")) {
            try {
                failureList = new ArrayList<>();
                CampaignDetRequest campaignDetRequest = new CampaignDetRequest();
                campaignDetRequest.setCampaignId(campaignId);
                campaignDetRequest.setCampaignName(campaignName);
                campaignDetRequest.setTenantId(TenantContext.getTenantId());
                List<CampaignDetRequest> campaignDetList = campaignService.getCampaignDetList("default");
                BigInteger historyId = getUploadHistoryid(campaignDetRequest, file.getOriginalFilename());
                /*
                 * List<ContactDetDto> contactDetList = csvToData(file.getInputStream(),
                 * historyId, isFTP, fileDirectory, new
                 * SimpleDateFormat("yyyyMMddhhmmss").format(new Date()), failureDirectory,
                 * campaignDetList, failureList, campaignId, campaignName); ContactDetDto
                 * commonDetail = contactDetList.stream() .filter(x ->
                 * campaignId.equalsIgnoreCase(x.getCampaignId())).findAny().orElse(null);
                 */


                List<DynamicContactDetDto> dynamiccontactDetList = null;
                DynamicContactDetDto commonDetail;
                try {
                    dynamiccontactDetList = dynamiccsvToData(file.getInputStream(), historyId, isFTP, fileDirectory, new SimpleDateFormat("yyyyMMddhhmmss").format(new Date()), failureDirectory, campaignDetList, failureList, campaignId, campaignName);

                    commonDetail = dynamiccontactDetList.stream().filter(x -> campaignId.equalsIgnoreCase(x.getCampaignId())).findAny().orElse(null);

                } catch (Exception e) {
                    message = "Could not upload the file, due to: " + e.getMessage();
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new GenericResponse(message, "Failed"));
                }

                logger.info("****Converted CSV DATA to Object****");
                if (dynamiccontactDetList.isEmpty()) {
                    message = "Upload failed! Invalid data or Contact details already exist for same Appointment date and time ";
                    return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
                }
                if (commonDetail != null) {
                    List<String> dncList = null;
                    String dncID = campaignService.getDNCIDusingCampaignID(campaignId);
                    logger.info("Dnc ID : " + dncID);
                    if (dncID != null) {
                        dncList = campaignService.getDNSDetList(dncID);
                        logger.info("Dnc ID : " + dncID + "list size : " + dncList.size());
                        logger.debug("Dnc list : " + dncList);
                    }
                    logger.info("****Inserting contact details to DB Table****");

//                    CampaignStatus campaignStatus = new CampaignStatus();
//                    campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
                    String status = campaignService.getFrontCampStatus(campaignDetRequest.getCampaignId());
                    if (status.equalsIgnoreCase("Completed") || status.equalsIgnoreCase("Stop")) {
                        campaignService.updateNTCStatus(campaignDetRequest.getCampaignId());
                    } else {
                        logger.info("NO UpdateNTC status is required");
                    }
                    for (DynamicContactDetDto contactDetDto : dynamiccontactDetList) {
                        if (dncList != null && dncList.contains(contactDetDto.getCustomerMobileNumber())) {
                            contactDetDto.setCallStatus("DNC");
                            //							isUploaded = campaignService.createContact(contactDetDto);
                            logger.debug("**** This contact is in DNC List :" + contactDetDto.getCustomerMobileNumber() + "Hence setting status as DNC****");
                        } else {
                            contactDetDto.setCallStatus("NEW");
                        }
                        isUploaded = campaignService.createDynamicContact(contactDetDto);
                        if (!isUploaded) {
                            contactDetDto.setFailureReason("Contact details already exist for same Appointment Date and Time");
                            failureList.add(contactDetDto);
                        }

                    }
                    message = "Uploaded the file successfully: " + file.getOriginalFilename();
                    //				if (commonDetail != null) {
                    //					logger.info("****Inserting contact details to DB Table****");
                    //					for (ContactDetDto contactDetDto : contactDetList) {
                    ////						if (contactDetDto!=null) {
                    ////							logger.info("Contact : "+contactDetDto.getCustomerMobileNumber());
                    //							isUploaded = campaignService.createContact(contactDetDto);
                    ////						}else {
                    ////							logger.info("It's seems the upload list has some null values ...");
                    ////							continue;
                    ////						}
                    //						if (!isUploaded) {
                    //							contactDetDto.setFailureReason(
                    //									"Contact details already exist for same Appointment Date and Time");
                    //							failureList.add(contactDetDto);
                    //						}
                    //					}
                    //					message = "Uploaded the file successfully: " + file.getOriginalFilename();
                    campaignService.updateCampaignStatusUploadContact(campaignId);
                    logger.info(message);
                    logger.info(failureList.toString());
                    /*
                     * if (!failureList.isEmpty()) { csvPrinter = failureCsvData(new
                     * SimpleDateFormat("yyyy-MM-dd-hhmmss").format(new Date()), failureList,
                     * failureDirectory); message =
                     * "One or more Contacts not uploaded due to some invalid data!";
                     * logger.info(message); }
                     */
                    return ResponseEntity.status(HttpStatus.OK).body(new GenericResponse(message, "Success"));
                } else if (commonDetail == null && !dynamiccontactDetList.isEmpty()) {
                    message = "Upload failed. Identified incorrect Campaign id, expected Id is " + campaignId;
                    logger.info(message);
                    return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
                }
            } catch (Exception e) {
                message = "Could not upload the file: " + file.getOriginalFilename() + "!";
                logger.error("Error occured in uploadContactDetail:: " + e.getMessage());
                return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
            } finally {
                if (csvPrinter != null) csvPrinter.close();
            }
        }

        message = "Please upload a csv file!";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).

                body(new GenericResponse(message, "Failed"));
    }

   

//    private void updateCallDet(int i, String contactId, String C) {
//        UpdateCallDetRequest UpdateCallDetRequest = new UpdateCallDetRequest();
//        UpdateCallDetRequest.setContactId(contactId);
//        UpdateCallDetRequest.setRetryCount(Integer.parseInt(contactId));
//        if (i == 0) {
//            UpdateCallDetRequest.setCallStatus("Failed");
//        } else if (i % 3 == 0) {
//            UpdateCallDetRequest.setCallStatus("ANSWERED");
//            UpdateCallDetRequest.setCallerResponse("2");
//            UpdateCallDetRequest.setCallDuration("20");
//        } else if (i % 5 == 0) {
//            UpdateCallDetRequest.setCallStatus("Failed");
//        } else if (i % 7 == 0) {
//            UpdateCallDetRequest.setCallStatus("ANSWERED");
//            UpdateCallDetRequest.setCallerResponse("3");
//            UpdateCallDetRequest.setCallDuration("20");
//        } else if (i % 2 == 0) {
//            UpdateCallDetRequest.setCallStatus("ANSWERED");
//            UpdateCallDetRequest.setCallerResponse("1");
//            UpdateCallDetRequest.setCallDuration("20");
//        } else {
//            UpdateCallDetRequest.setCallStatus("ANSWERED");
//            UpdateCallDetRequest.setCallDuration("5");
//        }
//        campaignService.updateCallDetail(UpdateCallDetRequest);
//    }

    private static void pause(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            logger.error("IOException: %s%n", e);
        }
    }


    /*
     * @PostMapping("/httpurlautocalls") public void executeFailureAutoCalls() {
     *
     * logger.info("***Call executeFailureAutoCalls started***");
     *
     * try { List<CustomerDataDto> customerList = campaignService.getCustomerData();
     *
     * for (CustomerDataDto customerDataDto : customerList) {
     *
     * logger.
     * info("**** All Conditions are satisfied going to make call For executeFailureAutoCalls **** "
     * ); Runnable obj1 = () -> { logger.info("Request Success");
     * CloseableHttpClient httpclient = HttpClients.createDefault(); HttpPost
     * httppost = new HttpPost(callApiAutoCall); List<NameValuePair> nvps = new
     * ArrayList<NameValuePair>(); nvps.add(new BasicNameValuePair("outcallerid",
     * "044288407")); nvps.add(new BasicNameValuePair("siptrunk", "Avaya"));
     * nvps.add(new BasicNameValuePair("phone", customerDataDto.getMobileNumber()));
     * nvps.add(new BasicNameValuePair("amount", customerDataDto.getTotalDue()));
     * nvps.add(new BasicNameValuePair("last4digit",
     * customerDataDto.getLastFourDigits())); nvps.add(new
     * BasicNameValuePair("duedate", customerDataDto.getDueDate())); nvps.add(new
     * BasicNameValuePair("unixtime", "1695454737")); nvps.add(new
     * BasicNameValuePair("timezone", "IST")); nvps.add(new
     * BasicNameValuePair("dialplan", "autodial")); nvps.add(new
     * BasicNameValuePair("actionid", "1234567890")); try { httppost.setEntity(new
     * UrlEncodedFormEntity(nvps, HTTP.UTF_8)); } catch
     * (UnsupportedEncodingException e) { e.printStackTrace(); } HttpResponse
     * httpresponse; try { httpresponse = httpclient.execute(httppost); logger.
     * info("**** Call made successfully for below details executeFailureAutoCalls****"
     * ); logger.info("custphone===== " + customerDataDto.getCampaignName());
     * logger.info("custname===== " + customerDataDto.getCutomerDataId());
     * logger.info("docname===== " + customerDataDto.getDueDate());
     * logger.info("docname===== " + customerDataDto.getLastFourDigits());
     * logger.info("docname===== " + customerDataDto.getMinimumPayment());
     * logger.info("docname===== " + customerDataDto.getMobileNumber());
     * logger.info("docname===== " + customerDataDto.getMobileNumber());
     * logger.info("docname===== " + customerDataDto.getStatus());
     * logger.info("docname===== " + customerDataDto.getTotalDue());
     *
     * Scanner sc = new Scanner(httpresponse.getEntity().getContent());
     * logger.info(httpresponse.getEntity().getContent().toString()); while
     * (sc.hasNext()) { logger.info("***Call response executeFailureAutoCalls***");
     * logger.info(sc.nextLine()); } } catch (IOException e) { e.printStackTrace();
     * }
     *
     * try { httpclient.close(); } catch (IOException e) { e.printStackTrace(); } };
     *
     * Thread t = new Thread(obj1); t.start(); } }
     *
     * catch (Exception e) { logger.info("Error Occured in call Making due to : " +
     * e.getMessage()); e.printStackTrace(); } // return null; }
     */
// Report 1
    @PostMapping("/getRetryReport")
    public ResponseEntity<GenericResponse> getRetryReportAll(@RequestBody ReportRequest reportRequest) throws Exception {
        return campaignService.getRetryReport(reportRequest);
    }

    // Report 2
    @PostMapping("/getLeadWiseSummary")
    public ResponseEntity<GenericResponseReport> getLeadWiseSummaryAll(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.getLeadWiseSummary(reportRequest);
    }

    @GetMapping("/sp")
    public List<Map<String, Object>> getSp() {
        return campaignService.deleteOldRecords();
//        return campaignService.tablePurge();
    }

    // Report 3
    @PostMapping("/getCallVolumeReport")
    public ResponseEntity<GenericResponseReport> getCallVolumeReportAll(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.getCallVolumeReport(reportRequest);
    }

    @GetMapping("/getRealTimeDashboard")
    public ResponseEntity<GenericResponse> getRealTimeData(@RequestParam String userGroup, @RequestParam int limit, @RequestParam int offset) throws ParseException, JsonParseException, JsonMappingException, IOException {
        PageRequest request = new PageRequest();
        request.setTenantId(TenantContext.getTenantId());
        request.setLimit(limit);
        request.setOffset(offset);

        return campaignService.getRealTimeDashboard(request, userGroup);
    }


    @GetMapping("/getRealTimeDashboardCount")
    public ResponseEntity<GenericResponse> getRealTimeDataCount(@RequestParam String userGroup) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.getRealTimeDataCount(userGroup);
    }

    @GetMapping("/getRealTimeAllCount")
    public ResponseEntity<GenericResponse> getRealTimeAllCount() throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.getRealTimeAllCount();
    }

    //
    @GetMapping("/getRealTimeDashboardAll")
    public ResponseEntity<GenericResponse> getRealTimeDataAll(@RequestParam int limit, @RequestParam int offset) throws ParseException, JsonParseException, JsonMappingException, IOException {
        PageRequest request = new PageRequest();
        request.setLimit(limit);
        request.setOffset(offset);
        GenericResponse genericResponse = new GenericResponse();
        List<CampaignRealTimeDashboard> campaignDetList = null;
        try {
            campaignDetList = campaignService.getRealTimeDashboard(request);
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getRealTimeDashboardAll " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @PostMapping("/detailReportCount")
    public ResponseEntity<GenericResponseReport> detailReportCount(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.detailReportCount(reportRequest);
    }

    @PostMapping("/summaryReportCount")
    public ResponseEntity<GenericResponseReport> summaryReportCount(@RequestBody ReportRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.summaryReportCount(reportRequest);
    }

    @PostMapping("/createDnc")
    public ResponseEntity<GenericResponse> createDnc(@RequestBody DNCDetRequest DNCDetRequest) {
        return campaignService.createDnc(DNCDetRequest);

    }

    @GetMapping("/getdnsValue")
    public ResponseEntity<GenericResponse> getdnsdetails() {
        return campaignService.getDnsDetail();
    }

    @PostMapping("/updateDNS")
    public ResponseEntity<GenericResponse> updateDns(@RequestBody DNCDetRequest DNCDetRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Updating DNC Detail");
        return campaignService.updateDns(DNCDetRequest);
    }

    private BigInteger getUploadHistoryidDNc(DNCDetRequest dncDetRequest, String fileName) {
        UploadHistoryDto uploadHistoryDto = new UploadHistoryDto();
        uploadHistoryDto.setCampaignId("DncId:" + dncDetRequest.getDNCID());
        uploadHistoryDto.setCampaignName("DncName:" + dncDetRequest.getDncName());
        uploadHistoryDto.setFilename(fileName);
        uploadHistoryDto.setTenantid(dncDetRequest.getTenantId());
        return campaignService.insertUploadHistory(uploadHistoryDto);
    }

    @PostMapping("/uploadDncDetail")
    public ResponseEntity<GenericResponse> uploadDNCDetail(@RequestParam("file") MultipartFile file, @RequestParam(name = "dncid", required = false) String dncId, @RequestParam(name = "dncName", required = false) String dncName, HttpServletRequest header) throws ParseException, JsonParseException, JsonMappingException, IOException {
        GenericResponse response = new GenericResponse();

        CSVPrinter csvPrinters = null;
        boolean isUploaded = true;
        List<DncContactDto> failureList = null;
        String message = "";
        long size = file.getSize();
        logger.info("File Name and Size: {} Size: {} bytes", file.getOriginalFilename(), size);


        if (size > MAX_FILE_SIZE) {
            message = "Upload failed! File should be within 10 MB.";
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));
        } else {
            logger.info("File Name and Size: {} Size: {} bytes", file.getOriginalFilename(), size);
        }

        try {
            String val = validateUploadedFile(file);
            if (val.equalsIgnoreCase("okay")) {
                logger.info("Val : " + val);
            } else {

                return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(val, "Failed", header.getRequestURI()));
            }
        } catch (Exception e) {
            logger.error("Validate Uploaded File : " + e.getMessage());
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(e.getMessage(), "Failed", header.getRequestURI()));
        }
        try {
            String authorizationHeader = header.getHeader("Authorization");
            if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
                String token = authorizationHeader.substring(7); // Remove "Bearer " prefix

                // Decrypt the token
                token = AES256Utils.decrypt(token) + "_DNC";

                int count = 0;
                logger.error("Token value campaign : " + token.length() + ", upload file count : " + count);

                if (uploadCount.containsKey(token)) {
                    count = uploadCount.get(token);
                    if (count >= 5) { // Changed condition to correctly enforce limit
                        message = "Upload failed! You have reached the maximum upload limit of " + count + " per session.";
                        logger.info(message);
                        return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));
                    } else {
                        uploadCount.put(token, count + 1);
                    }
                } else {
                    uploadCount.put(token, 1); // Start with the first upload
                }
            } else {
                logger.warn("Invalid or missing Authorization header");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new GenericResponse("Unauthorized request: Missing or invalid token", "Failed", header.getRequestURI()));
            }
        } catch (Exception e) {
            logger.info("Error in upload file count : " + e.getMessage());
            logger.info("Error : " + e.getMessage());
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));

        }


        if ("text/csv".equalsIgnoreCase(file.getContentType()) || file.getOriginalFilename().endsWith(".csv")) {
            try {
                failureList = new ArrayList<>();
                DNCDetRequest dncDetRequest = new DNCDetRequest();
                dncDetRequest.setDNCID(dncId);
                dncDetRequest.setDncName(dncName);


                List<DNCDetRequest> dncDetRequestList = campaignService.getDNSDetailList();

                BigInteger historyId = null;
                List<DncContactDto> contactDetList = csvToDataconverter(dncDetRequest, file.getInputStream(), historyId, failureList, dncDetRequestList, dncId, dncName);
                DncContactDto contactDto = contactDetList.stream().filter(x -> dncId.equalsIgnoreCase(x.getDNCID())).findAny().orElse(null);
                logger.info("****Converted CSV DATA to Object****");
                if (contactDetList.isEmpty()) {
                    response.setError(null);
                    response.setValue("Failed");
                    response.setStatus(404);
                    response.setPath("/campaign/uploadDncDetail");
                    response.setMessage("Upload failed ");
                    return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(response);
                }
                if (contactDto != null) {
                    logger.info("****Inserting contact details to DB Table****");
                    for (DncContactDto contactDetDto : contactDetList) {
                        isUploaded = campaignService.createContactone(contactDetDto);
                        if (!isUploaded) {
                            contactDetDto.setFailureReason("dnc details already exist ");
                            failureList.add(contactDetDto);
                        }
                    }
                    response.setError(null);
                    response.setValue("Success");
                    response.setStatus(200);
                    response.setPath("/campaign/uploadDncDetail");
                    response.setMessage("Uploaded the file successfully: " + file.getOriginalFilename());
                    return ResponseEntity.status(HttpStatus.OK).body(response);
                } else if (contactDto == null && !contactDetList.isEmpty()) {
                    response.setError("incorrect dnc id");
                    response.setValue("Failed");
                    response.setStatus(404);
                    response.setPath("/campaign/uploadDncDetail");
                    response.setMessage("Upload failed. Identified incorrect dnc id, expected Id is " + dncId);
                    return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(response);
                }
            } catch (Exception e) {
                logger.error("Error occured in upload dnsDetail:: " + e.getMessage());
                response.setError("Error occured in upload dnsDetail:: " + e.getMessage());
                response.setValue("Failed");
                response.setStatus(404);
                response.setPath("/campaign/uploadDncDetail");
                response.setMessage("Could not upload the file: " + file.getOriginalFilename() + "!");
                return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(response);
            }
        }
        response.setError("BAD_REQUEST");
        response.setValue("Failed");
        response.setStatus(400);
        response.setPath("/campaign/uploadDncDetail");
        response.setMessage("Please upload a csv file!");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    private List<DncContactDto> csvToDataconverter(DNCDetRequest dncDetRequest, InputStream inputStream, BigInteger historyId, List<DncContactDto> failureList, List<DNCDetRequest> dncDetRequestList, String dncId, String dncName) {
        List<DncContactDto> contactList = new ArrayList<>();
        CSVPrinter csvPrinter = null;
        CSVParser csvParser = null;
        BufferedReader fileReader = null;
        try {
            StringBuilder reason = null;
            fileReader = new BufferedReader(new InputStreamReader(inputStream));

            csvParser = new CSVParser(fileReader, CSVFormat.DEFAULT.withFirstRecordAsHeader().withIgnoreHeaderCase().withTrim());

            //            BufferedReader filereader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
            //
            //            csvParser = new CSVParser(filereader,
            //                    CSVFormat.DEFAULT.withFirstRecordAsHeader().withIgnoreHeaderCase().withTrim());

            for (CSVRecord csvRecord : csvParser) {
                DncContactDto contactDto = new DncContactDto();
                contactDto.setDNCID(dncId);
                contactDto.setDncName(dncName);
                contactDto.setSerialnumber(csvRecord.get("serialNumber"));
                contactDto.setContactNumber(csvRecord.get("contactNumber"));
                if (validateFileDataDNC(csvRecord, reason, dncDetRequestList, contactDto)) {
                    contactList.add(contactDto);
                } else {
                    contactDto.setFailureReason(reason.toString());
                    failureList.add(contactDto);
                }
            }
            csvParser.close();
        } catch (IOException e) {
            logger.error("Fail to parse CSV file: " + e.getMessage());
        } finally {
            if (csvParser != null) {
                try {
                    csvParser.close();
                } catch (IOException e) {
                    logger.error("Error closing CSVParser: " + e.getMessage());
                }
            }
        }
        return contactList;
    }

    private static boolean validateFileDataDNC(CSVRecord csvRecord, StringBuilder reason, List<DNCDetRequest> campaignDetList, DncContactDto contactDet) {
        boolean isValid = true;

        if (csvRecord.get("contactNumber") == null || csvRecord.get("contactNumber").isEmpty()) {
            reason.append("CcontactNumber is missing;");
            isValid = false;
        }
        if (!isValid) logger.info("validateFileData : " + reason);
        return isValid;
    }


    @GetMapping("/getSurveyContactDet")
    public String getSurveyContactDet() throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.getDummySurveyResponse();
    }

    @GetMapping("/getDynamicContactDet")
    public ResponseEntity<GenericResponse> getDynamicContactDet(@RequestParam String campaignId) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Get dynamic contact det");
        GenericResponse genericResponse = new GenericResponse();
        List<DynamicContactDetDto> campaignDetList = null;
        try {
            campaignDetList = campaignService.getDynamicContactDet(campaignId);
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in getDynamicContactDet controller " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @GetMapping("/getAgentWithoutContact")
    public ResponseEntity<GenericResponse> getAgentWithoutContact(@RequestParam String campaignId) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Get dynamic contact det");
        GenericResponse genericResponse = new GenericResponse();
        List<DynamicContactDetDto> campaignDetList = null;
        try {
            campaignDetList = campaignService.getDynamicContactDet(campaignId);
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in getDynamicContactDet controller " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }
    
    
    @SuppressWarnings("unchecked")
//Disabled  for Aafaq Onlu
//    @Scheduled(cron = "0 0/2 * * * *") // 15 minutes (15 * 60 * 1000 milliseconds)
    public void fetchData() {
        try {
            String token = getTokenData();
            Map<String, Object> surveyContMap = null;
            if (token != null && !token.equalsIgnoreCase("Error")) {
                HttpResponse<String> response = Unirest.get(SurveyApi).header("accept", "application/json").header("Authorization", "Bearer " + token).asString();
                if (response != null) {
                    int status = response.getStatus();
                    if (status == 200) {
                        String responseBody = response.getBody();
                        //                        logger.info("Survey Contact Detail Response :" + responseBody);
                        ObjectMapper mapper = new ObjectMapper();
                        try {
                            surveyContMap = mapper.readValue(responseBody, Map.class);
                            if (surveyContMap.containsKey("data")) {
                                List<Map<String, Object>> surveyContList = (List<Map<String, Object>>) surveyContMap.get("data");
                                campaignService.insertSurveyContactDet(surveyContList);
                            }
                        } catch (Exception e) {
                            StringWriter str = new StringWriter();
                            e.printStackTrace(new PrintWriter(str));
                            logger.error("Exception while Inserting Survey Contact Details API :" + str.toString());
                        }
                    } else {
                        logger.info("Survey Response Status is Not 200 and the Failed Response Code is :" + status);
                    }
                } else {
                    logger.info("Survey Response is NULL");
                }
            } else {
                logger.info("Token is NULL, Hence not able to invoke Survey Contact Details API");
            }
        } catch (UnirestException e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception while Fetching Survey Contact Details API :" + str.toString());
        }
    }


    public String getTokenData() {
        String token = null;
        try {
            StringBuilder sb = new StringBuilder("grant_type=password");
            sb.append("&username=").append(URLEncoder.encode(userName, "UTF-8"));
            sb.append("&password=").append(URLEncoder.encode(password, "UTF-8"));
            String body = sb.toString();
            HttpResponse<String> tokenresponse = Unirest.post(tokenurl).header("Content-Type", "application/x-www-form-urlencoded").body(body).asString();
            int responseCode = tokenresponse.getStatus();
            if (responseCode == 200) {
                JSONObject json = new JSONObject(tokenresponse.getBody());
                if (json.has("access_token")) {
                    token = (String) json.get("access_token");
                } else {
                    logger.info("Access Token not available in the response");
                    token = "Error";
                }
            } else {
                token = "Error";
                logger.info("Access Token Error Response code :" + responseCode);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception in Get Token API :" + str.toString());
        }
        return token;
    }


    public static String getToken() {
        String token = null;
        try {
            StringBuilder sb = new StringBuilder("grant_type=password");
            sb.append("&username=").append(URLEncoder.encode("admin", "UTF-8"));
            sb.append("&password=").append(URLEncoder.encode("admin", "UTF-8"));
            String body = sb.toString();
            HttpResponse<String> tokenresponse = Unirest.post("http://localhost/OutboundDialer/token").header("Content-Type", "application/x-www-form-urlencoded").body(body).asString();
            logger.info("Token API Response Code :" + tokenresponse.getStatus());
            logger.info(tokenresponse.getBody());
            JSONObject json = new JSONObject(tokenresponse.getBody());
            String accessToken = (String) json.get("access_token");

            HttpResponse<String> response = Unirest.get("http://localhost/OutboundDialer/api/SurveyOB/GetSurveyDetails?actionid=0").header("accept", "application/json").header("Authorization", "Bearer " + accessToken).asString();

            if (response != null) {
                int status = response.getStatus();
                if (status == 200) {
                    String responseBody = response.getBody();
                    logger.info("Survey Contact Detail Response :" + responseBody);
                    ObjectMapper mapper = new ObjectMapper();
                    try {
                        Map<String, Object> surveyContMap = mapper.readValue(responseBody, Map.class);
                        if (surveyContMap.containsKey("data")) {
                            List<Map<String, String>> surveyContList = (List<Map<String, String>>) surveyContMap.get("data");

                        }
                        logger.info("Response Map :" + surveyContMap);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                } else {

                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return token;
    }


    public static void main(String[] args) {
        String campaignName = "CallBack Campaign - AL";
        String configCampaignName = "CallBack Campaign - AB|CallBack Campaign - AL";

    }

    //    @Scheduled(cron = "0 0 0 * * *")  // Run daily at 12.00Am
    @GetMapping("/expireDate")
    public void licenseKey() {
        try {
            String value = null;
            if (licenseKey == null || licenseKey.isEmpty()) {
                logger.info("License key is null or empty");
            } else {
                value = licenseUtil.decrypt(licenseKey);
            }
            if (value != null) {
                LocalDate date = LocalDate.parse(Objects.requireNonNull(extractDate(value)));
                expireDate = date;
                if (date.equals(LocalDate.now()) || date.isBefore(LocalDate.now())) {
                    logger.info("License Key has expired, Date: " + date);
                }
            }
        } catch (NullPointerException e) {
            logger.error("NullPointerException occurred: " + e.getMessage());
        } catch (DateTimeParseException e) {
            logger.error("Error parsing date: " + e.getMessage());
        } catch (Exception e) {
            logger.error("An unexpected error occurred: " + e.getMessage());
        }
    }


    public static String extractDate(String input) {
        int startIndex = input.indexOf("ExpireDate(");
        int endIndex = input.indexOf(")", startIndex);
        if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
            return input.substring(startIndex + 11, endIndex);
        }
        return null;
    }

    //    @Scheduled(cron = "0/10 * * * * *")  // Run daily at 12.00Am
    public void checkExpireDateisnullornot() {
        try {
            if (expireDate == null || expireDate.toString().isEmpty()) {
                logger.info("Expire Date is Null or Empty : " + expireDate);
                licenseKey();
            }
        } catch (NullPointerException e) {
            logger.error("NullPointerException occurred while checking expireDate: " + e.getMessage());
        }
    }

    @PostMapping("/startCampaign")
    public ResponseEntity<GenericResponse> startCampaign(@RequestParam String campaignId) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.startResumeCampaignStatus(campaignId, "Running");
    }

    @PostMapping("/resumeCampaign")
    public ResponseEntity<GenericResponse> resumeCampaign(@RequestParam String campaignId) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.startResumeCampaignStatus(campaignId, "Running");
    }

//    @PostMapping("/stopCampaign")
//    public ResponseEntity<GenericResponse> stopCampaign(@RequestParam String campaignId)
//            throws ParseException, JsonParseException, JsonMappingException, IOException {
//        return campaignService.stopPauseCampaignStatus(campaignId, "Stop");
//    }

    @PostMapping("/stopCampaign")
    public ResponseEntity<GenericResponse> stopCampaign(@RequestParam String campaignId) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.stopCampaignStatus(campaignId, "Stop");
    }

    @PostMapping("/pauseCampaign")
    public ResponseEntity<GenericResponse> pauseCampaign(@RequestParam String campaignId) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.stopPauseCampaignStatus(campaignId, "Pause");
    }

    @GetMapping("/getCampaignPreviewList")
    public ResponseEntity<GenericResponse> getCampaignisPreviewList() throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.getCampaignisPreviewList();
    }


    @PostMapping("/updateAgentDynamicContact")
    public ResponseEntity<GenericResponse> updateAgentDynamicContact(@RequestBody List<DynamicContactDetDto> dynamiccontactDet) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Updating Agent ans contact Detail");
        return campaignService.updateAgentDynamicContact(dynamiccontactDet);
    }
    
    

    @PostMapping("/updateAgentDynamicContactBatch")
    public ResponseEntity<GenericResponse> updateAgentDynamicContactBatch(@RequestBody List<DynamicContactDetDto> dynamiccontactDet) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Updating Agent ans contact Detail");
        return campaignService.updateAgentDynamicContactBatch(dynamiccontactDet);
    }

    
    @PostMapping("/unassignContactPreview")
    public ResponseEntity<GenericResponse> unassignContactPreview(@RequestParam String agentId,@RequestParam String campaignid, @RequestParam String uploadhistoryId) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Updating Agent ans contact Detail");
        return campaignService.unassignContactPreview(agentId,campaignid);
    }
    
    
    @PostMapping("/assignContactsToAgent")
    public ResponseEntity<GenericResponse> assignContactsToAgent(@RequestParam String agentId, @RequestParam int count,@RequestParam String campaignid)throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Preview campaign contact request by agent : "+ agentId +" and count : "+count);
        return campaignService.assignContactsToAgent(agentId,count,campaignid);
    }

    @PostMapping("/updateAssignedAgentDynamicContact")
    public ResponseEntity<GenericResponse> updateAssignedAgentDynamicContact(@RequestBody List<DynamicContactDetDto> dynamiccontactDet) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Updating Agent ans contact Detail");
        return campaignService.updateAssignedAgentDynamicContact(dynamiccontactDet);
    }
    
    @GetMapping("/getAgentsDetailwithContact")
    public ResponseEntity<GenericResponse> getAgentsDetailwithContact(@RequestParam String campaignId) {
        logger.info("Invoking Agent Detail");
        return campaignService.getAgentsDetailwithContact(campaignId);
    }


    @GetMapping("/getAgentBasedContactDetail")
    public ResponseEntity<GenericResponse> getAgentBasedContactDetail(@RequestParam String campaignId) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Get agent based dynamic contact detail");
        GenericResponse genericResponse = new GenericResponse();
        Map<String, List<DynamicContactDetDto>> mapcampaignDetList = null;
        List<DynamicContactDetDto> campaignDetList = null;
        try {
            mapcampaignDetList = campaignService.getAgentBasedContactDetail(campaignId);
            genericResponse.setStatus(200);
            genericResponse.setValue(mapcampaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in getDynamicContactDet controller " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    /*
     * @GetMapping("/getPreviewAgentBasedContactDetail") public
     * ResponseEntity<GenericResponse>
     * getPreviewAgentBasedContactDetail(@RequestParam String agent_userid) throws
     * ParseException, JsonParseException, JsonMappingException, IOException {
     * logger.info("Get agent based dynamic contact detail"); GenericResponse
     * genericResponse = new GenericResponse();
     * Map<String,List<DynamicContactDetDto>> mapcampaignDetList=null;
     * List<DynamicContactDetDto> campaignDetList = null; try { campaignDetList =
     * campaignService.getPreviewAgentBasedContactDetail(agent_userid);
     * genericResponse.setStatus(200); genericResponse.setValue(mapcampaignDetList);
     * genericResponse.setMessage("Success"); } catch (Exception e) {
     * logger.error("Error in getPreviewAgentBasedContactDetail controller " + e);
     * genericResponse.setStatus(400); genericResponse.setValue("Failure");
     * genericResponse.setMessage("No data Found"); } return new
     * ResponseEntity<GenericResponse>(new GenericResponse(genericResponse),
     * HttpStatus.OK); }
     */

    /*
     * @GetMapping("/getPreviewAgentBasedContactDetail") public
     * ResponseEntity<GenericResponse>
     * getPreviewAgentBasedContactDetail(@RequestParam String agent_userid) throws
     * ParseException, JsonParseException, JsonMappingException, IOException {
     * logger.info("Get agent based dynamic contact detail"); GenericResponse
     * genericResponse = new GenericResponse(); List<DynamicContactDetDto>
     * campaignDetList = null; try { campaignDetList =
     * campaignService.getPreviewAgentBasedContactDetail(agent_userid);
     * genericResponse.setStatus(200); genericResponse.setValue(campaignDetList);
     * genericResponse.setMessage("Success"); } catch (Exception e) {
     * logger.error("Error in getDynamicContactDet controller " + e);
     * genericResponse.setStatus(400); genericResponse.setValue("Failure");
     * genericResponse.setMessage("No data Found"); }
     *
     * return new ResponseEntity<>(genericResponse, HttpStatus.OK); }
     */
    @GetMapping("/getPreviewAgentBasedContactDetail")
    public ResponseEntity<GenericResponse> getPreviewAgentBasedContactDetail(@RequestParam String agent_userid) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Get agent based dynamic contact detail");
        GenericResponse genericResponse = new GenericResponse();
        List<DynamicContactDetDto> campaignDetList = new ArrayList<>();
        try {
            campaignDetList = campaignService.getPreviewAgentBasedContactDetail(agent_userid);
            if (campaignDetList != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(campaignDetList);
                genericResponse.setMessage("Success");
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(campaignDetList);
                genericResponse.setMessage("No data Found");
            }
        } catch (Exception e) {
            logger.error("Error in getDynamicContactDet controller " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }


    @GetMapping("/getCustomerDetail")
    public ResponseEntity<GenericResponse> getCustomerDetail(@RequestParam String customerNumber) {
        return campaignService.getCustomerDetail(customerNumber);
    }


    @GetMapping("/getCampaignNameList")
    public ResponseEntity<GenericResponse> getCampaignNameList() throws ParseException, JsonParseException, JsonMappingException, IOException {
        GenericResponse genericResponse = new GenericResponse();
        List<CampaignRequest> campaignDetList = null;
        try {
            campaignDetList = campaignService.getCampaignNameList();
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::getCampaignNameList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @GetMapping("/getSupervisorAgentContactDet")
    public ResponseEntity<GenericResponse> getPreviewSupervisorBasedContactDetail(@RequestParam String agent_userid) {
        logger.info("Get agent based dynamic contact detail");
        GenericResponse genericResponse = new GenericResponse();
        List<DynamicContactDetDto> mapcampaignDetList = null;
        try {
            mapcampaignDetList = campaignService.getSupervisorAgentContactDetail(agent_userid);
            genericResponse.setStatus(200);
            genericResponse.setValue(mapcampaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in getDynamicContactDet controller " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @GetMapping("/getLeadDelinquentDetail")
    public ResponseEntity<GenericResponse> getLeadDelinquentDetail(@RequestParam String actionId) {
        return campaignService.getLeadDelinquentDetail(actionId);
    }

    @PostMapping("updateLeadDelinquentDetail")
    public ResponseEntity<GenericResponse> updateLeadDelinquentDetail(@RequestBody DynamicContactDetDto dynamicContactDetDto) {
        logger.debug("Dynamic Contact Det Dto : " + dynamicContactDetDto.toString());
        return campaignService.updateLeadDelinquentDetail(dynamicContactDetDto);
    }

    @GetMapping("/vdnQueueIdList")
    public ResponseEntity<GenericResponse> getVdnQueueIdList() {
        return campaignService.getVdnQueueIdList();
    }

//    @PostMapping("/createLeadDelinquent")
//    public ResponseEntity<GenericResponse> createLeadDelinquent(@RequestBody DynamicContactDetDto dynamicContactDetDto,@RequestParam String customerNumber) {
//        logger.error("Dynamic Contact Det Dto : " + dynamicContactDetDto.toString());
//        return campaignService.createLeadDelinquent(dynamicContactDetDto);
//    }

    public String getExpireDate(String tenantId) {
        FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

        if (response == null) {
            // Optionally log this for debugging
            logger.warn("No FeatureResponse found for tenant: {}", tenantId);
            return null;  // or return default like "", "N/A", etc.
        }

        return response.getExpireDate();
    }

    public String getTenantName(String tenantId) {
        FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

        if (response == null) {
            // Optionally log this for debugging
            logger.warn("No FeatureResponse found for tenant Name: {}", tenantId);
            return null;  // or return default like "", "N/A", etc.
        }

        return response.getTenantName();
    }

//    public String getProgressiveDialplan(String tenantId) {
//        FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);
//
//        if (response == null) {
//            // Optionally log this for debugging
//            logger.warn("No FeatureResponse found for tenant Name: {}", tenantId);
//            return progressiveDialplan;  // or return default like "", "N/A", etc.
//        }
//
//        return response.getProgressiveDialplan();
//    }

    public String getProgressiveDialplan(String tenantId) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantId);
                return progressiveDialplan; // fallback default
            }

            return response.getProgressiveDialplan(); // <-- corrected: predictive not progressive
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantId, e);
            return progressiveDialplan; // or "N/A"
        } catch (Exception e) {
            logger.error("Unexpected error while fetching progressiveDialplan for tenantId: {}", tenantId, e);
            return progressiveDialplan; // or "N/A"
        }
    }

    public String getPredictiveDialplan(String tenantId) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantId);
                return predictiveDialplan; // fallback default
            }

            return response.getPredictiveDialplan(); // <-- corrected: predictive not progressive
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantId, e);
            return predictiveDialplan; // or "N/A"
        } catch (Exception e) {
            logger.error("Unexpected error while fetching predictiveDialplan for tenantId: {}", tenantId, e);
            return predictiveDialplan; // or "N/A"
        }
    }


    public String getSipTruck(String tenantId) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantId);
                return sipTruck; // fallback default
            }

            return response.getSipTruck(); // <-- corrected: predictive not progressive
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantId, e);
            return sipTruck; // or "N/A"
        } catch (Exception e) {
            logger.error("Unexpected error while fetching getSipTruck for tenantId: {}", tenantId, e);
            return sipTruck; // or "N/A"
        }
    }


    public String getTruckType(String tenantId) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantId);
                return sipTruck; // fallback default
            }

            return response.getTruckType(); // <-- corrected: predictive not progressive
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantId, e);
            return truckType; // or "N/A"
        } catch (Exception e) {
            logger.error("Unexpected error while fetching getTruckType for tenantId: {}", tenantId, e);
            return truckType; // or "N/A"
        }
    }
    public String getTimeZone(String tenantId) {
        FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

        if (response == null) {
            logger.warn("No FeatureResponse found for tenant: {}", tenantId);
            return "(UTC +4)Dubai, United Arab Emirates"; // default hardcoded for now
        }

        String timeZone = response.getTimeZone();
        if (timeZone == null || timeZone.isEmpty()) {
            return "(UTC +4)Dubai, United Arab Emirates"; // default fallback
        }

        return timeZone;
    }


    public String getTenantIDfromLicense(String tenantId) {
        FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);
        return response.getTenantId();
    }

    public Integer getConcurrency(String tenantId) {
        FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);
        return response.getConCurrency();
    }

    @PostMapping("/campaignStatus")
    public ResponseEntity<GenericResponse> campaignStatus(@RequestBody CampaignStatus campaignStatus, HttpServletRequest header) throws ParseException, JsonParseException, JsonMappingException, IOException {
//        String tenantId = header.getHeader("Tenantid");
        String tenantId = TenantContext.getTenantId();
        logger.info("Invoking campaignStatus API , TenantId : " + tenantId);
        return campaignService.statusCampaign(campaignStatus.getCampaignId(), campaignStatus.getCampaignStatus(), tenantId);
    }

    @GetMapping("/noOflinesUsed")
    public ResponseEntity<GenericResponse> noOflinesUsed(HttpServletRequest header) throws ParseException, JsonParseException, JsonMappingException, IOException {
//        String tenantId = header.getHeader("Tenantid");
        String tenantId = TenantContext.getTenantId();
        logger.info("Invoking noOflinesUsed API , TenantId : " + tenantId);
        return campaignService.noOflinesUsed(tenantId);
    }

    @GetMapping("/getBestAgent")
    public ResponseEntity<GenericResponse> getBestAgent() throws ParseException, JsonParseException, JsonMappingException, IOException {
        try {
            campaignService.calculateAHTandSLA();
            return campaignService.getBestAgent();
        } catch (Exception e) {
            logger.info("Error in getting best agent api");
        }
        return null;
    }

    @GetMapping("/getACDCallsOfferedCount")
    public ResponseEntity<GenericResponse> getACDCallsOfferedCount() {
        try {
            logger.info("Invoking getACDCallsOfferedCount");
            return campaignService.getACDCallsOfferedCount();
        } catch (Exception e) {
            logger.info("Error in getting best agent api");
        }
        return null;
    }

    public boolean insertCDR(CampaignDetRequest campaigDetRequest, DynamicContactDetDto dynamicContactDetDto, String uniqueId) {
        Boolean status = false;
        try {
            status = campaignService.insertCDR(campaigDetRequest, dynamicContactDetDto, uniqueId);
            logger.info("inserted cdr data");
        } catch (Exception e) {
            logger.error("Exception in Insert CDR :" + e.getMessage());
        }
        return status;
    }

    @GetMapping("/getDNCdetail")
    public ResponseEntity<GenericResponse> getDNCdetail(@RequestParam String dncId) {
        return campaignService.getDNCdetail(dncId);
    }

//    @PostMapping("/createCallSchedule")
//    public ResponseEntity<GenericResponse> createCampaign(@RequestBody CallBackScheduleRequest callBackScheduleRequest)
//            throws ParseException, IOException {
//        logger.info("Invoking the Call Scheduler API : " + callBackScheduleRequest.toString());
//
////        return campaignService.createCallbackSchedule(callBackScheduleRequest);
//        return null;
//    }


    @PostMapping("/validateDncName")
    public ResponseEntity<GenericResponse> validateDncName(@RequestBody DNCDetRequest request) throws ParseException, JsonParseException, JsonMappingException, IOException {
        return campaignService.validateDncName(request);
    }

    private final Map<String, Integer> uploadCount = new ConcurrentHashMap<String, Integer>();

    public String removeSessionIfLogout(String session) {
        String dncSession = session + "_DNC";

        // Check if the session or the dncSession exists and remove them
        if (uploadCount.containsKey(session)) {
            uploadCount.remove(session);
            return "Session " + session + " has been removed.";
        } else if (uploadCount.containsKey(dncSession)) {
            uploadCount.remove(dncSession);
            return "Session " + dncSession + " has been removed.";
        } else {
            return "Session " + session + " and " + dncSession + " do not exist.";
        }
    }


    @PostMapping("/dials")
    public String dial(@RequestBody Dial dial) {
        boolean val = callAgent(dial);
        if (val) {
            return "Dialing : " + dial.toString();
        } else {
            return "error : " + dial.toString();
        }
    }

    @PostMapping("/dial")
    public ResponseEntity<String> dialAgent(@RequestBody Dial dial) {
        try {
            callAgentAsync(dial);
            return ResponseEntity.ok("Dialing on the agent : " + dial.toString()); // blocks until async is complete
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("Dial failed: " + e.getMessage());
        }
    }


    @Async("agentExecutor")
    public void callAgentAsync(Dial dial) throws Exception {

        String destinationChannel = dial.getChannelId();
        String ext = dial.getPbxExt();
        String conferenceRoom = dial.getConferenceId();
        String customerNo = dial.getCustomerNo();
        String uuidActionId = UUID.randomUUID().toString();
        String tenantId = dial.getTenantId();

//        logger.info("Initiating call to agent. connect to conference room on {} for this channel connected : {}, ext: {}",
//                conferenceRoom, destinationChannel, ext);
        logger.info("Initiating call to agent. connect to conference room on {} for this channel connected : {}, ext: {} and if inbound it actionId {} and tenantId {} ",
                conferenceRoom, destinationChannel, ext, uuidActionId, tenantId);

        try {
            if (conferenceTransferService.isHangup(destinationChannel)) {
                logger.info("Call hangup detected for destination channel [{}]. Returning.", destinationChannel);
//                return CompletableFuture.completedFuture("Dialing success (Hangup): " + ext);
                return;
            }

            if (!conferenceTransferService.isCustomerAlive(dial.getChannelId())
                    && !conferenceTransferService.isCustomerAvailable(dial.getConferenceId())) {
                logger.info("Customer is not alive on channel [{}] and not available in conference [{}]. Returning.",
                        dial.getChannelId(), dial.getConferenceId());
//                return CompletableFuture.completedFuture("Dialing success (No customer): " + ext);
                return;
            }

            // managerConnection.sendAction(agiAction);
            OriginateAction agiAction = new OriginateAction();
            agiAction.setChannel("PJSIP/" + ext);
            agiAction.setApplication("AGI");
            agiAction.setData("AGI:async");
            agiAction.setAsync(true);
            agiAction.setTimeout(900000);
            agiAction.setCallerId(customerNo);
            agiAction.setAccount(customerNo);
            agiAction.setVariable("conferenceId", conferenceRoom);
            agiAction.setVariable("callId", uuidActionId);
            agiAction.setVariable("PJSIP_HEADER(add,X-callId)", uuidActionId);
            agiAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", customerNo);
            agiAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
            agiAction.setVariable("PJSIP_HEADER(add,X-TenantId)", tenantId);
            agiAction.setVariable("tenantId", tenantId);
            agiAction.setVariable("AMI", "AMI");
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyyMMddHHmmss");
            Date date = inputFormat.parse(dial.getCallEnteredTime());

            // Format to desired output
            SimpleDateFormat outputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
            String formatted = outputFormat.format(date);
            logger.info("Queue Enter time {} ", formatted);
            agiAction.setVariable("PJSIP_HEADER(add,X-QueueEnterTime)", formatted);
            agiAction.setVariable("callId", dial.getActionId());


            if (dial.getActionId() != null && dial.getActionId().matches("\\d+")) {
                String callRecordingPath = getCallRecordingUrl(dial);
                if (callRecordingPath != null) {
                    String url = recordingUrl + callRecordingPath;
                    logger.info("Setting SIP Header X-callRecordingUrl: {}", url);
                    agiAction.setVariable("PJSIP_HEADER(add,X-callRecordingUrl)", url);
                } else {
                    logger.warn("Call recording URL is null — skipping SIP header set. Dial details: {}", dial);
                }
                Map<String, Object> jsonMap = new HashMap<>();
                jsonMap.put("inboundcallerchannelid", dial.getChannelId());
                jsonMap.put("recordingfile", "/var/www/html/callrecording/" + callRecordingPath);
                jsonMap.put("actionid", dial.getActionId());
                jsonMap.put("userinput", "1");  // dynamic
                jsonMap.put("callmode", "InBound");
                jsonMap.put("NO_DATA_RECEIVED", "NO_DATA_RECEIVED");
                jsonMap.put("actionidforUI", dial.getActionId());
                jsonMap.put("calluniqueid", dial.getCallUniqueId());
                String actionIdPlusUniqueId = dial.getActionId() + "_" + dial.getCallUniqueId();
                jsonMap.put("actionidforHangUp", actionIdPlusUniqueId);
                ObjectMapper mapper = new ObjectMapper();
                String json = mapper.writeValueAsString(jsonMap);
                setCrmHeader(agiAction, null, json, dial.getActionId());
                agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "Campaign_OutBound");
                agiAction.setVariable("PJSIP_HEADER(add,X-callMode)", "predictive");
                agiAction.setVariable("PJSIP_HEADER(add,X-skillName)", dial.getSkillSet());
                agiAction.setVariable("callMode", "predictive");
                agiAction.setVariable("campaignType", "predictive");
                agiAction.setVariable("actionidforHangUp", actionIdPlusUniqueId);
                agiAction.setVariable("actionId", dial.getActionId());
                agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", dial.getActionId());
            } else {
                String callRecordingPath = getCallRecordingUrlInbound(dial);

                if (callRecordingPath != null) {
                    String url = recordingUrl + callRecordingPath;
                    logger.info("Setting SIP Header X-callRecordingUrl: {}", url);
                    agiAction.setVariable("PJSIP_HEADER(add,X-callRecordingUrl)", url);
                } else {
                    logger.warn("Call recording URL is null — skipping SIP header set. Dial details: {}", dial);
                }
                Map<String, Object> jsonMap = new HashMap<>();
                jsonMap.put("inboundcallerchannelid", dial.getChannelId());
                jsonMap.put("recordingfile", "/var/www/html/callrecording/" + callRecordingPath);
                jsonMap.put("actionid", dial.getActionId());
                jsonMap.put("userinput", "1");  // dynamic
                jsonMap.put("callmode", "InBound");
                jsonMap.put("calluniqueid", dial.getActionId());
                jsonMap.put("NO_DATA_RECEIVED", "NO_DATA_RECEIVED");
                ObjectMapper mapper = new ObjectMapper();
                String json = mapper.writeValueAsString(jsonMap);
                String doubleEncodedJson = mapper.writeValueAsString(json); // Escaped for header
                logger.info("CRM header json for customerNo: {} and json {} ", customerNo, doubleEncodedJson);
                agiAction.setVariable("PJSIP_HEADER(add,Crmdata)", doubleEncodedJson);
                agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "InBound");
                agiAction.setVariable("callMode", "InBound");
                agiAction.setVariable("campaignType", "InBound");
                agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", dial.getActionId());
                agiAction.setVariable("PJSIP_HEADER(add,X-skillName)", dial.getSkillSet());
//                setCrmHeaderbyMobile(agiAction, customerNo,dial.getActionId());

                agiAction.setActionId(dial.getActionId());

            }

            ManagerResponse response = managerConnection.sendAction(agiAction, 300000);
            logger.info("Async AGI command executed. {}", response);

            if (response != null && "Success".equalsIgnoreCase(response.getResponse())) {
//                return CompletableFuture.completedFuture("Dialing success: " + ext);
                logger.info("Async AGI command executed. {}", response);
            } else {
//                return CompletableFuture.failedFuture(new RuntimeException("Error for ext: " + ext));
                throw new Exception("Error for ext: " + ext);
            }

        } catch (Exception e) {
            logger.error("Error executing AGI command: {}", e.getMessage(), e);
            throw new Exception("Error for ext: " + ext);
//            return CompletableFuture.failedFuture(new RuntimeException("Error to call agent: " + e.getMessage(), e));
        }
    }

    private String getCallRecordingUrl(Dial dial) {
        if (dial == null ||
                dial.getChannelId() == null ||
                dial.getCallEnteredTime() == null ||
                dial.getCustomerNo() == null ||
                dial.getActionId() == null ||
                dial.getCallUniqueId() == null) {
            return null;
        }

        String safeChannel = dial.getChannelId().replaceAll("[^a-zA-Z0-9]", "_");

        return String.format("REC_%s_%s_%s_%s_%s.wav",
                dial.getCallEnteredTime(),
                dial.getCustomerNo(),
                safeChannel,
                dial.getActionId(),
                dial.getCallUniqueId());
    }

    private String getCallRecordingUrlInbound(Dial dial) {
        if (dial == null ||
                dial.getChannelId() == null ||
                dial.getCallEnteredTime() == null ||
                dial.getCustomerNo() == null ||
                dial.getActionId() == null) {
            return null;
        }

        String safeChannel = dial.getChannelId().replaceAll("[^a-zA-Z0-9]", "_");

        return String.format("REC_%s_%s_%s_%s.wav",
                dial.getCallEnteredTime(),
                dial.getCustomerNo(),
                safeChannel,
                dial.getActionId());
    }


    private String getCallRecordingUrl(DialAgents dial) {
        if (dial == null ||
                dial.getChannelId() == null ||
                dial.getCallEnteredTime() == null ||
                dial.getCustomerNo() == null ||
                dial.getActionId() == null ||
                dial.getCallUniqueId() == null) {
            return null;
        }

        String safeChannel = dial.getChannelId().replaceAll("[^a-zA-Z0-9]", "_");
        return String.format("REC_%s_%s_%s_%s_%s.wav",
                dial.getCallEnteredTime(),
                dial.getCustomerNo(),
                safeChannel,
                dial.getActionId()
                , dial.getCallUniqueId());
    }

    @Async
    public boolean callAgent(Dial dial) {
        String destinationChannel = dial.getChannelId();
        String ext = dial.getPbxExt();
        String conferenceRoom = dial.getConferenceId();
        String customerNo = dial.getCustomerNo();

        logger.info("Initiating call to agent. connect to conference room on {} for this channel connected : {}, ext: {}", conferenceRoom, destinationChannel, ext);

        try {
            if (conferenceTransferService.isHangup(destinationChannel)) {
                logger.info("Call hangup detected for destination channel [{}]. Returning true.", destinationChannel);
                return true;
            }

            if (!conferenceTransferService.isCustomerAlive(dial.getChannelId())
                    && !conferenceTransferService.isCustomerAvailable(dial.getConferenceId())) {
                logger.info("Customer is not alive on channel [{}] and not available in conference [{}]. Returning true.",
                        dial.getChannelId(), dial.getConferenceId());
                return true;
            }


            OriginateAction agiAction = new OriginateAction();
            agiAction.setChannel("PJSIP/" + ext);
            agiAction.setApplication("AGI");
            agiAction.setData("AGI:async");
//            agiAction.setTimeout(10000);
            if (customerNo != null && customerNo.startsWith("+91")) {
                customerNo = "0" + customerNo.substring(3);
                agiAction.setCallerId(customerNo);
                agiAction.setAccount(customerNo);
            } else {
                agiAction.setCallerId(customerNo);
                agiAction.setAccount(customerNo);
            }

            agiAction.setVariable("conferenceId", conferenceRoom);

            agiAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", customerNo);
            agiAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);

//            setCrmHeader(agiAction, null, dial.getActionId());
            if (dial.getActionId() != null) {
                setCrmHeader(agiAction, null, dial.getActionId());
                agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "predictive");

                agiAction.setVariable("callMode", "predictive");
                agiAction.setVariable("actionId", dial.getActionId());
                agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", dial.getActionId());
            } else {
                agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "InBound");

                agiAction.setVariable("callMode", "InBound");
                agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", dial.getActionId());
                if (customerNo != null && customerNo.startsWith("+91")) {
                    customerNo = "0" + customerNo.substring(3);
                    setCrmHeaderbyMobile(agiAction, customerNo);
                    agiAction.setActionId(customerNo + "_" + UUID.randomUUID().toString());
                    logger.info("Customer details for this no {} ", customerNo);
                } else {
                    setCrmHeaderbyMobile(agiAction, customerNo);
                    agiAction.setActionId(customerNo + "_" + UUID.randomUUID().toString());
                    logger.info("Customer details for this no {} ", customerNo);
                }

            }
            ManagerResponse response = managerConnection.sendAction(agiAction);
            logger.info("Async AGI command executed." + response.toString());

            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                logger.warn("Async AGI command failed. Consider enabling Async AGI in the dial plan.");
                return false;
            } else {
                logger.info("Async AGI command executed successfully." + response.toString());

                return true;
            }
        } catch (Exception e) {
            logger.error("Error executing Async AGI command: {}", e.getMessage(), e);
            return false;
        }
    }

    public void setCrmHeaderbyMobile(OriginateAction agiAction, String customerNo) {
        try {
            if (agiAction == null || customerNo == null || customerNo.isEmpty()) {
                logger.warn("agiAction or customerNo is null. Cannot set CRM header.");
                return;
            }

            Map<String, String> customerJson = campaignService.getCustomerDetailbyDynamic(customerNo);
            if (customerJson == null || customerJson.isEmpty()) {
                logger.warn("No customer data found for number: {}", customerNo);
                return;
            }

            ObjectMapper mapper = new ObjectMapper();
            String json = mapper.writeValueAsString(customerJson);
            String doubleEncodedJson = mapper.writeValueAsString(json); // Escaped for header
            logger.info("CRM header json for customerNo: {} and json {} ", customerNo, doubleEncodedJson);
            agiAction.setVariable("PJSIP_HEADER(add,Crmdata)", doubleEncodedJson);
            logger.info("CRM header set successfully for customerNo: {}", customerNo);

        } catch (JsonProcessingException e) {
            logger.error("JSON processing error while setting CRM header for customerNo: {}", customerNo, e);
        } catch (Exception e) {
            logger.error("Unexpected error while setting CRM header for customerNo: {}", customerNo, e);
        }
    }

    @Async("agentsExecutor")
    public void callAgents(DialAgents agents) {

        String channelId = agents.getChannelId();
        List<String> extList = agents.getPbxExt();
        String customerNo = agents.getCustomerNo();
        String actionId = agents.getActionId();
        String conferenceRoom = agents.getConferenceId();
        String uuidactionId = UUID.randomUUID().toString();
        String tenantId = agents.getTenantId();

        logger.info("Initiating fire-and-forget calls to {} agents for conference [{}] and if Inobund it actionId {} and tenantId {} ", extList.size(), conferenceRoom, actionId, tenantId);
        if (conferenceTransferService.isHangup(channelId)) {
            logger.info("Call hangup detected for destination channel [{}]. Returning true.", channelId);
            return;
        }

        if (!conferenceTransferService.isCustomerAlive(channelId)
                && !conferenceTransferService.isCustomerAvailable(conferenceRoom)) {
            logger.info("Customer is not alive on channel [{}] and not available in conference [{}]. Returning true.",
                    channelId, channelId);
            return;
        }


        for (String ext : extList) {
            try {
                String dialString = "PJSIP/" + ext;
                logger.info(" Dialing agent [{}]", dialString);

                String formattedCustomerNo = customerNo;
//                if (formattedCustomerNo != null && formattedCustomerNo.startsWith("+91")) {
//                    formattedCustomerNo = "0" + formattedCustomerNo.substring(3);
//                }

                OriginateAction originate = new OriginateAction();
                originate.setChannel(dialString);
                originate.setApplication("AGI");
                originate.setData("AGI:async");
                originate.setAsync(true);
                originate.setCallerId(formattedCustomerNo);
                originate.setAccount(formattedCustomerNo);
                originate.setVariable("callId", actionId);
                originate.setVariable("conferenceId", conferenceRoom);
                originate.setVariable("PJSIP_HEADER(add,X-CustomerNo)", formattedCustomerNo);
                originate.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
                originate.setVariable("tenantId", tenantId);
                originate.setVariable("AMI", "AMI");
                originate.setVariable("PJSIP_HEADER(add,X-TenantId)", tenantId);
                SimpleDateFormat inputFormat = new SimpleDateFormat("yyyyMMddHHmmss");
                Date date = inputFormat.parse(agents.getCallEnteredTime());

                // Format to desired output
                SimpleDateFormat outputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
                String formatted = outputFormat.format(date);
                logger.info("Queue Enter time {} ", formatted);
                originate.setVariable("PJSIP_HEADER(add,X-QueueEnterTime)", formatted);
                String callRecordingPath = getCallRecordingUrl(agents);

                if (callRecordingPath != null) {
                    String url = recordingUrl + callRecordingPath;
                    logger.info("Setting SIP Header X-callRecordingUrl: {}", url);
                    originate.setVariable("PJSIP_HEADER(add,X-callRecordingUrl)", url);
                } else {
                    logger.warn("Call recording URL is null — skipping SIP header set. Dial details: {}", agents);
                }

                originate.setVariable("ringall", conferenceRoom);
                Map<String, Object> jsonMap = new HashMap<>();
                jsonMap.put("inboundcallerchannelid", agents.getChannelId());
                jsonMap.put("recordingfile", "/var/www/html/callrecording/" + callRecordingPath);
                jsonMap.put("actionid", agents.getActionId());
                jsonMap.put("userinput", "1");  // dynamic
                jsonMap.put("callmode", "InBound");
                jsonMap.put("NO_DATA_RECEIVED", "NO_DATA_RECEIVED");
                jsonMap.put("actionidforUI", agents.getActionId());
                jsonMap.put("calluniqueid", agents.getCallUniqueId());
                String actionIdPlusUniqueId = agents.getActionId() + "_" + agents.getCallUniqueId();
                jsonMap.put("actionidforHangUp", actionIdPlusUniqueId);
                ObjectMapper mapper = new ObjectMapper();
                String json = mapper.writeValueAsString(jsonMap);

                if (actionId != null && actionId.matches("\\d+")) {
                    setCrmHeader(originate, null, json, actionId);
                    jsonMap.put("callmode", "predictive");
                    originate.setVariable("PJSIP_HEADER(add,X-CallType)", "Campaign_OutBound");
                    originate.setVariable("PJSIP_HEADER(add,X-callMode)", "predictive");
                    originate.setVariable("PJSIP_HEADER(add,X-skillName)", agents.getSkillSet());
                    originate.setVariable("callMode", "predictive");
                    originate.setVariable("actionId", actionId);
                    originate.setVariable("PJSIP_HEADER(add,X-actionId)", actionId);
                } else {
//                    String generatedId = formattedCustomerNo + "_" + UUID.randomUUID();
                    originate.setActionId(uuidactionId);
                    jsonMap.put("callmode", "InBound");
                    jsonMap.put("inboundcallerchannelid", agents.getChannelId());
                    jsonMap.put("recordingfile", "/var/www/html/callrecording/" + callRecordingPath);
                    jsonMap.put("actionid", agents.getActionId());
                    jsonMap.put("userinput", "1");  // dynamic
                    jsonMap.put("calluniqueid", agents.getActionId());
                    jsonMap.put("NO_DATA_RECEIVED", "NO_DATA_RECEIVED");
                    originate.setVariable("PJSIP_HEADER(add,X-CallType)", "InBound");
                    originate.setVariable("PJSIP_HEADER(add,X-skillName)", agents.getSkillSet());
                    originate.setVariable("callMode", "InBound");
                    originate.setVariable("PJSIP_HEADER(add,X-actionId)", actionId);

//                    String doubleEncodedJson = mapper.writeValueAsString(json); // Escaped for header
//                    logger.info("CRM header json for customerNo: {} and json {} ", customerNo, doubleEncodedJson);
                    originate.setActionId(agents.getActionId());
//                    originate.setVariable("PJSIP_HEADER(add,Crmdata)", doubleEncodedJson);
//                    setCrmHeaderbyMobile(originate, formattedCustomerNo,actionId);
                }

                // Fire the call asynchronously
                originateCallAsync(ext, originate); // still async
            } catch (Exception e) {
                logger.error("🚫 Exception preparing originate for [{}]: {}", ext, e.getMessage(), e);
            }
        }
    }

    @Async("agentOriginateExecutor")
    public void originateCallAsync(String ext, OriginateAction originate) throws Exception {
        try {
            ManagerResponse response = managerConnection.sendAction(originate, 30000);
            boolean success = response != null && "Success".equalsIgnoreCase(response.getResponse());
            logger.info("{} Call to [{}] completed: {}", success ? "✅" : "❌", ext, response);
        } catch (Exception e) {
            logger.error("❌ Exception while originating call to [{}]: {}", ext, e.getMessage(), e);
            throw new Exception("Error on the dial agent");
        }
    }


    @PostMapping("/dialAgents")
    public ResponseEntity<String> dialAgents(@RequestBody DialAgents dial) {
        try {
            callAgents(dial); // fire-and-forget, async
            return ResponseEntity.ok("✅ Dialing initiated to agents: " + dial.getPbxExt());
        } catch (Exception ex) {
            logger.error("🚫 Exception while initiating agent dialing: {}", ex.getMessage(), ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("⚠️ Failed to start dialing: " + ex.getMessage());
        }
    }


    @PostMapping("/dialAgentss")
    public String dial(@RequestBody DialAgents dial) {
        if (callAgentss(dial)) {
            return "Dialing to agents : " + dial.getPbxExt().toString();
        } else {
            return "Error in dialing agents : " + dial.getPbxExt().toString();
        }
    }


    @Async
    public boolean callAgentss(DialAgents agents) {
        String channelId = agents.getChannelId();
        List<String> extList = agents.getPbxExt();
        String customerNo = agents.getCustomerNo();
        String actionId = agents.getActionId();
        String conferenceRoom = agents.getConferenceId();

        logger.info("Initiating concurrent call to agents for conference room: {} on channel: {}", conferenceRoom, channelId);

        if (conferenceTransferService.isHangup(channelId)) {
            logger.info("Call hangup detected for destination channel [{}]. Returning true.", channelId);
            return true;
        }

        if (!conferenceTransferService.isCustomerAlive(channelId)
                && !conferenceTransferService.isCustomerAvailable(conferenceRoom)) {
            logger.info("Customer is not alive on channel [{}] and not available in conference [{}]. Returning true.",
                    channelId, channelId);
            return true;
        }


        List<CompletableFuture<Boolean>> futures = extList.stream().map(ext ->
                CompletableFuture.supplyAsync(() -> {
                    try {
                        String dialString = "PJSIP/" + ext;
                        logger.info("🔔 Dialing agent extension: {}", dialString);

                        OriginateAction originate = new OriginateAction();
                        originate.setChannel(dialString);
                        originate.setApplication("AGI");
                        originate.setData("AGI:async");

                        String formattedCustomerNo = customerNo;
                        if (formattedCustomerNo != null && formattedCustomerNo.startsWith("+91")) {
                            formattedCustomerNo = "0" + formattedCustomerNo.substring(3);
                        }
                        originate.setCallerId(formattedCustomerNo);
                        originate.setAccount(formattedCustomerNo);
                        originate.setVariable("conferenceId", conferenceRoom);
                        originate.setVariable("PJSIP_HEADER(add,X-CustomerNo)", formattedCustomerNo);
                        originate.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
                        originate.setVariable("ringall", conferenceRoom);
                        if (actionId != null) {
                            setCrmHeader(originate, null, actionId);
                            originate.setVariable("PJSIP_HEADER(add,X-CallType)", "predictive");
                            originate.setVariable("callMode", "predictive");
                            originate.setVariable("actionId", actionId);
                            originate.setVariable("PJSIP_HEADER(add,X-actionId)", actionId);
                        } else {
                            setCrmHeaderbyMobile(originate, formattedCustomerNo);
                            originate.setActionId(formattedCustomerNo + "_" + UUID.randomUUID());
                            originate.setVariable("PJSIP_HEADER(add,X-CallType)", "InBound");
                            originate.setVariable("callMode", "InBound");
                            originate.setVariable("PJSIP_HEADER(add,X-actionId)", actionId);
                        }

                        ManagerResponse response = managerConnection.sendAction(originate);
                        if (response != null && "Success".equalsIgnoreCase(response.getResponse())) {
                            logger.info("✅ Call to agent [{}] SUCCESS", ext);
                            return true;
                        } else {
                            logger.warn("❌ Call to agent [{}] FAILED - response: {}", ext, response);
                            return false;
                        }

                    } catch (Exception ex) {
                        logger.error("❌ Exception calling agent [{}]: {}", ext, ex.getMessage(), ex);
                        return false;
                    }
                })
        ).collect(Collectors.toList());

        // Wait and evaluate: return true if at least one success
        boolean atLeastOneSuccess = futures.stream()
                .map(CompletableFuture::join)
                .anyMatch(success -> success);

        if (atLeastOneSuccess) {
            logger.info("✅ At least one agent call was successful.");
        } else {
            logger.error("❌ All agent call attempts failed.");
        }

        return atLeastOneSuccess;
    }


//    @Async
//    public boolean callAgents(DialAgents agents) {
//        String channelId = agents.getChannelId();
//        List<String> ext = agents.getPbxExt();
//        String customerNo = agents.getCustomerNo();
//        String actionId = agents.getActionId();
//        String conferenceRoom = agents.getConferenceId();
//        logger.info("Initiating call to agents for ringall strategy on this conference Room : {} for this DestinationChannel: {}, ext: {}", conferenceRoom, channelId, ext.toString());
//        try {
//            /* AgiAction agiAction = new AgiAction();
//            agiAction.setChannel(channelId);
////            agiAction.setCommand("SET CALLERID "+customerNo);
////            agiAction.setCommand("EXEC Set CALLERID(num)=" + agents.getCustomerNo());
//
//            String val = "Exec Dial " + extensionsDial;
//
//            agiAction.setCommand(val);
//            agiAction.setActionId(actionId);
//            agiAction.setCommandId("Test");*/
//
////            agiAction.setCommand();
//            OriginateAction agiAction = new OriginateAction();
//            String dialString = ext.stream()
//                    .map(e -> "PJSIP/" + e)
//                    .collect(Collectors.joining("&"));
////            String extensionsDial = ext.stream()
////                    .map(e -> "PJSIP/" + e)
////                    .collect(Collectors.joining("&"));
//            logger.info("Dialing for agent ext no's: " + dialString);
//            agiAction.setChannel(dialString);
//            agiAction.setApplication("AGI");
//            agiAction.setData("AGI:async");
////            agiAction.setTimeout(10000);
//            if (customerNo != null && customerNo.startsWith("+91")) {
//                customerNo = "0" + customerNo.substring(3);
//                agiAction.setCallerId(customerNo);
//                agiAction.setAccount(customerNo);
//            }else{
//                agiAction.setCallerId(customerNo);
//                agiAction.setAccount(customerNo);
//            }
//
//            agiAction.setVariable("conferenceId", conferenceRoom);
//
//            agiAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", customerNo);
//            agiAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
//
////            setCrmHeader(agiAction, null, dial.getActionId());
//            if (actionId!=null){
//                setCrmHeader(agiAction, null, actionId);
//                agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "predictive");
//
//                agiAction.setVariable("callMode","predictive");
//                agiAction.setVariable("actionId", actionId);
//                agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", actionId);
//            } else {
//                agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "InBound");
//
//                agiAction.setVariable("callMode","InBound");
//                agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", actionId);
//                if (customerNo != null && customerNo.startsWith("+91")) {
//                    customerNo = "0" + customerNo.substring(3);
//                    setCrmHeaderbyMobile(agiAction,  customerNo);
//                    agiAction.setActionId(customerNo+"_"+UUID.randomUUID().toString());
//                    logger.info("Customer details for this no {} ",customerNo);
//                } else {
//                    setCrmHeaderbyMobile(agiAction,  customerNo);
//                    agiAction.setActionId(customerNo+"_"+UUID.randomUUID().toString());
//                    logger.info("Customer details for this no {} ",customerNo);
//                }
//            }
//
//
////            agiAction.setCommand("SET CALLERID "+customerNo);
////            agiAction.setCommand("EXEC Set CALLERID(num)=06369117907");
//
//
//
//            ManagerResponse response = managerConnection.sendAction(agiAction, 30000);
//            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
//                logger.warn("Async AGI command failed. Consider enabling Async AGI in the dial plan.");
//                return false;
//            } else {
//                logger.info("Async AGI command executed successfully.");
//                return true;
//            }
//        } catch (Exception e) {
//            logger.error("Error executing Async AGI command: {}", e.getMessage(), e);
//            return false;
//        }
//    }

    @PostMapping("/status")
    public ResponseEntity<String> updateCallStatus(@RequestBody CallStatusUpdateRequest request) {
        boolean success = campaignService.updateCallStatus(
                request.getDestinationChannel(),
                request.getDialStatus(),
                request.getActionId()
        );

        if (success) {
            return ResponseEntity.ok("Call status updated successfully.");
        } else {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Failed to update call status.");
        }
    }


    @Autowired
    QueueService queueService;


    @PostMapping("/pushtoQueue")
    public ResponseEntity<GenericResponse> pushtoQueue(@RequestBody CallQueue callQueue)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        String status = queueService.pushToQueue(callQueue);
        GenericResponse genericResponse = new GenericResponse();
        if (status != null && status.equalsIgnoreCase("success")) {

            genericResponse.setValue("Success");
            genericResponse.setStatus(200);
            genericResponse.setMessage("Success");

        } else {
            genericResponse.setValue("Failure");
            genericResponse.setStatus(400);
            genericResponse.setMessage("Failure");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }


    @PostMapping("/pushtoQueueAgent")
    public ResponseEntity<GenericResponse> pushtoQueueAgent(@RequestBody MessageAgent agent)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        String status = queueService.pushToQueueAgent(agent);
        GenericResponse genericResponse = new GenericResponse();
        if (status != null && status.equalsIgnoreCase("success")) {

            genericResponse.setValue("Success");
            genericResponse.setStatus(200);
            genericResponse.setMessage("Success");

        } else {
            genericResponse.setValue("Failure");
            genericResponse.setStatus(400);
            genericResponse.setMessage("Failure");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }


    @PostMapping("/originateToConfBridge")
    public ResponseEntity<GenericResponse> originateToConfBridge(@RequestParam String channel)
            throws ParseException, JsonParseException, JsonMappingException, IOException, TimeoutException {
        String status = conferenceTransferService.originateToConfBridge(channel);
        GenericResponse genericResponse = new GenericResponse();
        if (status != null && status.equalsIgnoreCase("success")) {

            genericResponse.setValue("Success");
            genericResponse.setStatus(200);
            genericResponse.setMessage("Success");

        } else {
            genericResponse.setValue("Failure");
            genericResponse.setStatus(400);
            genericResponse.setMessage("Failure");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);

    }

    @PostMapping("/inboundCRM")
    public ResponseEntity<String> insertOrUpdateInboundCRM(@RequestBody direct_inbound_call callDial) {
        String result = campaignService.inboundCRMInsertorUpdate(callDial);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/downloadContacts")
    public ResponseEntity<?> getMobileNumbers(
            @RequestParam String campaignId,
            @RequestParam(required = false, defaultValue = "false") boolean download) throws IOException {

        List<String> numbers = campaignService.getMobileNumbers(campaignId);


        if (download) {
            // Create Excel workbook
            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("Phone Numbers");

            // Header
            Row headerRow = sheet.createRow(0);
            headerRow.createCell(0).setCellValue("Phone Number");

            // Data rows
            int rowNum = 1;
            for (String number : numbers) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(number);
            }

            sheet.autoSizeColumn(0);
            // Write to byte array
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            workbook.close();

            byte[] excelBytes = out.toByteArray();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"phone_numbers.xlsx\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(excelBytes);
        } else {
            // Return as JSON view
            return ResponseEntity.ok(numbers);
        }
    }

    @GetMapping("/tenants")
    public ResponseEntity<GenericResponse> getTenantIdDetail() {
        GenericResponse genericResponse = new GenericResponse();
        List<TenantDTO> value = null;
        try {
            value = campaignService.getTenantIdDetail();
            if (value != null) {
                genericResponse.setValue(value);
                genericResponse.setMessage("TenantId list Successfully");
                genericResponse.setStatus(200);
                genericResponse.setCount(String.valueOf(value.size()));
            } else {
                genericResponse.setValue(value);
                genericResponse.setStatus(400);
                genericResponse.setMessage("No TenantId list available");
            }
        } catch (Exception e) {
            logger.error("❌ Error while fetching agent live statuses: {}", e.getMessage(), e);
            genericResponse.setValue("Failure");
            genericResponse.setStatus(400);
            genericResponse.setMessage("Failure");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    
    @PostMapping("/batchUploadContacts")
    public ResponseEntity<GenericResponse> batchUploadContacts(@RequestParam("file") MultipartFile file, @RequestParam(name = "campaignId", required = false) String campaignId, @RequestParam(name = "campaignName", required = false) String campaignName, HttpServletRequest header) throws Exception {
        String message = null;
        CSVPrinter csvPrinter = null;
        boolean isUploaded = true;
        List<DynamicContactDetDto> failureList = null;
        long size = file.getSize();
        logger.info("File Name and Size: {} Size: {} bytes", file.getOriginalFilename(), size);


        if (size > MAX_FILE_SIZE) {
            message = "Upload failed! File should be within 10 MB.";
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));
        } else {
            logger.info("File Name and Size: {} Size: {} bytes", file.getOriginalFilename(), size);
        }

        try {
            String val = validateUploadedFile(file);
            if (val.equalsIgnoreCase("okay")) {
                logger.info("Val : " + val);
            } else {

                return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(val, "Failed", header.getRequestURI()));
            }
        } catch (Exception e) {
            logger.error("Validate Uploaded File : " + e.getMessage());
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(e.getMessage(), "Failed", header.getRequestURI()));
        }

//        String cookie = header.getHeader("Cookie");
////        String session = header.getSession().getId();
//        String session = cookie.split("=")[1];
        try {
            String authorizationHeader = header.getHeader("Authorization");
            if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
                String token = authorizationHeader.substring(7); // Remove "Bearer " prefix

                // Decrypt the token
                token = AES256Utils.decrypt(token);

                int count = 0;
                logger.error("Token value campaign : " + token.length() + ", upload file count : " + count);

                if (uploadCount.containsKey(token)) {
                    count = uploadCount.get(token);
                    if (count >= 10) { // Changed condition to correctly enforce limit
                        message = "Upload failed! You have reached the maximum upload limit of " + count + " per session.";
                        logger.info(message);
                        return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));
                    } else {
                        uploadCount.put(token, count + 1);
                    }
                } else {
                    uploadCount.put(token, 1); // Start with the first upload
                }
            } else {
                logger.warn("Invalid or missing Authorization header");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new GenericResponse("Unauthorized request: Missing or invalid token", "Failed", header.getRequestURI()));
            }
        } catch (Exception e) {
            logger.info("Error in upload file count : " + e.getMessage());
            logger.info("Error : " + e.getMessage());
            return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed", header.getRequestURI()));

        }


        if ("text/csv".equalsIgnoreCase(file.getContentType()) || file.getOriginalFilename().endsWith(".csv")) {
            try {
                failureList = new ArrayList<>();
                CampaignDetRequest campaignDetRequest = new CampaignDetRequest();
                campaignDetRequest.setCampaignId(campaignId);
                campaignDetRequest.setCampaignName(campaignName);
                campaignDetRequest.setTenantId(TenantContext.getTenantId());
                List<CampaignDetRequest> campaignDetList = campaignService.getCampaignDetList("default");
                BigInteger historyId = getUploadHistoryid(campaignDetRequest, file.getOriginalFilename());
                /*
                 * List<ContactDetDto> contactDetList = csvToData(file.getInputStream(),
                 * historyId, isFTP, fileDirectory, new
                 * SimpleDateFormat("yyyyMMddhhmmss").format(new Date()), failureDirectory,
                 * campaignDetList, failureList, campaignId, campaignName); ContactDetDto
                 * commonDetail = contactDetList.stream() .filter(x ->
                 * campaignId.equalsIgnoreCase(x.getCampaignId())).findAny().orElse(null);
                 */


                List<DynamicContactDetDto> dynamiccontactDetList = null;
                DynamicContactDetDto commonDetail;
                try {
                    dynamiccontactDetList = dynamiccsvToData(file.getInputStream(), historyId, isFTP, fileDirectory, new SimpleDateFormat("yyyyMMddhhmmss").format(new Date()), failureDirectory, campaignDetList, failureList, campaignId, campaignName);

                    commonDetail = dynamiccontactDetList.stream().filter(x -> campaignId.equalsIgnoreCase(x.getCampaignId())).findAny().orElse(null);

                } catch (Exception e) {
                    logger.error("Exception while uploading file", e); 
                    String rootMessage = Optional.ofNullable(e.getMessage()).orElse("Unexpected error occurred during file upload");
                    message = "Could not upload the file, due to: " + rootMessage;
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new GenericResponse(message, "Failed"));
                }

                logger.info("****Converted CSV DATA to Object****");
                if (dynamiccontactDetList.isEmpty()) {
                    message = "Upload failed! Invalid data or Contact details already exist for same Appointment date and time ";
                    return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
                }
                if (commonDetail != null) {
                    List<String> dncList = null;
                    String dncID = campaignService.getDNCIDusingCampaignID(campaignId);
                    logger.info("Dnc ID : " + dncID);
                    if (dncID != null) {
                        dncList = campaignService.getDNSDetList(dncID);
                        logger.info("Dnc ID : " + dncID + "list size : " + dncList.size());
                        logger.debug("Dnc list : " + dncList);
                    }
                    logger.info("****Inserting contact details to DB Table****");

//                    CampaignStatus campaignStatus = new CampaignStatus();
//                    campaignStatus.setCampaignId(campaignDetRequest.getCampaignId());
                    String status = campaignService.getFrontCampStatus(campaignDetRequest.getCampaignId());
                    if (status.equalsIgnoreCase("Completed") || status.equalsIgnoreCase("Stop")) {
                        campaignService.updateNTCStatus(campaignDetRequest.getCampaignId());
                    } else {
                        logger.info("NO UpdateNTC status is required");
                    }
                    for (DynamicContactDetDto contactDetDto : dynamiccontactDetList) {
                        if (dncList != null && dncList.contains(contactDetDto.getCustomerMobileNumber())) {
                            contactDetDto.setCallStatus("DNC");
                            //							isUploaded = campaignService.createContact(contactDetDto);
                            logger.debug("**** This contact is in DNC List :" + contactDetDto.getCustomerMobileNumber() + "Hence setting status as DNC****");
                        } else {
                            contactDetDto.setCallStatus("NEW");
                        }
                        //isUploaded = campaignService.createDynamicContact(contactDetDto);
                        

                    }
                    List<DynamicContactDetDto> failedRecords = campaignService.createDynamicContactsBatch(dynamiccontactDetList);
                    
                    
                    message = "Uploaded the file successfully: " + file.getOriginalFilename();
                  
                    campaignService.updateCampaignStatusUploadContact(campaignId);
                    if (failedRecords != null && !failedRecords.isEmpty()) {
                        logger.warn("Some records failed to upload: {}", failedRecords.size());
                        message += " | Some records failed to insert.";
                        // Optionally: return this list in the response or save failure file
                    }
                    logger.info(message);
                    logger.info(failureList.toString());
                    return ResponseEntity.status(HttpStatus.OK).body(new GenericResponse(message, "Success"));
                } else if (commonDetail == null && !dynamiccontactDetList.isEmpty()) {
                    message = "Upload failed. Identified incorrect Campaign id, expected Id is " + campaignId;
                    logger.info(message);
                    return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
                }
            } catch (Exception e) {
                message = "Could not upload the file: " + file.getOriginalFilename() + "!";
                logger.error("Error occured in uploadContactDetail:: " + e.getMessage());
                return ResponseEntity.status(HttpStatus.EXPECTATION_FAILED).body(new GenericResponse(message, "Failed"));
            } finally {
                if (csvPrinter != null) csvPrinter.close();
            }
        }

        message = "Please upload a csv file!";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).

                body(new GenericResponse(message, "Failed"));
    }

    public String validateUploadedFile(MultipartFile file) throws FileUploadException {
        String[] dangerousExtensions = {".php", ".php3", ".php4", ".php5", ".phtml", ".pht", ".asp", ".aspx", ".asa", ".cer", ".asax", ".xml", ".png", ".jpeg", ".jsp", ".jspx", ".swf", ".xap", ".html", ".htm", ".shtml", ".exe", ".bat", ".sh", ".cmd", ".js", ".jar", ".war"};
        logger.info("file : " + file.getOriginalFilename());
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isEmpty()) {
            throw new FileUploadException("File name cannot be null or empty.");
        }

        originalFilename = originalFilename.toLowerCase();

        if (originalFilename.contains("\0") || originalFilename.contains("%00")) {
            throw new FileUploadException("Invalid file format: " + originalFilename);
        }


        int lastDotIndex = originalFilename.lastIndexOf(".");
        if (lastDotIndex == -1 || lastDotIndex == originalFilename.length() - 1) {
            throw new FileUploadException("Invalid file: No extension found.");
        }

        for (String ext : dangerousExtensions) {
            if (originalFilename.contains(ext)) {
                throw new FileUploadException("Invalid file extension detected: " + ext);
            }
        }

        int dotIndex = originalFilename.lastIndexOf('.');
        String extension = (dotIndex == -1) ? "" : originalFilename.substring(dotIndex);

        String extensions = FilenameUtils.getExtension(originalFilename);
        long count = originalFilename.chars().filter(ch -> ch == '.').count();

        if (!extensions.equals("csv") || count > 1) {
            throw new FileUploadException("Invalid file: Multiple .csv extensions found");
        }

        if (!originalFilename.matches("^[^.]+\\.csv$")) {
            throw new FileUploadException("Invalid file: File must end with .csv and contain no other extensions before it.");
        }
        if (!extension.equals(".csv")) {
            throw new FileUploadException("Only .csv files are allowed: " + originalFilename);
        }

        return "Okay";
    }

    
}

//    public void dialAgentsEventUpdate(){
//        dialagent dialagent = new dialagent(new Object());
//        dialagent.setCustomer(customerNo);
//        dialagent.setActionid(actionId);
//        dialagent.setCalluniqueid(callUniqueId);
//        dialagent.setQueue(queueName); // skillset name
//        dialagent.setCallmode(callMode); //
//        dialagent.setCampaignid(campaignId);
//        dialagent.setDialstart(LocalDateTime.now().toString());
//        dialagent.setConnectedagent();
//        asteriskService.dialagentdetails(dialagent);
//    }

