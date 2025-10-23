package com.cognicx.ivx.controller;


import com.cognicx.ivx.Dto.AgentCallSummaryDto;
import com.cognicx.ivx.Dto.AgentDetailDTO;
import com.cognicx.ivx.Exception.ApplicationException;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.configuration.SshProperties;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.constant.StatusCodeConstants;
import com.cognicx.ivx.response.GenericAgentResponse;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.response.Response;
import com.cognicx.ivx.service.AgentService;
import com.cognicx.ivx.service.UserManagementService;
import com.cognicx.ivx.service.impl.ConferenceTransferService;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcraft.jsch.*;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.LocalDateTime;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RestController
@CrossOrigin
@RequestMapping("/agent")
public class AgentController {

    @Autowired
    AgentService agentService;

    @Autowired
    UserManagementService userManagementService;

    @Autowired
    ConferenceTransferService conferenceTransferService;

    @Value("${app.remote.dir}")
    private String remoteDir;

    @Autowired
    private SshProperties sshProperties;
    private static final Logger logger = LogManager.getLogger(AgentController.class);

    @PostMapping("/createCallSchedule")
    public ResponseEntity<GenericResponse> createCallbackSchedule(@RequestBody CallBackScheduleRequest callBackScheduleRequest)
            throws ParseException, IOException {
        logger.info("Invoking the Call Scheduler API : " + callBackScheduleRequest.toString());
        return agentService.createCallbackSchedule(callBackScheduleRequest);
    }

    @PostMapping("/agentAsteriskLogin")
    public ResponseEntity<GenericResponse> agentAsteriskLogin(@RequestBody AgentRequest agentRequest) {
        logger.debug("Invoking the Agent Asterisk  : " + agentRequest.toString());
        return agentService.agentAsteriskMultiLogin(agentRequest);
    }

    @PostMapping("/agentInBoundLoginORLogout")
    public ResponseEntity<GenericResponse> agentInBoundLoginorOut(@RequestBody AgentRequest agentRequest) {
//        logger.debug("Invoking the Agent Asterisk  : " + agentRequest.toString());
        logger.info("Invoking Agent InBound Login or Logout: " + agentRequest.toString());
        return agentService.agentAsteriskMultiLogin(agentRequest);
    }

    @PostMapping("/agentAsteriskCampaignbasedLogin")
    public ResponseEntity<GenericResponse> agentAsteriskCampaignbasedLogin(@RequestBody AgentRequest agentRequest) {
        logger.debug("Invoking the Agent Asterisk  Campaign Based Login : " + agentRequest.toString());
        agentRequest.setTenantId(TenantContext.getTenantId());
        return agentService.agentAsteriskCampaignbasedLogin(agentRequest);
    }


    @PostMapping("/agentOutBoundLoginORLogout")
    public ResponseEntity<GenericResponse> agentOutBoundLoginorout(@RequestBody AgentRequest agentRequest) {
//        logger.debug("Invoking the Agent Asterisk  Campaign Based Login : " + agentRequest.toString());
        logger.info("Invoking Agent Outbound Login or Logout: " + agentRequest.toString());
        agentRequest.setTenantId(TenantContext.getTenantId());
        return agentService.agentAsteriskCampaignbasedLogin(agentRequest);
    }

    @PostMapping("/holdMusicAdd")
    public ResponseEntity<GenericResponse> holdMusicAdd(@RequestBody MusicAddRequest musicAddRequest) {
        logger.debug("Invoking the hold Music Add : " + musicAddRequest.toString());
        return agentService.holdMusicAdd(musicAddRequest);
    }


    @GetMapping("/getCampaignDetailForAgent")
    public ResponseEntity<GenericResponse> getCampaignDetail(@RequestParam String pbxExt)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.debug("Invoking Get Campaign Detail for the User Pbx Ext :" + pbxExt);
        return agentService.getCampaignDetail(pbxExt, pbxExt);
    }

    @GetMapping("/getDialplanList")
    public ResponseEntity<GenericResponse> getDialplanList()
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return agentService.getDialplanList();
    }

    @GetMapping("/getCampaignbyDialplan")
    public ResponseEntity<GenericResponse> getCampaignbyDialplan(@RequestParam String dialplan)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return agentService.getCampaignbyDialplan(dialplan);
    }


//    @PostMapping("/updateStatus")
//    public GenericAgentResponse <AgentStatusUpdateRequest> updateAgentStatus(@RequestBody AgentStatusUpdateRequest userStatusRequest, HttpServletRequest request) {
//        GenericAgentResponse<AgentStatusUpdateRequest> response = new GenericAgentResponse<>();
//
//        try {
//            userStatusRequest = agentService.updateAgentStatus(userStatusRequest);
//            response.setData(userStatusRequest);
//            response.setMessage(ApplicationConstant.USER_STATUS_IS_SAVED_SUCCESSFULLY);
//            response.setStatus(Response.Status.OK);
//
//        } catch (ApplicationException ex) {
//            logger.error("{}:saveUserStatus:ApplicationException:",
//                    null != userStatusRequest.getId() ? userStatusRequest.getAgentId()
//                            : userStatusRequest.getStatus(),
//                    ex);
//            response.setErrorMessages(Arrays.asList(ApplicationConstant.FAILED_TO_SAVE_USER_STATUS));
//            response.setMessage(ex.getMessage());
//            response.setStatus(ex.getStatus());
//
//        } catch (Exception e) {
//            logger.error("{}:saveUserStatus:Exception:",
//                    null != userStatusRequest.getId() ? userStatusRequest.getAgentId()
//                            : userStatusRequest.getStatus(),
//                    e);
//            response.setErrorMessages(Arrays.asList(ApplicationConstant.FAILED_TO_SAVE_USER_STATUS));
//            response.setMessage(ApplicationConstant.FAILED_TO_SAVE_USER_STATUS_PLEASE_CONTACT_YOUR_SYSTEM_ADMIN);
//            response.setStatus(Response.Status.INTERNAL_SERVER_ERROR);
//        }
//        return response;
//

    @PostMapping("/updateStatus")
    public ResponseEntity<GenericResponse> updateAgentStatus(@RequestBody AgentRequest agentRequest, HttpServletRequest request) {
        GenericResponse genericResponse = new GenericResponse();
        String agentStatus = "";
        String action = agentRequest.getAction();
        String uiStatus = agentRequest.getCurrStatus();
        agentRequest.setTenantId(TenantContext.getTenantId());
        try {
            logger.info("Agent Status from Asterisk : " + agentStatus);
            agentStatus = agentService.updateAgentStatus(agentRequest);
            if (agentStatus.contains("Success")) {
                genericResponse.setStatus(200);
                genericResponse.setValue(agentStatus);
                genericResponse.setMessage("Agent action on " + action + " and UI status on "+uiStatus+" Successfully");
            } else if (agentStatus.contains("alreadyLogin")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Agent already login state for action "+ action+" and UI Status {} " +uiStatus);
            } else if (agentStatus.contains("alreadyLogout")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Agent already logout state in asterisk for action "+ action+" and UI Status {} " +uiStatus);
            } else if (agentStatus.contains("Busy") || agentStatus.contains("ACW")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Agent on " + agentStatus + " Successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occurred while " + action + " the agent on redis Asterisk and current status in asterisk: " + agentStatus);
            }

        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::updateAgentStatus: ", e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while " + action + " the update Agent Status Asterisk and current status in asterisk: " + agentStatus);
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);

    }

    @GetMapping("/userStatus/list")
    public GenericAgentResponse<AgentStatusRequest> listUserStatus() {
        GenericAgentResponse<AgentStatusRequest> response = new GenericAgentResponse<>();
        try {
            List<AgentStatusRequest> listUserStatus = agentService.getAgentStatusList();
            response.setDataList(listUserStatus);
            response.setMessage(StatusCodeConstants.SUCCESS_STR);
            response.setStatus(Response.Status.OK);

        } catch (Exception e) {
            logger.error("{}:listUserStatus:Exception:", e);
            response.setErrorMessages(Arrays.asList(ApplicationConstant.FAILED_TO_LIST_USER_STATUS));
            response.setMessage(ApplicationConstant.FAILED_TO_LIST_USER_STATUS_PLEASE_CONTACT_YOUR_SYSTEM_ADMIN);
            response.setStatus(Response.Status.INTERNAL_SERVER_ERROR);
        }
        return response;
    }

    @GetMapping("/notReady/list")
    public GenericAgentResponse<NotReadyRequest> listNotReadyStatus() {
        GenericAgentResponse<NotReadyRequest> response = new GenericAgentResponse<>();
        try {
            List<NotReadyRequest> listUserStatus = agentService.getNotReadyStatusList();
            response.setDataList(listUserStatus);
            response.setMessage(StatusCodeConstants.SUCCESS_STR);
            response.setStatus(Response.Status.OK);
        } catch (Exception e) {
            logger.error("{}:listNotReadyStatus:Exception:", e);
            response.setErrorMessages(Arrays.asList(ApplicationConstant.FAILED_TO_LIST_USER_STATUS));
            response.setMessage(ApplicationConstant.FAILED_TO_LIST_USER_STATUS_PLEASE_CONTACT_YOUR_SYSTEM_ADMIN);
            response.setStatus(Response.Status.INTERNAL_SERVER_ERROR);
        }
        return response;
    }

    @PostMapping("/agentinteraction")
    public ResponseEntity<GenericResponse> saveorupdateAgentInteraction(@RequestBody AgentInteractionRequest agentInteraction) {
        GenericResponse genericResponse = new GenericResponse();
        AgentInteractionRequest value = null;
        agentInteraction.setTenantId(TenantContext.getTenantId());
        try {
            logger.info("AgentInteractionRequest : "+agentInteraction.toString());
            value = agentService.saveAgentInteraction(agentInteraction);
            genericResponse.setValue(value);
            genericResponse.setMessage("Agent Interaction saved : " + value.getAgentId() + " Successfully");
            genericResponse.setStatus(200);
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::saveAgentInteraction: ", e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while " + value.getAgentId() + " the save Agent Interaction");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @PostMapping("/agentinteraction/list")
    public GenericAgentResponse<List<AgentInteractionRequest>> getListOfAgentSummary(@RequestParam String agentId, @RequestBody PageRequest request) throws Exception {
        GenericAgentResponse<List<AgentInteractionRequest>> response = new GenericAgentResponse<>();
        logger.info("Agent Interaction List : {} ", agentId);
        List<AgentInteractionRequest> agentInteractionList = new ArrayList<>();
        try {
            request.setTenantId(TenantContext.getTenantId());
            agentInteractionList = agentService.getAgentInteractionList(agentId, request);
            response.setDataList(agentInteractionList);
            response.setStatus(Response.Status.OK);
            response.setMessage("Fetched Successfully");
            response.setSize(agentInteractionList.size());
            response.setStatusCode(200);
        } catch (Exception e) {
            logger.error("{}:agentInteraction:Exception:", agentId, e);
            throw new RuntimeException();
        }
        return response;
    }

    @PostMapping("/agentinteraction/listALL")
    public GenericAgentResponse<List<AgentInteractionRequest>> getListOfAgentSummaryAll(@RequestParam String agentId, @RequestBody PageRequest request) throws Exception {
        GenericAgentResponse<List<AgentInteractionRequest>> response = new GenericAgentResponse<>();
        List<AgentInteractionRequest> agentInteractionList = new ArrayList<>();
        try {
            request.setTenantId(TenantContext.getTenantId());
            agentInteractionList = agentService.getAgentInteractionListforall(agentId, request);
            response.setDataList(agentInteractionList);
            response.setStatus(Response.Status.OK);
            response.setMessage("Fetched Successfully");
            response.setSize(agentInteractionList.size());
            response.setStatusCode(200);
        } catch (Exception e) {
            logger.error("{}:getAgentInteractionListforall :Exception:", agentId, e);
            throw new RuntimeException();
        }
        return response;
    }

    @PostMapping("/agentinteractionAll")
    public GenericAgentResponse<List<AgentInteractionRequest>> getListOfAgentSummaryAllforAi(@RequestBody PageRequest request) throws Exception {
        GenericAgentResponse<List<AgentInteractionRequest>> response = new GenericAgentResponse<>();
        List<AgentInteractionRequest> agentInteractionList = new ArrayList<>();

        try {

            agentInteractionList = agentService.getAgentInteractionListforallforAI(request);
            response.setDataList(agentInteractionList);
            response.setStatus(Response.Status.OK);
            response.setMessage("Fetched Successfully");
            response.setSize(agentInteractionList.size());
            String countStr = agentService.getListOfAgentSummaryCount("ALL");
            int totalSize = 0;

            try {
                if (countStr != null) {
                    totalSize = Integer.parseInt(countStr);
                }
            } catch (NumberFormatException e) {
                // Log error if needed
                totalSize = 0;
            }

            response.setTotalSize(totalSize);

            response.setStatusCode(200);
        } catch (Exception e) {
            logger.error("{}:getAgentInteractionListforallforAI :Exception:", "ALL", e);

        }
        return response;
    }


    @GetMapping("/listCount")
    public GenericResponse getListOfAgentSummaryCount(@RequestParam String agentId) throws Exception {
        GenericResponse response = new GenericResponse();
        String count = "0";
        try {
            count = agentService.getListOfAgentSummaryCount(agentId);
            if (count.isEmpty() || count == null || count.equalsIgnoreCase("null") || count.equalsIgnoreCase("0")) {
                response.setValue(count);
                response.setStatus(200);
                response.setMessage("List Count : " + count);
            } else {
                response.setValue(count);
                response.setStatus(200);
                response.setMessage("List Count : " + count);
            }
        } catch (Exception e) {
            logger.error("{}:agentInteraction:Exception:", agentId, e);
            response.setValue(count);
            response.setStatus(400);
            response.setMessage("Failure");
        }
        return response;
    }

    @PostMapping("/updateUserDisposition")
    public ResponseEntity<GenericResponse> updateDispositonInagentInteraction(@RequestBody AgentDisposition agentDisposition) {
        GenericResponse genericResponse = new GenericResponse();
        String value = null;
        try {
            logger.info(agentDisposition.toString());
            value = agentService.updateDispositonInagentInteraction(agentDisposition);

            StringBuilder errorMessage = getStringBuilder(agentDisposition);
            if (errorMessage.length() > 0) {
                genericResponse.setTimestamp(LocalDateTime.now().toString());
                genericResponse.setValue("Failure");
                genericResponse.setMessage(errorMessage.toString());
                genericResponse.setStatus(400);
            } else if (value == null || value.isEmpty() || value.equalsIgnoreCase("null")) {
                genericResponse.setTimestamp(LocalDateTime.now().toString());
                genericResponse.setStatus(400);
                genericResponse.setValue(agentDisposition);
                genericResponse.setMessage("Error occurred while saving Agent Disposition: ");
            } else {
                genericResponse.setTimestamp(LocalDateTime.now().toString());
                genericResponse.setValue(value);
                genericResponse.setMessage("Agent Disposition updated: " + agentDisposition.getActionId() + " Successfully");
                genericResponse.setStatus(200);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::save Agent Disposition : ", e.getMessage());
            genericResponse.setTimestamp(LocalDateTime.now().toString());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while saving Agent Disposition: " + e.getMessage());
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);

    }

    private static StringBuilder getStringBuilder(AgentDisposition agentDisposition) {
        StringBuilder errorMessage = new StringBuilder();

        if (agentDisposition.getActionId() == null || agentDisposition.getActionId().isEmpty() || agentDisposition.getActionId().equalsIgnoreCase("null")) {
            errorMessage.append("ActionId is null or empty. ");
        }

//        if (agentDisposition.getCalluniqueid() == null || agentDisposition.getCalluniqueid().isEmpty() || agentDisposition.getCalluniqueid().equalsIgnoreCase("null")) {
//            errorMessage.append("Calluniqueid is null or empty. ");
//        }

        if (agentDisposition.getArrivalTime() == null || agentDisposition.getArrivalTime().isEmpty() || agentDisposition.getArrivalTime().equalsIgnoreCase("null")) {
            errorMessage.append("ArrivalTime is null or empty. ");
        }

//        if (agentDisposition.getConnectedTime() == null || agentDisposition.getConnectedTime().isEmpty() || agentDisposition.getConnectedTime().equalsIgnoreCase("null")) {
//            errorMessage.append("ConnectedTime is null or empty. ");
//        }

        if (agentDisposition.getDisconnectedTime() == null || agentDisposition.getDisconnectedTime().isEmpty() || agentDisposition.getDisconnectedTime().equalsIgnoreCase("null")) {
            errorMessage.append("DisconnectedTime is null or empty. ");
        }
        return errorMessage;
    }

    @PostMapping("/activity")
    public GenericAgentResponse<AgentActivityRequest> SaveAgentActivitytoInteractiontable(@RequestBody AgentActivityRequest activityDetails) {
        GenericAgentResponse<AgentActivityRequest> response = new GenericAgentResponse<>();
        try {

            AgentActivityRequest agentActivity = agentService.saveAgentActToInteraction(activityDetails);
            response.setStatus(Response.Status.OK);
            response.setData(agentActivity);
            response.setStatusCode(200);
            response.setMessage("Activity updated in agent interaction table");

        } catch (ApplicationException e) {
            logger.error("{}:activity:ApplicationException:", activityDetails, e);
            response.setErrorMessages(Arrays.asList(e.getMessage()));
            response.setStatus(Response.Status.BAD_REQUEST);
        } catch (Exception e) {
            logger.error("{}:activity:Exception:", activityDetails, e);
            throw new RuntimeException(e);
        }
        return response;
    }

    @GetMapping("/getDispositionListforAgent")
    public ResponseEntity<GenericResponse> getDispositionListforAgent(@RequestParam String pbxExt)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return agentService.getDispositionListforAgent(pbxExt);
    }


    @GetMapping("/getDispositionListforCamp")
    public ResponseEntity<GenericResponse> getDispositionList(@RequestParam String disId)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return agentService.getDispositionList(disId);
    }

    @PostMapping("/agentHangUp")
    public ResponseEntity<GenericResponse> agentHangUp(@RequestBody AgentHangUpReq agentHangUpReq) {
        return agentService.agentHangUp(agentHangUpReq);
    }

    @PostMapping("/agentMobileUserHangUp")
    public ResponseEntity<GenericResponse> agentMobileUserHangUp(@RequestBody AgentHangUpReq agentHangUpReq) {
        return agentService.agentMobileUserHangUp(agentHangUpReq);
    }


    @PostMapping("/filter")
    public ResponseEntity<GenericResponse> filterAgentInteraction(@RequestBody FilterRequest filterRequest) {
        logger.info("Invoking Filter Agent Interaction Api ");
        return agentService.filterAgentInteraction(filterRequest);
    }

    @PostMapping("/filterAll")
    public ResponseEntity<GenericResponse> filterAgentInteractionforAll(@RequestBody FilterRequest filterRequest) {
        logger.info("Invoking Filter Agent Interaction Api ");
        return agentService.filterAgentInteractionforAll(filterRequest);
    }

    @PostMapping("/filterCount")
    public ResponseEntity<GenericResponse> getListCountforFilter(@RequestBody FilterRequest filterRequest) {
        logger.info("Invoking Filter Agent Interaction Count Api ");
        return agentService.getListCountforFilter(filterRequest);
    }

    @GetMapping("/getDispositionList")
    public ResponseEntity<GenericResponse> getDispositionList() {
        logger.info("Invoking Filter Agent Interaction Api ");
        return agentService.getDispositionList();
    }

    //    @GetMapping("/download")
//    public String downloadFile(@RequestParam String fileUrl) throws UnsupportedEncodingException {
//
//        String saveFilePath = "downloaded_audio.wav";
//        String file = "http://44.193.143.42/callrecording/_direct_agent_call_+917758070210__1234_20240620_070151.wav";
//        try {
//            URL url = new URL(file);
//            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
//            connection.setRequestMethod("GET");
//
//            try (InputStream inputStream = connection.getInputStream();
//                 FileOutputStream fileOutputStream = new FileOutputStream(saveFilePath)) {
//                byte[] buffer = new byte[1024];
//                int bytesRead;
//                while ((bytesRead = inputStream.read(buffer)) != -1) {
//                    fileOutputStream.write(buffer, 0, bytesRead);
//                }
//                return "Download complete";
//            }
//        } catch (IOException e) {
//            e.printStackTrace();
//            return "Download failed: " + e.getMessage();
//        }
//    }
//    @GetMapping("/download")
//    public ResponseEntity<byte[]> downloadFile(@RequestParam String id) throws UnsupportedEncodingException {
//        String file = "";
//
//        try {
//            file = agentService.getAudioFile(id);
//            URL url = new URL(file);
//            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
//            connection.setRequestMethod("GET");
//
//            try (InputStream inputStream = connection.getInputStream();
//                 ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
//                byte[] data = new byte[1024];
//                int bytesRead;
//                while ((bytesRead = inputStream.read(data, 0, data.length)) != -1) {
//                    buffer.write(data, 0, bytesRead);
//                }
//                buffer.flush();
//
//                HttpHeaders headers = new HttpHeaders();
//                headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=downloaded_audio.wav");
//                headers.add(HttpHeaders.CONTENT_TYPE, "audio/wav");
//
//                return new ResponseEntity<>(buffer.toByteArray(), headers, HttpStatus.OK);
//            }
//        } catch (IOException e) {
//            e.printStackTrace();
//            return new ResponseEntity<>(("Download failed: " + e.getMessage()).getBytes(), HttpStatus.INTERNAL_SERVER_ERROR);
//        }
//    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> downloadFile(@RequestParam String id) {
        String file = "";

        try {
            file = agentService.getAudioFilebyAMI(id);

            // If file is null or empty, fall back to getAudioFile
            if (file == null || file.trim().isEmpty()) {
                file = agentService.getAudioFile(id);
            } else {
                file = "http://localhost:8082/cbmACD/agent/play?filename="+file;
            }

            file = agentService.getAudioFile(id);
            URL url = new URL(file);

            // Check if the URL is HTTPS and set up an SSL context to trust all certificates (use only for testing)
            if (url.getProtocol().equalsIgnoreCase("https")) {
                trustAllCertificates();
            }

            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");

            try (InputStream inputStream = connection.getInputStream();
                 ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {

                byte[] data = new byte[1024];
                int bytesRead;
                while ((bytesRead = inputStream.read(data, 0, data.length)) != -1) {
                    buffer.write(data, 0, bytesRead);
                }
                buffer.flush();

                HttpHeaders headers = new HttpHeaders();
                headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=downloaded_audio.wav");
                headers.add(HttpHeaders.CONTENT_TYPE, "audio/wav");

                return new ResponseEntity<>(buffer.toByteArray(), headers, HttpStatus.OK);
            }
        } catch (IOException e) {
            e.printStackTrace();
            return new ResponseEntity<>(("Download failed: " + e.getMessage()).getBytes(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private void trustAllCertificates() throws IOException {
        try {
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, new TrustManager[]{new X509TrustManager() {
                public java.security.cert.X509Certificate[] getAcceptedIssuers() {
                    return null;
                }

                public void checkClientTrusted(java.security.cert.X509Certificate[] certs, String authType) {
                }

                public void checkServerTrusted(java.security.cert.X509Certificate[] certs, String authType) {
                }
            }}, new java.security.SecureRandom());
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());

            HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);
        } catch (Exception e) {
            throw new IOException("Failed to setup HTTPS trust", e);
        }
    }


    @GetMapping("/plays")
    public ResponseEntity<Resource> playFilee(@RequestParam String filename) {
        try {

            filename = URLDecoder.decode(filename, StandardCharsets.UTF_8.name());
            logger.info("Decoded filename: " + filename);
            String remotePath = remoteDir  + filename;
            logger.info("Remote path: " + remotePath);
            ChannelSftp channel = sftpChannelss(); // Your SFTP setup method
            InputStream inputStream = channel.get(remotePath);
            InputStreamResource resource = new InputStreamResource(inputStream);
            // Return the file as response
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                    .contentType(MediaType.parseMediaType("audio/wav"))
                    .body(resource);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    @GetMapping("/play")
    public ResponseEntity<Resource> playFile(@RequestParam String filename) {
        ChannelSftp channel = null;
        Session session = null;

        try {
            filename = URLDecoder.decode(filename, StandardCharsets.UTF_8.name());
            logger.info("Decoded filename: {}", filename);
            String remotePath = remoteDir + filename;

            // Establish SFTP connection
            var connection = sftpChannel();
            channel = connection.getKey();
            session = connection.getValue();

            // Download file content into a byte array
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            channel.get(remotePath, outputStream);  // full file download
            byte[] fileBytes = outputStream.toByteArray();

            // Wrap byte array into a ByteArrayResource
            ByteArrayResource resource = new ByteArrayResource(fileBytes);

            // Return full file in response
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                    .contentLength(fileBytes.length)
                    .contentType(MediaType.parseMediaType("audio/wav"))
                    .body(resource);

        } catch (Exception e) {
            logger.error("❌ Error fetching file from SFTP:", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } finally {
            // Clean up
            if (channel != null) channel.exit();
            if (session != null) session.disconnect();
        }
    }


    public AbstractMap.SimpleEntry<ChannelSftp, Session> sftpChannel() {
        try {
            JSch jsch = new JSch();
            Session session = jsch.getSession(sshProperties.getUser(), sshProperties.getHost(), sshProperties.getPort());
            session.setPassword(sshProperties.getPassword());

            java.util.Properties config = new java.util.Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);
            session.connect();

            Channel channel = session.openChannel("sftp");
            channel.connect();

            return new AbstractMap.SimpleEntry<>((ChannelSftp) channel, session);

        } catch (JSchException e) {
            logger.error("SFTP connection failed", e);
            throw new RuntimeException("Unable to establish SFTP connection", e);
        }
    }



    public ChannelSftp sftpChannelss() {
        String host = sshProperties.getHost();
        String user = sshProperties.getUser();
        String password = sshProperties.getPassword();
        int port = sshProperties.getPort();

        // Use the properties here
        logger.info("Connecting to: " + host + ":" + port + " as " + user);

        try {
            JSch jsch = new JSch();
            Session session = jsch.getSession(user, host, port);
            session.setPassword(password);

            java.util.Properties config = new java.util.Properties();
            config.put("StrictHostKeyChecking", "no");
            session.setConfig(config);

            session.connect();

            Channel channel = session.openChannel("sftp");
            channel.connect();

            return (ChannelSftp) channel;

        } catch (JSchException e) {
            logger.error("SFTP connection failed: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    @GetMapping("/customerInteraction")
    public ResponseEntity<GenericResponse> customerInteraction(@RequestParam String customerNo) {
        return agentService.customerInteraction(customerNo);
    }

    @GetMapping("/dayActivity")
    public ResponseEntity<GenericResponse> dayActivity(@RequestParam String supervisor) {
        return agentService.dayActivity(supervisor);
    }

    @GetMapping("/notificationClear")
    public ResponseEntity<GenericResponse> notificationClear(@RequestParam String id, @RequestParam String userId) {
        return agentService.notificationClear(id, userId);
    }

    @GetMapping("/missedCallClear")
    public ResponseEntity<GenericResponse> missedCallClear(@RequestParam String id, @RequestParam String userId) {
        return agentService.missedCallClear(id, userId);
    }

    public String getSupervisor(String loginId) {
        return agentService.getSupervisor(loginId);
    }

    @GetMapping("/getAllMissedCalls")
    public ResponseEntity<GenericResponse> getAllMissedCalls(@RequestParam String userId) {
        return agentService.getAllMissedCalls(userId);
    }

    @GetMapping("/getAllNotifications")
    public ResponseEntity<GenericResponse> getAllNotifications(@RequestParam String userId) {
        return agentService.getAllNotifications(userId);
    }

    @PostMapping("/uiLogs")
    public ResponseEntity<GenericResponse> uiLogs(@RequestBody UILogs uiLogs) {
        return agentService.uiLogs(uiLogs);
    }

    @PostMapping("/agentQueueStatus")
    public ResponseEntity<GenericResponse> agentQueueStatus(@RequestBody AgentQueueRequest status) {
        logger.debug("Agent Queue Status : " + status.toString());
        return agentService.agentQueueStatus(status);
    }
    
    @GetMapping("/getAgentIdsForSupervisor")
    public ResponseEntity<GenericResponse> getAgentIdsForSupervisor(@RequestParam String supervisorId) {
        List<String> agentIds = agentService.getAgentIdsForSupervisor(supervisorId);

        GenericResponse response = new GenericResponse();
        response.setMessage("Agents retrieved successfully.");
        response.setValue(agentIds);

        return ResponseEntity.ok(response);
    }
    
    
    
    
    @PostMapping("/agentSuperhangUp")
    public ResponseEntity<GenericResponse> agentSuperhangUp(@RequestBody AgentSuperHangup status) {
        logger.debug("Agent Super hang Up Status : " + status.toString());
        return agentService.agentSuperhangUp(status);
    }

    @GetMapping("/searchNumber")
    public ResponseEntity<GenericResponse> searchBar(@RequestParam String number) {
        logger.debug("Agent Interaction searching Number : " + number);
        return agentService.searchBar(number);
    }

    @GetMapping("/getAgentInteraction")
    public ResponseEntity<GenericResponse> getAgentInteraction(@RequestParam String callUniqueId) {
        logger.debug("Get Agent Interaction for call Id : " + callUniqueId);
        return agentService.getAgentInteraction(callUniqueId);
    }

    @PostMapping("/updateTranscript")
    public ResponseEntity<GenericResponse> updateTranscript(@RequestParam String callUniqueId) {
        logger.debug("updateTranscript status for call Id : " + callUniqueId);
        return agentService.updateTranscript(callUniqueId);
    }

    @GetMapping("/agentCallHistory")
    public ResponseEntity<GenericResponse> getAgentCallHistory(@RequestParam String pbxExt) {
        GenericResponse genericResponse = new GenericResponse();
        AgentCallHistory agentCallHistory = agentService.getAgentCallHistory(pbxExt);
        if (agentCallHistory!=null) {
            genericResponse.setTimestamp(LocalDateTime.now().toString());
            genericResponse.setStatus(200);
            genericResponse.setValue(agentCallHistory);
            genericResponse.setMessage("Success");
        }else {
            genericResponse.setTimestamp(LocalDateTime.now().toString());
            genericResponse.setStatus(400);
            genericResponse.setValue(null);
            genericResponse.setMessage("Failed");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @GetMapping("/all")
    public List<AgentDetailDTO> agentDetail(){
        return agentService.getAllUsers();
    }

    @PostMapping("/hangUp")
    public String agentHangUp(ConferenceRequest request) {
        return conferenceTransferService.hangupConference(request);
    }


    @GetMapping("/agentLiveStaus")
    public ResponseEntity<GenericResponse> getAgentLiveStatus(HttpServletRequest request){
        return agentService.getAgentLiveStatus(request.getHeader("Tenantid"));
    }

    @GetMapping("/agentLiveAllStatus")
    public ResponseEntity<GenericResponse> getAgentLiveStatusforALL(HttpServletRequest request){
        return agentService.getAgentLiveStatusforALL(request.getHeader("Tenantid"));
    }

    @GetMapping("/getagentLiveStatus")
    public ResponseEntity<GenericResponse> getAgentLiveStatusbyPBX(@RequestParam String pbxExt){
        return agentService.getAgentLiveStatusbyPBX(pbxExt,TenantContext.getTenantId());
    }

    @PostMapping("/agentinteraction/listALL/download")
    public ResponseEntity<ByteArrayResource> exportAgentSummary(@RequestParam String agentId,@RequestBody PageRequest request) {
        try {
            List<AgentInteractionRequest> interactions =
                    agentService.getAgentInteractionListforall(agentId, request);
            String tenantId = TenantContext.getTenantId();

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("Agent Interactions");
            int rowIdx = 0;

            String[] headers = {
                    "Id", "Ani Number", "Agent Id", "Action Id", "Dins", "Date", "Arrival Time", "Connected Time",
                    "Disconnected Time", "Skill Group", "Channel", "Call Status", "Duration", "Direction",
                    "Recording", "Download", "Disposition", "Rec Add Time", "Tenant Id", "Call Unique Id", "Is Transcript"
            };

            Row headerRow = sheet.createRow(rowIdx++);
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
            }
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            for (AgentInteractionRequest interaction : interactions) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(empty(interaction.getId()));
                row.createCell(1).setCellValue(empty(interaction.getAniNumber()));
                row.createCell(2).setCellValue(empty(interaction.getAgentId()));
                row.createCell(3).setCellValue(empty(interaction.getActionId()));
                row.createCell(4).setCellValue(empty(interaction.getDins()));
                row.createCell(5).setCellValue(empty(interaction.getDate()));
                row.createCell(6).setCellValue(empty(interaction.getArrivalTime()));
                row.createCell(7).setCellValue(empty(interaction.getConnectedTime()));
                row.createCell(8).setCellValue(empty(interaction.getDisconnectedTime()));
                row.createCell(9).setCellValue(empty(interaction.getSkillGroup()));
                row.createCell(10).setCellValue(empty(interaction.getChannel()));
                row.createCell(11).setCellValue(empty(interaction.getCallStatus()));
                row.createCell(12).setCellValue(empty(interaction.getDuration()));
                row.createCell(13).setCellValue(empty(interaction.getDirection()));
                row.createCell(14).setCellValue(empty(interaction.getRecording()));
                row.createCell(15).setCellValue(empty(interaction.getDownload()));
                row.createCell(16).setCellValue(empty(interaction.getDisposition()));
                row.createCell(17).setCellValue(empty(interaction.getRecAddTime()));
                row.createCell(18).setCellValue(empty(tenantId));
                row.createCell(19).setCellValue(empty(interaction.getCalluniqueid()));
                row.createCell(20).setCellValue(empty(interaction.getIsTranscript()));
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            workbook.close();

            ByteArrayResource resource = new ByteArrayResource(out.toByteArray());

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=AgentInteractionsSummary.xlsx")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .contentLength(resource.contentLength())
                    .body(resource);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    private String empty(String value) {
        return value == null ? "" : value;
    }

    private final ObjectMapper objectMapper = new ObjectMapper();

    @PostMapping("/filter/download")
    public ResponseEntity<ByteArrayResource> exportAgentInteractions(@RequestBody FilterRequest filterRequest) {
        try {
            ResponseEntity<GenericResponse> responseEntity = agentService.filterAgentInteraction(filterRequest);

            if (responseEntity.getStatusCode() != HttpStatus.OK || responseEntity.getBody() == null) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
            }

            GenericResponse response = responseEntity.getBody();
            List<AgentInteractionRequest> interactions = new ArrayList<>();
            String tenantId = TenantContext.getTenantId();
           
            Object value = response.getValue();
            if (value instanceof List<?>) {
                for (Object obj : (List<?>) value) {
                    AgentInteractionRequest item = objectMapper.convertValue(obj, AgentInteractionRequest.class);
                    interactions.add(item);
                }
            }

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("Agent Interactions");
            int rowIdx = 0;

            String[] headers = {
                    "Id", "Ani Number", "Agent Id", "Action Id", "Dins", "Date", "Arrival Time", "Connected Time",
                    "Disconnected Time", "Skill Group", "Channel", "Call Status", "Duration", "Direction",
                    "Recording", "Download", "Disposition", "Rec Add Time", "Tenant Id", "Call Unique Id", "Is Transcript"
            };

            Row headerRow = sheet.createRow(rowIdx++);
            for (int i = 0; i < headers.length; i++) {
                headerRow.createCell(i).setCellValue(headers[i]);
            }
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }
            for (AgentInteractionRequest interaction : interactions) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(empty(interaction.getId()));
                row.createCell(1).setCellValue(empty(interaction.getAniNumber()));
                row.createCell(2).setCellValue(empty(interaction.getAgentId()));
                row.createCell(3).setCellValue(empty(interaction.getActionId()));
                row.createCell(4).setCellValue(empty(interaction.getDins()));
                row.createCell(5).setCellValue(empty(interaction.getDate()));
                row.createCell(6).setCellValue(empty(interaction.getArrivalTime()));
                row.createCell(7).setCellValue(empty(interaction.getConnectedTime()));
                row.createCell(8).setCellValue(empty(interaction.getDisconnectedTime()));
                row.createCell(9).setCellValue(empty(interaction.getSkillGroup()));
                row.createCell(10).setCellValue(empty(interaction.getChannel()));
                row.createCell(11).setCellValue(empty(interaction.getCallStatus()));
                row.createCell(12).setCellValue(empty(interaction.getDuration()));
                row.createCell(13).setCellValue(empty(interaction.getDirection()));
                row.createCell(14).setCellValue(empty(interaction.getRecording()));
                row.createCell(15).setCellValue(empty(interaction.getDownload()));
                row.createCell(16).setCellValue(empty(interaction.getDisposition()));
                row.createCell(17).setCellValue(empty(interaction.getRecAddTime()));
                row.createCell(18).setCellValue(empty(tenantId));
                row.createCell(19).setCellValue(empty(interaction.getCalluniqueid()));
                row.createCell(20).setCellValue(empty(interaction.getIsTranscript()));
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            workbook.close();

            ByteArrayResource resource = new ByteArrayResource(out.toByteArray());

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=AgentInteractions.xlsx")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .contentLength(resource.contentLength())
                    .body(resource);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    @PostMapping("/agentinteractionforAI")
    public ResponseEntity<GenericResponse> saveorupdateAgentInteractionforAI(@RequestBody AgentInteractionRequest agentInteraction) {
        GenericResponse genericResponse = new GenericResponse();
        AgentInteractionRequest value = null;
        try {
            logger.info("AgentInteractionRequest AI : "+agentInteraction.toString());
            value = agentService.saveAgentInteraction(agentInteraction);
            genericResponse.setValue(value);
            genericResponse.setMessage("Agent Interaction saved : " + value.getAgentId() + " Successfully");
            genericResponse.setStatus(200);
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::saveAgentInteraction AI: ", e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while " + value.getAgentId() + " the save Agent Interaction AI");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }


    @PostMapping("/ai-agent-tranfer")
    public ResponseEntity<GenericResponse>updateAiAgentTransfer(@RequestBody AiAgentTransferRequest aiAgentTransferRequest) {
        logger.debug("updateTranscript status for call Id : " + aiAgentTransferRequest.toString());
        return agentService.updateAiAgentTransfer(aiAgentTransferRequest);
    }

    @PostMapping("/aiAgentTranfer")
    public ResponseEntity<GenericResponse> updateAiAgentTransfer1(@RequestBody AiAgentTransferRequest aiAgentTransferRequest) {
        logger.info("updateTranscript status for call Id : " + aiAgentTransferRequest.toString());
//        if (aiAgentTransferRequest.getAudioSocketChannelId() != null && aiAgentTransferRequest.getTransferFlag()) {
//            logger.info("Dialing to this customer : " + asteriskConn.dialPhysicalAgent(aiAgentTransferRequest.getAudioSocketChannelId()));
//        }
        return agentService.updateAiAgentTransfer(aiAgentTransferRequest);
    }

    @GetMapping("/getTransferFlag")
    public ResponseEntity<GenericResponse> getByCallUuid(@RequestParam String callUuid) {
        return agentService.getAiAgentTransfer(callUuid);
    }
    
    @GetMapping("/summary")
    public ResponseEntity<GenericResponse> getSummary(@RequestParam String agentId) {
    	return agentService.getSummary(agentId);

    }


    @PostMapping("/agentinteraction/listQA")
    public GenericAgentResponse<List<AgentInteractionRequest>> getListOfAgentSummaryQA( @RequestBody PageRequest request) throws Exception {
        GenericAgentResponse<List<AgentInteractionRequest>> response = new GenericAgentResponse<>();
        List<AgentInteractionRequest> agentInteractionList = new ArrayList<>();
        try {
            request.setTenantId(TenantContext.getTenantId());
            agentInteractionList = agentService.getAgentInteractionListQA(request);
            response.setDataList(agentInteractionList);
            response.setStatus(Response.Status.OK);
            response.setMessage("Fetched Successfully");
            response.setSize(agentInteractionList.size());
            response.setStatusCode(200);
        } catch (Exception e) {
            logger.error("{}:agentInteraction:Exception:", e);
            throw new RuntimeException();
        }
        return response;
    }


}
