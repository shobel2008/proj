package com.cognicx.ivx.dao.impl;


import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import java.math.BigInteger;
import java.net.*;
import java.security.PrivateKey;
import java.util.*;
import java.util.stream.Collectors;

import javax.annotation.PostConstruct;



import com.cognicx.ivx.Dto.AgentLiveStatus;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.constant.AgentQueryConstant;
import com.cognicx.ivx.model.SkillSetDetail;
import com.cognicx.ivx.response.FeatureResponse;
import com.cognicx.ivx.service.RedisService;
import com.cognicx.ivx.util.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import com.cognicx.ivx.util.FileDecryptor;
import com.cognicx.ivx.util.LicenseUtil;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.cognicx.ivx.Dto.UserDto;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.constant.CampaignQueryConstant;
import com.cognicx.ivx.constant.UserManagementQueryConstant;
import com.cognicx.ivx.dao.UserManagementDao;
import com.cognicx.ivx.model.Roles;
import org.springframework.web.multipart.MultipartFile;


@Repository("UserManagementDao")
@Transactional
public class UserManagementDaoImpl implements UserManagementDao {

    private static final Logger logger = LogManager.getLogger(UserManagementDaoImpl.class);

    @PersistenceContext(unitName = ApplicationConstant.FIRST_PERSISTENCE_UNIT_NAME)
    public EntityManager firstEntityManager;

    @Autowired
    private final LicenseUtil licenseUtil;

    @Autowired
    private final FileDecryptor fileDecryptor;

    @Autowired
    private RedisService redisService;

    @Value("${createAgent}")
    private String createAgent;

    @Value("${updateAgent}")
    private String updateAgent;


    public UserManagementDaoImpl(LicenseUtil licenseUtil, FileDecryptor fileDecryptor) {
        this.licenseUtil = licenseUtil;
        this.fileDecryptor = fileDecryptor;
    }


    @Override
    @Transactional
    public String createUser(UserManagementDetRequest userDetRequest) {

        String userKey = null;
        boolean isInserted;
        String tenantId = TenantContext.getTenantId(); 

        int insertVal;
        try {
            int idValue = getUserKey();
            if (idValue > 9)
                userKey = "U_" + String.valueOf(idValue);
            else
                userKey = "U_0" + String.valueOf(idValue);
            logger.info("UserKey : " + userKey);

            userDetRequest.setUserKey(userKey);
            userDetRequest.setTenantId(tenantId);


            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.INSERT_USER_DET);
            queryObj.setParameter("userKey", userKey);
            userDetRequest.setUserKey(userKey);
            queryObj.setParameter("FirstName", userDetRequest.getFirstName());
            queryObj.setParameter("LastName", userDetRequest.getLastName());
            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
            queryObj.setParameter("UserId", userDetRequest.getUserId());
            PrivateKey privateKey = Encryption.loadPrivateKeyFromFile("key_pvt");
            String newPass = Encryption.decrypt(userDetRequest.getPassword(), privateKey);
            queryObj.setParameter("UserPassword", new BCryptPasswordEncoder().encode(newPass));
            queryObj.setParameter("UserRole", userDetRequest.getRole());
            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
            queryObj.setParameter("Agent", userDetRequest.getAgent());
            queryObj.setParameter("userGroup", userDetRequest.getUserGroup());
            queryObj.setParameter("status", "ACTIVE");
            queryObj.setParameter("tenantId", tenantId);

//            queryObj.setParameter("userKey", userKey);
            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                if (userDetRequest.getRole() != null && userDetRequest.getRole().equalsIgnoreCase("Agent")) {
                    boolean success = createPbxExtinAsterisk(userDetRequest.getPbxExtn(),tenantId);
                    if (success && createSkillSetforAgent(userDetRequest)) {
//                        createSkillSetforAgent(userDetRequest)

                        Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.INSERT_AGENT_DET);
                        queryUserMapObj.setParameter("Agent", userDetRequest.getUserId());
                        queryUserMapObj.setParameter("tenantId", tenantId);
                        queryUserMapObj.executeUpdate();
                        

                        setSkillsetDetails(userDetRequest.getSkillSetDetails());


                        try {
                            logger.info("Response from redis user has been created or not on agent creation; " + redisService.createUser(userDetRequest));
                        } catch (Exception e) {
                            logger.info("Error on creating user on redis : " + e.getMessage());
                        }

//                            String skillset = userDetRequest.getSkillSet();
                    } else {
                        logger.info("Pbx Ext is not created for Agent");

                    }
                } else if (userDetRequest.getRole() != null && userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
                    boolean success = createPbxExtinAsterisk(userDetRequest.getPbxExtn(),tenantId);
                    if (success && createSkillSetforAgent(userDetRequest)) {
                        String agentDetails = userDetRequest.getAgent();
                        String[] agentDetArr = agentDetails.split("\\,");
                        for (String agentID : agentDetArr) {
                            Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET);
                            queryUserMapObj.setParameter("Agent", agentID);
                            queryUserMapObj.setParameter("tenantId", tenantId);
                            queryUserMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                            queryUserMapObj.executeUpdate();
                        }
                        setSkillsetDetails(userDetRequest.getSkillSetDetails());
                        try {
                            logger.info("Response from redis user has been created or not on supervisor creation; " + redisService.createUser(userDetRequest));
                        } catch (Exception e) {
                            logger.info("Error on creating user on redis : " + e.getMessage());
                        }
                    } else {
                        logger.info("Pbx Ext is not created for Supervisor");
                    }
                }
                return userKey;
            }
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::createuser" + e);
            return null;
        }
        return null;
    }

    @Transactional
    private String getStrategy(SkillSetDetail skillSetDetail) {
        String strategy = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT TOP 1 strategy FROM ivx.queue_Skillset WHERE queue_name = :id and TenantId=:tenantId");
            queryObj.setParameter("id", skillSetDetail.getSkillSetName());
            queryObj.setParameter("tenantId", tenantId);

            Object objResult = queryObj.getSingleResult();
            strategy = String.valueOf(objResult);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in YourDaoClass::getStrategy - " + str.toString());
        }

        return strategy;
    }


    @Transactional
    private String getActionSequence() {
        String seq = null;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTIONID_SEQUENCE);
            Object objResult = queryObj.getSingleResult();
//            queryObj.setParameter("tenantId", tenantId);

            seq = String.valueOf(objResult);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in UserManagementDaoImpl::getActionSequence" + str.toString());
        }

        return seq;
    }

    /*
     * public boolean createSkillSetforAgent(UserManagementDetRequest
     * userDetRequest) { int insertValue = 0; boolean isCreated = false; try { Query
     * queryObj = firstEntityManager.
     * createNativeQuery("INSERT INTO ivx.[agent_skillset_mapping] ([SkillSet],[Proficency],[QueueId],[Agent],[PbxExt],actionId,forceACWSec)VALUES (:SkillSet,:Proficency,:QueueId,:Agent,:PbxExt,:actionId,:forceACWSec)"
     * ); for (SkillSetDetail skillSetDetail : userDetRequest.getSkillSetDetails())
     * { queryObj.setParameter("SkillSet", skillSetDetail.getSkillSetName());
     * queryObj.setParameter("Proficency", skillSetDetail.getProficiency());
     * queryObj.setParameter("QueueId", skillSetDetail.getQueueId());
     * queryObj.setParameter("Agent", userDetRequest.getUserId());
     * queryObj.setParameter("PbxExt", userDetRequest.getPbxExtn());
     * queryObj.setParameter("actionId", getActionSequence());
     * queryObj.setParameter("forceACWSec",
     * getSkilsetACW(skillSetDetail.getSkillSetName())); insertValue =
     * queryObj.executeUpdate(); if (insertValue > 0) { isCreated = true; } } }
     * catch (Exception e) {
     * logger.error("Error occured in UserManagementDaoImpl::createSkillSetforAgent"
     * + e); isCreated = false; } return isCreated; }
     */

    public boolean createSkillSetforAgent(UserManagementDetRequest userDetRequest) {
        int insertValue = 0;
        boolean isCreated = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            for (SkillSetDetail skillSetDetail : userDetRequest.getSkillSetDetails()) {
                Query queryObj = firstEntityManager.createNativeQuery("INSERT INTO [ivx].[agent_skillset_mapping] ([SkillSet],[Proficency],[QueueId],[Agent],[PbxExt],actionId,rec_add_dt,isUpdated,TenantId)VALUES (:SkillSet,:Proficency,:QueueId,:Agent,:PbxExt,:actionId,GETDATE(),'0',:tenantId)");

                queryObj.setParameter("SkillSet", skillSetDetail.getSkillSetName());
                queryObj.setParameter("Proficency", skillSetDetail.getProficiency());
                queryObj.setParameter("QueueId", "N/A");
                queryObj.setParameter("Agent", userDetRequest.getUserId());
                queryObj.setParameter("PbxExt", userDetRequest.getPbxExtn());
                queryObj.setParameter("actionId", getActionSequence());
                queryObj.setParameter("tenantId", tenantId);

//                queryObj.setParameter("forceACWSec", getSkilsetACW(skillSetDetail.getSkillSetName()));
//                queryObj.setParameter("forceAnswerSec", getSkilsetAnswerValue(skillSetDetail.getSkillSetName()));
//                queryObj.setParameter("noAnswer", getSkilsetNoAnswer(skillSetDetail.getSkillSetName()));
                insertValue = queryObj.executeUpdate();
                if (insertValue > 0) {
                    isCreated = true;
                }
            }
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::createSkillSetforAgent" + e);
            isCreated = false;
        }
        return isCreated;
    }

    @Transactional
    public String getSkilsetAnswerValue(String skillSetName) {
        String forceAnswerValue = "0";
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT TOP 1 AutoAnswerValue from ivx.[skillset_det_new] where TenantId=:tenantId and skillName=:skillName");
            queryObj.setParameter("skillName", skillSetName);
            queryObj.setParameter("tenantId", tenantId);

            forceAnswerValue = (String) queryObj.getSingleResult();
            if (forceAnswerValue.isEmpty() || forceAnswerValue == null) {
                forceAnswerValue = "0";
            }
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::createSkillSetforAgent" + e);
            forceAnswerValue = "0";
        }

        return forceAnswerValue;
    }

    @Transactional
    public String getSkilsetNoAnswer(String skillSetName) {
        String forceAnswerValue = "0";
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT TOP 1 NoAnswer from ivx.[skillset_det_new] where TenantId=:tenantId and skillName=:skillName");
            queryObj.setParameter("skillName", skillSetName);
            queryObj.setParameter("tenantId", tenantId);

            forceAnswerValue = (String) queryObj.getSingleResult();
            if (forceAnswerValue.isEmpty() || forceAnswerValue == null) {
                forceAnswerValue = "0";
            }
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::createSkillSetforAgent" + e);
            forceAnswerValue = "0";
        }

        return forceAnswerValue;
    }

    @Transactional
    public String getSkilsetACW(String skillSetName) {
        String forceACWSec = "0";
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT TOP 1 forceACWSec from ivx.[skillset_det_new] where TenantId=:tenantId and skillName=:skillName");
            queryObj.setParameter("skillName", skillSetName);
            queryObj.setParameter("tenantId", tenantId);

            forceACWSec = (String) queryObj.getSingleResult();
            if (forceACWSec.isEmpty() || forceACWSec == null) {
                forceACWSec = "0";
            }
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::createSkillSetforAgent" + e);
            forceACWSec = "0";
        }

        return forceACWSec;
    }

    private boolean createPbxExtinAsterisk(String pbxExtn,String tenantId) {
        boolean status = false;
        String tenantName = getFeaturebyTenant(tenantId).getTenantName();
        String jsonPayload = "{\n" +
                "    \"extension\": \"" + pbxExtn + "\",\n" +
                "    \"password\": \"" + pbxExtn + "\",\n" +
                "    \"max_contacts\": \"" + 1 + "\",\n" +
                "    \"accountcode\": \"" + pbxExtn + "\",\n" +
                "    \"customer_code\": \"" + tenantName + "\",\n" +
                "    \"user_type\": \"" + "webrtc" + "\",\n" +
                "    \"default_ring_time\": \"" + "60" + "\",\n" +
                "    \"recording\": \"" + "y" + "\",\n" +
                "    \"intercom\": \"" + "y" + "\",\n" +
                "    \"outcall\": \"" + "y" + "\",\n" +
                "    \"inbound\": \"" + "y" + "\",\n" +
                "    \"dnd\": \"" + "n" + "\"\n" +
                "}";

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
//            String encodedUrl = URLEncoder.encode(createAgent, StandardCharsets.UTF_8.toString());
//            HttpPost httpPost = new HttpPost(encodedUrl);
//            RequestConfig requestConfig = RequestConfig.custom()
//                    .setConnectTimeout(5000)
//                    .setConnectionRequestTimeout(5000)
//                    .setSocketTimeout(5000)
//                    .build();
            //            httpPost.setConfig(requestConfig);
            HttpPost httpPost = new HttpPost(createAgent);
            httpPost.setHeader("Content-Type", "application/json");
//            httpPost.setConfig(requestConfig);
            StringEntity requestEntity = new StringEntity(jsonPayload);
            httpPost.setEntity(requestEntity);
            logger.info("Request : " + " URL : " + httpPost + " payload : " + requestEntity + " request payload : " + jsonPayload);
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();
                if (responseCode == 200) {
                    status = true;
                } else {
                    status = false;
                }
                logger.info("Response Status Code: " + response.getStatusLine().getStatusCode());
                if (responseEntity != null) {
                    String responseBody = EntityUtils.toString(responseEntity);
                    logger.info(responseBody);
                }
            } catch (Exception e) {
                StringWriter str = new StringWriter();
                e.printStackTrace(new PrintWriter(str));
                logger.error("Exception :" + str.toString());
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return status;
    }

    @Transactional
    public Integer getUserKey() {
        Integer maxVal = 0;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_USER_ID);
            queryObj.setParameter("tenantId", tenantId);

            maxVal = ((Number) queryObj.getSingleResult()).intValue();
            logger.info("Id-getUserKey" + maxVal);
        } catch (NoResultException e) {
            logger.info("No result found for getUserKey ");
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementDaoImpl::getUserKey", e);
            return 1;
        }

        return maxVal + 1;
    }

    @Transactional
    public int getNoOfUser() {
        int maxVal = 0;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_NO_USER);
            queryObj.setParameter("tenantId", tenantId);

            maxVal = ((Number) queryObj.getSingleResult()).intValue();
            logger.info("Id-getNoOfUser" + maxVal);
        } catch (NoResultException e) {
            logger.info("No result found for getNoOfUser ");
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementDaoImpl::getNoOfUser", e);
            return 1;
        }

        return maxVal;
    }

    @Override
    @Transactional
    public List<Object[]> getUserDetail() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_USER_DET);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getUserDetail" + e);
            return resultList;
        }

        return resultList;
    }

    @Override
    @Transactional
    public List<Object[]> getAgentDetail() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_AGENT_DET);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getAgentDetail" + e);
            return resultList;
        }

        return resultList;
    }
    
   

    @Override
    @Transactional
    public List<Object[]> getUserDetail(String userGroup) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_USER_DET_USERGROUP);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("groupName", userGroup);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getUserDetail" + e);
            return resultList;
        }

        return resultList;
    }

    public boolean updateSkillSetforAgent(UserManagementDetRequest userDetRequest) {
        int insertValue = 0;
        boolean isCreated = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
//            Query queryObj = firstEntityManager.createNativeQuery("Update ivx.[agent_skillset_mapping] ([SkillSet],[Proficency],[QueueId],[Agent],[PbxExt],actionId,forceACWSec,TenantId)VALUES (:SkillSet,:Proficency,:QueueId,:Agent,:PbxExt,:actionId,:forceACWSec,:TenantId)");
            Query queryObj = firstEntityManager.createNativeQuery("UPDATE ivx.[agent_skillset_mapping] SET [SkillSet] = :SkillSet, [Proficency] = :Proficency, [QueueId] = :QueueId, [Agent] = :Agent, [PbxExt] = :PbxExt,forceACWSec = :forceACWSec where TenantId=:tenantId and  actionId = :actionId");
            for (SkillSetDetail skillSetDetail : userDetRequest.getSkillSetDetails()) {
                queryObj.setParameter("actionId", skillSetDetail.getId());
                queryObj.setParameter("SkillSet", skillSetDetail.getSkillSetName());
                queryObj.setParameter("Proficency", skillSetDetail.getProficiency());
                queryObj.setParameter("QueueId", skillSetDetail.getQueueId());
                queryObj.setParameter("Agent", userDetRequest.getUserId());
                queryObj.setParameter("PbxExt", userDetRequest.getPbxExtn());
                //   queryObj.setParameter("actionId", skillSetDetail.getUserSkillsetId());
                queryObj.setParameter("forceACWSec", getSkilsetACW(skillSetDetail.getSkillSetName()));
                queryObj.setParameter("tenantId", tenantId);

                insertValue = queryObj.executeUpdate();
                if (insertValue > 0) {
                    isCreated = true;
                }
            }
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::createSkillSetforAgent" + e);
            isCreated = false;
        }
        return isCreated;
    }
//    @Override
//    public boolean updateUser(UserManagementDetRequest userDetRequest) throws Exception {
//        boolean isupdated;
//        int insertVal;
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_USER_DET);
//            //queryObj.setParameter("userKey", userDetRequest.getUserKey());
//            queryObj.setParameter("FirstName", userDetRequest.getFirstName());
//            queryObj.setParameter("LastName", userDetRequest.getLastName());
//            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
//            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
//            queryObj.setParameter("UserId", userDetRequest.getUserId());
////			queryObj.setParameter("UserPassword",userDetRequest.getPassword());
//            queryObj.setParameter("UserRole", userDetRequest.getRole());
//            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
//            queryObj.setParameter("Agent", userDetRequest.getAgent());
//            queryObj.setParameter("userGroup", userDetRequest.getUserGroup());
//            queryObj.setParameter("status", userDetRequest.getStatus());
//            insertVal = queryObj.executeUpdate();
//            logger.info("Update in the agent_Skillset_map : "+ updateSkillSetforAgent(userDetRequest));
//            logger.info("Updated in asterisk : "+updatePbxExtinAsterisk(userDetRequest.getPbxExtn()));
//            if (insertVal > 0) {
//                if (userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
//                    Query querySuperMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET_REMOVE_SUP);
//                    querySuperMapObj.setParameter("Supervisor", userDetRequest.getUserId());
//                    int removeresult = querySuperMapObj.executeUpdate();
//                    if (removeresult > 0) {
//                        String agentDetails = userDetRequest.getAgent();
//                        String[] agentDetArr = agentDetails.split("\\,");
//                        for (String agentID : agentDetArr) {
//                            Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET);
//                            queryUserMapObj.setParameter("Supervisor", userDetRequest.getUserId());
//                            queryUserMapObj.setParameter("Agent", agentID);
//                            queryUserMapObj.executeUpdate();
//                            logger.info("Updated Supervisor :" + userDetRequest.getUserId() + "for the Agent ID:" + agentID);
//                        }
//                    }
//                }
//                return true;
//            }
//
//        } catch (Exception e) {
//            logger.error("Error occured in UserManagementImpl::updateUser" + e);
//            return false;
//        }
//        return false;
//    }

    @Override
    @Transactional
    public boolean updateUser(UserManagementDetRequest userDetRequest) throws Exception {
        boolean isUserUpdated = false;
        String tenantId = TenantContext.getTenantId(); 

        int insertVal;
        try {
            userDetRequest.setTenantId(tenantId);
            try {
                UserManagementDetRequest existingUser = redisService.getUserByPbxExtn(userDetRequest.getPbxExtn());
                userDetRequest.setTenantId(tenantId);
                if (existingUser != null) {
                    // Preserve existing call data
                    if (existingUser.getAgentCallData() != null) {
                        userDetRequest.setAgentCallData(existingUser.getAgentCallData());
                        logger.info("Preserved existing AgentCallData for user: " + userDetRequest.getUserId());
                    } else {
                        initializeAgentCallData(userDetRequest);
                        logger.info("Initialized new AgentCallData for user: " + userDetRequest.getUserId());
                    }
                } else {
                    initializeAgentCallData(userDetRequest);
                    logger.info("No existing user in Redis, created new AgentCallData for: " + userDetRequest.getUserId());
                }
//                setSkillsetDetails(userDetRequest.getSkillSetDetails());
//                String redisResult = redisService.createUser(userDetRequest);
//                logger.info("Response from Redis user update: " + redisResult);
            } catch (Exception e) {
                logger.error("Error on updating user in Redis: " + e.getMessage(), e);
            }

            // Continue with database update
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_USER_DET);
            queryObj.setParameter("FirstName", userDetRequest.getFirstName());
            queryObj.setParameter("LastName", userDetRequest.getLastName());
            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
            queryObj.setParameter("UserId", userDetRequest.getUserId());
            queryObj.setParameter("UserRole", userDetRequest.getRole());
            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
            queryObj.setParameter("Agent", userDetRequest.getAgent());
            queryObj.setParameter("userGroup", userDetRequest.getUserGroup());
            queryObj.setParameter("status", userDetRequest.getStatus());
            queryObj.setParameter("tenantId", tenantId);

            insertVal = queryObj.executeUpdate();

            isUserUpdated = deleteUser(userDetRequest.getPbxExtn());
            if (isUserUpdated) {
                logger.info("Update in the agent_Skillset_map: " + createSkillSetforAgent(userDetRequest));
                logger.info("Updated in asterisk: " + updatePbxExtinAsterisk(userDetRequest.getPbxExtn(),tenantId));

                if (insertVal > 0) {
                    if (userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
                        Query querySuperMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET_REMOVE_SUP);
                        querySuperMapObj.setParameter("tenantId", tenantId);

                        querySuperMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                        int removeresult = querySuperMapObj.executeUpdate();
                        if (removeresult > 0) {
                            String agentDetails = userDetRequest.getAgent();
                            String[] agentDetArr = agentDetails.split("\\,");
                            for (String agentID : agentDetArr) {
                                Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET);
                                queryUserMapObj.setParameter("tenantId", tenantId);

                                queryUserMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                                queryUserMapObj.setParameter("Agent", agentID);
                                queryUserMapObj.executeUpdate();
                                logger.info("Updated Supervisor: " + userDetRequest.getUserId() + " for the Agent ID: " + agentID);
                            }
                        }
                    }
                    setSkillsetDetails(userDetRequest.getSkillSetDetails());
                    try {
                        logger.info("Response from redis user has been created or not on supervisor creation; " + redisService.createUser(userDetRequest));
                    } catch (Exception e) {
                        logger.info("Error on creating user on redis : " + e.getMessage());
                        return false;
                    }
                    return true;
                }
            }
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementImpl::updateUser", e);
            return false;
        }
        return false;
    }

    private void setSkillsetDetails(List<SkillSetDetail> skillSetDetails) {
        for (SkillSetDetail skillSetDetail : skillSetDetails) {
            skillSetDetail.setStrategy(getStrategy(skillSetDetail));

            String proficiency = skillSetDetail.getProficiency();
            int weight = 0;
            switch (proficiency.toLowerCase()) {
                case "excellent":
                    weight = 100;
                    break;
                case "good":
                    weight = 70;
                    break;
                case "fair":
                    weight = 40;
                    break;
                default:
                    weight = 0;
            }
            skillSetDetail.setWeight(String.valueOf(weight));

            logger.info("Skillset details : "+ skillSetDetail.toString());
        }

    }

    @Override
    @Transactional
    public boolean updateUserByPassword(UserManagementDetRequest userDetRequest) {
        boolean isUserUpdated = false;
        int insertVal;
        String tenantId = TenantContext.getTenantId(); 

        try {
            // Update user in Redis first
            try {
                // Get existing user data from Redis
                UserManagementDetRequest existingUser = redisService.getUserByPbxExtn(userDetRequest.getPbxExtn());

                userDetRequest.setTenantId(tenantId);
                if (existingUser != null) {
                    // Preserve existing call data
                    if (existingUser.getAgentCallData() != null) {
                        userDetRequest.setAgentCallData(existingUser.getAgentCallData());
                        logger.info("Preserved existing AgentCallData for user with password update: " + userDetRequest.getUserId());
                    } else {
                        // Initialize if not present
                        initializeAgentCallData(userDetRequest);
                        logger.info("Initialized new AgentCallData for user with password update: " + userDetRequest.getUserId());
                    }
                } else {
                    // No existing user in Redis, create new entry with default call data
                    initializeAgentCallData(userDetRequest);
                    logger.info("No existing user in Redis, created new AgentCallData for password update: " + userDetRequest.getUserId());

                }

                // Update Redis with the modified user data
//                setSkillsetDetails(userDetRequest.getSkillSetDetails());
//                String redisResult = redisService.createUser(userDetRequest);
//                logger.info("Response from Redis user update with password: " + redisResult);
            } catch (Exception e) {
                logger.error("Error on updating user with password in Redis: " + e.getMessage(), e);
            }

            // Continue with database update
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_USER_DET_BY_PASSWORD);
            queryObj.setParameter("FirstName", userDetRequest.getFirstName());
            queryObj.setParameter("LastName", userDetRequest.getLastName());
            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
            queryObj.setParameter("UserId", userDetRequest.getUserId());
            PrivateKey privateKey = Encryption.loadPrivateKeyFromFile("key_pvt");
            String newPass = Encryption.decrypt(userDetRequest.getPassword(), privateKey);
            queryObj.setParameter("UserPassword", new BCryptPasswordEncoder().encode(newPass));
            queryObj.setParameter("UserRole", userDetRequest.getRole());
            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
            queryObj.setParameter("Agent", userDetRequest.getAgent());
            queryObj.setParameter("userGroup", userDetRequest.getUserGroup());
            queryObj.setParameter("status", userDetRequest.getStatus());
            queryObj.setParameter("tenantId", tenantId);
            insertVal = queryObj.executeUpdate();

            isUserUpdated = deleteUser(userDetRequest.getPbxExtn());
            if (isUserUpdated) {
                logger.info("Update in the agent_Skillset_map: " + createSkillSetforAgent(userDetRequest));
                logger.info("Updated in asterisk: " + updatePbxExtinAsterisk(userDetRequest.getPbxExtn(),tenantId));

                if (insertVal > 0) {
                    if (userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
                        Query querySuperMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET_REMOVE_SUP);
                        querySuperMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                        querySuperMapObj.setParameter("tenantId", tenantId);
                        int removeresult = querySuperMapObj.executeUpdate();
                        if (removeresult > 0) {
                            String agentDetails = userDetRequest.getAgent();
                            String[] agentDetArr = agentDetails.split("\\,");
                            for (String agentID : agentDetArr) {
                                Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET);
                                queryUserMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                                queryUserMapObj.setParameter("Agent", agentID);
                                queryUserMapObj.setParameter("tenantId", tenantId);
                                queryUserMapObj.executeUpdate();
                                logger.info("Updated Supervisor: " + userDetRequest.getUserId() + " for the Agent ID: " + agentID);
                            }
                        }
                    }
                    setSkillsetDetails(userDetRequest.getSkillSetDetails());
                    try {
                        logger.info("Response from redis user has been created or not on supervisor creation; " + redisService.createUser(userDetRequest));
                    } catch (Exception e) {
                        logger.info("Error on creating user on redis : " + e.getMessage());
                        return false;
                    }
                    return true;
                }
            }
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementImpl::updateUserByPassword", e);
            return false;
        }
        return false;
    }

    // Helper method to initialize AgentCallData
    private void initializeAgentCallData(UserManagementDetRequest userDetRequest) {
        AgentCallData agentCallData = new AgentCallData();
        agentCallData.setOnCall(false);
        agentCallData.setActive_call_count(0);
        agentCallData.setQueued_count(0);
        agentCallData.setTotal_ongoing(0);
        agentCallData.setTotal_completed(0);
        userDetRequest.setAgentCallData(agentCallData);
    }


    @Transactional
    public boolean updateUserold(UserManagementDetRequest userDetRequest) throws Exception {
        boolean isupdated;
        boolean isUserUpdated = false;
        int insertVal;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_USER_DET);
            //queryObj.setParameter("userKey", userDetRequest.getUserKey());
            queryObj.setParameter("FirstName", userDetRequest.getFirstName());
            queryObj.setParameter("LastName", userDetRequest.getLastName());
            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
            queryObj.setParameter("UserId", userDetRequest.getUserId());
//			queryObj.setParameter("UserPassword",userDetRequest.getPassword());
            queryObj.setParameter("UserRole", userDetRequest.getRole());
            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
            queryObj.setParameter("Agent", userDetRequest.getAgent());
            queryObj.setParameter("userGroup", userDetRequest.getUserGroup());
            queryObj.setParameter("status", userDetRequest.getStatus());
            queryObj.setParameter("tenantId", tenantId);
            insertVal = queryObj.executeUpdate();

            isUserUpdated = deleteUser(userDetRequest.getPbxExtn());
            if (isUserUpdated) {
                logger.info("Update in the agent_Skillset_map : " + createSkillSetforAgent(userDetRequest));
                logger.info("Updated in asterisk : " + updatePbxExtinAsterisk(userDetRequest.getPbxExtn(),tenantId));
                if (insertVal > 0) {
                    if (userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
                        Query querySuperMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET_REMOVE_SUP);
                        queryObj.setParameter("tenantId", tenantId);

                        querySuperMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                        int removeresult = querySuperMapObj.executeUpdate();
                        if (removeresult > 0) {
                            String agentDetails = userDetRequest.getAgent();
                            String[] agentDetArr = agentDetails.split("\\,");
                            for (String agentID : agentDetArr) {
                                Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET);
                                queryObj.setParameter("tenantId", tenantId);

                                queryUserMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                                queryUserMapObj.setParameter("Agent", agentID);
                                queryUserMapObj.executeUpdate();
                                logger.info("Updated Supervisor :" + userDetRequest.getUserId() + "for the Agent ID:" + agentID);
                            }
                        }
                    }

                    return true;
                }
            }

        } catch (Exception e) {
            logger.error("Error occured in UserManagementImpl::updateUser" + e);
            return false;
        }
        return false;
    }


    @Transactional
    public boolean updateUserByPasswordold(UserManagementDetRequest userDetRequest) {
        boolean isupdated;
        boolean isUserUpdated = false;
        int insertVal;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_USER_DET_BY_PASSWORD);
            //queryObj.setParameter("userKey", userDetRequest.getUserKey());
            queryObj.setParameter("FirstName", userDetRequest.getFirstName());
            queryObj.setParameter("LastName", userDetRequest.getLastName());
            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
            queryObj.setParameter("UserId", userDetRequest.getUserId());
            PrivateKey privateKey = Encryption.loadPrivateKeyFromFile("key_pvt");
            String newPass = Encryption.decrypt(userDetRequest.getPassword(), privateKey);
            queryObj.setParameter("UserPassword", new BCryptPasswordEncoder().encode(userDetRequest.getPassword()));
            queryObj.setParameter("UserRole", userDetRequest.getRole());
            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
            queryObj.setParameter("Agent", userDetRequest.getAgent());
            queryObj.setParameter("userGroup", userDetRequest.getUserGroup());
            queryObj.setParameter("status", userDetRequest.getStatus());
            queryObj.setParameter("tenantId", tenantId);

            insertVal = queryObj.executeUpdate();
            isUserUpdated = deleteUser(userDetRequest.getPbxExtn());
            if (isUserUpdated) {
                logger.info("Update in the agent_Skillset_map : " + createSkillSetforAgent(userDetRequest));
                logger.info("Updated in asterisk : " + updatePbxExtinAsterisk(userDetRequest.getPbxExtn(),tenantId));
                if (insertVal > 0) {
                    if (userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
                        Query querySuperMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET_REMOVE_SUP);
                        querySuperMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                        queryObj.setParameter("tenantId", tenantId);


                        int removeresult = querySuperMapObj.executeUpdate();
                        if (removeresult > 0) {
                            String agentDetails = userDetRequest.getAgent();
                            String[] agentDetArr = agentDetails.split("\\,");
                            for (String agentID : agentDetArr) {
                                Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET);
                                queryUserMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                                queryUserMapObj.setParameter("Agent", agentID);
                                queryObj.setParameter("tenantId", tenantId);

                                queryUserMapObj.executeUpdate();
                                logger.info("Updated Supervisor :" + userDetRequest.getUserId() + "for the Agent ID:" + agentID);
                            }
                        }
                    }
                }
                return true;
            }

        } catch (Exception e) {
            logger.error("Error occured in UserManagementImpl::updateUser" + e);
            return false;
        }
        return false;
    }
    /*
     * public boolean deleteUser(String pbxExtn) throws Exception { boolean
     * isdeleted = false; try { Query queryObj =
     * firstEntityManager.createNativeQuery(UserManagementQueryConstant.
     * DELETE_USER_DET); queryObj.setParameter("PbxExt", pbxExtn); int value =
     * queryObj.executeUpdate(); if (value > 0) { isdeleted = true; } } catch
     * (Exception e) {
     * logger.error("Error occured in UserManagementImpl::deleteUser" + e); return
     * false; } return isdeleted; }
     */


    @Transactional
    public boolean updateUserByPassworda(UserManagementDetRequest userDetRequest) {
        boolean isupdated;
        boolean isUserDeleted = false;
        int insertVal;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_USER_DET_BY_PASSWORD);
            //queryObj.setParameter("userKey", userDetRequest.getUserKey());
            queryObj.setParameter("FirstName", userDetRequest.getFirstName());
            queryObj.setParameter("LastName", userDetRequest.getLastName());
            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
            queryObj.setParameter("UserId", userDetRequest.getUserId());
            queryObj.setParameter("UserPassword", new BCryptPasswordEncoder().encode(userDetRequest.getPassword()));
            queryObj.setParameter("UserRole", userDetRequest.getRole());
            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
            queryObj.setParameter("Agent", userDetRequest.getAgent());
            queryObj.setParameter("userGroup", userDetRequest.getUserGroup());
            queryObj.setParameter("status", userDetRequest.getStatus());
            queryObj.setParameter("tenantId", tenantId);

            insertVal = queryObj.executeUpdate();
            isUserDeleted = deleteUser(userDetRequest.getPbxExtn());
            if (isUserDeleted) {
                logger.info("Update in the agent_Skillset_map : " + createSkillSetforAgent(userDetRequest));
                logger.info("Updated in asterisk : " + updatePbxExtinAsterisk(userDetRequest.getPbxExtn(),tenantId));
                if (insertVal > 0) {
                    if (userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
                        Query querySuperMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET_REMOVE_SUP);
                        querySuperMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                        querySuperMapObj.setParameter("tenantId", tenantId);

                        int removeresult = querySuperMapObj.executeUpdate();
                        if (removeresult > 0) {
                            String agentDetails = userDetRequest.getAgent();
                            String[] agentDetArr = agentDetails.split("\\,");
                            for (String agentID : agentDetArr) {
                                Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET);
                                queryUserMapObj.setParameter("Supervisor", userDetRequest.getUserId());
                                queryUserMapObj.setParameter("tenantId", tenantId);

                                queryUserMapObj.setParameter("Agent", agentID);
                                queryUserMapObj.executeUpdate();
                                logger.info("Updated Supervisor :" + userDetRequest.getUserId() + "for the Agent ID:" + agentID);
                            }
                        }
                    }
                }
                return true;
            }

        } catch (Exception e) {
            logger.error("Error occured in UserManagementImpl::updateUser" + e);
            return false;
        }

        return false;
    }

//
//    @Override
//    public boolean updateUserByPassword(UserManagementDetRequest userDetRequest) {
//        boolean isupdated;
//        int insertVal;
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_USER_DET_BY_PASSWORD);
//            //queryObj.setParameter("userKey", userDetRequest.getUserKey());
//            queryObj.setParameter("FirstName", userDetRequest.getFirstName());
//            queryObj.setParameter("LastName", userDetRequest.getLastName());
//            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
//            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
//            queryObj.setParameter("UserId", userDetRequest.getUserId());
//            queryObj.setParameter("UserPassword", new BCryptPasswordEncoder().encode(userDetRequest.getPassword()));
//            queryObj.setParameter("UserRole", userDetRequest.getRole());
//            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
//            queryObj.setParameter("Agent", userDetRequest.getAgent());
//            queryObj.setParameter("userGroup", userDetRequest.getUserGroup());
//            queryObj.setParameter("status", userDetRequest.getStatus());
//            insertVal = queryObj.executeUpdate();
//            logger.info("Update in the agent_Skillset_map : "+ updateSkillSetforAgent(userDetRequest));
//            logger.info("Updated in asterisk : "+updatePbxExtinAsterisk(userDetRequest.getPbxExtn()));
//            if (insertVal > 0) {
//                if (userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
//                    Query querySuperMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET_REMOVE_SUP);
//                    querySuperMapObj.setParameter("Supervisor", userDetRequest.getUserId());
//                    int removeresult = querySuperMapObj.executeUpdate();
//                    if (removeresult > 0) {
//                        String agentDetails = userDetRequest.getAgent();
//                        String[] agentDetArr = agentDetails.split("\\,");
//                        for (String agentID : agentDetArr) {
//                            Query queryUserMapObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.UPDATE_AGENT_DET);
//                            queryUserMapObj.setParameter("Supervisor", userDetRequest.getUserId());
//                            queryUserMapObj.setParameter("Agent", agentID);
//                            queryUserMapObj.executeUpdate();
//                            logger.info("Updated Supervisor :" + userDetRequest.getUserId() + "for the Agent ID:" + agentID);
//                        }
//                    }
//                }
//                return true;
//            }
//
//        } catch (Exception e) {
//            logger.error("Error occured in UserManagementImpl::updateUser" + e);
//            return false;
//        }
//        return false;
//    }


    @Override
    @Transactional
    public String getDisposition(String skillset) {
        String disposition = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("select Top 1 Disposition FROM ivx.skillset_det_new where TenantId=:tenantId and skillName=:skillset");
            //queryObj.setParameter("userKey", userDetRequest.getUserKey());
            queryObj.setParameter("skillset", skillset);
            queryObj.setParameter("tenantId", tenantId);

            disposition = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementImpl::getDisposition" + e);
        }

        return disposition;
    }

    @Override
    @Transactional
    public AgentStateRequest getAgentStatus(String loginId) {
//[agentName],[loginId] ,[pbxExt] ,[type] ,[channel] ,[skillsetName],status ,[currentStatus]
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query query = firstEntityManager.createNativeQuery(AgentQueryConstant.GET_AGENT_STATE);
            query.setParameter("loginId", loginId);
            query.setParameter("tenantId", tenantId);

            Object[] obj = (Object[]) query.getSingleResult();
            AgentStateRequest request = new AgentStateRequest();
            request.setAgentName(String.valueOf(obj[0]));
            request.setLoginId(String.valueOf(obj[1]));
            request.setPbxExt(String.valueOf(obj[2]));
            request.setType(String.valueOf(obj[3]));
            request.setChannel(String.valueOf(obj[4]));
            request.setSkillset(String.valueOf(obj[5]));
            String status = String.valueOf(obj[6]);
            String currentStatus = String.valueOf(obj[7]);
            return request;
        } catch (Exception e) {
            logger.error("Error occured in UserManagementImpl::getAgentStatus" + e);
        }

        return null;
    }

    @Override
    @Transactional
    public String getUserGroupName(String pbxExt) {
        String type = "";
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT userGroup FROM ivx.usermanagement_det where TenantId=:tenantId and PBXExtn = :PBXExtn");
            queryObj.setParameter("PBXExtn", pbxExt);
            queryObj.setParameter("tenantId", tenantId);
            type = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occurred in getUserGroupType: ", e);
        }

        return type;
    }

    @Override
    @Transactional
    public Object getCampaignAgentState(String campaignId) {
        Object result = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            String queryStr = "SELECT campaign_id, name, queueName, dispositionID FROM ivx.campaign_det where TenantId=:tenantId and campaign_id = :campaignId";
            Query queryObj = firstEntityManager.createNativeQuery(queryStr);
            queryObj.setParameter("tenantId", tenantId);
            queryObj.setParameter("campaignId", campaignId);
            result = queryObj.getSingleResult();
        } catch (NoResultException e) {
            logger.error("No result found for campaignId: " + campaignId, e.getMessage());
            return new Object();
        } catch (Exception e) {
            logger.error("Error occurred in getCampaignAgentState: " + e.getMessage(), e);
        }

        return result;
    }

    @Override
    @Transactional
    public List<String> getAgentForSupervisor(String supervisor) {
        List<String> resultList = new ArrayList<>();  // Initialize to avoid returning null
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_AVAIL_AGENT_FOR_SUPERVISOR);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("Supervisor", supervisor);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementDaoImpl::getAgentForSupervisor", e);
        }

        return resultList;
    }

    public FeatureResponse getFeature() {
    	String tenantId = TenantContext.getTenantId();
        if (tenantId == null || tenantId.isEmpty()) {
            tenantId = "tenant001"; // fallback
        }
        return (FeatureResponse) SingletonCache.getInstance().get(tenantId);
    }

    public FeatureResponse getFeaturebyTenant(String tenantId) {
        if (tenantId == null || tenantId.isEmpty()) {
           return new FeatureResponse();
        }
        return (FeatureResponse) SingletonCache.getInstance().get(tenantId);
    }

    @Override
    public FeatureResponse getFeatures(String tenantId) {
        FeatureResponse response = new FeatureResponse();
        String licensekey;

        if (tenantId == null || tenantId.isEmpty()) {
            tenantId = TenantContext.getTenantId(); // fallback
        }

        try {
            licensekey = FileDecryptor.decrypt(tenantId); // Read tenant-specific license file
        } catch (Exception e) {
            logger.error("Failed to decrypt license file for tenant: {}", tenantId, e);
            throw new RuntimeException("License decryption failed for tenant: " + tenantId, e);
        }

        try {
            if (licensekey == null || licensekey.isEmpty()) {
                logger.error("License key is empty for tenantId: {}", tenantId);
                return response;
            }

            String value = licenseUtil.decrypt(licensekey);
            if (value == null || value.isEmpty()) {
                logger.error("Decrypted license value is empty for tenantId: {}", tenantId);
                return response;
            }

            // Set boolean features
            if (value.contains("SIPGatewayValue")) response.setSipGateway(true);
            if (value.contains("CTIIntegrationValue")) response.setCtiIntegration(true);
            if (value.contains("CRMIntegrationValue")) response.setCrmIntegration(true);
            if (value.contains("SMSGatewayValue")) response.setSmsGateway(true);
            if (value.contains("ReportsValue")) response.setReports(true);
            if (value.contains("VoiceMailValue")) response.setVoiceMail(true);
            if (value.contains("CallRecordingValue")) response.setCallRecording(true);
            if (value.contains("AgentDesktopValue")) response.setAgentDesktop(true);
            if (value.contains("AgentPopupValue")) response.setAgentPopup(true);
            if (value.contains("EmailGatewayValue")) response.setEmailGateway(true);
            if (value.contains("TTSEngineValue")) response.setTtsEngine(true);
            if (value.contains("MultiTimeZoneValue")) response.setMultiTimeZone(true);
            if (value.contains("MultiLevelIVRValue")) response.setMultiLevelIvr(true);
            if (value.contains("DashboardValue")) response.setDashboard(true);
            if (value.contains("VoiceValue")) response.setVoice(true);
            if (value.contains("SMSValue")) response.setSms(true);
            if (value.contains("EmailValue")) response.setEmail(true);
            if (value.contains("WhatsAppValue")) response.setWhatsapp(true);
            if (value.contains("WebchatValue")) response.setWebchat(true);
            if (value.contains("SocialMediaValue")) response.setSocialmedia(true);
            if (value.contains("ManualValue")) response.setManual(true);
            if (value.contains("PreviewValue")) response.setPreview(true);
            if (value.contains("PredictiveValue")) response.setPredictive(true);
            if (value.contains("ProgressiveValue")) response.setProgressive(true);
            if (value.contains("RoboValue")) response.setRobo(true);

            // Parse key-value attributes like ExpireDate, USERS, LINES, etc.
            String macaddress = "";
            String[] pairs = value.split("\\)");

            for (String pair : pairs) {
                String[] keyValue = pair.split("\\(");
                if (keyValue.length == 2) {
                    String key = keyValue[0];
                    String val = keyValue[1];

                    switch (key) {
                        case "CONCURRENCY":
                            response.setConCurrency(Integer.parseInt(val));
                            break;
                        case "LINES":
                            response.setNoOflines(Integer.parseInt(val));
                            break;
                        case "USERS":
                            response.setNoOfUsers(Integer.parseInt(val));
                            break;
                        case "TENANTID":
                            response.setTenantId(val);
                            break;
                        case "MAC":
                            macaddress = val;
                            break;
                        case "ExpireDate":
                            response.setExpireDate(val);
                            break;
                        default:
                            break;
                    }
                }
            }

            response.setMacAddress(checkMacaddress(macaddress));
            logger.info("MAC address match for tenant {}: {}", tenantId, response.getMacAddress());

            return response;

        } catch (Exception e) {
            logger.error("Error occurred while parsing features for tenantId: {}", tenantId, e);
            return response;
        }
    }


    private boolean checkMacaddress(String macaddress) {
        try {
            InetAddress localhost = InetAddress.getLocalHost();

            NetworkInterface networkInterface = NetworkInterface.getByInetAddress(localhost);

            byte[] macBytes = networkInterface.getHardwareAddress();

            StringBuilder macStringBuilder = new StringBuilder();
            for (int i = 0; i < macBytes.length; i++) {
                macStringBuilder.append(String.format("%02X%s", macBytes[i], (i < macBytes.length - 1) ? "-" : ""));
            }
            String systemMac = macStringBuilder.toString();
            logger.info(systemMac);
            return systemMac.equalsIgnoreCase(macaddress);
        } catch (UnknownHostException | SocketException e) {
            e.printStackTrace();
            return false;
        }
    }

    public static Object extractDate(String input) {
        int startIndex = input.indexOf("ExpireDate(");
        if (startIndex != -1) {
            startIndex += "ExpireDate(".length(); // Move startIndex past the "ExpireDate(" string
            int endIndex = input.indexOf(")", startIndex);
            if (endIndex != -1) {
                return input.substring(startIndex, endIndex);
            }
        }
        return null;
    }


    @Override
    @Transactional
    public List<Object[]> getAvailAgent() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_AVAIL_AGENT_DETAILS);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();

            logger.info("getAvailAgent resultList:: " + resultList);
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getAvailAgent" + e);
            return resultList;
        }

        return resultList;
    }

    @Override
    @Transactional
    public List<Object[]> getRoleDetail() {
        List<Object[]> resultList = null;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_ROLE_DET);
//            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getRoleDetail" + e);
            return resultList;
        }

        return resultList;
    }

//    @Override
//    public Optional<UserDto> findByUsername(String username) throws Exception {
//        StringBuilder sqlQry = null;
//        Optional<UserDto> userOptional = null;
//        UserDto userDto = new UserDto();
//        List<Object[]> resultObj = null;
//        try {
//            logger.info("Getting user details by Id:" + username);
//            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_USER_DET_BYID);
//            queryObj.setParameter("UserId", username);
//            resultObj = (List<Object[]>) queryObj.getResultList();
//            logger.info("Result : "+resultObj.toString());
//
//            if (resultObj != null && !resultObj.isEmpty()) {
//                for (Object[] objects : resultObj) {
//                    userDto = new UserDto();
//                    userDto.setAutogenUsersId(new BigInteger(String.valueOf(1)));
//                    userDto.setEmployeeId(objects[1].toString());
//                    userDto.setPassword(objects[2].toString());
//                    userDto.setStatus(objects[12].toString());
//                    userDto.setEmail(objects[4].toString());
//                    userDto.setFirstName(objects[5].toString());
//                    userDto.setLastName(objects[6].toString());
//                    if (null != objects[7]) {
//                        userDto.setMobileNumber(objects[7].toString());
//                    }
//                    userDto.setAutogenUsersDetailsId(objects[9].toString());
//                    userDto.setGroupName(objects[8].toString());
//
//                    userDto.setPbxExt(CommonUtil.nullRemove(objects[9].toString()));
//                    userDto.setSkillSet(CommonUtil.nullRemove(objects[10].toString()));
//                    userDto.setDisposition(CommonUtil.nullRemove(objects[13].toString()));
//                    String pbxExt = objects[9].toString();
//                    if (pbxExt.isEmpty() || pbxExt==null || pbxExt.equalsIgnoreCase("null")){
//                        userDto.setForceACWSec("0");
//                    }else {
//                        String forceACW = getAverageforceACW(pbxExt);
//                        userDto.setForceACWSec(forceACW);
//                    }
//
//                    Set<Roles> roleset = new HashSet<>();
//                    Roles roles = new Roles();
//                    roles.setRolesName(objects[3].toString());
//                    roleset.add(roles);
//                    userDto.setRoles(roleset);
//                    List<String> rolesList = new ArrayList<String>();
//                    rolesList.add(roles.getRolesName());
//                    userDto.setRolesList(rolesList);
//
//                    userOptional = Optional.ofNullable(userDto);
//                    logger.info("User Details "+userDto.toString());
//                }
//            }
//        } catch (Exception e) {
//            logger.error("Exception findByUsername() : {}", e.getMessage());
//        } finally {
//            firstEntityManager.close();
//        }
//        return userOptional;
//    }


    @Override
    public Optional<UserDto> findByUsername(String username) throws Exception {

        Optional<UserDto> userOptional = Optional.empty();
        String tenantId = TenantContext.getTenantId(); 

        try {
            //SELECT userKey, UserId, UserPassword, UserRole, EmailId, FirstName, LastName, MobNum, userGroup, PBXExtn, SkillSet, Agent, status, Disposition
            logger.info("Getting user details by username: {}", username);
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_USER_DET_BYID);
            queryObj.setParameter("UserId", username);
            queryObj.setParameter("tenantId", tenantId);

            List<Object[]> resultObj = (List<Object[]>) queryObj.getResultList();

            if (resultObj != null && !resultObj.isEmpty()) {
                for (Object[] objects : resultObj) {
                    UserDto userDto = new UserDto();
                    userDto.setAutogenUsersId(new BigInteger("1"));
                    userDto.setEmployeeId(CommonUtil.nullRemove(objects[1].toString()));
                    userDto.setPassword(CommonUtil.nullRemove(objects[2].toString()));
                    userDto.setStatus(CommonUtil.nullRemove(objects[11].toString()));
                    userDto.setEmail(objects[4].toString());
                    userDto.setFirstName(objects[5].toString());
                    userDto.setLastName(objects[6].toString());
                    if (objects[7] != null) {
                        userDto.setMobileNumber(objects[7].toString());
                    }
                    userDto.setAutogenUsersDetailsId(objects[9].toString());
//                    userDto.setGroupName(objects[8].toString());
                    userDto.setGroupName(objects[8] != null ? objects[8].toString() : "");

                    String pbxExt = objects[9].toString();
                    userDto.setPbxExt(CommonUtil.nullRemove(pbxExt));
                    String role = objects[3].toString();
                    String userId = CommonUtil.nullRemove(objects[1].toString());
                    if (role.contains("Supervisor")) {
                        List<SkillSetDetail> list = getSkillsetListbyPbxExtforSupervisor(userId);
                        List<SkillSetDetail> uniqueList = removeDuplicates(list);

                        userDto.setSkillSetDetails(uniqueList.stream()
                                .filter(distinctByKey(SkillSetDetail::getSkillSetName))
                                .collect(Collectors.toList()));
                        userDto.setDispositionList(getDispositionlist(list));
                    } else {
                        List<SkillSetDetail> list = getSkillsetListbyPbxExt(pbxExt);
                        List<SkillSetDetail> uniqueList = removeDuplicates(list);
                        userDto.setSkillSetDetails(uniqueList.stream()
                                .filter(distinctByKey(SkillSetDetail::getSkillSetName))
                                .collect(Collectors.toList()));
                        userDto.setDispositionList(getDispositionlist(list));
                    }

                    if (pbxExt.isEmpty() || "null".equalsIgnoreCase(pbxExt)) {
                        userDto.setForceACWSec("0");
                        userDto.setForceAnswerSec("0");
                    } else {
                        String forceACW = getAverageforceACW(pbxExt);
                        String forceAnswer = getAverageforceAnswer(pbxExt);
                        logger.info("Force Answer : " + forceAnswer);
                        userDto.setForceACWSec(forceACW);
                        userDto.setForceAnswerSec(forceAnswer);
                    }

                    Set<Roles> roleset = new HashSet<>();
                    Roles roles = new Roles();
                    String roled = "ROLE_" + objects[3].toString().toUpperCase();
                    System.out.println("Role Name: " + roled.toUpperCase());
                    roles.setRolesName(roled);
                    roleset.add(roles);
                    userDto.setRoles(roleset);

 /*                   //-- New
                    Set<Roles> roleset = new HashSet<>();
                    Roles roles = new Roles();
                    roles.setRolesName(objects[3].toString());
                    roleset.add(roles);
                    userDto.setRoles(roleset);
*/
                    List<String> rolesList = new ArrayList<>();
                    rolesList.add(roles.getRolesName());
                    userDto.setRolesList(rolesList);

                    userOptional = Optional.ofNullable(userDto);
                    logger.info("User Details: {}", userDto);
                }
            }
        } catch (Exception e) {
            logger.error("Exception in findByUsername(): {}", e.getMessage());
            throw e; // Ensure the exception is propagated if required
        } finally {
            if (firstEntityManager.isOpen()) {
                firstEntityManager.close(); // Ensure the EntityManager is closed if it's open
            }
        }
        return userOptional;
    }

    public <T> java.util.function.Predicate<T> distinctByKey(java.util.function.Function<? super T, ?> keyExtractor) {
        Set<Object> seen = new HashSet<>();
        return t -> seen.add(keyExtractor.apply(t));
    }

    public List<SkillSetDetail> getSkillsetListbyPbxExtforSupervisor(String pbxExt) {
        List<SkillSetDetail> skillSetDetails = new ArrayList<>();
        try {
            List<Object[]> resultList = getSkillsetListforSupervisor(pbxExt);
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    SkillSetDetail skillSetDetail = new SkillSetDetail();
                    //error
                    //    skillSetDetail.setUserSkillsetId(String.valueOf(obj[4]));
                    skillSetDetail.setSkillSetName(String.valueOf(obj[0]));
                    skillSetDetail.setProficiency(String.valueOf(obj[1]));
                    skillSetDetail.setQueueId(String.valueOf(obj[2]));
                    skillSetDetail.setForceACWSec(String.valueOf(obj[3]));
                    skillSetDetail.setId(String.valueOf(obj[4]));
                    skillSetDetail.setNoAnswer(String.valueOf(obj[6]));
                    skillSetDetail.setForceAnswerSec(String.valueOf(obj[5]));
                    skillSetDetail.setCampaignId(CommonUtil.nullRemove(String.valueOf(obj[7])));
                    skillSetDetail.setSkillsetId(CommonUtil.nullRemove(String.valueOf(obj[9])));
//                    skillSetDetail.setCampaignStatus(CommonUtil.nullRemove(String.valueOf(obj[8])));

                    skillSetDetails.add(skillSetDetail);
                }
            }
        } catch (Exception e) {
            logger.error("Error while occuring getSkillsetListbyPbxExtforSupervisor " + e);
        }
        return skillSetDetails;
    }

    public List<SkillSetDetail> removeDuplicates(List<SkillSetDetail> list) {
        // Use a Map to filter duplicates based on QueueId
        Map<String, SkillSetDetail> uniqueMap = list.stream()
                .collect(Collectors.toMap(
                        SkillSetDetail::getQueueId,  // Use QueueId as the key
                        skillSetDetail -> skillSetDetail,  // Use the object itself as the value
                        (existing, replacement) -> existing // If duplicate, keep the existing entry
                ));

        // Return the unique values as a List
        return uniqueMap.values().stream().collect(Collectors.toList());
    }

    public List<Object[]> getSkillsetListforSupervisor(String pbxExt) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
//            Query queryObj = firstEntityManager.createNativeQuery("SELECT [SkillSet],[Proficency],[QueueId],[forceACWSec],[actionId],[forceAnswerSec],[noAnswer],campaignId  FROM ivx.[agent_skillset_mapping] where PbxExt=:pbxExt and isUpdated='0'");
//            Query queryObj = firstEntityManager.createNativeQuery("SELECT asm.[SkillSet], asm.[Proficency], asm.[QueueId], asm.[forceACWSec], asm.[actionId], asm.[forceAnswerSec], asm.[noAnswer], asm.[campaignId], asm.[PbxExt] FROM ivx.[agent_skillset_mapping] asm JOIN [cx_db].ivx.[agent_sup_mapping] asmSup ON asm.Agent = asmSup.Agent JOIN [cx_db].ivx.[campaign_det] cd ON cd.campaign_id = asm.campaignId WHERE asmSup.Supervisor = :Supervisor AND asm.isUpdated = '0' and asm.QueueId<>'N/A' AND cd.end_date >= GETDATE()");
//                    "SELECT [SkillSet], [Proficency], [QueueId], [forceACWSec], [actionId], [forceAnswerSec], [noAnswer], [campaignId], [PbxExt] FROM ivx.[agent_skillset_mapping] asm WHERE asm.PbxExt = :PbxExt AND asm.isUpdated = '0' AND EXISTS (SELECT 1 FROM [cx_db].ivx.[campaign_det] cd WHERE cd.campaign_id = asm.campaignId AND cd.end_date >= GETDATE())");

            Query queryObj = firstEntityManager.createNativeQuery
//                    ("SELECT asm.[SkillSet], asm.[Proficency], cd.queueName, cd.forceacw, asm.[actionId], cd.acwseconds, cd.[noAnswer], cd.campaign_id, asm.[PbxExt] FROM ivx.[agent_skillset_mapping] asm JOIN ivx.[agent_sup_mapping] asmSup ON asm.Agent = asmSup.Agent JOIN ivx.[campaign_det] cd ON cd.skillName = asm.SkillSet WHERE asmSup.Supervisor = :Supervisor AND cd.end_date >= GETDATE()");
        ("SELECT asm.[SkillSet], asm.[Proficency], cd.queueName, cd.forceacw, asm.[actionId], cd.acwseconds, cd.[noAnswer], cd.campaign_id, asm.[PbxExt], ss.skillsetid FROM ivx.[agent_skillset_mapping] asm JOIN ivx.[agent_sup_mapping] asmSup ON asm.Agent = asmSup.Agent AND asmSup.tenantId = :tenantId JOIN ivx.[campaign_det] cd ON cd.skillName = asm.SkillSet AND cd.tenantId = :tenantId LEFT JOIN ivx.[skillset_det_new] ss ON ss.skillName = asm.SkillSet AND ss.tenantId = :tenantId WHERE asmSup.Supervisor = :Supervisor and cd.end_date >= GETDATE()  AND asm.tenantId = :tenantId");
            queryObj.setParameter("Supervisor", pbxExt);
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getSkillsetListforSupervisor" + e);
            return resultList;
        }
        return resultList;
    }

    @Transactional
    public String getAverageforceAnswer(String pbxExt) {
        String averageForceACW = "";
        List<Integer> forceACWsecList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT forceAnswerSec FROM ivx.agent_skillset_mapping where TenantId=:tenantId and PbxExt = :PbxExt");
            queryObj.setParameter("PbxExt", pbxExt);
            queryObj.setParameter("tenantId", tenantId);
            List<String> results = queryObj.getResultList();
            for (String result : results) {
                if (result == null || result.equalsIgnoreCase("null") || result.trim().isEmpty()) {
                    forceACWsecList.add(0);
                } else {
                    try {
                        forceACWsecList.add(Integer.parseInt(result));
                    } catch (NumberFormatException e) {
                        logger.warn("Skipping invalid number format: " + result, e);
                        forceACWsecList.add(0); // Add 0 if parsing fails
                    }
                }
            }
            if (!forceACWsecList.isEmpty()) {
                int sum = 0;
                for (int sec : forceACWsecList) {
                    sum += sec;
                }
                int average = sum / forceACWsecList.size();
                averageForceACW = String.valueOf(average);
            }
        } catch (Exception e) {
            logger.error("Error occurred in getAverageforceAnswer: ", e);
        }

        return averageForceACW;
    }

    private List<String> getDispositionlist(List<SkillSetDetail> skillsetListbyPbxExt) {
        return skillsetListbyPbxExt.stream()
                .map(skillset -> getDisposition(skillset.getSkillSetName())).distinct().collect(Collectors.toList());
    }

    public List<SkillSetDetail> getSkillsetListbyPbxExt(String pbxExt) {
        List<SkillSetDetail> skillSetDetails = new ArrayList<>();
        try {
            List<Object[]> resultList = getSkillsetList(pbxExt);
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    SkillSetDetail skillSetDetail = new SkillSetDetail();
                    //error
                    //    skillSetDetail.setUserSkillsetId(String.valueOf(obj[4]));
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

    @Transactional
    public String getAverageforceACW(String pbxExt) {
        String averageForceACW = "";
        List<Integer> forceACWsecList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT forceACWSec FROM ivx.agent_skillset_mapping where TenantId=:tenantId and PbxExt = :PbxExt");
            queryObj.setParameter("PbxExt", pbxExt);
            queryObj.setParameter("tenantId", tenantId);

            List<String> results = queryObj.getResultList();
            for (String result : results) {
                if (result == null || result.equalsIgnoreCase("null") || result.trim().isEmpty()) {
                    forceACWsecList.add(0);
                } else {
                    try {
                        forceACWsecList.add(Integer.parseInt(result));
                    } catch (NumberFormatException e) {
                        logger.warn("Skipping invalid number format: " + result, e);
                        forceACWsecList.add(0); // Add 0 if parsing fails
                    }
                }
            }
            if (!forceACWsecList.isEmpty()) {
                int sum = 0;
                for (int sec : forceACWsecList) {
                    sum += sec;
                }
                int average = sum / forceACWsecList.size();
                averageForceACW = String.valueOf(average);
            }
        } catch (Exception e) {
            logger.error("Error occurred in getAverageforceACW: ", e);
        }

        return averageForceACW;
    }


    @Transactional
    public String getUserGroupType(String userGroupName) {
        String type = "";
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT usergroupType FROM ivx.usergroup_det where TenantId=:tenantId and usergroupName = :usergroupName");
            queryObj.setParameter("usergroupName", userGroupName);
            queryObj.setParameter("tenantId", tenantId);

            type = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occurred in getUserGroupType: ", e.getMessage());
        }
        return type;
    }


    @Transactional
    public List<Object[]> getAgentDetail(String userID) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_AGENT_DETAILS_BYID);
            queryObj.setParameter("userId", userID);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            logger.info("getAvailAgent resultList:: " + resultList);
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getAvailAgent" + e);
            return resultList;
        }

        return resultList;
    }

    @Override
    @Transactional
    public boolean validateUserId(UserManagementDetRequest userDetRequest) throws Exception {
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.VALIDATE_USER_ID);
            queryObj.setParameter("UserId", userDetRequest.getUserId());
            queryObj.setParameter("tenantId", tenantId);

            int result = (int) queryObj.getSingleResult();
            if (result > 0)
                return false;
            else
                return true;
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::validateUserId" + e);
            return true;
        }

    }

    @Override
    @Transactional
    public boolean validateUserExtn(UserManagementDetRequest userDetRequest) throws Exception {
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.VALIDATE_USER_EXTN);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("PBXExtn", userDetRequest.getPbxExtn());
            int result = (int) queryObj.getSingleResult();
            if (result > 0)
                return false;
            else
                return true;
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::validateUserExtn" + e);
            return true;
        }

    }

    @Override
    @Transactional
    public boolean validateUserEmail(UserManagementDetRequest userDetRequest) throws Exception {
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.VALIDATE_USER_EMAIL);
            queryObj.setParameter("EmailId", userDetRequest.getEmailId());
            queryObj.setParameter("tenantId", tenantId);

            int result = (int) queryObj.getSingleResult();
            if (result > 0)
                return false;
            else
                return true;
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::validateUserEmail" + e);
            return true;
        }

    }

    @Override
    @Transactional
    public boolean validateUserPhone(UserManagementDetRequest userDetRequest) throws Exception {
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.VALIDATE_USER_PHONE);
            queryObj.setParameter("MobNum", userDetRequest.getMobNum());
            queryObj.setParameter("tenantId", tenantId);

            int result = (int) queryObj.getSingleResult();
            if (result > 0)
                return false;
            else
                return true;
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::validateUserPhone" + e);
            return true;
        }

    }

    @Override
    @Transactional
    public List<Object[]> getRTAgentDetail() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_RT_AGENT_DET);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getUserDetail" + e);
            return resultList;
        }

        return resultList;
    }

    public List<Object[]> getSkillsetList(String pbxExt) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
//            Query queryObj = firstEntityManager.createNativeQuery("SELECT [SkillSet],[Proficency],[QueueId],[forceACWSec],[actionId],[forceAnswerSec],[noAnswer],campaignId  FROM ivx.[agent_skillset_mapping] where PbxExt=:pbxExt and isUpdated='0'");
//            Query queryObj = firstEntityManager.createNativeQuery("SELECT [SkillSet], [Proficency], [QueueId], [forceACWSec], [actionId], [forceAnswerSec], [noAnswer], [campaignId], [PbxExt] FROM ivx.[agent_skillset_mapping] asm WHERE asm.PbxExt = :PbxExt AND asm.isUpdated = '0' and asm.QueueId<>'N/A' AND EXISTS (SELECT 1 FROM [cx_db].ivx.[campaign_det] cd WHERE cd.campaign_id = asm.campaignId AND cd.end_date >= GETDATE())");

            Query queryObj = firstEntityManager.createNativeQuery
//                    ("SELECT asm.[SkillSet], asm.[Proficency], cd.queueName, cd.forceacw, asm.[actionId], cd.acwseconds, cd.noanswer, cd.campaign_id, asm.[PbxExt] FROM ivx.[agent_skillset_mapping] asm JOIN ivx.[campaign_det] cd ON cd.skillName = asm.SkillSet WHERE asm.PbxExt = :PbxExt AND cd.end_date >= GETDATE()");

        ("SELECT asm.[SkillSet], asm.[Proficency], cd.queueName, cd.forceacw, asm.[actionId], cd.acwseconds, cd.noanswer, cd.campaign_id, asm.[PbxExt], ss.skillsetid FROM ivx.[agent_skillset_mapping] asm JOIN ivx.[campaign_det] cd ON cd.skillName = asm.SkillSet AND cd.tenantId = :tenantId LEFT JOIN ivx.[skillset_det_new] ss ON ss.skillName = asm.SkillSet AND ss.tenantId = :tenantId WHERE asm.PbxExt = :PbxExt  AND asm.tenantId = :tenantId AND cd.end_date >= GETDATE()");
            queryObj.setParameter("PbxExt", pbxExt);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getSkillsetList" + e);
            return resultList;
        }
        return resultList;
    }

    public List<Object[]> getSkillsetListUserPage(String pbxExt) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT [SkillSet],[Proficency],[QueueId],[forceACWSec],[actionId],[forceAnswerSec],[noAnswer],campaignId  FROM ivx.[agent_skillset_mapping] where TenantId=:tenantId and PbxExt=:pbxExt and isUpdated='0'");
//            Query queryObj = firstEntityManager.createNativeQuery("SELECT [SkillSet], [Proficency], [QueueId], [forceACWSec], [actionId], [forceAnswerSec], [noAnswer], [campaignId], [PbxExt] FROM ivx.[agent_skillset_mapping] asm WHERE asm.PbxExt = :PbxExt AND asm.isUpdated = '0' and asm.QueueId<>'N/A' AND EXISTS (SELECT 1 FROM [cx_db].ivx.[campaign_det] cd WHERE cd.campaign_id = asm.campaignId AND cd.end_date >= GETDATE())");

//            Query queryObj = firstEntityManager.createNativeQuery("SELECT asm.[SkillSet], asm.[Proficency], cd.queueName, cd.forceacw, asm.[actionId], cd.acwseconds, cd.noanswer, cd.campaign_id, asm.[PbxExt] FROM ivx.[agent_skillset_mapping] asm JOIN ivx.[campaign_det] cd ON cd.skillName = asm.SkillSet WHERE asm.PbxExt = :PbxExt AND cd.end_date >= GETDATE()");
            queryObj.setParameter("pbxExt", pbxExt);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementDaoImpl::getSkillsetListUserPage" + e);
            return resultList;
        }
        return resultList;
    }

    @Override
    @Transactional  // If using Spring-managed transactions
    public void createTenantInfo(TenantRequest request) {
        String tenantId = request.getTenantId();
        String timeZone = request.getTimeZone();
        if (tenantId == null || tenantId.trim().isEmpty() || timeZone == null || timeZone.trim().isEmpty()) {
            logger.warn("❗ Invalid tenantId or timeZone: tenantId='{}', timeZone='{}'", tenantId, timeZone);
            return;
        }

        String queryObj = "EXEC ivx.sp_CreateTenantDefaults :tenantId, :timeZone";

        try {
            logger.info("🔄 Preparing to execute stored procedure for TenantId='{}' with TimeZone='{}'", tenantId, timeZone);

            Query query = firstEntityManager.createNativeQuery(queryObj);

            try {
                query.setParameter("tenantId", tenantId);
                query.setParameter("timeZone", timeZone);
            } catch (Exception ex) {
                logger.error("❌ Error setting parameters for tenantId='{}', timeZone='{}': {}", tenantId, timeZone, ex.getMessage());
                return;
            }

            try {
                int result = query.executeUpdate();
                logger.info("✅ Stored procedure executed successfully for TenantId='{}', affected rows={}", tenantId, result);
            } catch (Exception execEx) {
                logger.error("❌ Failed to execute stored procedure for TenantId='{}': {}", tenantId, execEx.getMessage());
            }

        } catch (Exception e) {
            logger.error("❌ Unexpected error during insertTenantInfo for TenantId='{}': {}", tenantId, e.getMessage());
        }
    }

    @Override
    @Transactional
    public List<Object[]> getAgentDetailsMapSup(String supervisor) {
        List<Object[]> resultList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_AGENT_MAP_SUP_DET);
            queryObj.setParameter("supervisor", supervisor);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementDaoImpl::getAgentDetailsMapSup: ", e);
            return resultList;
        }

        return resultList;
    }


    @Override
    @Transactional
    public Optional<AgentLiveStatus> getAgentLiveStatus(String pbxExt) {
        AgentLiveStatus status = new AgentLiveStatus();
        String tenantId = TenantContext.getTenantId(); 

        List<Object[]> resultList = new ArrayList<>();
        try {
            Query query = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_AGENT_STATUS);
            query.setParameter("agentID", pbxExt);
            query.setParameter("tenantId", tenantId);

            resultList = query.getResultList();
            if (resultList.isEmpty()) {
                return Optional.empty();
            }
            Object[] result = resultList.get(0);
            status.setAgentStatus(result[0] != null ? result[0].toString() : null);
            status.setPauseStatus(result[1] != null ? result[1].toString() : null);
            status.setInCall(result[2] != null ? result[2].toString() : null);
            return Optional.of(status);

        } catch (NoResultException e) {
            logger.warn("No result found for agentID: {}", pbxExt, e);
            return Optional.empty();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getAgentLiveStatus with agentID: {}", pbxExt, e);
            return Optional.empty();
        }

    }

    @Transactional
    public boolean updateAgentDetails(AgentStateRequest request) {
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query selectQuery = firstEntityManager.createNativeQuery(
                    "SELECT TOP 1 [id] FROM ivx.[agent_update_status] where TenantId=:tenantId and [pbxExt] = :pbxExt ORDER BY [rec_add_date] DESC");

            selectQuery.setParameter("pbxExt", request.getPbxExt());
            selectQuery.setParameter("tenantId", tenantId);


            String latestRecordId;
            try {                latestRecordId = (String) selectQuery.getSingleResult();
            } catch (Exception e) {
                e.printStackTrace();
                return false;
            }
            logger.error("LatestRecord ID : " + latestRecordId);
            Query updateQuery = firstEntityManager.createNativeQuery(AgentQueryConstant.UPDATE_AGENT_STATUS);
            updateQuery.setParameter("agentStatus", request.getAgentStatus());
            updateQuery.setParameter("tenantId", tenantId);

            updateQuery.setParameter("type", request.getType());
            if (request.getCampaignAgentState() != null) {
                String campaignId = request.getCampaignAgentState().getCampaignId();
                if (campaignId.isEmpty() || campaignId.contentEquals("null") || campaignId.equalsIgnoreCase(null)) {
                    updateQuery.setParameter("campaignId", "");
                } else {
                    updateQuery.setParameter("campaignId", CommonUtil.nullRemove(campaignId));
                }
            } else {
                updateQuery.setParameter("campaignId", "");
            }
            updateQuery.setParameter("id", latestRecordId);

            int result = updateQuery.executeUpdate();
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;

        }
    }

    public List<Map<String, Object>> getAllFeatures() {
        List<Map<String, Object>> features = new ArrayList<>();
        try {
            Map<String, Object> cacheEntries = SingletonCache.getInstance().getAll();

            for (Map.Entry<String, Object> entry : cacheEntries.entrySet()) {
                Map<String, Object> featureMap = new HashMap<>();
                featureMap.put("key", entry.getKey());
                featureMap.put("value", entry.getValue());
                features.add(featureMap);
            }
            logger.info("Fetched {} features from cache", features.size());

        } catch (Exception e) {
            logger.error("Error while fetching features from cache", e.getMessage());
        } finally {
            try {
                storeInMemory();
                logger.info("storeInMemory () executed after fetching features");
            } catch (Exception ex) {
                logger.warn("storeInMemory () failed", ex.getMessage());
            }
        }
        return features;
    }

    @PostConstruct
    private void storeInMemory() {
        List<Tenant> tenantList = getListOfTenantId();
        if (tenantList == null || tenantList.isEmpty()) {
            logger.warn("Tenant list is empty or null, nothing to process.");
            return;
        }
        for (Tenant tenant : tenantList) {
            String tenantId = tenant.getTenantId();
            FeatureResponse response = getFeatures(tenantId);
            if (response != null) {
                response.setTimeZone(tenant.getTimeZone());
                response.setTenantName(tenant.getTenantName());
                response.setSipTruck(tenant.getSipTruck());
                response.setTruckType(tenant.getTruckType());
                response.setProgressiveDialplan(tenant.getProgressiveDialplan());
                response.setPredictiveDialplan(tenant.getPredictiveDialplan());
                response.setQueueMusicFileName(tenant.getQueueMusicFileName());
                response.setWelcomeMusicFileName(tenant.getWelcomeMusicFileName());
                response.setWelcomeMusic(tenant.getWelcomeMusic());
                response.setOuterCallerId(tenant.getOuterCallerId());
                SingletonCache.getInstance().put(tenantId, response);
                logger.info("Cached features for tenant: " + tenantId);
            } else {
                logger.error("Feature Response is empty for tenantId: " + tenantId);
            }
        }
    }
    private String safeVal(Object obj) {
        if (obj == null) return "N/A";
        String s = obj.toString().trim();
        return s.isEmpty() ? "N/A" : s;
    }

    private List<Tenant> getListOfTenantId() {
        List<Tenant> tenants = new ArrayList<>();
        String sql = "SELECT TenantId, TimeZone, Name,sipTruck,truckType,progressiveDialplan,predictiveDialplan,queueMusic,welcomeMusic,isWelcome,outerCallerId FROM ivx.TenantInfo";

        try {
            Query query = firstEntityManager.createNativeQuery(sql);
            List<Object[]> results = query.getResultList();

            for (Object[] row : results) {
                String tenantId = safeVal(row[0]);
                String timeZone = safeVal(row[1]);
                String name = safeVal(row[2]);
                String sipTruck = safeVal(row[3]);
                String truckType = safeVal(row[4]);
                String progressiveDialplan = safeVal(row[5]);
                String predictiveDialplan = safeVal(row[6]);
                String queueMusicFileName = safeVal(row[7]);
                String welcomeMusicFileName = safeVal(row[8]);
                String welcomeMusic = safeVal(row[9]);
                String outerCallerId = safeVal(row[10]);

                tenants.add(new Tenant(
                        tenantId,
                        timeZone,
                        name,
                        progressiveDialplan,
                        predictiveDialplan,
                        sipTruck,
                        truckType,
                        queueMusicFileName,
                        welcomeMusicFileName,
                        welcomeMusic,outerCallerId
                ));
            }

            logger.info("Fetched {} tenant(s) from TenantInfo table.", tenants.size());

        } catch (Exception e) {
            logger.error("Error while fetching tenant list from database: {}", e.getMessage(), e);
        }

        return tenants;
    }


    private boolean updatePbxExtinAsterisk(String pbxExtn,String tenantId) {
        boolean status = false;
        String jsonPayload = "{\n" +
                "    \"extension\": \"" + pbxExtn + "\",\n" +
                "    \"password\": \"" + pbxExtn + "\",\n" +
                "    \"max_contacts\": \"" + 1 + "\",\n" +
                "    \"accountcode\": \"" + pbxExtn + "\",\n" +
                "    \"customer_code\": \"" + tenantId + "\",\n" +
                "    \"user_type\": \"" + "webrtc" + "\",\n" +
                "    \"default_ring_time\": \"" + "60" + "\",\n" +
                "    \"recording\": \"" + "y" + "\",\n" +
                "    \"intercom\": \"" + "y" + "\",\n" +
                "    \"outcall\": \"" + "y" + "\",\n" +
                "    \"inbound\": \"" + "y" + "\",\n" +
                "    \"dnd\": \"" + "n" + "\"\n" +
                "}";

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            //            RequestConfig requestConfig = RequestConfig.custom()
//                    .setConnectTimeout(5000)
//                    .setConnectionRequestTimeout(5000)
//                    .setSocketTimeout(5000)
//                    .build();
            //            httpPost.setConfig(requestConfig);
            HttpPost httpPost = new HttpPost(updateAgent);
            RequestConfig requestConfig = RequestConfig.custom()
                    .setConnectTimeout(30000)
                    .setSocketTimeout(60000)
                    .build();

//            HttpPost httpPost = new HttpPost(agentStatusApi);.
            httpPost.setConfig(requestConfig);
            httpPost.setHeader("Content-Type", "application/json");
            StringEntity requestEntity = new StringEntity(jsonPayload);
            httpPost.setEntity(requestEntity);
            logger.info("Request : " + " URL : " + httpPost + " payload : " + requestEntity + " request payload : " + jsonPayload);
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();
                if (responseCode == 200) {
                    status = true;
                } else {
                    status = false;
                }
                logger.info("Response Status Code: " + response.getStatusLine().getStatusCode());
                if (responseEntity != null) {
                    String responseBody = EntityUtils.toString(responseEntity);
                    logger.info(responseBody);
                }
            } catch (Exception e) {
                StringWriter str = new StringWriter();
                e.printStackTrace(new PrintWriter(str));
                logger.error("Exception :" + str.toString());
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
        }
        return status;
    }

    @Transactional
    public boolean deleteUser(String pbxExtn) throws Exception {
        boolean isdeleted = false;
        int value = 0;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.DELETE_USER_DET);
            queryObj.setParameter("PbxExt", pbxExtn);
            queryObj.setParameter("tenantId", tenantId);
            if (agentDetailInPbxExt(pbxExtn) == false) {
                isdeleted = true;
                return true;
            } else {
                value = queryObj.executeUpdate();
            }
            if (value > 0) {
                isdeleted = true;
            }
        } catch (Exception e) {
            logger.error("Error occured in UserManagementImpl::deleteUser" + e);
            return false;
        }

        return isdeleted;
    }

    @Transactional
    public boolean agentDetailInPbxExt(String pbxExtn) {
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("select count(*) from ivx.agent_skillset_mapping where TenantId=:tenantId and PbxExt=:PbxExt");
            queryObj.setParameter("PbxExt", pbxExtn);
            queryObj.setParameter("tenantId", tenantId);
            int count = ((Number) queryObj.getSingleResult()).intValue();
            return count > 0;
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementImpl::agentDetailInPbxExt", e);
            return false;
        }

    }


    @Transactional
    public Object[] getTopAgentRecord(String id) {
        String tenantId = TenantContext.getTenantId(); 

        String query = "SELECT TOP 1 [FirstName],[LastName] ,[UserId],[PBXExtn],[userGroup] FROM ivx.[usermanagement_det] where TenantId=:tenantId and UserId=:id";
        Query queryObj = firstEntityManager.createNativeQuery(query);
        queryObj.setParameter("tenantId", tenantId);

        queryObj.setParameter("id", id);
        try {
            return (Object[]) queryObj.getSingleResult();
        } catch (NoResultException e) {
            return null;
        }

    }

    @Override
    @Transactional
    public boolean userProfile(MultipartFile profile, String userId) {
        String tenantId = TenantContext.getTenantId(); 

        String queryObj = "UPDATE ivx.[usermanagement_det] SET [image] = :image where TenantId=:tenantId and UserId = :userId";

        Query query = firstEntityManager.createNativeQuery(queryObj);
        query.setParameter("tenantId", tenantId);

        query.setParameter("userId", userId);
        try {
            byte[] imageBytes = profile.getBytes();
            query.setParameter("image", imageBytes);
            int updatedRows = query.executeUpdate();
            return updatedRows > 0;
        } catch (IOException e) {
            logger.error("Error occurred in UserManagementImpl::userProfile", e);
            return false;
        }

    }

//    public byte[] getUserProfileImage(String userId) {
//        String queryObj = "SELECT [image] FROM ivx.[usermanagement_det] WHERE UserId = :userId";
//        Query query = firstEntityManager.createNativeQuery(queryObj);
//        query.setParameter("userId", userId);
//        Object result = query.getSingleResult();
//        return (byte[]) result;
//    }


    @Transactional
    public byte[] getUserProfileImage(String userId) {
        byte[] result = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            String queryObj = "SELECT [image] FROM ivx.[usermanagement_det]  where TenantId=:tenantId and UserId = :userId";
            Query query = firstEntityManager.createNativeQuery(queryObj);
            query.setParameter("userId", userId);
            query.setParameter("tenantId", tenantId);

            // Retrieve the result from the database
            result = (byte[]) query.getSingleResult();
        } catch (Exception e) {
            // Log the error and propagate exception if needed
            logger.error("Error on getProfileImage: " + e.getMessage());
        }

        return result; // Return result after the try-catch block
    }
}
