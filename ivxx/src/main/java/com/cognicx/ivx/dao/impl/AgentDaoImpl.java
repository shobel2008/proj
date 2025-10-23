package com.cognicx.ivx.dao.impl;

import com.cognicx.ivx.Dto.AgentCallSummaryDto;
import com.cognicx.ivx.Dto.AgentID;
import com.cognicx.ivx.Exception.ApplicationException;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.constant.*;
import com.cognicx.ivx.dao.AgentDao;
import com.cognicx.ivx.dao.CampaignDao;
import com.cognicx.ivx.response.FeatureResponse;
import com.cognicx.ivx.response.Response;
import com.cognicx.ivx.service.AsteriskService;
import com.cognicx.ivx.service.RedisService;
import com.cognicx.ivx.util.CommonUtil;
import com.cognicx.ivx.util.SingletonCache;
import com.cognicx.ivx.websocket.MissedCallEvent;
import com.cognicx.ivx.websocket.NotificationEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.*;
import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.hibernate.exception.LockAcquisitionException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Repository("AgentDao")
@Transactional
public class AgentDaoImpl implements AgentDao {


    private static final Logger logger = LogManager.getLogger(AgentDaoImpl.class);

    @Value("${agent.status.api}")
    private String agentStatusApi;

    @Value("${holdmusicadd}")
    private String holdmusicadd;


    @Value("${agent.external.hangup}")
    private String agentHangupAPI;

    @Value("${agent.mobile.user.hangup}")
    private String agentMobileUserHangupAPI;

    @Value("${queueFullStatus}")
    private String queueFullStatus;

    @Value("${agentSuperHangUp}")
    private String agentSuperHangUp;

    @Value("${ai.audio.socket.tenantid}")
    private String audioSocketTenantId;

    @Value("${asterisk.manager.host}")
    private String BASE_URL_LINK;

    @Value("${LOCAL_PATH_PREFIX}")
    private String LOCAL_PATH_PREFIX;

    @Value("${BASE_URL}")
    private String BASE_URL;

    @Value("${PREVIEW_BASE_URL}")
    private String PREVIEW_BASE_URL;

    @Value("${audiosocket.recording.base.url}")
    private String AUDIOSOCKET_RECORDING_BASE_URL;

    @Value("${audiosocket.api.url}")
    private String AUDIOSOCKET_API_URL;

    @Value("${defaultCampaign}")
    private String defaultCampaign;
    private final CloseableHttpClient httpClient;


    @Autowired
    private RedisService redisService;


    @Autowired
    private AsteriskService asteriskService;

    private final String USER_KEY = "UserDetail_";


    @PersistenceContext(unitName = ApplicationConstant.FIRST_PERSISTENCE_UNIT_NAME)
    public EntityManager firstEntityManager;

    @Autowired
    CampaignDao campaignDao;

    @Autowired
    @Qualifier("firstJdbcTemplate")
    JdbcTemplate firstJdbcTemplate;

    public AgentDaoImpl(CloseableHttpClient httpClient) {
        this.httpClient = httpClient;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public boolean createCallbackSchedule(CallBackScheduleRequest callBackScheduleRequest) {
        boolean isCreated = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            String actionId = getActionSequence();
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.INSERT_CALL_BACK_SCHEDULE);
            queryObj.setParameter("scheduledDate", callBackScheduleRequest.getScheduledDate());
            queryObj.setParameter("scheduledTime", callBackScheduleRequest.getScheduledTime());
            queryObj.setParameter("type", callBackScheduleRequest.getType());
            queryObj.setParameter("digitalNotification", callBackScheduleRequest.getDigitalNotification());
            queryObj.setParameter("dialplanOrQueue", callBackScheduleRequest.getDialplanOrQueue());
            queryObj.setParameter("AssignCampaign", callBackScheduleRequest.getCampaign());
            queryObj.setParameter("Agent", CommonUtil.nullRemove(callBackScheduleRequest.getAgent()));
            queryObj.setParameter("actionId", CommonUtil.nullRemove(callBackScheduleRequest.getActionId()));
            queryObj.setParameter("NewActionId", actionId);
            queryObj.setParameter("tenantId", tenantId);

            logger.info("ActionId: " + callBackScheduleRequest.getActionId() + "and New : " + actionId);
            String oldActionId = callBackScheduleRequest.getActionId();
            int insert = 0;
            int insertVal = 0;
            if (oldActionId == null || oldActionId.isEmpty() || oldActionId.equalsIgnoreCase("null")) {
                logger.info("Insert, no actionId is from the UI " + callBackScheduleRequest.getActionId());
            } else {
                insertVal = queryObj.executeUpdate();
                logger.info("Inserted rows: " + insertVal);
                logger.info("Insert New ActionId " + actionId);
                List<Object[]> resultList = new ArrayList<>();
                Query selectQuery = firstEntityManager.createNativeQuery(
                        "SELECT subskill_set, language,customer_mobile_number, reserve_1, reserve_2, reserve_3, reserve_4, reserve_5, reserve_6, reserve_7, " +
                                "reserve_8, reserve_9, reserve_10, reserve_11, reserve_12, agent_userid, disposition,outerCallerId " +
                                "FROM ivx.contact_det_new_1 WHERE TenantId=:tenantId and actionId = :actionId"
                );
                selectQuery.setParameter("actionId", oldActionId);
                selectQuery.setParameter("tenantId", tenantId);

                resultList = selectQuery.getResultList();

                if (resultList != null && !resultList.isEmpty()) {
                    Object[] obj = resultList.get(0);
                    Query insertQuery = firstEntityManager.createNativeQuery(
                            "INSERT INTO ivx.contact_det_new_1 (campaign_id, campaign_name, subskill_set, actionId, language, " +
                                    "call_status, call_retry_count, rec_upt_date, customer_mobile_number, campaign_stopstatus, reserve_1, reserve_2, " +
                                    "reserve_3, reserve_4, reserve_5, reserve_6, reserve_7, reserve_8, reserve_9, reserve_10, reserve_11, reserve_12, " +
                                    "agent_userid, disposition,outerCallerId,rec_add_dt,TenantId) VALUES (:campaign_id, :campaign_name, :subskill_set, :actionId, :language, :call_status, " +
                                    ":call_retry_count, :rec_upt_date, :customer_mobile_number, :campaign_stopstatus, :reserve_1, :reserve_2, :reserve_3, " +
                                    ":reserve_4, :reserve_5, :reserve_6, :reserve_7, :reserve_8, :reserve_9, :reserve_10, :reserve_11, :reserve_12, " +
                                    ":agent_userid, :disposition,:outerCallerId,GETDATE(),:tenantId)"
                    );

                    // Set parameters
                    insertQuery.setParameter("rec_upt_date", callBackScheduleRequest.getScheduledDate() + " " + callBackScheduleRequest.getScheduledTime());
                    String agent = callBackScheduleRequest.getAgent();
                    if (agent == null || agent.trim().isEmpty()) {
                        insertQuery.setParameter("call_status", "Scheduled");
                        insertQuery.setParameter("agent_userid", String.valueOf(obj[15]));
                    } else {
                        insertQuery.setParameter("call_status", "Scheduled");
                        insertQuery.setParameter("agent_userid", agent);
                    }
                    String campaignID = getCampaignId(callBackScheduleRequest.getCampaign());
                    insertQuery.setParameter("campaign_id", campaignID);
                    insertQuery.setParameter("campaign_name", callBackScheduleRequest.getCampaign());
                    insertQuery.setParameter("actionId", actionId);
                    insertQuery.setParameter("customer_mobile_number", String.valueOf(obj[2]));
                    insertQuery.setParameter("call_retry_count", "0");
                    insertQuery.setParameter("subskill_set", String.valueOf(obj[0]));
                    insertQuery.setParameter("language", String.valueOf(obj[1]));
                    insertQuery.setParameter("campaign_stopstatus", "NA");
                    insertQuery.setParameter("outerCallerId", String.valueOf(obj[17]));
                    for (int i = 1; i <= 12; i++) {
                        insertQuery.setParameter("reserve_" + i, CommonUtil.nullRemove(String.valueOf(obj[i + 2])));
                    }
                    insertQuery.setParameter("disposition", CommonUtil.nullRemove(String.valueOf(obj[16])));
                    insertQuery.setParameter("tenantId", tenantId);
                    // Execute insert query
                    insert = insertQuery.executeUpdate();


                    logger.info("Insert into contact det : " + insert);
                }
            }
            isCreated = insert > 0 && insertVal > 0;
            // Execute insert query
            boolean isUpdated = updateNextFollowUp(callBackScheduleRequest);
            if (isUpdated) {
                logger.info("Updated Successfully in CDR");
            } else {
                logger.error("Error Updated NextFollowUp in CDR");
            }

        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::createCallbackSchedule: ", e);
            isCreated = false;
        }
        return isCreated;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean updateNextFollowUp(CallBackScheduleRequest callBackScheduleRequest) {
        boolean updated = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            StringBuilder queryBuilder = new StringBuilder(
                    "UPDATE ivx.call_detail_report SET next_follow_up = :next_follow_up"
            );
            if (callBackScheduleRequest.getAgent() != null && !callBackScheduleRequest.getAgent().trim().isEmpty() && !callBackScheduleRequest.getAgent().equalsIgnoreCase("null")) {
                queryBuilder.append(", extn_number = :extn_number");
            }

            queryBuilder.append(" WHERE TenantId=:tenantId and action_id = :action_id");

            Query queryUpdObj = firstEntityManager.createNativeQuery(queryBuilder.toString());
            queryUpdObj.setParameter("next_follow_up", CommonUtil.nullRemove(callBackScheduleRequest.getScheduledDate() + " " + callBackScheduleRequest.getScheduledTime()));
            if (callBackScheduleRequest.getAgent() != null && !callBackScheduleRequest.getAgent().trim().isEmpty() && !callBackScheduleRequest.getAgent().equalsIgnoreCase("null")) {
                queryUpdObj.setParameter("extn_number", CommonUtil.nullRemove(callBackScheduleRequest.getAgent()));
            }
            queryUpdObj.setParameter("action_id", callBackScheduleRequest.getActionId());
            queryUpdObj.setParameter("tenantId", tenantId);
            int result = queryUpdObj.executeUpdate();
            if (result > 0) {
                updated = true;
            }
        } catch (NoResultException e) {
            logger.error("updateNextFollowUp: No result found - " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Error updating next follow up: " + e.getMessage(), e);
        }
        return updated;
    }


    @Transactional
    public String getCampaignId(String campaign) {
        String campaignId = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryUpdObj = firstEntityManager.createNativeQuery(
                    "SELECT [campaign_id] FROM ivx.[campaign_det] WHERE TenantId=:tenantId and name = :campaign"
            );
            queryUpdObj.setParameter("campaign", campaign);
            queryUpdObj.setParameter("tenantId", tenantId);

            Object result = queryUpdObj.getSingleResult();
            if (result != null) {
                campaignId = result.toString();
            }
        } catch (NoResultException e) {
            logger.error("No campaign found with the name: " + campaign);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return campaignId;
    }

    @Transactional
    public String agentAsteriskCampaignbasedLogin(AgentRequest userStatusRequest) {
        int insertVal = 0;
        int idValue = 0;
        String tenantId = TenantContext.getTenantId(); 

        StringBuilder combinedStatus = new StringBuilder();
        try {
            logger.info("Agent Asterisk Campaign based Login and logout : " + userStatusRequest);
            if (userStatusRequest == null) {
                throw new IllegalArgumentException("AgentRequest cannot be null");
            }
            idValue = getUserKey();
                String status = agentAsteriskOne(userStatusRequest);
                logAgentStatus(userStatusRequest.getAction(), status);
                combinedStatus.append(status).append("\n");
                storeResponseInDatabase(idValue, userStatusRequest, userStatusRequest.getQueueId(), userStatusRequest.getSkillSet(), userStatusRequest.getPbxExt(), combinedStatus.toString().trim());
                logger.warn("Agent action was " + userStatusRequest.getAction() + " for AgentID: {}. Status: {}", userStatusRequest.getAgentName(), status);
            return combinedStatus.toString().trim();
        } catch (IllegalArgumentException e) {
            logger.error("Invalid input provided: " + e.getMessage(), e);
            return "Invalid input provided";
        } catch (Exception e) {
            logger.error("Error occurred in agentAsteriskCampaignbasedLogin: " + e.getMessage(), e);
            return "An error occurred during processing";
        } finally {
            if (idValue > 0 && combinedStatus.length() > 0) {
                logger.info("Processed request for ID: " + idValue + " with status: " + combinedStatus.toString().trim());
            }

        }
    }


    private String agentAsteriskOne(AgentRequest agentRequest) {
        logger.info("Campaign login on redis and Queue ......");

        return updateAgentStatusRedisLive(agentRequest);

    }

    private String updateAgentStatusRedisLive(AgentRequest agentRequest) {
        try {
            // Determine queue name based on campaign ID
            String queueName;
            String campaignId = agentRequest.getCampaignId();
            String tenantId = agentRequest.getTenantId();

            // Safe check for null or empty campaign ID
            if (campaignId == null || campaignId.isEmpty() || campaignId.equalsIgnoreCase("null")) {
                queueName = getQueueName("Voice", agentRequest.getType(), agentRequest.getSkillSet(), agentRequest.getTenantId());
            } else {
                queueName = getQueueName("Voice_" + campaignId, agentRequest.getType(), agentRequest.getSkillSet(), agentRequest.getTenantId());
            }

            // Store queue name in agent request for future reference if needed
            agentRequest.setQueueId(queueName);

            // Create Redis key
            String redisSkillset = USER_KEY + agentRequest.getPbxExt();

            if (agentRequest == null ||agentRequest.getPbxExt() == null){
                return "error";
            }
            boolean redisOperationSuccess;

            // Check if key exists in Redis and update/create accordingly
            if (redisService.checkIsAlreadythere(redisSkillset)) {
                logger.info("Updating the value on the key: " + redisSkillset);
                redisOperationSuccess = redisService.updateRedisKey(redisSkillset, agentRequest);
            } else {
                logger.info("Creating new key in Redis: " + redisSkillset);
                redisOperationSuccess = redisService.createRedisKey(redisSkillset, agentRequest);
            }

            // Return appropriate response based on Redis operation result
            if (redisOperationSuccess) {
                return "Success";
            } else {
                logger.error("Failed to update/create Redis key: " + redisSkillset);
                return "Failed";
            }
        } catch (Exception e) {
            logger.error("Error in updateAgentStatusRedisLive: " + e.getMessage(), e);
            return "Error: " + e.getMessage();
        }
    }


    private boolean checkIsAlreadythere(String redisSkillset) {
        return true;
    }

    public String getQueueName(String channel, String routingType, String queueSubName, String tenantId) {
//        return "TenantId_" + tenantId + "_CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
    	 tenantId = TenantContext.getTenantId(); 

        if (routingType.equalsIgnoreCase("Inbound")) {
            routingType = "InBound";
        } else if (routingType.equalsIgnoreCase("OutBound")) {
            routingType = "OutBound";
        } else {
            routingType = "Blend";
        }
//        return "CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
      return "TenantId_" + tenantId + "_CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";

    }


    private void setQueryParameters(Query queryObj, int idValue, AgentRequest userStatusRequest, String queueId, String SkillSet, String actionId, String status) {
    	String tenantId = TenantContext.getTenantId(); 

    	queryObj.setParameter("id", idValue);
        queryObj.setParameter("agentName", userStatusRequest.getAgentName());
        queryObj.setParameter("status", userStatusRequest.getAction());

        queryObj.setParameter("pbxExt", userStatusRequest.getPbxExt());
        if (queueId == null) {
            queueId = "N/A";
            queryObj.setParameter("reason", "Initial login or logout");
        }
        queryObj.setParameter("queueId", queueId);
        if (actionId == null || actionId.isEmpty() || actionId.equalsIgnoreCase("null")) {
            queryObj.setParameter("actionId", userStatusRequest.getPbxExt());
        }
        queryObj.setParameter("actionId", actionId);
        queryObj.setParameter("reason", CommonUtil.nullRemove(userStatusRequest.getReason()));
        queryObj.setParameter("prevStatus", CommonUtil.nullRemove(userStatusRequest.getPrevAgentStatus()));
        queryObj.setParameter("prevreason", CommonUtil.nullRemove(userStatusRequest.getPrevReason()));
        queryObj.setParameter("currentStatus", CommonUtil.nullRemove(userStatusRequest.getCurrStatus()));
        queryObj.setParameter("asteriskStatus", status);
        String statusTime = userStatusRequest.getStatusTime();
        if (statusTime == null || statusTime.equalsIgnoreCase("null") || statusTime.isEmpty()) {
            statusTime = "00:00:00";
            queryObj.setParameter("statusTime", statusTime);
        } else {
            queryObj.setParameter("statusTime", CommonUtil.nullRemove(statusTime));
        }
        queryObj.setParameter("loginId", CommonUtil.nullRemove(userStatusRequest.getUserId()));
        queryObj.setParameter("type", CommonUtil.nullRemove(userStatusRequest.getType()));
        queryObj.setParameter("channel", CommonUtil.nullRemove(userStatusRequest.getChannel()));
        queryObj.setParameter("campaignId", CommonUtil.nullRemove(userStatusRequest.getCampaignId()));
        queryObj.setParameter("skillsetName", CommonUtil.nullRemove(SkillSet));
        queryObj.setParameter("tenantId", tenantId);
    }

    public String agentApi(String jsonPayload) {
        String isUpdate;
        String responseBody = null;


//        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            RequestConfig requestConfig = RequestConfig.custom()
                    .setConnectTimeout(30000)
                    .setSocketTimeout(60000)
                    .build();

            HttpPost httpPost = new HttpPost(agentStatusApi);
            httpPost.setConfig(requestConfig);

            httpPost.setHeader("Content-Type", "application/json");
            try {
                StringEntity requestEntity = new StringEntity(jsonPayload);
                httpPost.setEntity(requestEntity);
            }catch (Exception e){
                logger.error("Exception :" + e.toString());
            }

            logger.info("Request : URL : " + agentStatusApi + " payload : " + jsonPayload);
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();

                int responseCode = response.getStatusLine().getStatusCode();
                if (responseEntity != null) {
                    responseBody = EntityUtils.toString(responseEntity);
                    logger.info(responseBody);
                }

                if (responseCode == 200 && responseBody.contains("Success")) {
                    isUpdate = "Success";
                } else if (responseBody != null && responseBody.contains("Already there")) {
                    isUpdate = "alreadyLogin";
                } else if (responseBody != null && responseBody.contains("Not there")) {
                    isUpdate = "alreadyLogout";
                } else if (responseBody != null && (responseBody.contains("Interface not found") || responseBody.contains("Error"))) {
                    isUpdate = "alreadyLogout";
                } else if (responseBody != null && responseBody.contains("No such queue")) {
                    isUpdate = "NoQueue";
                } else {
                    isUpdate = "error";
                }

                logger.info("Response Status Code: " + response.getStatusLine().getStatusCode());

            } catch (Exception e) {
                StringWriter str = new StringWriter();
                e.printStackTrace(new PrintWriter(str));
                logger.error("Exception :" + str.toString());
                isUpdate = "error";
            }
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Exception :" + str.toString());
//            isUpdate = "error";
//        }

        logger.info("Status Update : " + isUpdate);
        return isUpdate;
    }


    public String audioSocketApiHandling(String customerNo, String actionId) {

        String tenantId = TenantContext.getTenantId();
        logger.info("audioSocketApiHandling::customerNo::{}::actionId::{} and tenantId {} ",customerNo,actionId,tenantId);

        String jsonPayload = buildAudioSocketJson(customerNo, actionId);

        String response = audiosocketApi(jsonPayload);

        int rows = insertAudioSocketLog(customerNo, actionId, buildFileUrl(actionId), response, tenantId);
        logger.info("AudioSocket log insert rows: {}", rows);

        return response;
    }

    private String buildFileUrl(String actionId) {
        return AUDIOSOCKET_RECORDING_BASE_URL + "M_" + actionId + ".wav";
    }
    @Transactional
    public int insertAudioSocketLog(String aninum, String uuid, String fileUrl, String apiResponse,String tenantId) {
        int rowsInserted = 0;
        try {
            Query query = firstEntityManager.createNativeQuery(
                    AgentQueryConstant.INSERT_AUDIO_SOCKET_LOG);

            query.setParameter("aninum", aninum);
            query.setParameter("uuid", uuid);
            query.setParameter("fileUrl", fileUrl);
            query.setParameter("apiResponse", apiResponse);
            query.setParameter("tenantId",tenantId);

            rowsInserted = query.executeUpdate();

            logger.info("✅ Inserted {} row(s) into Audio_Socket_Log [aninum={}, uuid={}, fileUrl={}]",
                    rowsInserted, aninum, uuid, fileUrl);

        } catch (Exception e) {
            logger.error("❌ Failed to insert AudioSocketLog [aninum={}, uuid={}, fileUrl={}]. Error: {}",
                    aninum, uuid, fileUrl, e.getMessage());
            // Transaction will rollback automatically because of @Transactional
            rowsInserted = 0;
        }
        return rowsInserted;
    }


    public String buildAudioSocketJson(String customerNo, String actionId) {
        String fileUrl = AUDIOSOCKET_RECORDING_BASE_URL
                + "M_" + actionId + ".wav";

        // Manually build JSON string
        String jsonPayload = "{"
                + "\"aninum\":\"" + customerNo + "\","
                + "\"uuid\":\"" + actionId + "\","
                + "\"file_URL\":\"" + fileUrl + "\""
                + "}";

        return jsonPayload;
    }

    public String audiosocketApi(String jsonPayload) {
        String isUpdate = null;
        String responseBody = null;

        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(30_000)
                .setSocketTimeout(60_000)
                .build();

        HttpPost httpPost = new HttpPost(AUDIOSOCKET_API_URL); // <- uses @Value URL
        httpPost.setConfig(requestConfig);
        httpPost.setHeader("Content-Type", "application/json");

        try {
            httpPost.setEntity(new StringEntity(jsonPayload, StandardCharsets.UTF_8));
        } catch (Exception e) {
            logger.error("Exception creating request entity for AUDIOSOCKET", e);
        }

        logger.info("Request: URL: {} | Payload: {}", AUDIOSOCKET_API_URL, jsonPayload);

        try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
            HttpEntity responseEntity = response.getEntity();
            int responseCode = response.getStatusLine().getStatusCode();

            if (responseEntity != null) {
                responseBody = EntityUtils.toString(responseEntity, StandardCharsets.UTF_8);
                logger.info("AUDIOSOCKET API Response Body: {}", responseBody);
            }
            logger.info("AUDIOSOCKET Response Status Code: {}", responseCode);

            return responseBody;
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception during HTTP execution: {}", str.toString());
            isUpdate = "error";
        }

        logger.info("Status Update: {}", isUpdate);
        return isUpdate;
    }


    @Transactional
    public List<AgentID> getAgentQueueIdandActionId(AgentRequest agentRequest) {
        List<AgentID> queueList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            String queryString = "exec T_GetAgentSkillData :pbxExt,:tenantId";
            Query queryObj1 = firstEntityManager.createNativeQuery(queryString);
            queryObj1.setParameter("pbxExt", agentRequest.getPbxExt());
            queryObj1.setParameter("tenantId", tenantId);
            @SuppressWarnings("unchecked")
            List<Object[]> resultList = queryObj1.getResultList();

            for (Object[] obj : resultList) {
                AgentID agentID = new AgentID();
                agentID.setQueueId(obj[0] != null ? obj[0].toString() : null);
                agentID.setActionId(obj[1] != null ? obj[1].toString() : null);
                agentID.setSkillsetName(obj[2] != null ? obj[2].toString() : null);
                agentID.setType(obj[3] != null ? obj[3].toString() : null);
                queueList.add(agentID);
            }
        } catch (Exception e) {
            logger.error("Error on getting Queue Id for this Agent pbxExt: " + agentRequest.getPbxExt(), e);
        }
        return queueList;
    }

    @Override
    public boolean holdMusicAdd(MusicAddRequest musicAddRequest) {
        boolean isUpdate = false;
        String actionId = getActionSequence();
        String tenantId = TenantContext.getTenantId(); 

        boolean success = createHoldMusicAddinDB(musicAddRequest, actionId);
        if (success) {
            logger.info("Success");
        } else {
            logger.info("Failure");
        }
        String jsonPayload = "{\n" +
                "    \"actionid\":\"" + actionId + "\",\n" +
                "    \"name\":\"" + musicAddRequest.getName() + "\",\n" +
                "    \"mode\":\"" + musicAddRequest.getMode() + "\",\n" +
                "    \"entry\":\"" + musicAddRequest.getUrl() + "\",\n" +
                "    \"customer_code\":\"" + "customer_code" + "\"\n" +
                "}";

//        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            //            RequestConfig requestConfig = RequestConfig.custom()
//                    .setConnectTimeout(5000)
//                    .setConnectionRequestTimeout(5000)
//                    .setSocketTimeout(5000)
//                    .build();
            //            httpPost.setConfig(requestConfig);
            HttpPost httpPost = new HttpPost(holdmusicadd);
            httpPost.setHeader("Content-Type", "application/json");
        try {
            StringEntity requestEntity = new StringEntity(jsonPayload);
            httpPost.setEntity(requestEntity);
            logger.info("Request : " + " URL : " + httpPost + " payload : " + requestEntity + " request payload : " + jsonPayload);

        }catch (Exception e){
            logger.error("Exception :" + e.toString());
        }
//            logger.info("Request : " + " URL : " + httpPost + " payload : " + requestEntity + " request payload : " + jsonPayload);
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();
                if (responseCode == 200) {
                    isUpdate = true;
                } else {
                    isUpdate = false;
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
                isUpdate = false;
            }


        return isUpdate;
    }

    @Transactional
    public boolean createHoldMusicAddinDB(MusicAddRequest musicAddRequest, String actionId) {
        boolean isCreated = false;
        String tenantId = TenantContext.getTenantId(); 

        int insert = 0;
        try {
            Query queryObj = firstEntityManager.createNativeQuery("Insert into ivx.musicadddetails(actionId,name,mode,url,TenantId)values (:actionId,:name,:mode,:url,:tenantId");
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("name", musicAddRequest.getName());
            queryObj.setParameter("mode", musicAddRequest.getMode());
            queryObj.setParameter("url", musicAddRequest.getUrl());
            queryObj.setParameter("tenantId", tenantId);
            insert = queryObj.executeUpdate();
            if (insert > 0) {
                isCreated = true;
            } else {
                isCreated = false;
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getActionSequence" + str.toString());
            isCreated = false;
        }
        return isCreated;
    }


    @Transactional
    public String getActionSequence() {
        String seq = null;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTIONID_SEQUENCE);
//            queryObj.setParameter("tenantId", tenantId);
            Object objResult = queryObj.getSingleResult();
            seq = String.valueOf(objResult);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getActionSequence" + str.toString());
        }
        return seq;
    }

    @Override
    @Transactional
    public List<Object[]> getCampaignDetforAgent(String pbxExt, String userType) {
        List<Object[]> resultList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.GET_CAMPAIGN_DET_BY_USERGROUP_FOR_AGENT);
            queryObj.setParameter("PbxExt", pbxExt);
            queryObj.setParameter("tenantId", tenantId);
//            queryObj.setParameter("groupType", userType);
//        queryObj.setParameter("type", "InBound");
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::getCampaignDetForAgent: ", e);
            return resultList;
        }
        return resultList;
    }

    private boolean checkUserGroupandType(String userGroup) {
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.GET_CAMPAIGN_DET_BY_USERGROUP_FOR_AGENT);
//            queryObj.setParameter("groupName", userGroup);
//            queryObj.setParameter("usergroupType")
//        }catch (Exception e){
//
//        }
        return true;
    }


    @Override
    @Transactional
    public List<String> getCampaignbyDialplan(String dialplan) {
        List<String> resultList = null;
        String tenantId = TenantContext.getTenantId();

        logger.info("Running campaign query with TenantId={}, Queue={}", tenantId, dialplan);

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.GET_CAMPAIGN_DET_BY_DIALPLAN);
            queryObj.setParameter("queue", dialplan);
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in AgentDaoImpl::getCampaignbyDialplan" + e);
            return resultList;
        }

        List<String> defaultKeywords = Arrays.asList(defaultCampaign.split("\\|"));

        return resultList.stream()
                .filter(value -> defaultKeywords.stream().anyMatch(value::contains))
                .collect(Collectors.toList());
    }

    @Override
    public String agentAsteriskMultiaction(AgentRequest agentRequest) {
        return null;
    }

    public String agentInboundLoginorLogoutHandling(AgentRequest userStatusRequest) {
        return null;
    }

    private void logAgentStatusChange(AgentRequest agentRequest) {
        // Implementation to log agent status change
        logger.info("Agent status changed - Agent ID: {}, Name: {}, Status: {}, Previous Status: {}, Reason: {}",
                agentRequest.getId(),
                agentRequest.getAgentName(),
                agentRequest.getCurrStatus(),
                agentRequest.getPrevAgentStatus(),
                agentRequest.getReason());
    }


//     updateAgentStatusInRedis(AgentRequest agentRequest);

    public String agentAsteriskMultiLogin(AgentRequest userStatusRequest) {
        try {
            logger.info("Login or Logout Agent Status: {}", userStatusRequest);
//            List<AgentID> agentIDList = getAgentQueueIdandActionId(userStatusRequest);
//            logger.info("Agent ID list: {}", agentIDList);
            int idValue = getUserKey();
            logger.info("Id value: {}", idValue);
            String status = executeAgentAsteriskMultiaction(userStatusRequest);
            logAgentStatus(userStatusRequest.getAction(), status);
            storeResponseInDatabase(idValue, userStatusRequest, userStatusRequest.getQueueId(), userStatusRequest.getSkillSet(), "N/A", status);
            return status;
        } catch (Exception e) {
            logger.error("Error occurred in agentAsteriskMultiLogin: {}", e.getMessage(), e);
        }


        return null; // Return null if no successful update occurred
    }

    @Transactional
    public List<String> getCampaignActiveQueue() {
        List<String> resultList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.GET_CAMPAIGN_ACTIVE_QUEUE);
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::getCampaignActiveQueue", e);
        }
        return resultList;
    }


    private boolean isValidQueueId(String queueId) {
        return queueId != null && !queueId.isEmpty() && !"null".equalsIgnoreCase(queueId);
    }

    @Transactional
    public void storeResponseInDatabase(int idValue, AgentRequest userStatusRequest, String queueId, String SkillSet, String actionId, String status) {
    	String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserStatusQueryConstant.INSERT_AGENT_UPDATE_STATUS);
            queryObj.setParameter("tenantId", tenantId);
            setQueryParameters(queryObj, idValue, userStatusRequest, queueId, SkillSet, actionId, status);
            int insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                logger.info("Successfully stored response in the database for AgentID: {}", userStatusRequest.getUserId());
            } else {
                logger.warn("Failed to store response in the database for AgentID: {}", userStatusRequest.getUserId());
            }
        } catch (Exception e) {
            logger.error("Error storeResponseInDatabase : " + e.getMessage());
        }
    }

    private List<AgentID> determineFinalAgentIDList(AgentRequest userStatusRequest, List<AgentID> agentIDList, boolean hasQueueId) {
        if (hasQueueId) {
            String queueId = userStatusRequest.getQueueId();

            // Ignore if queueId is null or "N/A"
            if (queueId.equalsIgnoreCase("null") || queueId == null || "N/A".equalsIgnoreCase(queueId.trim())) {
                return agentIDList;
            }

            return Collections.singletonList(new AgentID(queueId, userStatusRequest.getPbxExt()));
        }

        return agentIDList;
    }


    private String executeAgentAsteriskMultiaction(AgentRequest agentRequest) {

        String redisSkillset = USER_KEY + agentRequest.getPbxExt();
        boolean redisOperationSuccess;



        if (redisService.checkIsAlreadythere(redisSkillset)) {
            logger.info("Updating the value on the key: " + redisSkillset);
            redisOperationSuccess = redisService.updateRedisKey(redisSkillset, agentRequest);
        } else {
            logger.info("Creating new key in Redis: " + redisSkillset);
            redisOperationSuccess = redisService.createRedisKey(redisSkillset, agentRequest);
        }

        // Return appropriate response based on Redis operation result
        if (redisOperationSuccess) {
            return "Success";
        } else {
            logger.error("Failed to update/create Redis key: " + redisSkillset);
            return "Failed";
        }
    }


//    @Override
//    public String agentAsteriskMultiaction(AgentRequest agentRequest) {
//        String jsonPayload = null;
//        StringBuilder responseBuilder = new StringBuilder();
//
//        if (agentRequest.getQueueId() == null || agentRequest.getQueueId().isEmpty() || "null".equalsIgnoreCase(agentRequest.getQueueId())) {
//            List<AgentID> queueList = getAgentQueueIdandActionId(agentRequest);
//            logger.info("Queue List for this " + agentRequest.getAction() + " Agent PbxExt : " + agentRequest.getPbxExt() + " is " + queueList);
//
//            for (AgentID id : queueList) {
//                jsonPayload = createJsonPayload(id.getQueueId(), agentRequest.getPbxExt(), agentRequest.getUserId(), agentRequest.getReason(), agentRequest.getAction(), id.getActionId());
//                logger.info("Queue: " + jsonPayload);
//                String apiResponse = agentApi(jsonPayload);
//                responseBuilder.append(apiResponse).append("\n");
//            }
//        } else {
//            jsonPayload = createJsonPayload(agentRequest.getQueueId(), agentRequest.getPbxExt(), agentRequest.getUserId(), agentRequest.getReason(), agentRequest.getAction(), agentRequest.getPbxExt());
//            logger.info("Queue: " + jsonPayload);
//            return agentApi(jsonPayload);
//        }
//        return responseBuilder.toString().trim();
//    }

    private String createJsonPayload(String queueId, AgentRequest agentRequest) {
    	String tenantId = TenantContext.getTenantId(); 

        return createJsonPayload(queueId, agentRequest.getPbxExt(), agentRequest.getUserId(), agentRequest.getReason(), agentRequest.getAction(), agentRequest.getPbxExt(),tenantId);
    }

    private String createJsonPayload(String queueId, String agent, String agentName, String reason, String action, String actionId,String tenantId) {
        String actionIds = "0";
         tenantId = TenantContext.getTenantId(); 

        if (actionId == null || actionId.equalsIgnoreCase("null") || actionId.isEmpty()) {
            actionIds = agent;
        } else {
            actionIds = actionId;
        }

        return "{\n" +
                "    \"queue\": \"" + queueId + "\",\n" +
                "    \"agent\": \"" + agent + "\",\n" +
                "    \"agentname\": \"" + agentName + "\",\n" +
                "    \"reason\": \"" + reason + "\",\n" +
                "    \"action\": \"" + action + "\",\n" +
                "    \"actionid\": \"" + actionIds + "\"\n" +
                 "\"TenantId\":\"" + tenantId + "\""+
                "}";
    }

    @Override
    @Transactional
    public List<String> getDialplanList() {
        List<String> resultList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.GET_DIALPLAN_LIST);
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::getDialplanList", e);
        }
        return resultList;
    }

    @Override
    @Transactional
    public List<AgentInteractionRequest> filterAgentInteractionforall(FilterRequest filterRequest) {
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            String agentId = filterRequest.getAgentId();
            String role = getRole(agentId);
            String queryStr = "agent".equalsIgnoreCase(role) ? AgentInteractionQueryConstant.GET_LIST_REPORT_ALL : AgentInteractionQueryConstant.GET_LIST_REPORT_SUPERVISOR_ALL;
            Query queryObj = firstEntityManager.createNativeQuery(queryStr);
            queryObj.setParameter("tenantId", tenantId);
            setQueryParametersforAll(queryObj, filterRequest, agentId);
            List<Object[]> interactionlist = queryObj.getResultList();
            if (interactionlist != null && !interactionlist.isEmpty()) {
                for (Object[] obj : interactionlist) {


                        AgentInteractionRequest request = mapToAgentInteractionRequest(obj);
                        agentInteractionRequestList.add(request);


                }
            }
        } catch (Exception e) {
            logger.error("Failed to fetch data from AgentDaoImpl:filterAgentInteractionforall filter API", e);
            throw new ApplicationException(e.getMessage(), Response.Status.BAD_REQUEST);
        }
        return agentInteractionRequestList;
    }

    private void setQueryParametersforAll(Query queryObj, FilterRequest filterRequest, String agentId) {
    	String tenantId = TenantContext.getTenantId(); 

        queryObj.setParameter("agentId", agentId);
        queryObj.setParameter("startdate", filterRequest.getStartDate());
        queryObj.setParameter("enddate", filterRequest.getEndDate());
        queryObj.setParameter("direction", filterRequest.getDirection());
        queryObj.setParameter("disposition", CommonUtil.nullRemove(filterRequest.getDisposition()));
        queryObj.setParameter("tenantId", tenantId);

        int offset = filterRequest.getOffset();
        int limit = filterRequest.getLimit();

//        if (offset > 0 && limit > 0) {
//            offset = (offset - 1) * limit;
//        }
////
//        queryObj.setParameter("offset", offset);
//        queryObj.setParameter("limit", limit);
    }

    @Transactional
    public List<AgentInteractionRequest> filterAgentInteraction_bkp(FilterRequest filterRequest) {
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            String agentId = filterRequest.getAgentId();
            String role = getRole(agentId);

            String queryStr = "agent".equalsIgnoreCase(role) ? AgentInteractionQueryConstant.GET_LIST_REPORT : AgentInteractionQueryConstant.GET_LIST_REPORT_SUPERVISOR;
            Query queryObj = firstEntityManager.createNativeQuery(queryStr);
            queryObj.setParameter("tenantId", tenantId);
            setQueryParameters(queryObj, filterRequest, agentId);
            List<Object[]> interactionlist = queryObj.getResultList();
            if (interactionlist != null && !interactionlist.isEmpty()) {
                for (Object[] obj : interactionlist) {


                    AgentInteractionRequest request = mapToAgentInteractionRequest(obj);
                    agentInteractionRequestList.add(request);


                }
            }
        } catch (Exception e) {
            logger.error("Failed to fetch data from AgentDaoImpl:getAgentInteractionList filter API", e);
            throw new ApplicationException(e.getMessage(), Response.Status.BAD_REQUEST);
        }
        return agentInteractionRequestList;
    }
    
    @Override
    @Transactional
    public List<AgentInteractionRequest> filterAgentInteraction(FilterRequest filterRequest) {
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            String agentId = filterRequest.getAgentId();
            String role = getRole(agentId);

            String baseQuery = "agent".equalsIgnoreCase(role)
                    ? AgentInteractionQueryConstant.GET_LIST_REPORT
                    : AgentInteractionQueryConstant.GET_LIST_REPORT_SUPERVISOR; // Use BASE here

            StringBuilder finalQueryStr = new StringBuilder(baseQuery);

            // For supervisor, append agentId IN clause if agent list is provided
            if (!"agent".equalsIgnoreCase(role)) {
                List<String> selectedAgents = filterRequest.getAgent();
                if (selectedAgents != null && !selectedAgents.isEmpty()) {
                    finalQueryStr.append(" AND ai.agentId IN (");
                    for (int i = 0; i < selectedAgents.size(); i++) {
                        finalQueryStr.append(":agentParam").append(i);
                        if (i < selectedAgents.size() - 1) {
                            finalQueryStr.append(", ");
                        }
                    }
                    finalQueryStr.append(") ");
                }
            }

            // Append final pagination + ordering
            finalQueryStr.append("ORDER BY ai.rec_add_time DESC ")
                         .append("OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY");

            Query queryObj = firstEntityManager.createNativeQuery(finalQueryStr.toString());

            // Set required parameters
            queryObj.setParameter("tenantId", tenantId);
            queryObj.setParameter("agentId", agentId);
            queryObj.setParameter("startdate", filterRequest.getStartDate());
            queryObj.setParameter("enddate", filterRequest.getEndDate());
            queryObj.setParameter("direction", filterRequest.getDirection());
            queryObj.setParameter("disposition", filterRequest.getDisposition());
            queryObj.setParameter("offset", filterRequest.getOffset());
            queryObj.setParameter("limit", filterRequest.getLimit());

            // Set dynamic agent list parameters
            if (!"agent".equalsIgnoreCase(role)) {
                List<String> selectedAgents = filterRequest.getAgent();
                if (selectedAgents != null && !selectedAgents.isEmpty()) {
                    for (int i = 0; i < selectedAgents.size(); i++) {
                        queryObj.setParameter("agentParam" + i, selectedAgents.get(i));
                    }
                }
            }

            // Execute query and map results
            List<Object[]> interactionlist = queryObj.getResultList();
            if (interactionlist != null && !interactionlist.isEmpty()) {
                for (Object[] obj : interactionlist) {
                    AgentInteractionRequest request = mapToAgentInteractionRequest(obj);
                    agentInteractionRequestList.add(request);
                }
            }

        } catch (Exception e) {
            logger.error("Failed to fetch data from AgentDaoImpl:getAgentInteractionList filter API", e);
            throw new ApplicationException(e.getMessage(), Response.Status.BAD_REQUEST);
        }

        return agentInteractionRequestList;
    }

    
    

    private void setQueryParameters(Query queryObj, FilterRequest filterRequest, String agentId) {
    	String tenantId = TenantContext.getTenantId(); 

        queryObj.setParameter("agentId", agentId);
        queryObj.setParameter("startdate", filterRequest.getStartDate());
        queryObj.setParameter("enddate", filterRequest.getEndDate());
        queryObj.setParameter("direction", filterRequest.getDirection());
        queryObj.setParameter("disposition", CommonUtil.nullRemove(filterRequest.getDisposition()));
        queryObj.setParameter("tenantId", tenantId);
        //Ison change
        if (filterRequest.getAgent() != null && !filterRequest.getAgent().isEmpty()) {
            queryObj.setParameter("selectedAgents", filterRequest.getAgent());
        } else {
            queryObj.setParameter("selectedAgents", null);
        }

        int offset = filterRequest.getOffset();
        int limit = filterRequest.getLimit();

        if (offset > 0 && limit > 0) {
            offset = (offset - 1) * limit;
        }
        queryObj.setParameter("offset", offset);
        queryObj.setParameter("limit", limit);
    }

    private AgentInteractionRequest mapToAgentInteractionRequest(Object[] obj) {
        AgentInteractionRequest agentInteractionRequest = new AgentInteractionRequest();
        String tenantId = TenantContext.getTenantId(); 

//        agentInteractionRequest.setId(String.valueOf(obj[0]));
        agentInteractionRequest.setAniNumber(String.valueOf(obj[1]));
        agentInteractionRequest.setAgentId(String.valueOf(obj[2]));
        agentInteractionRequest.setActionId(String.valueOf(obj[3]));
        agentInteractionRequest.setDins(String.valueOf(obj[4]));
        agentInteractionRequest.setDate(String.valueOf(obj[5]));
        agentInteractionRequest.setArrivalTime(String.valueOf(obj[6]));
        agentInteractionRequest.setConnectedTime(String.valueOf(obj[7]));
        agentInteractionRequest.setDisconnectedTime(String.valueOf(obj[8]));
        agentInteractionRequest.setSkillGroup(String.valueOf(obj[9]));
        agentInteractionRequest.setChannel(String.valueOf(obj[10]));
        agentInteractionRequest.setCallStatus(String.valueOf(obj[11]));
        agentInteractionRequest.setDuration(String.valueOf(obj[12]));
        agentInteractionRequest.setDirection(String.valueOf(obj[13]));
        agentInteractionRequest.setRecording(String.valueOf(obj[14]));
        agentInteractionRequest.setDownload(String.valueOf(obj[15]));
        agentInteractionRequest.setDisposition(String.valueOf(obj[16]));
        agentInteractionRequest.setRecAddTime(String.valueOf(obj[17]));
        agentInteractionRequest.setId(String.valueOf(obj[21])); // [id]
        agentInteractionRequest.setCalluniqueid(String.valueOf(obj[23])); // [calluuid]
        agentInteractionRequest.setIsTranscript(String.valueOf(obj[24]));
        agentInteractionRequest.setTenantId(tenantId);

        return agentInteractionRequest;
    }


    @Override
    @Transactional
    public List<String> getDispositionList() {

        List<String> dispositionList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.GET_DISPOSITION_ALL);
            queryObj.setParameter("tenantId", tenantId);
            List<String> resultList = queryObj.getResultList();
            Set<String> uniqueDispositions = new LinkedHashSet<>();
            for (String dispItem : resultList) {
                if (dispItem != null && !dispItem.trim().isEmpty()) {
                    uniqueDispositions.add(dispItem.trim());
                }
            }
            dispositionList.addAll(uniqueDispositions);
        } catch (Exception e) {
            logger.error("Error occurred in getDispositionList: " + e.getMessage(), e);
        }
        return dispositionList;
    }

    @Override
    @Transactional
    public String getAudioFile(String id) {
        String file = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LINK);
            queryObj.setParameter("tenantId", tenantId);
            queryObj.setParameter("id", id);
            Object result = queryObj.getSingleResult();
            if (result != null) {
                file = result.toString();
            }
        } catch (NoResultException e) {
            logger.warn("No result found for id: " + id);
        } catch (Exception e) {
            logger.error("Error occurred in getAudioFile: " + e.getMessage(), e);
        }
        return file;
    }

    public String getLast10Digits(String mobileNumber) {
        if (mobileNumber == null || mobileNumber.length() < 9) {
            logger.info("The mobile number must have at least 10 digits.");
        }
        return mobileNumber.substring(mobileNumber.length() - 9);
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<CustomerInteraction> customerInteraction(String customerNo) {
        List<CustomerInteraction> agentInteractionRequestList = new ArrayList<>();
        List<Object[]> interactionlist;
        String tenantId = TenantContext.getTenantId(); 

        try {
            String last9Digits = getLast10Digits(customerNo);
            //where customer_mobile_number LIKE :customer_mobile_number
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_INTERACTION_LIST_CUSTOMERNO_SP);
            queryObj.setParameter("customerNo", "%" + last9Digits + "%");
            queryObj.setParameter("tenantId", tenantId);
//        queryObj.setParameter("customerNo", customerNo);
            interactionlist = queryObj.getResultList();

            if (interactionlist != null && !interactionlist.isEmpty()) {
                for (Object[] obj : interactionlist) {
                    CustomerInteraction customerInteraction = new CustomerInteraction();
                    customerInteraction.setId(String.valueOf(obj[0]));
                    customerInteraction.setAniNumber(String.valueOf(obj[1]));
                    customerInteraction.setAgentName(String.valueOf(obj[2]));
                    customerInteraction.setSkillSet(String.valueOf(obj[3]));
                    customerInteraction.setCallStatus(String.valueOf(obj[4]));
                    customerInteraction.setType(String.valueOf(obj[5]));
                    customerInteraction.setAudioFile(String.valueOf(obj[6]));
                    customerInteraction.setDisposition(String.valueOf(obj[8])); // Assuming index 8 is correct
                    customerInteraction.setDate(String.valueOf(obj[9]));
//                    agentInteractionRequest.setId(String.valueOf(obj[21])); // [id]
                    customerInteraction.setCalluniqueid(String.valueOf(obj[10])); // [calluuid]
                    customerInteraction.setIsTranscript(String.valueOf(obj[11]));

                    String file = String.valueOf(obj[6]);
                    if (file == null || file.isEmpty() || file.equalsIgnoreCase("null")) {
                        customerInteraction.setIsRecording("false");
                    } else {
                        customerInteraction.setIsRecording("true");
                    }

                    agentInteractionRequestList.add(customerInteraction);
                }
            }
        } catch (Exception e) {
            logger.error("Error : " + e.getMessage());
        }
        return agentInteractionRequestList;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public QueueDetails getQueueNameDet(String queueId) {
        QueueDetails queueDetails = new QueueDetails(); // Default values
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT skillName,ForceACW,acwseconds,autoanswer,NoAnswer from ivx.campaign_det where TenantId=:tenantId and campaign_id = :queueId");
            queryObj.setParameter("queueId", queueId);
            queryObj.setParameter("tenantId", tenantId);
            List<Object[]> resultList = queryObj.getResultList();

            if (!resultList.isEmpty()) {
                Object[] result = resultList.get(0);
                if (result != null && result.length == 5) {
                    queueDetails.setSkillName(CommonUtil.nullRemove(result[0].toString()));
                    queueDetails.setForceACW(CommonUtil.nullRemove(result[1].toString()));
                    queueDetails.setForceACWSec(CommonUtil.nullRemove(result[2].toString()));
                    queueDetails.setForceAnswerSec(CommonUtil.nullRemove(result[3].toString()));
                    queueDetails.setNoAnswer(CommonUtil.nullRemove(result[4]));
                }
            }

        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::getQueueNameDet: " + e.getMessage(), e);
        }
        return queueDetails;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public String getSupervisor(String loginId) {
        String supervisor = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT TOP 1 Supervisor FROM ivx.[agent_sup_mapping] where TenantId=:tenantId and Agent =:Agent");
            queryObj.setParameter("Agent", loginId);
            queryObj.setParameter("tenantId", tenantId);
            supervisor = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in AgentDaoIMPl::getSupervisor" + e);
            return supervisor;
        }
        return supervisor;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<String> getSupervisorList(String loginId) {
        List<String> supervisors = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT Supervisor FROM ivx.[agent_sup_mapping] WHERE TenantId=:tenantId and Agent = :Agent");
            queryObj.setParameter("Agent", loginId);
            queryObj.setParameter("tenantId", tenantId);
            supervisors = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::getSupervisor: " + e.getMessage(), e);
        }
        return supervisors;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public String getListCountforFilter(FilterRequest filterRequest) {
        String count = "0";  // Default to 0 in case of failure
        String tenantId = TenantContext.getTenantId(); 

        try {
            String role = getRole(filterRequest.getAgentId());
            Query queryObj;

            int offset = filterRequest.getOffset();
            int limit = filterRequest.getLimit(); // Default limit value

            if (offset > 0 && limit > 0) {
                offset = (offset - 1) * limit;
            }

            if ("Agent".equalsIgnoreCase(role)) {
                queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST_REPORT_COUNT);
                queryObj.setParameter("agentId", filterRequest.getAgentId());
                queryObj.setParameter("startdate", filterRequest.getStartDate());
                queryObj.setParameter("enddate", filterRequest.getEndDate());
                queryObj.setParameter("direction", filterRequest.getDirection());
                queryObj.setParameter("disposition", CommonUtil.nullRemove(filterRequest.getDisposition()));
                queryObj.setParameter("tenantId", tenantId);

//                queryObj.setParameter("offset", offset);
//                queryObj.setParameter("limit", limit);
            } else if ("Supervisor".equalsIgnoreCase(role)) {
                queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST_REPORT_SUPERVISOR_COUNT);
                queryObj.setParameter("agentId", filterRequest.getAgentId());
                queryObj.setParameter("startdate", filterRequest.getStartDate());
                queryObj.setParameter("enddate", filterRequest.getEndDate());
                queryObj.setParameter("direction", filterRequest.getDirection());
                queryObj.setParameter("disposition", CommonUtil.nullRemove(filterRequest.getDisposition()));
                queryObj.setParameter("tenantId", tenantId);

//                queryObj.setParameter("offset", offset);
//                queryObj.setParameter("limit", limit);
            } else {
                return count;  // If role is neither Agent nor Supervisor, return 0
            }

            logger.info("Offset: " + offset + " Limit: " + limit);

            Object singleResult = queryObj.getSingleResult();
            if (singleResult != null) {
                count = singleResult.toString();
            }
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::getListCountforFilter", e);
        }
        return count;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public String getListOfAgentSummaryCount(String agentId) {
        String count = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
//            String role = getRole(agentId);
            Query queryObj;

            if (agentId.equalsIgnoreCase("ALL")) {
                logger.info("Getting all agent summary count");
                queryObj = firstEntityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM (SELECT * FROM dbo.AgentInteractionView  UNION ALL  SELECT * FROM dbo.AgentInteractionHistoricalView) as CombinedInteractions "
                );
            } else {
                String role = getRole(agentId);

                if (role.equalsIgnoreCase("Agent")) {
                    queryObj = firstEntityManager.createNativeQuery(
                            "SELECT COUNT(*) FROM (SELECT * FROM dbo.AgentInteractionView  UNION ALL  SELECT * FROM dbo.AgentInteractionHistoricalView) as CombinedInteractions WHERE CombinedInteractions.TenantId=:tenantId and CombinedInteractions.agentId = :agentId"
                    );
                    queryObj.setParameter("agentId", agentId);
                    queryObj.setParameter("tenantId", tenantId);

                } else if (role.equalsIgnoreCase("Supervisor")) {
                    queryObj = firstEntityManager.createNativeQuery(
//                        "SELECT COUNT(*) " +
//                                "FROM ivx.agent_interaction AS ai " +
//                                "INNER JOIN ivx.agent_sup_mapping AS asm " +
//                                "ON ai.agentId = asm.Agent " +
//                                "WHERE asm.Supervisor = :agentId"

                            "WITH CombinedInteractions AS (SELECT * FROM dbo.AgentInteractionView  UNION ALL  SELECT * FROM dbo.AgentInteractionHistoricalView )" +
                                    "SELECT COUNT(*) FROM CombinedInteractions ai INNER JOIN ivx.agent_sup_mapping asm  ON ai.agentId = asm.Agent WHERE asm.Supervisor = :agentId AND ai.TenantId = :tenantId"
                    );
                    queryObj.setParameter("agentId", agentId);
                    queryObj.setParameter("tenantId", tenantId);

                } else {
                    count = "0";
                    return count;
                }
            }
            count = queryObj.getSingleResult().toString();
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::getListOfAgentSummaryCount", e);
            return "0";
        }
        return count;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public String getLeastStatus(String pbxExt) {
        String status = null;
//        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT TOP 1 status, currentStatus FROM ivx.agent_update_status WHERE pbxExt = :pbxExt ORDER BY rec_add_date DESC");
            queryObj.setParameter("pbxExt", pbxExt);


            Object[] result = (Object[]) queryObj.getSingleResult();
            String value1 = (String) result[0];
            String value2 = (String) result[1];

            if (value2 == null || value2.isEmpty()) {
                status = value1;
            } else {
                status = value2;
            }
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoIMPL::getLeastStatus", e);
        }
        return status;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<Object[]> dayActivity(String supervisor) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.AGENT_DAY_ACTIVITY);
            queryObj.setParameter("supervisor", supervisor);
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in AgentDaoIMPl::dayActivity" + e);
            return resultList;
        }
        return resultList;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public AgentStateRequest getAgentStatus(String loginId) {
        String queryString = AgentQueryConstant.GET_AGENT_STATE;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query query = firstEntityManager.createNativeQuery(queryString);
            query.setParameter("loginId", loginId);
            query.setParameter("tenantId", tenantId);
            List<Object[]> results = query.getResultList();
            if (results.isEmpty()) {
                logger.error("No result found for loginId: " + loginId);
                return new AgentStateRequest();
            }
            Object[] obj = results.get(0);
            AgentStateRequest request = new AgentStateRequest();
            request.setAgentName(String.valueOf(obj[0]));
            request.setLoginId(String.valueOf(obj[1]));
            request.setPbxExt(String.valueOf(obj[2]));
            request.setType(String.valueOf(obj[3]));
            request.setChannel(String.valueOf(obj[4]));
            request.setSkillset(String.valueOf(obj[5]));
            String status = String.valueOf(obj[6]);
            String currentStatus = String.valueOf(obj[7]);
            request.setAgentStatus(currentStatus);
            return request;
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementImpl::getAgentStatus for loginId: " + loginId, e);
        }

        return null;
    }

//    @Transactional
//    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
//    public String updateAgentStatusonRedis(AgentRequest userStatusRequest) {
//
//    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public String updateAgentStatus(AgentRequest userStatusRequest) {
        int insertVal = 0;
        String status = null;
        String tenantId = TenantContext.getTenantId(); 
        userStatusRequest.setTenantId(tenantId);

        try {
            int i = 0;
            logger.info("Update Agent Status : " + userStatusRequest.toString());
//            if (userStatusRequest.getCurrStatus()!=null) {
//                asteriskService.sendQueueAgentUpdateEvent(userStatusRequest.getPbxExt());
//                logger.info("Send queue event when Agent Status {} ," + userStatusRequest.toString());
//            }
            int idValue = getUserKey();
            logger.info("Id value: " + idValue);
            Query queryObj = firstEntityManager.createNativeQuery(UserStatusQueryConstant.INSERT_AGENT_UPDATE_STATUS);
            queryObj.setParameter("tenantId", tenantId);
            status = updatestatusonagent(userStatusRequest);
            logAgentStatus(userStatusRequest.getAction(), status);
            setQueryParameters(queryObj, idValue, userStatusRequest, userStatusRequest.getQueueId(), userStatusRequest.getSkillSet(), userStatusRequest.getActionId(), status);
            insertVal += queryObj.executeUpdate();
            if (insertVal > 0) {
                return status;
            }
            /*
            insertVal += queryObj.executeUpdate();

       if (insertVal > 0) {
           logger.info("DB Update successful, rows affected: {}", insertVal);

           // ✅ Only update Redis if DB update succeeded
           if (userStatusRequest.getCurrStatus() != null) {
               asteriskService.sendQueueAgentUpdateEvent(userStatusRequest.getPbxExt());
               logger.info("Sent queue event for Agent Status: {}", userStatusRequest);
           } else {
               logger.warn("Agent Status is null, skipping queue update.");
           }

           return status;
       } else {
           logger.warn("DB Update failed, no rows affected.");
       }


            */
        } catch (Exception e) {
            logger.error("Error occurred in updateAgentStatus: " + e.getMessage(), e);
            return null;
        } finally {
            logger.info("On updateAgentStatus finally block updating agent status on Redis: " + userStatusRequest.toString() +" Redis status : "+status);
            if (userStatusRequest.getCurrStatus() != null && status.equalsIgnoreCase("Success")) {
                asteriskService.sendQueueAgentUpdateEvent(userStatusRequest.getPbxExt());
                logger.info("Send queue event when Agent Status {} ," + userStatusRequest.toString());
            } else {
                logger.info("Agent Status is null");
            }
        }
        return null;
    }

    private String updatestatusonagent(AgentRequest agentRequest) {
        String campaignId = agentRequest.getCampaignId();
        String redisSkillset = USER_KEY + agentRequest.getPbxExt();
        boolean redisOperationSuccess;
        if (redisService.checkIsAlreadythere(redisSkillset)) {
            logger.info("Updating the value on the key: " + redisSkillset);
            redisOperationSuccess = redisService.updateRedisKey(redisSkillset, agentRequest);
        } else {
            logger.info("Creating new key in Redis: " + redisSkillset);
            redisOperationSuccess = redisService.createRedisKey(redisSkillset, agentRequest);
        }
        if (redisOperationSuccess) {
            return "Success";
        } else {
            logger.error("Failed to update/create Redis key: " + redisSkillset);
            return "Failed";
        }
    }

    private void logAgentStatus(String action, String status) {
        switch (status.toLowerCase()) {
            case "success":
                logger.info("Agent Status Update Successfully in Asterisk : " + action);
                break;
            case "alreadylogin":
                logger.info("Agent Status already login in Asterisk : " + action);
                break;
            case "alreadylogout":
                logger.info("Agent Status already logout in Asterisk : " + action);
                break;
            default:
                logger.info("Agent Status updated with unknown status: " + status);
                break;
        }
    }

    @Transactional
    public Integer getUserKey() {
        Long countVal;
        try {
            Query queryObj = firstEntityManager.createNativeQuery("select count(*) from ivx.agent_update_status");
            countVal = ((Number) queryObj.getSingleResult()).longValue(); // Ensure it's treated as a number
            logger.info("Count value: " + countVal);
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementDaoImpl::getUserKey", e);
            return 1; // Return 1 in case of an error
        }
        return countVal.intValue() + 1;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<AgentStatusRequest> getAgentStatusList() {
        List<Object[]> agentStatusList = new ArrayList<>();
        List<AgentStatusRequest> agentStatusRequestList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserStatusQueryConstant.GET_AGENT_DET);
            queryObj.setParameter("tenantId", tenantId);
            agentStatusList = queryObj.getResultList();
            if (agentStatusList != null && !agentStatusList.isEmpty()) {
                for (Object[] obj : agentStatusList) {
                    AgentStatusRequest statusRequest = new AgentStatusRequest();
                    statusRequest.setStatusId(String.valueOf(obj[0]));
                    statusRequest.setStatusName(String.valueOf(obj[1]));
                    statusRequest.setTenantId(String.valueOf(obj[2]));

                    agentStatusRequestList.add(statusRequest);
                }
            }
        } catch (Exception e) {
            logger.error("Failed to fetch data from AgentDaoImpl:getAgentStatusList" + e);
            throw new ApplicationException(ApplicationConstant.FAILED_TO_LIST_USER_STATUS, Response.Status.BAD_REQUEST);
        }
        return agentStatusRequestList;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<NotReadyRequest> getNotReadyStatusList() {
        List<Object[]> notReadyList = new ArrayList<>();
        List<NotReadyRequest> agentStatusRequestList = new ArrayList<>();
//        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(UserStatusQueryConstant.GET_NOT_READY);

            notReadyList = queryObj.getResultList();
            if (notReadyList != null && !notReadyList.isEmpty()) {
                for (Object[] obj : notReadyList) {
                    NotReadyRequest statusRequest = new NotReadyRequest();
                    statusRequest.setNotReadyCodeId(String.valueOf(obj[0]));
                    statusRequest.setNotReadyCodeDescription(String.valueOf(obj[1]));
                    statusRequest.setTenantId(String.valueOf(obj[2]));

                    agentStatusRequestList.add(statusRequest);
                }
            }
        } catch (Exception e) {
            logger.error("Failed to fetch data from AgentDaoImpl:getAgentStatusList" + e);
            throw new ApplicationException(ApplicationConstant.FAILED_TO_LIST_USER_STATUS, Response.Status.BAD_REQUEST);
        }
        return agentStatusRequestList;
    }

    //    @Override
//    public List<AgentInteractionRequest> getAgentInteractionList(String agentId, PageRequest request) {
//        List<Object[]> interactionlist = new ArrayList<>();
//        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
//        try {
//            String role = getRole(agentId);
//            if (!role.isEmpty() && role.equalsIgnoreCase("agent")) {
//                Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST);
//                queryObj.setParameter("agentId", agentId);
//                String offset = "0";
//                String limit = "0";
//                if (request.getOffset() > 0 && request.getLimit() > 0) {
//                    offset = String.valueOf(request.getOffset() * request.getLimit());
//                    limit = String.valueOf(request.getLimit());
//                    logger.info("OffSet : " + offset + "Limit : " + limit);
//                    queryObj.setParameter("offset", offset);
//                    queryObj.setParameter("limit", limit);
//                }else{
//                    logger.info("OffSet : " + request.getOffset() + "Limit : " + request.getLimit());
//                    queryObj.setParameter("offset", request.getOffset());
//                    queryObj.setParameter("limit", request.getLimit());
//                }
//                interactionlist = queryObj.getResultList();
//                if (interactionlist != null && !interactionlist.isEmpty()) {
//                    for (Object[] obj : interactionlist) {
//                        AgentInteractionRequest agentInteractionRequest = new AgentInteractionRequest();
//                        agentInteractionRequest.setId(String.valueOf(obj[0]));
//                        agentInteractionRequest.setAniNumber(String.valueOf(obj[1]));
//                        agentInteractionRequest.setAgentId(String.valueOf(obj[2]));
//                        agentInteractionRequest.setActionId(String.valueOf(obj[3]));
//                        agentInteractionRequest.setDins(String.valueOf(obj[4]));
//                        agentInteractionRequest.setDate(String.valueOf(obj[5]));
//                        agentInteractionRequest.setArrivalTime(String.valueOf(obj[6]));
//                        agentInteractionRequest.setConnectedTime(String.valueOf(obj[7]));
//                        agentInteractionRequest.setDisconnectedTime(String.valueOf(obj[8]));
//                        agentInteractionRequest.setSkillGroup(String.valueOf(obj[9]));
//                        agentInteractionRequest.setChannel(String.valueOf(obj[10]));
//                        agentInteractionRequest.setCallStatus(String.valueOf(obj[11]));
//                        agentInteractionRequest.setDuration(String.valueOf(obj[12]));
//                        agentInteractionRequest.setDirection(String.valueOf(obj[13]));
//                        agentInteractionRequest.setRecording(String.valueOf(obj[14]));
//                        agentInteractionRequest.setDownload(String.valueOf(obj[15]));
//                        agentInteractionRequest.setDisposition(String.valueOf(obj[16]));
//                        agentInteractionRequest.setRecAddTime(String.valueOf(obj[17]));
//                        agentInteractionRequestList.add(agentInteractionRequest);
//                    }
//                }
//            } else {
//                List<String> agentIds = new ArrayList<>();
//                agentIds = getAgentMapSupList(agentId);
//                for (String agent : agentIds) {
//                    Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST);
//                    queryObj.setParameter("agentId", agent);
//                    String offset = "0";
//                    String limit = "0";
//                    if (request.getOffset() > 0 && request.getLimit() > 0) {
//                        offset = String.valueOf(request.getOffset() * request.getLimit());
//                        limit = String.valueOf(request.getLimit());
//                        logger.info("OffSet : " + offset + "Limit : " + limit);
//                        queryObj.setParameter("offset", offset);
//                        queryObj.setParameter("limit", limit);
//                    }else{
//                        logger.info("OffSet : " + request.getOffset() + "Limit : " + request.getLimit());
//                        queryObj.setParameter("offset", request.getOffset());
//                        queryObj.setParameter("limit", request.getLimit());
//                    }
//                    interactionlist = queryObj.getResultList();
//                    if (interactionlist != null && !interactionlist.isEmpty()) {
//                        for (Object[] obj : interactionlist) {
//                            AgentInteractionRequest agentInteractionRequest = new AgentInteractionRequest();
//                            agentInteractionRequest.setId(String.valueOf(obj[0]));
//                            agentInteractionRequest.setAniNumber(String.valueOf(obj[1]));
//                            agentInteractionRequest.setAgentId(String.valueOf(obj[2]));
//                            agentInteractionRequest.setActionId(String.valueOf(obj[3]));
//                            agentInteractionRequest.setDins(String.valueOf(obj[4]));
//                            agentInteractionRequest.setDate(String.valueOf(obj[5]));
//                            agentInteractionRequest.setArrivalTime(String.valueOf(obj[6]));
//                            agentInteractionRequest.setConnectedTime(String.valueOf(obj[7]));
//                            agentInteractionRequest.setDisconnectedTime(String.valueOf(obj[8]));
//                            agentInteractionRequest.setSkillGroup(String.valueOf(obj[9]));
//                            agentInteractionRequest.setChannel(String.valueOf(obj[10]));
//                            agentInteractionRequest.setCallStatus(String.valueOf(obj[11]));
//                            agentInteractionRequest.setDuration(String.valueOf(obj[12]));
//                            agentInteractionRequest.setDirection(String.valueOf(obj[13]));
//                            agentInteractionRequest.setRecording(String.valueOf(obj[14]));
//                            agentInteractionRequest.setDownload(String.valueOf(obj[15]));
//                            agentInteractionRequest.setDisposition(String.valueOf(obj[16]));
//                            agentInteractionRequest.setRecAddTime(String.valueOf(obj[17]));
//                            agentInteractionRequestList.add(agentInteractionRequest);
//                        }
//                    }
//                }
//            }
//        } catch (Exception e) {
//            logger.error("Failed to fetch data from AgentDaoImpl:getAgentInteractionList" + e);
//            throw new ApplicationException(e.getMessage(), Response.Status.BAD_REQUEST);
//        }
//        return agentInteractionRequestList;
//    }
    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<AgentInteractionRequest> getAgentInteractionList(String agentId,String tenantId, PageRequest request) {
        List<Object[]> interactionlist = new ArrayList<>();
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
         tenantId = TenantContext.getTenantId();

        try {
            String role = getRole(agentId);
            if (!role.isEmpty() && role.equalsIgnoreCase("agent")) {
                Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST);
                queryObj.setParameter("tenantId", tenantId);
                interactionlist = fetchAgentInteractions(agentId, request, queryObj);
            } else if (!role.isEmpty() && role.equalsIgnoreCase("Supervisor")) {
                Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST_FOR_SUPERVISOR);
                queryObj.setParameter("tenantId", tenantId);
                interactionlist = fetchAgentInteractions(agentId, request, queryObj);
            } else {
                interactionlist = new ArrayList<>();
            }

            if (interactionlist != null && !interactionlist.isEmpty()) {
                for (Object[] obj : interactionlist) {
                    AgentInteractionRequest agentInteractionRequest = new AgentInteractionRequest();

//                    agentInteractionRequest.setoldId(String.valueOf(obj[0]));
                        agentInteractionRequest.setAniNumber(String.valueOf(obj[1]));
                        agentInteractionRequest.setAgentId(String.valueOf(obj[2]));
                        try {
                            String actionId;

                            if (obj[3] != null && !obj[3].toString().trim().isEmpty()) {
                                actionId = obj[3].toString().trim();
                                logger.info("Using actionId from DB: {}", actionId);
                            } else {
                                actionId = UUID.randomUUID().toString();
                                logger.info("actionId from DB was null or empty. Generated new actionId: {}", actionId);
                            }

                            agentInteractionRequest.setActionId(actionId);

                        } catch (Exception e) {
                            String fallbackActionId = UUID.randomUUID().toString();
                            agentInteractionRequest.setActionId(fallbackActionId);
                            logger.error("Error while extracting or setting actionId. Fallback actionId: {}", fallbackActionId, e);
                        }
                        agentInteractionRequest.setDins(String.valueOf(obj[4]));
                        agentInteractionRequest.setDate(String.valueOf(obj[5]));
                        agentInteractionRequest.setArrivalTime(String.valueOf(obj[6]));
                        agentInteractionRequest.setConnectedTime(String.valueOf(obj[7]));
                        agentInteractionRequest.setDisconnectedTime(String.valueOf(obj[8]));
                        agentInteractionRequest.setSkillGroup(String.valueOf(obj[9]));
                        agentInteractionRequest.setChannel(String.valueOf(obj[10]));
                        agentInteractionRequest.setCallStatus(String.valueOf(obj[11]));
                        agentInteractionRequest.setDuration(String.valueOf(obj[12]));
                        agentInteractionRequest.setDirection(String.valueOf(obj[13]));
                        agentInteractionRequest.setRecording(String.valueOf(obj[14]));
                        agentInteractionRequest.setDownload(String.valueOf(obj[15]));
                        agentInteractionRequest.setDisposition(String.valueOf(obj[16]));
                        agentInteractionRequest.setRecAddTime(String.valueOf(obj[17]));
//                    agentInteractionRequest.setA(String.valueOf(obj[18])); // [acwsec]
//                    agentInteractionRequest.setD(String.valueOf(obj[19])); // [disconnectparty]
//                    agentInteractionRequest.set(String.valueOf(obj[20])); // [VVDNqueueId]
                        agentInteractionRequest.setId(String.valueOf(obj[21])); // [id]
                        agentInteractionRequest.setCalluniqueid(String.valueOf(obj[23])); // [calluuid]
                        agentInteractionRequest.setIsTranscript(String.valueOf(obj[24]));
                        agentInteractionRequest.setTenantId(tenantId);

                        agentInteractionRequestList.add(agentInteractionRequest);
                    }

            }
        } catch (Exception e) {
            logger.error("Failed to fetch data from AgentDaoImpl:getAgentInteractionList" + e);
            throw new ApplicationException(e.getMessage(), Response.Status.BAD_REQUEST);
        }
        return agentInteractionRequestList;
    }
    private List<Object[]> fetchAgentInteractionsALL(String agentId, PageRequest request, Query queryObj) {
        List<Object[]> interactionlist = new ArrayList<>();



        int offset = request.getOffset();
        int limit = request.getLimit(); // Default limit value

        if (request.getOffset() > 0 && request.getLimit() > 0) {
            offset = (request.getOffset() - 1) * request.getLimit();
            limit = request.getLimit();
        }

        logger.info("OffSet : " + offset + " Limit : " + limit);

        queryObj.setParameter("offset", offset);
        queryObj.setParameter("limit", limit);

        interactionlist = queryObj.getResultList();
        return interactionlist;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<AgentInteractionRequest> getAgentInteractionListForAll(String agentId,String tenantId, PageRequest request) {
        List<Object[]> interactionlist = new ArrayList<>();
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
         tenantId = Optional.ofNullable(TenantContext.getTenantId())
                .filter(s -> !s.trim().isEmpty())
                .orElse(audioSocketTenantId);

        try {
            if (agentId.equalsIgnoreCase("ALL")){

                Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST_ALL_FOR_AI);
                queryObj.setParameter("tenantId", tenantId);
                interactionlist = fetchAgentInteractionsALL(agentId, request, queryObj);
            } else {
                String role = getRole(agentId);
                if (!role.isEmpty() && role.equalsIgnoreCase("agent")) {
                    Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST_ALL);
                    queryObj.setParameter("tenantId", tenantId);
                    interactionlist = fetchAgentInteractionsforAll(agentId, request, queryObj);
                } else if (!role.isEmpty() && role.equalsIgnoreCase("Supervisor")) {
                    Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST_FOR_SUPERVISOR_ALL);
                    queryObj.setParameter("tenantId", tenantId);
                    interactionlist = fetchAgentInteractionsforAll(agentId, request, queryObj);
                } else {
                    interactionlist = new ArrayList<>();
                }
            }

            if (interactionlist != null && !interactionlist.isEmpty()) {
                for (Object[] obj : interactionlist) {
                    AgentInteractionRequest agentInteractionRequest = new AgentInteractionRequest();

//                    agentInteractionRequest.setId(String.valueOf(obj[0]));
                        agentInteractionRequest.setAniNumber(String.valueOf(obj[1]));
                        agentInteractionRequest.setAgentId(String.valueOf(obj[2]));
                        agentInteractionRequest.setActionId(String.valueOf(obj[3]));
                        agentInteractionRequest.setDins(String.valueOf(obj[4]));
                        agentInteractionRequest.setDate(String.valueOf(obj[5]));
                        agentInteractionRequest.setArrivalTime(String.valueOf(obj[6]));
                        agentInteractionRequest.setConnectedTime(String.valueOf(obj[7]));
                        agentInteractionRequest.setDisconnectedTime(String.valueOf(obj[8]));
                        agentInteractionRequest.setSkillGroup(String.valueOf(obj[9]));
                        agentInteractionRequest.setChannel(String.valueOf(obj[10]));
                        agentInteractionRequest.setCallStatus(String.valueOf(obj[11]));
                        agentInteractionRequest.setDuration(String.valueOf(obj[12]));
                        agentInteractionRequest.setDirection(String.valueOf(obj[13]));
                        agentInteractionRequest.setRecording(String.valueOf(obj[14]));
                        agentInteractionRequest.setDownload(String.valueOf(obj[15]));
                        agentInteractionRequest.setDisposition(String.valueOf(obj[16]));
                        agentInteractionRequest.setRecAddTime(String.valueOf(obj[17]));
                        agentInteractionRequest.setId(String.valueOf(obj[21])); // [id]
                        agentInteractionRequest.setCalluniqueid(String.valueOf(obj[23])); // [calluuid]
                        agentInteractionRequest.setIsTranscript(String.valueOf(obj[24]));
                        agentInteractionRequest.setTenantId(tenantId);

                        agentInteractionRequestList.add(agentInteractionRequest);
                    }
                }

        } catch (Exception e) {
            logger.error("Failed to fetch data from AgentDaoImpl:getAgentInteractionList" + e);
            throw new ApplicationException(e.getMessage(), Response.Status.BAD_REQUEST);
        }
        return agentInteractionRequestList;
    }


    private List<Object[]> fetchAgentInteractions(String agentId, PageRequest request, Query queryObj) {
        List<Object[]> interactionlist = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        queryObj.setParameter("agentId", agentId);
        queryObj.setParameter("tenantId", tenantId);

        int offset = request.getOffset();
        int limit = request.getLimit(); // Default limit value

//        if (request.getOffset() > 0 && request.getLimit() > 0) {
//            offset = (request.getOffset() - 1) * request.getLimit();
//            limit = request.getLimit();
//        }

        logger.info("OffSet : " + offset + " Limit : " + limit);

        queryObj.setParameter("offset", offset);
        queryObj.setParameter("limit", limit);

        interactionlist = queryObj.getResultList();
        return interactionlist;
    }


    public List<Object[]> fetchAgentInteractionsforAll(String agentId, PageRequest request, Query queryObj) {
        List<Object[]> interactionlist = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        queryObj.setParameter("agentId", agentId);
        queryObj.setParameter("tenantId", tenantId);

//        int offset = request.getOffset();
//        int limit = request.getLimit(); // Default limit value
//
//        if (request.getOffset() > 0 && request.getLimit() > 0) {
//            offset = (request.getOffset() - 1) * request.getLimit();
//            limit = request.getLimit();
//        }
//
//        logger.info("OffSet : " + offset + " Limit : " + limit);
//
//        queryObj.setParameter("offset", offset);
//        queryObj.setParameter("limit", limit);

        interactionlist = queryObj.getResultList();
        return interactionlist;
    }

    private List getAgentMapSupList(String agentId) {
        List<String> agentIds = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_IDS_SUP);
        queryObj.setParameter("agentId", agentId);
        queryObj.setParameter("tenantId", tenantId);

        agentIds = queryObj.getResultList();
        return agentIds;
    }

    
    public List getAgentIdsForSupervisor(String agentId) {
        List<String> agentIds = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_IDS_SUP);
        queryObj.setParameter("agentId", agentId);
        queryObj.setParameter("tenantId", tenantId);

        agentIds = queryObj.getResultList();
        return agentIds;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<AgentInteractionRequest> getAgentInteractionListQA(String tenantId, PageRequest request) {
        List<Object[]> interactionlist = new ArrayList<>();
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
        tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST_FOR_QA);
            queryObj.setParameter("tenantId", tenantId);
            interactionlist = fetchAgentInteractionsQA(request, queryObj);


            if (interactionlist != null && !interactionlist.isEmpty()) {
                for (Object[] obj : interactionlist) {
                    AgentInteractionRequest agentInteractionRequest = new AgentInteractionRequest();

//                    agentInteractionRequest.setoldId(String.valueOf(obj[0]));
                    agentInteractionRequest.setAniNumber(String.valueOf(obj[1]));
                    agentInteractionRequest.setAgentId(String.valueOf(obj[2]));
                    try {
                        String actionId;

                        if (obj[3] != null && !obj[3].toString().trim().isEmpty()) {
                            actionId = obj[3].toString().trim();
                            logger.info("Using actionId from DB: {}", actionId);
                        } else {
                            actionId = UUID.randomUUID().toString();
                            logger.info("actionId from DB was null or empty. Generated new actionId: {}", actionId);
                        }

                        agentInteractionRequest.setActionId(actionId);

                    } catch (Exception e) {
                        String fallbackActionId = UUID.randomUUID().toString();
                        agentInteractionRequest.setActionId(fallbackActionId);
                        logger.error("Error while extracting or setting actionId. Fallback actionId: {}", fallbackActionId, e);
                    }
                    agentInteractionRequest.setDins(String.valueOf(obj[4]));
                    agentInteractionRequest.setDate(String.valueOf(obj[5]));
                    agentInteractionRequest.setArrivalTime(String.valueOf(obj[6]));
                    agentInteractionRequest.setConnectedTime(String.valueOf(obj[7]));
                    agentInteractionRequest.setDisconnectedTime(String.valueOf(obj[8]));
                    agentInteractionRequest.setSkillGroup(String.valueOf(obj[9]));
                    agentInteractionRequest.setChannel(String.valueOf(obj[10]));
                    agentInteractionRequest.setCallStatus(String.valueOf(obj[11]));
                    agentInteractionRequest.setDuration(String.valueOf(obj[12]));
                    agentInteractionRequest.setDirection(String.valueOf(obj[13]));
                    agentInteractionRequest.setRecording(String.valueOf(obj[14]));
                    agentInteractionRequest.setDownload(String.valueOf(obj[15]));
                    agentInteractionRequest.setDisposition(String.valueOf(obj[16]));
                    agentInteractionRequest.setRecAddTime(String.valueOf(obj[17]));
//                    agentInteractionRequest.setA(String.valueOf(obj[18])); // [acwsec]
//                    agentInteractionRequest.setD(String.valueOf(obj[19])); // [disconnectparty]
//                    agentInteractionRequest.set(String.valueOf(obj[20])); // [VVDNqueueId]
                    agentInteractionRequest.setId(String.valueOf(obj[21])); // [id]
                    agentInteractionRequest.setCalluniqueid(String.valueOf(obj[23])); // [calluuid]
                    agentInteractionRequest.setIsTranscript(String.valueOf(obj[24]));
                    agentInteractionRequest.setTenantId(tenantId);

                    agentInteractionRequestList.add(agentInteractionRequest);
                }

            }
        } catch (Exception e) {
            logger.error("Failed to fetch data from AgentDaoImpl:getAgentInteractionList" + e);
            throw new ApplicationException(e.getMessage(), Response.Status.BAD_REQUEST);
        }
        return agentInteractionRequestList;
    }

    private List<Object[]> fetchAgentInteractionsQA( PageRequest request, Query queryObj) {
        List<Object[]> interactionlist = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        queryObj.setParameter("tenantId", tenantId);

        int offset = request.getOffset();
        int limit = request.getLimit();
        logger.info("OffSet : " + offset + " Limit : " + limit);

        queryObj.setParameter("offset", offset);
        queryObj.setParameter("limit", limit);

        interactionlist = queryObj.getResultList();
        return interactionlist;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public String getRole(String agentId) {
        String role = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            if (!agentId.isEmpty()) {
                Query queryObj = firstEntityManager.createNativeQuery(UserManagementQueryConstant.GET_ROLE_BY_ID);
                queryObj.setParameter("agentId", agentId);
                queryObj.setParameter("tenantId", tenantId);

                role = String.valueOf(queryObj.getSingleResult());
            }
        } catch (Exception e) {
            logger.error("Error on getRole : " + e.getMessage());
        }
        return role;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public boolean notificationClear(String id, String userId) {
        boolean isCleared = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            if (id.equalsIgnoreCase("all")) {
                Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.NOTIFICATION_CLEAR_ALL);
                queryObj.setParameter("userId", userId);
                queryObj.setParameter("tenantId", tenantId);

                int insertval = queryObj.executeUpdate();
                if (insertval > 0) {
                    isCleared = true;
                }
            } else {
                Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.NOTIFICATION_CLEAR_BY_ID);
                queryObj.setParameter("uuid", id);
                queryObj.setParameter("tenantId", tenantId);

//                queryObj.setParameter("userId", userId);
                int insertval = queryObj.executeUpdate();
                if (insertval > 0) {
                    isCleared = true;
                }
            }
        } catch (Exception e) {
            logger.error("Exception error on notificationClear : agentDAO " + e.getMessage());
            isCleared = false;
        }
        return isCleared;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public boolean missedCallClear(String id, String userId) {
        boolean isCleared = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj;
            if (id.equalsIgnoreCase("all")) {
                queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.MISSED_CALL_CLEAR_ALL);
                queryObj.setParameter("userId", userId);
                queryObj.setParameter("tenantId", tenantId);

                int insertval = queryObj.executeUpdate();
                if (insertval > 0) {
                    isCleared = true;
                }
            } else {
                queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.MISSED_CALL_CLEAR_BY_ID);
                queryObj.setParameter("uuid", id);
                queryObj.setParameter("tenantId", tenantId);

                int insertval = queryObj.executeUpdate();
                if (insertval > 0) {
                    isCleared = true;
                }
            }
        } catch (Exception e) {
            logger.error("Exception error on missedCallClear : agentDAO " + e.getMessage(), e);
            isCleared = false;
        }
        return isCleared;
    }

//    public boolean missedCallClear(String id, String userId) {
//        boolean isCleared = false;
//        try {
//            firstEntityManager.getTransaction().begin();
//            Query queryObj;
//            if (id.equalsIgnoreCase("all")) {
//                queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.MISSED_CALL_CLEAR_ALL);
//                queryObj.setParameter("userId", userId);
//            } else {
//                queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.MISSED_CALL_CLEAR_BY_ID);
//                queryObj.setParameter("uuid", id);
////                queryObj.setParameter("userId", userId);
//            }
//
//            int insertval = queryObj.executeUpdate();
//            firstEntityManager.getTransaction().commit();
//            isCleared = insertval > 0;
//
//        } catch (IllegalArgumentException e) {
//            if (firstEntityManager != null && firstEntityManager.getTransaction().isActive()) {
//                firstEntityManager.getTransaction().rollback();
//            }
//            logger.error("Invalid parameter in missedCallClear: " + e.getMessage(), e);
//        } catch (PersistenceException e) {
//            if (firstEntityManager != null && firstEntityManager.getTransaction().isActive()) {
//                firstEntityManager.getTransaction().rollback();
//            }
//            logger.error("Persistence error in missedCallClear: " + e.getMessage(), e);
//        } catch (Exception e) {
//            if (firstEntityManager != null && firstEntityManager.getTransaction().isActive()) {
//                firstEntityManager.getTransaction().rollback();
//            }
//            logger.error("Unexpected error in missedCallClear: " + e.getMessage(), e);
//        } finally {
//            if (firstEntityManager != null && firstEntityManager.isOpen()) {
//                firstEntityManager.close();
//            }
//        }
//
//        return isCleared;
//    }


    @Override
    @Transactional
    public boolean missedCallStore(MissedCallEvent missedCallEvent) {
        boolean isCleared = false;
        String tenantId = TenantContext.getTenantId(); 


        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.INSERT_MISSED_CALL);
            queryObj.setParameter("uuid", missedCallEvent.getUuid());
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("userId", missedCallEvent.getUserId());
            queryObj.setParameter("customerNumber", missedCallEvent.getCustomerNumber());
            queryObj.setParameter("actionId", missedCallEvent.getActionId());
            queryObj.setParameter("type", missedCallEvent.getType());
            queryObj.setParameter("message", missedCallEvent.getMessage());

            int insertVal = queryObj.executeUpdate();

            if (insertVal > 0) {
                isCleared = true;
            }

        } catch (IllegalArgumentException e) {
            logger.error("Invalid parameter in missedCallStore: " + e.getMessage(), e);
        } catch (PersistenceException e) {
            logger.error("Persistence error in missedCallStore: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error in missedCallStore: " + e.getMessage(), e);
        }

        return isCleared;
    }

    @Transactional
    public List<MissedCallEvent> getAllMissedCalls(String userId) {
        List<MissedCallEvent> missedCalls = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 


        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.SELECT_ALL_MISSED_CALLS);
            queryObj.setParameter("userId", userId);
            queryObj.setParameter("tenantId", tenantId);


            List<Object[]> results = queryObj.getResultList();

            if (results.isEmpty()) {
                return new ArrayList<>();
            }
            for (Object[] result : results) {
                MissedCallEvent missedCallEvent = new MissedCallEvent();
                missedCallEvent.setUuid(String.valueOf(result[0]));
                missedCallEvent.setUserId(String.valueOf(result[1]));
                missedCallEvent.setCustomerNumber(String.valueOf(result[2]));
                missedCallEvent.setActionId(String.valueOf(result[3]));
                missedCallEvent.setType(String.valueOf(result[4]));
                missedCallEvent.setMessage(String.valueOf(result[5]));
                missedCallEvent.setTime(String.valueOf(result[6]));
                missedCalls.add(missedCallEvent);
            }
        } catch (IllegalArgumentException e) {
            logger.error("Invalid parameter in getAllMissedCalls: " + e.getMessage(), e);
        } catch (PersistenceException e) {
            logger.error("Persistence error in getAllMissedCalls: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error in getAllMissedCalls: " + e.getMessage(), e);
        }

        return missedCalls;
    }

    @Override
    @Transactional
    public List<NotificationEvent> getAllNotifications(String userId) {
        List<NotificationEvent> notifications = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.SELECT_ALL_NOTIFICATIONS);
            queryObj.setParameter("userId", userId);
            queryObj.setParameter("tenantId", tenantId);


            List<Object[]> results = queryObj.getResultList();
            if (results.isEmpty()) {
                return new ArrayList<>();
            }
            for (Object[] result : results) {
                NotificationEvent notificationEvent = new NotificationEvent();
                notificationEvent.setUuid(String.valueOf(result[0]));
                notificationEvent.setLoginId(String.valueOf(result[1]));
                notificationEvent.setMessage(String.valueOf(result[2]));
                notificationEvent.setTime(String.valueOf(result[3]));
                notifications.add(notificationEvent);
            }
        } catch (IllegalArgumentException e) {
            logger.error("Invalid parameter in getAllNotifications: " + e.getMessage(), e);
        } catch (PersistenceException e) {
            logger.error("Persistence error in getAllNotifications: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error in getAllNotifications: " + e.getMessage(), e);
        }

        return notifications;
    }


    @Override
    @Transactional
    public boolean notificationStore(NotificationEvent notificationEvent) {
        boolean isCleared = false;



        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.INSERT_NOTIFICATION);
            queryObj.setParameter("uuid", notificationEvent.getUuid());
            queryObj.setParameter("userId", notificationEvent.getLoginId());
            queryObj.setParameter("message", notificationEvent.getMessage());
            queryObj.setParameter("tenantId", notificationEvent.getTenantId());

            int insertVal = queryObj.executeUpdate();

            if (insertVal > 0) {
                isCleared = true;
            }

        } catch (IllegalArgumentException e) {
            logger.error("Invalid parameter in notificationStore: " + e.getMessage(), e);
        } catch (PersistenceException e) {
            logger.error("Persistence error in notificationStore: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error in notificationStore: " + e.getMessage(), e);
        }

        return isCleared;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public AgentInteractionRequest saveAgentInteraction(AgentInteractionRequest agentInteractionRequest) {
        int insertVal;


        try {
        	logger.info("Saving agent interaction with ANI: {}", agentInteractionRequest.getAniNumber());
//            int idValue = getUniqueId();
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.INSERT_AGENT_INTERACTION);

//            queryObj.setParameter("id", idValue);
            String tenantId = Optional.ofNullable(agentInteractionRequest.getTenantId())
                    .filter(s -> !s.trim().isEmpty())
                    .orElse(audioSocketTenantId);

// if the tenantId was taken from audioSocketTenantId, update the request object too
            if (tenantId.equals(audioSocketTenantId)) {
                agentInteractionRequest.setTenantId(audioSocketTenantId);
            }

            queryObj.setParameter("tenantId", tenantId);


            queryObj.setParameter("aniNumber", agentInteractionRequest.getAniNumber());
            queryObj.setParameter("agentId", agentInteractionRequest.getAgentId());
            try {
                String actionId = agentInteractionRequest.getActionId();

                if (actionId == null || actionId.trim().isEmpty()) {
                    actionId = UUID.randomUUID().toString();
                    agentInteractionRequest.setActionId(actionId); // update original object
                    logger.info("Generated new actionId: {}", actionId);
                } else {
                    logger.info("Existing actionId: {}", actionId);
                }

                queryObj.setParameter("actionId", actionId);

            } catch (Exception e) {
                String fallbackActionId = UUID.randomUUID().toString();
                logger.error("Error while setting actionId parameter. Using fallback actionId: {}", fallbackActionId, e);

                // Best effort: set fallback actionId
                queryObj.setParameter("actionId", fallbackActionId);
            }            queryObj.setParameter("dins", agentInteractionRequest.getDins());
            queryObj.setParameter("date", agentInteractionRequest.getDate());
            queryObj.setParameter("arrivalTime", agentInteractionRequest.getArrivalTime());
            queryObj.setParameter("connectedTime", CommonUtil.nullRemove(agentInteractionRequest.getConnectedTime()));
            queryObj.setParameter("disconnectedTime", agentInteractionRequest.getDisconnectedTime());
            String skillGroup = agentInteractionRequest.getSkillGroup();
            queryObj.setParameter("skillGroup", (skillGroup == null || skillGroup.isEmpty()) ? "Preview Dial" : skillGroup);
//            queryObj.setParameter("skillGroup", agentInteractionRequest.getSkillGroup());
            queryObj.setParameter("channel", agentInteractionRequest.getChannel());
            queryObj.setParameter("callStatus", agentInteractionRequest.getCallStatus());
            queryObj.setParameter("duration", agentInteractionRequest.getDuration());
            queryObj.setParameter("direction", agentInteractionRequest.getDirection());

            String downloadLink;
            boolean download;


            if (agentInteractionRequest.getRecording().equalsIgnoreCase("null") || agentInteractionRequest.getRecording().trim().isEmpty() || agentInteractionRequest.getRecording().isEmpty()) {
                downloadLink = "";
                download = false;
            } else if (agentInteractionRequest.getRecording().contains("cognicx_")
            &&     !(agentInteractionRequest.getRecording().contains("REC_"))
            ) {
                downloadLink = PREVIEW_BASE_URL +"/"+getTenantName(tenantId)+"/"+ agentInteractionRequest.getRecording() + ".wav";
                download = true;
            } else {
                if(agentInteractionRequest.getRecording().contains("socket")){
                    logger.info("Recording URL: " + agentInteractionRequest.getRecording());
                    downloadLink = getDownloadLinkforAudioSocket(agentInteractionRequest.getRecording());
                    logger.info("Download Link: " + downloadLink);
                    download = true;
                }else {
                    logger.info("Recording URL: " + agentInteractionRequest.getRecording());
                    downloadLink = getDownloadLink(agentInteractionRequest.getRecording(),tenantId);
                    download = true;
                }
            }

            queryObj.setParameter("recording", CommonUtil.nullRemove(downloadLink));
            queryObj.setParameter("download", download ? "true" : "false");
            queryObj.setParameter("calluuid", CommonUtil.nullRemove(agentInteractionRequest.getCalluniqueid()));


            // Convert the local file path to a URL
//            String downloadLink = getDownloadLink(agentInteractionRequest.getRecording());
//            queryObj.setParameter("recording", downloadLink);
//            queryObj.setParameter("download", agentInteractionRequest.getDownload());
            queryObj.setParameter("disposition", CommonUtil.nullRemove(agentInteractionRequest.getDisposition()));


//            else {
//                status = insertCallDetailRequest(agentInteractionRequest);
//                logger.info("Inserting in CDR Details");
//            }
//            } else {
//                status = insertCallDetailRequest(agentInteractionRequest);
//                logger.info("Inserting in CDR Details");
//            }
            insertVal = queryObj.executeUpdate();
            logger.info("Inserted in Interaction");

            if (insertVal > 0) {
                boolean status = false;
                if (agentInteractionRequest.getActionId() != null
                        && !agentInteractionRequest.getActionId().trim().isEmpty()
                        && !agentInteractionRequest.getActionId().equalsIgnoreCase("0")) {
                    logger.info("Checking actionId : " + agentInteractionRequest.getActionId() + " and UniqueId : " + agentInteractionRequest.getCalluniqueid() + " in CDR Details");
                    if (actionIdandUniqueId(agentInteractionRequest)) {
                        status = updateCallDetailRequest(agentInteractionRequest);
                        logger.info("Updating in CDR Details : " + status);
                    } else {
                        status = insertCallDetailRequest(agentInteractionRequest);
                    }

                    logger.info("Inserting in CDR Details : " + status);
                    if (status) {
                        logger.info("Added Successfully in CDR Table");
                    }
                    logger.info("Updating in CDR Details");
                }
                agentInteractionRequest.setId("-");
                agentInteractionRequest.setRecording(downloadLink);
                return agentInteractionRequest;
            }
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::saveAgentInteraction", e);
            throw new ApplicationException(e.toString(), Response.Status.INTERNAL_SERVER_ERROR);
        }
        return agentInteractionRequest;
    }

    private String getTenantName(String tenantIdByChannel) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantIdByChannel);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantIdByChannel);
                return ""; // fallback default
            }

            String tenantName = response.getTenantName();
            return tenantName;
//            return welcomeMusicVal != null && "true".equalsIgnoreCase(welcomeMusicVal); // assuming FeatureResponse has a boolean getter
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantIdByChannel);
            return "";
        } catch (Exception e) {
            logger.error("Unexpected error while fetching tenantName for tenantId: {}", tenantIdByChannel);
            return "";
        }

    }

    private String getDownloadLinkforAudioSocket(String recording) {
        if (recording == null || recording.trim().isEmpty()) {
            logger.info("Recording path is null or empty. Cannot generate download link.");
            return null;
        }

        try {
            logger.info("Received recording path: {}", recording);

            String fileName = recording.substring(recording.lastIndexOf('/') + 1);
            logger.info("Extracted file name: {}", fileName);

            String downloadLink = AUDIOSOCKET_RECORDING_BASE_URL + fileName;
            logger.info("Generated download link: {}", downloadLink);

            return downloadLink;

        } catch (Exception e) {
            logger.error("Failed to generate download link from recording path: {}", recording, e);
        }

        return null;
    }
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean actionIdandUniqueId(AgentInteractionRequest agentInteractionRequest) {
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query query;

            // Check if calluniqueid is present
            if (agentInteractionRequest.getCalluniqueid() != null) {
                // Query with action_id and uniqueid
                query = firstEntityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM ivx.call_detail_report WHERE TenantId=:tenantId and action_id=:action_id AND uniqueid=:uniqueid"
                );
                query.setParameter("tenantId", tenantId);

                query.setParameter("uniqueid", agentInteractionRequest.getCalluniqueid());
                query.setParameter("action_id", agentInteractionRequest.getActionId());

                // Log query and parameters
                logger.info("Executing query with action_id and uniqueid. action_id: {}, uniqueid: {}",
                        agentInteractionRequest.getActionId(), agentInteractionRequest.getCalluniqueid());
            } else {
                // Query with only action_id
                query = firstEntityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM ivx.call_detail_report WHERE TenantId=:tenantId and action_id=:action_id"
                );
                query.setParameter("action_id", agentInteractionRequest.getActionId());
                query.setParameter("tenantId", tenantId);


                // Log query and parameters
                logger.info("Executing query with only action_id. action_id: {}", agentInteractionRequest.getActionId());
            }

            Integer count = ((Number) query.getSingleResult()).intValue();
            logger.info("Query result count: {}", count);  // Log the result

            return count > 0;

        } catch (Exception e) {
            logger.error("Error in checking ActionId and UniqueId: {}", e.getMessage());
            return false;
        }

    }

//    private boolean insertCallDetail(AgentInteractionRequest agentInteractionRequest) {
//        boolean isUpdated = false;
//        try {
//            StringBuilder queryBuilder = new StringBuilder("INSERT INTO ivx.call_detail_report (direction, agent_disposition,call_type, action_id");
//
//
//            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
//                queryBuilder.append(", agent_id, agent_name, extn_number");
//            }
//
//            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("Missed Call")) {
//                queryBuilder.append(", call_status");
//                queryBuilder.append(", agent_call_handling_time");
//            }
//
//            queryBuilder.append(") VALUES (:direction, :agent_disposition,:call_type, :action_id");
//
//            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
//                queryBuilder.append(", :agent_id, :agent_name, :extn_number");
//            }
//
//            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("Missed Call")) {
//                queryBuilder.append(", :call_status");
//                queryBuilder.append(" ,:agent_call_handling_time");
//            }
//
//            queryBuilder.append(")");
//
//            Query queryObj = firstEntityManager.createNativeQuery(queryBuilder.toString());
//
//            queryObj.setParameter("direction", agentInteractionRequest.getDirection());
//            queryObj.setParameter("agent_disposition", agentInteractionRequest.getDisposition());
//            queryObj.setParameter("call_type", agentInteractionRequest.getChannel());
//            queryObj.setParameter("action_id", getActionSequence());
//
//            // Set parameters for agent_id, agent_name, extn_number if agentId is not empty or null
//            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
//                queryObj.setParameter("agent_id", agentInteractionRequest.getAgentId());
//
//                Object[] obj = getAgentDetails(agentInteractionRequest.getAgentId());
//                String name = String.valueOf(obj[0]) + " " + String.valueOf(obj[1]);
//                queryObj.setParameter("agent_name", name);
//                queryObj.setParameter("extn_number", String.valueOf(obj[2]));
//            }
//
//            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("Missed Call")) {
//                queryObj.setParameter("call_status", agentInteractionRequest.getCallStatus());
//                queryObj.setParameter("agent_call_handling_time", Time.valueOf("00:00:00"));
//            }
//
//            if (queryObj.executeUpdate() > 0) {
//                isUpdated = true;
//            }
//
//        } catch (Exception e) {
//            logger.error("Error on insertCallDetailRequest Agent Interaction: " + e.getMessage(), e);
//        } finally {
//            firstEntityManager.close();
//        }
//        return isUpdated;
//    }
//

//    private Integer checkActionIdIsPresentOrNot(String actionId) {
//        Integer maxVal = 0;
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTION_ID_AVAIL);
//            queryObj.setParameter("actionId", actionId);
//            Object result = queryObj.getSingleResult();
//            if (result != null) {
//                maxVal = (Integer) result;
//            } else {
//                maxVal = 0;
//            }
//        } catch (Exception e) {
//            logger.error("Error occurred in agentDaoImpl::checkActionIdIsPresentOrNot method: " + e.getMessage(), e);
//        }
//        return maxVal;
//    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean insertCallDetailRequest(AgentInteractionRequest agentInteractionRequest) {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
//            StringBuilder queryBuilder = new StringBuilder("UPDATE ivx.call_detail_report SET direction = :direction, agent_id = :agent_id, agent_disposition = :agent_disposition, skill_set = :skill_set, call_type = :call_type,agent_talk_time=:agent_talk_time,acw=:acw,ani=:ani ");
            StringBuilder queryBuilder = new StringBuilder(
                    "INSERT INTO ivx.call_detail_report " +
                            "(created_date,direction, agent_id, agent_disposition, skill_set, call_type, agent_talk_time, acw, ani, action_id, uniqueid, agent_call_handling_time,TenantId"
            );


            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("Missed Call")) {
                queryBuilder.append(", call_status");
            }

            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
                queryBuilder.append(", agent_name, extn_number");
            }

            queryBuilder.append(") VALUES (GETDATE(),:direction, :agent_id, :agent_disposition, :skill_set, :call_type, :agent_talk_time, :acw, :ani, :action_id, :uniqueid, :agent_call_handling_time,:tenantId");


            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("Missed Call")) {
                queryBuilder.append(", :call_status");
            }

            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
                queryBuilder.append(", :agent_name, :extn_number");
            }


            queryBuilder.append(")");


            logger.info("insertCallDetailRequest query : "+queryBuilder.toString());

//            queryBuilder.append(" WHERE action_id = :action_id and uniqueid=:uniqueid");
            Query queryObj = firstEntityManager.createNativeQuery(queryBuilder.toString());
            queryObj.setParameter("agent_id", agentInteractionRequest.getAgentId());
            queryObj.setParameter("ani", agentInteractionRequest.getAniNumber());
            String skillGroup = agentInteractionRequest.getSkillGroup();
            logger.info("Skillset Name  from UI : " + skillGroup);
            queryObj.setParameter("skill_set", (skillGroup == null || skillGroup.isEmpty()) ? "Preview Dial" : skillGroup);
//            queryObj.setParameter("skill_set", CommonUtil.nullRemove(agentInteractionRequest.getSkillGroup()));
            queryObj.setParameter("call_type", agentInteractionRequest.getDirection());
            queryObj.setParameter("direction", agentInteractionRequest.getDirection());
            queryObj.setParameter("agent_disposition", agentInteractionRequest.getDisposition());
            queryObj.setParameter("action_id", agentInteractionRequest.getActionId());
            queryObj.setParameter("uniqueid", agentInteractionRequest.getCalluniqueid());
            queryObj.setParameter("tenantId", tenantId);
            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("Missed Call")) {
                queryObj.setParameter("call_status", agentInteractionRequest.getCallStatus());
            }

            queryObj.setParameter("agent_call_handling_time", getCallHandlingTimeInteraction(agentInteractionRequest));
            queryObj.setParameter("acw", Time.valueOf("00:00:00"));


            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
                Object[] obj = getAgentDetails(agentInteractionRequest.getAgentId());
                String name = String.valueOf(obj[0]) + " " + String.valueOf(obj[1]);
                logger.info("Agent Name : " + name + ", Agent Id : " + agentInteractionRequest.getAgentId());
                queryObj.setParameter("agent_name", name);
                queryObj.setParameter("extn_number", String.valueOf(obj[2]));
            }
//            String ringTime = (String) getRunTime(agentInteractionRequest);
//
//            if (ringTime != null && !ringTime.isEmpty()) {
//                queryObj.setParameter("ring_time", Time.valueOf(ringTime));
//            } else {
//                queryObj.setParameter("ring_time", Time.valueOf("00:00:00"));
//            }

            if (agentInteractionRequest.getDuration().isEmpty() || agentInteractionRequest.getDuration() == null) {
                queryObj.setParameter("agent_talk_time", Time.valueOf("00:00:00"));
            } else {
                queryObj.setParameter("agent_talk_time", Time.valueOf(agentInteractionRequest.getDuration()));
            }

            if (queryObj.executeUpdate() > 0) {
                isUpdated = true;
            }

        } catch (Exception e) {
            logger.error("Error on insert CallDetailRequest Agent Interaction: " + agentInteractionRequest.getActionId() + e.getMessage(), e);
            isUpdated = false;
        }
        return isUpdated;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean updateCallDetailRequest(AgentInteractionRequest agentInteractionRequest) {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            // NPE Check for agentInteractionRequest
            if (agentInteractionRequest == null) {
                logger.error("AgentInteractionRequest is null in updateCallDetailRequest");
                return false;
            }

            // NPE Check for getCallStatus()
            String callStatus = agentInteractionRequest.getCallStatus();
            
            StringBuilder queryBuilder = new StringBuilder("UPDATE ivx.call_detail_report SET direction = :direction, agent_id = :agent_id, agent_disposition = :agent_disposition, call_type = :call_type,agent_talk_time=:agent_talk_time,acw=:acw,ani=:ani ");

            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("Missed Call")) {
                queryBuilder.append(", call_status = :call_status");
            }

            queryBuilder.append(", agent_call_handling_time =:agent_call_handling_time ");
            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
                queryBuilder.append(", agent_name = :agent_name, extn_number = :extn_number");
            }


            if (agentInteractionRequest.getCalluniqueid() != null ) {
                queryBuilder.append(" WHERE action_id = :action_id and uniqueid = :uniqueid and TenantId =:tenantId");

                // Log the query construction and parameters
                logger.info("Constructed query with action_id and uniqueid. Query: {}", queryBuilder.toString());
                logger.info("Query parameters: action_id = {}, uniqueid = {}",
                        agentInteractionRequest.getActionId(), agentInteractionRequest.getCalluniqueid());
            } else {
                queryBuilder.append(" WHERE action_id = :action_id and TenantId =:tenantId");

                // Log the query construction and parameters
                logger.info("Constructed query with only action_id. Query: {}", queryBuilder.toString());
                logger.info("Query parameters: action_id = {}", agentInteractionRequest.getActionId());
            }
            Query queryObj = firstEntityManager.createNativeQuery(queryBuilder.toString());
            queryObj.setParameter("agent_id", agentInteractionRequest.getAgentId());
            queryObj.setParameter("ani", agentInteractionRequest.getAniNumber());
//            String skillGroup = agentInteractionRequest.getSkillGroup();
//            queryObj.setParameter("skill_set", (skillGroup == null || skillGroup.isEmpty()) ? "Preview Dial" : skillGroup);
//            queryObj.setParameter("skill_set", CommonUtil.nullRemove(agentInteractionRequest.getSkillGroup()));
            queryObj.setParameter("call_type", agentInteractionRequest.getDirection());
            queryObj.setParameter("direction", agentInteractionRequest.getDirection());
            queryObj.setParameter("agent_disposition", agentInteractionRequest.getDisposition());
            queryObj.setParameter("action_id", agentInteractionRequest.getActionId());
//            queryObj.setParameter("uniqueid", agentInteractionRequest.getCalluniqueid());
            queryObj.setParameter("tenantId", tenantId);
            if (agentInteractionRequest.getCalluniqueid() != null) {
                queryObj.setParameter("uniqueid", agentInteractionRequest.getCalluniqueid());
            }
            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("Missed Call")) {
                queryObj.setParameter("call_status", agentInteractionRequest.getCallStatus());
            }

            queryObj.setParameter("agent_call_handling_time", getCallHandlingTimeInteraction(agentInteractionRequest));
            queryObj.setParameter("acw", Time.valueOf("00:00:00"));


            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
                Object[] obj = getAgentDetails(agentInteractionRequest.getAgentId());
                String name = String.valueOf(obj[0]) + " " + String.valueOf(obj[1]);
                logger.info("Agent Name : " + name + ", Agent Id : " + agentInteractionRequest.getAgentId());
                queryObj.setParameter("agent_name", name);
                queryObj.setParameter("extn_number", String.valueOf(obj[2]));
            }
//            String ringTime = (String) getRunTime(agentInteractionRequest);
//
//            if (ringTime != null && !ringTime.isEmpty()) {
//                queryObj.setParameter("ring_time", Time.valueOf(ringTime));
//            } else {
//                queryObj.setParameter("ring_time", Time.valueOf("00:00:00"));
//            }

            if (agentInteractionRequest.getDuration().isEmpty() || agentInteractionRequest.getDuration() == null) {
                queryObj.setParameter("agent_talk_time", Time.valueOf("00:00:00"));
            } else {
                queryObj.setParameter("agent_talk_time", Time.valueOf(agentInteractionRequest.getDuration()));
            }

            if (queryObj.executeUpdate() > 0) {
                isUpdated = true;
            }

        } catch (Exception e) {
            logger.error("Error on UpdateCallDetailRequest Agent Interaction: " + agentInteractionRequest.getActionId() + e.getMessage(), e);
            isUpdated = false;
        }
        return isUpdated;
    }

    @Transactional
    public Object[] getAgentDetails(String agentId) {
        Object[] agentDetails = new Object[3]; // Changed to 3 elements
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query query = firstEntityManager.createNativeQuery("SELECT FirstName, LastName, PBXExtn FROM ivx.[usermanagement_det] WHERE TenantId=:tenantId and UserId = :UserId");
            query.setParameter("UserId", agentId);
            query.setParameter("tenantId", tenantId);
            Object[] result = (Object[]) query.getSingleResult();
            if (result != null && result.length == 3) { // Ensure result is not null and has 3 elements
                agentDetails[0] = result[0];
                agentDetails[1] = result[1];
                agentDetails[2] = result[2];
            } else {
                logger.warn("Incomplete agent details retrieved for agentId: " + agentId);
            }
        } catch (NoResultException e) {
            logger.warn("No agent details found for agentId: " + agentId);
        } catch (Exception e) {
            logger.error("Error retrieving agent details for agentId: " + agentId, e);
        }
        return agentDetails;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean updateCallDetailRequestByDispositionUpdate(AgentDisposition agentDisposition) {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            // Create a native SQL query to update the call_detail_report table
            Query queryObj = firstEntityManager.createNativeQuery(
                    "UPDATE ivx.call_detail_report SET " +
                            "acw = :acw, " +
                            "agent_call_handling_time = :agent_call_handling_time, " +
                            "agent_disposition = :agent_disposition, " +
                            "disconnected_party = :disconnected_party,vdn_number=:vdn_number " +
                            "WHERE TenantId=:tenantId and action_id = :action_id and uniqueid=:uniqueid"
            );

            String acw = agentDisposition.getAcwsec();
            if (!acw.matches("\\d{2}:\\d{2}:\\d{2}")) {
                acw = "00:00:00";
            }
            logger.info("ACW in " + acw);
            
            queryObj.setParameter("acw", acw);
            queryObj.setParameter("agent_disposition", CommonUtil.nullRemove(agentDisposition.getDisposition()));
            queryObj.setParameter("disconnected_party", agentDisposition.getDisconnectParty());
            queryObj.setParameter("tenantId", tenantId);
            String time = getCallHandlingTime(agentDisposition);

            if (!time.matches("\\d{2}:\\d{2}:\\d{2}")) {
                time = "00:00:00";
            }

            logger.info("Agent call Handling Time : " + time);
            queryObj.setParameter("agent_call_handling_time", time);

//        /    String time = getCallHandlingTime(agentDisposition);
//            logger.info("Agent call Handling Time : "+time);
//            queryObj.setParameter("agent_call_handling_time", time);


            // queryObj.setParameter("vdn_number", CommonUtil.nullRemove(agentDisposition.getQueueId()));
            String skillGroup = agentDisposition.getQueueId();
            queryObj.setParameter("vdn_number", (skillGroup == null || skillGroup.isEmpty() || skillGroup.equalsIgnoreCase("null")) ? "Preview Dial" : skillGroup);
//            queryObj.setParameter("skill_set", (skillGroup == null || skillGroup.isEmpty()) ? "Preview Dial" : skillGroup);
//            queryObj.setParameter("skill_set", CommonUtil.nullRemove(getQueueNameDet(agentDisposition.getQueueId()).getSkillName()));
            queryObj.setParameter("action_id", agentDisposition.getActionId());
            queryObj.setParameter("uniqueid", agentDisposition.getCalluniqueid());
            queryObj.setParameter("tenantId", tenantId);
            int updatedRows = queryObj.executeUpdate();
            if (updatedRows > 0) {
                isUpdated = true;
            }

        } catch (Exception e) {
            // Log the error
            logger.error("Error on UpdateCallDetailRequestbyDispositionUpdate Agent Disposition : " + e.getMessage(), e);
            isUpdated = false;
        }
        return isUpdated;
    }

    private String getSkillName(String queueId) {
        String skillName = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT TOP 1 [skillName] FROM ivx.[skillset_det_new] WHERE TenantId=:tenantId and VDNQueueId = :queueId");
            queryObj.setParameter("queueId", queueId);
            queryObj.setParameter("tenantId", tenantId);
            skillName = (String) queryObj.getSingleResult();
            return skillName;
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getSkillName for queueId: " + queueId, e);
            return skillName;
        }
    }


    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss");

    public String getCallHandlingTimeInteraction(AgentInteractionRequest agentDisposition) {
        String arrivalTimeStr = agentDisposition.getArrivalTime(); // "2024-06-25 07:49:51.053"
        String disconnectedTimeStr = agentDisposition.getDisconnectedTime(); // "2024-06-25 07:50:04.473"
        String acwSecStr = "00:00:00"; // "20"
        if (arrivalTimeStr == null || disconnectedTimeStr == null || arrivalTimeStr.isEmpty() || disconnectedTimeStr.isEmpty()) {
            return "00:00:00";
        }
        try {
            LocalDateTime arrivalTime = LocalDateTime.parse(arrivalTimeStr, formatter);
            LocalDateTime disconnectedTime = LocalDateTime.parse(disconnectedTimeStr, formatter);
            LocalTime arrival = LocalTime.from(arrivalTime);
            LocalTime disconnect = LocalTime.from(disconnectedTime);
            logger.info("getCallHandlingTimeInteraction : " + arrival + " " + " " + disconnect);
            Duration duration = Duration.between(arrivalTime, disconnectedTime);
            LocalTime acwTime = LocalTime.parse(acwSecStr, DateTimeFormatter.ofPattern("HH:mm:ss"));
            logger.info("getCallHandlingTimeInteraction acwTime:" + acwTime);
            long totalSeconds = duration.getSeconds();
            long hours = totalSeconds / 3600;
            long minutes = ((totalSeconds % 3600) / 60);
            long seconds = totalSeconds % 60;
            return String.format("%02d:%02d:%02d", hours, minutes, seconds);
        } catch (Exception e) {
            // TODO: handle exception
            logger.info("Error In call handling Time" + e.getMessage());
            return "00:00:00";
        }
    }

    public String getCallHandlingTime(AgentDisposition agentDisposition) {
        String arrivalTimeStr = agentDisposition.getArrivalTime(); // "2024-06-25 07:49:51.053"
        String disconnectedTimeStr = agentDisposition.getDisconnectedTime(); // "2024-06-25 07:50:04.473"
        String acwSecStr = agentDisposition.getAcwsec(); // "20"
        if (arrivalTimeStr == null || disconnectedTimeStr == null || arrivalTimeStr.isEmpty() || disconnectedTimeStr.isEmpty()) {
            return "00:00:00";
        }
        try {
            LocalDateTime arrivalTime = LocalDateTime.parse(arrivalTimeStr, formatter);
            LocalDateTime disconnectedTime = LocalDateTime.parse(disconnectedTimeStr, formatter);
            LocalTime arrival = LocalTime.from(arrivalTime);
            LocalTime disconnect = LocalTime.from(disconnectedTime);
            logger.info("getCallHandlingTime : " + arrival + " " + " " + disconnect);
            Duration duration = Duration.between(arrivalTime, disconnectedTime);
            LocalTime acwTime = LocalTime.parse(acwSecStr, DateTimeFormatter.ofPattern("HH:mm:ss"));
            logger.info("getCallHandlingTime acwTime:" + acwTime);
            long totalSeconds = duration.getSeconds() + acwTime.toSecondOfDay();
            long hours = totalSeconds / 3600;
            long minutes = ((totalSeconds % 3600) / 60);
            long seconds = totalSeconds % 60;
            return String.format("%02d:%02d:%02d", hours, minutes, seconds);
        } catch (Exception e) {
            // TODO: handle exception
            logger.info("Error In call handling Time" + e.getMessage());
            return "00:00:00";
        }
    }

    private Object getHoldTime(AgentActivityRequest agentInteractionRequest) {
        String startTimeStr = agentInteractionRequest.getStartTime();
        String endTimeStr = agentInteractionRequest.getEndTime();

        if (startTimeStr == null || endTimeStr == null || startTimeStr.equalsIgnoreCase("00:00") || endTimeStr.equalsIgnoreCase("00:00")) {
            return Time.valueOf("00:00:00");
        }
        try {
            LocalDateTime arrivalTime = LocalDateTime.parse(startTimeStr, formatter);
            LocalDateTime disconnectedTime = LocalDateTime.parse(endTimeStr, formatter);
            LocalTime arrival = LocalTime.from(arrivalTime);
            LocalTime disconnect = LocalTime.from(disconnectedTime);
            logger.info(arrival + " " + " " + disconnect);
            Duration duration = Duration.between(arrivalTime, disconnectedTime);
            long seconds = duration.getSeconds();
            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            long remainingSeconds = seconds % 60;
            return String.format("%02d:%02d:%02d", hours, minutes, remainingSeconds);
        } catch (Exception e) {
            logger.error("Error calculating hold time: " + e.getMessage());
            return Time.valueOf("00:00:00");
        }
    }

    private Object getRunTime(AgentInteractionRequest agentInteractionRequest) {
        String startTimeStr = agentInteractionRequest.getArrivalTime();
        String endTimeStr = agentInteractionRequest.getConnectedTime();

        if (startTimeStr == null || endTimeStr == null) {
            return Time.valueOf("00:00:00");
        }
        try {
            LocalDateTime arrivalTime = LocalDateTime.parse(startTimeStr, formatter);
            LocalDateTime disconnectedTime = LocalDateTime.parse(endTimeStr, formatter);
            LocalTime arrival = LocalTime.from(arrivalTime);
            LocalTime disconnect = LocalTime.from(disconnectedTime);
            logger.info(arrival + " " + " " + disconnect);
            Duration duration = Duration.between(arrivalTime, disconnectedTime);
            long seconds = duration.getSeconds();
            long hours = seconds / 3600;
            long minutes = (seconds % 3600) / 60;
            long remainingSeconds = seconds % 60;
            return String.format("%02d:%02d:%02d", hours, minutes, remainingSeconds);
        } catch (Exception e) {
            logger.error("Error calculating hold time: " + e.getMessage());
            return Time.valueOf("00:00:00");
        }
    }

//    public Object getCallHandlingTime(AgentDisposition agentDisposition) {
//        String arrivalTimeStr = agentDisposition.getArrivalTime(); // "2024-06-27T04:09:02.817Z
//        String disconnectedTimeStr = agentDisposition.getDisconnectedTime(); // 2024-06-27T04:09:02.817Z
//        String acwSecStr = agentDisposition.getAcwsec(); // "20"
//        if (arrivalTimeStr == null || disconnectedTimeStr == null) {
//            return "";
//        }
//        try {
//            LocalDateTime arrivalTime = LocalDateTime.parse(arrivalTimeStr, formatter);
//            LocalDateTime disconnectedTime = LocalDateTime.parse(disconnectedTimeStr, formatter);
//            Duration duration = Duration.between(arrivalTime, disconnectedTime);
//            if (acwSecStr != null && !acwSecStr.isEmpty()) {
//                int acwSeconds = Integer.parseInt(acwSecStr);
//                duration = duration.plusSeconds(acwSeconds);
//            }
//            long seconds = duration.getSeconds();
//            long hours = seconds / 3600;
//            long minutes = (seconds % 3600) / 60;
//            long remainingSeconds = seconds % 60;
//            long millis = duration.toMillis() % 1000;
//            return String.format("%02d:%02d:%02d.%07d", hours, minutes, remainingSeconds, millis * 10000);
//        } catch (Exception e) {
//            System.err.println("Error calculating call handling time: " + e.getMessage());
//            return "";
//        }
//
//    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean UpdateCallDetailfromActivity(AgentActivityRequest agentInteractionRequest) {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            // NPE Check for agentInteractionRequest
            if (agentInteractionRequest == null) {
                logger.error("AgentActivityRequest is null in UpdateCallDetailfromActivity");
                return false;
            }

            // NPE Check for getCallStatus() and getActivity()
            String callStatus = agentInteractionRequest.getCallStatus();
            String activity = agentInteractionRequest.getActivity();
            
            StringBuilder queryBuilder = new StringBuilder("UPDATE ivx.call_detail_report SET agent_id = :agent_id, direction = :direction, extn_number = :pbxExt ");

            if (callStatus != null && activity != null && 
                ("UnHold".equalsIgnoreCase(callStatus) || "UnHold".equalsIgnoreCase(activity))) {
                queryBuilder.append(", agent_hold_time = :agent_hold_time");
            }
            if ("ringing".equalsIgnoreCase(agentInteractionRequest.getCallStatus()) || "ringing".equalsIgnoreCase(agentInteractionRequest.getActivity()) || agentInteractionRequest.getActivity().contains("ringing")) {
                queryBuilder.append(", ring_time = :ring_time");
            }
            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
                queryBuilder.append(", agent_name = :agent_name ");
            }

            queryBuilder.append(" where TenantId=:tenantId and action_id = :action_id and uniqueid = :uniqueid");

            Query queryObj = firstEntityManager.createNativeQuery(queryBuilder.toString());

            queryObj.setParameter("agent_id", agentInteractionRequest.getAgentId());
            queryObj.setParameter("action_id", agentInteractionRequest.getActionId());
            queryObj.setParameter("direction", agentInteractionRequest.getDirection());
            queryObj.setParameter("pbxExt", agentInteractionRequest.getPbxExt());
            queryObj.setParameter("uniqueid", agentInteractionRequest.getCalluniqueid());
            queryObj.setParameter("tenantId", tenantId);

            if ("UnHold".equalsIgnoreCase(agentInteractionRequest.getCallStatus()) || "UnHold".equalsIgnoreCase(agentInteractionRequest.getActivity())) {
                String holdTime = (String) getHoldTime(agentInteractionRequest);
                if (!holdTime.matches("\\d{2}:\\d{2}:\\d{2}")) {
                    holdTime = "00:00:00";
                }
                logger.info("Get Hold Time: {}", holdTime);
                queryObj.setParameter("agent_hold_time", holdTime);
            }
            if (agentInteractionRequest.getAgentId() != null && !agentInteractionRequest.getAgentId().isEmpty()) {
                Object[] obj = getAgentDetails(agentInteractionRequest.getAgentId());
                String name = String.valueOf(obj[0]) + " " + String.valueOf(obj[1]);
                logger.info("Agent Name : " + name + ", Agent Id : " + agentInteractionRequest.getAgentId());
                queryObj.setParameter("agent_name", name);
//                queryObj.setParameter("extn_number", String.valueOf(obj[2]));
            }
            if ("ringing".equalsIgnoreCase(agentInteractionRequest.getCallStatus()) || "ringing".equalsIgnoreCase(agentInteractionRequest.getActivity()) || agentInteractionRequest.getActivity().contains("ringing")) {
                String ringTime = String.valueOf(getHoldTime(agentInteractionRequest));
                if (!ringTime.matches("\\d{2}:\\d{2}:\\d{2}")) {
                    ringTime = "00:00:00";
                }
                logger.info("Get Ring Time : {}", ringTime);
                queryObj.setParameter("ring_time", ringTime);
            }
            if (queryObj.executeUpdate() > 0) {
                isUpdated = true;
            }
        } catch (Exception e) {
            logger.error("Error on UpdateCallDetailFromActivity: " + e.getMessage(), e);
            isUpdated = false;
        }
        return isUpdated;
    }

    // Method to convert local file path to URL
    private String getDownloadLink(String download,String tenantId) {
//      final String BASE_URL = "https://cognicx.callanywhere.co.in/callrecording/";
//        final String BASE_URL = "http://" + BASE_URL_LINK + "/callrecording/";
//        final String LOCAL_PATH_PREFIX = "/var/www/html/callrecording/";

        if (download == null || !download.startsWith(LOCAL_PATH_PREFIX)) {
            return "";
        }
        return BASE_URL +"/"+getTenantName(tenantId)+"/"+ download.substring(LOCAL_PATH_PREFIX.length());
    }

    @Transactional
    public Integer getCallRetryCount(String actionId) {
    	String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SURVEY_CALL_RETRY_COUNT_CT);
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("tenantId", tenantId);
            Number retryCount = (Number) queryObj.getSingleResult();
            return retryCount != null ? retryCount.intValue() : 0;
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getCallRetryCount for actionId: " + actionId, e);
            return 0;
        }
    }


    private boolean updateInContactDet(AgentInteractionRequest agentInteractionRequest) {
        int insertVal = 0;
        String tenantId = TenantContext.getTenantId(); 

        try {
            // NPE Check for agentInteractionRequest
            if (agentInteractionRequest == null) {
                logger.error("AgentInteractionRequest is null in updateInContactDet");
                return false;
            }

            // NPE Check for getCallStatus() and getDisposition()
            String callStatus = agentInteractionRequest.getCallStatus();
            String disposition = agentInteractionRequest.getDisposition();
            
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.UPDATE_CONTACT_NEW);
            queryObj.setParameter("actionId", agentInteractionRequest.getActionId());
            queryObj.setParameter("call_start_time", agentInteractionRequest.getConnectedTime());
            queryObj.setParameter("rec_upt_date", agentInteractionRequest.getDisconnectedTime());
            queryObj.setParameter("call_status", agentInteractionRequest.getCallStatus());
            queryObj.setParameter("tenantId", tenantId);

            if (agentInteractionRequest.getCallStatus().equalsIgnoreCase("ANSWERED") || agentInteractionRequest.getDisposition().equalsIgnoreCase("ANSWERED")) {
                queryObj.setParameter("call_retry_count", "0");
            } else {
                queryObj.setParameter("call_retry_count", getCallRetryCount(agentInteractionRequest.getActionId()) + 1);
            }
            queryObj.setParameter("call_duration", agentInteractionRequest.getDuration());
            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                return true;
            }
        } catch (Exception e) {
            logger.error("Error occured in AgentDaoImpl::updateInContactDet" + e);
            throw new ApplicationException(e.toString(), Response.Status.INTERNAL_SERVER_ERROR);
        }
        return false;
    }

    //    @Override
//    public List<AgentInteractionRequest> getAgentInteractionList(String agentId) {
//        List<Object[]> interactionlist = new ArrayList<>();
//        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LIST);
//            queryObj.setParameter("agentId", agentId);
//            interactionlist = queryObj.getResultList();
//            if (interactionlist != null && !interactionlist.isEmpty()) {
//                for (Object[] obj : interactionlist) {
//                    AgentInteractionRequest agentInteractionRequest = new AgentInteractionRequest();
//                    agentInteractionRequest.setId(String.valueOf(obj[0]));
//                    agentInteractionRequest.setAniNumber(String.valueOf(obj[1]));
//                    agentInteractionRequest.setAgentId(String.valueOf(obj[2]));
//                    agentInteractionRequest.setActionId(String.valueOf(obj[3]));
//                    agentInteractionRequest.setDins(String.valueOf(obj[4]));
//                    agentInteractionRequest.setDate(Timestamp.valueOf(String.valueOf(obj[5])));
//                    agentInteractionRequest.setArrivalTime(Timestamp.valueOf(String.valueOf(obj[6])));
//                    agentInteractionRequest.setConnectedTime(Timestamp.valueOf(String.valueOf(obj[7])));
//                    agentInteractionRequest.setDisconnectedTime(Timestamp.valueOf(String.valueOf(obj[8])));
//                    agentInteractionRequest.setSkillGroup(String.valueOf(obj[9]));
//                    agentInteractionRequest.setChannel(String.valueOf(obj[10]));
//                    agentInteractionRequest.setCallStatus(String.valueOf(obj[11]));
//                    agentInteractionRequest.setDuration((Integer) obj[12]);
//                    agentInteractionRequest.setDirection(String.valueOf(obj[13]));
//                    agentInteractionRequest.setRecording(String.valueOf(obj[14]));
//                    agentInteractionRequest.setDownload(Boolean.getBoolean(String.valueOf(obj[15])));
//                    agentInteractionRequest.setDisposition(String.valueOf(obj[16]));
//                    agentInteractionRequestList.add(agentInteractionRequest);
//                }
//            }
//        } catch (Exception e) {
//            logger.error("Failed to fetch data from AgentDaoImpl:getAgentInteractionList" + e);
//            throw new ApplicationException(e.getMessage(), Response.Status.BAD_REQUEST);
//        }
//        return agentInteractionRequestList;
//    }
    @Transactional
    public Integer getUniqueId() {
        Integer maxVal;
        try {
            Query queryObj = firstEntityManager.createNativeQuery("select count(id) from ivx.agent_interaction");
            maxVal = (Integer) queryObj.getSingleResult();
            
            if (maxVal == null) {
                maxVal = 0;
            }
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementDaoImpl::getUserKey" + e);
            return 1;
        }
        return maxVal + 1;
    }

    @Override
    @Transactional
    public String updateDispositonInagentInteractionSP(AgentDisposition agentDisposition) {
    	String tenantId = TenantContext.getTenantId(); 

        try {
            String sql = "EXEC T_InsertAgentDisposition ?, ?, ?, ?, ?, ?, ?, ?,?,?";

            firstJdbcTemplate.execute(sql, (PreparedStatementCallback<Boolean>) ps -> {
                ps.setString(1, agentDisposition.getActionId());
                ps.setString(2, agentDisposition.getDisconnectParty());
                ps.setString(3, agentDisposition.getAcwsec());
                ps.setString(4, agentDisposition.getDisposition());
                ps.setString(5, agentDisposition.getArrivalTime());
                ps.setString(6, agentDisposition.getConnectedTime());
                ps.setString(7, String.valueOf(agentDisposition.getDisconnectedTime()));
                ps.setString(8, agentDisposition.getQueueId());
                ps.setString(9, agentDisposition.getCalluniqueid());
                ps.setString(10, tenantId);
                return ps.execute();
            });


            return "Updated"; // Return true if at least one row is inserted
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::updateCallDetail " + str.toString());
            return "null";
        }
    }

    @Override
    @Transactional
    public String updateDispositonInagentInteraction(AgentDisposition agentDisposition) {
        String status = null;
        Integer id = 0;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.ID_FOR_UPDATE);
            queryObj.setParameter("actionId", agentDisposition.getActionId());
            queryObj.setParameter("tenantId", tenantId);

            id = (Integer) queryObj.getSingleResult();
            logger.info("Id for updating data in interaction is: " + id);
        } catch (Exception e) {
            logger.error("Error occurred while updating disposition details in getting actionId : " + agentDisposition.getActionId() + ", " + e.getMessage());
        }

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.UPDATE_DISP);
            queryObj.setParameter("actionId", agentDisposition.getActionId());
            queryObj.setParameter("disposition", CommonUtil.nullRemove(agentDisposition.getDisposition()));
            queryObj.setParameter("acwsec", agentDisposition.getAcwsec());
            queryObj.setParameter("disconnectparty", agentDisposition.getDisconnectParty());
            queryObj.setParameter("tenantId", tenantId);

//            queryObj.setParameter("VVDNqueueId", CommonUtil.nullRemove(agentDisposition.getQueueId()));

            logger.info("VVDNQUEUEID : " + agentDisposition.getQueueId());

            String skillGroup = agentDisposition.getQueueId();
            queryObj.setParameter("VVDNqueueId", (skillGroup == null || skillGroup.isEmpty() || skillGroup.equalsIgnoreCase("null")) ? "Preview Dial" : skillGroup);

            queryObj.setParameter("id", id);
//            queryObj.setParameter("")
            boolean isUpdate = updateCallDetailRequestByDispositionUpdate(agentDisposition);
            int executeResult = queryObj.executeUpdate();
            if (executeResult > 0 && isUpdate) {
                if (updateDispositioninContact(agentDisposition.getActionId(), agentDisposition.getDisposition())) {
                    status = "Updated";
                }
            }
            return status;
        } catch (Exception e) {
            logger.error("Error occurred while updating disposition details: " + e.getMessage(), e);
        }
        return status;
    }

    @Transactional
    public boolean updateDispositioninContact(String actionId, String disposition) {
        try {
        	String tenantId = TenantContext.getTenantId(); 

            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.UPDATE_DISPOSITION);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("disposition", CommonUtil.nullRemove(disposition));
            int executeResult = queryObj.executeUpdate();
            if (executeResult > 0) {
                logger.info("Disposition is updated in Contact_Det");
                return true;
            }
        } catch (Exception e) {
            logger.error("Error on Update Disposition Contact in Contact Det table : " + e.getMessage(), e);
            return false;
        }
        return false;
    }

    public Integer getActivityId() {
        Integer maxVal;
        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_ACT_ID);
            maxVal = (Integer) queryObj.getSingleResult();
            if (maxVal == null) {
                maxVal = 0;
            }
        } catch (Exception e) {
            logger.error("Error occurred in UserManagementDaoImpl::getUserKey" + e);
            return 1;
        }

        return maxVal + 1;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public AgentActivityRequest saveAgentActToInteraction(AgentActivityRequest agentActivityRequest) {
        int insertVal;
        String tenantId = TenantContext.getTenantId(); 

        try {
//            int id = getActivityId();
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.INSERT_AGENT_ACTIVITY);
//            queryObj.setParameter("id", id);
            queryObj.setParameter("sipId", agentActivityRequest.getActionId());
            queryObj.setParameter("agentId", agentActivityRequest.getAgentId());
            queryObj.setParameter("dins", CommonUtil.nullRemove(agentActivityRequest.getDins()));
            queryObj.setParameter("callStatus", agentActivityRequest.getCallStatus());
            queryObj.setParameter("activity", agentActivityRequest.getActivity());
            queryObj.setParameter("direction", agentActivityRequest.getDirection());
            queryObj.setParameter("startTime", agentActivityRequest.getStartTime());
            queryObj.setParameter("endTime", agentActivityRequest.getEndTime());
            queryObj.setParameter("pbxExt", agentActivityRequest.getPbxExt());
            queryObj.setParameter("calluniqueId", agentActivityRequest.getCalluniqueid());
            queryObj.setParameter("tenantId", tenantId);
            LocalDateTime now = LocalDateTime.now();
            Timestamp timestamp = Timestamp.valueOf(now);
            agentActivityRequest.setDate(timestamp);
            queryObj.setParameter("created_date", agentActivityRequest.getDate());
            boolean updated = UpdateCallDetailfromActivity(agentActivityRequest);
            if (updated) {
                logger.info("Insert SuccessFully in Call Report Details : " + updated);
            } else {
                logger.error("Not insert SuccessFully in Call Report Details : " + updated);
            }
            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                agentActivityRequest.setId("AutoIncrement");
                return agentActivityRequest;
            }
        } catch (Exception e) {
            logger.error("Error occured in AgentDaoImpl::saveAgentActToInteraction" + e);
            throw new ApplicationException(e.toString(), Response.Status.INTERNAL_SERVER_ERROR);

        }
        return agentActivityRequest;
    }

    @Override
    @Transactional
    public List<String> getDispositionListforAgent(String disposition) {
        List<String> dislist = new ArrayList<>();
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.GET_DISPOSITION_LIST);
            queryObj.setParameter("disposition", disposition);
            queryObj.setParameter("tenantId", tenantId);
            dislist = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in AgentDaoImpl::getDispositionListforAgent", e);
        }
        return dislist;
    }

    @Override
    @Transactional
    public List<Object[]> getDispositionCodeDetail(String DispId) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(DispositionQueryConstant.GET_DISPOSITION_CODE_DET);
            queryObj.setParameter("dispId", DispId);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in AgentDaoIMPl::getDispositionDetail" + e);
            return resultList;
        }
        return resultList;
    }

    @Override
    @Transactional
    public boolean agentHangUp(AgentHangUpReq agentHangUpReq) {
        boolean isCreated = false;
        String tenantId = TenantContext.getTenantId(); 

        if (agentHangUpEvent(agentHangUpReq)) {
            try {
                Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.AGENT_HANGUP);
                queryObj.setParameter("PbxExt", agentHangUpReq.getPbxExt());
                queryObj.setParameter("ActionId", agentHangUpReq.getActionId());
                queryObj.setParameter("reason", agentHangUpReq.getReason());
                queryObj.setParameter("tenantId", tenantId);

                int done = queryObj.executeUpdate();
                if (done > 0) {
                    isCreated = true;
                }
            } catch (Exception e) {
                logger.error("Error occured in AgentDaoIMPl::agentHangUp" + e);
                isCreated = false;
            } finally {
                firstEntityManager.close();
            }
        } else {
            logger.error("Error on while on Agent HangUp : " + agentHangUpReq.toString());
        }
        return isCreated;
    }

    private boolean agentHangUpEvent(AgentHangUpReq agentHangUpReq) {
        String response = asteriskService.hangupbyActionId(agentHangUpReq.getActionId());
        logger.info("Response from asterisk {} , and channel {} ", response, agentHangUpReq.getChannelId());
        return response.equalsIgnoreCase("success");
    }


    @Override
    @Transactional
    public boolean agentMobileUserHangUp(AgentHangUpReq agentHangUpReq) {

        logger.info("On agentMobileUserHangUp {} ",agentHangUpReq);
        boolean isCreated = false;
        String response = agentMobileUserHangUps(agentHangUpReq);
        String tenantId = TenantContext.getTenantId(); 

        if (response != null || !response.isEmpty()) {
            try {
                Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.AGENT_HANGUP_MOBILE_USER);
                queryObj.setParameter("PbxExt", CommonUtil.nullRemove(agentHangUpReq.getPbxExt()));
                queryObj.setParameter("ActionId", CommonUtil.nullRemove(agentHangUpReq.getActionId()));
                queryObj.setParameter("channelId", CommonUtil.nullRemove(agentHangUpReq.getChannelId()));
                queryObj.setParameter("response", CommonUtil.nullRemove(response));
                queryObj.setParameter("tenantId", tenantId);

                int done = queryObj.executeUpdate();
                if (done > 0) {
                    isCreated = true;
                }
            } catch (Exception e) {
                logger.error("Error occured in AgentDaoIMPl::agentMobileUserHangUp" + e);
                isCreated = false;
            } finally {
                firstEntityManager.close();
            }
        } else {
            logger.error("Error on while on Agent Mobile User Hang Up : " + agentHangUpReq.toString());
        }
        return isCreated;
    }

    @Override
    @Transactional
    public List<Object[]> getSkillsetList(String pbxExt) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT Distinct [SkillSet],[Proficency],[QueueId],[forceACWSec]  FROM ivx.[agent_skillset_mapping] where PbxExt=:pbxExt and TenantId=:tenantId");
            queryObj.setParameter("pbxExt", pbxExt);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in AgentDaoIMPl::getSkillsetList" + e);
            return resultList;
        }
        return resultList;
    }

    @Override
    @Transactional
    public String getDisposition(String skillset) {
        String disposition = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery("select Disposition FROM ivx.skillset_det_new where TenantId=:tenantId and skillName=:skillset");
            //queryObj.setParameter("userKey", userDetRequest.getUserKey());
            queryObj.setParameter("skillset", skillset);
            queryObj.setParameter("tenantId", tenantId);

            disposition = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in UserManagementImpl::getDisposition" + e);
        }
        return disposition;
    }


    //    public boolean agentMobileUserHangUps(AgentHangUpReq agentHangUpReq) {
//        String jsonPayLoad = "{ \"actionid\": \"" + agentHangUpReq.getActionId() + "\", \"channelid\": \"" + agentHangUpReq.getChannelId() + "\" }";
//        boolean isUpdate;
//        String responseBody = null;
//
//        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
//            String encodedUrl = URLEncoder.encode(agentMobileUserHangupAPI, StandardCharsets.UTF_8.toString());
//            HttpPost httpPost = new HttpPost(encodedUrl);
//            httpPost.setHeader("Content-Type", "application/json");
//            StringEntity requestEntity = new StringEntity(jsonPayLoad);
//            httpPost.setEntity(requestEntity);
//            logger.info("Request : URL : " + agentMobileUserHangupAPI + " payload : " + jsonPayLoad);
//
//            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
//                HttpEntity responseEntity = response.getEntity();
//                int responseCode = response.getStatusLine().getStatusCode();
//                if (responseEntity != null) {
//                    responseBody = EntityUtils.toString(responseEntity);
//                    logger.info("Agent Mobile user HangUp : " + responseBody);
//                }
//                if (responseCode == 200 && responseBody.contains("Error")) {
//                    isUpdate = false;
//                } else if (responseCode == 200 && responseBody.contains("Success")) {
//                    isUpdate = true;
//                } else if (responseCode == 200) {
//                    isUpdate = true;
//                } else {
//                    isUpdate = false;
//                }
//                logger.info("Response Status Code: " + response.getStatusLine().getStatusCode());
//
//            } catch (Exception e) {
//                StringWriter str = new StringWriter();
//                e.printStackTrace(new PrintWriter(str));
//                logger.error("Exception :" + str.toString());
//                isUpdate = false;
//            }
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Exception :" + str.toString());
//            isUpdate = false;
//        }
//        return isUpdate;
//    }
    public String agentMobileUserHangUps(AgentHangUpReq req) {

        String jsonPayLoad = "{ \"actionid\": \"" + req.getActionId() + "\", \"channelid\": \"" + req.getChannelId() + "\" }";

//        String jsonPayLoad =
//                "{"
//                        + "\"actionid\":\"" + req.getActionId() + "\","
//                        + "\"pbxExt\":\"" + req.getPbxExt() + "\","
//                        + "\"isSurvey\":\"" + req.getIsSurvey() + "\","
//                        + "\"channelid\":\"" + req.getChannelId() + "\","
//                        + "\"lang\":\"" + req.getLang() + "\","
//                        + "\"uniqueId\":\"" + req.getActionId() + "\","
//                        + "\"originator\":\"" + req.getOriginator() + "\","
//                        + "\"surveycdn\":\"" + campaignDao.getNextSurveycdn() + "\","
//                        + "\"surveyTransfer\":\"" + req.getSurveyTransfer() + "\","
//                        + "\"agentName\":\"" + req.getAgentName() + "\","
//                        + "\"agentId\":\"" + req.getAgentId() + "\","
//                        + "\"direction\":\"" + "OutBound" + "\""
//                        + "}";

        logger.info("on agentMobileUserHangUps : ",jsonPayLoad);
        boolean isUpdate = false;
        String responseBody = null;

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            //         RequestConfig requestConfig = RequestConfig.custom()
//                    .setConnectTimeout(5000)
//                    .setConnectionRequestTimeout(5000)
//                    .setSocketTimeout(5000)
//                    .build();
            //          httpPost.setConfig(requestConfig);
            // Use URI to ensure the URL is valid
            URI uri = new URI(agentMobileUserHangupAPI.trim());

            // Create HttpPost object using the valid URI
            HttpPost httpPost = new HttpPost(uri);
            httpPost.setHeader("Content-Type", "application/json");

            StringEntity requestEntity = new StringEntity(jsonPayLoad);
            httpPost.setEntity(requestEntity);

            logger.info("Request: URL: " + uri.toString() + " | Payload: " + jsonPayLoad);

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();
                if (responseEntity != null) {
                    responseBody = EntityUtils.toString(responseEntity);
                    logger.info(responseBody);
                    logger.info("Agent Mobile HangUp API Response: " + responseBody);
                }

                logger.info("Response Status Code: " + responseCode);
                return responseBody;
            } catch (Exception e) {
                logger.error("Exception during HTTP execution", e);
            }
        } catch (Exception e) {
            logger.error("Exception while creating HTTP client", e);
        }
        return responseBody;
    }


// Proceed with further processing using jsonPayLoad, isUpdate, and responseBody


    // Log the URI
//    logger.info("Hangup API URL: " + agentMobileUserHangupAPI);
//    try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
//        HttpPost httpPost = new HttpPost(agentMobileUserHangupAPI);
//        httpPost.setHeader("Content-Type", "application/json");
//        StringEntity requestEntity = new StringEntity(jsonPayLoad);
//        httpPost.setEntity(requestEntity);
//        logger.info("Request : URL : " + agentMobileUserHangupAPI + " payload : " + jsonPayLoad);
//        try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
//            HttpEntity responseEntity = response.getEntity();
//            int responseCode = response.getStatusLine().getStatusCode();
//            if (responseEntity != null) {
//                responseBody = EntityUtils.toString(responseEntity);
//                logger.info("Agent Mobile user HangUp: "+responseBody);
//            }
//
//logger.info("Agent Mobile HangUp : "+agentMobileUserHangupAPI + " JSON from UI : "+agentHangUpReq.toString() + "JSON to Asterisk : "+jsonPayLoad);
//    try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
//        HttpPost httpPost = new HttpPost(agentMobileUserHangupAPI);
//        httpPost.setHeader("Content-Type", "application/json");
//        StringEntity requestEntity = new StringEntity(jsonPayLoad);
//        httpPost.setEntity(requestEntity);
//        logger.info("Request : URL : " + agentMobileUserHangupAPI + " payload : " + jsonPayLoad);
//        try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
//            HttpEntity responseEntity = response.getEntity();
//            int responseCode = response.getStatusLine().getStatusCode();
//            if (responseEntity != null) {
//                responseBody = EntityUtils.toString(responseEntity);
//                logger.info(responseBody);
//                logger.info("Agent Mobile HangUp API :" + responseBody);
//            }
//
//            isUpdate = responseCode == 200 && responseBody != null && responseBody.contains("Success");
//            logger.info("Response Status Code: " + responseCode);
//        } catch (Exception e) {
//            logger.error("Exception during HTTP execution", e);
//        }
//    } catch (Exception e) {
//        logger.error("Exception while creating HTTP client", e);
//    }
//    return isUpdate;
//}


    private boolean agentHangUpinAsterisk(AgentHangUpReq agentHangUpReq) {

        String jsonPayLoad = "{ \n" +
                "    \"actionid\": \"" + agentHangUpReq.getActionId() + "\",\n" +
                "    \"external_hangup\": \"1\",\n" +
                "    \"external_status\": \"" + agentHangUpReq.getReason() + "\",\n" +
                "    \"agentid\": \"" + agentHangUpReq.getPbxExt() + "\",\n" +
                "    \"token\":\"vuYPnujZv2VTIzwGwFcp4BhLaOu873sML6bZCvJf\"\n" +
                " }";

        boolean isUpdate;
        String responseBody = null;
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            //            RequestConfig requestConfig = RequestConfig.custom()
//                    .setConnectTimeout(5000)
//                    .setConnectionRequestTimeout(5000)
//                    .setSocketTimeout(5000)
//                    .build();
            //            httpPost.setConfig(requestConfig);
            HttpPost httpPost = new HttpPost(agentHangupAPI);
            httpPost.setHeader("Content-Type", "application/json");
            StringEntity requestEntity = new StringEntity(jsonPayLoad);
            httpPost.setEntity(requestEntity);
            logger.info("Request : URL : " + agentHangupAPI + " payload : " + jsonPayLoad);
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();
                if (responseEntity != null) {
                    responseBody = EntityUtils.toString(responseEntity);
                    logger.info(responseBody);
                    logger.info("Agent HangUp API :" + responseBody);
                }
//        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
//            HttpPost httpPost = new HttpPost(agentHangupAPI);
//            httpPost.setHeader("Content-Type", "application/json");
//            StringEntity requestEntity = new StringEntity(jsonPayLoad);
//            httpPost.setEntity(requestEntity);
//            logger.info("Request : " + " URL : " + httpPost + " payload : " + requestEntity + " request payload : " + jsonPayLoad);
//            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
//                HttpEntity responseEntity = response.getEntity();
//                int responseCode = response.getStatusLine().getStatusCode();
//                if (responseEntity != null) {
//                    responseBody = EntityUtils.toString(responseEntity);
//                    logger.info("Agent HangUp API :" + responseBody);
//                }
                if (responseCode == 200 && responseBody.contains("404")) {
                    isUpdate = false;
                } else if (responseCode == 200 && responseBody.contains("success")) {
                    isUpdate = true;
                } else if (responseCode == 200) {
                    isUpdate = true;
                } else {
                    isUpdate = false;
                }
                logger.info("Response Status Code: " + response.getStatusLine().getStatusCode());

            } catch (Exception e) {
                StringWriter str = new StringWriter();
                e.printStackTrace(new PrintWriter(str));
                logger.error("Exception :" + str.toString());
                isUpdate = false;
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception :" + str.toString());
            isUpdate = false;
        }
        return isUpdate;
    }

    @Override
    public boolean updateAgentDetailsBasedOnSupervisor(String supervisor) {
        return false;
    }


    @Override
    @Transactional
    public boolean uiLogs(UILogs uiLogs) {
        boolean isCleared = false;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.INSERT_UI_LOG);
            queryObj.setParameter("ringTime", uiLogs.getRingTime());
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("pbxExt", uiLogs.getPbxExt());
            queryObj.setParameter("crmData", CommonUtil.nullRemove(uiLogs.getCrmData()));
            queryObj.setParameter("uniqueId", CommonUtil.nullRemove(uiLogs.getUniqueId()));
            int insertVal = queryObj.executeUpdate();

            if (insertVal > 0) {
                isCleared = true;
            }

        } catch (IllegalArgumentException e) {
            logger.error("Invalid  in uiLogs: " + e.getMessage(), e);
        } catch (PersistenceException e) {
            logger.error("Persistence error in uiLogs: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Unexpected error in uiLogs: " + e.getMessage(), e);
        }
        return isCleared;
    }

    @Override
    public AgentQueueStatus agentQueueStatus(AgentQueueRequest status) {
        String response = sendQueueStatusRequest(status);
        ObjectMapper mapper = new ObjectMapper();
        AgentQueueStatus real = new AgentQueueStatus();

        try {
            // Parse the JSON response into a list of AgentQueueStatus objects
            List<AgentQueueStatus> agentQueueStatusList = mapper.readValue(response, new TypeReference<List<AgentQueueStatus>>() {
            });

            // Filter based on queue, agent name, and agent extension
            String queue = status.getQueue();
            String agentName = status.getAgentName();
            String agentExtension = status.getAgentExtension();

            Optional<AgentQueueStatus> filteredStatus = agentQueueStatusList.stream()
                    .filter(agent -> queue.equals(agent.getQueue()) ||
                            agentName.equals(agent.getAgentName()) &&
                                    agentExtension.equals(agent.getAgentExtension()))
                    .findFirst();

            if (filteredStatus.isPresent()) {
                AgentQueueStatus agentQueueStatus = filteredStatus.get();
                // Copy values to the 'real' object
                real.setActionId(agentQueueStatus.getActionId());
                real.setAgentExtension(agentQueueStatus.getAgentExtension());
                real.setQueue(agentQueueStatus.getQueue());
                real.setAgentName(agentQueueStatus.getAgentName());
                real.setPaused(agentQueueStatus.getPaused());
                real.setPausedReason(agentQueueStatus.getPausedReason());
                real.setStatus(agentQueueStatus.getStatus());
                real.setLoginTime(agentQueueStatus.getLoginTime());
                real.setLastPause(agentQueueStatus.getLastPause());
                real.setInCall(agentQueueStatus.getInCall());
                real.setCalls(agentQueueStatus.getCalls());
                real.setCompleted(agentQueueStatus.getCompleted());
                real.setAbandoned(agentQueueStatus.getAbandoned());

                // Logging the filtered data (optional, replace with proper logging if needed)
                logger.info("Filtered data has been copied to 'real' object.");

            } else {
                // Logging no matching agent found (optional, replace with proper logging if needed)
                logger.info("No matching agent found.");
                return null;
            }
        } catch (Exception e) {
            logger.error("Error processing agent queue status", e);
            return null;
        }

        return real;
    }

    @Override
    public AgentSuperHangup agentSuperhangUp(AgentSuperHangup status) {
        AgentSuperHangup agentSuperHangup = new AgentSuperHangup();
        try {
            String response = sendAgentSuperhangUpRequest(status);
            agentSuperHangup.setCrmuuid(status.getCrmuuid());
            agentSuperHangup.setPbxExt(status.getPbxExt());
            agentSuperHangup.setAsteriskResponse("response");
            logger.error("Agent Super hangUp : " + agentSuperHangup.toString());
        } catch (Exception e) {
            logger.error("Error during agentSuperhangUp on asterisk: " + status.getPbxExt());
        }
        return agentSuperHangup;  // Completed return statement with the object
    }


    public String sendAgentSuperhangUpRequest(AgentSuperHangup status) {

        String responseBody = null;
        String jsonPayLoad = "{\n" +
                "    \"crmuuid\": \"" + status.getCrmuuid() + "\",\n" +
                "    \"agent\": \"" + status.getPbxExt() + "\"\n" +
                "}";


        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            //            RequestConfig requestConfig = RequestConfig.custom()
//                    .setConnectTimeout(5000)
//                    .setConnectionRequestTimeout(5000)
//                    .setSocketTimeout(5000)
//                    .build();
            //            httpPost.setConfig(requestConfig);

            HttpPost httpPost = new HttpPost(agentSuperHangUp);
            RequestConfig requestConfig = RequestConfig.custom()
                    .setConnectTimeout(30000)
                    .setSocketTimeout(60000)
                    .build();

            httpPost.setConfig(requestConfig);
            httpPost.setHeader("Content-Type", "application/json");
            StringEntity requestEntity = new StringEntity(jsonPayLoad);
            httpPost.setEntity(requestEntity);

            logger.info("Request : URL : " + agentSuperHangUp + " payload : " + jsonPayLoad);

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();

                if (responseEntity != null) {
                    responseBody = EntityUtils.toString(responseEntity);
                    logger.info("Agent Super Hang Up Status API Response: " + responseBody);
                }

                logger.info("Response Status Code: " + responseCode);

            } catch (Exception e) {
                StringWriter str = new StringWriter();
                e.printStackTrace(new PrintWriter(str));
                logger.error("Exception during API call: " + str.toString());
                responseBody = "Error during API call: " + str.toString();
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception during HTTP client creation: " + str.toString());
            responseBody = "Error during HTTP client creation: " + str.toString();
        }
        return responseBody;
    }


    public String sendQueueStatusRequest(AgentQueueRequest queueStatusRequest) {
        String jsonPayLoad;
        // Build JSON payload
        if (queueStatusRequest.getQueue() == null || queueStatusRequest.getQueue().trim().isEmpty() ||
                "null".equalsIgnoreCase(queueStatusRequest.getQueue()) ||
                queueStatusRequest.getAgentName() == null || queueStatusRequest.getAgentName().trim().isEmpty() ||
                "null".equalsIgnoreCase(queueStatusRequest.getAgentName())) {

            jsonPayLoad = "{ \n" +
                    "    \"queue\": \"\",\n" +
                    "    \"agent\": \"\",\n" +
                    "    \"action\": \"status\",\n" +
                    "    \"actionid\": \"1\"\n" +
                    "}";

        } else {
            jsonPayLoad = "{ \n" +
                    "    \"queue\": \"" + queueStatusRequest.getQueue() + "\",\n" +
                    "    \"agent\": \"" + queueStatusRequest.getAgentName() + "\",\n" +
                    "    \"action\": \"status\",\n" +
                    "    \"actionid\": \"1\"\n" +
                    "}";
        }

        String responseBody = null;

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            //            RequestConfig requestConfig = RequestConfig.custom()
//                    .setConnectTimeout(5000)
//                    .setConnectionRequestTimeout(5000)
//                    .setSocketTimeout(5000)
//                    .build();
            //            httpPost.setConfig(requestConfig);

            HttpPost httpPost = new HttpPost(queueFullStatus);
            httpPost.setHeader("Content-Type", "application/json");
            StringEntity requestEntity = new StringEntity(jsonPayLoad);
            httpPost.setEntity(requestEntity);

            logger.info("Request : URL : " + queueFullStatus + " payload : " + jsonPayLoad);

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();

                if (responseEntity != null) {
                    responseBody = EntityUtils.toString(responseEntity);
                    logger.info("Queue Status API Response: " + responseBody);
                }

                logger.info("Response Status Code: " + responseCode);

            } catch (Exception e) {
                StringWriter str = new StringWriter();
                e.printStackTrace(new PrintWriter(str));
                logger.error("Exception during API call: " + str.toString());
                responseBody = "Error during API call: " + str.toString();
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception during HTTP client creation: " + str.toString());
            responseBody = "Error during HTTP client creation: " + str.toString();
        }

        return responseBody;
    }


    @Override
    @Transactional
    public List<AgentInteractionRequest> searchBarNumber(String number) {
        List<AgentInteractionRequest> agentInteractionRequestList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            // Use :number as a parameter placeholder
            Query queryObj = firstEntityManager.createNativeQuery(
                    "SELECT * FROM (SELECT * FROM dbo.AgentInteractionView  UNION ALL  SELECT * FROM dbo.AgentInteractionHistoricalView) as ai WHERE ai.aniNumber LIKE :number and ai.TenantId=:tenantId"
            );
            // Set the parameter with wildcard characters for 'LIKE'
            queryObj.setParameter("number", "%" + number + "%");
            queryObj.setParameter("tenantId", tenantId);
            List<Object[]> interactionList = queryObj.getResultList();
            if (interactionList != null && !interactionList.isEmpty()) {
                for (Object[] obj : interactionList) {

                        AgentInteractionRequest request = mapToAgentInteractionRequest(obj);
                        agentInteractionRequestList.add(request);


                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return agentInteractionRequestList;
    }

    @Override
    @Transactional
    public AgentInteractionRequest getAgentInteraction(String callUniqueId) {
        AgentInteractionRequest agentInteractionRequest = null;
//        String tenantId = TenantContext.getTenantId();
//        String tenantId = Optional.ofNullable(TenantContext.getTenantId())
//                .filter(s -> !s.trim().isEmpty())
//                .orElse(audioSocketTenantId);
//
//// if the tenantId was taken from audioSocketTenantId, update the request object too
//        if (tenantId.equals(audioSocketTenantId)) {
//            agentInteractionRequest.setTenantId(audioSocketTenantId);
//            tenantId = "tenant_001";
//        }

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    " WITH CombinedInteractions AS ( SELECT * FROM dbo.AgentInteractionView  UNION ALL  SELECT * FROM dbo.AgentInteractionHistoricalView)" +
                            " SELECT TOP 1 * " +
                            " FROM CombinedInteractions " +
                            " WHERE calluuid = :calluuid OR actionId = :calluuid " +
                            " ORDER BY rec_add_time DESC "
            );
            queryObj.setParameter("calluuid", callUniqueId);
//            queryObj.setParameter("tenantId", tenantId);
            Object[] result = (Object[]) queryObj.getSingleResult();

            agentInteractionRequest = mapToAgentInteractionRequest((Object[]) result);

        } catch (Exception e) {
            logger.error("Error fetching agent interaction for call UUID: " + callUniqueId, e);
        } finally {
            if (firstEntityManager.isOpen()) {
                firstEntityManager.close(); // Close safely
            }
        }
        return agentInteractionRequest;
    }

    @Transactional
    public boolean updateIsTranscript(String id) {
        String sql = "UPDATE ivx.[agent_interaction] SET [isTranscript] = :isTranscript WHERE TenantId=:tenantId and calluuid = :id";
        String tenantId = TenantContext.getTenantId(); 

        try {
            int updatedRows = firstEntityManager.createNativeQuery(sql)
                    .setParameter("isTranscript", "true")
                    .setParameter("tenantId", tenantId)
                    .setParameter("id", id)
                    .executeUpdate();

            if (updatedRows > 0) {
                logger.info("Update successful for calluuid: " + id);
                return true;
            } else {
                logger.info("No records updated. calluuid might not exist: " + id);
                return false;
            }
        } catch (Exception e) {
            logger.info("Error updating isTranscript for calluuid : " + id + " | Error: " + e.getMessage());
            return false;
        }
    }

    @Override
    public AgentCallHistory getAgentCallHistory(String pbxExt) {
        try {
            String sql = "exec dbo.GetAgentCallStats :pbxExt";
            Query query = firstEntityManager.createNativeQuery(sql);
            query.setParameter("pbxExt", pbxExt);
            List<Object[]> results = query.getResultList();
            if (!results.isEmpty()) {
                Object[] row = results.get(0);
                AgentCallHistory agentCallHistory = new AgentCallHistory();
                agentCallHistory.setAgentName(CommonUtil.nullRemoveNo((String) row[0]));
                agentCallHistory.setAgentName(CommonUtil.nullRemove((String) row[0]));
                agentCallHistory.setPbxExt(CommonUtil.nullRemoveNo((String) row[1]));
                agentCallHistory.setIncomingCalls(CommonUtil.nullRemoveNo(String.valueOf(row[2])));
                agentCallHistory.setMonthlyCalls(CommonUtil.nullRemoveNo(String.valueOf(row[3])));
                agentCallHistory.setTodayCalls(CommonUtil.nullRemoveNo(String.valueOf(row[4])));
                agentCallHistory.setTotalCalls(CommonUtil.nullRemoveNo(String.valueOf(row[5])));
                agentCallHistory.setWeeklyCalls(CommonUtil.nullRemoveNo(String.valueOf(row[6])));
                agentCallHistory.setDailyTalkTime(CommonUtil.nullRemoveNo(String.valueOf(row[7])));
                agentCallHistory.setMonthlyTalkTime(CommonUtil.nullRemoveNo(String.valueOf(row[8])));
                return agentCallHistory;
            }
        } catch (Exception e) {
            logger.error("Errorr on getAgentCallHistory : " + e.getMessage());
            e.printStackTrace();
        }

        return null;
    }
    @Override
    @Transactional
    public String getAudioFilebyAMI(String id) {
        String file = null;
        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentInteractionQueryConstant.GET_LINK_AMI);
            queryObj.setParameter("id", id);
            queryObj.setParameter("tenantId", tenantId);
            Object result = queryObj.getSingleResult();
            if (result != null) {
                file = result.toString();
            }
        } catch (NoResultException e) {
            logger.warn("No result found for id: " + id);
        } catch (Exception e) {
            logger.error("Error occurred in getAudioFile: " + e.getMessage(), e);
        }
        return file;
    }


    @Transactional
    public boolean updateAiAgentTransfer(AiAgentTransferRequest aiAgentTransferRequest) {


        try {
            Query queryObj = firstEntityManager.createNativeQuery(AgentQueryConstant.INSERT_AI_AGENT_TRANSFER_FLAG);

            queryObj.setParameter("transferFlag", aiAgentTransferRequest.getTransferFlag());
            queryObj.setParameter("sipTrunk", aiAgentTransferRequest.getSipTrunk());
            queryObj.setParameter("trunkType", aiAgentTransferRequest.getTrunkType());
            queryObj.setParameter("customerId", aiAgentTransferRequest.getCustomerId());
            queryObj.setParameter("transferVdn", aiAgentTransferRequest.getTransferVdn());
            queryObj.setParameter("callUuid", aiAgentTransferRequest.getCallUuid());
            queryObj.setParameter("audioSocketChannelId", aiAgentTransferRequest.getAudioSocketChannelId());
            queryObj.setParameter("tenantId", CommonUtil.nullRemove(aiAgentTransferRequest.getTenantId()));

            int row = queryObj.executeUpdate();
            if (row > 0) {
                return true;
            }else{
                return false;
            }
        } catch (Exception e) {
            logger.error("❌ Failed to insert AI Agent transfer record: " + e.getMessage(), e);
            return false;
        }

    }

    public AiAgentTransferRequest getAiAgentTransfer(String callUuid) {
        AiAgentTransferRequest aiAgentTransferRequest = null;
    	String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    AgentQueryConstant.GET_AI_AGENT_TRANSFER_FLAG
            );

            queryObj.setParameter("calluuid", callUuid);
            queryObj.setParameter("tenantId", tenantId);


            Object[] result = (Object[]) queryObj.getSingleResult();
            aiAgentTransferRequest = mapToAiAgentTransferRequest(result);

        } catch (NoResultException e) {
            logger.warn("No transfer record found for call UUID: {}", callUuid);
        } catch (Exception e) {
            logger.error("Error fetching agent transfer record for call UUID: " + callUuid, e);
        }
        return aiAgentTransferRequest;
    }


    private AiAgentTransferRequest mapToAiAgentTransferRequest(Object[] result) {
        AiAgentTransferRequest dto = new AiAgentTransferRequest();

        dto.setId(result[0] != null ? ((Number) result[0]).longValue() : null);
        dto.setTransferFlag(result[1] != null && ((Boolean) result[1]));
        dto.setSipTrunk(result[2] != null ? result[2].toString() : null);
        dto.setTrunkType(result[3] != null ? result[3].toString() : null);
        dto.setCustomerId(result[4] != null ? result[4].toString() : null);
        dto.setTransferVdn(result[5] != null ? result[5].toString() : null);
        dto.setCallUuid(result[6] != null ? result[6].toString() : null);
        dto.setAudioSocketChannelId(result[7] != null ? result[7].toString() : null);

        return dto;
    }
    
    
    @Override
    public AgentCallSummaryDto getAgentCallSummary(String agentId) {
    	try {


            String tenantId = TenantContext.getTenantId();
            logger.info("On getAgentCallSummary agentId {} tenantId {} ",agentId,tenantId);
        String sql = "EXEC dbo.sp_GetAgentCallSummary :agentId,:tenantId";

        Object[] row = (Object[]) firstEntityManager
                .createNativeQuery(sql)
                .setParameter("agentId", agentId)
                .setParameter("tenantId", tenantId)
                .getSingleResult();

        return new AgentCallSummaryDto(
        	    (String) row[0],   // aniNumber
        	    (String) row[1],   // channel
        	    row[2] != null ? row[2].toString() : null, // connectedDate
        	    (String) row[3],   // totalDurationHhmmss
        	    (Integer) row[4],  // missedCalls
        	    (Integer) row[5],  // answeredCalls
        	    (Integer) row[6],  // totalCalls
                (row[7] instanceof BigDecimal ? (BigDecimal) row[7] : BigDecimal.ZERO),
                (row[8] instanceof BigDecimal ? (BigDecimal) row[8] : BigDecimal.ZERO)
        	);
    	} catch (NoResultException  e) {
            // ✅ No result, return null instead of propagating
            logger.error("Error getAgentCallSummary {} ",e.getMessage());
            return null;
        }
    }

}
