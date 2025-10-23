package com.cognicx.ivx.service.impl;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import com.cognicx.ivx.Dto.AgentLiveStatus;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.dao.AgentDao;
import com.cognicx.ivx.dao.CampaignDao;
import com.cognicx.ivx.model.SkillSetDetail;
import com.cognicx.ivx.response.FeatureResponse;
import com.cognicx.ivx.service.AgentService;
import com.cognicx.ivx.util.CommonUtil;
import org.apache.commons.io.FilenameUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import com.cognicx.ivx.dao.UserManagementDao;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.UserManagementService;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserManagementServiceImpl implements UserManagementService {

    @Autowired
    UserManagementDao userManagementDao;

    @Autowired
    AgentService agentService;

    @Autowired
    CampaignDao campaignDao;

    @Autowired
    AgentDao agentDao;

    private static final Logger logger = LogManager.getLogger(UserManagementServiceImpl.class);


    @Override
    public ResponseEntity<GenericResponse> createUser(UserManagementDetRequest userDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {

            if (campaignDao.isPresent(userDetRequest.getUserId(), "UserManagementDet")) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("User Id Name is already present : " + userDetRequest.getUserId());
                return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
            }
            int noOfUserCreated = userManagementDao.getNoOfUser();
            int noOfUsertoCreate = userManagementDao.getFeature().getNoOfUsers();
            if (noOfUserCreated > noOfUsertoCreate) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                logger.info(
                        String.format(
                                "It appears the license allows the admin or supervisor to create %d users, but %d users have already been created.",
                                noOfUsertoCreate,
                                noOfUserCreated
                        )
                );
                genericResponse.setMessage("User limit exceeded as per the license agreement.");
                return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
            }


            String validationError = validateUserFields(userDetRequest);
            if (validationError != null) {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error : " + validationError);
                return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
            }

            String userKey = userManagementDao.createUser(userDetRequest);
            if (userKey != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("user created successfully, user key:  " + userKey);
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occurred while creating user");
            }
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::createUser " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occurred while creating User");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    private static final String VALID_CHAR_REGEX = "^[a-zA-Z0-9@.\\-]+$";
    private static final String VALID_CHAR_FOR_ROLE = "^[a-zA-Z\\-]+$";

    private String validateUserFields(UserManagementDetRequest userDetRequest) {

        if (!isValidInput(userDetRequest.getFirstName())) {
            return "Invalid character in firstName: " + userDetRequest.getFirstName();
        }
        if (!isValidInput(userDetRequest.getLastName())) {
            return "Invalid character in lastName: " + userDetRequest.getLastName();
        }
        if (!isValidInput(userDetRequest.getEmailId())) {
            return "Invalid character in emailId: " + userDetRequest.getEmailId();
        }
        if (!isNumeric(userDetRequest.getMobNum())) {
            return "Invalid character in mobNum: " + userDetRequest.getMobNum();
        }
        if (!isValidInput(userDetRequest.getUserId())) {
            return "Invalid character in userId: " + userDetRequest.getUserId();
        }

        if (!isValid(userDetRequest.getRole())) {
            return "Invalid character in Role: " + userDetRequest.getRole();
        }
        if (!isValid(userDetRequest.getStatus())) {
            return "Invalid character in Status: " + userDetRequest.getStatus();
        }
        if (!isNumericforPbExt(userDetRequest.getPbxExtn())) {
            return "Invalid character in pbxExtn: " + userDetRequest.getPbxExtn();
        }

        return null;
    }

    private boolean isValidInput(String input) {
        return input != null && input.matches(VALID_CHAR_REGEX);
    }

    private boolean isValid(String input) {
        return input != null && input.matches(VALID_CHAR_FOR_ROLE);
    }

    private boolean isNumeric(String input) {
        return input != null && input.matches("^[0-9]+$");
    }

    private boolean isNumericforPbExt(String input) {
        if (input.isEmpty()) {
            return true;
        }
        return input != null && input.matches("^[0-9]+$");
    }


    @Override
    public ResponseEntity<GenericResponse> getUserDetail(String userGroup) {

        GenericResponse genericResponse = new GenericResponse();
        List<UserManagementDetRequest> userDetList = null;
        try {
            userDetList = getUserDetList(userGroup);
            genericResponse.setStatus(200);
            genericResponse.setValue(userDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::getUserDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getUserDetail() {

        GenericResponse genericResponse = new GenericResponse();
        List<UserManagementDetRequest> userDetList = null;
        try {
            userDetList = getUserDetList();
            genericResponse.setStatus(200);
            genericResponse.setValue(userDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::getUserDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @Override
    public ResponseEntity<GenericResponse> updateUser(UserManagementDetRequest userDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        boolean isUpdated = false;
        try {

            String validationError = validateUserFields(userDetRequest);
            if (validationError != null) {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error : " + validationError);
                logger.error("Error occurred : " + validationError);
                return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
            }
            if (userDetRequest.getPassword() == null || userDetRequest.getPassword().isEmpty()) {
                isUpdated = userManagementDao.updateUser(userDetRequest);
            } else {
                isUpdated = userManagementDao.updateUserByPassword(userDetRequest);
            }
            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("user updated successfully");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("Error occured while updating user");
            }
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::updateUser " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("Error occured while updating user");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    public List<UserManagementDetRequest> getUserDetList(String userGroup) throws Exception {
        List<UserManagementDetRequest> userDetList;
        userDetList = new ArrayList<>();
        List<Object[]> userDetObjList = userManagementDao.getUserDetail(userGroup);
        if (userDetObjList != null && !userDetObjList.isEmpty()) {
            for (Object[] obj : userDetObjList) {
                UserManagementDetRequest userDetRequest = new UserManagementDetRequest();
                //SELECT userKey,FirstName,LastName,EmailId,MobNum,UserId,UserPassword,UserRole,PBXExtn,Agent,userGroup,
                userDetRequest.setUserKey(String.valueOf(obj[0]));
                userDetRequest.setFirstName(String.valueOf(obj[1]));
                userDetRequest.setLastName(String.valueOf(obj[2]));
                userDetRequest.setEmailId(String.valueOf(obj[3]));
                userDetRequest.setMobNum(String.valueOf(obj[4]));
                userDetRequest.setUserId(String.valueOf(obj[5]));
                userDetRequest.setPassword(String.valueOf(obj[6]));
                userDetRequest.setRole(String.valueOf(obj[7]));
                userDetRequest.setPbxExtn(String.valueOf(obj[8]));
                List<SkillSetDetail> skillSetDetails = getSkillsetListUserPage(String.valueOf(obj[8]));
                userDetRequest.setSkillSetDetails(skillSetDetails);
                userDetRequest.setDispositionDetRequests(getDispositionlist(skillSetDetails));
                String agentDet = String.valueOf(obj[9]);
                if (agentDet != null) {
                    userDetRequest.setAgent(agentDet);
                    String[] arrAgent = agentDet.split("\\,");
                    List<AgentDetail> agentDetailList = new ArrayList<>();
                    for (String userId : arrAgent) {
                        List<Object[]> agentDetObjList = userManagementDao.getAgentDetail(userId);
                        if (agentDetObjList != null && !agentDetObjList.isEmpty())
                            for (Object[] agentObj : agentDetObjList) {
                                AgentDetail agentDetail = new AgentDetail();
                                agentDetail.setFirstName(String.valueOf(agentObj[0]));
                                agentDetail.setLastName(String.valueOf(agentObj[1]));
                                agentDetail.setUserId(String.valueOf(agentObj[2]));
                                agentDetail.setTenantId(String.valueOf(agentObj[3]));

                                agentDetailList.add(agentDetail);
                            }
                    }
                    userDetRequest.setAgentDetails(agentDetailList);
                }
                userDetRequest.setUserGroup(String.valueOf(obj[10]));
                userDetRequest.setStatus(String.valueOf(obj[11]));
                userDetList.add(userDetRequest);
                logger.debug("user Details :" + userDetRequest.toString());
            }
        }
        return userDetList;
    }

    public List<SkillSetDetail> getSkillsetListUserPage(String pbxExt) {
        List<SkillSetDetail> skillSetDetails = new ArrayList<>();
        logger.debug("Skill Set Detail : " + pbxExt);
        try {
            List<Object[]> resultList = userManagementDao.getSkillsetListUserPage(pbxExt);
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    SkillSetDetail skillSetDetail = new SkillSetDetail();
                    skillSetDetail.setSkillSetName(CommonUtil.nullRemove(String.valueOf(obj[0])));
                    skillSetDetail.setProficiency(CommonUtil.nullRemove(String.valueOf(obj[1])));
                    skillSetDetail.setQueueId(CommonUtil.nullRemove(String.valueOf(obj[2])));
                    skillSetDetail.setForceACWSec(CommonUtil.nullRemove(String.valueOf(obj[3])));
                    skillSetDetail.setId(CommonUtil.nullRemove(String.valueOf(obj[4])));
                    skillSetDetail.setNoAnswer(CommonUtil.nullRemove(String.valueOf(obj[6])));
                    skillSetDetail.setForceAnswerSec(CommonUtil.nullRemove(String.valueOf(obj[5])));
                    skillSetDetail.setCampaignId(CommonUtil.nullRemove(String.valueOf(obj[7])));
                    skillSetDetails.add(skillSetDetail);
                }
            }
        } catch (Exception e) {
            logger.error("Error while occuring getSkillsetListUserPage " + e);
        }
        return skillSetDetails;
    }


    public List<SkillSetDetail> getSkillsetList(String pbxExt) {
        List<SkillSetDetail> skillSetDetails = new ArrayList<>();
        logger.debug("Skill Set Detail : " + pbxExt);
        try {
            List<Object[]> resultList = userManagementDao.getSkillsetList(pbxExt);
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    SkillSetDetail skillSetDetail = new SkillSetDetail();
                    skillSetDetail.setSkillSetName(String.valueOf(obj[0]));
                    skillSetDetail.setProficiency(String.valueOf(obj[1]));
                    skillSetDetail.setQueueId(String.valueOf(obj[2]));
                    skillSetDetail.setForceACWSec(String.valueOf(obj[3]));
                    skillSetDetail.setId(String.valueOf(obj[4]));
                    skillSetDetail.setNoAnswer(String.valueOf(obj[6]));
                    skillSetDetail.setForceAnswerSec(String.valueOf(obj[5]));
                    skillSetDetail.setCampaignId(CommonUtil.nullRemove(String.valueOf(obj[7])));
                    skillSetDetail.setSkillsetId(CommonUtil.nullRemove(String.valueOf(obj[9])));
                    skillSetDetails.add(skillSetDetail);
                }
            }
        } catch (Exception e) {
            logger.error("Error while occuring getSkillsetList " + e);
        }
        return skillSetDetails;
    }

    @Override
    public List<UserManagementDetRequest> getUserDetList() throws Exception {
        List<UserManagementDetRequest> userDetList;
        userDetList = new ArrayList<>();
        List<Object[]> userDetObjList = userManagementDao.getUserDetail();
        if (userDetObjList != null && !userDetObjList.isEmpty()) {
            for (Object[] obj : userDetObjList) {
                UserManagementDetRequest userDetRequest = new UserManagementDetRequest();
                userDetRequest.setUserKey(String.valueOf(obj[0]));
                userDetRequest.setFirstName(String.valueOf(obj[1]));
                userDetRequest.setLastName(String.valueOf(obj[2]));
                userDetRequest.setEmailId(String.valueOf(obj[3]));
                userDetRequest.setMobNum(String.valueOf(obj[4]));
                userDetRequest.setUserId(String.valueOf(obj[5]));

                userDetRequest.setPassword(String.valueOf(obj[6]));
                userDetRequest.setRole(String.valueOf(obj[7]));
                userDetRequest.setPbxExtn(String.valueOf(obj[8]));
                List<SkillSetDetail> skillSetDetails = getSkillsetListUserPage(String.valueOf(obj[8]));
                userDetRequest.setSkillSetDetails(skillSetDetails);
                userDetRequest.setDispositionDetRequests(getDispositionlist(skillSetDetails));
                String agentDet = String.valueOf(obj[9]);
                if (agentDet != null) {
                    userDetRequest.setAgent(agentDet);
                    String[] arrAgent = agentDet.split("\\,");
                    List<AgentDetail> agentDetailList = new ArrayList<>();
                    for (String userId : arrAgent) {
                        List<Object[]> agentDetObjList = userManagementDao.getAgentDetail(userId);
                        if (agentDetObjList != null && !agentDetObjList.isEmpty())
                            for (Object[] agentObj : agentDetObjList) {
                                AgentDetail agentDetail = new AgentDetail();
                                agentDetail.setFirstName(String.valueOf(agentObj[0]));
                                agentDetail.setLastName(String.valueOf(agentObj[1]));
                                agentDetail.setUserId(String.valueOf(agentObj[2]));
                                agentDetailList.add(agentDetail);
                            }
                    }
                    userDetRequest.setAgentDetails(agentDetailList);
                }
                userDetRequest.setUserGroup(String.valueOf(obj[10]));
                userDetRequest.setStatus(String.valueOf(obj[11]));
                userDetRequest.setTenantId(String.valueOf(obj[12]));
                userDetList.add(userDetRequest);
                logger.debug("user Details :" + userDetRequest.toString());
            }
        }
        return userDetList;
    }


    public List<String> getDispositionlist(List<SkillSetDetail> skillSetDetails) {
        return skillSetDetails.stream()
                .map(skillset -> userManagementDao.getDisposition(skillset.getSkillSetName())).distinct().collect(Collectors.toList());
    }

    @Override
    public ResponseEntity<GenericResponse> userProfile(MultipartFile profile, String userId) {
        GenericResponse genericResponse = new GenericResponse();
        final List<String> ALLOWED_MIME_TYPES = Arrays.asList("image/png", "image/jpeg", "image/jpg");
        final List<String> ALLOWED_EXTENSIONS = Arrays.asList("png", "jpg", "jpeg");
        final long MAX_FILE_SIZE = 2 * 1024 * 1024;
        final long MAX_HIGH_QUALITY_SIZE = 5 * 1024 * 1024;
        try {
            if (profile.isEmpty()) {
                return createErrorResponse(400, "File is empty");
            }
            String mimeType = profile.getContentType();
            if (mimeType == null || !ALLOWED_MIME_TYPES.contains(mimeType)) {
                return createErrorResponse(400, "Invalid file format. Allowed: PNG, JPEG, JPG, GIF, WEBP.");
            }
            String fileExtension = FilenameUtils.getExtension(profile.getOriginalFilename()).toLowerCase();
            if (!ALLOWED_EXTENSIONS.contains(fileExtension)) {
                return createErrorResponse(400, "Invalid file extension.");
            }
            long fileSize = profile.getSize();
            if (fileSize > MAX_HIGH_QUALITY_SIZE) {
                return createErrorResponse(400, "File size exceeds the 5MB high-quality limit.");
            } else if (fileSize > MAX_FILE_SIZE) {
                return createErrorResponse(400, "File is too large. Standard max size is 2MB.");
            }
            if (!isValidImage(profile)) {
                return createErrorResponse(400, "Invalid file content. Possible script detected.");
            }
            if (userManagementDao.userProfile(profile, userId)) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Success");
                genericResponse.setMessage("User Profile Image is Upload Successfully : " + profile.getOriginalFilename());
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("User Profile Image is not Upload, Check the file");
            }
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::agentDetList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("User Profile Image is not Upload, Check the file");
        }
        return new ResponseEntity<>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    private boolean isValidImage(MultipartFile file) throws IOException {
        byte[] fileBytes = file.getBytes();
        if (fileBytes.length < 4) return false;

        // Common image file signatures (Magic Bytes Check)
        return (fileBytes[0] == (byte) 0xFF && fileBytes[1] == (byte) 0xD8 && fileBytes[2] == (byte) 0xFF) ||  // JPEG
                (fileBytes[0] == (byte) 0x89 && fileBytes[1] == (byte) 0x50 && fileBytes[2] == (byte) 0x4E) ||  // PNG
                (fileBytes[0] == (byte) 0x47 && fileBytes[1] == (byte) 0x49 && fileBytes[2] == (byte) 0x46);    // GIF
    }

    private ResponseEntity<GenericResponse> createErrorResponse(int status, String message) {
        GenericResponse response = new GenericResponse();
        response.setStatus(status);
        response.setValue("Failed");
        response.setMessage(message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @Override
    public byte[] getUserProfileImage(String userId) {
        return userManagementDao.getUserProfileImage(userId);
    }

    public AgentStateRequest getAgentStatus(String loginId) {
        return userManagementDao.getAgentStatus(loginId);
    }

    @Override
    public ResponseEntity<GenericResponse> getAgentDetail() {

        GenericResponse genericResponse = new GenericResponse();
        List<UserManagementDetRequest> agentDetList = null;
        try {
            agentDetList = getAgentDetList();
            genericResponse.setStatus(200);
            genericResponse.setValue(agentDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::agentDetList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }
    
    
   

    @Override
    public List<UserManagementDetRequest> getAgentDetList() throws Exception {
        List<UserManagementDetRequest> userDetList;
        userDetList = new ArrayList<>();
        List<Object[]> userDetObjList = userManagementDao.getAgentDetail();
        if (userDetObjList != null && !userDetObjList.isEmpty()) {
            for (Object[] obj : userDetObjList) {
                UserManagementDetRequest agentDetRequest = new UserManagementDetRequest();
                agentDetRequest.setUserKey(String.valueOf(obj[0]));
                agentDetRequest.setFirstName(String.valueOf(obj[1]));
                agentDetRequest.setLastName(String.valueOf(obj[2]));
                agentDetRequest.setUserId(String.valueOf(obj[3]));
                agentDetRequest.setTenantId(String.valueOf(obj[4]));

                userDetList.add(agentDetRequest);
                logger.debug("Agent Details :" + agentDetRequest.toString());
            }
        }
        return userDetList;
    }

    @Override
    public String getUserGroupType(String usergroupName) {
        return userManagementDao.getUserGroupType(usergroupName);
    }

    @Override
    public ResponseEntity<GenericResponse> getAgentMapSupDetail(String supervisor) {

        GenericResponse genericResponse = new GenericResponse();
        List<AgentStateRequest> agentDetList = new ArrayList<>();
        try {
//            agentService.agentStatusForWebSocket(supervisor,null,null);
            agentDetList = getAgentMapSupDetList(supervisor);
            genericResponse.setStatus(200);
            genericResponse.setValue(agentDetList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::agentDetList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    @Override
    public List<AgentStateRequest> getAgentMapSupDetList(String supervisor) throws Exception {
        List<AgentStateRequest> agentStateRequests = new ArrayList<>();
        List<Object[]> userDetObjList = userManagementDao.getAgentDetailsMapSup(supervisor);

        HashSet<String> mappedAgentLoginIds = new HashSet<>();
        if (userDetObjList != null && !userDetObjList.isEmpty()) {
            for (Object[] obj : userDetObjList) {
                //a.agentName, a.loginId, a.pbxExt, a.type, a.channel, a.skillsetName, a.status, a.currentStatus
                AgentStateRequest request = new AgentStateRequest();
                // [agentName], [loginId], [pbxExt], [type], [channel], [skillsetName], [status], [currentStatus], [queueId], [campaignId]
                request.setSupervisorName(supervisor);
                request.setAgentName(String.valueOf(obj[0]));
                request.setLoginId(String.valueOf(obj[1]));
                mappedAgentLoginIds.add(String.valueOf(obj[1]));
                String pbxExt = String.valueOf(obj[2]);
                request.setPbxExt(pbxExt);
                request.setType(String.valueOf(obj[3]));
                request.setUserGroup(userManagementDao.getUserGroupName(pbxExt));
                request.setSkillSetDetailList(getSkillsetList(pbxExt));
                request.setChannel(String.valueOf(obj[4]));

                StringBuilder stringBuilder = new StringBuilder();
                List<SkillSetDetail> skillSetDetails = getSkillsetList(pbxExt);
                for (SkillSetDetail name : skillSetDetails) {
                    if (stringBuilder.length() > 0) {
                        stringBuilder.append(", ");
                    }
                    stringBuilder.append(name.getSkillSetName());
                }

                request.setAgentQueueCampaign(getAgentQueueCampaignsBasedonPbxExt(pbxExt));
                request.setSkillset(stringBuilder.toString());
                request.setSkillset(String.valueOf(obj[5]));
                String status = String.valueOf(obj[6]);
                String currStatus = String.valueOf(obj[7]);
                String queueId = String.valueOf(obj[8]);
                String campaignId = String.valueOf(obj[9]);
                String inputDate = String.valueOf(obj[10]);
//                logger.info("Input Time ;:" +inputDate);
//                DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSSS");
//                DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
//                LocalDateTime dateTime = LocalDateTime.parse(inputDate, inputFormatter);
//                String outputDate = dateTime.format(outputFormatter);
                request.setCurrTimeStamp(inputDate);
                request.setQueueId(queueId);
                logger.debug("campaign id ; " + campaignId);
                if (String.valueOf(obj[3]).equalsIgnoreCase("OutBound") && campaignId != null && !campaignId.isEmpty()) {
                    try {
                        AgentCampaignDetRequest campaignAgentState = getCampaignAgentState(campaignId);
                        request.setCampaignAgentState(campaignAgentState);
                    } catch (Exception e) {
                        logger.error("Error on getCampaignAgentState " + e.getMessage());
                    }
                } else {
                    request.setCampaignAgentState(null);
                }
                if (status.equalsIgnoreCase("login") || status.equalsIgnoreCase("logout")) {
                    request.setAgentStatus(status);
                } else {
                    request.setAgentStatus(currStatus);
                }
                agentStateRequests.add(request);
                logger.debug("Agent Details :" + request.toString());
            }
            List<String> getAgentForSupervisor = userManagementDao.getAgentForSupervisor(supervisor);
            List<String> agentsNotMapped = new ArrayList<>();

            for (String loginId : getAgentForSupervisor) {
                if (!mappedAgentLoginIds.contains(loginId)) {
                    agentsNotMapped.add(loginId);
                }
            }
            for (String id : agentsNotMapped) {
                AgentStateRequest agentStateRequest = getAgentsNotMapped(id);
                agentStateRequests.add(agentStateRequest);
            }
        } else {
            logger.info("No Agent Login In Desktop Screen");
            List<String> getAgentForSupervisor = userManagementDao.getAgentForSupervisor(supervisor);
            for (String id : getAgentForSupervisor) {
                AgentStateRequest agentStateRequest = getAgentsNotMapped(id);
                agentStateRequests.add(agentStateRequest);
            }
        }
        return agentStateRequests;
    }

    private List<AgentCampaignDetRequest> getAgentQueueCampaignsBasedonPbxExt(String pbxExt) {
        return removeDuplicateCampaignIds(agentService.getCampaignDetListForAgent(pbxExt, pbxExt));
    }

    public List<AgentCampaignDetRequest> removeDuplicateCampaignIds(List<AgentCampaignDetRequest> campaignDetList) {

        Map<String, AgentCampaignDetRequest> uniqueMap = campaignDetList.stream()
                .collect(Collectors.toMap(
                        AgentCampaignDetRequest::getCampaignId,
                        campaignDetRequest -> campaignDetRequest,
                        (existing, replacement) -> existing
                ));
        return new ArrayList<>(uniqueMap.values());
    }

    private AgentStateRequest getAgentsNotMapped(String id) {
        try {
            logger.info("User Id : " + id);
            Object[] obj = userManagementDao.getTopAgentRecord(id);
            if (obj != null && obj.length > 0) {
                AgentStateRequest request = new AgentStateRequest();
                request.setAgentName(String.valueOf(obj[0]) + " " + String.valueOf(obj[1]));
                request.setLoginId(String.valueOf(obj[2]));
                String pbxExt = String.valueOf(obj[3]);
                request.setPbxExt(pbxExt);
                String userGroup = String.valueOf(obj[4]);
                request.setType(getUserGroupType(userGroup));
                request.setUserGroup(userGroup);
                List<SkillSetDetail> skillSetDetails = getSkillsetList(pbxExt);
                request.setSkillSetDetailList(skillSetDetails);
                request.setChannel("Voice");
                StringBuilder skillSetNames = new StringBuilder();
                for (SkillSetDetail skill : skillSetDetails) {
                    if (skillSetNames.length() > 0) {
                        skillSetNames.append(" ");
                    }
                    skillSetNames.append(skill.getSkillSetName());
                }
                request.setSkillset(skillSetNames.toString());
                request.setQueueId("");
                request.setCampaignAgentState(null);
                request.setAgentStatus("logout");
                return request;
            } else {
                return new AgentStateRequest();
            }
        } catch (Exception e) {
            logger.error("Error on getAgentsNotMapped while getting agent details: " + id, e);
            return new AgentStateRequest();
        }
    }


    public AgentCampaignDetRequest getCampaignAgentState(String campaignId) {
        AgentCampaignDetRequest agentCampaignDetRequest = new AgentCampaignDetRequest();
        try {
            Object[] obj = (Object[]) userManagementDao.getCampaignAgentState(campaignId);
            if (obj != null && obj.length >= 4) {
                agentCampaignDetRequest.setCampaignId(String.valueOf(obj[0]));
                agentCampaignDetRequest.setCampaignName(String.valueOf(obj[1]));
                String queueId = String.valueOf(obj[2]);
                agentCampaignDetRequest.setVdnQueueId(queueId);
                agentCampaignDetRequest.setDisId(CommonUtil.nullRemove(String.valueOf(obj[0])));
                QueueDetails queueDetails = agentDao.getQueueNameDet(queueId);
                String queueName = queueDetails.getSkillName();
                if (queueName == null || queueName.equalsIgnoreCase("null") || queueName.isEmpty()) {
                    agentCampaignDetRequest.setQueueName("Basic Queue");
                } else {
                    agentCampaignDetRequest.setQueueName(CommonUtil.nullRemove(queueDetails.getSkillName()));
                }

                String acwSec = String.valueOf(queueDetails.getForceACWSec());
                if (acwSec == null || acwSec.equalsIgnoreCase("null") || acwSec.isEmpty()) {
                    agentCampaignDetRequest.setACWSec("0");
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
                    agentCampaignDetRequest.setForceAnswerSec("0");

                } else {
                    agentCampaignDetRequest.setForceAnswerSec(forceAnswerSec);
                }
            } else {
                return new AgentCampaignDetRequest();
            }
        } catch (Exception e) {
            logger.error("Error occurred in getCampaignAgentState: " + e.getMessage(), e);
        }
        return agentCampaignDetRequest;
    }


    @Override
    public ResponseEntity<GenericResponse> updateAgentDetails(AgentStateRequest request) {
        GenericResponse genericResponse = new GenericResponse();
        boolean isUpdated = false;
        try {
            String supervisor = request.getSupervisorName();

            String message = null;


            String tenantId = request.getTenantId();
            if(tenantId == null){
                tenantId = TenantContext.getTenantId();
                request.setTenantId(tenantId);
            }

            logger.info("updateAgentDetails  : " + request.toString());
            String status = agentService.getLeastStatus(request.getPbxExt());
            if (!status.equalsIgnoreCase(request.getAgentStatus())) {
                logger.info("On Status of agent and to change {} {}",status,request.getAgentStatus());
                AgentSocketRequest agentSocketRequest = new AgentSocketRequest();
                agentSocketRequest.setStatus(request.getAgentStatus());
                agentSocketRequest.setAgentId(request.getLoginId());
                agentSocketRequest.setReason(null);
                agentSocketRequest.setPbxExt(request.getPbxExt());
                agentSocketRequest.setType(request.getType());
                agentSocketRequest.setCurrTimeStamp(LocalDateTime.now().toString());
                agentSocketRequest.setTenantId(request.getTenantId());
                message = "Hi , Supervisor " + supervisor + ", has changed your status to " + request.getAgentStatus() + ".";
//                        + " and change your type as " + request.getType() + " login in this campaign : " + request.getCampaignAgentState().getCampaignName() + ".";
                try {
                    agentService.userNotificationListener(request.getLoginId(), message,tenantId);
                }catch(Exception e){
                    logger.info("Error on userNotificationListener "+e.getMessage());
                }


                try {
                    agentService.sendAgentStatusOnly(request.getLoginId(), agentSocketRequest);
                }catch(Exception e){
                    logger.info("Error on sendAgentStatusOnly "+e.getMessage());
                }

            } else {
                if ("Outbound".equalsIgnoreCase(request.getType())
                        && request.getCampaignAgentState() != null
                        && request.getCampaignAgentState().getCampaignName() != null) {

                    message = "Hi , Supervisor " + supervisor + ", has changed your status to " + request.getAgentStatus() + " and change your type as " + request.getType() + " login in this campaign : " + request.getCampaignAgentState().getCampaignName() + ".";

                } else {
                    message = "Hi, Supervisor " + supervisor + ", has changed your status to " + request.getAgentStatus()
                            + " and changed your type to " + request.getType() + ".";
                }



                agentService.userNotificationListener(request.getLoginId(), message,tenantId);
            }

            agentService.agentStatusForWebSocket(request.getLoginId(), message, request);


            isUpdated = userManagementDao.updateAgentDetails(request);
            if (isUpdated) {
                genericResponse.setStatus(200);
                genericResponse.setValue("Agent Detail Updated Successfully : " + request.getPbxExt());
                genericResponse.setMessage("Success");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("No data Found");
            }
        } catch (
                Exception e) {
            logger.error("Error in UserManagementServiceImpl::agentDetList " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new

                GenericResponse(genericResponse), HttpStatus.OK);
    }

    private String getAgentLiveStatus(String pbxExt) {
        Optional<AgentLiveStatus> status;
        String currentStatus = null;
        try {
            status = userManagementDao.getAgentLiveStatus(pbxExt);
            String value = status.get().getAgentStatus();
            if (status.get().getPauseStatus().equalsIgnoreCase("1")) {
                currentStatus = "Not Ready";
            } else if (status.get().getPauseStatus().equalsIgnoreCase("0") && value.equalsIgnoreCase("1")) {
                currentStatus = "Ready";
            } else if (value.equalsIgnoreCase("1")) {
                currentStatus = "Logged In";
            } else if (value.equalsIgnoreCase("5")) {
                currentStatus = "Logged Out";
            } else if (value.equalsIgnoreCase("2")) {
                currentStatus = "On Call";
            } else {
                currentStatus = "";
            }
        } catch (Exception e) {
            logger.info("Error while getting getAgentLiveStatus " + e);
        }
        return currentStatus;
    }


    @Override
    public ResponseEntity<GenericResponse> getAvailAgents() {

        GenericResponse genericResponse = new GenericResponse();
        List<AvailAgentDetail> availAgentList = null;
        try {
            availAgentList = getAvailAgentList();
            genericResponse.setStatus(200);
            genericResponse.setValue(availAgentList);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error in UserManagementServiceImpl::get Avail Agent " + str.toString());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    public List<AvailAgentDetail> getAvailAgentList() {
        List<AvailAgentDetail> availAgentList;
        availAgentList = new ArrayList<>();
        List<Object[]> agentObjList = userManagementDao.getAvailAgent();
        if (agentObjList != null && !agentObjList.isEmpty()) {

            for (Object[] obj : agentObjList) {
                AvailAgentDetail agentDetail = new AvailAgentDetail();
                agentDetail.setFirstName(String.valueOf(obj[0]));
                agentDetail.setLastName(String.valueOf(obj[1]));
                agentDetail.setUserId(String.valueOf(obj[2]));
                agentDetail.setAgent(String.valueOf(obj[3]));
                availAgentList.add(agentDetail);
            }
            logger.info("Available Details :" + availAgentList.toString());
        }
        return availAgentList;
    }

    @Override
    public ResponseEntity<GenericResponse> getRoleDetail() {

        GenericResponse genericResponse = new GenericResponse();
        List<Map<String, String>> availRoles = null;
        try {
            availRoles = getAvailRole();
            genericResponse.setStatus(200);
            genericResponse.setValue(availRoles);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error in UserManagementServiceImpl::get role detail " + str.toString());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    private List<Map<String, String>> getAvailRole() {
        Map<String, String> rolemap = null;
        List<Map<String, String>> rolesMapList = new ArrayList<>();
        try {

            List<Object[]> roleDetails = userManagementDao.getRoleDetail();
            if (roleDetails != null && !roleDetails.isEmpty()) {
                for (Object[] obj : roleDetails) {
                    rolemap = new HashMap<>();
                    rolemap.put("role_id", String.valueOf(obj[0]));
                    rolemap.put("role", String.valueOf(obj[1]));
                    rolesMapList.add(rolemap);
                }
            }
            logger.info("Roles Map List :" + rolesMapList.toString());
        } catch (Exception e) {
            e.printStackTrace();
        }
        return rolesMapList;
    }

    @Override
    public ResponseEntity<GenericResponse> validateUserId(UserManagementDetRequest userDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = userManagementDao.validateUserId(userDetRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::Validate User Id " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(true);
            genericResponse.setMessage("Error occured Validating Details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> validateUserExtn(UserManagementDetRequest userDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = userManagementDao.validateUserExtn(userDetRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::Validate User Extn " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(true);
            genericResponse.setMessage("Error occured Validating Details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> validateUserEmail(UserManagementDetRequest userDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = userManagementDao.validateUserEmail(userDetRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::Validate User Email " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(true);
            genericResponse.setMessage("Error occured Validating User Email");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> validateUserPhone(UserManagementDetRequest userDetRequest) {
        GenericResponse genericResponse = new GenericResponse();
        try {
            boolean isValidated = userManagementDao.validateUserPhone(userDetRequest);
            genericResponse.setStatus(200);
            genericResponse.setValue(isValidated);
            genericResponse.setMessage("Validation done");
        } catch (Exception e) {
            logger.error("Error in CampaignServiceImpl::Validate User phone " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(true);
            genericResponse.setMessage("Error occured Validating Details");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<GenericResponse> getAgentRealTimeDashboard() {

        GenericResponse genericResponse = new GenericResponse();
        List<AgentRealTimeDashboard> agentRTdetailReq = null;
        try {
            agentRTdetailReq = agentRTdetails();
            genericResponse.setStatus(200);
            genericResponse.setValue(agentRTdetailReq);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::getUserDetail " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public FeatureResponse getFeatures() {
        return userManagementDao.getFeature();
    }

    //    public List<AgentRealTimeDashboard> agentRTdetails() throws Exception {
//		List<AgentRealTimeDashboard> listAgentRT=null;
//		try {
//			listAgentRT = new ArrayList<>();
//			boolean isLogin=false;
//			SimpleDateFormat sdf=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
//			List<Object[]> agentRTObjList = userManagementDao.getRTAgentDetail();
//			if (agentRTObjList != null && !agentRTObjList.isEmpty()) {
//				for (Object[] obj : agentRTObjList) {
//					AgentRealTimeDashboard agentRTDet= new AgentRealTimeDashboard();
//					agentRTDet.setUserId(String.valueOf(obj[0]));
//					agentRTDet.setCurrentStatus(String.valueOf(obj[1]));
//					agentRTDet.setDevice(String.valueOf(obj[2]));
//					isLogin=(boolean)obj[3];
//					agentRTDet.setLogin(isLogin);
//					String recUpdateTime=String.valueOf(obj[4]);
//					String loginTime=String.valueOf(obj[5]);
//					Date dtloginTime=sdf.parse(loginTime);
//					if(isLogin) {
//						agentRTDet.setActiveloginDuration(getDuration(dtloginTime));
//					}else {
//						agentRTDet.setActiveloginDuration("NA");
//					}
//					Date updateTime=sdf.parse(recUpdateTime);
//					agentRTDet.setCurrentDuration(getDuration(updateTime));
//					agentRTDet.setLastLogoutTime(String.valueOf(obj[6]));
//					listAgentRT.add(agentRTDet);
//					agentRTDet.setShortBreak("0");
//					agentRTDet.setAftercallwork("0");
//					agentRTDet.setNotready("0");
//				}
//				logger.info("Available Details :" + listAgentRT.toString());
//			}
//		}catch(Exception e) {
//			StringWriter str = new StringWriter();
//			e.printStackTrace(new PrintWriter(str));
//			logger.error("Error in UserManagementServiceImpl::agentRT detail " + str.toString());
//		}
//		return listAgentRT;
//	}
    public List<AgentRealTimeDashboard> agentRTdetails() throws Exception {
        List<AgentRealTimeDashboard> listAgentRT = null;
        try {
            listAgentRT = new ArrayList<>();
            boolean isLogin = false;
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
            List<Object[]> agentRTObjList = userManagementDao.getRTAgentDetail();
            if (agentRTObjList != null && !agentRTObjList.isEmpty()) {
                for (Object[] obj : agentRTObjList) {
                    AgentRealTimeDashboard agentRTDet = new AgentRealTimeDashboard();
                    agentRTDet.setUserId(String.valueOf(obj[0]));
                    agentRTDet.setCurrentStatus(String.valueOf(obj[1]));
                    agentRTDet.setDevice(String.valueOf(obj[2]));
                    isLogin = (boolean) obj[3];
                    agentRTDet.setLogin(isLogin);
                    String recUpdateTime = String.valueOf(obj[4]);
                    String loginTime = String.valueOf(obj[5]);
                    Date dtloginTime = sdf.parse(loginTime);
                    agentRTDet.setLoginTime(String.valueOf(obj[5]));
                    if (isLogin) {
                        agentRTDet.setActiveloginDuration(getDuration(dtloginTime));
                    } else {
                        agentRTDet.setActiveloginDuration("NA");
                    }
                    Date updateTime = sdf.parse(recUpdateTime);
                    agentRTDet.setCurrentDuration(getDuration(updateTime));
                    agentRTDet.setLastLogoutTime(String.valueOf(obj[6]));

                    listAgentRT.add(agentRTDet);

                    /** Currently setting this value as Static, Once the API is ready, it needs to be changed to dynamic */
                    agentRTDet.setShortBreak("30");
                    agentRTDet.setAftercallwork("30");
                    agentRTDet.setNotready("0");
                    agentRTDet.setAvgHandlingTime("0");
                    agentRTDet.setAvgTalkTime("0");
                    agentRTDet.setCallsAbondend("0");
                    agentRTDet.setCallsAnswered("0");
                    agentRTDet.setCallsOffered("0");
                    agentRTDet.setStaffTime("0");
                    agentRTDet.setCampiagnSkillset("0");

                }
                logger.info("Available Details :" + listAgentRT.toString());
//            for (Object[] obj : agentRTObjList) {
//                AgentRealTimeDashboard agentRTDet= new AgentRealTimeDashboard();
//                agentRTDet.setUserId(String.valueOf(obj[0]));
//                agentRTDet.setCurrentStatus((String.valueOf(obj[1])));
//                agentRTDet.setDevice(String.valueOf(obj[2]));
//                isLogin=(boolean)obj[3];
//                agentRTDet.setLogin(isLogin);
//                String recUpdateTime=String.valueOf(obj[4]);
//                String loginTime=String.valueOf(obj[5]);
//                Date dtloginTime=sdf.parse(loginTime);
//                agentRTDet.setLoginTime(String.valueOf(obj[5]));
//                if(isLogin) {
//                    agentRTDet.setActiveloginDuration(getDuration(dtloginTime));
//                }else {
//                    agentRTDet.setActiveloginDuration("NA");
//                }
//                Date updateTime=sdf.parse(recUpdateTime);
//                agentRTDet.setCurrentDuration(getDuration(updateTime));
//                agentRTDet.setLastLogoutTime(String.valueOf(obj[6]));
//
//                listAgentRT.add(agentRTDet);
//
//                /** Currently setting this value as Static, Once the API is ready, it needs to be changed to dynamic */
//                agentRTDet.setShortBreak("30");
//                agentRTDet.setAftercallwork("30");
//                agentRTDet.setNotready("0");
//            }
//            logger.info("Available Details :" + listAgentRT.toString());
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error in UserManagementServiceImpl::agentRT detail " + str.toString());
        }
        return listAgentRT;
    }


    private String getDuration(Date date) {
        String remDuration = null;
        try {
            long lngCurrTime = System.currentTimeMillis();
            long lngupdTime = date.getTime();
            long remainngDurationinMillis = lngCurrTime - lngupdTime;
            long longdiffinSec = TimeUnit.MILLISECONDS.toSeconds(remainngDurationinMillis);
            int intRemDuration = (int) longdiffinSec;
            int inthours = intRemDuration / 3600;
            int intminutes = (intRemDuration % 3600) / 60;
            int intseconds = intRemDuration % 60;

            remDuration = getWholeValue(inthours) + ":" + getWholeValue(intminutes) + ":" + getWholeValue(intseconds);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error in UserManagementServiceImpl::agentRT detail " + str.toString());
        }
        return remDuration;
    }

    private String getWholeValue(int data) {
        return data > 9 ? String.valueOf(data) : "0" + String.valueOf(data);
    }



    @Override
    public ResponseEntity<GenericResponse> insertTenantInfo(TenantRequest request) {
        logger.info("On Create TenantId Value  {} ",request.toString());
        GenericResponse genericResponse = new GenericResponse();
        try {
            userManagementDao.createTenantInfo(request);
            request.setCreated_date(LocalDateTime.now().toString());
            genericResponse.setStatus(200);
            genericResponse.setValue(request);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::create TenantInfo " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue(request);
            genericResponse.setMessage("Error in UserManagementServiceImpl::create TenantInfo " + e.getMessage());
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @Override
    public List<Map<String, Object>> getFeaturesAll() {
        return userManagementDao.getAllFeatures();
    }
}
