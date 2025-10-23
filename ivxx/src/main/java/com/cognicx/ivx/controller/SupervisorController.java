package com.cognicx.ivx.controller;

import com.cognicx.ivx.Dto.CallFunction;
import com.cognicx.ivx.Request.*;
//import com.cognicx.ivx.Request.BlindTransfer;
//import com.cognicx.ivx.Request.ConferenceRequest;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.response.QueueEvent;
import com.cognicx.ivx.service.AsteriskService;
import com.cognicx.ivx.service.CampaignService;
import com.cognicx.ivx.service.impl.ConferenceTransferService;
import com.cognicx.ivx.service.impl.RedisServiceImpl;

//import io.jsonwebtoken.lang.Collections;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import jakarta.servlet.http.HttpServletRequest;
import org.asteriskjava.manager.TimeoutException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.text.ParseException;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@CrossOrigin
@RequestMapping("/supervisor")
public class SupervisorController {

    @Autowired
    AsteriskService asteriskService;
    
    @Autowired
    RedisServiceImpl redisServiceImpl;

    @Autowired
    ConferenceTransferService conferenceTransferService;

    @Autowired
    CampaignService campaignService;

    private static final Logger logger = LogManager.getLogger(SupervisorController.class);
    
//  @PostMapping("/consultAgent")
//  public ResponseEntity<GenericResponse> consultAgent(@RequestBody ConsultAgentRequest  request) {
//      logger.info("Invoked on the consult Agent Make Call {} ",request.toString());
//      return asteriskService.consultAgentMakeCall(request);
//  }
//
//  @PostMapping("/consultAgentHangUp")
//  public ResponseEntity<GenericResponse> consultAgent(@RequestBody ConsultAgentRequest  request) {
//      logger.info("Invoked on the consult Agent HangUp {} ",request.toString());
//      return asteriskService.consultAgentHangUp(request);
//  }
//
//  @PostMapping("/consultAgentTransferorConf")
//  public ResponseEntity<GenericResponse> consultAgent(@RequestBody ConsultAgentRequest  request) {
//      logger.info("Invoked on the consultAgentTransferorConf {} ",request.toString());
//      return asteriskService.consultAgent(request);
//  }
@PostMapping("/startSurveyCall")
public ResponseEntity<GenericResponse> startSurveyCallAPI(@RequestBody SurveyRequest req) {

    GenericResponse response = new GenericResponse();
    response.setTimestamp(LocalDateTime.now().toString());

    try {
        List<String> nullFields = new ArrayList<>();
        if (isNullOrEmpty(req.getLang())) nullFields.add("lang");
        if (isNullOrEmpty(req.getOriginator())) nullFields.add("originator");
        if (isNullOrEmpty(req.getSurveyTransfer())) nullFields.add("surveyTransfer");
        if (isNullOrEmpty(req.getAgentName())) nullFields.add("agentName");
        if (isNullOrEmpty(req.getAgentId())) nullFields.add("agentId");
        if (isNullOrEmpty(req.getConferenceId())) nullFields.add("conferenceId");

        if (!nullFields.isEmpty()) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.setError("Missing required fields");
            response.setMessage("The following fields are null or empty: " + String.join(", ", nullFields));
            response.setValue(req);
            return ResponseEntity.badRequest().body(response);
        }
        if (req.getSurveyTransfer()!=null&&req.getSurveyTransfer().equalsIgnoreCase("NO")) {
            response.setStatus(HttpStatus.OK.value());
            response.setMessage("Survey call initiated for confId: " + req.getConferenceId() + ", lang: " + req.getLang());
            response.setValue(req);
            logger.info("Redirect response for confId {}: {}", req.getConferenceId(), response);
            return ResponseEntity.ok(response);
        }


        req = asteriskService.startSurveyCall(req);
        if (req.getChannel()==null) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.setError("Failed to start survey call");
            response.setMessage("Failed to start survey call for confId: " + req.getConferenceId());
            response.setValue(req);
            return ResponseEntity.badRequest().body(response);
        }
        response.setStatus(HttpStatus.OK.value());
        response.setMessage("Survey call initiated for confId: " + req.getConferenceId() + ", lang: " + req.getLang());
        response.setValue(req);
        logger.info("Redirect response for confId {}: {}", req.getConferenceId(), response);
        return ResponseEntity.ok(response);
    } catch (Exception e) {
        logger.error("Error starting survey call for request {}: {}", req, e.getMessage());
        response.setStatus(HttpStatus.BAD_REQUEST.value());
        response.setError("Error starting survey call for request : "+e.getMessage());
        response.setMessage("Failed to start survey call for confId: " + req.getConferenceId());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }
}

    private boolean isNullOrEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }
    
    @PostMapping("/callFunction")
    public ResponseEntity<GenericResponse> connectSupervisor(@RequestBody CallFunction callFunction) throws IOException, TimeoutException {
        return  asteriskService.connectSupervisor(callFunction);
    }

    @PostMapping("/callFunctionHangup")
    public ResponseEntity<GenericResponse> callFunctionHangup(@RequestBody AgentHangUpReq req) {
        GenericResponse response = new GenericResponse();

        if (req.getActionId() == null || req.getActionId().isEmpty()){
            response.setStatus(400); // Bad Request
            response.setMessage("ActionId for Hangup is missing.");
            response.setTimestamp(LocalDateTime.now().toString());
            response.setError("Missing required parameters");
            response.setPath("/callFunctionHangup");
            return ResponseEntity.status(HttpStatus.OK).body(response);
        }

        String result = asteriskService.hangupbyActionId(req.getActionId());

        if ("success".equalsIgnoreCase(result)) {
            response.setMessage("Agent call hangup successful.");
            response.setStatus(200);
            return ResponseEntity.ok(response);
        } else {
            response.setMessage("Failed to hang up the call.");
            response.setStatus(400);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PostMapping("/transfer")
    public ResponseEntity<GenericResponse> agentTransferCall(@RequestBody BlindTransfer blindTransfer) {
            return conferenceTransferService.agentTransferCall(blindTransfer);
    }

    @PostMapping("/unHoldTransferorConf")
    public ResponseEntity<GenericResponse> unHoldTransferorConf(@RequestBody ConferenceRequest request) {
        return conferenceTransferService.unHoldTransferorConf(request);
    }


//    @PostMapping("/transfer")
//    public boolean blindTransfer(@RequestBody BlindTransfer blindTransfer) throws IOException {
//        return conferenceTransferService.transferCall(blindTransfer);
//    }


    @PostMapping("/attend-tranfer")
    public ResponseEntity<GenericResponse> attendTranfer(@RequestBody BlindTransfer blindTransfer){

        GenericResponse genericResponse = new GenericResponse();
        String tenantId = TenantContext.getTenantId();
        if (blindTransfer == null || blindTransfer.getConferenceId() == null) {
            genericResponse.setStatus(400);
            genericResponse.setMessage("Transfer details not found for call that conferenceID");
            genericResponse.setValue(blindTransfer);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
        blindTransfer.setTenantId(tenantId);
        // Call the service method and build response based on result
        boolean success = conferenceTransferService.attendTransferbyHangUp(blindTransfer);

        if (success) {
            genericResponse.setStatus(200);
            genericResponse.setMessage("Transfer attended successfully.");
            genericResponse.setValue(blindTransfer);
            return ResponseEntity.ok(genericResponse);
        } else {
            genericResponse.setStatus(500);
            genericResponse.setMessage("Failed to attend the transfer.");
            genericResponse.setValue(blindTransfer);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
    }


    @PostMapping("/bridge")
    public String bridge(@RequestParam String channel1, @RequestParam String channel2) throws IOException, TimeoutException {
        return asteriskService.bridge(channel1,channel2);
    }



    @PostMapping("/conference")
    public boolean conferenceCall(@RequestParam String callerChannel, @RequestParam String conferenceNumber) throws IOException, TimeoutException {
        return asteriskService.moveCustomerToConference(callerChannel,conferenceNumber);
    }


    @PostMapping("/conference/join")
    public ResponseEntity<GenericResponse> joinConference(@RequestBody ConferenceRequest request) {


        String tenantId = TenantContext.getTenantId();

        GenericResponse genericResponse = new GenericResponse();
        if (request == null || request.getConferenceRoom() == null) {
            genericResponse.setStatus(400);
            genericResponse.setMessage("joinConference failed: getConferenceRoom ID is missing.");
            genericResponse.setValue(request);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }

        request.setTenantId(tenantId);
        request.setCallID(UUID.randomUUID().toString());
        // Call service method
        String success = conferenceTransferService.addAgentToConference(request);

        genericResponse.setStatus(200);
        genericResponse.setMessage("Agent Joined successfully in the conference.");
        genericResponse.setValue(request);
        genericResponse.setError(success);
        return ResponseEntity.ok(genericResponse);
    }


    @PostMapping("/conference/kick")
    public ResponseEntity<GenericResponse> kickAgentFromConference(@RequestBody ConferenceRequest request) {

        GenericResponse genericResponse = new GenericResponse();
        if (request == null || request.getConferenceRoom() == null) {
            genericResponse.setStatus(400);
            genericResponse.setMessage("kickAgent failed: getConferenceRoom ID is missing.");
            genericResponse.setValue(request);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }

        // Call service method
        String success = conferenceTransferService.kickAgentFromConference(request);

        genericResponse.setStatus(200);
        genericResponse.setMessage("Agent kicked successfully in the conference.");
        genericResponse.setValue(request);
        genericResponse.setError(success);
        return ResponseEntity.ok(genericResponse);
    }
    
//  @PostMapping("/conference/mute")
//  public String muteAgentFromConference(@RequestBody ConferenceRequest request)  {
//      return conferenceTransferService.muteAgentFromConference(request);
//  }
//
//  @PostMapping("/conference/unmute")
//  public String unMuteAgentFromConference(@RequestBody ConferenceRequest request) {
//      return conferenceTransferService.unMuteAgentFromConference(request);
//  }

    @PostMapping("/conference/mute")
    public ResponseEntity<GenericResponse> muteAgentFromConference(@RequestBody ConferenceRequest request) {
        GenericResponse genericResponse = new GenericResponse();

        // Validate the request
        if (request == null || request.getConferenceRoom() == null) {
            genericResponse.setStatus(400);
            genericResponse.setMessage("Mute failed: getConferenceRoom ID is missing.");
            genericResponse.setValue(request);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }

        // Call service method
        String success = conferenceTransferService.muteAgentFromConference(request);

        genericResponse.setStatus(200);
        genericResponse.setMessage("Agent muted successfully in the conference.");
        genericResponse.setValue(request);
        genericResponse.setError(success);
        return ResponseEntity.ok(genericResponse);

    }


    @PostMapping("/conference/unmute")
    public ResponseEntity<GenericResponse> unMuteAgentFromConference(@RequestBody ConferenceRequest request) {
        GenericResponse genericResponse = new GenericResponse();

        // Validate the request
        if (request == null || request.getConferenceRoom() == null) {
            genericResponse.setStatus(400);
            genericResponse.setMessage("Unmute failed: getConferenceRoom ID is missing.");
            genericResponse.setValue(request);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }

        // Call service method
        String success = conferenceTransferService.unMuteAgentFromConference(request);


        genericResponse.setStatus(200);
        genericResponse.setMessage("Agent unmuted successfully in the conference.");
        String callId = conferenceTransferService.getCallId(request.getConferenceRoom(), request.getPbxExt());
        request.setCallID(callId);
        genericResponse.setValue(request);
        genericResponse.setError(success);
        return ResponseEntity.ok(genericResponse);

    }

    @PostMapping("/conference/merge")
    public ResponseEntity<GenericResponse> mergeAgentFromConference(@RequestBody ConferenceRequest request) {
        GenericResponse genericResponse = new GenericResponse();

        // Validate the request
        if (request == null || request.getConferenceRoom() == null) {
            genericResponse.setStatus(400);
            genericResponse.setMessage("Unmute failed: getConferenceRoom ID is missing.");
            genericResponse.setValue(request);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
        // Call service method
        String success = conferenceTransferService.unMuteAgentFromConference(request);
        genericResponse.setStatus(200);
        genericResponse.setMessage("Agent merge successfully in the conference.");
        genericResponse.setValue(request);
        genericResponse.setError(success);
        return ResponseEntity.ok(genericResponse);
    }

    @PostMapping("/conference/hangup")
    public String hangupConference(@RequestBody ConferenceRequest request) {
        return conferenceTransferService.hangupConference(request);
    }

    @PostMapping("/conference/hold")
    public ResponseEntity<GenericResponse> holdConference(@RequestBody ConferenceRequest request) {
        logger.info("Received holdConference request: ConferenceRoom={}, FromExt={}",
                request.getConferenceRoom(), request.getFromExt());

        GenericResponse genericResponse = new GenericResponse();

        try {
            String response = asteriskService.playHoldOnConference(request.getConferenceRoom(), "mute", request.getFromExt());
            logger.info("playHoldOnConference (mute) response: {}", response);

            genericResponse.setStatus(200);
            genericResponse.setMessage(response);
            genericResponse.setValue(request);
            return ResponseEntity.ok(genericResponse);

        } catch (Exception e) {
            logger.error("Error in holdConference for ConferenceRoom={}, FromExt={}: {}",
                    request.getConferenceRoom(), request.getFromExt(), e.getMessage(), e);

            genericResponse.setStatus(400);
            genericResponse.setMessage("Failed to hold conference: " + e.getMessage());
            genericResponse.setValue(request);
            genericResponse.setError(e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
    }
    @PostMapping("/conference/unhold")
    public ResponseEntity<GenericResponse> unholdConference(@RequestBody ConferenceRequest request) {
        logger.info("Received unholdConference request: ConferenceRoom={}, FromExt={}",
                request.getConferenceRoom(), request.getFromExt());

        GenericResponse genericResponse = new GenericResponse();

        try {
            String response = asteriskService.playHoldOnConference(request.getConferenceRoom(), "unmute", request.getFromExt());
            logger.info("playHoldOnConference (unmute) response: {}", response);

            genericResponse.setStatus(200);
            genericResponse.setMessage(response);
            genericResponse.setValue(request);
            return ResponseEntity.ok(genericResponse);

        } catch (Exception e) {
            logger.error("Error in unholdConference for ConferenceRoom={}, FromExt={}: {}",
                    request.getConferenceRoom(), request.getFromExt(), e.getMessage(), e);

            genericResponse.setStatus(400);
            genericResponse.setMessage("Failed to unhold conference: " + e.getMessage());
            genericResponse.setValue(request);
            genericResponse.setError(e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
    }



    @PostMapping("/add")
    public ResponseEntity<String> addConference(@RequestBody ConferenceRequest request) {
        conferenceTransferService.sendAddConferenceRequest(request.getPbxExt(), request.getConferenceRoom());
        return ResponseEntity.ok("Conference add request processed.");
    }

    @GetMapping("/getChannelGroupByKey")
    public ResponseEntity<?> getChannelGroupByKey(@RequestParam String key) {
        try {
            if (key == null || key.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Key is null or empty"));
            }
            ChannelGroup channelGroup = conferenceTransferService.getChannelGroupByKey(key);
            if (channelGroup != null) {
                // Return as JSON
                return ResponseEntity.ok(channelGroup);
            } else {
                // Return 404 if not found
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "ChannelGroup not found for key: " + key));
            }
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Server error: " + e.getMessage()));
        }
    }

    @GetMapping("/getConferenceGroup")
    public ResponseEntity<GenericResponse> getConferenceGroup(
            @RequestParam String conferenceRoom,
            HttpServletRequest request) {

        GenericResponse genericResponse = new GenericResponse();

        try {
            if (conferenceRoom == null || conferenceRoom.isBlank()) {
                genericResponse.setTimestamp(java.time.OffsetDateTime.now().toString());
                genericResponse.setStatus(HttpStatus.BAD_REQUEST.value());
                genericResponse.setError(HttpStatus.BAD_REQUEST.getReasonPhrase());
                genericResponse.setMessage("conferenceRoom is null or empty");
                genericResponse.setPath(request.getRequestURI());
                genericResponse.setValue(conferenceRoom);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
            }

            Map<String, Object> channelGroup = conferenceTransferService.getConferenceGroup(conferenceRoom);
            if (channelGroup == null || channelGroup.isEmpty()) {
                genericResponse.setTimestamp(java.time.OffsetDateTime.now().toString());
                genericResponse.setStatus(HttpStatus.NOT_FOUND.value());
                genericResponse.setError(HttpStatus.NOT_FOUND.getReasonPhrase());
                genericResponse.setMessage("ChannelGroup not found for conferenceRoom: " + conferenceRoom);
                genericResponse.setPath(request.getRequestURI());
                genericResponse.setValue(conferenceRoom);
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(genericResponse);
            }

            genericResponse.setTimestamp(java.time.OffsetDateTime.now().toString());
            genericResponse.setStatus(HttpStatus.OK.value());
            genericResponse.setMessage("Success");
            genericResponse.setPath(request.getRequestURI());
            genericResponse.setValue(channelGroup);
            return ResponseEntity.ok(genericResponse);

        } catch (Exception e) {
            // ❌ Error
            logger.error("Exception in getConferenceGroup: {}", e.getMessage(), e);
            genericResponse.setTimestamp(java.time.OffsetDateTime.now().toString());
            genericResponse.setStatus(HttpStatus.BAD_REQUEST.value());
            genericResponse.setError(e.getClass().getSimpleName());
            genericResponse.setMessage("Failed to get conference group: " + e.getMessage());
            genericResponse.setPath(request.getRequestURI());
            genericResponse.setValue(conferenceRoom);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
    }


    @GetMapping("/queue-metrics")
    public ResponseEntity<?> getSupervisorQueueMetrics(@RequestParam String supervisorId) {
    	 try {
             redisServiceImpl.pushDataForSupervisor(supervisorId);
             return ResponseEntity.ok("Data pushed successfully for supervisor: " + supervisorId);
         } catch (Exception e) {
             return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                  .body("Error: " + e.getMessage());
         }
     }
    
    @GetMapping("/queue-metrics_all")
    public ResponseEntity<?> getQueueMetrics() {
    	 try {
             redisServiceImpl.pushData();
             return ResponseEntity.ok("Data pushed successfully");
         } catch (Exception e) {
             return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                  .body("Error: " + e.getMessage());
         }
     }
    @GetMapping("/queue/count")
    public ResponseEntity<GenericResponse> getQueueCount() {
        logger.info("API call: Fetching queue count.");
        GenericResponse genericResponse = new GenericResponse();
        try {
            String count = conferenceTransferService.getQueueCount();
            genericResponse.setStatus(200);
            genericResponse.setMessage("Queue Count retrieved successfully.");
            genericResponse.setValue(count);

            logger.info("Returning {} queue count.", count);
            return ResponseEntity.ok(genericResponse);
        } catch (Exception e) {
            logger.error("Exception in getQueueOrAbandoned: {}", e.getMessage(), e);
            genericResponse.setStatus(400);
            genericResponse.setMessage("An error occurred while retrieving queue details.");
            genericResponse.setError(e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
    }

    @PostMapping("/queue/details")
    public ResponseEntity<GenericResponse> getQueueOrAbandoned(@RequestBody QueueDetailRequest request) {
        GenericResponse genericResponse = new GenericResponse();

        try {
            logger.info("API call: Fetching queue details with request: {}", request);

            String count = campaignService.getQueueDetailsCount(request);
            List<QueueEvent> queueDetail = campaignService.getQueueDetails(request);

            if (queueDetail == null || queueDetail.isEmpty()) {
                logger.warn("No records found for the provided request.");
                genericResponse.setStatus(204); // No Content
                genericResponse.setMessage("No queue details found for the provided parameters.");
                genericResponse.setValue(Collections.emptyList());
                return ResponseEntity.ok(genericResponse);
            }

            genericResponse.setStatus(200);
            genericResponse.setMessage("Successfully retrieved queue details.");
            genericResponse.setValue(queueDetail);
            genericResponse.setCount(count);

            logger.info("✅ Returning {} queue detail record(s).", queueDetail.size());
            return ResponseEntity.ok(genericResponse);

        } catch (Exception e) {
            logger.error("❌ Exception in getQueueOrAbandoned: {}", e.getMessage(), e);
            genericResponse.setStatus(400);
            genericResponse.setMessage("An error occurred while retrieving queue details.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }

    }
    @PostMapping("/downloadAbandonedReport")
    public ResponseEntity<InputStreamResource> downloadAbandonedReport(@RequestBody QueueDetailRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoked on download abandoned report {} ",reportRequest);
        return campaignService.downloadAbandonedReport(reportRequest);
    }

    @PostMapping("/downloadAbandonedReportPdf")
    public ResponseEntity<InputStreamResource> downloadAbandonedReportPdf(@RequestBody QueueDetailRequest reportRequest) throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoked on download abandoned report pdf {} ",reportRequest);
        return campaignService.downloadAbandonedReportPdf(reportRequest);
    }


}
