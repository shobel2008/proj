package com.cognicx.ivx.dao.impl;


import com.cognicx.ivx.Dto.QueueMetrics;
import com.cognicx.ivx.Request.SkillsetRequest;
import com.cognicx.ivx.Request.TenantContext;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.constant.CampaignQueryConstant;
import com.cognicx.ivx.constant.SkillsetQueryConstant;
import com.cognicx.ivx.dao.SkillsetDao;
import com.cognicx.ivx.service.RedisService;
import com.cognicx.ivx.util.CommonUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.apache.http.HttpEntity;
import org.apache.http.client.ClientProtocolException;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;

@Repository("SkillsetDao")
@Transactional
public class SkillsetDaoImpl implements SkillsetDao {

    private static final Logger logger = LogManager.getLogger(SkillsetDaoImpl.class);
    @PersistenceContext(unitName = ApplicationConstant.FIRST_PERSISTENCE_UNIT_NAME)
    public EntityManager firstEntityManager;

    @Value("${queueCreateAPI}")
    private String queueCreateAPI;

    @Value("${queueUpdateAPI}")
    private String queueUpdateAPI;

    @Value("${queue.create.api}")
    private String queueCreate;

    @Value("${queue.check.api}")
    private String queueCheck;

    @Value("${annoucement_path}")
    private String annoucementpath;

    @Value("${musiconhold}")
    private String musiconhold;
    @Value("${failover_location}")
    private String failoverLocation;
    @Value("${failover_destination}")
    private String failoverDestination;

    @Value("${caller_max_timeout}")
    private String callerTimeout;
    
    @Autowired
    @Qualifier("firstJdbcTemplate")  // Only if you're using multiple datasources
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RedisService redisService;


    public int getSkillSetSequenceForTenant(String tenantId) {
        Integer sequence;

        try {
            String sql = "SELECT last_number FROM ivx.tenant_skillset_sequence WHERE tenant_id = ?";
            sequence = jdbcTemplate.queryForObject(sql, new Object[]{tenantId}, Integer.class);
            sequence = (sequence != null) ? sequence + 1 : 1;

            // Try update
            int rows = jdbcTemplate.update("UPDATE ivx.tenant_skillset_sequence SET last_number = ? WHERE tenant_id = ?", sequence, tenantId);
            if (rows == 0) {
                // If update failed, insert
                jdbcTemplate.update("INSERT INTO ivx.tenant_skillset_sequence (tenant_id, last_number) VALUES (?, ?)", tenantId, sequence);
            }
        } catch (EmptyResultDataAccessException e) {
            sequence = 1;
            jdbcTemplate.update("INSERT INTO ivx.tenant_skillset_sequence (tenant_id, last_number) VALUES (?, ?)", tenantId, sequence);
        }

        return sequence;
    }
    
    @Override
    @Transactional
    public String createSkillset(SkillsetRequest skillSetRequest) throws Exception {
        String skillSetId = null;
        logger.info("Create skillset : " + skillSetRequest.toString());
        boolean isInserted;
        int insertVal;
        try {
        	String tenantId = TenantContext.getTenantId(); 
        	int idValue = getSkillSetSequenceForTenant(tenantId);
//            if (idValue > 9)
//                skillSetId = "S_" + String.valueOf(idValue);
//            else
//                skillSetId = "S_0" + String.valueOf(idValue);
        	skillSetId = String.format("S_%02d", idValue);

            skillSetRequest.setTenantId(tenantId);
            Query queryObj = firstEntityManager.createNativeQuery(SkillsetQueryConstant.INSERT_SKILLSET_DET);
            queryObj.setParameter("skillsetId", skillSetId);
            queryObj.setParameter("skillName", skillSetRequest.getSkillName());
            queryObj.setParameter("Language", skillSetRequest.getLanguage());
            queryObj.setParameter("TimeZone", skillSetRequest.getTimeZone());
            queryObj.setParameter("ChannelType", skillSetRequest.getChannelType());
            queryObj.setParameter("ServiceLevelThreshold", skillSetRequest.getServiceLevelThreshold());
            queryObj.setParameter("ServiceLevelGoal", skillSetRequest.getServiceLevelGoal());
            queryObj.setParameter("FirstCallResolution", skillSetRequest.getFirstCallResolution());
            queryObj.setParameter("AbandonedRateThreshold", skillSetRequest.getAbandonedRateThreshold());
            queryObj.setParameter("ShortCallThreshold", skillSetRequest.getShortCallThreshold());
            queryObj.setParameter("ShortAbandonedThreshold", skillSetRequest.getShortAbandonedThreshold());
            queryObj.setParameter("CountAbandonedSLA", skillSetRequest.getCountAbandonedSLA());
            queryObj.setParameter("Disposition", CommonUtil.nullRemove(skillSetRequest.getDisposition()));

            queryObj.setParameter("VDNQueueId", "N/A");
            skillSetRequest.setSkillsetId(skillSetId);

            queryObj.setParameter("ForceACW", CommonUtil.nullRemove(skillSetRequest.getForceAcw()));
            queryObj.setParameter("ForceACWSec", CommonUtil.nullRemove(skillSetRequest.getForceACWSec()));
            queryObj.setParameter("AutoAnswer", CommonUtil.nullRemove(skillSetRequest.isAutoanswer()));
            queryObj.setParameter("AutoAnswerValue", CommonUtil.nullRemove(skillSetRequest.getAutoanswersec()));
            queryObj.setParameter("NoAnswer", CommonUtil.nullRemove(skillSetRequest.getNoAnswer()));
            queryObj.setParameter("RoutingStrategy", CommonUtil.nullRemove(skillSetRequest.getRoutingStrategy()));
            queryObj.setParameter("NoAnswer", CommonUtil.nullRemove(skillSetRequest.getNoAnswer()));
            queryObj.setParameter("tenantId", tenantId);
//             Aafaq client request change on 04/11/2024

            try {
                if (skillSetRequest.getSkillName() != null && !skillSetRequest.getSkillName().isEmpty()) {
                    redisService.addSkillsetIfNotExists(skillSetRequest.getSkillName(),skillSetRequest.getTenantId());
                    logger.info("Skillset Added into Redis {} ", skillSetRequest.getSkillName());
                }
            }catch(Exception e){
                logger.info("Error in adding skillset into redis {} ",e.getMessage());
            }
            if (skillSetRequest.getChannelType().equalsIgnoreCase("InBound") || skillSetRequest.getChannelType().equalsIgnoreCase("Blend")) {
                queryObj.setParameter("ForceACW", CommonUtil.nullRemove(skillSetRequest.getForceAcw()));
                queryObj.setParameter("ForceACWSec", CommonUtil.nullRemove(skillSetRequest.getForceACWSec()));
                queryObj.setParameter("AutoAnswer", CommonUtil.nullRemove(skillSetRequest.isAutoanswer()));
                queryObj.setParameter("AutoAnswerValue", CommonUtil.nullRemove(skillSetRequest.getAutoanswersec()));
                queryObj.setParameter("NoAnswer", CommonUtil.nullRemove(skillSetRequest.getNoAnswer()));
                queryObj.setParameter("VDNQueueId", CommonUtil.nullRemove(skillSetRequest.getVdnQueueId()));
                queryObj.setParameter("RoutingStrategy", CommonUtil.nullRemove(skillSetRequest.getRoutingStrategy()));
                queryObj.setParameter("NoAnswer", CommonUtil.nullRemove(skillSetRequest.getNoAnswer()));

                boolean success = createQueuebySkillSet(skillSetRequest, skillSetId);

              

                if (success) {
                    insertVal = queryObj.executeUpdate();
                    if (insertVal > 0) {
                        skillSetRequest.setSkillsetId(skillSetId);
                        return skillSetId;
                    }
                }
            }


            
            
            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                skillSetRequest.setSkillsetId(skillSetId);
                return skillSetId;
            }


//            insertVal = queryObj.executeUpdate();
//            if (insertVal > 0) {
//                skillSetRequest.setSkillsetId(skillSetId);
//                return skillSetId;
//            }

        } catch (Exception e) {
            logger.error("Error occured in SkillsetDaoImpl::createSkillset" + e);
            return null;
        }
        return null;
    }


    @Transactional
    public String createSkillsett(SkillsetRequest skillSetRequest) throws Exception {
        String skillSetId = null;
        logger.info("Create skillset : " + skillSetRequest.toString());
        boolean isInserted;
        int insertVal;
        try {
            int idValue = getskillSetId();
            if (idValue > 9)
                skillSetId = "S_" + String.valueOf(idValue);
            else
                skillSetId = "S_0" + String.valueOf(idValue);
            String tenantId = TenantContext.getTenantId();
            skillSetRequest.setTenantId(tenantId);
            Query queryObj = firstEntityManager.createNativeQuery(SkillsetQueryConstant.INSERT_SKILLSET_DET);
            queryObj.setParameter("skillsetId", skillSetId);
            queryObj.setParameter("skillName", skillSetRequest.getSkillName());
            queryObj.setParameter("Language", skillSetRequest.getLanguage());
            queryObj.setParameter("TimeZone", skillSetRequest.getTimeZone());
            queryObj.setParameter("ChannelType", skillSetRequest.getChannelType());
            queryObj.setParameter("ServiceLevelThreshold", skillSetRequest.getServiceLevelThreshold());
            queryObj.setParameter("ServiceLevelGoal", skillSetRequest.getServiceLevelGoal());
            queryObj.setParameter("FirstCallResolution", skillSetRequest.getFirstCallResolution());
            queryObj.setParameter("AbandonedRateThreshold", skillSetRequest.getAbandonedRateThreshold());
            queryObj.setParameter("ShortCallThreshold", skillSetRequest.getShortCallThreshold());
            queryObj.setParameter("ShortAbandonedThreshold", skillSetRequest.getShortAbandonedThreshold());
            queryObj.setParameter("CountAbandonedSLA", skillSetRequest.getCountAbandonedSLA());
            queryObj.setParameter("Disposition", CommonUtil.nullRemove(skillSetRequest.getDisposition()));

            queryObj.setParameter("ForceACW", CommonUtil.nullRemove(skillSetRequest.getForceAcw()));
            queryObj.setParameter("ForceACWSec", CommonUtil.nullRemove(skillSetRequest.getForceACWSec()));
            queryObj.setParameter("AutoAnswer", CommonUtil.nullRemove(skillSetRequest.isAutoanswer()));
            queryObj.setParameter("AutoAnswerValue", CommonUtil.nullRemove(skillSetRequest.getAutoanswersec()));
            queryObj.setParameter("NoAnswer", CommonUtil.nullRemove(skillSetRequest.getNoAnswer()));
            queryObj.setParameter("VDNQueueId", CommonUtil.nullRemove(skillSetRequest.getVdnQueueId()));
            queryObj.setParameter("RoutingStrategy", CommonUtil.nullRemove(skillSetRequest.getRoutingStrategy()));
            queryObj.setParameter("NoAnswer", CommonUtil.nullRemove(skillSetRequest.getNoAnswer()));
            queryObj.setParameter("tenantId", tenantId);
            boolean success = createQueuebySkillSet(skillSetRequest, skillSetId);
            if (success) {
                insertVal = queryObj.executeUpdate();
                if (insertVal > 0) {
                    skillSetRequest.setSkillsetId(skillSetId);
                    return skillSetId;
                }
            }

        } catch (Exception e) {
            logger.error("Error occured in SkillsetDaoImpl::createSkillset" + e);
            return null;
        }

        return null;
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

    public boolean createQueuebySkillSet(SkillsetRequest skillSetRequest, String skillsetId) {

        String actionId;
        String tenantId = skillSetRequest.getTenantId();

        actionId = getActionSequence();
        String strategy = skillSetRequest.getRoutingStrategy();
//        if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Least Recent") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("leastrecent")) {
//            strategy = "leastrecent";
//        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Fewest Calls") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("fewestcalls")) {
//            strategy = "fewestcalls";
//        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Linear") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("linear")) {
//            strategy = "linear";
//        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Round Robin (M)") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("rrmemory")) {
//            strategy = "rrmemory";
//        }

        String wraptime = "5";
        if (skillSetRequest.getForceACWSec().isEmpty() || skillSetRequest.getForceACWSec().equalsIgnoreCase("null")) {
            wraptime = "5";
        } else {
            wraptime = skillSetRequest.getForceACWSec();
        }
        boolean isCreated = false;

        String id = skillSetRequest.getSkillsetId();
        String queueName;
        if (id.charAt(0) == 'C') {
            queueName = getQueueName("Voice_" + id, skillSetRequest.getChannelType(), skillSetRequest.getSkillName(), skillSetRequest.getTenantId());
        } else {
            queueName = getQueueName("Voice", skillSetRequest.getChannelType(), skillSetRequest.getSkillName(), skillSetRequest.getTenantId());
        }


        String queueJsonPayload = "{\n" +
                "    \"queueName\": \"" + queueName + "\",\n" +
                "    \"routingKey\": \"" + queueName + "\",\n" +
                "    \"durable\": true,\n" +
                "    \"exclusive\": false,\n" +
                "    \"autoDelete\": false,\n" +
                "    \"maxPriority\": 10\n" +
                "}";

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            // Use the correct API endpoint for queue creation
            HttpPost httpPost = new HttpPost(queueCreate);
            httpPost.setHeader("Content-Type", "application/json");
            StringEntity requestEntity = new StringEntity(queueJsonPayload);
            httpPost.setEntity(requestEntity);
            logger.info("Request : URL : "+queueCreate+" payload : " + queueJsonPayload);

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();
                String responseBody = "";

                if (responseEntity != null) {
                    responseBody = EntityUtils.toString(responseEntity);
                    logger.info("Response Body: " + responseBody);
                }

                if (responseCode == 200 && !responseBody.contains("Error")) {
                    logger.info("Queue created successfully");
                    QueueMetrics queueMetrics = new QueueMetrics();
                    queueMetrics.setSkillsetName(skillSetRequest.getSkillName());
                    queueMetrics.setQueueName(queueName);
                    queueMetrics.setTenantId(tenantId);
                    boolean status = redisService.storeQueueInfo(queueName, queueMetrics);

                    logger.info("Queue Name Metrics Creation on Redis : " + status);
                    isCreated = true;
                    try {
                        // Now create the queue in the database
                        Query queryObj = firstEntityManager.createNativeQuery("INSERT INTO ivx.queue_Skillset (" +
                                "actionid, name, queue_name, customer_code, musiconhold, timeout, ringinuse, " +
                                "retry, wrapuptime, autofill, maxlen, strategy, joinempty, leavewhenempty, " +
                                "reportholdtime, announcementstatus, annoucement_path, skillsetid,QueueMq,TenantId) " +
                                "VALUES (:actionid, :name, :queue_name, :customer_code, :musiconhold, :timeout, :ringinuse, " +
                                ":retry, :wrapuptime, :autofill, :maxlen, :strategy, :joinempty, :leavewhenempty, " +
                                ":reportholdtime, :announcementstatus, :annoucement_path, :skillsetid,:QueueMq,:tenantId)");

                        queryObj.setParameter("actionid", actionId);
                        queryObj.setParameter("name", queueName); // queue id
                        queryObj.setParameter("queue_name", skillSetRequest.getSkillName());
                        queryObj.setParameter("customer_code", "cognicx");
                        queryObj.setParameter("musiconhold", "test");
                        queryObj.setParameter("timeout", 120);
                        queryObj.setParameter("ringinuse", "no");
                        queryObj.setParameter("retry", 5);
                        queryObj.setParameter("wrapuptime", wraptime);
                        queryObj.setParameter("autofill", "no");
                        queryObj.setParameter("maxlen", 120);
                        queryObj.setParameter("strategy", strategy);
                        queryObj.setParameter("joinempty", "yes");
                        queryObj.setParameter("leavewhenempty", "no");
                        queryObj.setParameter("reportholdtime", "no");
                        queryObj.setParameter("announcementstatus", "yes");
                        queryObj.setParameter("annoucement_path", "www.test.com/announcement");
                        queryObj.setParameter("skillsetid", skillsetId);
                        queryObj.setParameter("QueueMq", queueName);
                        queryObj.setParameter("tenantId", tenantId); 
                        int insertVal = queryObj.executeUpdate();
                        if (insertVal > 0) {
                            logger.info("Queue for this skillset is inserted, Queue name: " + skillSetRequest.getSkillName());
                        }

                    } catch (Exception e) {
                        logger.error("Error on the insert queue value in the database: " + e.getMessage(), e);
                    }
                } else {
                    logger.error("Failed to create queue in RabbitMQ. Response code: " + responseCode + ", Response: " + responseBody);
                    isCreated = false;
                }
            } catch (ClientProtocolException e) {
                logger.error("ClientProtocolException occurred", e);
                return isCreated;
            } catch (Exception e) {
                logger.error("Exception occurred", e);
                return isCreated;
            }
        } catch (Exception e) {
            logger.error("Exception occurred during HTTP client setup", e);
            return isCreated;
        }
        return isCreated;
    }


    private boolean createLiveSkillsetData(String key) {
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

    @Transactional
    public Integer getskillSetId() {
        String maxVal;
        String tenantId = TenantContext.getTenantId(); 
        try {
            Query queryObj = firstEntityManager.createNativeQuery(SkillsetQueryConstant.GET_SKILLSET_ID);
            queryObj.setParameter("tenantId", tenantId);
            maxVal = (String) queryObj.getSingleResult();
            if (maxVal == null || maxVal.isEmpty()) {
                maxVal = "0";
            }
        } catch (Exception e) {
            logger.error("Error occured in SkillsetDaoImpl::getskillSetId" + e);
            return 1;
        }

        return Integer.valueOf(maxVal) + 1;
    }

    @Override
    @Transactional
    public List<Object[]> getSkillsetDetail() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId(); 
        try {
            Query queryObj = firstEntityManager.createNativeQuery(SkillsetQueryConstant.GET_SKILLSET_DET);
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in SkillsetDaoImpl::getSkillsetDetail" + e);
            return resultList;
        }

        return resultList;
    }


    @Override
    @Transactional
    public boolean updateSkillset(SkillsetRequest skillSetRequest) throws Exception {
        boolean isupdated = false;
        int insertVal;
        String tenantId = TenantContext.getTenantId();
        try {
            Query queryObj = firstEntityManager.createNativeQuery(SkillsetQueryConstant.UPDATE_SKILLSET_DET);
            queryObj.setParameter("skillName", skillSetRequest.getSkillName());
            queryObj.setParameter("Language", skillSetRequest.getLanguage());
            queryObj.setParameter("TimeZone", skillSetRequest.getTimeZone());
            queryObj.setParameter("ChannelType", skillSetRequest.getChannelType());
            queryObj.setParameter("ServiceLevelThreshold", skillSetRequest.getServiceLevelThreshold());
            queryObj.setParameter("ServiceLevelGoal", skillSetRequest.getServiceLevelGoal());
            queryObj.setParameter("FirstCallResolution", skillSetRequest.getFirstCallResolution());
            queryObj.setParameter("AbandonedRateThreshold", skillSetRequest.getAbandonedRateThreshold());
            queryObj.setParameter("ShortCallThreshold", skillSetRequest.getShortCallThreshold());
            queryObj.setParameter("ShortAbandonedThreshold", skillSetRequest.getShortAbandonedThreshold());
            queryObj.setParameter("CountAbandonedSLA", skillSetRequest.getCountAbandonedSLA());
            queryObj.setParameter("skillsetId", skillSetRequest.getSkillsetId());
            queryObj.setParameter("Disposition", CommonUtil.nullRemove(skillSetRequest.getDisposition()));

            queryObj.setParameter("ForceACW", CommonUtil.nullRemove(skillSetRequest.getForceAcw()));
            queryObj.setParameter("ForceACWSec", CommonUtil.nullRemove(skillSetRequest.getForceACWSec()));
            queryObj.setParameter("AutoAnswer", CommonUtil.nullRemove(skillSetRequest.isAutoanswer()));
            queryObj.setParameter("AutoAnswerValue", CommonUtil.nullRemove(skillSetRequest.getAutoanswersec()));
            queryObj.setParameter("NoAnswer", CommonUtil.nullRemove(skillSetRequest.getNoAnswer()));
            queryObj.setParameter("VDNQueueId", CommonUtil.nullRemove(skillSetRequest.getVdnQueueId()));
            queryObj.setParameter("RoutingStrategy", CommonUtil.nullRemove(skillSetRequest.getRoutingStrategy()));
            queryObj.setParameter("NoAnswer", CommonUtil.nullRemove(skillSetRequest.getNoAnswer()));
            queryObj.setParameter("tenantId", tenantId); 

            skillSetRequest.setTenantId(tenantId);
            if (skillSetRequest.getChannelType().equalsIgnoreCase("InBound") || skillSetRequest.getChannelType().equalsIgnoreCase("Blend")) {
                if (updateQueuebySkillSet(skillSetRequest)) {
                    insertVal = queryObj.executeUpdate();
                    if (insertVal > 0) {
                        return true;
                    }
                }
            } else {
                logger.info("Type : " + skillSetRequest.getChannelType());
                insertVal = queryObj.executeUpdate();
                if (insertVal > 0) {
                    return true;
                }
            }
        } catch (Exception e) {
            logger.error("Error occured in SkillsetDaoImpl::updateSkillset" + e);
            return false;
        }
        return isupdated;
    }


    @Override
    @Transactional
    public boolean validateVDNQueueId(SkillsetRequest skillsetRequest) {
        boolean validate = false;
        String tenantId = TenantContext.getTenantId(); 
        try {
            Query queryObj = firstEntityManager.createNativeQuery("SELECT count(*) FROM ivx.queue_Skillset WHERE TenantId=:tenantId and name = :name");
            queryObj.setParameter("name", skillsetRequest.getVdnQueueId());
            queryObj.setParameter("tenantId", tenantId); 
            Long count = ((Number) queryObj.getSingleResult()).longValue();
            if (count > 0)
                validate = false;
            else
                validate = true;
        } catch (Exception e) {
            logger.error("Error on get actionId from skillsetId: " + e.getMessage(), e);
        }
        return validate;
    }

    public boolean updateQueuebySkillSet(SkillsetRequest skillSetRequest) {
        String actionId = getActionIdbySkillsetID(skillSetRequest.getSkillsetId());
        String tenantId = skillSetRequest.getTenantId();
        String strategy = skillSetRequest.getRoutingStrategy();
        if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Least Recent") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("leastrecent")) {
            strategy = "leastrecent";
        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Fewest Calls") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("fewestcalls")) {
            strategy = "fewestcalls";
        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Linear") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("linear")) {
            strategy = "linear";
        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Round Robin (M)") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("rrmemory")) {
            strategy = "rrmemory";
        }

        String wraptime = "5";
        if (skillSetRequest.getForceACWSec().isEmpty() || skillSetRequest.getForceACWSec().equalsIgnoreCase("null")) {
            wraptime = "5";
        } else {
            wraptime = skillSetRequest.getForceACWSec();
        }
        boolean isUpdated = false;

        // First check if the queue exists

        String id = skillSetRequest.getSkillsetId();
        String queueName;
        if (id.charAt(0) == 'C') {
            queueName = getQueueName("Voice_" + id, skillSetRequest.getChannelType(), skillSetRequest.getSkillName(), tenantId);
        } else {
            queueName = getQueueName("Voice", skillSetRequest.getChannelType(), skillSetRequest.getSkillName(),tenantId);
        }
        boolean queueExists = checkQueueExists(queueName);

        if (queueExists) {
            logger.error("Queue exist in RabbitMQ: " + queueName);
            return true;
        }

        // Create JSON payload for QueueData to update
        String queueJsonPayload = "{\n" +
                "    \"queueName\": \"" + queueName + "\",\n" +
                "    \"routingKey\": \"" + skillSetRequest.getSkillName() + ".route\",\n" +
                "    \"durable\": true,\n" +
                "    \"exclusive\": false,\n" +
                "    \"autoDelete\": false,\n" +
                "    \"maxPriority\": 10\n" +
                "}";

        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            // Use the API endpoint for queue update
            HttpPost httpPost = new HttpPost(queueCreate);
            httpPost.setHeader("Content-Type", "application/json");
            StringEntity requestEntity = new StringEntity(queueJsonPayload);
            httpPost.setEntity(requestEntity);
            logger.info("Request : URL : " + queueUpdateAPI + " payload : " + queueJsonPayload);

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();
                String responseBody = "";

                if (responseEntity != null) {
                    responseBody = EntityUtils.toString(responseEntity);
                    logger.info("Response Body: " + responseBody);
                }

                if (responseCode == 200 && !responseBody.contains("Error")) {
                    QueueMetrics queueMetrics = new QueueMetrics();

                    queueMetrics.setSkillsetName(skillSetRequest.getSkillName());
                    queueMetrics.setQueueName(queueName);
                    queueMetrics.setTenantId(tenantId);
                    boolean status = redisService.storeQueueInfo(queueName, queueMetrics);
                    logger.info("Queue Name Metrics updated on Redis : " + status);
                    isUpdated = true;
                    try {
                        // Now update the queue in the database

                        Query queryObj = firstEntityManager.createNativeQuery("UPDATE ivx.queue_Skillset SET name = :name, queue_name = :queue_name, customer_code = :customer_code, musiconhold = :musiconhold, timeout = :timeout, ringinuse = :ringinuse, retry = :retry, wrapuptime = :wrapuptime, autofill = :autofill, maxlen = :maxlen, strategy = :strategy, joinempty = :joinempty, leavewhenempty = :leavewhenempty, reportholdtime = :reportholdtime, announcementstatus = :announcementstatus, annoucement_path = :annoucement_path WHERE TenantId=:tenantId and skillsetid = :skillsetid AND actionId = :actionId");

                        queryObj.setParameter("actionId", actionId);
                        queryObj.setParameter("name", skillSetRequest.getVdnQueueId()); // queue id
                        queryObj.setParameter("queue_name", skillSetRequest.getSkillName());
                        queryObj.setParameter("customer_code", "cognicx");
                        queryObj.setParameter("musiconhold", "test");
                        queryObj.setParameter("timeout", 120);
                        queryObj.setParameter("ringinuse", "no");
                        queryObj.setParameter("retry", 5);
                        queryObj.setParameter("wrapuptime", wraptime);
                        queryObj.setParameter("autofill", "no");
                        queryObj.setParameter("maxlen", 120);
                        queryObj.setParameter("strategy", strategy);
                        queryObj.setParameter("joinempty", "yes");
                        queryObj.setParameter("leavewhenempty", "no");
                        queryObj.setParameter("reportholdtime", "no");
                        queryObj.setParameter("announcementstatus", "yes");
                        queryObj.setParameter("annoucement_path", "www.test.com/announcement");
                        queryObj.setParameter("skillsetid", skillSetRequest.getSkillsetId());
                        queryObj.setParameter("tenantId", tenantId); 
                        int updateVal = queryObj.executeUpdate();
                        if (updateVal > 0) {
                            logger.info("Queue for this skillset is updated, Queue name: " + skillSetRequest.getSkillName());
                        } else {
                            logger.error("Failed to update queue in database: " + skillSetRequest.getSkillName());
                            isUpdated = false;
                        }
                    } catch (Exception e) {
                        logger.error("Error on the update queue value in the database: " + e.getMessage(), e);
                        isUpdated = false;
                    }
                } else {
                    logger.error("Failed to update queue in RabbitMQ. Response code: " + responseCode + ", Response: " + responseBody);
                    isUpdated = false;
                }
            } catch (ClientProtocolException e) {
                logger.error("ClientProtocolException occurred", e);
            } catch (Exception e) {
                logger.error("Exception occurred", e);
            }
        } catch (Exception e) {
            logger.error("Exception occurred during HTTP client setup", e);
        }
        return isUpdated;
    }


    /**
     * Check if a queue exists in RabbitMQ
     * @param queueName The name of the queue to check
     * @return true if the queue exists, false otherwise
     */


    private boolean checkQueueExists(String queueName) {
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            // Create JSON payload for queue check
            String jsonPayload = "\"" + queueName + "\"";

            HttpPost httpPost = new HttpPost(queueCheck);
            httpPost.setHeader("Content-Type", "application/json");
            StringEntity requestEntity = new StringEntity(jsonPayload);
            httpPost.setEntity(requestEntity);
            logger.info("Request : URL : " + queueCheck + " payload : " + jsonPayload);

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();
                String responseBody = "";

                if (responseEntity != null) {
                    responseBody = EntityUtils.toString(responseEntity);
                    logger.info("Response Body: " + responseBody);
                }

                if (responseCode == 200 && responseBody.contains("true")) {
                    return true;
                } else {
                    return false;
                }
            } catch (Exception e) {
                logger.error("Error checking if queue exists: " + e.getMessage(), e);
                return false;
            }
        } catch (Exception e) {
            logger.error("Exception occurred during HTTP client setup", e);
            return false;
        }
    }

    public boolean updateQueuebySkillSets(SkillsetRequest skillSetRequest) {
        String actionId = getActionIdbySkillsetID(skillSetRequest.getSkillsetId());
        String tenantId = TenantContext.getTenantId(); 
        String strategy = skillSetRequest.getRoutingStrategy();
        if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Least Recent") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("leastrecent")) {
            strategy = "leastrecent";
        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Fewest Calls") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("fewestcalls")) {
            strategy = "fewestcalls";
        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Linear") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("linear")) {
            strategy = "linear";
        } else if (skillSetRequest.getRoutingStrategy().equalsIgnoreCase("Round Robin (M)") || skillSetRequest.getRoutingStrategy().equalsIgnoreCase("rrmemory")) {
            strategy = "rrmemory";
        }

        String wraptime = "5";
        if (skillSetRequest.getForceACWSec().isEmpty() || skillSetRequest.getForceACWSec().equalsIgnoreCase("null")) {
            wraptime = "5";
        } else {
            wraptime = skillSetRequest.getForceACWSec();
        }
        boolean isCreated = false;
        String status = "Failure";
        String jsonPayload = "{\n" +
                "    \"actionid\": \"" + actionId + "\",\n" +
                "    \"name\": \"" + skillSetRequest.getVdnQueueId() + "\",\n" +
                "    \"queue_name\": \"" + skillSetRequest.getSkillName() + "\",\n" +
                "    \"customer_code\": \"cognicx\",\n" + //tenantID
                "    \"musiconhold\": \"test\",\n" +
                "    \"timeout\": 120,\n" +
                "    \"ringinuse\": \"no\",\n" +
                "    \"retry\": 5,\n" +
                "    \"wrapuptime\": " + wraptime + ",\n" +
                "    \"autofill\": \"yes\",\n" +
                "    \"maxlen\": 120,\n" +
                "    \"strategy\": \"" + strategy + "\",\n" +
                "    \"joinempty\": \"yes\",\n" +
                "    \"leavewhenempty\": \"no\",\n" +
                "    \"reportholdtime\": \"no\",\n" +
                "    \"announcementstatus\": \"yes\",\n" +
                "    \"annoucement_path\": \"www.test.com/annoucement\",\n" +
                "    \"caller_max_timeout\": " + callerTimeout + ",\n" +
                "    \"failover_location\": \"" + failoverLocation + "\",\n" +
                "    \"failover_destination\": \"" + failoverDestination + "\"" +
                "}";


        // Execute the request and handle the response
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            //            RequestConfig requestConfig = RequestConfig.custom()
//                    .setConnectTimeout(5000)
//                    .setConnectionRequestTimeout(5000)
//                    .setSocketTimeout(5000)
//                    .build();
            //            httpPost.setConfig(requestConfig);
            HttpPost httpPost = new HttpPost(queueUpdateAPI);
            httpPost.setHeader("Content-Type", "application/json");
            StringEntity requestEntity = new StringEntity(jsonPayload);
            httpPost.setEntity(requestEntity);
            logger.info("Request : URL : " + queueUpdateAPI + " payload : " + jsonPayload);

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                int responseCode = response.getStatusLine().getStatusCode();

                if (responseCode == 200) {
                    status = "SUCCESS";
                    isCreated = true;
                    try {
                        Query queryObj = firstEntityManager.createNativeQuery("UPDATE ivx.queue_Skillset SET name = :name, queue_name = :queue_name, customer_code = :customer_code, musiconhold = :musiconhold, timeout = :timeout, ringinuse = :ringinuse, retry = :retry, wrapuptime = :wrapuptime, autofill = :autofill, maxlen = :maxlen, strategy = :strategy, joinempty = :joinempty, leavewhenempty = :leavewhenempty, reportholdtime = :reportholdtime, announcementstatus = :announcementstatus, annoucement_path = :annoucement_path  WHERE TenantId=:tenantId and skillsetid =:skillsetid and actionId=:actionId");

			/*
			1) Least Recent (leastrecent)
			2) Fewest Calls (fewestcalls)
			3) Linear (linear)
			4) Round Robin-M (rrmemory)
			 */

                        queryObj.setParameter("actionId", actionId);
                        queryObj.setParameter("name", skillSetRequest.getVdnQueueId()); // queue id
                        queryObj.setParameter("queue_name", skillSetRequest.getSkillName());
                        queryObj.setParameter("customer_code", "cognicx");
                        queryObj.setParameter("musiconhold", "test");
                        queryObj.setParameter("timeout", 120);
                        queryObj.setParameter("ringinuse", "no");
                        queryObj.setParameter("retry", 5);
                        queryObj.setParameter("wrapuptime", wraptime);
                        queryObj.setParameter("autofill", "no");
                        queryObj.setParameter("maxlen", 120);
                        queryObj.setParameter("strategy", strategy);
                        queryObj.setParameter("joinempty", "yes");
                        queryObj.setParameter("leavewhenempty", "no");
                        queryObj.setParameter("reportholdtime", "no");
                        queryObj.setParameter("announcementstatus", "yes");
                        queryObj.setParameter("annoucement_path", "www.test.com/announcement");
                        queryObj.setParameter("skillsetid", skillSetRequest.getSkillsetId());
                        queryObj.setParameter("tenantId", tenantId); 
                        int insertVal = queryObj.executeUpdate();
                        if (insertVal > 0) {
                            logger.info("Queue for this skillset is inserted , Queue name : " + skillSetRequest.getSkillName());
                        }

                    } catch (Exception e) {
                        logger.error("Error on the insert queue value in the database");
                    }
                } else {
                    status = "FAILURE";
                    isCreated = false;
                }
                logger.info("Response Status Code: " + responseCode);

                if (responseEntity != null) {
                    String responseBody = EntityUtils.toString(responseEntity);
                    logger.info("Response Body: " + responseBody);
                }
            } catch (ClientProtocolException e) {
                logger.error("ClientProtocolException occurred", e);
            } catch (Exception e) {
                logger.error("Exception occurred", e);
            }
        } catch (Exception e) {
            logger.error("Exception occurred during HTTP client setup", e);
        }
        return isCreated;

    }

    @Transactional
    public String getActionIdbySkillsetID(String skillsetId) {
        String actionId = null;
        String tenantId = TenantContext.getTenantId();
        try {
            Query queryObj = firstEntityManager.createNativeQuery("Select actionId from ivx.queue_Skillset WHERE TenantId=:tenantId and skillsetid =:skillsetid");
            queryObj.setParameter("skillsetid", skillsetId);
            queryObj.setParameter("tenantId", tenantId); 
            actionId = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error on get actionId from skillsetId " + e.getMessage());
        }

        return actionId;
    }

    @Override
    @Transactional
    public List<Object[]> getSkillsetNameList() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();
        try {
            Query queryObj = firstEntityManager.createNativeQuery(SkillsetQueryConstant.GET_SKILLSET_DET_NAME);
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in SkillsetDaoImpl::getSkillsetNameList" + e);
            return resultList;
        }
        return resultList;
    }

    @Override
    @Transactional
    public boolean validateSkillsetName(SkillsetRequest skillsetRequest) {
    	String tenantId = TenantContext.getTenantId(); 
        try {
            Query queryObj = firstEntityManager.createNativeQuery(SkillsetQueryConstant.VALIDATE_SKILLSET_NAME);
            queryObj.setParameter("tenantId", tenantId);
            queryObj.setParameter("skillName", skillsetRequest.getSkillName());
            int result = (int) queryObj.getSingleResult();
            if (result > 0)
                return false;
            else
                return true;
        } catch (Exception e) {
            logger.error("Error occured in skillsetDaoImpl::validateSkillsetName" + e);
            return true;
        }
    }

}
