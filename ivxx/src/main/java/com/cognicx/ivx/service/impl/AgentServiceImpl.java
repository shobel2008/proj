package com.cognicx.ivx.service.impl;


import com.cognicx.ivx.Dto.AgentCallSummaryDto;
import com.cognicx.ivx.Dto.AgentDetailDTO;
import com.cognicx.ivx.Exception.ApplicationException;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.dao.AgentDao;
import com.cognicx.ivx.dao.UserManagementDao;
import com.cognicx.ivx.model.SkillSetDetail;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.response.Response;
import com.cognicx.ivx.service.AgentService;
import com.cognicx.ivx.service.RedisService;
import com.cognicx.ivx.service.UserManagementService;
import com.cognicx.ivx.util.CommonUtil;
import com.cognicx.ivx.websocket.MissedCallEvent;
import com.cognicx.ivx.websocket.MyEventListener;
import com.cognicx.ivx.websocket.NotificationEvent;
import com.cognicx.ivx.websocket.UserEventNotifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class AgentServiceImpl implements AgentService {
    //    private static final Logger logger = LogManager.getLogger(AgentServiceImpl.class);
    private static final Logger logger = LogManager.getLogger(AgentServiceImpl.class);

    @Autowired
    AgentDao agentDao;

    @Autowired
    MyEventListener myEventListener;


    @Autowired
    UserManagementDao userManagementDao;

    @Autowired
    RedisService redisService;

    @Autowired
    ConferenceTransferService conferenceTransferService;

    @Override
    public ResponseEntity<GenericResponse> createCallbackSchedule(CallBackScheduleRequest callBackScheduleRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isCreated = agentDao.createCallbackSchedule(callBackScheduleRequest);
            if (isCreated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Call Scheduled successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occurred while scheduling the call");
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::createCallbackSchedule: ", e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while creating the callback schedule");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    //                String supervisora = getSupervisor(agentRequest.getUserId());

    //                String Role = agentDao.getRole(agentRequest.getUserId());
//                if (Role.equalsIgnoreCase("Agent")) {
//                    List<String> SupervisorList = agentDao.getSupervisorList(agentRequest.getUserId());
//
//                    if (supervisor == null || supervisor.isEmpty()) {
//                        logger.info("Supervisor Socket Listener : " + supervisor);
//                    } else {
//                        AgentStateRequest request = new AgentStateRequest();
//                        request.setLoginId(agentRequest.getUserId());
//                        request.setPbxExt(agentRequest.getPbxExt());
//                        request.setType(agentRequest.getType());
//                        request.setQueueId(agentRequest.getQueueId());
//                        request.setChannel(agentRequest.getChannel());
//                        request.setAgentName(agentRequest.getAgentName());
//
//                        request.setSupervisorName(supervisor);
//                        StringBuilder stringBuilder = new StringBuilder();
//                        List<SkillSetDetail> skillSetDetails = getSkillsetList(agentRequest.getPbxExt());
//                        for (SkillSetDetail name : skillSetDetails) {
//                            if (stringBuilder.length() > 0) {
//                                stringBuilder.append(", ");
//                            }
//                            stringBuilder.append(name.getSkillSetName());
//                        }
//                        request.setSkillset(stringBuilder.toString());
//
//                        request.setSkillSetDetailList(getSkillsetList(agentRequest.getPbxExt()));
////                    request.setUserGroup(agentRequest.getReason());
//                        request.setAgentStatus(agentRequest.getCurrStatus());
//                        if (agentRequest.getType().equalsIgnoreCase("OutBound")) {
//                            AgentCampaignDetRequest campaignAgentState = getCampaignAgentState(agentRequest.getCampaignId());
//                            request.setCampaignAgentState(campaignAgentState);
//                        } else {
//                            request.setCampaignAgentState(new AgentCampaignDetRequest());
//                        }
////                    request.setCampaignAgentState();
//                        logger.info("Supervisor Socket Listener : " + supervisor + " Value : " + request.toString());
//                        myEventListener.sendSupervisor(supervisor, request);
//                    }
//                }
//    @Override
//    public ResponseEntity<GenericResponse> agentAsteriskCampaignbasedLogin(AgentRequest agentRequest) {
//        GenericResponse genericResponse = new GenericResponse();
//        String status = agentRequest.getAction();
//        try {
//
//            try {
//
//                String role = agentDao.getRole(agentRequest.getUserId());
//                if (role.equalsIgnoreCase("Agent")) {
//                    List<String> supervisorList = agentDao.getSupervisorList(agentRequest.getUserId());
//
//                    if (supervisorList == null || supervisorList.isEmpty()) {
//                        logger.debug("No supervisors found for Agent: " + agentRequest.getUserId());
//                    } else {
//                        // Log the supervisor list
//                        logger.debug("Supervisor List for Agent " + agentRequest.getUserId() + ": " + supervisorList);
//
//                        for (String supervisor : supervisorList) {
//                            AgentStateRequest request = new AgentStateRequest();
//                            request.setLoginId(agentRequest.getUserId());
//                            request.setPbxExt(agentRequest.getPbxExt());
//                            request.setType(agentRequest.getType());
//                            request.setQueueId(agentRequest.getQueueId());
//                            request.setChannel(agentRequest.getChannel());
//                            request.setAgentName(agentRequest.getAgentName());
//                            request.setSupervisorName(supervisor);
//
//                            StringBuilder stringBuilder = new StringBuilder();
//                            List<SkillSetDetail> skillSetDetails = getSkillsetList(agentRequest.getPbxExt());
//                            for (SkillSetDetail name : skillSetDetails) {
//                                if (stringBuilder.length() > 0) {
//                                    stringBuilder.append(", ");
//                                }
//                                stringBuilder.append(name.getSkillSetName());
//                            }
//                            request.setSkillset(stringBuilder.toString());
//
//                            request.setSkillSetDetailList(skillSetDetails);
//                            request.setAgentStatus(agentRequest.getCurrStatus());
//                            String campaignId = agentRequest.getCampaignId();
//                            logger.info("Campaign Id ; "+campaignId);
//
//                            if (agentRequest.getType().equalsIgnoreCase("OutBound") && campaignId!=null && !campaignId.isEmpty()) {
//                                try {
//                                    AgentCampaignDetRequest campaignAgentState = getCampaignAgentState(agentRequest.getCampaignId());
//                                    request.setCampaignAgentState(campaignAgentState);
//                                }catch (Exception e){
//                                    logger.error("Error on getCampaignAgentState "+e.getMessage());
//                                }
//                            } else {
//                                request.setCampaignAgentState(new AgentCampaignDetRequest());
//                            }
//                            request.setCurrTimeStamp(LocalDateTime.now().toString());
//
//                            logger.debug("Supervisor Socket Listener: " + supervisor + " Value: " + request.toString());
//                            myEventListener.sendSupervisor(supervisor, request);
//                        }
//                    }
//                }
//
//            } catch (Exception e) {
//                logger.error("Error in AgentServiceImpl::agent Asterisk for send to WEB SOCKET Listener ", e);
//            }
//            String agentStatus = agentDao.agentAsteriskCampaignbasedLogin(agentRequest);
//            logger.info("Agent Campaign Based login : " + status);
//            //already login
//            if (agentStatus.equalsIgnoreCase("Success")) {
//                genericResponse.setStatus(200);
//                genericResponse.setValue("Success");
//                genericResponse.setMessage("Agent " + status + " Successfully");
//            } else if (agentStatus.equalsIgnoreCase("alreadyLogin")) {
//                genericResponse.setStatus(200);
//                genericResponse.setValue("Success");
//                genericResponse.setMessage("Agent already login state in asterisk");
//            } else if (agentStatus.equalsIgnoreCase("alreadyLogout")) {
//                genericResponse.setStatus(200);
//                genericResponse.setValue("Success");
//                genericResponse.setMessage("Agent already logout state in asterisk");
//            } else {
//                genericResponse.setStatus(400);
//                genericResponse.setValue("Failure");
//                genericResponse.setMessage("Error occurred while " + status + " the agent from Asterisk");
//            }
//        } catch (Exception e) {
//            logger.error("Error in AgentServiceImpl::agent Asterisk: ", e);
//            genericResponse.setStatus(400);
//            genericResponse.setValue("Failure");
//            genericResponse.setMessage("Error occurred while " + status + " the agent from Asterisk");
//        }
//        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
//    }
//
//    public AgentCampaignDetRequest getCampaignAgentState(String campaignId) {
//        AgentCampaignDetRequest agentCampaignDetRequest = new AgentCampaignDetRequest();
//        try {
//            Object[] obj = (Object[]) userManagementDao.getCampaignAgentState(campaignId);
//            if (obj != null && obj.length >= 4) {
//                agentCampaignDetRequest.setCampaignId(String.valueOf(obj[0]));
//                agentCampaignDetRequest.setCampaignName(String.valueOf(obj[1]));
//                String queueId = String.valueOf(obj[2]);
//                agentCampaignDetRequest.setVdnQueueId(queueId);
//                agentCampaignDetRequest.setDisId(CommonUtil.nullRemove(String.valueOf(obj[3])));
//                QueueDetails queueDetails = agentDao.getQueueNameDet(queueId);
//
//                String queueName = queueDetails.getSkillName();
//                if (queueName == null || queueName.equalsIgnoreCase("null") || queueName.isEmpty()) {
//                    agentCampaignDetRequest.setQueueName("Basic Queue");
//                } else {
//                    agentCampaignDetRequest.setQueueName(CommonUtil.nullRemove(queueDetails.getSkillName()));
//                }
//
//                String acwSec = String.valueOf(queueDetails.getForceACWSec());
//                if (acwSec == null || acwSec.equalsIgnoreCase("null") || acwSec.isEmpty()) {
//                    agentCampaignDetRequest.setACWSec("0");
//                } else {
//                    agentCampaignDetRequest.setACWSec(acwSec);
//                }
//                if (queueDetails.getNoAnswer() == null || queueDetails.getNoAnswer().isEmpty()) {
//                    agentCampaignDetRequest.setNoAnswer("RTQ-NONE");
//                } else {
//                    agentCampaignDetRequest.setNoAnswer(queueDetails.getNoAnswer());
//                }
//
//                String forceAnswerSec = String.valueOf(queueDetails.getForceAnswerSec());
//                if (forceAnswerSec == null || forceAnswerSec.equalsIgnoreCase("null") || forceAnswerSec.isEmpty()) {
//                    agentCampaignDetRequest.setForceAnswerSec("0");
//
//                } else {
//                    agentCampaignDetRequest.setForceAnswerSec(forceAnswerSec);
//                }
//            } else {
//                return new AgentCampaignDetRequest();
//            }
//        } catch (Exception e) {
//            logger.error("Error occurred in getCampaignAgentState: " + e.getMessage(), e);
//        }
//        return agentCampaignDetRequest;
//    }

    @Override
    public ResponseEntity<GenericResponse> agentAsteriskCampaignbasedLogin(AgentRequest agentRequest) {
        GenericResponse genericResponse = new GenericResponse();
        String status = agentRequest.getAction();
        AgentStateRequest request = null; // Declare once to reuse

        try {
            String role = agentDao.getRole(agentRequest.getUserId());
            if ("Agent".equalsIgnoreCase(role)) {
                List<String> supervisorList = agentDao.getSupervisorList(agentRequest.getUserId());

                if (supervisorList != null && !supervisorList.isEmpty()) {
                    logger.debug("Supervisor List for Agent {}: {}", agentRequest.getUserId(), supervisorList);

                    // Initialize AgentStateRequest object once
                    request = new AgentStateRequest();
                    request.setLoginId(agentRequest.getUserId());
                    request.setPbxExt(agentRequest.getPbxExt());
                    request.setType(agentRequest.getType());
                    request.setQueueId(agentRequest.getQueueId());
                    request.setChannel(agentRequest.getChannel());
                    request.setAgentName(agentRequest.getAgentName());
                    request.setAgentStatus(agentRequest.getCurrStatus());
                    request.setCurrTimeStamp(LocalDateTime.now().toString());
                    agentRequest.setTenantId(TenantContext.getTenantId());
                    // Get the skillset list only once
                    StringBuilder stringBuilder = new StringBuilder();
                    List<SkillSetDetail> skillSetDetails = getSkillsetList(agentRequest.getPbxExt());
                    for (SkillSetDetail name : skillSetDetails) {
                        if (stringBuilder.length() > 0) {
                            stringBuilder.append(", ");
                        }
                        stringBuilder.append(name.getSkillSetName());
                    }
                    request.setSkillset(stringBuilder.toString());
                    request.setSkillSetDetailList(skillSetDetails.stream()
                            .filter(distinctByKey(SkillSetDetail::getSkillSetName))
                            .collect(Collectors.toList()));

                    String campaignId = agentRequest.getCampaignId();
                    logger.info("Campaign Id: {}", campaignId);

                    // If outbound and campaignId is valid, fetch campaign agent state
                    if ("OutBound".equalsIgnoreCase(agentRequest.getType()) && campaignId != null && !campaignId.isEmpty()) {
                        try {
                            AgentCampaignDetRequest campaignAgentState = getCampaignAgentState(campaignId);
                            request.setCampaignAgentState(campaignAgentState);
                        } catch (Exception e) {
                            logger.error("Error in getCampaignAgentState: {}", e.getMessage());
                        }
                    } else {
                        request.setCampaignAgentState(new AgentCampaignDetRequest()); // default empty state
                    }

                    // Send to all supervisors
                    for (String supervisor : supervisorList) {
                        request.setSupervisorName(supervisor);
                        logger.debug("Supervisor Socket Listener: {} Value: {}", supervisor, request.toString());
                        myEventListener.sendSupervisor(supervisor, request);
                    }
                } else {
                    logger.debug("No supervisors found for Agent: {}", agentRequest.getUserId());
                }
            }

            String agentStatus = agentDao.agentAsteriskCampaignbasedLogin(agentRequest);
            logger.info("Agent Campaign Based login: {}", status);

            switch (agentStatus) {
                case "Success":
                    genericResponse.setStatus(200);
                    genericResponse.setValue("Success");
                    genericResponse.setMessage("Agent " + status + " Successfully");
                    break;
                case "alreadyLogin":
                    genericResponse.setStatus(200);
                    genericResponse.setValue("Success");
                    genericResponse.setMessage("Agent already login state in Asterisk");
                    break;
                case "alreadyLogout":
                    genericResponse.setStatus(200);
                    genericResponse.setValue("Success");
                    genericResponse.setMessage("Agent already logout state in Asterisk");
                    break;
                case "Failed":
                    genericResponse.setStatus(400);
                    genericResponse.setValue("Failure");
                    genericResponse.setMessage("Error occurred while " + status + " the agent on redis updated");
                    break;
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::agent Asterisk: ", e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while " + status + " the agent from Asterisk");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    public <T> java.util.function.Predicate<T> distinctByKey(java.util.function.Function<? super T, ?> keyExtractor) {
        Set<Object> seen = new HashSet<>();
        return t -> seen.add(keyExtractor.apply(t));
    }

    public AgentCampaignDetRequest getCampaignAgentState(String campaignId) {
        AgentCampaignDetRequest agentCampaignDetRequest = new AgentCampaignDetRequest();
        try {
            Object[] obj = (Object[]) userManagementDao.getCampaignAgentState(campaignId);
            if (obj != null && obj.length >= 4) {
                agentCampaignDetRequest.setCampaignId(String.valueOf(obj[0]));
                agentCampaignDetRequest.setCampaignName(String.valueOf(obj[1]));
                agentCampaignDetRequest.setTenantId(TenantContext.getTenantId());

                String queueId = String.valueOf(obj[0]);
                agentCampaignDetRequest.setVdnQueueId(queueId);
                agentCampaignDetRequest.setDisId(CommonUtil.nullRemove(String.valueOf(obj[3])));

                QueueDetails queueDetails = agentDao.getQueueNameDet(queueId);
                String queueName = queueDetails.getSkillName();
                agentCampaignDetRequest.setQueueName((queueName == null || queueName.isEmpty()) ? "Basic Queue" : CommonUtil.nullRemove(queueName));

                agentCampaignDetRequest.setACWSec(getValueOrDefault(queueDetails.getForceACWSec(), "0"));
                agentCampaignDetRequest.setNoAnswer(getValueOrDefault(queueDetails.getNoAnswer(), "RTQ-NONE"));
                agentCampaignDetRequest.setForceAnswerSec(getValueOrDefault(queueDetails.getForceAnswerSec(), "0"));
            } else {
                return new AgentCampaignDetRequest();
            }
        } catch (Exception e) {
            logger.error("Error occurred in getCampaignAgentState: {}", e.getMessage(), e);
        }
        return agentCampaignDetRequest;
    }

    private String getValueOrDefault(String value, String defaultValue) {
        return (value == null || value.isEmpty() || "null".equalsIgnoreCase(value)) ? defaultValue : value;
    }


    @Override
    public ResponseEntity<GenericResponse> holdMusicAdd(MusicAddRequest musicAddRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isCreated = agentDao.holdMusicAdd(musicAddRequest);
            if (isCreated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Hold Music Added Successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occurred while adding hold Music ");
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::adding hold Music: ", e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while adding hold Music");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

//    @Override
//    public AgentStatusUpdateRequest updateAgentStatus(AgentStatusUpdateRequest agentStatusUpdateRequest) throws Exception {
//        try {
//
//            if (agentStatusUpdateRequest.getAgentId() != null) {
//                agentDao.updateAgentStatus(agentStatusUpdateRequest);
//            }
//        } catch (ApplicationException e) {
//            throw new ApplicationException(ApplicationConstant.FAILED_TO_UPDATE, Response.Status.ERROR);
//        }
//        return agentStatusUpdateRequest;
//    }

    @Override
    public ResponseEntity<GenericResponse> getCampaignDetail(String userGroup, String userType) {
        GenericResponse genericResponse = new GenericResponse();
        List<AgentCampaignDetRequest> campaignDetList = null;
        try {
            campaignDetList = getCampaignDetListForAgent(userGroup, userType);
            genericResponse.setStatus(200);
            genericResponse.setValue(campaignDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getCampaignDetailForAgent " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getDialplanList() {
        GenericResponse genericResponse = new GenericResponse();
        List<String> dialplanList = null;
        try {
            dialplanList = agentDao.getDialplanList();
            genericResponse.setStatus(200);
            genericResponse.setValue(dialplanList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getDialplanList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    public List<String> filterCampaigns(List<String> campaignList, String dynamicCampaignString) {
        if (campaignList == null || campaignList.isEmpty() || dynamicCampaignString == null) {
            return Collections.emptyList();
        }

        // Step 1: Split the dynamic string by "|"
        String[] rawParts = dynamicCampaignString.split("\\|");

        // Step 2: Extract clean campaign names (strip suffix like "- AB" if any)
        Set<String> allowedCampaigns = Arrays.stream(rawParts)
                .map(part -> part.contains("-") ? part.substring(0, part.indexOf("-")).trim() : part.trim())
                .collect(Collectors.toSet());

        // Step 3: Filter campaignList
        List<String> filtered = campaignList.stream()
                .filter(allowedCampaigns::contains)
                .collect(Collectors.toList());

        return filtered;
    }

    @Override
    public ResponseEntity<GenericResponse> getCampaignbyDialplan(String dialplan) {
        GenericResponse genericResponse = new GenericResponse();
        List<String> getCampaignbyDialplan = null;
        try {
            getCampaignbyDialplan = agentDao.getCampaignbyDialplan(dialplan);
            genericResponse.setStatus(200);
            genericResponse.setValue(getCampaignbyDialplan);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getCampaignbyDialplan " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> agentAsteriskMultiLogin(AgentRequest agentRequest) {
        GenericResponse genericResponse = new GenericResponse();
        String status = agentRequest.getAction();
        try {
//            agentStatusForWebSocket(agentRequest.getUserId(), null,null);
//            boolean isCreated =
        	

            try {


                String role = agentDao.getRole(agentRequest.getUserId());
                if (role.equalsIgnoreCase("Agent")) {
                    List<String> supervisorList = agentDao.getSupervisorList(agentRequest.getUserId());

                    if (supervisorList == null || supervisorList.isEmpty()) {
                        logger.debug("No supervisors found for Agent: " + agentRequest.getUserId());
                    } else {
                        logger.debug("Supervisor List for Agent " + agentRequest.getUserId() + ": " + supervisorList);


                        AgentStateRequest request = new AgentStateRequest();
                        request.setLoginId(agentRequest.getUserId());
                        request.setPbxExt(agentRequest.getPbxExt());
                        request.setType(agentRequest.getType());
                        request.setQueueId(agentRequest.getQueueId());
                        request.setChannel(agentRequest.getChannel());
                        request.setAgentName(agentRequest.getAgentName());
                        
//                    request.setSkillset(agentRequest.getSkillSet());

                        StringBuilder stringBuilder = new StringBuilder();
                        List<SkillSetDetail> skillSetDetails = getSkillsetList(agentRequest.getPbxExt());
                        for (SkillSetDetail name : skillSetDetails) {
                            if (stringBuilder.length() > 0) {
                                stringBuilder.append(", ");
                            }
                            stringBuilder.append(name.getSkillSetName());
                        }
                        request.setSkillset(stringBuilder.toString());
//                        request.setSkillSetDetailList(getSkillsetList(agentRequest.getPbxExt()));
                        request.setSkillSetDetailList(skillSetDetails.stream()
                                .filter(distinctByKey(SkillSetDetail::getSkillSetName))
                                .collect(Collectors.toList()));
//                    request.setUserGroup(agentRequest.getReason());
                        request.setQueueId(agentRequest.getQueueId());
                        request.setAgentStatus(agentRequest.getAction());
                        String campaignId = agentRequest.getCampaignId();
                        logger.info("Campaign Id ; " + campaignId);
                        if (agentRequest.getType().equalsIgnoreCase("OutBound") && campaignId != null && !campaignId.isEmpty()) {
                            try {
                                AgentCampaignDetRequest campaignAgentState = getCampaignAgentState(agentRequest.getCampaignId());
                                request.setCampaignAgentState(campaignAgentState);
                            } catch (Exception e) {
                                logger.error("Error on getCampaignAgentState " + e.getMessage());
                            }
                        } else {
                            request.setCampaignAgentState(new AgentCampaignDetRequest());
                        }
                        request.setCurrTimeStamp(LocalDateTime.now().toString());
//                    request.setCampaignAgentState();
                        for (String supervisor : supervisorList) {
                            if (supervisor == null || supervisor.isEmpty()) {
                                continue;
                            }
                            request.setSupervisorName(supervisor);
                            logger.debug("Supervisor Socket Listener : " + supervisor + " Value : " + request.toString());

                            myEventListener.sendSupervisor(supervisor, request);
                        }
                    }
                }
            } catch (Exception e) {
                logger.error("Error in AgentServiceImpl::agent Asterisk for send to WEB SOCKET Listener ", e);
            }
            agentRequest.setTenantId(TenantContext.getTenantId());
            String agentStatus = agentDao.agentAsteriskMultiLogin(agentRequest); //already login
            logger.debug("Agent Status from Asterisk : " + agentStatus);
            if (agentStatus.contains("Success")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Agent " + status + " Successfully");
            } else if (agentStatus.contains("alreadyLogin")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Agent already login state in ACD");
            } else if (agentStatus.contains("alreadyLogout")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("Agent already logout state in ACD");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occurred while " + status + " the agent on ACD");
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::agent ACD: ", e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while " + status + " the agent on ACD");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }


    public List<AgentCampaignDetRequest> getCampaignDetListForAgent(String userGroup, String userType) {
        List<AgentCampaignDetRequest> campaignDetListForAgent = new ArrayList<>();
        List<Object[]> campaignDetObjList = agentDao.getCampaignDetforAgent(userGroup, userType);

        logger.debug("Campaign Det : " + campaignDetObjList);

        if (campaignDetObjList != null && !campaignDetObjList.isEmpty()) {
            for (Object[] obj : campaignDetObjList) {
                AgentCampaignDetRequest agentCampaignDetRequest = new AgentCampaignDetRequest();
                agentCampaignDetRequest.setCampaignId(String.valueOf(obj[0]));
                agentCampaignDetRequest.setCampaignName(String.valueOf(obj[1]));
                String queueId = String.valueOf(obj[0]);
                agentCampaignDetRequest.setVdnQueueId(queueId);
//                agentCampaignDetRequest.setACWSec(Integer.parseInt(String.valueOf(obj[3])));
//                agentCampaignDetRequest.setAutoAnswer(CommonUtil.nullRemove(String.valueOf(obj[4])));
//                agentCampaignDetRequest.setAutoAnswerSec(CommonUtil.nullRemove(String.valueOf(obj[5])));
                agentCampaignDetRequest.setDisId(CommonUtil.nullRemove(String.valueOf(obj[3])));
                agentCampaignDetRequest.setTenantId(TenantContext.getTenantId());

                QueueDetails queueDetails = agentDao.getQueueNameDet(queueId);
                String queueName = queueDetails.getSkillName();
                if (queueName == null || queueName.equalsIgnoreCase("null") || queueName.isEmpty()) {
                    agentCampaignDetRequest.setQueueName("Basic Queue");
                } else {
                    agentCampaignDetRequest.setQueueName(CommonUtil.nullRemove(queueDetails.getSkillName()));
                }

                String acwSec = String.valueOf(queueDetails.getForceACWSec());
                if (acwSec == null || acwSec.equalsIgnoreCase("null") || acwSec.isEmpty()) {
                    agentCampaignDetRequest.setACWSec("20");

                } else {
                    agentCampaignDetRequest.setACWSec(acwSec);
                }
                if (queueDetails.getNoAnswer() == null || queueDetails.getNoAnswer().isEmpty()) {
                    agentCampaignDetRequest.setNoAnswer("RTQ-NONE");
                } else {
                    agentCampaignDetRequest.setNoAnswer(queueDetails.getNoAnswer());
                }

                String forceAnswerSec = String.valueOf(queueDetails.getForceAnswerSec());
                if (forceAnswerSec == null || forceAnswerSec.equalsIgnoreCase("null") || forceAnswerSec.isEmpty()) {
                    agentCampaignDetRequest.setForceAnswerSec("NO");

                } else {
                    agentCampaignDetRequest.setForceAnswerSec(forceAnswerSec);
                }


                campaignDetListForAgent.add(agentCampaignDetRequest);
            }
        }
        return campaignDetListForAgent;
    }


    @Override
    public String updateAgentStatus(AgentRequest agentRequest) throws Exception {

        String status = null;
        try {

            // Removed commented-out code for clarity and performance.
//            if (agentRequest.getCurrStatus().equalsIgnoreCase("Not Connected") || agentRequest.getCurrStatus().contains("Connect")){
//                userNotificationListener(agentRequest.getUserId(), "Please check your network connection or try to login again, because the Webrtc phone is not connected.");
//            }

            // Only proceed if the agent's name is present
            if (agentRequest.getAgentName() != null) {
                try {
                    String role = agentDao.getRole(agentRequest.getUserId());
                    if ("Agent".equalsIgnoreCase(role)) {
                        List<String> supervisorList = agentDao.getSupervisorList(agentRequest.getUserId());
                        if (supervisorList == null || supervisorList.isEmpty()) {
                            logger.debug("No supervisors found for Agent: " + agentRequest.getUserId());
                        } else {
                            logger.debug("Supervisor List for Agent " + agentRequest.getUserId() + ": " + supervisorList);


                            // Build the skill set list only once


                            List<SkillSetDetail> skillSetDetails = getSkillsetList(agentRequest.getPbxExt());
                            StringBuilder skillSetNames = new StringBuilder();
                            for (SkillSetDetail skillSet : skillSetDetails) {
                                if (skillSetNames.length() > 0) {
                                    skillSetNames.append(", ");
                                }
                                skillSetNames.append(skillSet.getSkillSetName());
                            }


                            AgentStateRequest request = new AgentStateRequest();
                            request.setTenantId(TenantContext.getTenantId());

                            request.setLoginId(agentRequest.getUserId());
                            request.setPbxExt(agentRequest.getPbxExt());
                            request.setType(agentRequest.getType());
                            request.setQueueId("N/A");
                            request.setChannel(agentRequest.getChannel());
                            request.setAgentName(agentRequest.getAgentName());
                            request.setSkillset(skillSetNames.toString());
                            request.setPrevReason(CommonUtil.nullRemove(agentRequest.getPrevReason()));
//                            request.setSkillSetDetailList(skillSetDetails);
                            request.setSkillSetDetailList(skillSetDetails.stream()
                                    .filter(distinctByKey(SkillSetDetail::getSkillSetName))
                                    .collect(Collectors.toList()));
                            if (agentRequest.getCurrStatus().equalsIgnoreCase("Break")) {
                                if (agentRequest.getReason().isEmpty() || agentRequest.getReason() == null) {
                                    request.setAgentStatus(agentRequest.getCurrStatus());
                                } else {
                                    request.setAgentStatus(agentRequest.getReason());
                                }
                            }
                            request.setAgentStatus(agentRequest.getCurrStatus());
                            request.setCurrTimeStamp(LocalDateTime.now().toString());
                            request.setQueueId("N/A");
                            
                            // Send the state information to each supervisor
                            // If needed to be updated per iteration

                            // If outbound campaign details are needed
                            if ("OutBound".equalsIgnoreCase(agentRequest.getType()) && agentRequest.getCampaignId() != null && !agentRequest.getCampaignId().isEmpty()) {
                                try {
                                    AgentCampaignDetRequest campaignAgentState = getCampaignAgentState(agentRequest.getCampaignId());
                                    request.setCampaignAgentState(campaignAgentState);
                                } catch (Exception e) {
                                    logger.error("Error on getCampaignAgentState: " + e.getMessage());
                                    request.setCampaignAgentState(new AgentCampaignDetRequest());  // Set empty campaign state on error
                                }
                            } else {
                                request.setCampaignAgentState(new AgentCampaignDetRequest());     // Ensure it's empty if not outbound
                            }

//                            if (request.getAgentStatus().equalsIgnoreCase("logout") ||
//                                    request.getAgentStatus().equalsIgnoreCase("acw")
//                                    || request.getAgentStatus().equalsIgnoreCase("busy") || request.getType().equalsIgnoreCase("inbound")) {
                            logger.info("Agent Status : " + request.getAgentStatus());
//                            } else {
//                                AgentQueueRequest queueStatus = new AgentQueueRequest();
//                                queueStatus.setQueue(request.getQueueId());
//                                queueStatus.setAgentName(request.getAgentName());
//                                queueStatus.setAgentExtension(request.getPbxExt());
//                                AgentQueueStatus agentQueueStatus = agentDao.agentQueueStatus(queueStatus);
//
//                                if (agentQueueStatus != null) {
//                                    String agentAsteriskStatus = agentQueueStatus.getStatus();
//
//                                    if (agentAsteriskStatus != null && agentAsteriskStatus.contains("UNAVAILABLE")) {
//                                        request.setAgentStatus("Not Connected");
//                                        userNotificationListener(agentRequest.getUserId(),
//                                                "Hi, Mr/Ms " + agentRequest.getUserId() + " please check your connection, WTC Phone is disconnecting..");
//                                    }
//                                } else {
//                                    logger.error("Not found , Asterisk status for the agent : " + request.getPbxExt());
//                                }
//                            }
                            for (String supervisor : supervisorList) {
                                if (supervisor == null || supervisor.isEmpty()) {
                                    continue;
                                }
                                request.setSupervisorName(supervisor);

                                logger.debug("Supervisor Socket Listener : " + supervisor + " Value : " + request.toString());
                                myEventListener.sendSupervisor(supervisor, request);
//                                if (agentRequest.getCurrStatus().equalsIgnoreCase("Not Connected") || agentRequest.getCurrStatus().contains("Connect")) {
//                                    userNotificationListener(supervisor, "For " + agentRequest.getUserId() + " the Webrtc phone is not connected. Please Check");
//                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    logger.error("Error in AgentServiceImpl::agent Asterisk for send to WEB SOCKET Listener ", e);
                }

                // Update agent status in the database
                // Update Redis

                status = agentDao.updateAgentStatus(agentRequest);
            }
        } catch (ApplicationException e) {
            throw new ApplicationException(ApplicationConstant.FAILED_TO_UPDATE, Response.Status.ERROR);
        }
        return status;
    }

    private String updateOnRedis(AgentRequest agentRequest) {
        UserManagementDetRequest request = null;
        return redisService.updateAgent(request);
    }

//    @Override
//    public String updateAgentStatus(AgentRequest agentRequest) throws Exception {
//        String status = null;
//        try {
//            String action = agentRequest.getAction();
//
////            String currStatus = request.getCurrStatus();
////            if (action.equalsIgnoreCase("pause") && currStatus.equalsIgnoreCase("Not Ready")) {
////                agentStatusForWebSocket(request.getUserId(), "Not Ready", null);
////            } else if (action.equalsIgnoreCase("pause") && currStatus.equalsIgnoreCase("Busy")) {
////                agentStatusForWebSocket(request.getUserId(), "On Call", null);
////            } else if (action.equalsIgnoreCase("pause") && currStatus.equalsIgnoreCase("ACW")) {
////                agentStatusForWebSocket(request.getUserId(), "ACW", null);
////            } else if (action.equalsIgnoreCase("unpause") && currStatus.equalsIgnoreCase("Ready")) {
////                agentStatusForWebSocket(request.getUserId(), "Ready", null);
////            } else if (action.equalsIgnoreCase("pause") && currStatus.equalsIgnoreCase("Break")) {
////                agentStatusForWebSocket(request.getUserId(), "Break", null);
////            } else {
////                agentStatusForWebSocket(request.getUserId(), currStatus, null);
////            }
//            try {
//                String supervisora = getSupervisor(agentRequest.getUserId());
//                String role = agentDao.getRole(agentRequest.getUserId());
//                if (role.equalsIgnoreCase("Agent")) {
//                    List<String> supervisorList = agentDao.getSupervisorList(agentRequest.getUserId());
//
//                    if (supervisorList == null || supervisorList.isEmpty()) {
//                        logger.debug("No supervisors found for Agent: " + agentRequest.getUserId());
//                    } else {
//                        logger.debug("Supervisor List for Agent " + agentRequest.getUserId() + ": " + supervisorList);
//
//                        for (String supervisor : supervisorList) {
//                            AgentStateRequest request = new AgentStateRequest();
//                            request.setLoginId(agentRequest.getUserId());
//                            request.setPbxExt(agentRequest.getPbxExt());
//                            request.setType(agentRequest.getType());
//                            request.setQueueId(agentRequest.getQueueId());
//                            request.setChannel(agentRequest.getChannel());
//                            request.setAgentName(agentRequest.getAgentName());
//                            StringBuilder stringBuilder = new StringBuilder();
//                            List<SkillSetDetail> skillSetDetails = getSkillsetList(agentRequest.getPbxExt());
//                            for (SkillSetDetail name : skillSetDetails) {
//                                if (stringBuilder.length() > 0) {
//                                    stringBuilder.append(", ");
//                                }
//                                stringBuilder.append(name.getSkillSetName());
//                            }
//                            request.setSkillset(stringBuilder.toString());
//
//                            request.setSupervisorName(supervisor);
//                            request.setQueueId(request.getQueueId());
//                            request.setSkillSetDetailList(getSkillsetList(agentRequest.getPbxExt()));
////                    request.setUserGroup(agentRequest.getReason());
//                            request.setAgentStatus(agentRequest.getCurrStatus());
//                            String campaignId = agentRequest.getCampaignId();
//                            logger.info("Campaign Id ; "+campaignId);
//                            if (agentRequest.getType().equalsIgnoreCase("OutBound") && campaignId!=null && !campaignId.isEmpty()) {
//                                try {
//                                    AgentCampaignDetRequest campaignAgentState = getCampaignAgentState(agentRequest.getCampaignId());
//                                    request.setCampaignAgentState(campaignAgentState);
//                                }catch (Exception e){
//                                    logger.error("Error on getCampaignAgentState "+e.getMessage());
//                                }
//                            } else {
//                                request.setCampaignAgentState(new AgentCampaignDetRequest());
//                            }
//                            request.setCurrTimeStamp(LocalDateTime.now().toString());
////                    request.setCampaignAgentState();
//                            logger.debug("Supervisor Socket Listener : " + supervisor + " Value : " + request.toString());
//                            myEventListener.sendSupervisor(supervisor, request);
//                        }
//                    }
//                }
//            } catch (Exception e) {
//                logger.error("Error in AgentServiceImpl::agent Asterisk for send to WEB SOCKET Listener ", e);
//            }
//            if (agentRequest.getAgentName() != null) {
//                status = agentDao.updateAgentStatus(agentRequest);
//            }
//        } catch (ApplicationException e) {
//            throw new ApplicationException(ApplicationConstant.FAILED_TO_UPDATE, Response.Status.ERROR);
//        }
//        return status;
//    }

    @Override
    public List<AgentStatusRequest> getAgentStatusList() {
        try {
            return agentDao.getAgentStatusList();
        } catch (ApplicationException e) {
            throw new ApplicationException(ApplicationConstant.FAILED_TO_LIST_USER_STATUS, Response.Status.BAD_REQUEST);
        }
    }

    @Override
    public List<NotReadyRequest> getNotReadyStatusList() {
        try {
            return agentDao.getNotReadyStatusList();

        } catch (ApplicationException e) {
            throw new ApplicationException(ApplicationConstant.FAILED_TO_LIST_USER_STATUS, Response.Status.BAD_REQUEST);
        }
    }

    @Override
    public AgentInteractionRequest saveAgentInteraction(AgentInteractionRequest agentInteraction) throws Exception {
        try {

            String loginId = agentInteraction.getAgentId();
            logger.info("Agent Login : " + loginId);
            if (agentInteraction.getCallStatus().equalsIgnoreCase("Missed Call")) {
                userMissedCallListener(loginId, agentInteraction);
            }
            return agentDao.saveAgentInteraction(agentInteraction);
        } catch (ApplicationException e) {
            throw new ApplicationException(ApplicationConstant.FAILED_TO_SAVE_AGENT_INTERACTION_PLEASE_CONTACT_YOUR_SYSTEM_ADMIN, Response.Status.INTERNAL_SERVER_ERROR);
        } catch (Exception ex) {
            logger.error("Error in Save agent interaction:" + ex.getMessage());
            throw new Exception(ex.getMessage());
        }
    }

    private void userMissedCallListener(String loginId, AgentInteractionRequest agentInteraction) {
        MissedCallEvent missedCallEvent = new MissedCallEvent();
        missedCallEvent.setUuid(UUID.randomUUID().toString());
        missedCallEvent.setActionId(agentInteraction.getActionId());
        missedCallEvent.setUserId(agentInteraction.getAgentId());
        if (agentInteraction.getAniNumber().isEmpty() || agentInteraction.getAniNumber().equalsIgnoreCase("null")) {
            missedCallEvent.setCustomerNumber(agentInteraction.getDins());
        }
        missedCallEvent.setCustomerNumber(agentInteraction.getAniNumber());
        missedCallEvent.setType(agentInteraction.getDirection());
        String message = "Hi " + loginId + " ,you have a missed call.";
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String formattedNow = LocalDateTime.now().format(formatter);
        missedCallEvent.setTime(formattedNow);
        missedCallEvent.setMessage(message);
        missedCallEvent.setTenantId(agentInteraction.getTenantId());
        agentDao.missedCallStore(missedCallEvent);
        myEventListener.sendMissedCallEvent(loginId, missedCallEvent);
    }

    @Override
    public List<AgentInteractionRequest> getAgentInteractionList(String agentId, PageRequest request) {
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
        try {
        	if (agentId != null && !agentId.trim().isEmpty()) {
//                agentStatusForWebSocket(agentId, null, null);
                String tenantId = TenantContext.getTenantId();

                agentInteractionRequestList = agentDao.getAgentInteractionList(agentId,tenantId, request);
            }
        } catch (Exception e) {
            logger.info("Exception while fetching agent interaction data" + e);
            throw new ApplicationException(e.getMessage(), Response.Status.ERROR);
        }
        return agentInteractionRequestList;
    }

    @Override
    public List<AgentInteractionRequest> getAgentInteractionListforall(String agentId, PageRequest request) {
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
        try {
        	if (agentId != null && !agentId.trim().isEmpty()){
//                agentStatusForWebSocket(agentId, null, null);
                String tenantId = TenantContext.getTenantId();

                agentInteractionRequestList = agentDao.getAgentInteractionListForAll(agentId,tenantId, request);
            }
        } catch (Exception e) {
            logger.info("Exception while fetching agent interaction data" + e);
            throw new ApplicationException(e.getMessage(), Response.Status.ERROR);
        }
        return agentInteractionRequestList;
    }

    @Override
    public String updateDispositonInagentInteraction(AgentDisposition agentDisposition) {
//        return agentDao.updateDispositonInagentInteraction(agentDisposition);

        return agentDao.updateDispositonInagentInteractionSP(agentDisposition);
    }

    @Override
    public AgentActivityRequest saveAgentActToInteraction(AgentActivityRequest activityDetails) {
        return agentDao.saveAgentActToInteraction(activityDetails);
    }

    UserManagementService userManagementService;

    @Override
    public ResponseEntity<GenericResponse> getDispositionListforAgent(String pbxExt) {
        GenericResponse genericResponse = new GenericResponse();
        logger.error("PBX EXT : " + pbxExt);
        List<String> dispositionListforAgent = null;
        try {
            List<SkillSetDetail> skillSetDetails = getSkillsetList(pbxExt);
            if (skillSetDetails.isEmpty()) {
                genericResponse.setStatus(200);
                genericResponse.setValue(skillSetDetails);
                genericResponse.setMessage("No skill set details found for PBX extension: " + pbxExt);
                return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
            }
            List<String> list = getDispositionlist(skillSetDetails);
            logger.error("List: " + list);
            if (list.isEmpty()) {
                genericResponse.setStatus(200);
                genericResponse.setValue(list);
                genericResponse.setMessage("No dispositions found for skill sets");
                return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
            }
            dispositionListforAgent = getDispositionListofReason(list);

            logger.error("Disposition: " + dispositionListforAgent);
            genericResponse.setStatus(200);
            genericResponse.setValue(dispositionListforAgent);
            genericResponse.setMessage("Success");

        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getDispositionListforAgent", e);
            genericResponse.setStatus(500);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("error while getting getDispositionListforAgent : " + e.getMessage());
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    public List<String> getDispositionlist(List<SkillSetDetail> skillSetDetails) {
        return skillSetDetails.stream()
                .map(skillset -> agentDao.getDisposition(skillset.getSkillSetName())).distinct().collect(Collectors.toList());
    }

    public List<SkillSetDetail> getSkillsetList(String pbxExt) {
        List<SkillSetDetail> skillSetDetails = new ArrayList<>();
        logger.info("Skill Set Detail : " + pbxExt);
        try {
            List<Object[]> resultList = agentDao.getSkillsetList(pbxExt);
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    SkillSetDetail skillSetDetail = new SkillSetDetail();
                    skillSetDetail.setSkillSetName(String.valueOf(obj[0]));
                    skillSetDetail.setProficiency(String.valueOf(obj[1]));
                    skillSetDetail.setQueueId(String.valueOf(obj[2]));
                    skillSetDetail.setForceACWSec(String.valueOf(obj[3]));
                    skillSetDetails.add(skillSetDetail);
                }
            }
        } catch (Exception e) {
            logger.error("Error while occuring getSkillsetList " + e);
        }
        return skillSetDetails;
    }


//    @Override
//    public ResponseEntity<GenericResponse> getDispositionListforAgent(String pbxExt) {
//        GenericResponse genericResponse = new GenericResponse();
//        logger.error("PBX EXT : " + pbxExt);
//        List<String> dispositionListforAgent = null;
//
//        try {
//            List<SkillSetDetail> skillSetDetails = userManagementService.getSkillsetList(pbxExt);
//            logger.error("Skillset: " + skillSetDetails);
//
//
//    }

    public List<String> getDispositionListofReason(List<String> list) {
        return list.stream()
                .flatMap(disposition -> {
                    try {
                        List<String> dispositionCodeDetObjList = agentDao.getDispositionListforAgent(disposition);
                        return dispositionCodeDetObjList != null ? dispositionCodeDetObjList.stream() : Stream.empty();
                    } catch (Exception e) {
                        logger.error("Error fetching disposition for: " + disposition);
                        e.printStackTrace();
                        return Stream.empty();
                    }
                }).distinct().collect(Collectors.toList());
    }


    @Override
    public ResponseEntity<GenericResponse> agentHangUp(AgentHangUpReq agentHangUpReq) {
        GenericResponse genericResponse = new GenericResponse();

        try {
            boolean isCreated = agentDao.agentHangUp(agentHangUpReq);
//            boolean isCreated = conferenceTransferService.hangup(agentHangUpReq.getPbxExt());
            if (isCreated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Successfully HangUp the Agent " + agentHangUpReq.getPbxExt() + "  from Call on Asterisk");
                genericResponse.setMessage("Success");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure to HangUp the Agent " + agentHangUpReq.getPbxExt() + " from Call on Asterisk");
                genericResponse.setMessage("Failure");
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getDispositionListforAgent " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> agentMobileUserHangUp(AgentHangUpReq agentHangUpReq) {
        GenericResponse genericResponse = new GenericResponse();
        boolean isCreated = agentDao.agentMobileUserHangUp(agentHangUpReq);
//responseCode == 200 && responseBody != null && responseBody.contains("Success");
//        boolean isCreated = conferenceTransferService.hangup(agentHangUpReq.getPbxExt());
        try {
            if (!isCreated) {
                genericResponse.setStatus(400);
                genericResponse.setValue(isCreated);
                genericResponse.setMessage("Failed to Mobile Hangup : " + agentHangUpReq.getActionId());
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue("Asterisk Response : " + isCreated);
                genericResponse.setMessage("Success");
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::agentMobileUserHangUp " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(genericResponse, HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getDispositionList(String disId) {
        GenericResponse genericResponse = new GenericResponse();
        List<DispositionCodeDet> dispCodeDetailsList = getDispositionCodeDetails(disId);
        try {
            genericResponse.setStatus(200);
            genericResponse.setValue(dispCodeDetailsList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getDispositionList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(genericResponse, HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getDispositionList() {
        GenericResponse genericResponse = new GenericResponse();
        List<String> dispCodeDetailsList = agentDao.getDispositionList();


        List<String> newDispositions = Arrays.asList("call_back", "survey", "remainder", "not interested");

        for (String disp : newDispositions) {
            if (!dispCodeDetailsList.contains(disp)) {
                dispCodeDetailsList.add(disp);
            }
        }

        try {
            genericResponse.setStatus(200);
            genericResponse.setValue(dispCodeDetailsList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getDispositionList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(genericResponse, HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> filterAgentInteraction(FilterRequest filterRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            List<AgentInteractionRequest> agentInteractionRequestList = agentDao.filterAgentInteraction(filterRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(agentInteractionRequestList);
            genericResponse.setMessage("Success");
            return new ResponseEntity<>(genericResponse, HttpStatus.OK);
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::filterAgentInteraction ", e);
            genericResponse.setStatus(500);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Internal server error");
            return new ResponseEntity<>(genericResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public ResponseEntity<GenericResponse> filterAgentInteractionforAll(FilterRequest filterRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            List<AgentInteractionRequest> agentInteractionRequestList = agentDao.filterAgentInteractionforall(filterRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(agentInteractionRequestList);
            genericResponse.setMessage("Success");
            return new ResponseEntity<>(genericResponse, HttpStatus.OK);
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::filterAgentInteractionforAll ", e);
            genericResponse.setStatus(500);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Internal server error");
            return new ResponseEntity<>(genericResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public ResponseEntity<GenericResponse> getListCountforFilter(FilterRequest filterRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            String count = agentDao.getListCountforFilter(filterRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(count);
            genericResponse.setMessage("Success");
            return new ResponseEntity<>(genericResponse, HttpStatus.OK);
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getListCountforFilter ", e);
            genericResponse.setStatus(500);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Internal server error");
            return new ResponseEntity<>(genericResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public ResponseEntity<GenericResponse> uiLogs(UILogs uiLogs) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            if (agentDao.uiLogs(uiLogs)) {
                genericResponse.setStatus(200);
                genericResponse.setValue(uiLogs);
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error in uiLogs");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::uiLogs ", e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error in uiLogs");
            return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
        }
    }

    @Override
    public String getAudioFile(String id) {
        return agentDao.getAudioFile(id);
    }

    @Override
    public ResponseEntity<GenericResponse> customerInteraction(String customerNo) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            List<CustomerInteraction> agentInteractionRequestList = agentDao.customerInteraction(customerNo);
            if (agentInteractionRequestList.isEmpty()) {
                genericResponse.setStatus(200);
                genericResponse.setValue("No data found");
                genericResponse.setMessage("No data found for the given customerNo : " + customerNo);
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(agentInteractionRequestList);
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::customerInteraction ", e);
            genericResponse.setStatus(500);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Internal server error");
            return new ResponseEntity<>(genericResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public ResponseEntity<GenericResponse> dayActivity(String supervisor) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            List<DayActivityRequest> agentInteractionRequestList = dayActivityList(supervisor);
//            agentStatusForWebSocket(supervisor, null, null);
            if (agentInteractionRequestList.isEmpty()) {
                genericResponse.setStatus(200);
                genericResponse.setValue("No data found");
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(agentInteractionRequestList);
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::customerInteraction ", e);
            genericResponse.setStatus(500);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Internal server error");
            return new ResponseEntity<>(genericResponse, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private List<DayActivityRequest> dayActivityList(String supervisor) {
        List<DayActivityRequest> dayActivityRequests = new ArrayList<>();
        List<Object[]> dayActivity = agentDao.dayActivity(supervisor);
        if (dayActivity != null && !dayActivity.isEmpty()) {
            for (Object[] obj : dayActivity) {
                DayActivityRequest dayActivityRequest = new DayActivityRequest();
                dayActivityRequest.setDateTime(String.valueOf(obj[0]));
                dayActivityRequest.setAgentStaff(String.valueOf(obj[1]));
                dayActivityRequest.setNotReady(String.valueOf(obj[2]));
                dayActivityRequest.setBusy(String.valueOf(obj[3]));
                dayActivityRequests.add(dayActivityRequest);
            }
        }
        return dayActivityRequests;
    }


    public List<DispositionCodeDet> getDispositionCodeDetails(String dispId) {
        List<DispositionCodeDet> dispCodeDetailsList = new ArrayList<>();
        List<Object[]> dispositionCodeDetObjList = agentDao.getDispositionCodeDetail(dispId);
        if (dispositionCodeDetObjList != null && !dispositionCodeDetObjList.isEmpty()) {
            for (Object[] obj : dispositionCodeDetObjList) {
                DispositionCodeDet codeRequest = new DispositionCodeDet();
                codeRequest.setDispId(dispId);
                codeRequest.setCode(String.valueOf(obj[0]));
                codeRequest.setItemName(String.valueOf(obj[1]));
                codeRequest.setDispCodeId(String.valueOf(obj[2]));
                dispCodeDetailsList.add(codeRequest);
            }
        }
        return dispCodeDetailsList;
    }


    public void agentStatusForWebSocket(String loginID, String status, AgentStateRequest stateRequest) {
        logger.info("Agent Status For WebSocket Status : " + loginID);
        UserEventNotifier userEventNotifier = new UserEventNotifier();
        userEventNotifier.setTenantId(stateRequest.getTenantId());
        if (stateRequest == null) {
            logger.error("Agent status request is null for loginID: " + loginID);
            userEventNotifier.setAgentName(CommonUtil.nullRemove(loginID));
            userEventNotifier.setLoginId(loginID);
            userEventNotifier.setAgentStatus(status);
        } else {
            userEventNotifier.setAgentName(CommonUtil.nullRemove(loginID));
            userEventNotifier.setPbxExt(stateRequest.getPbxExt());
            userEventNotifier.setChannel(stateRequest.getChannel());
            userEventNotifier.setType(stateRequest.getType());
            userEventNotifier.setLoginId(loginID);
            userEventNotifier.setAgentStatus(stateRequest.getAgentStatus());
            userEventNotifier.setCurrTimeStamp(LocalDateTime.now().toString());
            if (stateRequest.getType().equalsIgnoreCase("OutBound")) {
                userEventNotifier.setAgentCampaignDetRequest(stateRequest.getCampaignAgentState());
            } else {
                userEventNotifier.setAgentCampaignDetRequest(new AgentCampaignDetRequest());
            }
        }
        String role = agentDao.getRole(loginID);
        if (role == null) {
            logger.error("Role is null for loginID: " + loginID);
            return;
        }

        if (role.equalsIgnoreCase("Agent") || role.equalsIgnoreCase("Supervisor")) {
            AgentSocketRequest agentSocketRequest = new AgentSocketRequest();
            agentSocketRequest.setStatus(userEventNotifier.getAgentStatus());
            agentSocketRequest.setAgentId(userEventNotifier.getLoginId());
            agentSocketRequest.setReason(null);
            agentSocketRequest.setPbxExt(userEventNotifier.getPbxExt());
            agentSocketRequest.setType(userEventNotifier.getType());
            agentSocketRequest.setCurrTimeStamp(userEventNotifier.getCurrTimeStamp());
            myEventListener.sendAgentStatus(loginID, userEventNotifier);
//            if (stateRequest.getCampaignAgentState() == null || stateRequest.getCampaignAgentState().equals("null")) {
//                myEventListener.sendAgentStatusOnly(loginID, agentSocketRequest);
//            }
        } else {
            logger.warn("Unknown role for loginID: " + loginID + ", role: " + role);
        }
    }

    public void sendAgentStatusOnly(String loginID, AgentSocketRequest agentSocketRequest) {
        logger.info("On Agent Service sendAgentStatusOnly {}",agentSocketRequest.toString());
        myEventListener.sendAgentStatusOnly(loginID, agentSocketRequest);
    }

    public void userNotificationListener(String loginID, String message) {
        NotificationEvent notificationEvent = new NotificationEvent();
        notificationEvent.setUuid(UUID.randomUUID().toString());
        notificationEvent.setLoginId(loginID);
        notificationEvent.setMessage(message);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String formattedNow = LocalDateTime.now().format(formatter);
        notificationEvent.setTime(formattedNow);
        agentDao.notificationStore(notificationEvent);
        myEventListener.sendNotificationListener(loginID, notificationEvent);
    }


    public void userNotificationListener(String loginID, String message,String tenantId) {
        if (tenantId==null){
            tenantId = TenantContext.getTenantId();
        }
        logger.info("userNotificationListener {} and message {} ",tenantId,message);
        NotificationEvent notificationEvent = new NotificationEvent();
        notificationEvent.setUuid(UUID.randomUUID().toString());
        notificationEvent.setLoginId(loginID);
        notificationEvent.setMessage(message);
        notificationEvent.setTenantId(tenantId);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String formattedNow = LocalDateTime.now().format(formatter);
        notificationEvent.setTime(formattedNow);

        agentDao.notificationStore(notificationEvent);

        myEventListener.sendNotificationListener(loginID, notificationEvent);
    }
    @Override
    public ResponseEntity<GenericResponse> notificationClear(String id, String userId) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            if (id.equalsIgnoreCase("all")) {
                boolean clearAll = agentDao.notificationClear(id, userId);
                if (clearAll) {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("List of Notification for this UserId : " + userId + " Clear Successfully");
                    genericResponse.setMessage("Success");
                    return new ResponseEntity<>(genericResponse, HttpStatus.OK);
                } else {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("No data found");
                    genericResponse.setMessage("Success");
                    return new ResponseEntity<>(genericResponse, HttpStatus.OK);
                }
            } else {
                boolean cleared = agentDao.notificationClear(id, userId);
                ;
                if (cleared) {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("Notification for this Id : " + id + ", UserId : " + userId + " Cleared Successfully");
                    genericResponse.setMessage("Success");
                    return new ResponseEntity<>(genericResponse, HttpStatus.OK);
                } else {
                    genericResponse.setStatus(400);
                    genericResponse.setValue("No data found for this id : " + id);
                    genericResponse.setMessage("Success");
                    return new ResponseEntity<>(genericResponse, HttpStatus.OK);
                }
            }
        } catch (Exception e) {
            logger.error("Error on notification clear : " + e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("No data found for this id : " + id);
            genericResponse.setMessage("Failure");
            return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
        }
    }


    public ResponseEntity<GenericResponse> missedCallClear(String id, String userId) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            if (id.equalsIgnoreCase("all")) {
                boolean clearAll = agentDao.missedCallClear(id, userId);
                if (clearAll) {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("List of Missed Call for this UserId : " + userId + " Clear Successfully");
                    genericResponse.setMessage("Success");
                    return new ResponseEntity<>(genericResponse, HttpStatus.OK);
                } else {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("No data found");
                    genericResponse.setMessage("Success");
                    return new ResponseEntity<>(genericResponse, HttpStatus.OK);
                }
            } else {
                boolean cleared = agentDao.missedCallClear(id, userId);
                if (cleared) {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("Missed Call for this Id : " + id + ", UserId : " + userId + " Cleared Successfully");
                    genericResponse.setMessage("Success");
                    return new ResponseEntity<>(genericResponse, HttpStatus.OK);
                } else {
                    genericResponse.setStatus(200);
                    genericResponse.setValue("No data found for this id : " + id);
                    genericResponse.setMessage("Success");
                    return new ResponseEntity<>(genericResponse, HttpStatus.OK);
                }
            }
        } catch (Exception e) {
            logger.error("Error on Missed Call clear : " + e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Error data found for this id : " + id);
            genericResponse.setMessage("Failure");
            return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
        }
    }

    @Override
    public ResponseEntity<GenericResponse> getAllNotifications(String userId) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            List<NotificationEvent> notificationEvents = agentDao.getAllNotifications(userId);
            notificationEvents = getFilteredNotificationEvent(notificationEvents);
            if (notificationEvents.isEmpty()) {
                genericResponse.setStatus(200);
                genericResponse.setValue("No data found");
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(notificationEvents);
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getAllNotifications ", e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error in getAllNotifications");
            return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
        }
    }

    public List<NotificationEvent> getFilteredNotificationEvent(List<NotificationEvent> allNotificationEvents) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String currentDate = dateFormat.format(new Date()); // Get current date in "yyyy-MM-dd"

        Iterator<NotificationEvent> iterator = allNotificationEvents.iterator();
        while (iterator.hasNext()) {
            NotificationEvent event = iterator.next();
            String eventTime = event.getTime(); // Assuming getTime() returns the time string

            if (!eventTime.startsWith(currentDate)) { // Check if the date matches
                iterator.remove(); // Remove if not matching
            }
        }
        return allNotificationEvents; // Return the filtered list
    }

    public List<MissedCallEvent> getFilteredMissedCalls(List<MissedCallEvent> allMissedCalls) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String currentDate = dateFormat.format(new Date()); // Get current date in "yyyy-MM-dd"

        Iterator<MissedCallEvent> iterator = allMissedCalls.iterator();
        while (iterator.hasNext()) {
            MissedCallEvent event = iterator.next();
            String eventTime = event.getTime(); // Assuming getTime() returns the time string

            if (!eventTime.startsWith(currentDate)) { // Check if the date matches
                iterator.remove(); // Remove if not matching
            }
        }
        return allMissedCalls; // Return the filtered list
    }

    @Override
    public ResponseEntity<GenericResponse> getAllMissedCalls(String userId) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            List<MissedCallEvent> allMissedCalls = agentDao.getAllMissedCalls(userId);
            allMissedCalls = getFilteredMissedCalls(allMissedCalls);
            if (allMissedCalls.isEmpty()) {
                genericResponse.setStatus(200);
                genericResponse.setValue("No data found");
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setStatus(200);
                genericResponse.setValue(allMissedCalls);
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getAllMissedCalls ", e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error in getAllMissedCalls ");
            return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
        }

    }

    @Override
    public String agentAsteriskMultiLoginforlogout(AgentRequest agentRequest) {
        return agentDao.agentAsteriskMultiLogin(agentRequest);
    }

    @Override
    public String getSupervisor(String loginId) {
        if (agentDao.getRole(loginId).equalsIgnoreCase("Supervisor")) {
            return loginId;
        } else {
            return agentDao.getSupervisor(loginId);
        }
    }

    @Override
    public String getListOfAgentSummaryCount(String agentId) {
        return agentDao.getListOfAgentSummaryCount(agentId);
    }

    @Override
    public String getLeastStatus(String pbxExt) {
        return agentDao.getLeastStatus(pbxExt);
    }


    @Override
    public ResponseEntity<GenericResponse> agentQueueStatus(AgentQueueRequest status) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            String queue = status.getQueue();
            String agentName = status.getAgentName();
            String agentExtension = status.getAgentExtension();

            StringBuilder errorMessage = new StringBuilder();

            if (queue == null || queue.trim().isEmpty() || "null".equalsIgnoreCase(queue)) {
                errorMessage.append("Queue is null or empty. ");
            }
            if (agentName == null || agentName.trim().isEmpty() || "null".equalsIgnoreCase(agentName)) {
                errorMessage.append("Agent Name is null or empty. ");
            }
            if (agentExtension == null || agentExtension.trim().isEmpty() || "null".equalsIgnoreCase(agentExtension)) {
                errorMessage.append("Agent Extension is null or empty. ");
            }

            if (errorMessage.length() > 0) {
                genericResponse.setStatus(400);
                genericResponse.setValue(status);
                genericResponse.setMessage(errorMessage.toString());
                return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
            }
            AgentQueueStatus response = agentDao.agentQueueStatus(status);
            if (response != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(response);
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue(status);
                genericResponse.setMessage("AgentQueueStatus not found.");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::agentQueueStatus", e);
            genericResponse.setStatus(400);
            genericResponse.setValue(status);  // Set value to null in case of error
            genericResponse.setMessage("Error in getting AgentQueueStatus");
            return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
        }
    }

    @Override
    public ResponseEntity<GenericResponse> agentSuperhangUp(AgentSuperHangup status) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            AgentSuperHangup response = agentDao.agentSuperhangUp(status);
            if (response != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(response);
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue(status);
                genericResponse.setMessage("Agent Super hangUp not found.");
                return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::Agent Super hangUp", e);
            genericResponse.setStatus(400);
            genericResponse.setValue(status);  // Set value to null in case of error
            genericResponse.setMessage("Error in updating Agent Super hangUp");
            return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
        }
    }

    @Override
    public ResponseEntity<GenericResponse> searchBar(String number) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            List<AgentInteractionRequest> agentInteractionList = new ArrayList<>();
            agentInteractionList = agentDao.searchBarNumber(number);
            if (agentInteractionList != null) {
                genericResponse.setTimestamp(LocalDateTime.now().toString());
                genericResponse.setStatus(200);
                genericResponse.setValue(agentInteractionList);
                genericResponse.setMessage("Success");
                return new ResponseEntity<>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setTimestamp(LocalDateTime.now().toString());
                genericResponse.setStatus(200);
                genericResponse.setValue(agentInteractionList);
                genericResponse.setMessage("Agent Interaction List for this number not found. " + number);
                return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
            }
        } catch (Exception e) {
            logger.error("Error in getting Agent Interaction List for this number : {}, Error : {} ", number, e.getMessage());
            genericResponse.setTimestamp(LocalDateTime.now().toString());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");  // Set value to null in case of error
            genericResponse.setMessage("Error in getting Agent Interaction List for this number : " + number);
            return new ResponseEntity<>(genericResponse, HttpStatus.BAD_REQUEST);
        }
    }

    @Override
    public ResponseEntity<GenericResponse> getAgentInteraction(String callUniqueId) {
        GenericResponse genericResponse = new GenericResponse();
        AgentInteractionRequest value = null;
        try {
            value = agentDao.getAgentInteraction(callUniqueId);
            genericResponse.setValue(value);
            genericResponse.setMessage("Get Agent Interaction for Call Id : " + callUniqueId + " Successfully");
            genericResponse.setStatus(200);
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getAgentIntetraction: ", e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while " + value.getAgentId() + " the get Agent Interaction");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> updateTranscript(String callUniqueId) {
        GenericResponse genericResponse = new GenericResponse();
        boolean value = false;
        try {
            value = agentDao.updateIsTranscript(callUniqueId);
            genericResponse.setValue(value);
            genericResponse.setMessage("Updated Transcript status for Call Id : " + callUniqueId + " Successfully");
            genericResponse.setStatus(200);
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::updateTranscript: ", e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while " + callUniqueId + " the update Transcript status");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @Override
    public AgentCallHistory getAgentCallHistory(String pbxExt) {
        return agentDao.getAgentCallHistory(pbxExt);
    }

    @Override
    public List<AgentDetailDTO> getAllUsers() {
        return redisService.getAllUsers();
    }

    @Override
    public ResponseEntity<GenericResponse> getAgentLiveStatus(String tenantid) {
        GenericResponse genericResponse = new GenericResponse();
        List<Map<String, String>> value = null;
        try {
        	value = redisService.getAgentLiveStatusfortenantid(tenantid);
            if (value != null) {
                
                genericResponse.setValue(value);
                genericResponse.setMessage("Agents Live Status Successfully");
                genericResponse.setStatus(200);
            } else {
                genericResponse.setValue(value);
                genericResponse.setMessage("Agents Live Status is Empty");
                genericResponse.setStatus(200);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getAgentLiveStatus: ", e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error on getting Agents Live Status ");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getAgentLiveStatusforALL(String tenantid) {
        GenericResponse genericResponse = new GenericResponse();
        List<Map<String, String>> value = null;
        try {
            value = redisService.getAgentLiveStatusforALL(tenantid);
            if (value != null) {

                genericResponse.setValue(value);
                genericResponse.setMessage("Agents Live Status Successfully");
                genericResponse.setStatus(200);
            } else {
                genericResponse.setValue(value);
                genericResponse.setMessage("Agents Live Status is Empty");
                genericResponse.setStatus(200);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getAgentLiveStatus: ", e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error on getting Agents Live Status ");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }
    
    @Override
    public List<String> getAgentIdsForSupervisor(String supervisorId) {
        return agentDao.getAgentIdsForSupervisor(supervisorId);
    }

    @Override
    public List<AgentInteractionRequest> getAgentInteractionListforallforAI(PageRequest request) {
        return agentDao.getAgentInteractionListForAll("ALL",TenantContext.getTenantId(), request);
    }

    @Override
    public ResponseEntity<GenericResponse> getAgentLiveStatusbyPBX(String pbxExt,String tenantId) {
        GenericResponse genericResponse = new GenericResponse();
        String value = null;
        try {
            value = redisService.getAgentLiveStatusbyPBX(pbxExt,tenantId);
            if (value != null ) {
                genericResponse.setValue(value);
                genericResponse.setMessage("Agent Live Status Successfully");
                genericResponse.setStatus(200);
            } else {
                genericResponse.setValue(value);
                genericResponse.setMessage("Agent Live Status is Empty");
                genericResponse.setStatus(200);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getAgentLiveStatus: ", e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error on getting Agents Live Status ");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @Override
    public String getAudioFilebyAMI(String id) {
        return agentDao.getAudioFilebyAMI(id);
    }


    @Override
    public ResponseEntity<GenericResponse> updateAiAgentTransfer(AiAgentTransferRequest aiAgentTransferRequest) {
        GenericResponse genericResponse = new GenericResponse();
        boolean value = false;
        try {
            value = agentDao.updateAiAgentTransfer(aiAgentTransferRequest);
            if (value) {
                genericResponse.setValue(aiAgentTransferRequest);
                genericResponse.setMessage("Update AI Agent Transfer Successfully");
                genericResponse.setStatus(200);
            }else{
                genericResponse.setValue(aiAgentTransferRequest);
                genericResponse.setMessage("Error on Update AI Agent Transfer");
                genericResponse.setStatus(400);
            }
        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::updateAiAgentTransfer: ", e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while the updateAiAgentTransfer status");
        }
        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }


    @Override
    public ResponseEntity<GenericResponse> getAiAgentTransfer(String callUuid) {
        GenericResponse genericResponse = new GenericResponse();
        AiAgentTransferRequest value = null;
        try {
            value = agentDao.getAiAgentTransfer(callUuid);

            if (value != null) {
                genericResponse.setValue(value);
                genericResponse.setMessage("Get AI Agent Transfer Details Successfully");
                genericResponse.setStatus(200);
            } else {
                genericResponse.setValue(null);
                genericResponse.setMessage("No AI Agent Transfer details found for the given call UUID");
                genericResponse.setStatus(200);  // ✅ Keep it 200 (not 400)
            }

            return ResponseEntity.ok(genericResponse);

        } catch (EmptyResultDataAccessException e) {
            logger.warn("No result for callUuid {}: {}", callUuid, e.getMessage());
            genericResponse.setStatus(200);
            genericResponse.setValue(null);
            genericResponse.setMessage("No AI Agent Transfer details found for the given call UUID");
            return ResponseEntity.ok(genericResponse);

        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getSummary: {}", e.getMessage(), e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while fetching AI Agent Transfer details");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }

//        genericResponse.setStatus(200);
//        return ResponseEntity.ok(genericResponse);
    }
    
    @Override
    public ResponseEntity<GenericResponse> getSummary(String agentId) {
        GenericResponse genericResponse = new GenericResponse();
        AgentCallSummaryDto summary = null;

        try {
            summary = agentDao.getAgentCallSummary(agentId);

            if (summary != null) {
                genericResponse.setValue(summary);
                genericResponse.setMessage("Agent call summary fetched successfully");
            } else {
                genericResponse.setValue(null);
                genericResponse.setMessage("No call summary found for the given agent ID");
            }

            genericResponse.setStatus(200);
            return ResponseEntity.ok(genericResponse);

        } catch (Exception e) {
            logger.error("Error in AgentServiceImpl::getSummary: {}", e.getMessage(), e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while fetching agent call summary");
        }

        return new ResponseEntity<>(genericResponse, HttpStatus.OK);
    }

    @Override
    public String audioSocketApiHandling(String customerNo, String actionId) {
        logger.info("audioSocketApiHandling::customerNo::{}::actionId::{}",customerNo,actionId);
        return agentDao.audioSocketApiHandling(customerNo, actionId);
    }


    @Override
    public List<AgentInteractionRequest> getAgentInteractionListQA( PageRequest request) {
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
        try {

            String tenantId = TenantContext.getTenantId();

            agentInteractionRequestList = agentDao.getAgentInteractionListQA(tenantId, request);
        } catch (Exception e) {
            logger.info("Exception while fetching agent interaction data" + e);
            throw new ApplicationException(e.getMessage(), Response.Status.ERROR);
        }
        return agentInteractionRequestList;
    }
}
