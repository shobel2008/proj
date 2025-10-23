package com.cognicx.ivx.dao.impl;

import com.cognicx.ivx.Dto.*;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.asterisk.customEvent.direct_inbound_call;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.constant.CampaignQueryConstant;
import com.cognicx.ivx.dao.CampaignDao;
import com.cognicx.ivx.dao.SkillsetDao;
import com.cognicx.ivx.model.UploadHistoryDet;
import com.cognicx.ivx.model.VdnQueue;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.response.LeadResponse;
import com.cognicx.ivx.response.QueueEvent;
import com.cognicx.ivx.util.CommonUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.*;
import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.util.EntityUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.asteriskjava.manager.event.QueueMemberAddedEvent;
import org.asteriskjava.manager.event.QueueMemberPauseEvent;
import org.asteriskjava.manager.event.QueueMemberStatusEvent;
import org.hibernate.exception.LockAcquisitionException;
import org.hibernate.query.NativeQuery;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;

import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

//import javax.persistence.Query;

@Repository("CampaignDao")
@Transactional
public class CampaignDaoImpl implements CampaignDao {
    private static final Logger logger = LogManager.getLogger(CampaignDaoImpl.class);

    @Value("${defaultCampaign}")
    private String defaultcampaign;

    @PersistenceContext(unitName = ApplicationConstant.FIRST_PERSISTENCE_UNIT_NAME)
    public EntityManager firstEntityManager;

    private final CloseableHttpClient httpClient;


    @Autowired
    private NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    @Autowired
    @Qualifier("firstJdbcTemplate")
    JdbcTemplate firstJdbcTemplate;

    // private SessionFactory sessionFactory;

    @Value("${callback.create.url}")
    private String callbackCreateUrl;

    @Value("${dcc.tenant-id}")
    private String tenantId;

    


    @Autowired
    SkillsetDao skillsetDao;

    private final ObjectMapper objectMapper = new ObjectMapper();


    private CampaignDetRequest campaignDetRequest;

    public CampaignDaoImpl(CloseableHttpClient httpClient) {
        this.httpClient = httpClient;
    }

    @Transactional
    public int getNextTenantCampaignSequence(String tenantId) {
        Integer lastSequence = null;

        try {
            lastSequence = firstJdbcTemplate.queryForObject(
                    "SELECT last_sequence FROM ivx.TenantCampaignSequence WHERE tenant_id = ?",
                    new Object[]{tenantId},
                    Integer.class
            );
        } catch (EmptyResultDataAccessException ex) {
            // No row found — treat it as sequence = 0
            lastSequence = 0;
        }

        int nextSequence = (lastSequence != null) ? lastSequence + 1 : 1;

        int rowsUpdated = firstJdbcTemplate.update(
                "UPDATE ivx.TenantCampaignSequence SET last_sequence = ? WHERE tenant_id = ?",
                nextSequence, tenantId
        );

        if (rowsUpdated == 0) {
            firstJdbcTemplate.update(
                    "INSERT INTO ivx.TenantCampaignSequence (tenant_id, last_sequence) VALUES (?, ?)",
                    tenantId, nextSequence
            );
        }

        return nextSequence;
    }


    public String createCampaign(CampaignDetRequest campaignDetRequest) throws Exception {
//        String campaignId = null;
        boolean isInserted;
        boolean isQueueCreated = false;
        boolean isAgentAssigned;
        String tenantId = TenantContext.getTenantId();
        int sequence = getNextTenantCampaignSequence(tenantId);
        int insertVal = 0;
        try {
//            int idValue = getCampaignId();
//            logger.info("Id Value for Campaign : " + idValue);
//            if (idValue > 9)
//                campaignId = "C_" + String.valueOf(idValue);
//            else
//                campaignId = "C_0" + String.valueOf(idValue);
            String campaignId = String.format("C_%02d", sequence);

            logger.info("Campaign Id created : " + campaignId);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CAMPAIGN_DET);
            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("name", campaignDetRequest.getCampaignName());
            queryObj.setParameter("desc", campaignDetRequest.getCampaignName());
            if ("true".equalsIgnoreCase(campaignDetRequest.getCampaignActive()))
                queryObj.setParameter("status", 1);
            else
                queryObj.setParameter("status", 0);
            queryObj.setParameter("maxAdvTime", campaignDetRequest.getMaxAdvNotice());
            queryObj.setParameter("retryDelay", campaignDetRequest.getRetryDelay());
            queryObj.setParameter("retryCount", campaignDetRequest.getRetryCount());
            queryObj.setParameter("concurrentCall", campaignDetRequest.getConcurrentCall());
            queryObj.setParameter("startDate", campaignDetRequest.getStartDate());
            queryObj.setParameter("startTime", campaignDetRequest.getStartTime());
            queryObj.setParameter("endDate", campaignDetRequest.getEndDate());
            queryObj.setParameter("endTime", campaignDetRequest.getEndTime());
            queryObj.setParameter("ftpLocation", campaignDetRequest.getFtpLocation());
            queryObj.setParameter("dncId", campaignDetRequest.getDncId());
            queryObj.setParameter("DailingMode", campaignDetRequest.getDailingMode());
            queryObj.setParameter("Queue", campaignDetRequest.getQueue());
            queryObj.setParameter("dispositionID", campaignDetRequest.getDispositionID());
            queryObj.setParameter("groupname", campaignDetRequest.getUserGroup());
            queryObj.setParameter("Dailingoption", campaignDetRequest.getDailingoption());
            queryObj.setParameter("tenantId", tenantId);
            /* New Change for Aafaq in queue creating in campaign created */
            String dailingMode = campaignDetRequest.getDailingMode();
            String campaignType = campaignDetRequest.getCampaignType();
            logger.info("Dialing Mode : " + dailingMode + " , Campaign Type : " + campaignType);
            if ((dailingMode.equalsIgnoreCase("Predictive") || dailingMode.equalsIgnoreCase("Progressive")) && campaignType.equalsIgnoreCase("Agent Based CBM")) {
                queryObj.setParameter("skillName", campaignDetRequest.getSkillName());
                queryObj.setParameter("forceacw", campaignDetRequest.getForceacw());
                queryObj.setParameter("acwseconds", campaignDetRequest.getAcwseconds());
                queryObj.setParameter("autoanswer", campaignDetRequest.getAutoanswer());
                queryObj.setParameter("autoanswervalue", campaignDetRequest.getAutoanswervalue());
                queryObj.setParameter("noanswer", campaignDetRequest.getNoanswer());
                queryObj.setParameter("queueName", campaignDetRequest.getQueueName());
                queryObj.setParameter("routingStrategy", campaignDetRequest.getRoutingStrategy());
                queryObj.setParameter("serviceLevelGoal", CommonUtil.nullRemove(campaignDetRequest.getServiceLevelGoal()));


                // acwseconds,autoanswer,autoanswervalue,noanswer
            } else {
                queryObj.setParameter("skillName", CommonUtil.nullRemove(campaignDetRequest.getSkillName()));
                queryObj.setParameter("forceacw", CommonUtil.nullRemove(campaignDetRequest.getForceacw()));
                queryObj.setParameter("acwseconds", CommonUtil.nullRemove(campaignDetRequest.getAcwseconds()));
                queryObj.setParameter("autoanswer", CommonUtil.nullRemove(campaignDetRequest.getAutoanswer()));
                queryObj.setParameter("autoanswervalue", CommonUtil.nullRemove(campaignDetRequest.getAutoanswervalue()));
                queryObj.setParameter("noanswer", CommonUtil.nullRemove(campaignDetRequest.getNoanswer()));
                queryObj.setParameter("queueName", CommonUtil.nullRemove(campaignDetRequest.getQueueName()));
                queryObj.setParameter("routingStrategy", CommonUtil.nullRemove(campaignDetRequest.getRoutingStrategy()));
                queryObj.setParameter("serviceLevelGoal", CommonUtil.nullRemove(campaignDetRequest.getServiceLevelGoal()));

            }

            queryObj.setParameter("campaignType", campaignDetRequest.getCampaignType());
            if (!"".equalsIgnoreCase(campaignDetRequest.getFtpUsername())
                    && !"".equalsIgnoreCase(campaignDetRequest.getFtpPassword()))
                queryObj.setParameter("ftpCredentials",
                        campaignDetRequest.getFtpUsername() + ";" + campaignDetRequest.getFtpPassword());
            else
                queryObj.setParameter("ftpCredentials", null);
            queryObj.setParameter("fileName", campaignDetRequest.getFileName());
            // queryObj.setParameter("callBefore", campaignDetRequest.getCallBefore());


            logger.info("Insert on Campaign Id : " + campaignId + " and the campaign Dailing mode : " + campaignDetRequest.getDailingMode());
            if ((dailingMode.equalsIgnoreCase("Predictive") || dailingMode.equalsIgnoreCase("Progressive")) && campaignType.equalsIgnoreCase("Agent Based CBM")) {

                SkillsetRequest skillsetRequest = new SkillsetRequest();
                skillsetRequest.setForceACWSec(campaignDetRequest.getAcwseconds());
                skillsetRequest.setRoutingStrategy(campaignDetRequest.getRoutingStrategy());
                skillsetRequest.setAutoanswer(campaignDetRequest.getAutoanswer());
                skillsetRequest.setChannelType("OutBound");
                skillsetRequest.setAutoanswersec(campaignDetRequest.getAutoanswervalue());
                skillsetRequest.setSkillsetId(campaignId);
                skillsetRequest.setVdnQueueId(campaignDetRequest.getQueueName());
                skillsetRequest.setSkillName(campaignDetRequest.getSkillName());
                skillsetRequest.setTenantId(tenantId);
                campaignDetRequest.setCampaignId(campaignId);
                campaignDetRequest.setTenantId(tenantId);
//                isAgentAssigned = createSkillSetforAgent(campaignDetRequest);

//                logger.info(" Agent Assigned  : " + isAgentAssigned);

                isQueueCreated = skillsetDao.createQueuebySkillSet(skillsetRequest, campaignId);


                campaignDetRequest.setCampaignId(campaignId);
                logger.info(" Queue is Created : " + isQueueCreated);
                if (isQueueCreated) {
//                    logger.info(" Agent Assigned  : " + createSkillSetforAgent(campaignDetRequest));
                    insertVal = queryObj.executeUpdate();
                    if (insertVal > 0) {
                        campaignDetRequest.setCampaignId(campaignId);
                        insertCampaignStatus(campaignDetRequest);
                        isInserted = createCampaignWeek(campaignDetRequest);
                        if (isInserted)
                            return campaignId;
                    }
                } else {
                    logger.info("Queue is not created ...");
//                   logger.info("Queue is not created, so aassigned agent are deleted in skillset : "+ deleteUserCampaignID(campaignId));
                    return "Queue";
                }
            } else {
                insertVal = queryObj.executeUpdate();
                if (insertVal > 0) {
                    campaignDetRequest.setCampaignId(campaignId);
                    insertCampaignStatus(campaignDetRequest);
                    isInserted = createCampaignWeek(campaignDetRequest);
                    if (isInserted)
                        return campaignId;
                }
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::createCampaign" + str.toString());
            return null;
        }
//        finally {
//            if (firstEntityManager.isOpen()) {
//                 firstEntityManager.close();
//            }
//        }
        return null;
    }
//    @Transactional
//    public String createCampaign(CampaignDetRequest campaignDetRequest) throws Exception {
//        String campaignId;
//        boolean isInserted;
//        int insertVal;
//        try {
//            int idValue = getCampaignId();
//            logger.info("Id Value for Campaign : " + idValue);
//            if (idValue > 9)
//                campaignId = "C_" + idValue;
//            else
//                campaignId = "C_0" + idValue;
//
//            logger.info("Campaign Id created : " + campaignId);
//            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CAMPAIGN_DET);
//            queryObj.setParameter("campaignId", campaignId);
//            queryObj.setParameter("name", campaignDetRequest.getCampaignName());
//            queryObj.setParameter("desc", campaignDetRequest.getCampaignName());
//            if ("true".equalsIgnoreCase(campaignDetRequest.getCampaignActive()))
//                queryObj.setParameter("status", 1);
//            else
//                queryObj.setParameter("status", 0);
//            queryObj.setParameter("maxAdvTime", campaignDetRequest.getMaxAdvNotice());
//            queryObj.setParameter("retryDelay", campaignDetRequest.getRetryDelay());
//            queryObj.setParameter("retryCount", campaignDetRequest.getRetryCount());
//            queryObj.setParameter("concurrentCall", campaignDetRequest.getConcurrentCall());
//            queryObj.setParameter("startDate", campaignDetRequest.getStartDate());
//            queryObj.setParameter("startTime", campaignDetRequest.getStartTime());
//            queryObj.setParameter("endDate", campaignDetRequest.getEndDate());
//            queryObj.setParameter("endTime", campaignDetRequest.getEndTime());
//            queryObj.setParameter("ftpLocation", campaignDetRequest.getFtpLocation());
//            queryObj.setParameter("dncId", campaignDetRequest.getDncId());
//            queryObj.setParameter("DailingMode", campaignDetRequest.getDailingMode());
//            queryObj.setParameter("Queue", campaignDetRequest.getQueue());
//            queryObj.setParameter("dispositionID", campaignDetRequest.getDispositionID());
//            queryObj.setParameter("groupname", campaignDetRequest.getUserGroup());
//            queryObj.setParameter("Dailingoption", campaignDetRequest.getDailingoption());
////            queryObj.setParameter("forceacw", campaignDetRequest.getForceacw());
////            queryObj.setParameter("acwseconds", campaignDetRequest.getAcwseconds());
////            queryObj.setParameter("autoanswer", campaignDetRequest.getAutoanswer());
////            queryObj.setParameter("autoanswervalue", campaignDetRequest.getAutoanswervalue());
////            queryObj.setParameter("noanswer", campaignDetRequest.getNoanswer());
//            queryObj.setParameter("queueName", campaignDetRequest.getQueueName());
//            queryObj.setParameter("campaignType", campaignDetRequest.getCampaignType());
//            if (!"".equalsIgnoreCase(campaignDetRequest.getFtpUsername())
//                    && !"".equalsIgnoreCase(campaignDetRequest.getFtpPassword()))
//                queryObj.setParameter("ftpCredentials",
//                        campaignDetRequest.getFtpUsername() + ";" + campaignDetRequest.getFtpPassword());
//            else
//                queryObj.setParameter("ftpCredentials", null);
//            queryObj.setParameter("fileName", campaignDetRequest.getFileName());
//            // queryObj.setParameter("callBefore", campaignDetRequest.getCallBefore());
//            insertVal = queryObj.executeUpdate();
//            if (insertVal > 0) {
//                campaignDetRequest.setCampaignId(campaignId);
//                insertCampaignStatus(campaignDetRequest);
//                isInserted = createCampaignWeek(campaignDetRequest);
//                if (isInserted)
//                    return campaignId;
//            }
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Error occured in CampaignDaoImpl::createCampaign" + str);
//            return null;
//        }
////        finally {
////            if (firstEntityManager.isOpen()) {
////                 firstEntityManager.close();
////            }
////        }
//        return null;
//    }

    @Transactional
    public Integer getCampaignId() {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_ID);
            maxVal = (Integer) queryObj.getSingleResult();
//            queryObj.setParameter("tenantId", tenantId);
            if (maxVal == null) {
                maxVal = 0;
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignId" + e);
            return 1;
        }
        return maxVal + 1;
    }

    @Transactional
    public boolean createCampaignWeek(CampaignDetRequest campaignDetRequest) throws Exception {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CAMPAIGN_WEEK_DET);
            for (CampaignWeekDetRequest campaignWeekDetRequest : campaignDetRequest.getWeekDaysTime()) {
                queryObj.setParameter("campaignId", campaignDetRequest.getCampaignId());
                queryObj.setParameter("day", campaignWeekDetRequest.getDay());
                if ("true".equalsIgnoreCase(campaignWeekDetRequest.getActive()))
                    queryObj.setParameter("status", 1);
                else
                    queryObj.setParameter("status", 0);
                queryObj.setParameter("startTime", campaignWeekDetRequest.getStartTime());
                queryObj.setParameter("endTime", campaignWeekDetRequest.getEndTime());
                queryObj.setParameter("tenantId", tenantId);
                queryObj.executeUpdate();
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::createCampaignWeek" + e);
            throw e;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public List<Object[]> getCampaignDet(String userGroup) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_BY_USERGROUP);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("groupName", userGroup);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignDet" + e);
            return resultList;
        }
        return resultList;
    }

    @SuppressWarnings("unchecked")
    @Override
    public List<Object[]> getCampaignDet() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET);
            queryObj.setParameter("tenantId", tenantId);

            // queryObj.setParameter("groupName", userGroup);
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                // for (Object[] row : resultList) {
                // CampaignDetRequest value = (CampaignDetRequest)row;
                // logger.info("Campaign Details : "+value.toString());
                //// for (Object column : row) {
                //// logger.info("result list ::" + column.toString() + "\t");
                //// }
                //// logger.info("");
                // }
            } else {
                logger.info("No campaign details found.");
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignDet" + e);
            return resultList;
        }
        return resultList;
    }


    @Transactional
    public List<Object[]> getCampaignDetActiveStatus() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_ACTIVE_STATUS_SP);
            queryObj.setParameter("tenantId", tenantId);

            // queryObj.setParameter("groupName", userGroup);
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                // for (Object[] row : resultList) {
                // CampaignDetRequest value = (CampaignDetRequest)row;
                // logger.info("Campaign Details : "+value.toString());
                //// for (Object column : row) {
                //// logger.info("result list ::" + column.toString() + "\t");
                //// }
                //// logger.info("");
                // }
            } else {
                logger.info("No campaign details found.");
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignDet" + e);
            return resultList;
        }
        return resultList;
    }

    @Transactional
    public List<Object[]> getCampaignDetActiveStatus_T() {
        List<Object[]> resultList = null;
//        String tenantId = campaignDetRequest.getTenantId();
        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_ACTIVE_STATUS_SP_T);
//            queryObj.setParameter("tenantId", tenantId);

            // queryObj.setParameter("groupName", userGroup);
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                // for (Object[] row : resultList) {
                // CampaignDetRequest value = (CampaignDetRequest)row;
                // logger.info("Campaign Details : "+value.toString());
                //// for (Object column : row) {
                //// logger.info("result list ::" + column.toString() + "\t");
                //// }
                //// logger.info("");
                // }
            } else {
                logger.info("No campaign details found.");
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignDet" + e);
            return resultList;
        }
        return resultList;
    }

    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public List<Object[]> getCampaignDetForRT(PageRequest request) {
        List<Object[]> resultList = null;

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_RT);
            int limit = request.getLimit();
            int offset = request.getOffset();
//            String tenantId = TenantContext.getTenantId(); 

//            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("offset", offset);
            queryObj.setParameter("limit", limit);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignDet" + e);
            return resultList;
        }
        return resultList;
    }

    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public Map<String, List<CampaignWeekDetRequest>> getCampaignWeekDet() {
        List<Object[]> resultList;
        Map<String, List<CampaignWeekDetRequest>> campaignWeekDet = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_WEEK_DET);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                campaignWeekDet = new LinkedHashMap<>();
                for (Object[] obj : resultList) {
                    if (!preVal.equalsIgnoreCase(String.valueOf(obj[1]))) {
                        preVal = String.valueOf(obj[1]);
                        campaignWeekDet.put(preVal, new ArrayList<>());
                    }
                    CampaignWeekDetRequest campaignWeekDetRequest = new CampaignWeekDetRequest();
                    campaignWeekDetRequest.setCampaignId(preVal);
                    campaignWeekDetRequest.setCampaignWeekId(String.valueOf(obj[0]));
                    campaignWeekDetRequest.setDay(String.valueOf(obj[2]));
                    campaignWeekDetRequest.setActive(String.valueOf(obj[3]));
                    campaignWeekDetRequest.setStartTime(String.valueOf(obj[4]));
                    campaignWeekDetRequest.setEndTime(String.valueOf(obj[5]));
                    campaignWeekDetRequest.setTenantId(tenantId);

                    campaignWeekDet.get(preVal).add(campaignWeekDetRequest);
                }
            }
        } catch (Exception e) {
            campaignWeekDet = null;
            logger.error("Error occured in CampaignDaoImpl::getCampaignWeekDet" + e);
            return campaignWeekDet;
        }
        return campaignWeekDet;
    }

    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public Map<String, List<CampaignWeekDetRequest>> getCampaignWeekDet_T() {
        List<Object[]> resultList;
        Map<String, List<CampaignWeekDetRequest>> campaignWeekDet = null;
//        String tenantId = campaignDetRequest.getTenantId(); 
//        String tenantId = TenantContext.getTenantId(); 


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_WEEK_DET_T);
//            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                campaignWeekDet = new LinkedHashMap<>();
                for (Object[] obj : resultList) {

                    if (!preVal.equalsIgnoreCase(String.valueOf(obj[1]) + "_" + String.valueOf(obj[6]))) {
                        preVal = String.valueOf(obj[1]) + "_" + String.valueOf(obj[6]);
                        campaignWeekDet.put(preVal, new ArrayList<>());
                    }
                    CampaignWeekDetRequest campaignWeekDetRequest = new CampaignWeekDetRequest();
                    campaignWeekDetRequest.setCampaignId(String.valueOf(obj[1]));
                    campaignWeekDetRequest.setCampaignWeekId(String.valueOf(obj[0]));
                    campaignWeekDetRequest.setDay(String.valueOf(obj[2]));
                    campaignWeekDetRequest.setActive(String.valueOf(obj[3]));
                    campaignWeekDetRequest.setStartTime(String.valueOf(obj[4]));
                    campaignWeekDetRequest.setEndTime(String.valueOf(obj[5]));
                    campaignWeekDetRequest.setTenantId(String.valueOf(obj[6]));

                    campaignWeekDet.get(preVal).add(campaignWeekDetRequest);
                }
            }
        } catch (Exception e) {
            campaignWeekDet = null;
            logger.error("Error occured in CampaignDaoImpl::getCampaignWeekDet" + e);
            return campaignWeekDet;
        }
        return campaignWeekDet;
    }


    @Override
    @Transactional
    public boolean updateCampaign(CampaignDetRequest campaignDetRequest) throws Exception {
        boolean isupdated;
        int insertVal;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_DET);
            queryObj.setParameter("name", campaignDetRequest.getCampaignName());
            queryObj.setParameter("tenantId", tenantId);
            if ("true".equalsIgnoreCase(campaignDetRequest.getCampaignActive()))
                queryObj.setParameter("status", 1);
            else
                queryObj.setParameter("status", 0);
            queryObj.setParameter("maxAdvTime", campaignDetRequest.getMaxAdvNotice());
            queryObj.setParameter("retryDelay", campaignDetRequest.getRetryDelay());
            queryObj.setParameter("retryCount", campaignDetRequest.getRetryCount());
            queryObj.setParameter("concurrentCall", campaignDetRequest.getConcurrentCall());
            queryObj.setParameter("startDate", campaignDetRequest.getStartDate());
            queryObj.setParameter("startTime", campaignDetRequest.getStartTime());
            queryObj.setParameter("endDate", campaignDetRequest.getEndDate());
            queryObj.setParameter("endTime", campaignDetRequest.getEndTime());
            queryObj.setParameter("ftpLocation", campaignDetRequest.getFtpLocation());
            queryObj.setParameter("dncId", campaignDetRequest.getDncId());
            queryObj.setParameter("DailingMode", campaignDetRequest.getDailingMode());
            queryObj.setParameter("Queue", campaignDetRequest.getQueue());
            queryObj.setParameter("dispositionID", campaignDetRequest.getDispositionID());
            queryObj.setParameter("groupname", campaignDetRequest.getUserGroup());
            queryObj.setParameter("Dailingoption", campaignDetRequest.getDailingoption());
//            queryObj.setParameter("forceacw", campaignDetRequest.getForceacw());
//            queryObj.setParameter("acwseconds", campaignDetRequest.getAcwseconds());
//            queryObj.setParameter("autoanswer", campaignDetRequest.getAutoanswer());
//            queryObj.setParameter("autoanswervalue", campaignDetRequest.getAutoanswervalue());
//            queryObj.setParameter("noanswer", campaignDetRequest.getNoanswer());

            String dailingMode = campaignDetRequest.getDailingMode();
            String campaignType = campaignDetRequest.getCampaignType();
            logger.info("Dialing Mode : " + dailingMode + " , Campaign Type : " + campaignType);
            if ((dailingMode.equalsIgnoreCase("Predictive") || dailingMode.equalsIgnoreCase("Progressive")) && campaignType.equalsIgnoreCase("Agent Based CBM")) {
                queryObj.setParameter("skillName", campaignDetRequest.getSkillName());
                queryObj.setParameter("forceacw", campaignDetRequest.getForceacw());
                queryObj.setParameter("acwseconds", campaignDetRequest.getAcwseconds());
                queryObj.setParameter("autoanswer", campaignDetRequest.getAutoanswer());
                queryObj.setParameter("autoanswervalue", campaignDetRequest.getAutoanswervalue());
                queryObj.setParameter("noanswer", campaignDetRequest.getNoanswer());
                queryObj.setParameter("queueName", campaignDetRequest.getQueueName());
                queryObj.setParameter("routingStrategy", campaignDetRequest.getRoutingStrategy());
                queryObj.setParameter("serviceLevelGoal", CommonUtil.nullRemove(campaignDetRequest.getServiceLevelGoal()));

                // acwseconds,autoanswer,autoanswervalue,noanswer
            } else {
                queryObj.setParameter("skillName", CommonUtil.nullRemove(campaignDetRequest.getSkillName()));
                queryObj.setParameter("forceacw", CommonUtil.nullRemove(campaignDetRequest.getForceacw()));
                queryObj.setParameter("acwseconds", CommonUtil.nullRemove(campaignDetRequest.getAcwseconds()));
                queryObj.setParameter("autoanswer", CommonUtil.nullRemove(campaignDetRequest.getAutoanswer()));
                queryObj.setParameter("autoanswervalue", CommonUtil.nullRemove(campaignDetRequest.getAutoanswervalue()));
                queryObj.setParameter("noanswer", CommonUtil.nullRemove(campaignDetRequest.getNoanswer()));
                queryObj.setParameter("queueName", CommonUtil.nullRemove(campaignDetRequest.getQueueName()));
                queryObj.setParameter("routingStrategy", CommonUtil.nullRemove(campaignDetRequest.getRoutingStrategy()));
                queryObj.setParameter("serviceLevelGoal", CommonUtil.nullRemove(campaignDetRequest.getServiceLevelGoal()));
            }
//            queryObj.setParameter("queueName", campaignDetRequest.getQueueName());
            queryObj.setParameter("campaignType", campaignDetRequest.getCampaignType());
            if (!"".equalsIgnoreCase(campaignDetRequest.getFtpUsername())
                    && !"".equalsIgnoreCase(campaignDetRequest.getFtpPassword()))
                queryObj.setParameter("ftpCredentials",
                        campaignDetRequest.getFtpUsername() + ";" + campaignDetRequest.getFtpPassword());
            else
                queryObj.setParameter("ftpCredentials", null);
            // queryObj.setParameter("callBefore", campaignDetRequest.getCallBefore());
            queryObj.setParameter("fileName", campaignDetRequest.getFileName());
            queryObj.setParameter("campaignId", campaignDetRequest.getCampaignId());
            String campaignId = campaignDetRequest.getCampaignId();
            logger.info("Update on Campaign Id : " + campaignId + " and the campaign Dailing mode : " + campaignDetRequest.getDailingMode());
            if ((dailingMode.equalsIgnoreCase("Predictive") || dailingMode.equalsIgnoreCase("Progressive")) && campaignType.equalsIgnoreCase("Agent Based CBM")) {

                SkillsetRequest skillsetRequest = new SkillsetRequest();
                skillsetRequest.setForceACWSec(campaignDetRequest.getAcwseconds());
                skillsetRequest.setRoutingStrategy(campaignDetRequest.getRoutingStrategy());
                skillsetRequest.setAutoanswer(campaignDetRequest.getAutoanswer());
                skillsetRequest.setChannelType("OutBound");
                skillsetRequest.setSkillsetId(campaignId);
                skillsetRequest.setVdnQueueId(campaignDetRequest.getQueueName());
                skillsetRequest.setSkillName(campaignDetRequest.getSkillName());
                skillsetRequest.setTenantId(tenantId);
                boolean isQueueCreated = skillsetDao.updateQueuebySkillSet(skillsetRequest);
                campaignDetRequest.setCampaignId(campaignId);
                logger.info(" Queue is Updated : " + isQueueCreated);
                if (isQueueCreated) {
//                    if (updateAgentSkillset(campaignDetRequest)) {
//                        logger.info(" Agent Assigning is Updated : " + createSkillSetforAgent(campaignDetRequest));
//                    } else {
//                        return false;
//                    }
                    insertVal = queryObj.executeUpdate();
                    if (insertVal > 0) {
                        updateCampaignStatus(campaignDetRequest);
                        isupdated = updateCampaignWeek(campaignDetRequest);
                        if (isupdated)
                            return true;
                    }
                }
            } else {
                insertVal = queryObj.executeUpdate();
                if (insertVal > 0) {
                    updateCampaignStatus(campaignDetRequest);
                    isupdated = updateCampaignWeek(campaignDetRequest);
                    if (isupdated)
                        return true;
                }
            }

//            insertVal = queryObj.executeUpdate();
//            if (insertVal > 0) {
//                updateCampaignStatus(campaignDetRequest);
//                isupdated = updateCampaignWeek(campaignDetRequest);
//                if (isupdated)
//                    return true;
//            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::updateCampaign" + e);
            return false;
        }
        return false;
    }


    @Transactional
    public boolean updateCampaigns(CampaignDetRequest campaignDetRequest) throws Exception {
        boolean isupdated;
        int insertVal;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_DET);
            queryObj.setParameter("name", campaignDetRequest.getCampaignName());
            if ("true".equalsIgnoreCase(campaignDetRequest.getCampaignActive()))
                queryObj.setParameter("status", 1);
            else
                queryObj.setParameter("status", 0);
            queryObj.setParameter("maxAdvTime", campaignDetRequest.getMaxAdvNotice());
            queryObj.setParameter("retryDelay", campaignDetRequest.getRetryDelay());
            queryObj.setParameter("retryCount", campaignDetRequest.getRetryCount());
            queryObj.setParameter("concurrentCall", campaignDetRequest.getConcurrentCall());
            queryObj.setParameter("startDate", campaignDetRequest.getStartDate());
            queryObj.setParameter("startTime", campaignDetRequest.getStartTime());
            queryObj.setParameter("endDate", campaignDetRequest.getEndDate());
            queryObj.setParameter("endTime", campaignDetRequest.getEndTime());
            queryObj.setParameter("ftpLocation", campaignDetRequest.getFtpLocation());
            queryObj.setParameter("dncId", campaignDetRequest.getDncId());
            queryObj.setParameter("DailingMode", campaignDetRequest.getDailingMode());
            queryObj.setParameter("Queue", campaignDetRequest.getQueue());
            queryObj.setParameter("dispositionID", campaignDetRequest.getDispositionID());
            queryObj.setParameter("groupname", campaignDetRequest.getUserGroup());
            queryObj.setParameter("Dailingoption", campaignDetRequest.getDailingoption());
            queryObj.setParameter("tenantId", tenantId);
//            queryObj.setParameter("forceacw", campaignDetRequest.getForceacw());
//            queryObj.setParameter("acwseconds", campaignDetRequest.getAcwseconds());
//            queryObj.setParameter("autoanswer", campaignDetRequest.getAutoanswer());
//            queryObj.setParameter("autoanswervalue", campaignDetRequest.getAutoanswervalue());
//            queryObj.setParameter("noanswer", campaignDetRequest.getNoanswer());
            queryObj.setParameter("queueName", campaignDetRequest.getQueueName());
            queryObj.setParameter("campaignType", campaignDetRequest.getCampaignType());
            if (!"".equalsIgnoreCase(campaignDetRequest.getFtpUsername())
                    && !"".equalsIgnoreCase(campaignDetRequest.getFtpPassword()))
                queryObj.setParameter("ftpCredentials",
                        campaignDetRequest.getFtpUsername() + ";" + campaignDetRequest.getFtpPassword());
            else
                queryObj.setParameter("ftpCredentials", null);
            // queryObj.setParameter("callBefore", campaignDetRequest.getCallBefore());
            queryObj.setParameter("fileName", campaignDetRequest.getFileName());
            queryObj.setParameter("campaignId", campaignDetRequest.getCampaignId());
            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                updateCampaignStatus(campaignDetRequest);
                isupdated = updateCampaignWeek(campaignDetRequest);
                if (isupdated)
                    return true;
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::updateCampaign" + e);
            return false;
        }
        return false;
    }


    @Transactional
    public boolean updateCampaignWeek(CampaignDetRequest campaignDetRequest) throws Exception {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_WEEK_DET);
            for (CampaignWeekDetRequest campaignWeekDetRequest : campaignDetRequest.getWeekDaysTime()) {
                queryObj.setParameter("day", campaignWeekDetRequest.getDay());
                if ("true".equalsIgnoreCase(campaignWeekDetRequest.getActive()))
                    queryObj.setParameter("status", 1);
                else
                    queryObj.setParameter("status", 0);
                queryObj.setParameter("startTime", campaignWeekDetRequest.getStartTime());
                queryObj.setParameter("endTime", campaignWeekDetRequest.getEndTime());
                queryObj.setParameter("campaignWeekId", campaignWeekDetRequest.getCampaignWeekId());
                queryObj.setParameter("tenantId", tenantId);

                queryObj.executeUpdate();
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::updateCampaignWeek" + e);
            throw e;
        }
        return true;
    }

    // @Override
    // public boolean updateCallDetail(UpdateCallDetRequest updateCallDetRequest)
    // throws Exception {
    // int insertVal, retryCount = 0;
    // try {
    // updateCallDetRequest.setRetryCount(getCallRetryCount(updateCallDetRequest.getContactId()));
    // if (!"ANSWERED".equalsIgnoreCase(updateCallDetRequest.getCallStatus())) {
    // retryCount = updateCallDetRequest.getRetryCount() + 1;
    // } else if ("ANSWERED".equalsIgnoreCase(updateCallDetRequest.getCallStatus()))
    // {
    // if (updateCallDetRequest.getCallerResponse() == null
    // || updateCallDetRequest.getCallerResponse().isEmpty()) {
    // updateCallDetRequest.setCallerResponse("0");
    // }
    // retryCount = updateCallDetRequest.getRetryCount();
    // }
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.UPADTE_SURVEY_CALL_DET);
    // queryObj.setParameter("callerResponse",
    // updateCallDetRequest.getCallerResponse());
    // queryObj.setParameter("callStatus", updateCallDetRequest.getCallStatus());
    // queryObj.setParameter("callDuration",
    // updateCallDetRequest.getCallDuration());
    // queryObj.setParameter("retryCount", retryCount);
    // queryObj.setParameter("contactId", updateCallDetRequest.getContactId());
    // insertVal = queryObj.executeUpdate();
    // queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CALL_RETRY_DET);
    // queryObj.setParameter("contactId", updateCallDetRequest.getContactId());
    // queryObj.setParameter("callStatus", updateCallDetRequest.getCallStatus());
    // queryObj.setParameter("retryCount", retryCount);
    // queryObj.executeUpdate();
    // if (insertVal > 0) {
    // return true;
    // }
    // } catch (Exception e) {
    // logger.error("Error occured in CampaignDaoImpl::updateCallDetail" + e);
    // return false;
    // }
    // return false;
    // }

    @Transactional
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    public synchronized String getcampaigndetail(String actionid) {
        String campid = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_ID_CDR);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("tenantId", tenantId);


            campid = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignId" + e);
        }
        return campid;
    }

    @Transactional
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    public synchronized String getcampaigndetailName(String actionid) {
        String campid = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_NAME_CDR);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("actionid", actionid);
            campid = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignName" + e);
        }
        return campid;
    }

    @Transactional
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    private synchronized Integer isActionUniqueIdAvail(String actionid, String uniqueid) {
        Integer maxVal;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTION_UNIQUEID_AVAIL);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("uniqueid", uniqueid);
            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::actionid" + e);
            return 0;
        }
        return maxVal;
    }

    @Transactional
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    public synchronized boolean updateCallDetail(UpdateCallDetRequest updateCallDetRequest) throws Exception {
        int insertVal = 0, retryCount = 0;
        String callStatus = "";
        String tenantId = updateCallDetRequest.getTenantId();

        try {
            logger.info("Disposition :: " + updateCallDetRequest.getDisposition());
            logger.info("Dial Status :: " + updateCallDetRequest.getDialstatus());
            updateCallDetRequest.setRetryCount(getCallRetryCount(updateCallDetRequest.getActionid()));
            if (!"ANSWERED".equalsIgnoreCase(updateCallDetRequest.getDisposition())) {
                retryCount = updateCallDetRequest.getRetryCount() + 1;
            } else if ("ANSWERED".equalsIgnoreCase(updateCallDetRequest.getDisposition())) {
                if (updateCallDetRequest.getCallerResponse() == null
                        || updateCallDetRequest.getCallerResponse().isEmpty()) {
                    updateCallDetRequest.setCallerResponse("0");
                }
                retryCount = updateCallDetRequest.getRetryCount();
            }

            // if (updateCallDetRequest.getDisposition().equalsIgnoreCase("ANSWERED")) {
            // callStatus = "ANSWERED";
            // } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("BUSY")) {
            // callStatus = "BUSY";
            // } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("BUSY") &&
            // updateCallDetRequest.getDialstatus().equalsIgnoreCase("BUSY") &&
            // updateCallDetRequest.getHangupcode().equals("17")) {
            // callStatus = "BUSY";
            // } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("NO
            // ANSWER") && updateCallDetRequest.getDialstatus().equalsIgnoreCase("BUSY") &&
            // updateCallDetRequest.getHangupcode().equals("17")) {
            // callStatus = "BUSY";
            // } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("NO
            // ANSWER") && updateCallDetRequest.getHangupcode().equals("16") &&
            // updateCallDetRequest.getDialstatus().equalsIgnoreCase("NOANSWER")) {
            // callStatus = "NO ANSWER";
            // } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("FAILED")
            // && updateCallDetRequest.getHangupcode().equals("16") &&
            // updateCallDetRequest.getDialstatus().equalsIgnoreCase("NOANSWER")) {
            // callStatus = "NOT REACHABLE";
            // } else {
            // callStatus = "UNKNOWN";
            // }
            if (updateCallDetRequest.getDisposition().equalsIgnoreCase("VOICE MAIL")) {

                callStatus = "VOICE MAIL";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("ANSWERED")) {

                callStatus = "ANSWERED";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("BUSY")) {

                callStatus = "BUSY";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("NO ANSWER")) {

                callStatus = "NO ANSWER";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("FAILED")) {

                callStatus = "FAILED";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("ABANDONED")) {

                callStatus = "ABANDONED";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("RESCHEDULE")) {
                // Call back scheduler
                callStatus = "RESCHEDULE";
            } else {
                callStatus = "NO ANSWER";
            }
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.UPADTE_SURVEY_CALL_DET);
            //18-07
            String actionid = updateCallDetRequest.getActionid();
            String uniqueid = updateCallDetRequest.getUniqueid();
            Integer isAgentActionid = isActionUniqueIdAvail(actionid, uniqueid);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPADTE_SURVEY_CALL_DET_CT);
            queryObj.setParameter("callerResponse", CommonUtil.nullRemove(updateCallDetRequest.getCallerResponse()));
            queryObj.setParameter("callStatus", callStatus);
            queryObj.setParameter("callDuration", updateCallDetRequest.getCallduration());
            queryObj.setParameter("retryCount", retryCount);
            queryObj.setParameter("call_start_time", updateCallDetRequest.getCallStartTime());
            queryObj.setParameter("call_end_time", updateCallDetRequest.getCallEndTime());
            queryObj.setParameter("actionId", updateCallDetRequest.getActionid());
            queryObj.setParameter("SMS_Triggered", "NO");
            queryObj.setParameter("tenantId", tenantId);


//            queryObj.setLockMode(LockModeType.PESSIMISTIC_WRITE);
            //            queryObj.setParameter("agent_userid", CommonUtil.nullRemove(updateCallDetRequest.getPbxExt()));
            insertVal = queryObj.executeUpdate();

            if (isAgentActionid > 0) {
                logger.info("ActionId is available : " + actionid);
                /*
                 * queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.
                 * INSERT_CALL_RETRY_DET); queryObj.setParameter("contactId",
                 * updateCallDetRequest.getActionid()); queryObj.setParameter("callStatus",
                 * updateCallDetRequest.getDisposition()); queryObj.setParameter("retryCount",
                 * retryCount); queryObj.executeUpdate();
                 */
                //
            } else {
                String campaignId = getcampaigndetail(actionid);
                String campaignName = getcampaigndetailName(actionid);
                logger.info("Campaign Name : " + campaignName);
                Query queryObjs = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CALL_DET_IN_CDR);
                queryObjs.setParameter("action_id", updateCallDetRequest.getActionid());
                queryObjs.setParameter("callStatus", callStatus);
//                queryObj.setParameter("call_duration", updateCallDetRequest.getCallduration());
                queryObjs.setParameter("retryCount", retryCount);
                queryObjs.setParameter("ani", CommonUtil.nullRemove(updateCallDetRequest.getPhone()));
                queryObjs.setParameter("call_start_time", updateCallDetRequest.getCallStartTime());
                queryObjs.setParameter("call_end_time", updateCallDetRequest.getCallEndTime());
                queryObjs.setParameter("uniqueid", uniqueid);
                queryObjs.setParameter("campaign_id", campaignId);
                queryObjs.setParameter("campaign_name", campaignName);
                queryObjs.setParameter("tenantId", tenantId);


//                queryObjs.setLockMode(LockModeType.PESSIMISTIC_WRITE);

                insertVal = queryObjs.executeUpdate();
            }
            if (insertVal > 0) {
                List<Object[]> resultList = null;
                // List<UpdateCallDetRequest> callDetRequest = new ArrayList();
                String campaign_id = null;
                String customer_mobile_number = null;
                String contact_id = null;
                try {
                    Query queryObjDet = firstEntityManager
                            .createNativeQuery(CampaignQueryConstant.GET_CAMPAIGNID_FOR_RETRY_DET);
                    queryObjDet.setParameter("actionId", updateCallDetRequest.getActionid());
                    queryObjDet.setParameter("tenantId", tenantId);

                    resultList = queryObjDet.getResultList();
                    if (resultList != null && !resultList.isEmpty()) {
                        for (Object[] obj : resultList) {
                            campaign_id = String.valueOf(obj[0]);
                            customer_mobile_number = String.valueOf(obj[1]);
                            contact_id = String.valueOf(obj[2]);
                        }
                    }
                } catch (Exception e) {
                    StringWriter str = new StringWriter();
                    e.printStackTrace(new PrintWriter(str));
                    logger.error("Error occured in CampaignDaoImpl::updateCallDetail" + str.toString());
                }

                Query queryObjRetry = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CALL_RETRY_DET);
                queryObjRetry.setParameter("campaign_id", campaign_id);
                queryObjRetry.setParameter("contactId", contact_id);
                queryObjRetry.setParameter("callStatus", callStatus);
                queryObjRetry.setParameter("callDuration", updateCallDetRequest.getCallduration());
                queryObjRetry.setParameter("retryCount", retryCount);
                queryObjRetry.setParameter("contact_number", customer_mobile_number);
                queryObjRetry.setParameter("actionId", actionid);
                queryObjRetry.setParameter("uniqueId", uniqueid);
                queryObjRetry.setParameter("tenantId", tenantId);

//                queryObjRetry.setLockMode(LockModeType.PESSIMISTIC_WRITE);

                insertVal = queryObjRetry.executeUpdate();
                if (insertVal > 0) {
                    return true;
                }
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::updateCallDetail" + str.toString());
            return false;
        }

        return false;
    }

    public boolean updateAgentSummariesByIds(String ids, String newCallStatus) {
        String tenantId = TenantContext.getTenantId();

        try {
            if (ids == null || ids.isEmpty()) {
                logger.warn("No IDs provided for updating AgentSummaries.");
                return false;
            }


            Query queryObj = firstEntityManager.createNativeQuery(
                    "UPDATE ivx.[agent_interaction] " +
                            "SET [callStatus] = :newCallStatus " +
                            "WHERE [id] = :ids AND TenantId = :tenantId"
            );
            queryObj.setParameter("newCallStatus", newCallStatus);
            queryObj.setParameter("ids", ids);
            queryObj.setParameter("tenantId", tenantId);

            int updatedCount = queryObj.executeUpdate();

            if (updatedCount > 0) {
                logger.info("Successfully updated callStatus for AgentSummaries with IDs: " + ids);
                return true;
            } else {
                logger.warn("No records updated for AgentSummaries with IDs: " + ids);
                return false;
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::updateAgentSummariesByIds - " + str.toString());
            return false;
        }
    }

    private String getAgentSummaryId(String actionId) {
        String tenantId = TenantContext.getTenantId();

        try {
            logger.info("ActionId for Agent Summary: " + actionId);

            Query queryObj = firstEntityManager.createNativeQuery(
                    "SELECT TOP 1 id, callStatus " +
                            "FROM ivx.agent_interaction " +
                            "WHERE actionId = :actionId  AND TenantId = :tenantId " +
                            "ORDER BY rec_add_time DESC"
            );
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("tenantId", tenantId);

            Object result = queryObj.getSingleResult();
            if (result != null && result instanceof Object[]) {
                Object[] resultArray = (Object[]) result;
                String id = resultArray[0] != null ? resultArray[0].toString() : null;
                String callStatus = resultArray[1] != null ? resultArray[1].toString() : null;

                if (callStatus != null && (callStatus.equalsIgnoreCase("Missed Call") || callStatus.equalsIgnoreCase("Disconnected"))) {
                    return null;
                } else {
                    return id;
                }
            }
        } catch (NoResultException e) {
            logger.warn("No result found for actionId: " + actionId);
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getAgentSummaryId", e);
        }
        return null;
    }

    @Override
    @Transactional
    public boolean createContact(ContactDetDto contactDetDto) throws Exception {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CONTACT_DET_CT);
            queryObj.setParameter("campaignId", contactDetDto.getCampaignId());
            queryObj.setParameter("campaignName", contactDetDto.getCampaignName());
            queryObj.setParameter("subskill_set", contactDetDto.getSubskill_set());
            // queryObj.setParameter("customer_mobile_number", number);
            queryObj.setParameter("last_four_digits", contactDetDto.getLastFourDigits());
            queryObj.setParameter("customer_mobile_number", contactDetDto.getCustomerMobileNumber());
            queryObj.setParameter("total_due", contactDetDto.getTotalDue());
            queryObj.setParameter("minimum_payment", contactDetDto.getMinPayment());
            queryObj.setParameter("due_date", contactDetDto.getDueDate());
            queryObj.setParameter("language", "EN");
            // queryObj.setParameter("contact_id", contactDetDto.getContactId());
            // queryObj.setParameter("language", contactDetDto.getLanguage());
            queryObj.setParameter("callStatus", contactDetDto.getCallStatus());
            queryObj.setParameter("historyId", contactDetDto.getHistoryId());
            queryObj.setParameter("tenantId", tenantId);

            // queryObj.setParameter("due_date",
            // getCampaignEndDate(contactDetDto.getCampaignName()));
            logger.info(
                    "campaign due date in insert contact det : " + getCampaignEndDate(contactDetDto.getCampaignName()));
            String seq = getActionSequence();
            logger.info("Action Sequence Value :" + seq);
            queryObj.setParameter("actionId", seq);

            queryObj.executeUpdate();

            isUpdated = true;

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::createContact" + str.toString());
            logger.error("Error occured in CampaignDaoImpl::createContact" + e);
            logger.error("campaignId" + contactDetDto.getCampaignId());
            logger.error("campaignName" + contactDetDto.getCampaignName());
            logger.error("last_four_digits" + contactDetDto.getLastFourDigits());
            logger.error("customer_mobile_number" + contactDetDto.getCustomerMobileNumber());
            logger.error("total_due" + contactDetDto.getTotalDue());
            logger.error("minimum_payment" + contactDetDto.getMinPayment());
            logger.error("due_date" + contactDetDto.getDueDate());
            logger.error("language" + "en-US");
            logger.error("callStatus" + "New");
            logger.error("historyId" + contactDetDto.getHistoryId());
            isUpdated = false;
            throw e;
        }
        return isUpdated;
    }

    // public static final String CHECK_CONTACT_NUMBER = "select count(*) from
    // ivx.contact_det where customer_mobile_number
    // =:customer_mobile_number and campaign_id =:campaign_id";
    private int checkMobileIsPresentOrNot(String number, String campaignId) {
        int result = 0;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.CHECK_CONTACT_NUMBER);
            queryObj.setParameter("customer_mobile_number", number);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            result = (int) queryObj.getSingleResult(); // Count the number of results returned by the query
            logger.info("Result : " + result);
        } catch (PersistenceException e) {
            e.printStackTrace();
        }
        return result;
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

    @Transactional
    @SuppressWarnings("unchecked")
    @Override
    public Map<String, List<ContactDetDto>> getContactDet() {
        List<Object[]> resultList;
        Map<String, List<ContactDetDto>> campaignDetMap = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CONTACT_DET);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                campaignDetMap = new LinkedHashMap<>();
                for (Object[] obj : resultList) {
                    if (!preVal.equalsIgnoreCase(String.valueOf(obj[0]))) {
                        preVal = String.valueOf(obj[0]);
                        campaignDetMap.put(preVal, new ArrayList<ContactDetDto>());
                    }
                    ContactDetDto contactDetDto = new ContactDetDto();
                    contactDetDto.setCampaignId(preVal);
                    contactDetDto.setCampaignName(String.valueOf(obj[1]));
                    /*
                     * contactDetDto.setDoctorName(String.valueOf(obj[2]));
                     * contactDetDto.setPatientName(String.valueOf(obj[3]));
                     * contactDetDto.setContactNo(String.valueOf(obj[4]));
                     * contactDetDto.setAppointmentDate(String.valueOf(obj[5]));
                     */
                    contactDetDto.setLastFourDigits(String.valueOf(obj[2]));
                    contactDetDto.setCustomerMobileNumber(String.valueOf(obj[3]));
                    contactDetDto.setTotalDue(String.valueOf(obj[4]));
                    contactDetDto.setMinPayment(String.valueOf(obj[5]));
                    contactDetDto.setDueDate(String.valueOf(obj[6]));
                    contactDetDto.setLanguage(String.valueOf(obj[7]));
                    contactDetDto.setContactId(String.valueOf(obj[8]));
                    contactDetDto.setCallRetryCount(String.valueOf(obj[9]));
                    contactDetDto.setUpdatedDate(String.valueOf(obj[10]));
                    contactDetDto.setCallStatus(String.valueOf(obj[11]));
                    campaignDetMap.get(preVal).add(contactDetDto);
                }
            }
        } catch (Exception e) {

            campaignDetMap = null;
            logger.error("Error occured in CampaignDaoImpl::getContactDet" + e);
            return campaignDetMap;
        }
        return campaignDetMap;
    }

    @Override
    @Transactional
    public boolean validateCampaignName(CampaignDetRequest campaignDetRequest) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.VALIDATE_CAMPAIGN_NAME);
            queryObj.setParameter("name", campaignDetRequest.getCampaignName());
            queryObj.setParameter("tenantId", tenantId);

            int result = (int) queryObj.getSingleResult();
            if (result > 0)
                return false;
            else
                return true;
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::validateCampaignName" + e);
            return true;
        }
    }

    @SuppressWarnings("unchecked")
//    @Override
//    @Transactional
//    public List<Object[]> getSummaryReportDet(ReportRequest reportRequest) {
//        List<Object[]> resultList = null;
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SUMMARY_REPORT_DET);
//            queryObj.setParameter("startDate", reportRequest.getStartDate());
//            queryObj.setParameter("endDate", reportRequest.getEndDate());
//            queryObj.setParameter("name", reportRequest.getCampaignId());
//            resultList = queryObj.getResultList();
//        } catch (Exception e) {
//            logger.error("Error occured in CampaignDaoImpl::getSummaryReportDet" + e);
//            return resultList;
//        }
//        return resultList;
//    }

    @Override
    @Transactional
    public List<Object[]> getSummaryReportDet(ReportRequest reportRequest) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SUMMARY_REPORT_DET_SP);
//                    "EXEC sp_GetCampaignCallSummary :startDate, :endDate, :campaignId");

            // Set dynamic parameters from reportRequest
            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("endDate", reportRequest.getEndDate());
            queryObj.setParameter("campaignId", reportRequest.getCampaignId());
            if (reportRequest.getOffset() != null && reportRequest.getLimit() != null) {
                queryObj.setParameter("offset", reportRequest.getOffset());
                queryObj.setParameter("limit", reportRequest.getLimit());
            } else {
                queryObj.setParameter("offset", 0);
                queryObj.setParameter("limit", 0);
            }

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getSummaryReportDet", e);
        }
        return resultList;
    }

    @Transactional
    public List<Object[]> getContactDetailsIVR(ReportRequest reportRequest) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            // Call the stored procedure dynamically
            Query queryObj = firstEntityManager.createNativeQuery(
                    CampaignQueryConstant.GET_CONTACT_DET_REPORT_IVR_SP
            );
            queryObj.setParameter("tenantId", tenantId);


            // Dynamically set parameters only if they are not null or empty
            if (reportRequest.getStartDate() != null && !reportRequest.getStartDate().isEmpty()) {
                queryObj.setParameter("startDate", reportRequest.getStartDate());
            } else {
                queryObj.setParameter("startDate", null);
            }

            if (reportRequest.getEndDate() != null && !reportRequest.getEndDate().isEmpty()) {
                queryObj.setParameter("endDate", reportRequest.getEndDate());
            } else {
                queryObj.setParameter("endDate", null);
            }

            if (reportRequest.getCampaignId() != null && !reportRequest.getCampaignId().isEmpty()) {
                queryObj.setParameter("campaignId", reportRequest.getCampaignId());
            } else {
                queryObj.setParameter("campaignId", null);
            }

            if (reportRequest.getContactNo() != null && !reportRequest.getContactNo().isEmpty()) {
                queryObj.setParameter("contactNo", reportRequest.getContactNo());
            } else {
                queryObj.setParameter("contactNo", null);
            }

            if (reportRequest.getCallerChoice() != null && !reportRequest.getCallerChoice().isEmpty()) {
                queryObj.setParameter("callerResponse", reportRequest.getCallerChoice());
            } else {
                queryObj.setParameter("callerResponse", null);
            }

            if (reportRequest.getOffset() != null && reportRequest.getLimit() != null) {
                queryObj.setParameter("offset", reportRequest.getOffset());
                queryObj.setParameter("limit", reportRequest.getLimit());
            } else {
                queryObj.setParameter("offset", 0);
                queryObj.setParameter("limit", 0);
            }

            // Execute query and fetch results as list
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getContactDetailsIVR", e);
        }
        return resultList;
    }


    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public List<Object[]> getContactDetailReport(ReportRequest reportRequest) {
        List<Object[]> resultList = null;
        StringBuilder query = null;
        try {
            if (isIVRCampaign(reportRequest.getCampaignId()).equalsIgnoreCase("IVR based CBM")) {
                resultList = getContactDetailsIVR(reportRequest);
            } else {
                resultList = getContactDetailsReport(reportRequest);
            }

        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getContactDetailReport" + e);
            return resultList;
        }
        return resultList;
    }
//            if (isIVRCampaign(reportRequest.getCampaignId()).equalsIgnoreCase("IVR based CBM")) {
////                query = new StringBuilder(CampaignQueryConstant.GET_CONTACT_DET_REPORT_IVR);
////                if (reportRequest.getStartDate() != null && !reportRequest.getStartDate().isEmpty()
////                        && reportRequest.getEndDate() != null && !reportRequest.getEndDate().isEmpty()) {
////                    query.append(" cast(rec_upt_date as date) between :startDate and :endDate and ");
////                }
////                if (reportRequest.getCampaignId() != null && !reportRequest.getCampaignId().isEmpty()) {
////                    query.append(" campaign_id=:name and ");
////                }
////                if (reportRequest.getContactNo() != null && !reportRequest.getContactNo().isEmpty()) {
////                    query.append(" customer_mobile_number=:customer_mobile_number and ");
////                }
////                // if (reportRequest.getDoctorName() != null &&
////                // !reportRequest.getDoctorName().isEmpty()) {
////                // query.append(" doctor_name=:doctorName and ");
////                // }
////                if (reportRequest.getCallerChoice() != null && !reportRequest.getCallerChoice().isEmpty()) {
////                    query.append(" caller_response=:callerResponse and ");
////                }
////                query.append(" call_status is not null ");
////                query.append(" order by rec_add_dt asc ");
////                Query queryObj = firstEntityManager.createNativeQuery(query.toString());
////                if (reportRequest.getStartDate() != null && !reportRequest.getStartDate().isEmpty()
////                        && reportRequest.getEndDate() != null && !reportRequest.getEndDate().isEmpty()) {
////                    queryObj.setParameter("startDate", reportRequest.getStartDate());
////                    queryObj.setParameter("endDate", reportRequest.getEndDate());
////                }
////                if (reportRequest.getCampaignId() != null && !reportRequest.getCampaignId().isEmpty()) {
////                    queryObj.setParameter("name", reportRequest.getCampaignId());
////                }
////                if (reportRequest.getContactNo() != null && !reportRequest.getContactNo().isEmpty()) {
////                    queryObj.setParameter("customer_mobile_number", reportRequest.getContactNo());
////                }
////                /*
////                 * if (reportRequest.getDoctorName() != null &&
////                 * !reportRequest.getDoctorName().isEmpty()) {
////                 * queryObj.setParameter("doctorName", reportRequest.getDoctorName()); }
////                 */
////                if (reportRequest.getCallerChoice() != null && !reportRequest.getCallerChoice().isEmpty()) {
////                    queryObj.setParameter("callerResponse", reportRequest.getCallerChoice());
////                }
//                resultList = getContactDetailsIVR(reportRequest);
//            } else {
//                query = new StringBuilder(CampaignQueryConstant.GET_CONTACT_DET_REPORT);
//                if (reportRequest.getStartDate() != null && !reportRequest.getStartDate().isEmpty()
//                        && reportRequest.getEndDate() != null && !reportRequest.getEndDate().isEmpty()) {
//                    query.append(" cast(rec_upt_date as date) between :startDate and :endDate and ");
//                }
//                if (reportRequest.getCampaignId() != null && !reportRequest.getCampaignId().isEmpty()) {
//                    query.append(" c.campaign_id=:name and ");
//                }
//                if (reportRequest.getContactNo() != null && !reportRequest.getContactNo().isEmpty()) {
//                    query.append(" c.customer_mobile_number=:customer_mobile_number and ");
//                }
//                // if (reportRequest.getDoctorName() != null &&
//                // !reportRequest.getDoctorName().isEmpty()) {
//                // query.append(" doctor_name=:doctorName and ");
//                // }
//                if (reportRequest.getCallerChoice() != null && !reportRequest.getCallerChoice().isEmpty()) {
//                    query.append(" c.caller_response=:callerResponse and ");
//                }
//                query.append(" c.call_status is not null ");
//                query.append(" order by rec_add_dt asc ");
//                Query queryObj = firstEntityManager.createNativeQuery(query.toString());
//                if (reportRequest.getStartDate() != null && !reportRequest.getStartDate().isEmpty()
//                        && reportRequest.getEndDate() != null && !reportRequest.getEndDate().isEmpty()) {
//                    queryObj.setParameter("startDate", reportRequest.getStartDate());
//                    queryObj.setParameter("endDate", reportRequest.getEndDate());
//                }
//                if (reportRequest.getCampaignId() != null && !reportRequest.getCampaignId().isEmpty()) {
//                    queryObj.setParameter("name", reportRequest.getCampaignId());
//                }
//                if (reportRequest.getContactNo() != null && !reportRequest.getContactNo().isEmpty()) {
//                    queryObj.setParameter("customer_mobile_number", reportRequest.getContactNo());
//                }
//                /*
//                 * if (reportRequest.getDoctorName() != null &&
//                 * !reportRequest.getDoctorName().isEmpty()) {
//                 * queryObj.setParameter("doctorName", reportRequest.getDoctorName()); }
//                 */
//                if (reportRequest.getCallerChoice() != null && !reportRequest.getCallerChoice().isEmpty()) {
//                    queryObj.setParameter("callerResponse", reportRequest.getCallerChoice());
//                }
//
//                resultList = queryObj.getResultList();
//
//            }
//        } catch (Exception e) {
//
//            logger.error("Error occured in CampaignDaoImpl::getContactDetailReport" + e);
//            return resultList;
//        }
//        return resultList;
//    }


    @Transactional
    public List<Object[]> getContactDetailsReport(ReportRequest reportRequest) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    CampaignQueryConstant.GET_CONTACT_DET_REPORT_AGENT_BASED_SP
            );

            // Set parameters dynamically, treating empty strings as NULL
            queryObj.setParameter("startDate", (reportRequest.getStartDate() != null && !reportRequest.getStartDate().isEmpty()) ? reportRequest.getStartDate() : null);
            queryObj.setParameter("endDate", (reportRequest.getEndDate() != null && !reportRequest.getEndDate().isEmpty()) ? reportRequest.getEndDate() : null);
            queryObj.setParameter("campaignId", (reportRequest.getCampaignId() != null && !reportRequest.getCampaignId().isEmpty()) ? reportRequest.getCampaignId() : null);
            queryObj.setParameter("contactNo", (reportRequest.getContactNo() != null && !reportRequest.getContactNo().isEmpty()) ? reportRequest.getContactNo() : null);
            queryObj.setParameter("callerResponse", (reportRequest.getCallerChoice() != null && !reportRequest.getCallerChoice().isEmpty()) ? reportRequest.getCallerChoice() : null);
            queryObj.setParameter("tenantId", tenantId);

            if (reportRequest.getOffset() != null && reportRequest.getLimit() != null) {
                queryObj.setParameter("offset", reportRequest.getOffset());
                queryObj.setParameter("limit", reportRequest.getLimit());
            } else {
                queryObj.setParameter("offset", 0);
                queryObj.setParameter("limit", 0);
            }
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getContactDetailsReport", e);
        }
        return resultList;
    }


    // @SuppressWarnings("unchecked")
    // @Override
    // public Map<String, List<Map<Object, Object>>> getCallRetryDetail(List<String>
    // contactIdList) {
    // List<Object[]> resultList;
    // Map<String, List<Map<Object, Object>>> callRetryDetMap = null;
    // try {
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CALL_RETRY_DET);
    // queryObj.setParameter("contactIdList", contactIdList);
    // resultList = queryObj.getResultList();
    // if (resultList != null && !resultList.isEmpty()) {
    // String preVal = "";
    // callRetryDetMap = new LinkedHashMap<>();
    // for (Object[] obj : resultList) {
    // if (!preVal.equalsIgnoreCase(String.valueOf(obj[0]))) {
    // preVal = String.valueOf(obj[0]);
    // callRetryDetMap.put(preVal, new ArrayList<Map<Object, Object>>());
    // }
    // Map<Object, Object> retryDetailsMap = new LinkedHashMap<>();
    // retryDetailsMap.put("callStatus", obj[1]);
    // retryDetailsMap.put("date", obj[2]);
    // callRetryDetMap.get(preVal).add(retryDetailsMap);
    // }
    // }
    // } catch (Exception e) {
    // logger.error("Error occured in CampaignDaoImpl::getCallRetryDetail" + e);
    // return callRetryDetMap;
    // }
    // return callRetryDetMap;
    // }


    @SuppressWarnings("unchecked")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Map<String, List<Map<Object, Object>>> getCallRetryDetailold(List<String> contactIdList) {
        logger.info("In getCallRetryDetail");
        Map<String, List<Map<Object, Object>>> callRetryDetMap = new LinkedHashMap<>();
        String tenantId = TenantContext.getTenantId();


        try {
            int batchSize = 100; // Code change done by Naresh
            List<List<String>> batches = partitionList(contactIdList, batchSize);

            for (List<String> batch : batches) {
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CALL_RETRY_DET_SP);
                queryObj.setParameter("tenantId", tenantId);

                queryObj.setParameter("contactIdList", batch);
                List<Object[]> resultList = queryObj.getResultList();
                if (resultList != null && !resultList.isEmpty()) {
                    String preVal = "";
                    for (Object[] obj : resultList) {
                        if (!preVal.equalsIgnoreCase(String.valueOf(obj[0]))) {
                            preVal = String.valueOf(obj[0]);
                            callRetryDetMap.put(preVal, new ArrayList<>());
                        }
                        Map<Object, Object> retryDetailsMap = new LinkedHashMap<>();
                        retryDetailsMap.put("callStatus", obj[1]);
                        retryDetailsMap.put("date", obj[2]);
                        callRetryDetMap.get(preVal).add(retryDetailsMap);
                    }
                }
            }
            logger.info("Successfully completed the getCallRetryDetail process.");
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getCallRetryDetail", e);
            return callRetryDetMap;
        } finally {

            firstEntityManager.close();
        }
        return callRetryDetMap;
    }

    @Override
    @Transactional
    public Map<String, List<Map<Object, Object>>> getCallRetryDetail(List<String> contactIdList) {
        logger.info("In getCallRetryDetail");
        Map<String, List<Map<Object, Object>>> callRetryDetMap = new LinkedHashMap<>();
        String tenantId = TenantContext.getTenantId();

        try {
            int batchSize = 100; // Code change done by Naresh
            List<List<String>> batches = partitionList(contactIdList, batchSize);

            for (List<String> batch : batches) {
                // Convert List to a single comma-separated String
                String contactIdListStr = batch.stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining(","));

                // Call stored procedure correctly
                Query queryObj = firstEntityManager.createNativeQuery("EXEC T_sp_GetCallRetryDetails ?,?");
                // Correct binding method
                queryObj.setParameter(1, tenantId);
                queryObj.setParameter(2, contactIdListStr);

                List<Object[]> resultList = queryObj.getResultList();
                if (resultList != null && !resultList.isEmpty()) {
                    String preVal = "";
                    for (Object[] obj : resultList) {
                        if (!preVal.equalsIgnoreCase(String.valueOf(obj[0]))) {
                            preVal = String.valueOf(obj[0]);
                            callRetryDetMap.put(preVal, new ArrayList<>());
                        }
                        Map<Object, Object> retryDetailsMap = new LinkedHashMap<>();
                        retryDetailsMap.put("callStatus", obj[1]);
                        retryDetailsMap.put("date", obj[2]);
                        callRetryDetMap.get(preVal).add(retryDetailsMap);
                    }
                }
            }
            logger.info("Successfully completed the getCallRetryDetail process.");
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getCallRetryDetail", e);
            return callRetryDetMap;
        }
        return callRetryDetMap;
    }


    private <T> List<List<T>> partitionList(List<T> list, int batchSize) {
        List<List<T>> batches = new ArrayList<>();
        for (int i = 0; i < list.size(); i += batchSize) {
            int end = Math.min(i + batchSize, list.size());
            batches.add(new ArrayList<>(list.subList(i, end)));
        }
        return batches;
    }


    @SuppressWarnings("unchecked")
    @Override
    public Map<String, List<Map<Object, Object>>> getCallRetryDetailAll(List<String> contactIdList) {
        logger.info("In Get Call Retry Detail");
        Map<String, List<Map<Object, Object>>> callRetryDetMap = new LinkedHashMap<>();
        Map<Object, Object> retryDetailsMap;
        String tenantId = TenantContext.getTenantId();

        try {
            int batchSize = 100; // Code change done by Naresh
            List<List<String>> batches = partitionList(contactIdList, batchSize);

            for (List<String> batch : batches) {
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CALL_RETRY_DET_SP);

                queryObj.setParameter("tenantId", tenantId);
                queryObj.setParameter("contactIdList", batch);
                List<Object[]> resultList = queryObj.getResultList();
                if (resultList != null && !resultList.isEmpty()) {
                    String preVal = "";
                    for (Object[] obj : resultList) {
                        if (!preVal.equalsIgnoreCase(String.valueOf(obj[0]))) {
                            preVal = String.valueOf(obj[0]);
                            callRetryDetMap.put(preVal, new ArrayList<>());
                        }
                        retryDetailsMap = new LinkedHashMap<>();
                        retryDetailsMap.put("callStatus", obj[1]);
                        retryDetailsMap.put("date", obj[2]);
                        callRetryDetMap.get(preVal).add(retryDetailsMap);
                    }
                }
            }
            logger.info("Successfully completed the getCallRetryDetail process.");
        } catch (Exception e) {
            callRetryDetMap = null;
            retryDetailsMap = null;
            logger.error("Error occurred in CampaignDaoImpl::getCallRetryDetail", e);
            return callRetryDetMap;
        }
        return callRetryDetMap;
    }


    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public List<Object[]> getUploadHistory(ReportRequest reportRequest) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_UPLOAD_HISTORY_DETIALS);
            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            queryObj.setParameter("tenantId", tenantId);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCallRetryDetail" + e);
            return resultList;
        }
        return resultList;
    }

    @Override
    @Transactional
    public boolean deleteContactByHistory(UpdateCallDetRequest updateCallDetRequest) throws Exception {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.DELETE_CONTACT_BY_HISTORY);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("historyId", updateCallDetRequest.getHistoryId());
            queryObj.executeUpdate();
            queryObj = firstEntityManager.createNativeQuery(
                    "Update ivx.upload_history_det set status=0 where upload_history_id=:historyId");
            queryObj.setParameter("historyId", updateCallDetRequest.getHistoryId());
            queryObj.executeUpdate();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::deleteContactByHistory" + e);
            return false;
        }
        return true;
    }

    @Override
    @Transactional
    public Integer getTotalContactNo(String HistoryId) {
        int count;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "select count(*) from ivx.contact_det_new_1 where upload_history_id=:historyId AND TenantId = :tenantId ");
            queryObj.setParameter("historyId", HistoryId);
            queryObj.setParameter("tenantId", tenantId);

            count = (int) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getTotalContactNo" + e);
            return 0;
        }
        return count;
    }

    @Override
    @SuppressWarnings("unchecked")
    @Transactional
    public List<CustomerDataDto> getCustomerData() {
        List<Object[]> resultList;
        List<CustomerDataDto> customerList = new ArrayList();
        ;
        Map<String, List<DynamicContactDetDto>> campaignDetMap = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CUSTOMER_DATA);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {

                for (Object[] obj : resultList) {

                    CustomerDataDto customerDataDto = new CustomerDataDto();
                    customerDataDto.setCutomerDataId(String.valueOf(obj[0]));
                    customerDataDto.setLastFourDigits(String.valueOf(obj[0]));
                    customerDataDto.setMobileNumber(String.valueOf(obj[0]));
                    customerDataDto.setTotalDue(String.valueOf(obj[0]));
                    customerDataDto.setMinimumPayment(String.valueOf(obj[0]));
                    customerDataDto.setDueDate(String.valueOf(obj[0]));
                    customerDataDto.setStatus(String.valueOf(obj[0]));
                    customerList.add(customerDataDto);
                }
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCustomerData" + e);
            return customerList;
        }
        return customerList;
    }

    // private Integer getCallRetryCount(String contactId) {
    // Integer retryCount;
    // try {
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CALL_RETRY_COUNT);
    // queryObj.setParameter("contact_id", contactId);
    // retryCount = (Integer) queryObj.getSingleResult();
    // } catch (Exception e) {
    // logger.error("Error occured in CampaignDaoImpl::getCallRetryCount" + e);
    // return 1;
    // }
    // return retryCount;
    // }
    @Transactional
    public Integer getCallRetryCount(String actionId) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SURVEY_CALL_RETRY_COUNT_CT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("actionId", actionId);
            Integer retryCount = (Integer) queryObj.getSingleResult();
            return retryCount != null ? retryCount : 0;
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getCallRetryCount", e);
            return 0; // Or consider rethrowing a custom exception
        }
    }


    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public RetryCountDto getRetryReport(ReportRequest reportRequest) {
        List<Object[]> resultList;
        List<CallRetryReport> retryReportList = new ArrayList();
        RetryCountDto retryCountDto = new RetryCountDto();
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CONTACT_DET_BY_DATE_RANGE_SP);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            if (reportRequest.getCampaignId() == null || reportRequest.getCampaignId().isEmpty() || reportRequest.getCampaignId().equalsIgnoreCase("null")) {
                queryObj.setParameter("campaign_id", null);
            } else {
                queryObj.setParameter("campaign_id", reportRequest.getCampaignId());
            }
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    CallRetryReport callRetryReport = new CallRetryReport();

                    //select campaign_id,campaign_name,customer_mobile_number,language,contact_id,call_retry_count,rec_upt_date,call_status
                    callRetryReport.setCampaignId(String.valueOf(obj[0]));
                    callRetryReport.setCampaignName(String.valueOf(obj[1]));
                    callRetryReport.setLastFourDigits(String.valueOf(obj[2]));
                    callRetryReport.setCustomerMobileNumber(String.valueOf(obj[2]));
                    callRetryReport.setTotalDue(String.valueOf(obj[4]));
                    callRetryReport.setMinPayment(String.valueOf(obj[5]));
                    callRetryReport.setDueDate(String.valueOf(obj[6]));
                    callRetryReport.setLanguage(String.valueOf(obj[3]));
                    callRetryReport.setContactId(String.valueOf(obj[4]));
                    callRetryReport.setCallRetryCount(String.valueOf(obj[5]));
                    callRetryReport.setUpdatedDate(String.valueOf(obj[6]));
                    callRetryReport.setCallStatus(String.valueOf(obj[7]));
                    String callStatus = String.valueOf(obj[7]);
                    // callRetryReport.setRetryList(getCallRetryDetails(reportRequest.getContactId()));
                    int dnc = 0;
                    dnc = getCampaignBasedDNClist(getDNCIDusingCampaignID(String.valueOf(obj[0]))).size();
                    // callRetryReport.setRetryList(getCallRetryDetails(reportRequest.getContactId()));
                    retryCountDto.setDnc(dnc);
                    allocateRetryCount(retryCountDto, Integer.parseInt(callRetryReport.getCallRetryCount()), callStatus);
                    retryReportList.add(callRetryReport);
                }
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getRetryReport" + e);
            return retryCountDto;
        }
        return retryCountDto;
    }


    @Override
    @Transactional
    public RetryCountDto getRetryReport(ReportRequest reportRequest, String userGroup) {
        List<Object[]> resultList;
        List<CallRetryReport> retryReportList = new ArrayList();
        String tenantId = TenantContext.getTenantId();

        RetryCountDto retryCountDto = new RetryCountDto();
        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CONTACT_DET_BY_DATE_RANGE_BY_USER_GROUP);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            queryObj.setParameter("userGroup", userGroup);
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    CallRetryReport callRetryReport = new CallRetryReport();
                    callRetryReport.setCampaignId(String.valueOf(obj[0]));
                    callRetryReport.setCampaignName(String.valueOf(obj[1]));
                    callRetryReport.setLastFourDigits(String.valueOf(obj[2]));
                    callRetryReport.setCustomerMobileNumber(String.valueOf(obj[3]));
                    callRetryReport.setTotalDue(String.valueOf(obj[4]));
                    callRetryReport.setMinPayment(String.valueOf(obj[5]));
                    callRetryReport.setDueDate(String.valueOf(obj[6]));
                    callRetryReport.setLanguage(String.valueOf(obj[7]));
                    callRetryReport.setContactId(String.valueOf(obj[8]));
                    callRetryReport.setCallRetryCount(String.valueOf(obj[9]));
                    callRetryReport.setUpdatedDate(String.valueOf(obj[10]));
                    callRetryReport.setCallStatus(String.valueOf(obj[11]));
                    // callRetryReport.setRetryList(getCallRetryDetails(reportRequest.getContactId()));
                    String callStatus = String.valueOf(obj[7]);
                    int dnc = 0;
                    dnc = getCampaignBasedDNClist(getDNCIDusingCampaignID(String.valueOf(obj[0]))).size();
                    // callRetryReport.setRetryList(getCallRetryDetails(reportRequest.getContactId()));
                    retryCountDto.setDnc(dnc);
                    allocateRetryCount(retryCountDto, Integer.parseInt(callRetryReport.getCallRetryCount()), callStatus);
                    retryReportList.add(callRetryReport);

                }
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getRetryReport" + e);
            return retryCountDto;
        }
        return retryCountDto;
    }


    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public List<RetryDetailsDet> getCallRetryDetails(String contact_id) {
        List<Object[]> resultList;
        List<RetryDetailsDet> retryList = new ArrayList();
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CALL_RETRY_DETAILS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("contact_id", contact_id);
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {

                for (Object[] obj : resultList) {

                    RetryDetailsDet retryDetailsDet = new RetryDetailsDet();
                    retryDetailsDet.setCallRetryId(String.valueOf(obj[0]));
                    retryDetailsDet.setContactId(String.valueOf(obj[1]));
                    retryDetailsDet.setCallStatus(String.valueOf(obj[2]));
                    retryDetailsDet.setRecAddedDate(String.valueOf(obj[3]));
                    retryDetailsDet.setRetryCount(String.valueOf(obj[4]));
                    retryDetailsDet.setCallDuration(String.valueOf(obj[5]));
                    retryList.add(retryDetailsDet);
                }
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCallRetryDetails" + e);
            return retryList;
        }
        return retryList;
    }


    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public List<Object[]> getLeadWiseSummary(ReportRequest reportRequest) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_LEAD_WISE_SUMMARY_REPORT_DET_SP);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            if (reportRequest.getCampaignId() == null || reportRequest.getCampaignId().isEmpty() || reportRequest.getCampaignId().equalsIgnoreCase("null")) {
                queryObj.setParameter("campaign_id", null);
            } else {
                queryObj.setParameter("campaign_id", reportRequest.getCampaignId());
            }

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getLeadWiseSummary" + e);
            return resultList;
        }
        return resultList;
    }


    @Override
    @Transactional
    public List<Object[]> getLeadWiseSummary(ReportRequest reportRequest, String userGroup) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_LEAD_WISE_SUMMARY_REPORT_DET_BY_USER_GROUP);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            queryObj.setParameter("userGroup", userGroup);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getSummaryReportDet" + e);
            return resultList;
        }
        return resultList;
    }


    @Override
    @SuppressWarnings("unchecked")
    @Transactional
    public List<Object[]> getCallVolumeReport(ReportRequest reportRequest) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CALL_VOLUME_REPORT_DET_SP);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            if (reportRequest.getCampaignId() == null || reportRequest.getCampaignId().isEmpty() || reportRequest.getCampaignId().equalsIgnoreCase("null")) {
                queryObj.setParameter("campaign_id", null);
            } else {
                queryObj.setParameter("campaign_id", reportRequest.getCampaignId());
            }
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getSummaryReportDet" + e);
            return resultList;
        }
        return resultList;
    }


    @Override
    @Transactional
    public List<Object[]> getCallVolumeReport(ReportRequest reportRequest, String userGroup) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CALL_VOLUME_REPORT_DET_BY_USER_GROUP);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            queryObj.setParameter("userGroup", userGroup);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getSummaryReportDet" + e);
            return resultList;
        }
        return resultList;
    }

    private RetryCountDto allocateRetryCount(RetryCountDto retryCountDto, Integer retryCount, String callStatus) {
        Integer temp = 0;
        switch (retryCount) {
            case 0:
                if (callStatus.equalsIgnoreCase("Answered")) {
                    temp = retryCountDto.getRetryZero();
                    retryCountDto.setRetryZero(++temp);
                } else {
                    retryCountDto.setRetryZero(0);
                }
                break;
            case 1:
                temp = retryCountDto.getRetryOne();
                retryCountDto.setRetryOne(++temp);
                break;
            case 2:
                temp = retryCountDto.getRetryTwo();
                retryCountDto.setRetryTwo(++temp);
                break;
            case 3:
                temp = retryCountDto.getRetryThree();
                retryCountDto.setRetryThree(++temp);
                break;
            case 4:
                temp = retryCountDto.getRetryFour();
                retryCountDto.setRetryFour(++temp);
                break;
            case 5:
                temp = retryCountDto.getRetryFive();
                retryCountDto.setRetryFive(++temp);
                break;
            case 6:
                temp = retryCountDto.getRetrySix();
                retryCountDto.setRetrySix(++temp);
                break;
            case 7:
                temp = retryCountDto.getRetrySeven();
                retryCountDto.setRetrySeven(++temp);
                break;
            case 8:
                temp = retryCountDto.getRetryEight();
                retryCountDto.setRetryEight(++temp);
                break;
            default:
                if (!callStatus.equalsIgnoreCase("Answered") && !callStatus.equalsIgnoreCase("dnc")) {
                    temp = retryCountDto.getAbove();
                    retryCountDto.setAbove(++temp);
                }
        }

        return retryCountDto;

    }

    @Override
    public boolean createDummyContact(ContactDetDto contactDetDto) throws Exception {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_DUMMY_CONTACT_DET);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", contactDetDto.getCampaignId());
            queryObj.setParameter("mobile_number", contactDetDto.getCampaignName());
            queryObj.setParameter("unix_time", contactDetDto.getContactNo());
            queryObj.setParameter("due_date", contactDetDto.getAppointmentDate());
            queryObj.setParameter("contact_id", contactDetDto.getCallStatus());
            queryObj.executeUpdate();

        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::createDummyContact" + e);
            logger.error("campaignId" + contactDetDto.getCampaignId());
            logger.error("mobile_number" + contactDetDto.getCampaignName());
            logger.error("unix_time" + contactDetDto.getContactNo());
            logger.error("due_date" + contactDetDto.getAppointmentDate());
            logger.error("contact_id" + contactDetDto.getCallStatus());
            throw e;
        }
        return true;
    }


    @Override
    @Transactional
    public boolean getCampaignStatus(String campaignId) {
        boolean campaignStatus = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTIVE_CAMPAIGN_STATUS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            campaignStatus = (Boolean) queryObj.getSingleResult();

            campaignStatus = true;
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getCampaignStatus", e.getMessage());
            campaignStatus = false;
        }
        return campaignStatus;
    }

    @Override
    @Transactional
    public boolean getCampaignStatus_T(String campaignId, String tenantId) {
        boolean campaignStatus = false;
//         tenantId =  campaignDetRequest.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTIVE_CAMPAIGN_STATUS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            campaignStatus = (Boolean) queryObj.getSingleResult();

            campaignStatus = true;
        } catch (Exception e) {
            logger.error("tenantId " + tenantId);
            logger.error("Error occurred in CampaignDaoImpl::getCampaignStatusT", e.getMessage());
            campaignStatus = false;
        }
        return campaignStatus;
    }

    @SuppressWarnings("unchecked")
//    @Override
//    public boolean getCampaignStatus(CampaignStatus campaignStatus) {
//        List<Object[]> resultList = null;
//        boolean campStatus = false;
//        try {
//
//            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_STATUS);
//            queryObj.setParameter("campaign_id", campaignStatus.getCampaignId());
//            resultList = queryObj.getResultList();
//            if (resultList != null && !resultList.isEmpty()) {
//                for (Object obj : resultList) {
//                    campStatus = (Boolean) obj;
//                }
//            }
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Error occured in CampaignDaoImpl::getCampaignStatus" + str.toString());
//        }
//        return campStatus;
//    }

    @Override
    @Transactional
    public String getFrontCampaignStatus(CampaignStatus campaignStatus) {
        List<Object[]> resultList = null;
        String campFrontStatus = null;
        String tenantId = TenantContext.getTenantId();

        try {

            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_FRONT_STATUS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignStatus.getCampaignId());
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object obj : resultList) {
                    campFrontStatus = (String) obj;
                }
                logger.info("Campaign Front Status :" + campFrontStatus);
            }

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaignStatus" + str.toString());
        }
        return campFrontStatus;
    }


    @Override
    @Transactional
    public String getFrontCampaignStatus(String campaign_id) {
        List<Object[]> resultList = null;
        String campFrontStatus = null;
        String tenantId = TenantContext.getTenantId();

        try {

            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_FRONT_STATUS);
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object obj : resultList) {
                    campFrontStatus = (String) obj;
                }
                logger.info("Campaign Front Status :" + campFrontStatus);
            }

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaignStatus" + str.toString());
        }
        return campFrontStatus;
    }

    @Override
    @Transactional
    public String getFrontCampaignStatus_T(String campaign_id, String tenantId) {
        List<Object[]> resultList = null;
        String campFrontStatus = null;
//        String tenantId = campaignDetRequest.getTenantId();

        try {

            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_FRONT_STATUS);
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object obj : resultList) {
                    campFrontStatus = (String) obj;
                }
                logger.info("Campaign Front Status :" + campFrontStatus);
            }

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaignStatus" + str.toString());
        }
        return campFrontStatus;
    }


    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public boolean getCampaignActiveStatus(CampaignDetRequest campaignActive) {
        List<Object[]> resultList = null;
        boolean campStatus = false;
        String tenantId = TenantContext.getTenantId();

        try {

            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_ACTIVE_STATUS);
            queryObj.setParameter("campaign_id", campaignActive.getCampaignId());
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object obj : resultList) {
                    campStatus = (Boolean) obj;
                }
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaignActiveStatus" + str.toString());
        }
        return campStatus;
    }

    // Added on 14/02/2024
    @Override
    @Transactional
    public boolean insertCampaignStatus(CampaignDetRequest campDetRequest) {
        boolean insertionStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CAMPAIGN_STATUS_NEW);
            queryObj.setParameter("campaignId", campDetRequest.getCampaignId());
            queryObj.setParameter("campaign_status", campDetRequest.isSchedulerEnabled());
            queryObj.setParameter("tenantId", tenantId);

            if (campDetRequest.isSchedulerEnabled()) {
                queryObj.setParameter("campaign_frontendstatus", "notready");
            } else {
                queryObj.setParameter("campaign_frontendstatus", "notready");
            }
            queryObj.executeUpdate();
            insertionStatus = true;
            logger.error("Insert Campaign Status successfully for the Campaign ID :" + campDetRequest.getCampaignId()
                    + " and It's status :" + campDetRequest.getCampaignActive());
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insertion Campaign Status" + str.toString());
            logger.error("campaign_id" + campDetRequest.getCampaignId());
            logger.error("campaign_status" + campDetRequest.isSchedulerEnabled());
            throw e;
        }
        return insertionStatus;
    }


    @Override
    @Transactional
    public boolean updateCampaignStatus(CampaignDetRequest campDetRequest) {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_STATUS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_status", campDetRequest.isSchedulerEnabled());
            queryObj.setParameter("campaignId", campDetRequest.getCampaignId());
            /*
             * if(campDetRequest.isSchedulerEnabled()) {
             * queryObj.setParameter("campaign_frontendstatus", "Start"); }else {
             * queryObj.setParameter("campaign_frontendstatus", "Stop"); }
             */
            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Campaign Status successfully for the Campaign ID :" + campDetRequest.getCampaignId()
                    + " and It' Status " + campDetRequest.getCampaignActive());
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Update Campaign Status" + e);
            logger.error("campaign_id" + campDetRequest.getCampaignId());
            logger.error("campaign_status" + campDetRequest.isSchedulerEnabled());
            throw e;
        }
        return updateStatus;
    }


    @Override
    @Transactional
    public boolean updateCampaignStatusUploadContact(String campaignId) {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_STATUS_ON_UPLOADCONTACT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("campaign_frontendstatus", "Start");
            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Campaign Status successfully for the Campaign ID :" + campaignId
                    + " and It' Status true ");
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Update Campaign Status" + e);
            logger.error("campaign_id" + campaignId);
            logger.error(" error in update campaign_status on upload contact");
            throw e;
        }
        return updateStatus;
    }

    @Override
    @Transactional
    public boolean stopPauseCampaignStatus(String campaginId, String frontStatus) throws Exception {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_FRONT_STATUS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_status", false);
            queryObj.setParameter("campaignId", campaginId);
            queryObj.setParameter("campaign_frontendstatus", frontStatus);
            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Campaign Status successfully for the Campaign ID :" + campaginId
                    + " and It' Status is false");
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Update Campaign Status" + e);
            logger.error("campaign_id" + campaginId);
            logger.error("eror in updating campaign_status ");
            throw e;
        }
        return updateStatus;
    }

    @Override
    @Transactional
    public boolean startResumeCampaignStatus(String campaginId, String frontStatus) throws Exception {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_FRONT_STATUS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_status", true);
            queryObj.setParameter("campaignId", campaginId);
            queryObj.setParameter("campaign_frontendstatus", frontStatus);
            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Campaign Status successfully for the Campaign ID :" + campaginId
                    + " and It' Status is true");
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Update Campaign Status" + e);
            logger.error("campaign_id" + campaginId);
            logger.error("eror in updating campaign_status ");
            throw e;
        }
        return updateStatus;
    }

    @Override
    @Transactional
    public boolean updateCampaignstatusOnComplete(String campaignId) {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_STATUS_ON_COMPLETE);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("campaign_frontendstatus", "Completed");
            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Campaign Status successfully for the Campaign ID :" + campaignId
                    + " and It' Status true ");
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Update Campaign Status" + e);
            logger.error("campaign_id" + campaignId);
            logger.error(" error in update campaign_status on upload contact");
            throw e;
        }
        return updateStatus;
    }

    @SuppressWarnings("unchecked")
//    @Override
//    @Transactional
//    public List<Object[]> getCampaignDetForRT(PageRequest request, String userGroup) {
//        List<Object[]> resultList = null;
//
//        String tenantId = request.getTenantId();
//
//        // if not null exect this query - GET_CAMPAIGN_DET_RT_BY_USERGROUP_BY_TENANTID , else normal
//        try {
//            Query queryObj = firstEntityManager
//                    .createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_RT_BY_USERGROUP);
//            queryObj.setParameter("groupname", userGroup);
//
//            int limit = request.getLimit();
//            int offset = request.getOffset();
//
//            queryObj.setParameter("offset", offset);
//            queryObj.setParameter("limit", limit);
//            resultList = queryObj.getResultList();
//        } catch (Exception e) {
//            logger.error("Error occured in CampaignDaoImpl::getCampaignDet" + e);
//            return resultList;
//        }
//        return resultList;
//    }

    @Override
    @Transactional
    public List<Object[]> getCampaignDetForRT(PageRequest request, String userGroup) {
        List<Object[]> resultList = new ArrayList<>();

        logger.info("➡️ Entering getCampaignDetForRT with userGroup={} and request={}", userGroup, request);

        try {
            if (request == null) {
                logger.warn("⚠️ PageRequest is null. Returning empty result.");
                return resultList;
            }

            if (userGroup == null || userGroup.trim().isEmpty()) {
                logger.warn("⚠️ userGroup is null or empty. Returning empty result.");
                return resultList;
            }

            String tenantId = request.getTenantId();
            int limit = request.getLimit();
            int offset = request.getOffset();

            logger.debug("📦 tenantId={}, limit={}, offset={}", tenantId, limit, offset);

            Query queryObj;

            if (tenantId != null && !tenantId.trim().isEmpty()) {
                logger.info("🔍 Executing query: GET_CAMPAIGN_DET_RT_BY_USERGROUP_BY_TENANTID");
                queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_RT_BY_USERGROUP_BY_TENANTID);
                queryObj.setParameter("tenantid", tenantId);
            } else {
                logger.info("🔍 Executing query: GET_CAMPAIGN_DET_RT_BY_USERGROUP");
                queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_RT_BY_USERGROUP);
            }

            queryObj.setParameter("groupname", userGroup);
            queryObj.setParameter("offset", offset);
            queryObj.setParameter("limit", limit);

            resultList = queryObj.getResultList();
            logger.info("✅ Retrieved {} rows from getCampaignDetForRT", resultList != null ? resultList.size() : 0);

        } catch (Exception e) {
            logger.error("❌ Error occurred in getCampaignDetForRT:", e);
        }

        logger.info("⬅️ Exiting getCampaignDetForRT");
        return resultList;
    }


    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized Integer getCampaignBasedContactCount(String campaignName, String tenantId) {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_COUNT);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_COUNT_CT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaignname", campaignName);
            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Count" + str.toString());
            return 0;
        }
        return maxVal;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized Integer getCampaginBasedContactStatusabnd(String campaignName, String TenantId, String disposition,String isAbandonedinQueue) {
        Integer maxVal;
        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_RT_ABANDONED_COUNT);
            queryObj.setParameter("tenantId", TenantId);

            queryObj.setParameter("isAbandonedinQueue", isAbandonedinQueue);

            queryObj.setParameter("campaignname", campaignName);
            queryObj.setParameter("disposition", disposition);
            maxVal = (Integer) queryObj.getSingleResult();
            if (maxVal == null) {
                return 0;
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Status" + str.toString());
            return 0;
        }
        return maxVal;
    }


    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized Integer getCampaginBasedContactStatus(String campaignName, String TenantId, String disposition) {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_CONT_STATUS);
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_RT_ANSWERED_COUNT);
            queryObj.setParameter("tenantId", TenantId);

            queryObj.setParameter("campaignname", campaignName);
            queryObj.setParameter("disposition", disposition);
            maxVal = (Integer) queryObj.getSingleResult();
            if (maxVal == null) {
                return 0;
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Status" + str.toString());
            return 0;
        }
        return maxVal;
    }

    // @Override
    // public boolean updateActiveContDetails(String calluid, String status, String
    // productid, String connectedlinenum, String errorcode) {
    // boolean updateStatus;
    // try {
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_ACTIVE_CONTACT_DET);
    // queryObj.setParameter("calluid", calluid);
    // queryObj.setParameter("status", status);
    // queryObj.setParameter("productid", productid);
    // queryObj.setParameter("connectedlinenum", connectedlinenum);
    // queryObj.setParameter("errorcode", errorcode);
    // queryObj.executeUpdate();
    // updateStatus = true;
    // logger.error("Updated Active Contact Details for the Product ID :" +
    // productid);
    // } catch (Exception e) {
    // StringWriter str = new StringWriter();
    // e.printStackTrace(new PrintWriter(str));
    // logger.error("Error occured in CampaignDaoImpl:: Update Active Contact
    // Status" + str.toString());
    // throw e;
    // }
    // return updateStatus;
    // }
    //

    @Transactional
    public boolean updateActiveContDetails(String calluid, String status, String productid, String connectedlinenum,
                                           String errorcode, String campaignName) {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_ACTIVE_CONTACT_DET);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("calluid", calluid);
            queryObj.setParameter("status", status);
            queryObj.setParameter("connectedlinenum", connectedlinenum);
            queryObj.setParameter("errorcode", errorcode);
            queryObj.setParameter("campaignname", campaignName);
            queryObj.executeUpdate();
            updateStatus = true;
            logger.error("Updated Active Contact Details for the Product ID :" + productid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Update Active Contact Status" + str.toString());
            throw e;
        }
        return updateStatus;
    }
    // @Override
    // public boolean insertActiveContDetails(String calluid, String status, String
    // productid, String connectedlinenum) {
    // boolean updateStatus;
    // try {
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_ACTIVE_CONTACT_DET);
    // queryObj.setParameter("calluid", calluid);
    // queryObj.setParameter("status", status);
    // queryObj.setParameter("productid", productid);
    // queryObj.setParameter("connectedlinenum", connectedlinenum);
    // queryObj.executeUpdate();
    // updateStatus = true;
    // logger.error("Updated Active Contact Details for the Product ID :" +
    // productid);
    // } catch (Exception e) {
    // StringWriter str = new StringWriter();
    // e.printStackTrace(new PrintWriter(str));
    // logger.error("Error occured in CampaignDaoImpl:: Insert Active Contact
    // Status" + str.toString());
    // throw e;
    // }
    // return updateStatus;
    // }


    @Transactional
    public boolean insertActiveContDetails(String calluid, String status, String productid, String connectedlinenum,
                                           String campaignName) {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_ACTIVE_CONTACT_DET);
            queryObj.setParameter("calluid", calluid);
            queryObj.setParameter("status", status);
            queryObj.setParameter("productid", productid);
            queryObj.setParameter("connectedlinenum", connectedlinenum);
            queryObj.setParameter("campaignname", campaignName);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.executeUpdate();
            updateStatus = true;
            logger.error("Updated Active Contact Details for the Product ID :" + productid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insert Active Contact Status" + str.toString());
            throw e;
        }
        return updateStatus;
    }

    // @Override
    // public Integer getActiveContDetails(String campaignID) throws Exception {
    // Integer maxVal;
    // try {
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTIVE_CONTACT_DET);
    // queryObj.setParameter("campaignId", campaignID);
    // queryObj.setParameter("status", "Connected");
    //
    // maxVal = (Integer) queryObj.getSingleResult();
    // } catch (Exception e) {
    // StringWriter str = new StringWriter();
    // e.printStackTrace(new PrintWriter(str));
    // logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact
    // Status" + str.toString());
    // return 0;
    // }
    // return maxVal;
    // }


    @Override
    @Transactional
    public Integer getActiveContDetails(String campaignName, String TenantId) throws Exception {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTIVE_CONTACT_DET);
            queryObj.setParameter("tenantId", TenantId);

            queryObj.setParameter("campaignname", campaignName);
            queryObj.setParameter("status", "Connected");

            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Status" + str.toString());
            return 0;
        }
        return maxVal;
    }


    @Override
    @Transactional
    public Integer getActiveContErrorDetails(String campaignName, String tenantId, String[] errorcodes) throws Exception {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {

            StringBuilder sqlQuery = new StringBuilder(CampaignQueryConstant.GET_ACTIVE_CONTACT_ERR_DET);
            for (int i = 0; i < errorcodes.length; i++) {
                if (i > 0) {
                    sqlQuery.append(", ");
                }
                sqlQuery.append(":id").append(i);
            }
            sqlQuery.append(")");

            Query queryObj = firstEntityManager.createNativeQuery(sqlQuery.toString());
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaignname", campaignName);
            // Setting values for the IN clause
            for (int i = 0; i < errorcodes.length; i++) {
                queryObj.setParameter("id" + i, errorcodes[i]);
            }

            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Status" + str.toString());
            return 0;
        }
        return maxVal;
    }

    @Override
    @Transactional
    public boolean insertSurveyContactDet(Map<String, Object> mapSurveyContact) {
        boolean insertionStatus = false;
        String tenantId = TenantContext.getTenantId();

        try {

            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_SURVEY_CONTACT_DET);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_SURVEY_CONTACT_DET_CT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("phone", mapSurveyContact.get("phone"));
            queryObj.setParameter("actionId", mapSurveyContact.get("actionid"));
            queryObj.setParameter("Survey_Lang", mapSurveyContact.get("Survey_Lang"));
            queryObj.setParameter("MainSkillset", mapSurveyContact.get("MainSkillset"));
            queryObj.setParameter("subSkillset", mapSurveyContact.get("SubSkillset"));
            queryObj.setParameter("call_status", "NEW");
            queryObj.setParameter("Agent_ID", mapSurveyContact.get("agentId"));
            String campaignEndDate = null;
            String campaignId = null;

            try {
                List<String> campDet = getCampaignEndDateAndId((String) mapSurveyContact.get("MainSkillset"));
                if (campDet != null && campDet.size() > 1) {
                    campaignEndDate = campDet.get(0);
                    campaignId = campDet.get(1);
                }
            } catch (Exception e) {

            }

            String campaignName = (String) mapSurveyContact.get("MainSkillset");
            if (campaignName != null && defaultcampaign != null && defaultcampaign.contains(campaignName)) {
                queryObj.setParameter("due_date", getEndDate());
            } else {
                queryObj.setParameter("due_date", campaignEndDate);
            }
            // queryObj.setParameter("due_date",
            // getCampaignEndDate((String)mapSurveyContact.get("MainSkillset"));
            queryObj.setParameter("campaign_id", campaignId);

            queryObj.executeUpdate();
            insertionStatus = true;
            logger.error("Inserted survey contact Status successfully ");
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Insertion contact detail" + e);
        }
        return insertionStatus;
    }

    public String getEndDate() {
        String endDate = null;
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
            endDate = sdf.format(new Date());
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Insertion contact detail" + e);
        }
        return endDate;
    }


    @Transactional
    public boolean createDnc(DNCDetRequest DNCDetRequest) {
        GenericResponse response = new GenericResponse();
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_dNS_DET);
            queryObj.setParameter("DNC_Name", DNCDetRequest.getDncName());
            queryObj.setParameter("description", DNCDetRequest.getDescription());
            queryObj.setParameter("tenantId", tenantId);


            int insertVal = queryObj.executeUpdate();
            return insertVal > 0;
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::createDnc", e.getMessage());
            // throw new RuntimeException("Failed to create DNC!", e); // or handle
            // exception appropriately
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<Object[]> getdnsDet() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_dns_DET);
            queryObj.setParameter("tenantId", tenantId);

//            queryObj.setLockMode(LockModeType.PESSIMISTIC_WRITE);
            resultList = queryObj.getResultList();

        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getdnsDet" + e);
            return resultList;
        }
        return resultList;
    }


    @Override
    @Transactional
    public boolean updateDns(DNCDetRequest DNCDetRequest) {
        boolean isupdated;
        int insertVal;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_DNS_DET);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("DNC_Name", DNCDetRequest.getDncName());
            queryObj.setParameter("description", DNCDetRequest.getDescription());
            queryObj.setParameter("DNCID", DNCDetRequest.getDNCID());
            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                return true;
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::updateCampaign" + e);
            return false;
        }
        return false;
    }

    // @Override
    // public boolean createContactone(DncContactDto contactDetDto) {
    // try {
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CONTACT_DET1);
    // // queryObj.setParameter("serialnumber", contactDetDto.getSerialnumber());
    // queryObj.setParameter("DNCID", contactDetDto.getDNCID());
    // queryObj.setParameter("contactNumber", contactDetDto.getContactNumber());
    // logger.error("Value : " + contactDetDto.getDNCID() + "" +
    // contactDetDto.getContactNumber());
    //
    // queryObj.executeUpdate();
    // } catch (Exception e) {
    // StringWriter str=new StringWriter();
    // e.printStackTrace(new PrintWriter(str));
    // logger.error("Error occured in CampaignDaoImpl::createContact" +
    // str.toString());
    // logger.error("serialnumber" + contactDetDto.getSerialnumber());
    // logger.error("DNCID", contactDetDto.getDNCID());
    // logger.error("contactNumber" + contactDetDto.getContactNumber());
    // logger.error("setFailureReason" + contactDetDto.getFailureReason());
    //
    // throw e;
    // }
    // return true;
    // }

    @Override
    @Transactional
    public boolean createContactone(DncContactDto contactDetDto) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CONTACT_DET1);
            queryObj.setParameter("tenantId", tenantId);

            // queryObj.setParameter("serialnumber", contactDetDto.getSerialnumber());
            queryObj.setParameter("DNCID", contactDetDto.getDNCID());
            queryObj.setParameter("contactNumber", contactDetDto.getContactNumber());
            logger.info(
                    "DNC Value : " + contactDetDto.getDNCID() + "and the Number" + contactDetDto.getContactNumber());
            int insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                logger.info("DNC Insertion successful for the Number" + contactDetDto.getContactNumber());
                String last10Digits = contactDetDto.getContactNumber();
                logger.info("DNC Insertion successful for the ten Number" + last10Digits);
                Query queryUpdatObj = firstEntityManager
                        .createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_STATUS_BASED_ON_DNC);
                queryUpdatObj.setParameter("contactNumber", "%" + last10Digits);
//                queryUpdatObj.setParameter("contactNumber", last10Digits);
                queryUpdatObj.setParameter("tenantId", tenantId);
                queryUpdatObj.executeUpdate();
                logger.info("DNC Update successful for the Number" + contactDetDto.getContactNumber());
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::createContact" + str.toString());
            logger.error("serialnumber" + contactDetDto.getSerialnumber());
            logger.error("DNCID", contactDetDto.getDNCID());
            logger.error("contactNumber" + contactDetDto.getContactNumber());
            logger.error("setFailureReason" + contactDetDto.getFailureReason());

            // throw e;
        }
        return true;
    }

    @Override
    @Transactional
    public boolean DeleteContact(DncContactDto contactDetDto) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.DELETE_CONTACT_DET1);
            // queryObj.setParameter("serialnumber", contactDetDto.getSerialnumber());
            queryObj.setParameter("DNCID", contactDetDto.getDNCID());
            queryObj.setParameter("contactNumber", contactDetDto.getContactNumber());
            queryObj.setParameter("tenantId", tenantId);

            logger.info("DNC ID : " + contactDetDto.getDNCID() + "and Removal DNC Number"
                    + contactDetDto.getContactNumber() + " DNC Name :" + contactDetDto.getDncName());
            int delVal = queryObj.executeUpdate();
            if (delVal > 0) {
                logger.info("DNC Delete successful for the Number" + contactDetDto.getContactNumber());
                Query queryUpdatObj = firstEntityManager
                        .createNativeQuery(CampaignQueryConstant.DELETE_DNC_ON_CAMPAIGN_DET);
                String last10Digits = contactDetDto.getContactNumber();
                logger.info("DNC Insertion successful for the ten Number" + last10Digits);
                queryUpdatObj.setParameter("contactNumber", contactDetDto.getContactNumber());
                queryUpdatObj.setParameter("contactNumber", "%" + last10Digits);
                queryUpdatObj.setParameter("tenantId", tenantId);

                queryUpdatObj.executeUpdate();
                logger.info("DNC Update successful for the Number" + contactDetDto.getContactNumber());
                return true;
            } else {
                return false;
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::DeleteContact" + e);
            logger.error("serialnumber" + contactDetDto.getSerialnumber());
            logger.error("DNCID", contactDetDto.getDNCID());
            logger.error("contactNumber" + contactDetDto.getContactNumber());
            logger.error("setFailureReason" + contactDetDto.getFailureReason());
            return false;
        }
    }

    @Override
    @Transactional
    public Integer getCampBasedDNCSize(String campaignId, String tenantId) {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DNC_CONTACT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Status" + str.toString());
            return 0;
        }
        return maxVal;
    }

    @Override
    @Transactional
    public List<String> getCampaignBasedDNClist(String dncID) {
        List<String> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DNC_CONTACT_DET);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("DNCID", dncID);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignBasedDNClist" + e);
            return resultList;
        }
        return resultList;
    }

    // List<Object[]> resultList;
    // Map<String, List<SurveyContactDetDto>> campaignDetMap = null;
    // try {
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SURVEY_CONTACT_DET);
    // resultList = queryObj.getResultList();
    // if (resultList != null && !resultList.isEmpty()) {
    // String preVal = "";
    // campaignDetMap = new LinkedHashMap<>();
    // for (Object[] obj : resultList) {
    // if (!preVal.equalsIgnoreCase(String.valueOf(obj[0]))) {
    // preVal = String.valueOf(obj[0]);
    // campaignDetMap.put(preVal, new ArrayList<SurveyContactDetDto>());
    // }
    // SurveyContactDetDto surveyConDto=new SurveyContactDetDto();
    // surveyConDto.setSubSkillset(preVal);
    // surveyConDto.setPhone(String.valueOf(obj[1]));
    // surveyConDto.setActionId(String.valueOf(obj[2]));
    // surveyConDto.setSurvey_Lang(String.valueOf(obj[3]));
    // campaignDetMap.get(preVal).add(surveyConDto);
    // }
    // }
    // } catch (Exception e) {
    // logger.error("Error occured in CampaignDaoImpl::getSurveyContactDet" + e);
    // return campaignDetMap;
    // }
    // return campaignDetMap;


    @SuppressWarnings("unchecked")
    @Override
    @Transactional
    public Map<String, List<SurveyContactDetDto>> getSurveyContactDet() {
        List<Object[]> resultList;
        Map<String, List<SurveyContactDetDto>> campaignDetMap = new LinkedHashMap<>();
        String tenantId = TenantContext.getTenantId();

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SURVEY_CONTACT_DET);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SURVEY_CONTACT_DET_CT);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
//                campaignDetMap = new LinkedHashMap<>();
                for (Object[] obj : resultList) {
                    if (!preVal.equalsIgnoreCase(String.valueOf(obj[0]))) {
                        preVal = String.valueOf(obj[0]);
                        campaignDetMap.put(preVal, new ArrayList<SurveyContactDetDto>());
                    }
                    SurveyContactDetDto surveyConDto = new SurveyContactDetDto();
                    // surveyConDto.setSubSkillset(preVal);
                    // surveyConDto.setPhone(String.valueOf(obj[1]));
                    // surveyConDto.setActionId(String.valueOf(obj[2]));
                    // surveyConDto.setSurvey_Lang(String.valueOf(obj[3]));
                    // surveyConDto.setMainSkillset(String.valueOf(obj[4]));
                    // surveyConDto.setCall_status(String.valueOf(obj[5]));

                    surveyConDto.setMainSkillset(preVal);
                    surveyConDto.setPhone(String.valueOf(obj[1]));
                    surveyConDto.setActionId(String.valueOf(obj[2]));
                    surveyConDto.setSurvey_Lang(String.valueOf(obj[3]));
                    surveyConDto.setSubSkillset(String.valueOf(obj[4]));
                    surveyConDto.setCall_status(String.valueOf(obj[5]));
                    surveyConDto.setRec_update_time(String.valueOf(obj[6]));
                    try {
                        surveyConDto.setRetryCount(String.valueOf(obj[7]));
                    } catch (Exception e) {
                        surveyConDto.setRetryCount("0");
                    }
                    surveyConDto.setLastFourDigits(String.valueOf(obj[8]));
                    surveyConDto.setTotalDue(String.valueOf(obj[9]));
                    surveyConDto.setMinPayment(String.valueOf(obj[10]));
                    surveyConDto.setDueDate(String.valueOf(obj[11]));
                    campaignDetMap.get(preVal).add(surveyConDto);
                    // logger.info("TO DELETE --- Campaign Survey Contact Map:" + campaignDetMap);
                }
            }
        } catch (Exception e) {
            campaignDetMap = null;
            logger.error("Error occured in CampaignDaoImpl::getSurveyContactDet" + e);
            return campaignDetMap;
        }
        return campaignDetMap;
    }


    @Override
    @Transactional
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    public List<DynamicContactDetDto> getDynamicContactDet(Map<String, String> mapDynamicFields, String campaign_id) {
        List<Object[]> resultList;
        List<DynamicContactDetDto> campaignDetlist = new ArrayList<>();
        Map<String, String> dynField;
        List<String> dynKeys;
        String tenantId = TenantContext.getTenantId();


        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SURVEY_CONTACT_DET);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DYANMIC_CONTACT_DET_CT);
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            // logger.info("List :"+ resultList);
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                for (Object[] obj : resultList) {

                    DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                    surveyConDto.setCampaignId(String.valueOf(obj[0]));
                    surveyConDto.setCampaignName(String.valueOf(obj[1]));
                    surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                    surveyConDto.setActionId(String.valueOf(obj[3]));
                    surveyConDto.setAgent_userid(String.valueOf(obj[4]));
                    surveyConDto.setCallStatus(String.valueOf(obj[5]));
                    surveyConDto.setCallRetryCount(String.valueOf(obj[6]));
                    surveyConDto.setLanguage(String.valueOf(obj[7]));
                    surveyConDto.setUpdatedDate(String.valueOf(obj[8]));
                    surveyConDto.setUpload_history_id(String.valueOf(obj[9]));
                    surveyConDto.setOuterCallerId(String.valueOf(obj[10]));
                    // surveyConDto.setCampaignId(preVal);
                    dynField = new LinkedHashMap<>();
                    dynKeys = new ArrayList<>();
                    for (int i = 1; i <= mapDynamicFields.size(); i++) {
                        String key = mapDynamicFields.get("reserve_" + i);
                        String value = (String) obj[i + 10];
                        dynField.put(key, value);
                        dynKeys.add(key);
                    }
                    surveyConDto.setMapDynamicFields(dynField);
                    surveyConDto.setDynamickeyList(dynKeys);
                    campaignDetlist.add(surveyConDto);
//                    logger.info("list :: " + dynField);
                    // logger.info("TO DELETE --- Campaign Survey Contact Map:" + campaignDetMap);
                }
            }
        } catch (Exception e) {
            dynKeys = null;
            dynField = null;
            logger.error("Error occured in CampaignDaoImpl::getDynamicContactDet" + e);
            return campaignDetlist;
        }
        return campaignDetlist;
    }

    @Override
    @Transactional
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    public List<DynamicContactDetDto> getDynamicContactDet_T(Map<String, String> mapDynamicFields, String campaign_id, String tenantId) {
        List<Object[]> resultList;
        List<DynamicContactDetDto> campaignDetlist = new ArrayList<>();
        Map<String, String> dynField;
        List<String> dynKeys;
//        String tenantId = campaignDetRequest.getTenantId();

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SURVEY_CONTACT_DET);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DYANMIC_CONTACT_DET_CT);
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            // logger.info("List :"+ resultList);
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                for (Object[] obj : resultList) {

                    DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                    surveyConDto.setCampaignId(String.valueOf(obj[0]));
                    surveyConDto.setCampaignName(String.valueOf(obj[1]));
                    surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                    surveyConDto.setActionId(String.valueOf(obj[3]));
                    surveyConDto.setAgent_userid(String.valueOf(obj[4]));
                    surveyConDto.setCallStatus(String.valueOf(obj[5]));
                    surveyConDto.setCallRetryCount(String.valueOf(obj[6]));
                    surveyConDto.setLanguage(String.valueOf(obj[7]));
                    surveyConDto.setUpdatedDate(String.valueOf(obj[8]));
                    surveyConDto.setUpload_history_id(String.valueOf(obj[9]));
                    surveyConDto.setOuterCallerId(String.valueOf(obj[10]));
                    // surveyConDto.setCampaignId(preVal);
                    dynField = new LinkedHashMap<>();
                    dynKeys = new ArrayList<>();
                    for (int i = 1; i <= mapDynamicFields.size(); i++) {
                        String key = mapDynamicFields.get("reserve_" + i);
                        String value = (String) obj[i + 10];
                        dynField.put(key, value);
                        dynKeys.add(key);
                    }
                    surveyConDto.setMapDynamicFields(dynField);
                    surveyConDto.setDynamickeyList(dynKeys);
                    campaignDetlist.add(surveyConDto);
//                    logger.info("list :: " + dynField);
                    // logger.info("TO DELETE --- Campaign Survey Contact Map:" + campaignDetMap);
                }
            }
        } catch (Exception e) {
            dynKeys = null;
            dynField = null;
            logger.error("Error occured in CampaignDaoImpl::getDynamicContactDet" + e);
            return campaignDetlist;
        }
        return campaignDetlist;
    }


    @Override
    @Transactional
    public int getCountToCall(String productID) {
        Integer maxVal;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.COUNT_ACTIVE_CONTACT_DET);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("productId", productID);
            queryObj.setParameter("status", "HangUp");
            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {

            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Status" + e);
            return 0;
        }
        return maxVal;
    }

    @Override
    @Transactional
    public Integer getCompletedCountDetails(String campaignName, String tenantId, Integer campaigncount) throws Exception {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_COMPLETED_CALL_COUNT);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_COMPLETED_CALL_COUNT_CT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaigncount", campaigncount);
            queryObj.setParameter("campaignName", campaignName);
            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error(
                    "Error occured in CampaignDaoImpl::getCompletedCountDetails based Contact Status" + str.toString());
            return 0;
        }
        return maxVal;
    }
    // @Override
    // public boolean DeleteContact(DncContactDto contactDetDto) {
    // try {
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.DELETE_CONTACT_DET1);
    // // queryObj.setParameter("serialnumber", contactDetDto.getSerialnumber());
    // queryObj.setParameter("DNCID", contactDetDto.getDNCID());
    // queryObj.setParameter("contactNumber", contactDetDto.getContactNumber());
    // logger.error("Value : " + contactDetDto.getDNCID() + "" +
    // contactDetDto.getContactNumber());
    //
    // queryObj.executeUpdate();
    // } catch (Exception e) {
    // logger.error("Error occured in CampaignDaoImpl::DeleteContact" + e);
    // logger.error("serialnumber" + contactDetDto.getSerialnumber());
    // logger.error("DNCID", contactDetDto.getDNCID());
    // logger.error("contactNumber" + contactDetDto.getContactNumber());
    // logger.error("setFailureReason" + contactDetDto.getFailureReason());
    //
    // throw e;
    // }
    // return true;
    // }


    @Override
    @Transactional
    public boolean updateDeviceEvent(String state, String extn) {
        boolean updateStatus = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_AGENT_DEVICE_STATUS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("state", state);
            queryObj.setParameter("device", extn);
            queryObj.executeUpdate();
            updateStatus = true;
            logger.error("Updated agent device status");
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Updating agent device status" + e);
            throw e;
        }
        return updateStatus;
    }

    @Override
    public String getIdleAgentExtn() throws Exception {
        List<Object[]> resultList = null;
        String extn = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AGENT_LOG_IDLETIME);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    String userID = String.valueOf(obj[0]);
                    extn = String.valueOf(obj[1]);
                }
            }

        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignDet" + e);
            return extn;
        }
        return extn;
    }

    @Override
    @Transactional
    public boolean updateAgentLoginDetail(String state, String extn) throws Exception {
        String updateStatus = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_AGENT_LOGIN_STATUS);
            queryObj.setParameter("state", state);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("device", extn);
            queryObj.executeUpdate();

            // updateStatus=true;
            logger.error("Updated agent device status");
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Updating agent login status" + str.toString());
            throw e;
        }
        return true;
    }


    @Override
    @Transactional
    public boolean updateAgentLogoutDetail(String state, String extn) throws Exception {
        String updateStatus = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_AGENT_LOGOUT_STATUS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("state", state);
            queryObj.setParameter("device", extn);
            queryObj.executeUpdate();

            // updateStatus=true;
            logger.error("Updated agent device status");
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Updating agent logout status" + str.toString());
            throw e;
        }
        return true;
    }


    @Override
    @Transactional
    public String getExtn() throws Exception {
        String phone = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AVAIL_AGENT_FORCAMPAIGN);
            queryObj.setParameter("tenantId", tenantId);

            phone = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: get Extn " + str.toString());
            throw e;
        }
        return phone;
    }


    @Transactional
    public List<String> getCampaignEndDateAndId(String name) throws Exception {
        String result = null;
        List<String> listDate = new ArrayList<>();
        List<Object[]> resultList = null;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        String campaignId = null;
        Date date = null;
        Time time = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_END_DATE_ID);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("name", name);
            queryObj.getResultList();
            String formattedTime = null;
            String campaignEndDate = null;
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    date = (Date) obj[0];
                    result = sdf.format(date);
                    time = (Time) obj[1];
                    campaignId = (String) obj[2];
                    LocalTime localTime = time.toLocalTime();
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss");
                    formattedTime = localTime.format(formatter);
                    campaignEndDate = sdf.format(date);
                    listDate.add(campaignEndDate + " " + formattedTime);
                    listDate.add(campaignId);
                }
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getCampaignEndName" + e);
        }
        return listDate;
    }

    @Transactional
    public String getCampaignEndDate(String name) throws Exception {
        String campaignEndDate = null;
        String formattedTime = null;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        List<Object[]> resultList = null;
        Date date = null;
        Time time = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_END_DATE);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("name", name);
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    date = (Date) obj[0];
                    time = (Time) obj[1];
                    LocalTime localTime = time.toLocalTime();
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss");
                    formattedTime = localTime.format(formatter);
                    campaignEndDate = sdf.format(date);
                    logger.info("campaign end date : " + campaignEndDate);
                    logger.info("campaign end time : " + formattedTime);
                }
            }
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getCampaignEndName" + e);
        }
        return campaignEndDate + " " + formattedTime;
    }


    @Override
    @Transactional
    public Map<String, Integer> getETC(String campaignId, String tenantId) throws Exception {
        Integer busyCount = 0;
        Integer answerCount = 0;
        Integer noanswerCount = 0;
        Integer answeredDuration = 0;
        Integer failedCount = 0;
        Integer abandonedCount = 0;
        Map<String, Integer> map = new HashMap<String, Integer>();
//        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_BUSY_COUNT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            busyCount = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getETC" + e);
        }
        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ANSWERED_COUNT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            answerCount = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getETC" + e);
        }

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_NO_ANSWER_COUNT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            noanswerCount = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getETC" + e);
        }

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ANSWER_DURATION);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            answeredDuration = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getETC" + e);
        }
        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_FAILED_COUNT);
            queryObj.setParameter("campaign_id", campaignId);
            queryObj.setParameter("tenantId", tenantId);

            failedCount = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getETC" + e);
        }
        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ABANDONED_COUNT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            abandonedCount = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getETC" + e);
        }
        map.put("busycount", busyCount);
        map.put("answerCount", answerCount);
        map.put("noanswerCount", noanswerCount);
        map.put("answeredDuration", answeredDuration);
        map.put("failedCount", failedCount);
        map.put("abandonedCount", abandonedCount);

        return map;
    }

    // @Override
    // public String getCampaignCompletedTimeRT(String campaign_id) throws Exception
    // {
    // String campCompletedTime=null;
    // SimpleDateFormat sdf=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
    // try {
    // logger.info("getCampaignCompletedTimeRT campaign Id : "+campaign_id);
    // Query queryObj =
    // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_COMPLETED_TIME_RT);
    // queryObj.setParameter("campaign_id", campaign_id);
    // Date dateTime = (Date) queryObj.getSingleResult();
    // logger.info("getCampaignCompletedTimeRT date : "+dateTime);
    // campCompletedTime=sdf.format(dateTime);
    //
    //
    // }catch(Exception e) {
    // StringWriter str=new StringWriter();
    // e.printStackTrace(new PrintWriter(str));
    // logger.error("Error occured in CampaignDaoImpl:: getCampaignCompletedTimeRT "
    // + str.toString());
    // }
    // return campCompletedTime;
    // }

    @Override
    @Transactional
    public String getCampaignCompletedTimeRT(String campaign_id, String tenantId) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
        String campCompletedTime = null;
//        String tenantId = TenantContext.getTenantId(); 


        try {
            logger.info("getCampaignCompletedTimeRT campaign Id : " + campaign_id);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_COMPLETED_TIME_RT);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaign_id);
            Date dateTime = (Date) queryObj.getSingleResult();
            campCompletedTime = sdf.format(dateTime);
        } catch (NoResultException e) {
            logger.info("No completion time found for campaign Id : " + campaign_id);
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getCampaignCompletedTimeRT", e);
        }
        return campCompletedTime;
    }

    @Override
    @Transactional
    public String getDNCIDusingCampaignID(String campaignID) {
        String dncID = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DNCID_BY_CAMPAIGN_ID);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignID);
            dncID = (String) queryObj.getSingleResult();
//            logger.info("Retrieved DNC ID successfully for the Campaign ID :" + campaignID);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: getDNCID using Campaign ID" + str.toString());
        }
        return dncID;
    }


    @Override
    @Transactional
    public String getCampIdbasedonactionId(String actionId) {
        String campid = null;


        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CAMP_RETRY_DET_BASED_ON_ACTIONID);


            queryObj.setParameter("actionId", actionId);
            campid = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::get campaign Id based on action Id : " + str.toString());

        }
        return campid;
    }

    @Override
    @Transactional
    public Integer getCampRetryCount(String campaignId, String tenantId) {
        Integer retryCount = 0;


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMP_RETRY_DET);
            queryObj.setParameter("campaign_id", campaignId);
            queryObj.setParameter("tenantId", tenantId);

            List<?> resultList = queryObj.getResultList();
            if (!resultList.isEmpty()) {
                Object result = resultList.get(0);
                if (result instanceof Number) {
                    retryCount = ((Number) result).intValue();
                }
            } else {
                logger.warn("No retry_count found for campaign_id: {}, tenantId: {}", campaignId, tenantId);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampRetryCount based campaign Id : " + str.toString());
            return 0;
        }
        return retryCount;
    }

    @Override
    @Transactional
    public List<Object[]> getSmsReportDet(ReportRequest reportRequest) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SMS_REPORT_DET);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaignId", reportRequest.getCampaignId());
            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            resultList = queryObj.getResultList();
            /*
             * if (resultList != null && !resultList.isEmpty()) { for (Object[] row :
             * resultList) { for (Object column : row) { logger.info("result list ::"
             * +column+ "\t" ); } logger.info(""); } } else {
             * logger.info("No campaign details found."); }
             */

        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getSmsReportDet" + e);
            return resultList;
        }
        return resultList;
    }

    @Transactional
    public boolean createDynamicContact(DynamicContactDetDto contactDetDto, Map<String, String> mapDynamicMapFields)
            throws Exception {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Map<String, String> mapDynamicFields = contactDetDto.getMapDynamicFields();
            logger.info("Size : " + mapDynamicFields.size());
            StringBuilder queryBuilder = new StringBuilder(
                    "insert into ivx.contact_det_new_1 (campaign_id,campaign_name,customer_mobile_number,subskill_set,language,call_status,upload_history_id,rec_upt_date,call_retry_count,actionId,campaign_stopstatus,rec_add_dt,TenantId,outerCallerId,");
            for (int j = 1; j <= mapDynamicMapFields.size(); j++) {
                queryBuilder.append("reserve_" + j);
                if (j < mapDynamicMapFields.size()) {
                    queryBuilder.append(",");
                }
            }
            queryBuilder.append(
                    ") values (:campaignId,:campaignName,:customer_mobile_number,:subskill_set,:language,:callStatus,:historyId,getdate(),'0',:actionId,'NA',getdate(),:tenantId,:outerCallerId,");
            for (int j = 1; j <= mapDynamicMapFields.size(); j++) {
                queryBuilder.append(":reserve_" + j);
                if (j < mapDynamicMapFields.size()) {
                    queryBuilder.append(",");
                }
            }
            queryBuilder.append(")");

            logger.info("Map Dynamic Map Fields :" + mapDynamicMapFields);
//            logger.info("Map Dynamic Fields :" + mapDynamicFields);

            logger.info("Final Query Builder for Dynamic Contact Insertion :" + queryBuilder);

            String queryData = queryBuilder.toString();
            Query queryObj = firstEntityManager.createNativeQuery(queryData);
            queryObj.setParameter("campaignId", contactDetDto.getCampaignId());
            queryObj.setParameter("campaignName", contactDetDto.getCampaignName());
            queryObj.setParameter("customer_mobile_number", contactDetDto.getCustomerMobileNumber());
            queryObj.setParameter("subskill_set", contactDetDto.getSubskill_set());
            queryObj.setParameter("language", "EN");
            queryObj.setParameter("historyId", contactDetDto.getHistoryId());
            queryObj.setParameter("callStatus", contactDetDto.getCallStatus());
            queryObj.setParameter("outerCallerId", contactDetDto.getOuterCallerId());
            queryObj.setParameter("tenantId", tenantId);

            mapDynamicMapFields.forEach((key, value) -> {

                value = value != null ? value.trim() : value;
                String actualvalue = null;
                if (mapDynamicFields.containsKey(value)) {
                    actualvalue = mapDynamicFields.get(value);
                }

//                else {
//                    logger.info("Dynamic Field :" + value + " is not available in the Map" + mapDynamicFields);
//                }
//                logger.info("DB Key :" + key + "Map Key :" + value + " :: DB Value " + actualvalue);


                queryObj.setParameter(key, actualvalue);
            });

            logger.info(
                    "campaign due date in insert contact det : " + getCampaignEndDate(contactDetDto.getCampaignName()));
            String seq = getActionSequence();
            logger.info("Action Sequence Value :" + seq);
            queryObj.setParameter("actionId", seq);
            queryObj.executeUpdate();
            isUpdated = true;
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::createContact" + str.toString());
            isUpdated = false;
            throw e;
        }
        return isUpdated;
    }


    @Override
    @Transactional
    public List<Object[]> getContMappingDet(String account) throws Exception {
        List<Object[]> resultlist = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CONT_MAP_DET);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("account", account);
            resultlist = queryObj.getResultList();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getMappingDet" + str.toString());
        }
        return resultlist;
    }

    @Override
    @Transactional
    public List<Object[]> getContMappingDet_T(String account) throws Exception {
        List<Object[]> resultlist = null;
        String tenantId = TenantContext.getTenantId();


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CONT_MAP_DET);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("account", account);
            resultlist = queryObj.getResultList();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getMappingDet" + str.toString());
        }
        return resultlist;
    }

    @Override
    @Transactional
    public String getLanguageBasedonActionId(String actionId) {
        String responseLang = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_LANGUAGE_BASED_ON_ACTIONID);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("actionId", actionId);
            responseLang = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getLanguageBasedonActionId based campaign Id : "
                    + str.toString());
        }
        return responseLang;
    }

    @Override
    @Transactional
    public boolean updateSMSStatus(String actionId) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_SMS_TRIGGERED);
            queryObj.setParameter("tenantId", tenantId);

            // queryObj.setParameter("SMS_Triggered", "YES");
            queryObj.setParameter("actionId", actionId);
            int insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                logger.info("DNC Update successful for the Number" + actionId);
                status = true;
            } else {
                logger.info("No rows were updated for actionId: " + actionId);
            }
        } catch (Exception e) {
            logger.info("Error in Update SMS status" + e);
        }
        return status;
    }


    @Override
    @Transactional
    public boolean updateContactDetail(String campaignId, String contactNo, String actionId, String callStatus) {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "UPDATE ivx.contact_det set call_status=:callStatus,rec_upt_date=getdate() where actionId =:actionId  AND TenantId = :tenantId and customer_mobile_number=:contactNo and campaign_id=:campaignId");
            queryObj.setParameter("callStatus", callStatus);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("contactNo", contactNo);
            queryObj.setParameter("campaignId", campaignId);
            if (queryObj.executeUpdate() > 0) {
                isUpdated = true;
            } else {
                isUpdated = false;
            }
        } catch (Exception e) {
            logger.error("Error on updateContactDetail " + e.getMessage());
        }
        return isUpdated;
    }


    @Override
    @Transactional
    public synchronized boolean updateDynContactDetail(String campaignId, String contactNo, String actionId, String callStatus, String uniqueID) {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "UPDATE ivx.contact_det_new_1 set call_status=:callStatus,uniqueID=:uniqueID,rec_upt_date=getdate() where actionId =:actionId  AND TenantId = :tenantId and customer_mobile_number=:contactNo and campaign_id=:campaignId");
            queryObj.setParameter("callStatus", callStatus);
            queryObj.setParameter("uniqueID", uniqueID);
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("contactNo", contactNo);
            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("tenantId", tenantId);

            if (queryObj.executeUpdate() > 0) {
                isUpdated = true;
            } else {
                isUpdated = false;
            }
        } catch (Exception e) {
            logger.error("Error on updateContactDetail " + e.getMessage());
        }
        return isUpdated;
    }

    @Override
    @Transactional
    public synchronized boolean updateDynContactDetail_T(String campaignId, String tenantId, String contactNo, String actionId, String callStatus, String uniqueID) {
        boolean isUpdated = false;
//        String tenantId = campaignDetRequest.getTenantId();


        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "UPDATE ivx.contact_det_new_1 set call_status=:callStatus,uniqueID=:uniqueID,rec_upt_date=getdate() where actionId =:actionId  AND TenantId = :tenantId and customer_mobile_number=:contactNo and campaign_id=:campaignId");
            queryObj.setParameter("callStatus", callStatus);
            queryObj.setParameter("uniqueID", uniqueID);
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("contactNo", contactNo);
            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("tenantId", tenantId);

            if (queryObj.executeUpdate() > 0) {
                isUpdated = true;
            } else {
                isUpdated = false;
            }
        } catch (Exception e) {
            logger.error("Error on updateContactDetail " + e.getMessage());
        }
        return isUpdated;
    }


    @Transactional
    public synchronized boolean updateContactDetailToNOANSWER(String actionId, String retryCount, String tenantId, String uniqueId) {
        boolean isUpdated = false;

        // Update contact_det_new_1
        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "UPDATE ivx.contact_det_new_1 " +
                            "SET call_status = :callStatus, rec_upt_date = getdate(), call_retry_count = :retryCount " +
                            "WHERE actionId = :actionId AND TenantId = :tenantId"
            );
            queryObj.setParameter("callStatus", "NO ANSWER");
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("retryCount", retryCount);
            queryObj.setParameter("tenantId", tenantId);

            if (queryObj.executeUpdate() > 0) {
                isUpdated = true;
            }

        } catch (Exception e) {
            logger.error("Error updating contact_det_new_1: {}", e.getMessage());
        }

        logger.info("On updateContactDetail To NO ANSWER actionId {} , retryCount {} , tenantId {} , uniqueId {} ", actionId,
        retryCount,tenantId,uniqueId
        );

        try {
            Query queryCDRObj = firstEntityManager.createNativeQuery(
                    "UPDATE ivx.call_detail_report " +
                            "SET call_status = :callStatus " +
                            "WHERE action_id = :actionId AND uniqueid = :uniqueId AND TenantId = :tenantId"
            );
            queryCDRObj.setParameter("callStatus", "NO ANSWER");
            queryCDRObj.setParameter("actionId", actionId);
            queryCDRObj.setParameter("uniqueId", uniqueId);
            queryCDRObj.setParameter("tenantId", tenantId);

            if (queryCDRObj.executeUpdate() > 0) {
                isUpdated = true;
            }
        } catch (Exception e) {
            logger.error("Error updating call_detail_report: {}", e.getMessage());
        }
        return isUpdated;
    }

    @Transactional
    public synchronized int getinProgressCallCount(String campaignId) {
        int count = 0;
        String tenantId = TenantContext.getTenantId();

        try {
            // Note the typo fixes in the query and method name.
            Query queryObj = firstEntityManager.createNativeQuery(
                    "SELECT COUNT(*) FROM ivx.contact_det_new_1 WHERE call_status = :callStatus AND campaign_id = :campaignId AND TenantId = :tenantId ");
            // Fixed parameter name to match the query placeholder.
            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("callStatus", "InProgress");
            queryObj.setParameter("tenantId", tenantId);

            Object result = queryObj.getSingleResult();
            count = Integer.parseInt(result.toString());
        } catch (Exception e) {
            logger.error("Error on getInProgressCallCount: " + e.getMessage(), e);
            return 0;
        }
        return count;
    }

    @Transactional
    public synchronized int getinProgressCallCount_T(String campaignId, String tenantId) {
        int count = 0;
//        String tenantId = campaignDetRequest.getTenantId();


        try {
            // Note the typo fixes in the query and method name.
            Query queryObj = firstEntityManager.createNativeQuery(
                    "SELECT COUNT(*) FROM ivx.contact_det_new_1 WHERE call_status = :callStatus AND campaign_id = :campaignId AND TenantId = :tenantId ");
            // Fixed parameter name to match the query placeholder.
            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("callStatus", "InProgress");
            queryObj.setParameter("tenantId", tenantId);

            Object result = queryObj.getSingleResult();
            count = Integer.parseInt(result.toString());
        } catch (Exception e) {
            logger.error("Error on getInProgressCallCount: " + e.getMessage(), e);
            return 0;
        }
        return count;
    }


    @Override
    @Transactional
    public boolean checkContactIsHangUp(String actionId, String phone) {
        boolean isHangUp = false;
        int count = 0;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "SELECT COUNT(*) FROM ivx.active_contact_det WHERE calluid = :contactId AND connectedlinenum = :customerMobileNumber AND TenantId = :tenantId ");
            queryObj.setParameter("contactId", actionId);
            queryObj.setParameter("customerMobileNumber", phone);
            queryObj.setParameter("tenantId", tenantId);

            Object result = queryObj.getSingleResult();
            count = Integer.parseInt(result.toString());// Safe cast to Number then get int value
            if (count > 0) {
                isHangUp = true;
            } else {
                isHangUp = false;
            }
        } catch (Exception e) {
            logger.error("Error on checkContactIsHangUp: " + e.getMessage(), e);
            isHangUp = false;
        }
        return isHangUp;
    }


    @Override
    @Transactional
    public boolean updateNTCStatus(String campaign_id) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_NTC_STATUS);
            // queryObj.setParameter("SMS_Triggered", "YES");
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            int insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                // Query queryObjs =
                // firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_NTC_STATUS_IN_RETRY_DET);
                // queryObj.setParameter("campaign_id", campaign_id);
                // queryObjs.executeUpdate();
                logger.info("NTC status Update successful for the campaign id " + campaign_id);
                status = true;
            } else {
                logger.info("NTC status Update failed for thr campaign id: " + campaign_id);
            }
        } catch (Exception e) {
            logger.info("Error in Update updateNTC status" + e);
        }
        return status;
    }

    @Override
    public boolean updateNTCStatusbyActionId(String actionid) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_NTC_STATUS_BY_ACTIONID);
            // queryObj.setParameter("SMS_Triggered", "YES");
            queryObj.setParameter("actionId", actionid);
            queryObj.setParameter("tenantId", tenantId);

            int insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                logger.info("NTC status Update successful for thr actionid" + actionid);
                status = true;
            } else {
                logger.info("NTC status Update failed for thr actionid: " + actionid);
            }
        } catch (Exception e) {
            logger.info("Error in Update updateNTC status" + e);
        }
        return status;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<Object[]> makeInprogressintoNoAnswer(String campaignId) {
        boolean status = false;
        List<Object[]> resultList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            // Prepare and execute the select query
            Query selectQuery = firstEntityManager.createNativeQuery(CampaignQueryConstant.INPROGRESS_LIST);
            selectQuery.setParameter("campaign_id", campaignId);
            selectQuery.setParameter("tenantId", tenantId);

            resultList = selectQuery.getResultList(); // 4
            if (!resultList.isEmpty()) {
                for (Object[] result : resultList) {
                    logger.info("InProgress status data : " + Arrays.toString(result));
                }
                logger.info("Data retrieval successful for the campaignId " + campaignId);
            } else {
                logger.info("No InProgress Status found for the campaignId: " + campaignId);
            }
        } catch (Exception e) {
            logger.error("Error in retrieving Inprogress list", e);
        }
        return resultList;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public List<Object[]> makeInprogressintoNoAnswer_T(String campaignId, String tenantId) {
        boolean status = false;
        List<Object[]> resultList = new ArrayList<>();
//        String tenantId = campaignDetRequest.getTenantId();

        try {
            // Prepare and execute the select query
            Query selectQuery = firstEntityManager.createNativeQuery(CampaignQueryConstant.INPROGRESS_LIST);
            selectQuery.setParameter("campaign_id", campaignId);
            selectQuery.setParameter("tenantId", tenantId);

            resultList = selectQuery.getResultList(); // 4
            if (!resultList.isEmpty()) {
                for (Object[] result : resultList) {
                    logger.info("InProgress status data : " + Arrays.toString(result));
                }
                logger.info("Data retrieval successful for the campaignId " + campaignId);
            } else {
                logger.info("No InProgress Status found for the campaignId: " + campaignId);
            }
        } catch (Exception e) {
            logger.error("Error in retrieving Inprogress list", e);
        }
        return resultList;
    }

    @Transactional
    public boolean updateNTCStatusinRetryDet(String campaign_id) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_NTC_STATUS_IN_RETRY_DET);
            // queryObj.setParameter("SMS_Triggered", "YES");
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            int insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                logger.info("NTC status Update successful for thr campaignId" + campaign_id);
                status = true;
            } else {
                logger.info("NTC status Update failed for thr campaignId: " + campaign_id);
            }
        } catch (Exception e) {
            logger.info("Error in Update updateNTC status" + e);
            status = false;
        }
        return status;
    }


    @Override
    @Transactional
    public synchronized boolean saveRetryDetails(RetryDetailsDet retryDetailsDet, String campaignId, String actionID) {
        boolean isUpdated = false;
        String tenantId = retryDetailsDet.getTenantId();

        try {
            int campRetry = getCampRetryCount(campaignId, tenantId) + 1;
            int contactRetry = Integer.parseInt(retryDetailsDet.getRetryCount());
            logger.info("Campaign Retry : {} and Contact Retry Count : {} Action Id : {} ", campRetry, contactRetry,
                    actionID);

            if (contactRetry == campRetry) {
                contactRetry = campRetry;
            } else if (contactRetry == 0 && contactRetry < campRetry) {
                contactRetry = 1;
            } else if (contactRetry == 1 && contactRetry < campRetry) {
                contactRetry = 2;
            } else if (contactRetry == 2 && contactRetry < campRetry) {
                contactRetry = 3;
            } else if (contactRetry == 3 && contactRetry < campRetry) {
                contactRetry = 4;
            } else if (contactRetry == 4 && contactRetry < campRetry) {
                contactRetry = 5;
            } else if (contactRetry == 5 && contactRetry < campRetry) {
                contactRetry = 6;
            } else if (contactRetry == 6 && contactRetry < campRetry) {
                contactRetry = 7;
            }

            Query queryObjRetry = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CALL_RETRY_DET);
            queryObjRetry.setParameter("campaign_id", campaignId);
            queryObjRetry.setParameter("contactId", retryDetailsDet.getContactId());
            queryObjRetry.setParameter("callStatus", "NO ANSWER");
            queryObjRetry.setParameter("callDuration", retryDetailsDet.getCallDuration());
            queryObjRetry.setParameter("retryCount", String.valueOf(contactRetry));
            queryObjRetry.setParameter("contact_number", retryDetailsDet.getPhoneno());
            queryObjRetry.setParameter("actionId", actionID);
            queryObjRetry.setParameter("uniqueId", retryDetailsDet.getUniqueId());
            queryObjRetry.setParameter("tenantId", tenantId);

            if (queryObjRetry.executeUpdate() > 0) {
                if (updateContactDetailToNOANSWER(actionID, String.valueOf(contactRetry),tenantId,retryDetailsDet.getUniqueId())) {
                    logger.info(" Updated In Progress Into No Answer, actionId : " + actionID);
                }
                isUpdated = true;
            }
        } catch (NumberFormatException e) {
            logger.error("Error parsing retry count: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            logger.error("Error occurring while updating data in call retry det for in progress: {}", e.getMessage());
            return false;
        }
        return isUpdated;
    }

    @Transactional
    public Timestamp getRTCampaignStartDate(String campaign_id, String tenantId) {
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "SELECT TOP 1 rec_add_dt FROM ivx.call_retry_det WHERE campaign_id = :campaign_id AND campaign_stopstatus != 'NTC' AND TenantId = :tenantId  ORDER BY rec_add_dt ASC");
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);
            Object responseLang = queryObj.getSingleResult();
            if (responseLang != null) {
                logger.info("responseLang : " + responseLang);
                return (Timestamp) responseLang;
            } else {
                logger.info("No result found for the query.");
                return null;
            }
        } catch (NoResultException e) {
//            System.out.println("No result found for the query.");
            logger.error("error on getRTCampaignStartDate : " + e.getMessage());
        } catch (PersistenceException e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::getRTCampaignStartDate: " + str.toString());
            e.printStackTrace(); // Print stack trace for debugging
        }
        return null;
    }

    @Override
    @Transactional
    public List<SurveyContactDetDto> getContactDetRetry(String campaignId, String retryCount) {
        List<Object[]> resultList;
        List<SurveyContactDetDto> contactDetDtoRetry = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CONTACT_DET_RETRY);
            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("tenantId", tenantId);
            queryObj.setParameter("retryCount", retryCount);
            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    SurveyContactDetDto surveyConDto = new SurveyContactDetDto();
                    surveyConDto.setMainSkillset(String.valueOf(obj[0]));
                    surveyConDto.setPhone(String.valueOf(obj[1]));
                    surveyConDto.setActionId(String.valueOf(obj[2]));
                    surveyConDto.setSurvey_Lang(String.valueOf(obj[3]));
                    surveyConDto.setSubSkillset(String.valueOf(obj[4]));
                    surveyConDto.setCall_status(String.valueOf(obj[5]));
                    surveyConDto.setRec_update_time(String.valueOf(obj[6]));
                    try {
                        surveyConDto.setRetryCount(String.valueOf(obj[7]));
                    } catch (Exception e) {
                        surveyConDto.setRetryCount("0");
                    }
                    surveyConDto.setLastFourDigits(String.valueOf(obj[8]));
                    surveyConDto.setTotalDue(String.valueOf(obj[9]));
                    surveyConDto.setMinPayment(String.valueOf(obj[10]));
                    surveyConDto.setDueDate(String.valueOf(obj[11]));
                    contactDetDtoRetry.add(surveyConDto);
                }
            }

        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getContactDet" + e);
            return contactDetDtoRetry;
        }
        return contactDetDtoRetry;
    }


    @Override
    @Transactional
    public List<Object[]> getSmswebReportDet(String actionId) {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SMS_WEB_REPORT);
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            logger.info("resultList :" + resultList);
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getSmswebReportDet" + e);
            return resultList;
        }
        return resultList;
    }


    @Override
    @Transactional
    public boolean updateAgentDynamicContact(String actionId, String agent_userid, String campaign_id,
                                             String customer_mobile_number) {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            logger.info("Agent ID :" + agent_userid + " action ID :" + actionId + " :: Customer Mobile Number :"
                    + customer_mobile_number + " :: Campaign ID :" + campaign_id);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_DYANMIC_CONTACT_DET_CT);
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("customer_mobile_number", customer_mobile_number);
            queryObj.setParameter("agent_userid", agent_userid);
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Agent Id for Dynamic Contact Details for the action ID " + actionId);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Update Agent id in Dynamic Contact " + str.toString());
            throw e;
        }
        return updateStatus;
    }
    

    @Override
    @Transactional
    public boolean updateAgentDynamicContactsBatch(List<DynamicContactDetDto> contactList) {
        boolean updateStatus = false;
        String tenantId = TenantContext.getTenantId();

        if (contactList == null || contactList.isEmpty()) {
            logger.info("No contacts to update.");
            return false;
        }
        long startTime = System.currentTimeMillis();
        logger.info("Bulk assisgn agent start time: {}", startTime);

        try {
            logger.info("Batch update start for Agent ID in Dynamic Contact Details.");

            String sql = CampaignQueryConstant.UPDATE_BATCH_DYANMIC_CONTACT_DET_CT;  // Your batch update query

            // Preparing batch parameters
            List<Map<String, Object>> batchParams = new ArrayList<>();
            for (DynamicContactDetDto contact : contactList) {
                Map<String, Object> params = new HashMap<>();
                params.put("actionId", contact.getActionId());
                params.put("customer_mobile_number", contact.getCustomerMobileNumber());
                params.put("agent_userid", contact.getAgent_userid());
                params.put("campaign_id", contact.getCampaignId());
                params.put("tenantId", tenantId);

                batchParams.add(params);
            }

            // Execute the batch update using NamedParameterJdbcTemplate
            namedParameterJdbcTemplate.batchUpdate(sql, batchParams.toArray(new Map[0]));
            long endtime = System.currentTimeMillis();
            logger.info("Bulk assisgn agent start time: {}", endtime);
            logger.info("Total bulk assisgn execution time: {} ms", (endtime - startTime));
            updateStatus = true;
            logger.info("Successfully updated Agent IDs for Dynamic Contact Details for " + contactList.size() + " records.");
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl:: Batch update for Agent ID in Dynamic Contact " + str.toString());
            throw e;
        }

        return updateStatus;
    }


    @Override
    public Map<String, List<DynamicContactDetDto>> getcampBasedAssignedContactDetail(Map<String, String> mapDynamicFields, String campaign_id) {
        return null;
    }


    @Override
    public boolean updateAssignedAgentDynamicContact(String actionId, String agent_userid, String campaign_id,
                                                     String customer_mobile_number) {
        boolean updateStatus;
        String tenantId = TenantContext.getTenantId();

        try {
            logger.info("Agent ID :" + agent_userid + " action ID :" + actionId + " :: Customer Mobile Number :"
                    + customer_mobile_number + " :: Campaign ID :" + campaign_id);
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.UPDATE_ASSIGNED_DYANMIC_CONTACT_DET_CT);
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("customer_mobile_number", customer_mobile_number);
            queryObj.setParameter("agent_userid", agent_userid);
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Agent Id for Dynamic Contact Details for the action ID " + actionId);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Update Agent id in Dynamic Contact " + str.toString());
            throw e;
        }
        return updateStatus;
    }

    /*
     * @Override public List<DynamicContactDetDto>
     * getPreviewAgentBasedContactDetail(Map<String,String> mapDynamicFields,String
     * agentId) { List<Object[]> resultList; List<DynamicContactDetDto>
     * campaignDetlist = new ArrayList<>(); try { // Query queryObj =
     * firstEntityManager.createNativeQuery(CampaignQueryConstant.
     * GET_SURVEY_CONTACT_DET); Query queryObj =
     * firstEntityManager.createNativeQuery(CampaignQueryConstant.
     * GET_AGENT_BASED_CONTACT_DET); // queryObj.setParameter("campaign_id",
     * campaign_id); queryObj.setParameter("agent_userid", agentId);
     * //logger.info("result list ::: "+ campaign_id + "  "+ agent_userid);
     * //queryObj.executeUpdate(); resultList = queryObj.getResultList();
     * logger.info("Result list "+ resultList); if (resultList != null &&
     * !resultList.isEmpty()) { String preVal = ""; for (Object[] obj : resultList)
     * { DynamicContactDetDto surveyConDto=new DynamicContactDetDto();
     * surveyConDto.setCampaignId(String.valueOf(obj[0]));
     * surveyConDto.setCampaignName(String.valueOf(obj[1]));
     * surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
     * surveyConDto.setAgent_userid(String.valueOf(obj[3]));
     *
     * // surveyConDto.setCampaignId(preVal); Map<String,String> dynField=new
     * LinkedHashMap<>();
     *
     * int i=1; for(int j=3;j<=j+mapDynamicFields.size();j++) { String
     * key=mapDynamicFields.get("reserve_"+i); i++; String value=(String) obj[j];
     * dynField.put(key, value); }
     *
     * for (int i = 1; i <= mapDynamicFields.size(); i++) { String key =
     * mapDynamicFields.get("reserve_" + i); String value = (String) obj[i + 3];
     * dynField.put(key, value); } surveyConDto.setMapDynamicFields(dynField);
     * campaignDetlist.add(surveyConDto); } } else {
     * logger.info("result list is empty "); } } catch (Exception e) { logger.
     * error("Error occured in CampaignDaoImpl::getAsssignedContactAgentDetail" +
     * e); return campaignDetlist; } return campaignDetlist; }
     */

    @Override
    @Transactional
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    public List<DynamicContactDetDto> getPreviewAgentBasedContactDetail(Map<String, String> mapDynamicFields,
                                                                        String agent_userid, List<String> listApplicableCamp) {
        List<Object[]> resultList;
        List<DynamicContactDetDto> campaignDetlist = new ArrayList<>();
        List<String> dynKeys;
        Map<String, String> dynField;
        String tenantId = TenantContext.getTenantId();


        try {
            StringBuilder queryBuilder = new StringBuilder();
            queryBuilder.append(CampaignQueryConstant.GET_AGENT_BASED_CONTACT_DET);
            for (int i = 0; i < listApplicableCamp.size(); i++) {
                queryBuilder.append("'");
                queryBuilder.append(listApplicableCamp.get(i));
                queryBuilder.append("'");
                if (i < listApplicableCamp.size() - 1) {
                    queryBuilder.append(",");
                }
            }
            queryBuilder.append(")");
            logger.info("Query : " + queryBuilder.toString());
            Query queryObj = firstEntityManager.createNativeQuery(queryBuilder.toString());
            queryObj.setParameter("tenantId", tenantId);


            queryObj.setParameter("agent_userid", agent_userid);
            resultList = queryObj.getResultList();
            logger.info("Result list " + resultList);
            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                    surveyConDto.setCampaignId(String.valueOf(obj[0]));
                    surveyConDto.setCampaignName(String.valueOf(obj[1]));
                    surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                    surveyConDto.setAgent_userid(String.valueOf(obj[3]));
                    surveyConDto.setActionId(String.valueOf(obj[4]));
                    surveyConDto.setCallStatus(String.valueOf(obj[5]));
                    surveyConDto.setDisposition(String.valueOf(obj[6]));
                    surveyConDto.setOuterCallerId(String.valueOf(obj[7]));
                    dynKeys = new ArrayList<>();
                    dynField = new LinkedHashMap<>();
                    for (int i = 1; i <= mapDynamicFields.size(); i++) {
                        String key = mapDynamicFields.get("reserve_" + i);
                        String value = (String) obj[i + 7];
                        dynField.put(key, value);
                        logger.info("Key : " + key + "val : " + value);
                        dynKeys.add(key);
                    }


                    surveyConDto.setMapDynamicFields(dynField);
                    surveyConDto.setDynamickeyList(dynKeys);

//                    surveyConDto.setCampaignLiveStatus(campaignLiveStatus);
//                    surveyConDto.setCampaignLiveStatus();
                    campaignDetlist.add(surveyConDto);
//                    logger.info("list :: " + dynField);


                }
            } else {
                logger.info("result list is empty ");
            }
        } catch (Exception e) {
            dynKeys = null;
            dynField = null;
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::getPreviewAgentBasedContactDetail: " + str.toString());
        }
        return campaignDetlist;
    }

    @Override
    @Transactional
    public List<Object> getAgentBasedCampaginIDs(String agent_userid) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AGENTBASED_CAMPAIGNIDS);
            queryObj.setParameter("agent_userid", agent_userid);
            queryObj.setParameter("tenantId", tenantId);

            return queryObj.getResultList();


        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getUserGroupDetails", e);
        }
        return null;
    }

    @Override
    @Transactional
    public List<Object[]> getCampaignStartEndDate(String campaign_id) {
        String campaignEndDate = null;
        String formattedTime = null;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        List<Object[]> resultList = null;
        Date date = null;
        Time time = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_START_AND_END_DATE);
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: getCampaignEndName" + e);
        }
        return resultList;
    }


    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    @Transactional
    public List<DynamicContactDetDto> getAgentBasedContactDetailswithStatus(
            Map<String, String> mapDynamicFields, String agent_userid) {
        List<Object[]> resultList;
        List<DynamicContactDetDto> contactDetails = new ArrayList<>();
        Map<String, String> dynField;
        String tenantId = TenantContext.getTenantId();

        // Method level declaration
        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AGENT_BASED_CONTACT_STATUS_DET);
            queryObj.setParameter("agent_userid", agent_userid);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            logger.info("Result list: " + resultList);

            for (Object[] obj : resultList) {
                DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                surveyConDto.setCampaignId(String.valueOf(obj[0]));
                surveyConDto.setCampaignName(String.valueOf(obj[1]));
                surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                surveyConDto.setAgent_userid(String.valueOf(obj[3]));
                surveyConDto.setActionId(String.valueOf(obj[4]));
                surveyConDto.setCallStatus(String.valueOf(obj[5]));

                dynField = new LinkedHashMap<>();

                for (int i = 1; i <= mapDynamicFields.size(); i++) {
                    String key = mapDynamicFields.get("reserve_" + i);
                    String value = (String) obj[i + 5];
                    dynField.put(key, value);
                    logger.debug("Adding key: " + key + ", value: " + value); // Log the dynamic fields
                }

                surveyConDto.setMapDynamicFields(dynField);
                contactDetails.add(surveyConDto);
            }
        } catch (Exception e) {
            dynField = null;
            logger.error("Error occurred in CampaignDaoImpl::getAgentBasedContactDetailwithStatus" + e);
        }
        return contactDetails;
    }

    @SuppressWarnings("unchecked")
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    @Transactional
    public List<DynamicContactDetDto> getSupervisorAgentContactDetail(Map<String, String> mapDynamicFields,
                                                                      String supervisor) {
        List<DynamicContactDetDto> supervisorContactDetails = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ASSIGNED_AGENT_BASED_ON_SUPERVISOR);
            queryObj.setParameter("Supervisor", supervisor);
            queryObj.setParameter("tenantId", tenantId);

            List<Object> resultList = queryObj.getResultList();

            for (Object obj : resultList) {
                String agent_userid = (String) obj;
                List<DynamicContactDetDto> agentContactDetails = getAgentBasedContactDetailswithStatus(mapDynamicFields, agent_userid);
                supervisorContactDetails.addAll(agentContactDetails);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::getSupervisorAgentContactDet" + str.toString());
        }
        return supervisorContactDetails;
    }

    @Override
    @Transactional
    public List<VdnQueue> getVdnQueueIdList() {
        List<VdnQueue> vdnQueues = new ArrayList<>();
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SKILLSET_QUEUEID);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            for (Object[] obj : resultList) {
                VdnQueue vdnQueue = new VdnQueue();
                vdnQueue.setSkillName(String.valueOf(obj[0]));
                vdnQueue.setVdnQueueId(String.valueOf(obj[1]));
                vdnQueues.add(vdnQueue);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::getVdnQueueIdList" + str.toString());
        }
        return vdnQueues;
    }

    @SuppressWarnings("unchecked")
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public Map<String, List<DynamicContactDetDto>> getSupervisorAgentContactDet(Map<String, String> mapDynamicFields,
                                                                                String agent_userid) {
        Map<String, List<DynamicContactDetDto>> supervisorContactDetails = new LinkedHashMap<>();
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ASSIGNED_AGENT_BASED_ON_SUPERVISOR);
            queryObj.setParameter("Supervisor", agent_userid);
            queryObj.setParameter("tenantId", tenantId);

            List<Object> resultList = queryObj.getResultList();

            for (Object obj : resultList) {
                String agentuserid = (String) obj;
                logger.info("assigned agent for the supervisor " + agent_userid + "::" + agentuserid);
                List<DynamicContactDetDto> agentContactDetails = getAgentBasedContactDetailswithStatus(mapDynamicFields, agentuserid);
                supervisorContactDetails.put(agent_userid, agentContactDetails);
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            supervisorContactDetails.clear();
            supervisorContactDetails = null;
            logger.error("Error occurred in CampaignDaoImpl::getSupervisorAgentContactDet" + str.toString());
        }
        return supervisorContactDetails;
    }

    public Map<String, List<DynamicContactDetDto>> getAgentBasedContactDetailwithStatus(
            Map<String, String> mapDynamicFields, String agent_userid) {
        List<Object[]> resultList;
        Map<String, List<DynamicContactDetDto>> mapCampBasedAgCont = new LinkedHashMap<>();
        Map<String, String> dynField;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AGENT_BASED_CONTACT_STATUS_DET);
            queryObj.setParameter("agent_userid", agent_userid);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            logger.info("Result list: " + resultList);

            List<DynamicContactDetDto> contactDetails = new ArrayList<>();
            for (Object[] obj : resultList) {
                DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                surveyConDto.setCampaignId(String.valueOf(obj[0]));
                surveyConDto.setCampaignName(String.valueOf(obj[1]));
                surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                surveyConDto.setAgent_userid(String.valueOf(obj[3]));
                String agentId = String.valueOf(obj[3]);
                surveyConDto.setActionId(String.valueOf(obj[4]));
                surveyConDto.setCallStatus(String.valueOf(obj[5]));
                surveyConDto.setDisposition(String.valueOf(obj[6]));
                dynField = new LinkedHashMap<>();
                List<String> dynKeys = new ArrayList<>();
                for (int i = 1; i <= mapDynamicFields.size(); i++) {
                    String key = mapDynamicFields.get("reserve_" + i);
                    String value = (String) obj[i + 6];
                    dynField.put(key, value);
                    dynKeys.add(key);
                }
                surveyConDto.setMapDynamicFields(dynField);
                surveyConDto.setDynamickeyList(dynKeys);
                //                campaignDetlist.add(surveyConDto);
//                logger.info("list :: " + dynField);
                mapCampBasedAgCont.computeIfAbsent(agentId, k -> new ArrayList<>()).add(surveyConDto);
                //   mapCampBasedAgCont.put(agent_userid, contactDetails);
            }
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getAgentBasedContactDetailwithStatus" + e);
        }
        return mapCampBasedAgCont;
    }

    @Override
    public boolean updateQueueMemberEvent(QueueMemberStatusEvent event) {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId();

        try {
            String extn = event.getName();
            Integer intStatus = event.getStatus();
            String queue = event.getQueue();
            Integer loginTime = event.getLogintime();
            //13/07
            Integer isAgentAvail = isAgentAvailable(extn, queue);
            if (isAgentAvail > 0) {
                logger.info("Agent ID :" + extn + " is already available, Hence updating the status as " + intStatus);
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_AGENT_DET);
//                queryObj.setParameter("agentID", extn);
                queryObj.setParameter("agent_status", intStatus);
                queryObj.setParameter("queue_name", queue);
                queryObj.setParameter("loginTime", loginTime);
                queryObj.setParameter("tenantId", tenantId);

                queryObj.executeUpdate();
                isUpdated = true;
            } else {
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_QUEUE_AGENT_DET);
                queryObj.setParameter("agentID", extn);
                queryObj.setParameter("agent_status", intStatus);
                queryObj.setParameter("queue_name", queue);
                queryObj.setParameter("loginTime", loginTime);
                queryObj.setParameter("tenantId", tenantId);

                queryObj.executeUpdate();
                isUpdated = true;
            }
            logger.info("Extn :" + extn + " :: status :" + intStatus + " :: Queue " + queue);
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::" + e);
        }
        return isUpdated;
    }


    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    @Transactional
    public Integer isAgentAvailable(String agentId, String queue) {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_QUEUE_AGENT_DET);
            queryObj.setParameter("agentID", agentId);
            queryObj.setParameter("queue_name", queue);
//            queryObj.setParameter("tenantId", tenantId);

            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignId" + e);
            return 0;
        }
        return maxVal;
    }

    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    @Transactional
    public String getAvailAgentFromQueue(String queue) {
        String agentId = null;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AVAIL_AGENT_FROM_QUEUE);
            queryObj.setParameter("queue", queue);
//            queryObj.setParameter("tenantId", tenantId);

            Object[] result = (Object[]) queryObj.getSingleResult();
            agentId = (String) result[0];
            String stateInterface = (String) result[1];
            logger.info("Agent ID: " + agentId + ", State Interface: " + stateInterface);
            if (stateInterface != null && stateInterface.startsWith("PJSIP/")) {
                agentId = stateInterface.substring(6);
            }
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getAvailAgentFromQueue: " + e.getMessage());
        }
        return agentId;
    }

    @Override
    public Integer getAgentAvailableCount(String queue) {
        return null;
    }

    @Override
    @Transactional
    public String getAvailAgentFromQueueProgressive(String queue) {
        String agentId = null;
        String stateInterface = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AVAIL_AGENT_FROM_QUEUE_PROGRESSIVE);
            queryObj.setParameter("queue", queue);
            queryObj.setParameter("tenantId", tenantId);

            Object[] result = (Object[]) queryObj.getSingleResult();
            agentId = (String) result[0];
            stateInterface = (String) result[1];
            /*
             * logger.info("Agent ID: " + agentId + ", State Interface: " + stateInterface);
             * if (stateInterface != null && stateInterface.startsWith("PJSIP/")) { agentId
             * = stateInterface.substring(6); }
             */
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getAvailAgentFromQueue for progressive: " + e.getMessage());
        }
        return stateInterface;
    }

    @Override
    @Transactional
    public String getAvailAgentFromQueueProgressiveScheduled(String queue) {
        String agentId = null;
        String stateInterface = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AVAIL_AGENT_FROM_QUEUE_PROGRESSIVE_SCHEDULED);
            queryObj.setParameter("tenantId", tenantId);

            Object[] result = (Object[]) queryObj.getSingleResult();
            agentId = (String) result[0];
            stateInterface = (String) result[1];
            /*
             * logger.info("Agent ID: " + agentId + ", State Interface: " + stateInterface);
             * if (stateInterface != null && stateInterface.startsWith("PJSIP/")) { agentId
             * = stateInterface.substring(6); }
             */
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getAvailAgentFromQueue for call back scheduler: " + e.getMessage());
        }
        return stateInterface;
    }


//    @Override
//    @Transactional
//    public Integer getAgentAvailableCount(String queue) {
//        Integer maxVal;
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_COUNT_AVAIL_AGENT_FROM_QUEUE);
//            queryObj.setParameter("queue", queue);
//            maxVal = (Integer) queryObj.getSingleResult();
//        } catch (Exception e) {
//            logger.error("Error occured in CampaignDaoImpl::getAgentAvailableCount" + e);
//            return 0;
//        }
//
//        return maxVal;
//    }


    @Override
    @Transactional
    public boolean insertQueueAgentDetails(QueueMemberStatusEvent event) throws Exception {
        int insertVal = 0;
        boolean insertionStatus = false;
        String tenantId = TenantContext.getTenantId();

        try {
            String agentId = event.getMemberName();
            Integer intStatus = event.getStatus();
            String Queue = event.getQueue();
            //   Integer loginTime = event.getLogintime();
            Integer isAgentAvail = isAgentAvailable(agentId, Queue);
            if (isAgentAvail > 0) {
                logger.info("Agent ID :" + agentId + " is already available, Hence updating the status as " + intStatus);
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_AGENT_DET);
//                queryObj.setParameter("agentID", agentId);
                queryObj.setParameter("agent_status", intStatus);
                queryObj.setParameter("queue_name", Queue);
                queryObj.setParameter("paused", event.getPaused());
                queryObj.setParameter("pausedreason", event.getPausedreason());
                queryObj.setParameter("tenantId", tenantId);

                String stateinterface = event.getStateinterface();
                if (stateinterface != null && stateinterface.startsWith("PJSIP/")) {
                    stateinterface = stateinterface.substring(6);
                } else {
                    logger.info("Extn is empty");
                }
                queryObj.setParameter("extn", stateinterface);

                //Date loginDateTime = new Date(loginTime * 1000L);
                // queryObj.setParameter("loginTime", loginDateTime, TemporalType.TIMESTAMP);
                // queryObj.setParameter("loginTime", loginTime);
                insertVal = queryObj.executeUpdate();
            } else {
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_QUEUE_AGENT_DET);
                queryObj.setParameter("agentID", agentId);
                queryObj.setParameter("agent_status", intStatus);
                queryObj.setParameter("queue_name", Queue);
                queryObj.setParameter("member", event.getMemberName());
                queryObj.setParameter("interface", event.getInterface());
                queryObj.setParameter("tenantId", tenantId);

                agentId = event.getStateinterface();
                String stateinterface = event.getStateinterface();
                if (stateinterface != null && stateinterface.startsWith("PJSIP/")) {
                    stateinterface = stateinterface.substring(6);
                } else {
                    logger.info("Extn is empty");
                }
                queryObj.setParameter("stateinterface", stateinterface);
                queryObj.setParameter("paused", event.getPaused());
                queryObj.setParameter("pausedreason", event.getPausedreason());


                // Execute the update operation
                insertVal = queryObj.executeUpdate();

                if (insertVal > 0) {
                    insertionStatus = true;
                }
            }

            logger.info("Queue Details Insertion Success");
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insertion Queue Agent Details Status" + str.toString());
        }
        return insertionStatus;
    }

    @Override
    @Transactional
    public boolean insertQueueMemberAddedEvent(QueueMemberAddedEvent event) {
        int insertVal = 0;
        boolean insertionStatus = false;
        String tenantId = TenantContext.getTenantId();

        try {
            String agentId = event.getMemberName();
            Integer intStatus = event.getStatus();
            String Queue = event.getQueue();
            //   Integer loginTime = event.getLogintime();
            Integer isAgentAvail = isAgentAvailable(agentId, Queue);
            if (isAgentAvail > 0) {
                logger.info("Agent ID :" + agentId + " is already available, Hence updating the status as " + intStatus);
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_AGENT_DET);
                queryObj.setParameter("tenantId", tenantId);


                //"update ivx.queue_agent_status_det set agent_status=:agent_status,rec_upt_date=GETDATE(),paused=:paused,pausedreason=:pausedreason where stateinterface=:extn and queue_name=:queue_name";
                //                queryObj.setParameter("agentID", agentId);
                queryObj.setParameter("agent_status", intStatus);
                queryObj.setParameter("queue_name", Queue);
                queryObj.setParameter("paused", event.getPaused());
                queryObj.setParameter("pausedreason", event.getPausedReason());
                String stateinterface = event.getStateinterface();
                if (stateinterface != null && stateinterface.startsWith("PJSIP/")) {
                    stateinterface = stateinterface.substring(6);
                } else {
                    logger.info("Extn is empty");
                }
                queryObj.setParameter("extn", stateinterface);

                //Date loginDateTime = new Date(loginTime * 1000L);
                // queryObj.setParameter("loginTime", loginDateTime, TemporalType.TIMESTAMP);
                // queryObj.setParameter("loginTime", loginTime);
                insertVal = queryObj.executeUpdate();
            } else {
                //insert into ivx.queue_agent_status_det (agentID, agent_status, queue_name, rec_upt_date, MemberName, interface, stateinterface,paused, pausedreason)
                // (:agentID, :agent_status, :queue_name, current_timestamp, :member, :interface, :stateinterface, :paused, :pausedreason)";
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_QUEUE_AGENT_DET);
                queryObj.setParameter("tenantId", tenantId);

                queryObj.setParameter("agentID", agentId);
                queryObj.setParameter("agent_status", intStatus);
                queryObj.setParameter("queue_name", Queue);
                queryObj.setParameter("member", event.getMemberName());
                queryObj.setParameter("interface", event.getInterface());
                agentId = event.getStateinterface();
                String stateinterface = event.getStateinterface();
                if (stateinterface != null && stateinterface.startsWith("PJSIP/")) {
                    stateinterface = stateinterface.substring(6);
                } else {
                    logger.info("Extn is empty");
                }
                queryObj.setParameter("stateinterface", stateinterface);
                queryObj.setParameter("paused", event.getPaused());
                queryObj.setParameter("pausedreason", event.getPausedReason());


                // Execute the update operation
                insertVal = queryObj.executeUpdate();

                if (insertVal > 0) {
                    insertionStatus = true;
                }
            }

            logger.info("Queue Details Insertion Success");
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insertion Queue Agent Details Status" + str.toString());
        }
        return insertionStatus;
    }


    @Override
    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    @Transactional
    public List<DynamicContactDetDto> getDynContactDetRetry(Map<String, String> mapDynamicFields, String campaignId, String retryCount) {

        List<Object[]> resultList;
        List<DynamicContactDetDto> campaignDetlist = new ArrayList<>();
        Map<String, String> dynField;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DYANMIC_CONTACT_RETRY);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("retryCount", retryCount);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                for (Object[] obj : resultList) {

                    DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                    surveyConDto.setCampaignId(String.valueOf(obj[0]));
                    surveyConDto.setCampaignName(String.valueOf(obj[1]));
                    surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                    surveyConDto.setActionId(String.valueOf(obj[3]));
                    surveyConDto.setAgent_userid(String.valueOf(obj[4]));
                    surveyConDto.setCallStatus(String.valueOf(obj[5]));
                    surveyConDto.setCallRetryCount(String.valueOf(obj[6]));
                    surveyConDto.setLanguage(String.valueOf(obj[7]));
                    surveyConDto.setUpdatedDate(String.valueOf(obj[8]));
                    surveyConDto.setOuterCallerId(String.valueOf(obj[9]));
                    // surveyConDto.setCampaignId(preVal);
                    dynField = new LinkedHashMap<>();

                    for (int i = 1; i <= mapDynamicFields.size(); i++) {
                        String key = mapDynamicFields.get("reserve_" + i);
                        String value = (String) obj[i + 9];
                        dynField.put(key, value);
                    }
                    // surveyConDto.setMapDynamicFields(dynField);
                    surveyConDto.setMapDynamicFields(dynField);
                    campaignDetlist.add(surveyConDto);
//                    logger.info("list :: " + dynField);
                    // logger.info("TO DELETE --- Campaign Survey Contact Map:" + campaignDetMap);
                }
            }
        } catch (Exception e) {
            dynField = null;
            logger.error("Error occured in CampaignDaoImpl::getSurveyContactDet" + e);
            return campaignDetlist;
        }
        return campaignDetlist;

    }

    @Transactional
    public List<DynamicContactDetDto> getDynContactDetRetry_T(Map<String, String> mapDynamicFields, String campaignId, String tenantId, String retryCount) {

        List<Object[]> resultList;
        List<DynamicContactDetDto> campaignDetlist = new ArrayList<>();
        Map<String, String> dynField;
//        String tenantId = campaignDetRequest.getTenantId();


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DYANMIC_CONTACT_RETRY);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("retryCount", retryCount);

            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                for (Object[] obj : resultList) {

                    DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                    surveyConDto.setCampaignId(String.valueOf(obj[0]));
                    surveyConDto.setCampaignName(String.valueOf(obj[1]));
                    surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                    surveyConDto.setActionId(String.valueOf(obj[3]));
                    surveyConDto.setAgent_userid(String.valueOf(obj[4]));
                    surveyConDto.setCallStatus(String.valueOf(obj[5]));
                    surveyConDto.setCallRetryCount(String.valueOf(obj[6]));
                    surveyConDto.setLanguage(String.valueOf(obj[7]));
                    surveyConDto.setUpdatedDate(String.valueOf(obj[8]));
                    surveyConDto.setOuterCallerId(String.valueOf(obj[9]));
                    // surveyConDto.setCampaignId(preVal);
                    dynField = new LinkedHashMap<>();

                    for (int i = 1; i <= mapDynamicFields.size(); i++) {
                        String key = mapDynamicFields.get("reserve_" + i);
                        String value = (String) obj[i + 9];
                        dynField.put(key, value);
                    }
                    // surveyConDto.setMapDynamicFields(dynField);
                    surveyConDto.setMapDynamicFields(dynField);
                    campaignDetlist.add(surveyConDto);
//                    logger.info("list :: " + dynField);
                    // logger.info("TO DELETE --- Campaign Survey Contact Map:" + campaignDetMap);
                }
            }
        } catch (Exception e) {
            dynField = null;
            logger.error("Error occured in CampaignDaoImpl::getSurveyContactDet" + e);
            return campaignDetlist;
        }
        return campaignDetlist;

    }

    @Override
    @Transactional
    public boolean insertQueuePausedAgentDetails(QueueMemberPauseEvent event) {
        int insertVal = 0;
        boolean insertionStatus = false;
        String tenantId = TenantContext.getTenantId();

        try {
            String stateinterface = event.getStateInterface();
            String extn = "";
            if (stateinterface != null && stateinterface.startsWith("PJSIP/")) {
                extn = stateinterface.substring(6);
            } else {
                logger.info("Extn is empty");
            }
            Integer intStatus = event.getStatus();
            String Queue = event.getQueue();
            //   Integer loginTime = event.getLogintime();
            Integer isAgentAvail = isPausedAgentAvailable(extn, Queue);
            if (isAgentAvail > 0) {
                logger.info("Agent ID :" + extn + " is already available, Hence updating the status as " + intStatus);
                Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_AGENT_DET);
//                queryObj.setParameter("agentID", extn);
                queryObj.setParameter("extn", extn);
                queryObj.setParameter("agent_status", intStatus);
                queryObj.setParameter("queue_name", Queue);
                queryObj.setParameter("paused", event.getPaused());
                queryObj.setParameter("pausedreason", event.getPausedreason());
                queryObj.setParameter("tenantId", tenantId);

                //Date loginDateTime = new Date(loginTime * 1000L);
                // queryObj.setParameter("loginTime", loginDateTime, TemporalType.TIMESTAMP);
                // queryObj.setParameter("loginTime", loginTime);
                insertVal = queryObj.executeUpdate();
            } else {
                logger.info("No data to update the pause event");
            }
            if (insertVal > 0) {
                insertionStatus = true;
            }

            logger.info("Queue paused Details update Success");
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insertion Queue paused Details Status" + str.toString());
        }
        return insertionStatus;
    }

    @Transactional
    public Integer isPausedAgentAvailable(String extn, String queue) {
        Integer maxVal;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_QUEUE_PAUSED_AGENT_DET);
            queryObj.setParameter("extn", extn);
            queryObj.setParameter("queue_name", queue);
            queryObj.setParameter("tenantId", tenantId);

            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignId" + e);
            return 0;
        }
        return maxVal;
    }


    @Retryable(
            value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class},  // Exception to retry on
            maxAttempts = 3,                                      // Number of retry attempts
            backoff = @Backoff(delay = 3000)                      // Backoff delay between retries (1 second)
    )
    @Transactional
    public List<DynamicContactDetDto> getDynContactscheduledList(Map<String, String> mapDynamicFields, String campaignId, String retryCount) {

        List<Object[]> resultList;
        List<DynamicContactDetDto> campaignDetlist = new ArrayList<>();
        Map<String, String> dynField;


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DYANMIC_CONTACT_SCHEDULED);
            queryObj.setParameter("campaignId", campaignId);
//            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("retryCount", retryCount);
//            logger.info("Read ..");
//            queryObj.setLockMode(LockModeType.PESSIMISTIC_WRITE);


            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                for (Object[] obj : resultList) {

                    DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                    surveyConDto.setCampaignId(String.valueOf(obj[0]));
                    surveyConDto.setCampaignName(String.valueOf(obj[1]));
                    surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                    surveyConDto.setActionId(String.valueOf(obj[3]));
                    surveyConDto.setAgent_userid(String.valueOf(obj[4]));
                    surveyConDto.setCallStatus(String.valueOf(obj[5]));
                    surveyConDto.setCallRetryCount(String.valueOf(obj[6]));
                    surveyConDto.setLanguage(String.valueOf(obj[7]));
                    surveyConDto.setUpdatedDate(String.valueOf(obj[8]));
                    surveyConDto.setOuterCallerId(String.valueOf(obj[9]));

                    // surveyConDto.setCampaignId(preVal);

                    dynField = new LinkedHashMap<>();

                    for (int i = 1; i <= mapDynamicFields.size(); i++) {
                        String key = mapDynamicFields.get("reserve_" + i);
                        String value = (String) obj[i + 9];
                        dynField.put(key, value);
                    }
                    // surveyConDto.setMapDynamicFields(dynField);
                    surveyConDto.setMapDynamicFields(dynField);
                    campaignDetlist.add(surveyConDto);
//                    logger.info("list :: " + dynField);
                    // logger.info("TO DELETE --- Campaign Survey Contact Map:" + campaignDetMap);
                }
            }
        } catch (Exception e) {
            dynField = null;
            logger.error("Error occured in CampaignDaoImpl::getDynContactscheduledList" + e);
            return campaignDetlist;
        }
        return campaignDetlist;

    }

    @Transactional
    public List<DynamicContactDetDto> getDynContactscheduledList_T(Map<String, String> mapDynamicFields, String campaignId, String tenantId, String retryCount) {

        List<Object[]> resultList;
        List<DynamicContactDetDto> campaignDetlist = new ArrayList<>();
        Map<String, String> dynField;
//        String tenantId = campaignDetRequest.getTenantId();


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DYANMIC_CONTACT_SCHEDULED);
            queryObj.setParameter("campaignId", campaignId);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("retryCount", retryCount);
//            logger.info("Read ..");
//            queryObj.setLockMode(LockModeType.PESSIMISTIC_WRITE);


            resultList = queryObj.getResultList();
            if (resultList != null && !resultList.isEmpty()) {
                String preVal = "";
                for (Object[] obj : resultList) {

                    DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                    surveyConDto.setCampaignId(String.valueOf(obj[0]));
                    surveyConDto.setCampaignName(String.valueOf(obj[1]));
                    surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                    surveyConDto.setActionId(String.valueOf(obj[3]));
                    surveyConDto.setAgent_userid(String.valueOf(obj[4]));
                    surveyConDto.setCallStatus(String.valueOf(obj[5]));
                    surveyConDto.setCallRetryCount(String.valueOf(obj[6]));
                    surveyConDto.setLanguage(String.valueOf(obj[7]));
                    surveyConDto.setUpdatedDate(String.valueOf(obj[8]));
                    surveyConDto.setOuterCallerId(String.valueOf(obj[9]));

                    // surveyConDto.setCampaignId(preVal);

                    dynField = new LinkedHashMap<>();

                    for (int i = 1; i <= mapDynamicFields.size(); i++) {
                        String key = mapDynamicFields.get("reserve_" + i);
                        String value = (String) obj[i + 9];
                        dynField.put(key, value);
                    }
                    // surveyConDto.setMapDynamicFields(dynField);
                    surveyConDto.setMapDynamicFields(dynField);
                    campaignDetlist.add(surveyConDto);
//                    logger.info("list :: " + dynField);
                    // logger.info("TO DELETE --- Campaign Survey Contact Map:" + campaignDetMap);
                }
            }
        } catch (Exception e) {
            dynField = null;
            logger.error("Error occured in CampaignDaoImpl::getDynContactscheduledList" + e);
            return campaignDetlist;
        }
        return campaignDetlist;

    }

    public DynamicContactDetDto getCustomerDetail(String customerNumber) {
        DynamicContactDetDto dynamicContactDetDto = new DynamicContactDetDto();
        List<DynamicContactDetDto> dynamicContactDetDtoList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CONTACT_DET_BY_CUSTOMERNUMBER);
            queryObj.setParameter("customerNumber", customerNumber);
            queryObj.setParameter("tenantId", tenantId);

            List<Object[]> resultList = queryObj.getResultList();  // Declare and initialize resultList
            logger.info("Result list: " + resultList);

            if (resultList != null && !resultList.isEmpty()) {
                for (Object[] obj : resultList) {
                    DynamicContactDetDto surveyConDto = new DynamicContactDetDto();
                    surveyConDto.setCampaignId(String.valueOf(obj[0]));
                    surveyConDto.setCampaignName(String.valueOf(obj[1]));
                    surveyConDto.setCustomerMobileNumber(String.valueOf(obj[2]));
                    surveyConDto.setAgent_userid(String.valueOf(obj[3]));
                    surveyConDto.setActionId(String.valueOf(obj[4]));
                    surveyConDto.setCallStatus(String.valueOf(obj[5]));
                    surveyConDto.setLanguage(String.valueOf(obj[6]));
                    surveyConDto.setCallRetryCount(String.valueOf(obj[7]));
                    //					surveyConDto.setFailureReason(String.valueOf(obj[8]));
                    surveyConDto.setHistoryId(BigInteger.valueOf(Integer.parseInt(String.valueOf(obj[8]))));
                    surveyConDto.setUpdatedDate(String.valueOf(obj[9]));
                    surveyConDto.setContactId(String.valueOf(obj[10]));
                    surveyConDto.setSubskill_set(String.valueOf(obj[11]));
                    dynamicContactDetDtoList.add(surveyConDto);
                }
            }
            if (!dynamicContactDetDtoList.isEmpty()) {
                dynamicContactDetDto = dynamicContactDetDtoList.get(0);
            }
        } catch (Exception e) {
            logger.error("Error occurring while getCustomerDetail :: CampaignDaoImpl " + e.getMessage());
        }
        return dynamicContactDetDto;
    }

    //"UPDATE ivx.[contact_det_new_1] SET campaign_id=:campaign_id,campaign_name=:campaign_name,customer_mobile_number=:customer_mobile_number,language=:language,subskill_set=:subskill_set,callRetryCount=:callRetryCount,callStatus=:callStatus,historyId=:historyId,agent_userid=:agent_userid where actionId=:actionId";
    //}
    @Override
    @Transactional
    public boolean updateLeadDelinquentDetail(DynamicContactDetDto dynamicContactDetDto) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Map<String, String> dynamicFields = dynamicContactDetDto.getMapDynamicFields();
            StringBuilder queryBuilder = new StringBuilder("UPDATE ivx.[contact_det_new_1] SET ");
            int fieldCount = Math.min(dynamicFields.size(), 12);
            for (int i = 1; i <= fieldCount; i++) {
                if (i > 1) {
                    queryBuilder.append(", ");
                }
                queryBuilder.append("reserve_").append(i).append("=:reserve_").append(i);
            }
            queryBuilder.append(" , disposition= :disposition WHERE actionId=:actionId AND TenantId = :tenantId ");
            Query queryObj = firstEntityManager.createNativeQuery(queryBuilder.toString());
            queryObj.setParameter("tenantId", tenantId);
            int i = 1;
            for (Map.Entry<String, String> entry : dynamicFields.entrySet()) {
                if (i > fieldCount) break;
                queryObj.setParameter("reserve_" + i, CommonUtil.nullRemove(entry.getValue()));
                logger.info("Setting parameter reserve_" + i + " with value: " + entry.getValue());
                i++;
            }
            queryObj.setParameter("disposition", CommonUtil.nullRemove(dynamicContactDetDto.getDisposition()));
            queryObj.setParameter("actionId", dynamicContactDetDto.getActionId());
            queryObj.setParameter("tenantId", tenantId);
            int executeResult = queryObj.executeUpdate();

            if (executeResult > 0) {
                status = true;
            }
        } catch (Exception e) {
            logger.error("Error occurred while updating lead delinquent detail: " + e.getMessage(), e);
            status = false;
        }
        return status;
    }


    @Override
    public List<DynamicContactDetDto> getLeadDelinquentDetail(Map<String, String> mapDynamicMapField, String actionId) {
        List<DynamicContactDetDto> dynamicContactDetDtos = new ArrayList<>();
        List<Object[]> resultList = null;
        Map<String, String> dynField;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_LEAD_DELINQUENT_DETAIL);
            queryObj.setParameter("actionId", actionId);
//            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            for (Object[] obj : resultList) {
                DynamicContactDetDto dynamicContactDetDto = new DynamicContactDetDto();
                dynamicContactDetDto.setCampaignId(String.valueOf(obj[0]));
                dynamicContactDetDto.setCampaignName(String.valueOf(obj[1]));
                dynamicContactDetDto.setActionId(String.valueOf(obj[2]));
                dynamicContactDetDto.setCustomerMobileNumber(String.valueOf(obj[3]));
                dynamicContactDetDto.setLanguage(String.valueOf(obj[4]));
                //				select [campaign_id],campaign_name,actionId,customer_mobile_number,language,subskill_set,call_retry_count,call_status,upload_history_id,
                dynamicContactDetDto.setSubskill_set(String.valueOf(obj[5]));
                dynamicContactDetDto.setCallRetryCount(String.valueOf(obj[6]));
                dynamicContactDetDto.setCallStatus(String.valueOf(obj[7]));
                dynamicContactDetDto.setHistoryId(BigInteger.valueOf(Long.parseLong((String.valueOf(obj[8])))));
                dynamicContactDetDto.setAgent_userid(String.valueOf(obj[9]));
                //select [campaign_id],campaign_name,actionId,customer_mobile_number,language,subskill_set,call_retry_count,call_status,upload_history_id,agent_userid
                dynField = new LinkedHashMap<>();

                logger.info("Size : " + mapDynamicMapField.size());
                for (int i = 1; i <= mapDynamicMapField.size(); i++) {
                    String key = mapDynamicMapField.get("reserve_" + i);
                    String value = String.valueOf(obj[i + 4]);
                    dynField.put(key, value);
                }
                dynamicContactDetDto.setMapDynamicFields(dynField);
                dynamicContactDetDtos.add(dynamicContactDetDto);
            }
        } catch (Exception e) {
            dynField = null;
            logger.error("Error occurred in AgentDaoImpl::getLeadDelinquentDetail", e);
        }
        return dynamicContactDetDtos;
    }

    @Override
    @Transactional
    public boolean insertQueuetimeCDR(String actionid, String uniqueid, String queuewaittime, String tenantId) {
        boolean updateStatus = false;

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_WAIT_TIME_CDR);
            // Setting parameters
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("uniqueid", uniqueid);
            queryObj.setParameter("queuewaittime", queuewaittime);
            queryObj.setParameter("tenantId", tenantId);


            queryObj.executeUpdate();
            updateStatus = true;

            logger.info("Insert agent queue wait time for action id: {}", actionid);
        } catch (Exception e) {
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            String exceptionAsString = sw.toString();

            // Logging the exception
            logger.error("Error occurred in CampaignDaoImpl::insertQueuetimeCDR for action id: {}. Exception: {}", actionid, exceptionAsString);
            updateStatus = false;
//            throw e;
        }
        return updateStatus;
    }


//    @Override
//    public boolean insertQueuetimeCDR(String customerphone, String actionid, String uniqueid, String queuewaittime) {
//        boolean updateStatus;
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_WAIT_TIME_CDR);
//            //queryObj.setParameter("customerphone", customerphone);
//            //"UPDATE ivx.[call_detail_report] SET  agentqwait_time=:queuewaittime WHERE action_id=:actionid and uniqueid=:uniqueid";
//            queryObj.setParameter("actionid", actionid);
//            queryObj.setParameter("uniqueid", uniqueid);
//            queryObj.setParameter("queuewaittime", queuewaittime);
//            queryObj.executeUpdate();
//            updateStatus = true;
//            logger.error("Insert agent queue wait time for action id :" + actionid);
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Error occured in CampaignDaoImpl:: Insert queue wait time in cdr" + str.toString());
//            throw e;
//        }
//        return updateStatus;
//    }

    @Transactional
    public List<LeadResponse> getLeadDelinquentDetails(Map<String, String> mapDynamicMapField, String actionId) {
        List<LeadResponse> dynamicContactDetDtos = new ArrayList<>();

        List<Object[]> resultList = null;
        Map<String, String> dynField;
        List<String> fields;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_LEAD_DELINQUENT_DETAIL);
            queryObj.setParameter("actionId", actionId);
//            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
            for (Object[] obj : resultList) {
                LeadResponse leadResponse = new LeadResponse();
                dynField = new LinkedHashMap<>();
                fields = new ArrayList<>();
                logger.info("Size : " + mapDynamicMapField.size());
                for (int i = 1; i <= mapDynamicMapField.size(); i++) {
                    String key = mapDynamicMapField.get("reserve_" + i);
                    String value = String.valueOf(obj[i + 4]);
                    dynField.put(key, value);
                }
                fields.addAll(mapDynamicMapField.values());
                leadResponse.setCustomerNumber(String.valueOf(obj[3]));
                leadResponse.setDisposition(String.valueOf(obj[4]));
                leadResponse.setKeys(fields);
                leadResponse.setValue(dynField);
                dynamicContactDetDtos.add(leadResponse);
            }
        } catch (Exception e) {
            dynField = null;
            fields = null;
            logger.error("Error occurred in AgentDaoImpl::getLeadDelinquentDetail", e);
        }
        return dynamicContactDetDtos;
    }

    public static String getLast10Digits(String mobileNumber) {
        if (mobileNumber == null || mobileNumber.length() < 10) {
            throw new IllegalArgumentException("The mobile number must have at least 10 digits.");
        }
        return mobileNumber.substring(mobileNumber.length() - 10);
    }

    @Transactional
    public Map<String, String> getCustomerDetailbyDynamic(Map<String, String> mapDynamicMapField, String customerNumber) {
        Map<String, String> dynField = new LinkedHashMap<>();
        List<Object[]> resultList = null;

        String last10Digits = getLast10Digits(customerNumber);
        String tenantId = TenantContext.getTenantId();

        try {
            logger.info("Customer Number : " + last10Digits);

            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CUSTOMER_DETAIL);
            queryObj.setParameter("customer_mobile_number", "%" + last10Digits + "%");
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();

            if (!resultList.isEmpty()) {
                Object[] obj = resultList.get(0); // Assuming we take the first result

                for (int i = 1; i <= mapDynamicMapField.size(); i++) {
                    String key = mapDynamicMapField.get("reserve_" + i);
                    if (key != null) {
                        String value = String.valueOf(obj[i + 4]);
                        dynField.put(key, value);
                    }
                }
                dynField.put("customerNumber", String.valueOf(obj[3]));
                dynField.put("actionid", String.valueOf(obj[2]));

            } else {
                for (int i = 1; i <= mapDynamicMapField.size(); i++) {
                    String key = mapDynamicMapField.get("reserve_" + i);
                    if (key != null) {
                        dynField.put(key, "N/A");
                    }
                }
                dynField.put("customerNumber", customerNumber);
                dynField.put("actionid", "N/A");

                logger.info("No result found for customerNumber {}. Returning N/A values.", last10Digits);
            }
        } catch (Exception e) {
            dynField = null;
            resultList = null;
            logger.error("Error occurred in AgentDaoImpl::getCustomerDetailbyDynamic", e);
        }
        return dynField;
    }


    @Override
    @Transactional
    public boolean schedulerStatus(String campaignId, String campaignStatus, String tenantId) {
        boolean updateStatus;


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_CAMPAIGN_STATUS);
            queryObj.setParameter("campaign_status", campaignStatus);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaignId", campaignId);
            //			queryObj.setParameter("TenantId", tenantId);
            /*
             * if(campDetRequest.isSchedulerEnabled()) {
             * queryObj.setParameter("campaign_frontendstatus", "Start"); }else {
             * queryObj.setParameter("campaign_frontendstatus", "Stop"); }
             */
            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Campaign Status successfully for the Campaign ID :" + campaignId + " and It' Status " + campaignStatus);
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Update Campaign Status" + e);
            logger.error("campaign_id" + campaignId);
            logger.error("campaign_status" + campaignStatus);
            updateStatus = false;

        }
        return updateStatus;
    }

    @Override
    @Transactional
    public boolean statusCampaign(String campaignId, String status, String tenantId) {
        boolean isUpdated = false;

        try {
            // Assume the query is set up to perform an update
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.ACTIVE_STATUS_CAMPAIGN_ID);
            queryObj.setParameter("status", status);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("campaign_id", campaignId);
            //			queryObj.setParameter("TenantId",tenantId);

            // Execute update and receive the number of affected rows
            int resultCount = queryObj.executeUpdate();
            if (resultCount > 0) {
                isUpdated = true;
            } else {
                isUpdated = false;
            }
            logger.error("Successfully updated the Campaign ID status: " + campaignId);  // Consider changing to logger.info or logger.debug if not an error
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl for Campaign ID " + campaignId + ": " + e);
            throw e;  // Consider wrapping the exception in a more specific one if context needs clarification
        }
        return isUpdated;
    }

    @Override
    @Transactional
    public String noOflinesUsed(String tenantId) {
        String lines = "0";


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_NO_LINES_USED);
            queryObj.setParameter("tenantId", tenantId);

            Object result = queryObj.getSingleResult();
            if (result != null) {
                lines = result.toString();
            } else {
                lines = "0";
            }
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl for noOflinesUsed for tenantId " + tenantId + ": " + e.getMessage(), e);
            throw new RuntimeException("Error retrieving the number of lines used", e);  // Consider a more specific exception
        }
        return lines;
    }

    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    @Transactional
    public boolean queueenterdetails(String customerphone, String actionid, String uniqueid, String campaignname,
                                     String queueid, String callmode, String queueentertime, String tenantId) {
        boolean updateStatus;


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_QUEUE_EVENT_DET);
            queryObj.setParameter("customerphone", customerphone);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("uniqueid", uniqueid);
            queryObj.setParameter("campaignname", campaignname);
            queryObj.setParameter("queueid", queueid);
            queryObj.setParameter("callmode", callmode);
            queryObj.setParameter("queueentertime", queueentertime);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Insert queueenterdetails for uniquee id :" + uniqueid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insert queueenterdetails" + str.toString());
            throw e;
        }
        return updateStatus;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public boolean dialagentdetails(String customerphone, String actionid, String uniqueid, String campaignname,
                                    String queueid, String callmode, String dialstarttime, String connectedagentextn,
                                    String skillset, String tenantId) {
        boolean updateStatus = false;

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_DIAL_QUEUE_EVENT_DET);
            queryObj.setParameter("customerphone", customerphone);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("uniqueid", uniqueid);
            queryObj.setParameter("campaignname", campaignname);
            queryObj.setParameter("queueid", queueid);
            queryObj.setParameter("callmode", callmode);
            queryObj.setParameter("dialstarttime", dialstarttime);
            // queryObj.setParameter("SLAmet", SLAmet);
            queryObj.setParameter("connectedagentextn", connectedagentextn);
            queryObj.setParameter("skillset", skillset);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.executeUpdate();
            updateStatus = true;
            logger.debug("Insert dialagentdetails for uniquee id :" + uniqueid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insert dialagentdetails" + str.toString());
            throw e;
        }
        return updateStatus;
    }

//    public boolean connectagentdetails(String customerphone, String actionid, String uniqueid,
//                                       String campaignname, String queueid, String callmode, String callconnecttime, String connectedagentextn
//            , String SLAmet, String queuewaittime) {
//        boolean updateStatus;
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_EVENT_DET);
//            //UPDATE ivx.[queue_event_det] SET  customerphone=:customerphone,uniqueid=:uniqueid, campaignname=:campaignname,queueid=:queueid,callmode = :callmode,connectedagentextn=:connectedagentextn,callconnecttime=:callconnecttime,queueenterflag='N',SLAmet=:SLAmet,queuewaittime=:queuewaittime WHERE actionid=:actionid and uniqueid=:uniqueid";
//            queryObj.setParameter("customerphone", customerphone);
//            queryObj.setParameter("actionid", actionid);
//            queryObj.setParameter("uniqueid", uniqueid);
//            queryObj.setParameter("campaignname", campaignname);
//            queryObj.setParameter("queueid", queueid);
//            queryObj.setParameter("callmode", callmode);
//            queryObj.setParameter("callconnecttime", callconnecttime);
//            queryObj.setParameter("connectedagentextn", connectedagentextn);
//            queryObj.setParameter("SLAmet", SLAmet);
//            queryObj.setParameter("queuewaittime", queuewaittime);
//            queryObj.executeUpdate();
//            updateStatus = true;
//            logger.error("Insert connectagentdetails for uniquee id :" + uniqueid);
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Error occured in CampaignDaoImpl:: Insert connectagentdetails" + str.toString());
//            throw e;
//        }
//        return updateStatus;
//    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public boolean connectagentdetails(String customerphone, String actionid, String uniqueid,
                                       String campaignname, String queueid, String callmode, String callconnecttime, String connectedagentextn,
                                       String SLAmet, String queuewaittime, String tenantId) {
        boolean updateStatus = false;
//        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_EVENT_DET);
            // Setting parameters
            //   queryObj.setParameter("customerphone", customerphone);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("uniqueid", uniqueid);
            queryObj.setParameter("tenantId", tenantId);

            // queryObj.setParameter("campaignname", campaignname);queuewaittime
//            queryObj.setParameter("skillset", queueid);
            // queryObj.setParameter("callmode", callmode);

            queryObj.setParameter("callconnecttime", callconnecttime);
            //queryObj.setParameter("connectedagentextn", connectedagentextn);
            queryObj.setParameter("SLAmet", SLAmet);
            queryObj.setParameter("queuewaittime", queuewaittime);

            // Executing the update
            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Executing query: {}", queryObj);
            logger.info("Parameters: callconnecttime={}, SLAmet={}, queuewaittime={}, actionid={}, uniqueid={}",
                    callconnecttime, SLAmet, queuewaittime, actionid, uniqueid);

            logger.info("Insert connectagentdetails for unique id: {}", uniqueid);
        } catch (Exception e) {
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            String exceptionAsString = sw.toString();

            logger.error("Error occurred in CampaignDaoImpl::connectagentdetails for unique id: {}. Exception: {}", uniqueid, exceptionAsString);
            updateStatus = false;
//            throw e;
        }
        return updateStatus;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public boolean customerdisconnectdetails(String customerphone, String actionid, String uniqueid, String campaignname,
                                             String queueid, String callmode, String calldisconnect, String isabondoned, String tenantId) {
        boolean updateStatus = false;


        try {
            Query queryObj = firstEntityManager.createNativeQuery("update ivx.queue_event_det set customerphone=:customerphone,campaignname=:campaignname,callmode=:callmode,calldisconnect=:calldisconnect,isabondoned_new=:isabondoned,queueenterflag='N',queueid=:queueid where actionid=:actionid and uniqueid=:uniqueid and TenantId=:tenantId");
            queryObj.setParameter("customerphone", customerphone);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("uniqueid", uniqueid);
            queryObj.setParameter("campaignname", campaignname);
            queryObj.setParameter("queueid", queueid);
            queryObj.setParameter("callmode", callmode);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("calldisconnect", calldisconnect);
            logger.info("isabondoned value in dao " + isabondoned);
            queryObj.setParameter("isabondoned", isabondoned);
            logger.info("isabondoned value in dao " + isabondoned);
            // queryObj.setParameter("queuewaittime", queuewaittime);


            queryObj.executeUpdate();
            updateStatus = true;
            logger.debug("Insert customerdisconnectdetails for uniquee id :" + uniqueid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();

            logger.error("Error occured in CampaignDaoImpl:: Insert customerdisconnectdetails" + str.toString());

        }
        return updateStatus;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public boolean customerdisconnectAbnddetails(String customerphone, String actionid, String uniqueid, String campaignname,
                                                 String queueid, String callmode, String calldisconnect, String isabondoned, String queuewaittime,

                                                 String tenantId) {
        boolean updateStatus = false;


        try {
            Query queryObj = firstEntityManager.createNativeQuery("update ivx.queue_event_det set customerphone=:customerphone,campaignname=:campaignname,callmode=:callmode,calldisconnect=:calldisconnect,isabondoned_new=:isabondoned,queueenterflag='N',queueid=:queueid,queuewaittime=:queuewaittime,skillset=:queueid where actionid=:actionid and uniqueid=:uniqueid and TenantId=:tenantId");
            queryObj.setParameter("customerphone", customerphone);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("uniqueid", uniqueid);
            queryObj.setParameter("campaignname", campaignname);
            queryObj.setParameter("queueid", queueid);
            queryObj.setParameter("callmode", callmode);
            queryObj.setParameter("calldisconnect", calldisconnect);
            logger.info("isabondoned value in dao " + isabondoned);
            queryObj.setParameter("isabondoned", isabondoned);
            logger.info("isabondoned value in dao " + isabondoned);
            queryObj.setParameter("queuewaittime", queuewaittime);
            queryObj.setParameter("tenantId", tenantId);


            queryObj.executeUpdate();
            updateStatus = true;
            logger.debug("Insert customerdisconnectdetails for uniquee id :" + uniqueid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insert customerdisconnectdetails" + str.toString());
//            throw e;
        }
        return updateStatus;
    }


    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public Integer getMaxWaitTime(String queueId) throws Exception {
        Integer maxTime = 0;

        String skillset = "";
        String tenantId = "";

        if (queueId != null && queueId.contains("_")) {
            String[] parts = queueId.split("_", 2); // only split into 2 parts

            if (parts.length == 2) {
                skillset = (parts[0] != null && !parts[0].isEmpty()) ? parts[0] : "";
                tenantId = (parts[1] != null && !parts[1].isEmpty()) ? parts[1] : "";

                logger.info("✅ Parsed queueId='{}' → skillset='{}', tenantId='{}'", queueId, skillset, tenantId);

                if (skillset.isEmpty()) {
                    logger.warn("⚠️ Skillset part is empty after split for queueId='{}'", queueId);
                }
                if (tenantId.isEmpty()) {
                    logger.warn("⚠️ TenantId part is empty after split for queueId='{}'", queueId);
                }
            } else {
                logger.warn("⚠️ queueId='{}' split did not result in 2 parts. Actual parts: {}", queueId, parts.length);
            }
        } else {
            logger.warn("⚠️ queueId is null or does not contain underscore (_): '{}'", queueId);
        }


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_MAX_WAIT_QUEUE_TIME);
            queryObj.setParameter("skillset", skillset);
            queryObj.setParameter("tenantId", tenantId);

            Object result = queryObj.getSingleResult();

            if (result != null && !result.toString().isEmpty()) {
                maxTime = (Integer) result;
            }
        } catch (NoResultException e) {
            logger.error("No result found for queueid: " + queueId);
            maxTime = 0;
        } catch (Exception e) {
            logger.error("Error fetching max wait time: " + e.getMessage());
            maxTime = 0;
        }
        return maxTime;
    }


//    public Timestamp getQueueConnectedTime(String actionid, String uniqueid) {
//        Timestamp queueConnectedTime = null;
//        try {
//            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_QUEUE_WAIT_TIME);
//            queryObj.setParameter("actionid", actionid);
//            queryObj.setParameter("uniqueid", uniqueid);
//            queueConnectedTime = (Timestamp) queryObj.getSingleResult();
//        } catch (Exception e) {
//            logger.error("Error occurred in CampaignDaoImpl::getQueueWaitTime", e);
//        }
//        return queueConnectedTime;
//    }


    @Transactional
    public Timestamp getQueueConnectedTime(String actionid, String uniqueid) {
        Timestamp queueConnectedTime = null;


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_QUEUE_WAIT_TIME);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("uniqueid", uniqueid);

            queueConnectedTime = (Timestamp) queryObj.getSingleResult();
        } catch (NoResultException e) {
            logger.info("No result found for actionid: {} and uniqueid: {}", actionid, uniqueid);
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getQueueWaitTime", e);
        }
        return queueConnectedTime;
    }

    @Override
    public Integer getQueueSLA(String queueID) {
        return null;
    }


    @Override
    @Transactional
    public Integer getQueueSLA(String queueID, String tenantId) {
        Integer queuesla = null;

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_QUEUE_SLA_VALUE);
            queryObj.setParameter("VDNQueueId", queueID);
            queryObj.setParameter("tenantId", tenantId);

            queuesla = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getQueueSLA", e);
        }
        return queuesla;
    }

    @Override
    @Transactional
    public Integer getOfferedCalls(String queueID, String callStartDate, String callEndDate) {
        Integer offerCalls = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_OFFERED_CALLS);
            queryObj.setParameter("queueid", queueID);
            queryObj.setParameter("startTime", callStartDate);
            queryObj.setParameter("endTime", callEndDate);
            queryObj.setParameter("tenantId", tenantId);

            offerCalls = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getOfferedCalls", e);
        }
        return offerCalls;
    }

    @Override
    @Transactional
    public Integer getSLAMetCalls(String queueID, String callStartDate, String callEndDate) {
        Integer slaMetCalls = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SLAMET_CALLS);
            queryObj.setParameter("queueid", queueID);
            queryObj.setParameter("startTime", callStartDate);
            queryObj.setParameter("endTime", callEndDate);
            queryObj.setParameter("tenantId", tenantId);

            slaMetCalls = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getSLAMetCalls", e);
        }
        return slaMetCalls;
    }

    @Override
    @Transactional
    public String getSkillSetbyID(String queueId) {
        String skillSetName = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SKILLSET_BY_QUEUEID);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("VDNQueueId", queueId);
            skillSetName = (String) queryObj.getSingleResult();
        } catch (NoResultException e) {
            logger.warn("No result found for queueId: " + queueId);
        } catch (Exception e) {
            logger.error("Exception occurred while fetching skill set name for queueId: " + queueId + " - " + e.getMessage());
        }
        return skillSetName;
    }

    @Override
    @Transactional
    public String getSkillSetName(String queueId) {
        String skillSetName = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SKILLSETNAME_BY_QUEUEID);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("VDNQueueId", queueId);
            skillSetName = (String) queryObj.getSingleResult();
        } catch (NoResultException e) {
            logger.warn("No result found for queueId: " + queueId);
        } catch (Exception e) {
            logger.error("Exception occurred while fetching skill set name for queueId: " + queueId + " - " + e.getMessage());
        }
        return skillSetName;
    }

    @Override
    @Transactional
    public List<Object[]> getTopRankedAgentId() {
        List<Object[]> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_AGENT_PERFORMANCE);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::fetchTopRankedAgentIds", e);
            return resultList;
        }

        return resultList;
    }

    @Override
    @Transactional
    public Integer getACDOfferedCalls(String acdStartdate, String acdEndDate) {
        Integer callCount = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACD_OFFERED_CALLS);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("startTime", acdStartdate);
            queryObj.setParameter("endTime", acdEndDate);
            callCount = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getACDOfferedCalls", e);
        }
        return callCount;
    }


    @Override
    @Transactional
    public boolean updateadanoneddetailsinCOnt(String actionId, String uniqueId, String tenantId) {
        boolean updateStatus = false;
        Integer callRetry = getCallREtryCountonactionId(actionId);


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.Update_Q_ABDND_IN_CONTACT_DET);
            //queryObj.setParameter("ani", customerphone);
            queryObj.setParameter("call_retry_count", callRetry + 1);
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.executeUpdate();
            updateStatus = true;
            logger.error("update updateadanoneddetails for action id :" + actionId);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Insert updateadanoneddetails" + str.toString());
            throw e;
        }
        return updateStatus;
    }

    @Override
    @Transactional
    public boolean updateadanoneddetailsincdr(String actionid, String uniqueid, String tenantId) {
        boolean updateStatus = false;
//        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.Update_Q_ABDND_IN_CDR);
            //queryObj.setParameter("ani", customerphone);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("tenantId", tenantId);

//            queryObj.setParameter("uniqueId", uniqueid);
            queryObj.executeUpdate();
            updateStatus = true;
            logger.error("update updateadanoneddetails for action id :" + actionid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::  updateadanoneddetails" + str.toString());
            throw e;
        }
        return updateStatus;
    }


    @Override
    @Transactional
    public List<Object> getUserGroupDetails() {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_USERGROUP_NAMES);
            queryObj.setParameter("tenantId", tenantId);

            return queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getUserGroupDetails", e);
        }
        return null;
    }

    @Override
    @Transactional
    public BigInteger insertUploadHistory(UploadHistoryDto uploadHistoryDto) throws Exception {
        UploadHistoryDet uploadHistoryDet = null;
        try {
            uploadHistoryDet = new UploadHistoryDet();
            uploadHistoryDet.setCampaignId(uploadHistoryDto.getCampaignId());
            uploadHistoryDet.setCampaignName(uploadHistoryDto.getCampaignName());
            // uploadHistoryDet.setUploadedOn(new Date());
            uploadHistoryDet.setTenantid(uploadHistoryDto.getTenantid());
            uploadHistoryDet.setFilename(uploadHistoryDto.getFilename());
            firstEntityManager.persist(uploadHistoryDet);
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::insertUploadHistory" + e);
            throw e;
        }
        return uploadHistoryDet.getUploadHistoryId();
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean updatecdrdetail(UpdateCallDetRequest updateCallDetRequest) {
        int insertVal, retryCount = 0;
        String callStatus = "";
        String tenantId = TenantContext.getTenantId();

        try {
            logger.info("Disposition :: " + updateCallDetRequest.getDisposition());
            logger.info("Dial Status :: " + updateCallDetRequest.getDialstatus());
            updateCallDetRequest.setRetryCount(getCallRetryCount(updateCallDetRequest.getActionid()));
            if (!"ANSWERED".equalsIgnoreCase(updateCallDetRequest.getDisposition())) {
                retryCount = updateCallDetRequest.getRetryCount() + 1;
            } else if ("ANSWERED".equalsIgnoreCase(updateCallDetRequest.getDisposition())) {
                if (updateCallDetRequest.getCallerResponse() == null
                        || updateCallDetRequest.getCallerResponse().isEmpty()) {
                    updateCallDetRequest.setCallerResponse("0");
                }
                retryCount = updateCallDetRequest.getRetryCount();
            }
            if (updateCallDetRequest.getDisposition().equalsIgnoreCase("VOICE MAIL")) {
                callStatus = "VOICE MAIL";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("ANSWERED")) {
                callStatus = "ANSWERED";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("BUSY")) {
                callStatus = "BUSY";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("NO ANSWER")) {
                callStatus = "NO ANSWER";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("FAILED")) {
                callStatus = "FAILED";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("ABANDONED")) {
                callStatus = "ABANDONED";
            } else if (updateCallDetRequest.getDisposition().equalsIgnoreCase("RESCHEDULE")) { // Call back scheduler
                callStatus = "RESCHEDULE";

            } else {
                callStatus = "NO ANSWER";
            }
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_CDR_DET);
            queryObj.setParameter("call_status", callStatus);
            queryObj.setParameter("tenantId", tenantId);


            //   queryObj.setParameter("callDuration", updateCallDetRequest.getCallduration());
            queryObj.setParameter("retryCount", retryCount);
            queryObj.setParameter("call_start_time", updateCallDetRequest.getCallStartTime());
            queryObj.setParameter("call_end_time", updateCallDetRequest.getCallEndTime());
            //  queryObj.setParameter("actionId", updateCallDetRequest.getActionid());
            if (retryCount > 0) {
                queryObj.setParameter("retry_first_attempt", "1");
            } else {
                queryObj.setParameter("retry_first_attempt", "");
            }

            String campaignId = getcampaigndetail(updateCallDetRequest.getActionid());
            String campaignName = getcampaigndetailName(updateCallDetRequest.getActionid());
            queryObj.setParameter("campaign_id", campaignId);
            queryObj.setParameter("campaign_name", campaignName);
            queryObj.setParameter("actionId", updateCallDetRequest.getActionid());
            queryObj.setParameter("uniqueid", updateCallDetRequest.getUniqueid());
//            queryObj.setLockMode(LockModeType.PESSIMISTIC_WRITE);
            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                logger.info("Update Cdr detail success for the action id :" + updateCallDetRequest.getActionid());
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::updatecdrDetail" + str.toString());
            return false;
        }
        return false;
    }


    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean insertCDR(CampaignDetRequest campaigDetRequest, DynamicContactDetDto dynamicContactDetDto, String uniqueId) {
        int insertVal = 0;
        boolean insertionStatus = false;
        String tenantId = campaigDetRequest.getTenantId();

        try {
            String campaign_id = campaigDetRequest.getCampaignId();
            String campaign_name = campaigDetRequest.getCampaignName();
            //	String skill_set =campaigDetRequest.getski
            String vdn_number = campaigDetRequest.getQueueName();
            String action_id = dynamicContactDetDto.getActionId();
            String ani = dynamicContactDetDto.getCustomerMobileNumber();
            //Integer isAactionIdAvail = isActionidAvailable(action_id,uniqueId);
            //boolean actionIdExists = isActionidAvailable(action_id);

            logger.info("Inserting record into CRD det");
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_CDR_DET);
            queryObj.setParameter("campaign_id", campaigDetRequest.getCampaignId());
            queryObj.setParameter("campaign_name", campaigDetRequest.getCampaignName());
            //queryObj.setParameter("skill_set", skill_set);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.setParameter("vdn_number", campaigDetRequest.getQueueName());
            queryObj.setParameter("action_id", dynamicContactDetDto.getActionId());
            queryObj.setParameter("ani", dynamicContactDetDto.getCustomerMobileNumber());
            queryObj.setParameter("upload_history_id", dynamicContactDetDto.getUpload_history_id());
            queryObj.setParameter("skill_set", campaigDetRequest.getSkillName());
            queryObj.setParameter("uniqueId", uniqueId);
            insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                insertionStatus = true;
            }
            logger.info("CDR Details Insertion Success for the action id : " + action_id);
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl:: Insertion CDR details for the action id : " + e.getMessage());
        }
        return insertionStatus;
    }


    private Integer isActionidAvailable(String action_id) {
        Integer maxVal = 0;
        String actionId;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ACTION_ID_AVAIL);
            queryObj.setParameter("actionId", action_id);
            queryObj.setParameter("tenantId", tenantId);

            //queryObj.setParameter("queue_name", queue);

            //maxVal = (Integer) queryObj.getSingleResult();
            action_id = (String) queryObj.getSingleResult();
            if (action_id != null && action_id.isEmpty()) {
                maxVal = Integer.parseInt(action_id);
            }

        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::isActionidAvailable method" +
                    e.getMessage());
            return 0;
        }
        return maxVal;
    }


    /*
     * public String isActionidAvailable(String actionId) { try { Query queryObj =
     * firstEntityManager.createNativeQuery(CampaignQueryConstant.
     * GET_ACTION_ID_AVAIL); queryObj.setParameter("actionId", actionId); return
     * (String) queryObj.getSingleResult(); } catch (NoResultException e) { return
     * null; } catch (Exception e) {
     * logger.error("Error occurred while checking actionId availability: " +
     * e.getMessage(), e); return null; } }
     */

    /*
     * public boolean isActionidAvailable(String actionId) { try { Query queryObj
     * =firstEntityManager.createNativeQuery(CampaignQueryConstant.
     * GET_ACTION_ID_AVAIL); queryObj.setParameter("actionId", actionId); int count
     * = ((Number) queryObj.getSingleResult()).intValue(); return count > 0; } catch
     * (NoResultException e) { return false; } catch (Exception e) {
     * logger.error("Error occurred while checking actionId availability: " +
     * e.getMessage(), e); return false; } }
     */

    @Override
    @Transactional
    public List<DncContactDto> getDNCdetail(String dncId) {
        List<DncContactDto> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_DNC_CONTACT_LIST);
            queryObj.setParameter("dncId", dncId);
            queryObj.setParameter("tenantId", tenantId);

//            queryObj.setLockMode(LockModeType.PESSIMISTIC_WRITE);
            resultList = queryObj.getResultList();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getDNCdetail" + e);
            return resultList;
        }
        return resultList;
    }

    @Override
    @Transactional
    public List<Object> getSupervisorBasedAgents(String supervisor) {
        List<Object> resultList = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ASSIGNED_AGENT_BASED_ON_SUPERVISOR);
            queryObj.setParameter("Supervisor", supervisor);
            queryObj.setParameter("tenantId", tenantId);

            resultList = queryObj.getResultList();

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::getSupervisorAgentContactDet" + str.toString());
        }
        return resultList;
    }

    @Override
    @Transactional
    public String IsCallQueueAbandoned(String actionid) {
        String result = null;
        String tenantId = TenantContext.getTenantId();

        try {
            logger.info("for action id : " + actionid);
            actionid = actionid.trim();

            // Corrected SQL query with proper spacing and syntax
            String queryStr = "WITH RankedRecords AS ("
                    + "SELECT actionid, isabondoned_new, queueentertime, "
                    + "ROW_NUMBER() OVER (PARTITION BY actionid ORDER BY queueentertime DESC) AS rn "
                    + "FROM ivx.[queue_event_det] "
                    + "WHERE actionid = :actionid AND TenantId = :tenantId  "
                    + ") "
                    + "SELECT isabondoned_new FROM RankedRecords WHERE rn = 1;";

            Query queryObj = firstEntityManager.createNativeQuery(queryStr);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("tenantId", tenantId);

            Object queryResult = queryObj.getSingleResult();
            if (queryResult != null) {
                result = (String) queryResult;
            }

            logger.info("Result for action id {}: {}", actionid, result);
        } catch (NoResultException e) {
            logger.info("No result found for action id {}", actionid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::IsCallQueueAbandoned for action id {}: {}", actionid, str.toString());
        }
        return result;
    }


    /*
     * @Override public List<String> IsCallQueueAbandoned(String actionid) {
     * List<String> resultList = new ArrayList<>(); //String isCallerAbandoned=null;
     * try { //Query queryObj = firstEntityManager.
     * createNativeQuery("select TOP 1 isabondoned_new from ivx.[queue_event_det] where actionid=:actionid  order by queueentertime desc"
     * ); String queryStr =
     * "SELECT TOP 1 isabondoned_new, queueentertime FROM ivx.[queue_event_det] WHERE actionid = :actionid ORDER BY queueentertime DESC"
     * ; Query queryObj = firstEntityManager.createNativeQuery(queryStr);
     *
     * queryObj.setParameter("actionid", actionid); resultList
     * =queryObj.getResultList();
     * logger.info("get result from db for action id {}: {}", actionid, resultList);
     * logger.info("Result list contents for action id {}: {}", actionid,
     * resultList); logger.info("Result list size for action id {}: {}", actionid,
     * resultList.size());
     *
     * } catch (Exception e) { StringWriter str = new StringWriter();
     * e.printStackTrace(new PrintWriter(str)); logger.
     * error("Error occurred in CampaignDaoImpl::getSupervisorAgentContactDet" +
     * str.toString()); } return resultList;
     *
     * }
     */
    @Override
    public String inQueueAbandoned(String actionid) {
        //List<Object> resultList=null;
        String isCallerAbandoned = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ABANDONED_BASEDON_ACTIONID);
            queryObj.setParameter("actionid", actionid);
            queryObj.setParameter("tenantId", tenantId);

            isCallerAbandoned = (String) queryObj.getSingleResult();
            logger.info("Result list size for action id {}: {}", actionid, isCallerAbandoned);

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::getSupervisorAgentContactDet" + str.toString());
        }
        return isCallerAbandoned;
    }


    @Transactional
    public boolean getAgentStatus(String agentExtn) {
        boolean already = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "select count(*) from ivx.[queue_agent_status_det] where stateinterface = :extn  AND TenantId = :tenantId and paused = '0' and agent_status = '1"
//                    "SELECT COUNT(*) FROM ivx.DNC_Contact WHERE dncId=:DNCID AND contactNumber=:contactNumber"
            );
            queryObj.setParameter("extn", agentExtn);
            queryObj.setParameter("tenantId", tenantId);

            Number result = (Number) queryObj.getSingleResult();
            int count = (result != null) ? result.intValue() : 0;

            if (count > 0) {
                already = true;
            } else {
                already = false;
            }
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::getAgentStatus - " + e.getMessage(), e);
            return false;
        }
        return already;
    }

    @Override
    @Transactional
    public boolean isContactthere(DncContactDto contactDetDto) {
        boolean already = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(
                    "SELECT COUNT(*) FROM ivx.DNC_Contact WHERE dncId=:DNCID AND contactNumber=:contactNumber AND TenantId = :tenantId "
            );
            queryObj.setParameter("DNCID", contactDetDto.getDNCID());
            queryObj.setParameter("contactNumber", contactDetDto.getContactNumber());
            queryObj.setParameter("tenantId", tenantId);

            // Use getSingleResult to get the count from the SELECT query
            Number result = (Number) queryObj.getSingleResult();
            int count = (result != null) ? result.intValue() : 0;

            if (count > 0) {
                already = true;
            } else {
                already = false;
            }
        } catch (Exception e) {
            logger.error("Error occurred in CampaignDaoImpl::isContactThere - " + e.getMessage(), e);
            return false;
        }
        return already;
    }

    @Override
    @Transactional
    public boolean updatedCallRetry(String actionid, String uniqueid, String tenantId) {
        boolean updateStatus = false;
//        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_IN_CALL_RETRY_TABLE);
            //queryObj.setParameter("ani", customerphone);
            queryObj.setParameter("actionId", actionid);
            queryObj.setParameter("uniqueId", uniqueid);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.executeUpdate();
            updateStatus = true;
            logger.error("update updatedCallRetry for action id :" + actionid + " ,UniQue Id : " + uniqueid);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::  updatedCallRetry" + str.toString());
            throw e;
        }
        return updateStatus;
    }


    @Override
    @Transactional
    public boolean executeFetchAndIterateAgents(java.util.Date startDate, java.util.Date endDate) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();

        try {
            StoredProcedureQuery storedProcedureQuery = firstEntityManager.createStoredProcedureQuery("T_FetchAndIterateAgents");
            storedProcedureQuery.registerStoredProcedureParameter("startdate", java.util.Date.class, jakarta.persistence.ParameterMode.IN);
            storedProcedureQuery.registerStoredProcedureParameter("enddate", java.util.Date.class, jakarta.persistence.ParameterMode.IN);
            storedProcedureQuery.registerStoredProcedureParameter("TenantId", String.class, ParameterMode.IN);

            storedProcedureQuery.setParameter("startdate", startDate);
            storedProcedureQuery.setParameter("enddate", endDate);
            storedProcedureQuery.setParameter("TenantId", tenantId); // Pass retrieved tenant ID

            status = storedProcedureQuery.execute();
            logger.info("Stored Procedure executed successfully.");
        } catch (Exception e) {
            logger.error("Error executing stored procedure: ", e);
        }
        return status;
    }

    @Override
    @Transactional
    public boolean executeFetchAndIterateAgentsSLA(java.util.Date startDate, java.util.Date endDate) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();

        try {
            StoredProcedureQuery storedProcedureQuery = firstEntityManager.createStoredProcedureQuery("T_FetchAndIterateAgentsSLA");
            storedProcedureQuery.registerStoredProcedureParameter("startdate", java.util.Date.class, jakarta.persistence.ParameterMode.IN);
            storedProcedureQuery.registerStoredProcedureParameter("enddate", java.util.Date.class, jakarta.persistence.ParameterMode.IN);
            storedProcedureQuery.registerStoredProcedureParameter("TenantId", String.class, ParameterMode.IN);

            storedProcedureQuery.setParameter("startdate", startDate);
            storedProcedureQuery.setParameter("enddate", endDate);
            storedProcedureQuery.setParameter("TenantId", tenantId); // Pass retrieved tenant ID
            status = storedProcedureQuery.execute();
            logger.info("Stored Procedure executed successfully.");
        } catch (Exception e) {
            logger.error("Error executing stored procedure: ", e);
        }
        return status;
    }

    @Override
    @Transactional
    public boolean deleteAgentMetricsOldMonthRecords(java.util.Date startDate, java.util.Date endDate) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();

        try {
            StoredProcedureQuery storedProcedureQuery = firstEntityManager.createStoredProcedureQuery("T_DeleteAgentMetricsOldMonthRecords");
            storedProcedureQuery.registerStoredProcedureParameter("startdate", java.util.Date.class, jakarta.persistence.ParameterMode.IN);
            storedProcedureQuery.registerStoredProcedureParameter("enddate", java.util.Date.class, jakarta.persistence.ParameterMode.IN);
            storedProcedureQuery.registerStoredProcedureParameter("TenantId", String.class, ParameterMode.IN);
            storedProcedureQuery.setParameter("startdate", startDate);
            storedProcedureQuery.setParameter("enddate", endDate);
            storedProcedureQuery.setParameter("TenantId", tenantId); // Pass retrieved tenant ID
            status = storedProcedureQuery.execute();
            logger.info("Stored Procedure executed successfully.");
        } catch (Exception e) {
            logger.error("Error executing stored procedure: ", e);
        }
        return status;
    }


    @Transactional
    public Integer getCallREtryCountonactionId(String actionId) {
        Integer retry = 0;


        try {
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CAMP_RETRY_COUNT_ON_ACTIONID);
            queryObj.setParameter("actionId", actionId);
            retry = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::get call retry count based on action Id : " + str.toString());
            retry = 0;


        }
        return retry;
    }
//    @Override
//    public Integer getCampaginBasedContactStatus(String campaignName, String disposition) {
//        Integer maxVal;
//        try {
//            // Query queryObj =
//            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_CONT_STATUS);
//            Query queryObj = firstEntityManager
//                    .createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_RT_ANSWERED_COUNT);
//            queryObj.setParameter("campaignname", campaignName);
//            queryObj.setParameter("disposition", disposition);
//            maxVal = (Integer) queryObj.getSingleResult();
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Status" + str.toString());
//            return 0;
//        }
//        return maxVal;
//    }

    //27082024
    @Override
    @Transactional
    public Integer getagentconnectedcalls(String campaignName, String tenantId, String disposition) {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_CONT_STATUS);
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_RT_ANSWEREDSUCC_COUNT);
            queryObj.setParameter("campaignname", campaignName);
            queryObj.setParameter("disposition", disposition);
            queryObj.setParameter("tenantId", tenantId);

            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getagentconnectedcalls based answered count" + str.toString());
            return 0;
        }
        return maxVal;
    }

    @Override
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    @Transactional
    public Integer getbeforequeuedisconnectedcalls(String campaignName, String tenantId, String disposition) {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_CONT_STATUS);
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_RT_ANSWEREDDISC_COUNT);
            queryObj.setParameter("campaignname", campaignName);
            queryObj.setParameter("disposition", disposition);
            queryObj.setParameter("tenantId", tenantId);

            maxVal = (Integer) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getbeforequeuedisconnectedcalls based answered count" + str.toString());
            return 0;
        }
        return maxVal;
    }


    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public boolean updateNTCStatusinCDR(String campaign_id) {
        boolean status = false;
        String tenantId = TenantContext.getTenantId();


        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_NTC_STATUS_IN_CDR);

            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            int insertVal = queryObj.executeUpdate();
            if (insertVal > 0) {
                logger.info("NTC status Update successful in cdr for the campaign id " + campaign_id);
                status = true;
            } else {
                logger.info("NTC status Update failed for the campaign id in cdr: " + campaign_id);
            }
        } catch (Exception e) {
            logger.info("Error in Update updateNTC status in cdr" + e);
        }
        return status;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public Integer getCampaginAnsweredBasedContactStatus(String campaignName, String tenantId, String disposition) {
        Integer maxVal;
//        String tenantId = TenantContext.getTenantId(); 

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_CONT_STATUS);
            Query queryObj = firstEntityManager
                    .createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_RT_ANSWERED_COUNT_IN_CDR);
            queryObj.setParameter("campaignname", campaignName);
            queryObj.setParameter("disposition", disposition);
            queryObj.setParameter("tenantId", tenantId);

            maxVal = (Integer) queryObj.getSingleResult();
            if (maxVal == null) {
                return 0;
            }
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getCampaign based Contact Status" + str.toString());
            return 0;
        }
        return maxVal;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized boolean insertOrUpdateQueueData(String queueName, Map<String, Integer> queueMetrics, String recUpdatedDateTime) throws Exception {
        boolean insertionStatus = false;
        String tenantId = TenantContext.getTenantId();

        try {
            Integer callOfferCount = queueMetrics.getOrDefault("callOfferCount", 0);
            Integer callAnsweredCount = queueMetrics.getOrDefault("callAnsweredCount", 0);
            Integer callAbandonedCount = queueMetrics.getOrDefault("callAbandonedCount", 0);

            Integer existingRecordCount = isDataAvailable(queueName, recUpdatedDateTime);

            if (existingRecordCount > 0) {
                Query updateQuery = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_QUEUE_DATA);
                updateQuery.setParameter("queueName", queueName);
                updateQuery.setParameter("callOfferCount", callOfferCount);
                updateQuery.setParameter("callAnsweredCount", callAnsweredCount);
                updateQuery.setParameter("callAbandonedCount", callAbandonedCount);
                updateQuery.setParameter("tenantId", tenantId);

                int rowsUpdated = updateQuery.executeUpdate();
                if (rowsUpdated > 0) {
                    logger.info("Queue Data Update Success for: {}. Rows affected: {}", queueName, rowsUpdated);
                    insertionStatus = true;
                } else {
                    logger.warn("Queue Data Update Failed for: {}. No rows updated.", queueName);
                }
            } else {
                Query insertQuery = firstEntityManager.createNativeQuery(CampaignQueryConstant.INSERT_QUEUE_DATA);
                insertQuery.setParameter("queueName", queueName);
                insertQuery.setParameter("callOfferCount", callOfferCount);
                insertQuery.setParameter("callAnsweredCount", callAnsweredCount);
                insertQuery.setParameter("callAbandonedCount", callAbandonedCount);
                insertQuery.setParameter("tenantId", tenantId);

                int rowsInserted = insertQuery.executeUpdate();
                if (rowsInserted > 0) {
                    logger.info("Queue Data Insertion Success for: {}. Rows inserted: {}", queueName, rowsInserted);
                    insertionStatus = true;
                } else {
                    logger.warn("Queue Data Insertion Failed for: {}. No rows inserted.", queueName);
                }
            }
        } catch (Exception e) {
            logger.error("Error occurred in insertOrUpdateQueueData for {} - {}", recUpdatedDateTime, e.getMessage(), e);
        }
        return insertionStatus;
    }

    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized Integer isDataAvailable(String queueName, String rec_updated_date_time) {
        Integer count = 0;
        String tenantId = TenantContext.getTenantId();

        try {
            String queryString = "SELECT COUNT(*) FROM ivx.queue_data_supervisor " +
                    "WHERE queue_name = :queueName AND TenantId = :tenantId  " +
                    "AND CAST(rec_updated_date_time AS DATE) = CAST(GETDATE() AS DATE)";
            Query query = firstEntityManager.createNativeQuery(queryString);
            query.setParameter("queueName", queueName);
            query.setParameter("tenantId", tenantId);

            count = ((Number) query.getSingleResult()).intValue();
        } catch (Exception e) {
            logger.error("Error occurred in isDataAvailable - " + e.getMessage(), e);
        }
        return count;
    }

    @Override
    @Transactional
    @Retryable(value = {DeadlockLoserDataAccessException.class, LockAcquisitionException.class}, maxAttempts = 3, backoff = @Backoff(delay = 3000))
    public synchronized List<QueueData> getAllQueueData(String recUpdatedDateTime) throws Exception {
        List<QueueData> queueDataList = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            // Extract the date part from recUpdatedDateTime
            String recUpdatedDate = recUpdatedDateTime.split(" ")[0]; // Extract the date part

            // Define the query to fetch data for all queue names for the given date
            String queryString = "SELECT queue_name, call_offer_count, call_answered_count, call_abandoned_count, rec_updated_date_time " +
                    "FROM ivx.queue_data_supervisor " +
                    "WHERE CAST(rec_updated_date_time AS DATE) = CAST(:recUpdatedDate AS DATE) AND TenantId = :tenantId  " +
                    "ORDER BY rec_updated_date_time DESC";

            Query query = firstEntityManager.createNativeQuery(queryString);
            query.setParameter("recUpdatedDate", recUpdatedDate); // Set the date part parameter
            query.setParameter("tenantId", tenantId);

            List<Object[]> results = query.getResultList();

            // Map results to QueueData
            for (Object[] row : results) {
                String qName = (String) row[0];
                Integer callOfferCount = ((Number) row[1]).intValue();
                Integer callAnsweredCount = ((Number) row[2]).intValue();
                Integer callAbandonedCount = ((Number) row[3]).intValue();
                Timestamp recUpdatedDateTimeTimestamp = (Timestamp) row[4];
                String recUpdatedDateTimeStr = recUpdatedDateTimeTimestamp.toString(); // Convert Timestamp to String

                QueueData queueData = new QueueData(qName, callOfferCount, callAnsweredCount, callAbandonedCount, recUpdatedDateTimeStr);
                queueDataList.add(queueData);
            }

            logger.info("queueDataList is : {}", queueDataList.toString());
        } catch (Exception e) {
            logger.error("Error occurred in getAllQueueData - " + e.getMessage(), e);
        }
        return queueDataList;
    }


    @Override
    @Transactional
    public boolean getCampaignisPreview(String campaignId) {
        boolean isUpdated = false;
        String tenantId = TenantContext.getTenantId();

        try {
            // Assume the query is set up to perform an update
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.IS_PREVIEW_CAMPAIGN_ID);
            queryObj.setParameter("campaign_id", campaignId);
            queryObj.setParameter("tenantId", tenantId);
            //			queryObj.setParameter("TenantId",tenantId);

            // Execute update and receive the number of affected rows
            Long resultCount = ((Number) queryObj.getSingleResult()).longValue();
            if (resultCount > 0) {
                isUpdated = true;
            } else {
                isUpdated = false;
            }
            logger.info("Yes , Campaign Id is for Preview : " + campaignId);  // Consider changing to logger.info or logger.debug if not an error
        } catch (Exception e) {
            logger.error("Error occurred in getCampaignisPreview for Campaign ID " + campaignId + ": " + e.getMessage());
//            throw e;  // Consider wrapping the exception in a more specific one if context needs clarification
        }
        return isUpdated;
    }


    @Transactional
    public List<String> getCampaignisPreviewLists() {
        List<String> previewCampaignIds = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.PREVIEW_CAMPAIGN_LIST);
            queryObj.setParameter("tenantId", tenantId);
            previewCampaignIds = queryObj.getResultList();
            if (!previewCampaignIds.isEmpty()) {
                logger.info("Campaign Ids for Preview list: " + previewCampaignIds);
            } else {
                logger.info("No Campaigns are in Preview mode.");
            }
        } catch (Exception e) {
            logger.error("Error occurred in fetching Campaign list of Preview for Campaign ID: " + e.getMessage());

        }
        return previewCampaignIds;
    }


    @Override
    public List<CampaignLiveStatus> getCampaignisPreviewList() {
        List<CampaignLiveStatus> previewCampaignIds = new ArrayList<>();


        try {
            List<String> previewList = getCampaignisPreviewLists();
            for (String campaignId : previewList) {
                CampaignLiveStatus campaignLiveStatus = new CampaignLiveStatus();
                campaignLiveStatus.setCampaignId(campaignId);
                campaignLiveStatus.setCampaignList(previewList);
                Map<String, List<CampaignWeekDetRequest>> campainWeekDetList = getCampaignWeekDet();
                List<Object[]> listStartEndTime = getCampaignStartEndDate(campaignId);
                if (listStartEndTime != null && !listStartEndTime.isEmpty()) {
                    for (Object[] objTime : listStartEndTime) {
                        java.sql.Date startDate = (java.sql.Date) objTime[0];
                        java.sql.Date endDate = (java.sql.Date) objTime[1];
                        java.sql.Time startTime = (java.sql.Time) objTime[2];
                        java.sql.Time endTime = (java.sql.Time) objTime[3];
                        campaignLiveStatus.setStartDate(startDate.toString());
                        campaignLiveStatus.setEndDate(endDate.toString());
                        campaignLiveStatus.setStartTime(startTime.toString());
                        campaignLiveStatus.setEndTime(endTime.toString());
                        campaignLiveStatus.setCampaignName("");
                        campaignLiveStatus.setCampaignStatus(getFrontCampaignStatus(campaignId));
                        campaignLiveStatus.setTenantId(TenantContext.getTenantId());
                    }
                }

                if (campainWeekDetList != null && campainWeekDetList.containsKey(campaignId)) {
                    campaignLiveStatus.setWeekDaysTime(campainWeekDetList.get(campaignId));
                }

                previewCampaignIds.add(campaignLiveStatus);
            }
        } catch (Exception e) {
            logger.error("Error occurred in fetching Campaign list of Preview for Campaign ID: " + e.getMessage());
        }
        return previewCampaignIds;
    }


    @Override
    @Transactional
    public String isIVRCampaign(String campaignId) {
        String value = "";  // Default return value as a String
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.IS_IVR_CAMPAIGN_ID);
            queryObj.setParameter("tenantId", tenantId);
            queryObj.setParameter("campaign_id", campaignId);
            Long count = ((Number) queryObj.getSingleResult()).longValue();
            if (count > 0) {
                value = "IVR based CBM";
                logger.info("Yes, Campaign ID is for IVR: " + campaignId);
            } else {
                value = "NO";
                logger.info("Campaign ID is for Agent based : " + campaignId);
            }
        } catch (Exception e) {
            logger.error("Error occurred in isIVRCampaign for Campaign ID " + campaignId + ": " + e.getMessage());
        }
        return value;
    }

    @Override
    public Map<String, String> tablePurging() {
        Map<String, String> resultMap = new LinkedHashMap<>(); // Maintain order of execution

        List<String> procedures = Arrays.asList(

                "T_sp_MoveDataToHistorical_agent_ui_logs ",
                "T_sp_MoveDataToHistorical_AgentActivity ",
                "T_sp_MoveDataToHistorical_AgentHangup ",
//                "sp_MoveDataToHistorical_AgentInteraction",
                "T_sp_MoveDataToHistorical_AgentMobileUserHangup ",
                "T_sp_MoveDataToHistorical_AgentUpdateStatus ",
                "T_sp_MoveDataToHistorical_CallDetailReport ",
                "T_sp_MoveDataToHistorical_CallRetry ",
                "T_sp_MoveDataToHistorical_ContactDet ",
                "T_sp_MoveDataToHistorical_LoginDetails ",
                "T_sp_MoveDataToHistorical_QueueEventDet ",
                "T_sp_MoveDataToHistorical_UserNotifications ",
                "T_sp_MoveDataToHistorical_UserMissedCalls"


        );
        String tenantId = TenantContext.getTenantId();


        try {
            for (String procedure : procedures) {
                try {
                    String sql = "Exec " + procedure + " ?";
                    String message = firstJdbcTemplate.queryForObject(sql, String.class, tenantId);
                    resultMap.put(procedure, message);
                } catch (Exception e) {
                    resultMap.put(procedure, "Error: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            // Clear the map if any unexpected exception occurs
            logger.error("Error on tablePurging : " + e.getMessage());
            resultMap.clear();
            resultMap.put("System Error", "Unexpected failure: " + e.getMessage());
        }

        return resultMap; // Return results before clearing for email sending
    }

    public List<Map<String, Object>> deleteOldRecords() {
        List<Map<String, Object>> results = new ArrayList<>();
        String tenantId = TenantContext.getTenantId();

        try {
            // Execute Stored Procedure
            String sql = "EXEC T_sp_Delete_Old_Records ?";
            firstJdbcTemplate.execute(sql, (PreparedStatementCallback<Boolean>) ps -> {
                ps.setString(1, tenantId);

                return ps.execute();
            });

//            results = firstJdbcTemplate.queryForList(sql);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Error executing stored procedure on old record delete: " + e.getMessage());
        }
        return results;
    }

    @Override
    @Transactional
    public boolean updateLastExecutionTimeInDB(long executionTime) {
        String tenantId = TenantContext.getTenantId();

        Query queryObj = firstEntityManager.createNativeQuery(
                "INSERT INTO ivx.execution_log (last_execution_time,TenantId) VALUES (:executionTime,:tenantId)"
        );
        queryObj.setParameter("executionTime", executionTime);
        queryObj.setParameter("tenantId", tenantId);
        return queryObj.executeUpdate() > 0;
    }


    @Override
    @Transactional
    public long getLastExecutionTimeFromDB() {
        String tenantId = TenantContext.getTenantId();

        try {
            String sql = "SELECT TOP 1 last_execution_time FROM ivx.execution_log  AND TenantId = :tenantId ORDER BY last_execution_time DESC";
            Query query = firstEntityManager.createNativeQuery(sql);
            query.setParameter("tenantId", tenantId);
            Object result = query.getSingleResult();
            return result != null ? ((Number) result).longValue() : 0;
        } catch (Exception e) {
            logger.error("Failed to fetch last execution time from DB. Returning default value (0). Error: {}", e.getMessage(), e);
            return 0; // Default to 0 if no records exist or an error occurs
        }
    }


    @Override
    public String getSLAGOAL(String skillName) {
        String tenantId = TenantContext.getTenantId();

        String sql = "SELECT [ServiceLevelGoal] FROM ivx.[skillset_det_new] where skillName=:skillName AND TenantId = :tenantId ";
        Query queryObj = firstEntityManager.createNativeQuery(sql);
        queryObj.setParameter("skillName", skillName);
        queryObj.setParameter("tenantId", tenantId);
        try {
            // Execute the query and retrieve a single result
            Object result = queryObj.getSingleResult();
            return result != null ? result.toString() : "0";
        } catch (Exception e) {
            e.printStackTrace();
            return "0"; // or handle the exception as needed
        }
    }

    @Override
    public Object getContactDetailReportCount(ReportRequest reportRequest) {
        Object result = "0";
        StringBuilder query = null;
        String tenantId = TenantContext.getTenantId();

        try {
            query = new StringBuilder(CampaignQueryConstant.GET_CONTACT_DET_REPORT_COUNT);
            if (reportRequest.getStartDate() != null && !reportRequest.getStartDate().isEmpty()
                    && reportRequest.getEndDate() != null && !reportRequest.getEndDate().isEmpty()) {
                query.append(" cast(rec_upt_date as date) between :startDate and :endDate and ");
            }
            if (reportRequest.getCampaignId() != null && !reportRequest.getCampaignId().isEmpty()) {
                query.append(" campaign_id=:name and ");
            }
            if (reportRequest.getContactNo() != null && !reportRequest.getContactNo().isEmpty()) {
                query.append(" customer_mobile_number=:customer_mobile_number and ");
            }
            if (reportRequest.getCallerChoice() != null && !reportRequest.getCallerChoice().isEmpty()) {
                query.append(" caller_response=:callerResponse and ");
            }
            query.append(" call_status is not null ");
            Query queryObj = firstEntityManager.createNativeQuery(query.toString());
            queryObj.setParameter("tenantId", tenantId);

            if (reportRequest.getStartDate() != null && !reportRequest.getStartDate().isEmpty()
                    && reportRequest.getEndDate() != null && !reportRequest.getEndDate().isEmpty()) {
                queryObj.setParameter("startDate", reportRequest.getStartDate());
                queryObj.setParameter("endDate", reportRequest.getEndDate());
            }
            if (reportRequest.getCampaignId() != null && !reportRequest.getCampaignId().isEmpty()) {
                queryObj.setParameter("name", reportRequest.getCampaignId());
            }
            if (reportRequest.getContactNo() != null && !reportRequest.getContactNo().isEmpty()) {
                queryObj.setParameter("customer_mobile_number", reportRequest.getContactNo());
            }
            if (reportRequest.getCallerChoice() != null && !reportRequest.getCallerChoice().isEmpty()) {
                queryObj.setParameter("callerResponse", reportRequest.getCallerChoice());
            }
            result = (Object) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getContactDetailReportCount" + e);
            return result;
        }
        return result;
    }


    @Override
    @Transactional
    public Object getSummaryReportDetCount(ReportRequest reportRequest) {
        Object count = null;
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_SUMMARY_REPORT_DET_COUNT);
            queryObj.setParameter("startDate", reportRequest.getStartDate());
            queryObj.setParameter("endDate", reportRequest.getEndDate());
            queryObj.setParameter("name", reportRequest.getCampaignId());
            queryObj.setParameter("tenantId", tenantId);

            count = queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getSummaryReportDetCount" + e);
            return count;
        }
        return count;
    }

    @Override
    public Object getRealTimeDataCount(String userGroup) {
        Object maxVal = "0";
        String tenantId = TenantContext.getTenantId();

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_COUNT);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_RT_BY_USERGROUP_COUNT);
            queryObj.setParameter("userGroup", userGroup);
            queryObj.setParameter("tenantId", tenantId);

            maxVal = (Object) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getRealTimeDataCount based Contact Count" + str.toString());
            return "0";
        }
        return maxVal;
    }


    public Object getRealTimeDataCountALL() {
        Object maxVal = "0";
        String tenantId = TenantContext.getTenantId();

        try {
            // Query queryObj =
            // firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_BASED_COUNT);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPAIGN_DET_RT_COUNT);
            queryObj.setParameter("tenantId", tenantId);

            maxVal = (Object) queryObj.getSingleResult();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getRealTimeDataCount based Contact Count" + str.toString());
            return "0";
        }
        return maxVal;
    }

    @Override
    @Transactional
    public List<String> getSkillIIdbyQueueId(String skillsetId) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_QUEUEID_BY_SKILLSETID);
            queryObj.setParameter("skillsetId", skillsetId);
            queryObj.setParameter("tenantId", tenantId);

            return queryObj.getResultList();
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl::getRealTimeDataCount based Contact Count" + str);
        }
        return null;
    }


    public boolean isPresent(String name, String table) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query queryObj = null;
            if ("campaignDet".equalsIgnoreCase(table)) {
                queryObj = firstEntityManager.createNativeQuery("SELECT count(1) FROM ivx.[campaign_det] WHERE name =:name and TenantId=:tenantId ");
            } else if ("DispositionDet".equalsIgnoreCase(table)) {
                queryObj = firstEntityManager.createNativeQuery("SELECT count(1) FROM ivx.[disposition_management] WHERE dispositionName =:name and TenantId=:tenantId");
            } else if ("skillset".equalsIgnoreCase(table)) {
                queryObj = firstEntityManager.createNativeQuery("SELECT count(1) FROM ivx.[skillset_det_new] WHERE skillName =:name and TenantId=:tenantId");
            } else if ("UserManagementDet".equalsIgnoreCase(table)) {
                queryObj = firstEntityManager.createNativeQuery("SELECT count(1) FROM ivx.[usermanagement_det] WHERE UserId =:name and TenantId=:tenantId");
            } else if ("UsergroupDet".equalsIgnoreCase(table)) {
                queryObj = firstEntityManager.createNativeQuery("SELECT count(1) FROM ivx.[usergroup_det] WHERE usergroupName =:name and TenantId=:tenantId");
            } else if ("dncdet".equalsIgnoreCase(table)) {
                queryObj = firstEntityManager.createNativeQuery("SELECT count(1) FROM ivx.DNC_Details where DNC_Name =:name  and TenantId=:tenantId");
            }
            queryObj.setParameter("name", name);
            queryObj.setParameter("tenantId", tenantId);

            Long result = ((Number) queryObj.getSingleResult()).longValue();
            return result > 0;

        } catch (Exception e) {
            System.err.println("Error occurred in isPresent: " + e.getMessage()); // Replace with logger if needed
            return false;
        }
    }

    @Override
    @Transactional
    public boolean updateCallDetailbySP(UpdateCallDetRequest updateCallDetRequest) {
        try {
            String sql = "EXEC T_InsertCallLog ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?";

            logger.info("🔁 Calling T_InsertCallLog with actionId: {}, phone: {}, disposition: {}, uniqueId: {} ",
                    updateCallDetRequest.getActionid(),
                    updateCallDetRequest.getPhone(),
                    updateCallDetRequest.getDisposition(),
                    updateCallDetRequest.getUniqueid()
            );

            boolean result = firstJdbcTemplate.execute(sql, (PreparedStatementCallback<Boolean>) ps -> {
                ps.setObject(1, updateCallDetRequest.getActionid(), Types.VARCHAR);
                ps.setObject(2, updateCallDetRequest.getPhone(), Types.VARCHAR);
                ps.setObject(3, updateCallDetRequest.getDisposition(), Types.VARCHAR);
                ps.setObject(4, updateCallDetRequest.getCallduration(), Types.VARCHAR);
                ps.setObject(5, updateCallDetRequest.getHangupcode(), Types.VARCHAR);
                ps.setObject(6, String.valueOf(updateCallDetRequest.getRetryCount()), Types.VARCHAR);
                ps.setObject(7, updateCallDetRequest.getCallerResponse(), Types.VARCHAR);
                ps.setObject(8, updateCallDetRequest.getSurveyrating(), Types.VARCHAR);
                ps.setObject(9, updateCallDetRequest.getSMS_Triggered(), Types.VARCHAR);
                ps.setObject(10, updateCallDetRequest.getCallStartTime(), Types.VARCHAR);
                ps.setObject(11, updateCallDetRequest.getCallEndTime(), Types.VARCHAR);
                ps.setObject(12, updateCallDetRequest.getDialstatus(), Types.VARCHAR);
                ps.setObject(13, updateCallDetRequest.getHangupreason(), Types.VARCHAR);
                ps.setObject(14, updateCallDetRequest.getHanguptext(), Types.VARCHAR);
                ps.setObject(15, updateCallDetRequest.getCallanswer(), Types.VARCHAR);
                ps.setObject(16, updateCallDetRequest.getCalltalktime(), Types.VARCHAR);
                ps.setObject(17, updateCallDetRequest.getPbxExt(), Types.VARCHAR);
                ps.setObject(18, updateCallDetRequest.getTenantId(), Types.VARCHAR);
                ps.setObject(19, updateCallDetRequest.getUniqueid(), Types.VARCHAR);
                ps.setObject(20,updateCallDetRequest.getDispositionSide(),Types.VARCHAR);

                return ps.execute();
            });

            logger.info("✅ T_InsertCallLog executed for actionId: {}, result: {}", updateCallDetRequest.getActionid(), result);
            return true;
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("❌ Error occurred in CampaignDaoImpl::updateCallDetail for actionId: {}. StackTrace: {}",
                    updateCallDetRequest.getActionid(), str.toString());
            return false;
        }
    }


//    @Override
//    @Transactional
//    public boolean updateCallDetailbySP(UpdateCallDetRequest updateCallDetRequest) {
//
//
//        try {
//            String sql = "EXEC T_InsertCallLog ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?";
//
//            firstJdbcTemplate.execute(sql, (PreparedStatementCallback<Boolean>) ps -> {
//                ps.setObject(1, updateCallDetRequest.getActionid(), Types.VARCHAR);
//                ps.setObject(2, updateCallDetRequest.getPhone(), Types.VARCHAR);
//                ps.setObject(3, updateCallDetRequest.getDisposition(), Types.VARCHAR);
//                ps.setObject(4, updateCallDetRequest.getCallduration(), Types.VARCHAR);
//                ps.setObject(5, updateCallDetRequest.getHangupcode(), Types.VARCHAR);
//                ps.setObject(6, String.valueOf(updateCallDetRequest.getRetryCount()), Types.VARCHAR);
//                ps.setObject(7, updateCallDetRequest.getCallerResponse(), Types.VARCHAR);
//                ps.setObject(8, updateCallDetRequest.getSurveyrating(), Types.VARCHAR);
//                ps.setObject(9, updateCallDetRequest.getSMS_Triggered(), Types.VARCHAR);
//                ps.setObject(10, updateCallDetRequest.getCallStartTime(), Types.VARCHAR);
//                ps.setObject(11, updateCallDetRequest.getCallEndTime(), Types.VARCHAR);
//                ps.setObject(12, updateCallDetRequest.getDialstatus(), Types.VARCHAR);
//                ps.setObject(13, updateCallDetRequest.getHangupreason(), Types.VARCHAR);
//                ps.setObject(14, updateCallDetRequest.getHanguptext(), Types.VARCHAR);
//                ps.setObject(15, updateCallDetRequest.getCallanswer(), Types.VARCHAR);
//                ps.setObject(16, updateCallDetRequest.getCalltalktime(), Types.VARCHAR);
//                ps.setObject(17, updateCallDetRequest.getPbxExt(), Types.VARCHAR);
//                ps.setObject(18, updateCallDetRequest.getTenantId(), Types.VARCHAR);
//                ps.setObject(19, updateCallDetRequest.getUniqueid(), Types.VARCHAR);
//
//
//                return ps.execute();
//            });
//            logger.info("Successfully updated call detail for actionId: " + updateCallDetRequest.getActionid());
//            return true; // Return true if at least one row is inserted
//        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
//            logger.error("Error occurred in CampaignDaoImpl::updateCallDetail " + str.toString());
//            return false;
//        }
//    }

    @Override
    public boolean updateCallStatus(String destinationChannel, String dialStatus, String actionId) {


        String sql = "UPDATE [ivx].[contact_det_new_1] " +
                "SET channelId = :channelId " +
                "WHERE actionId = :actionId  ";

        try {
            Query query = firstEntityManager.createNativeQuery(sql);
            // Map dialStatus to database call_status value
            String callStatus;
            switch (dialStatus.toUpperCase()) {
                case "NO ANSWER":
                    callStatus = "NO ANSWER";
                    break;
                case "RINGING":
                    callStatus = "RINGING";
                    break;
                case "NOANSWER":
                    callStatus = "NO ANSWER";
                    break;
                case "BUSY":
                    callStatus = "BUSY";
                    break;
                case "ANSWERED":
                    callStatus = "ANSWERED";
                    break;
                case "ABANDONED":
                    callStatus = "ABANDONED";
                    break;
                default:
                    callStatus = "InProgress";
            }
            logger.info("Call Status based on the asterisk {} ", callStatus);

//            query.setParameter("callStatus", callStatus);
            query.setParameter("channelId", destinationChannel != null ? destinationChannel : "");
            query.setParameter("actionId", actionId);

            int rowsUpdated = query.executeUpdate();
            return rowsUpdated > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    @Transactional
    public QueueConfig getQueueConfig(String queueName) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query query = firstEntityManager.createNativeQuery(
                    CampaignQueryConstant.GET_QUEUE_CONFIG_BY_NAME
            );

            query.setParameter("queueName", queueName);
            query.setParameter("tenantId", tenantId);

            Object[] result = (Object[]) query.getSingleResult();

            QueueConfig config = new QueueConfig();
            config.setActionid((String) result[0]);
            config.setName((String) result[1]);
            config.setQueueName((String) result[2]);
            config.setCustomerCode((String) result[3]);
            config.setMusiconhold((String) result[4]);
            config.setTimeout((String) result[5]);
            config.setRinginuse((String) result[6]);
            config.setRetry((String) result[7]);
            config.setWrapuptime((String) result[8]);
            config.setAutofill((String) result[9]);
            config.setMaxlen((String) result[10]);
            config.setStrategy((String) result[11]);
            config.setJoinempty((String) result[12]);
            config.setLeavewhenempty((String) result[13]);
            config.setReportholdtime((String) result[14]);
            config.setAnnouncementstatus((String) result[15]);
            config.setAnnoucementPath((String) result[16]);
            config.setSkillsetid((String) result[17]);
            config.setTenantId(tenantId);
            config.setQueueMq((String) result[19]);

            logger.info("Fetched QueueConfig for queue_name [{}]: {}", queueName, config);
            return config;

        } catch (NoResultException e) {
            logger.warn("No QueueConfig found for queue_name: {}", queueName);
            return null;
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error in getQueueConfig: {}", str.toString());
            return null;
        }
    }

    @Override
    public String getStrategy(String campaignId) {
        String tenantId = TenantContext.getTenantId();

        String sql = "SELECT routingStrategy FROM [ivx].[campaign_det] WHERE campaign_id = :campaignId AND TenantId = :tenantId ";

        Query queryObj = firstEntityManager.createNativeQuery(sql);
        queryObj.setParameter("campaignId", campaignId);
        queryObj.setParameter("tenantId", tenantId);
        try {
            Object result = queryObj.getSingleResult();
            return result != null ? result.toString() : "rrmemory";
        } catch (Exception e) {
            logger.error("Error in getStrategy: {}", e.getMessage());
            return "rrmemory"; // Default fallback or log as required
        }
    }

    @Override

    @Transactional
    public InboundRouteConfig getInboundRouteConfig(String id) {
        String tenantId = TenantContext.getTenantId();

        try {
            Query query = firstEntityManager.createNativeQuery(
                    "SELECT id, name, description, inbound_dnid, inbound_location, inbound_dst, customer_code, status " +
                            "FROM ivx.inboundroute WHERE id = :id AND TenantId = :tenantId "
            );

            query.setParameter("id", id);
            query.setParameter("tenantId", tenantId);
            Object[] result = (Object[]) query.getSingleResult();

            InboundRouteConfig config = new InboundRouteConfig();
            config.setId(result[0] != null ? result[0].toString() : null);
            config.setName(result[1] != null ? result[1].toString() : null);
            config.setDescription(result[2] != null ? result[2].toString() : null);
            config.setInboundDnid(result[3] != null ? result[3].toString() : null);
            config.setInboundLocation(result[4] != null ? result[4].toString() : null);
            config.setInboundDst(result[5] != null ? result[5].toString() : null);
            config.setCustomerCode(result[6] != null ? result[6].toString() : null);
            config.setStatus(result[7] != null ? result[7].toString() : null);

            logger.info("Fetched InboundRouteConfig for id [{}]: {}", id, config);
            return config;

        } catch (NoResultException e) {
            logger.warn("No InboundRouteConfig found for id: {}", id);
            return null;
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error in getInboundRouteConfig: {}", str.toString());
            return null;
        }
    }

    @Override
    @Transactional
    public int updateRecording(String channel, String filename, String actionId) {
        String tenantId = TenantContext.getTenantId();

        try {
            logger.info("📥 Inserting recording — Channel: {}, Filename: {}, ActionId: {}", channel, filename, actionId);

            String sql = "INSERT INTO ivx.call_recordings (channel, recording_filename, action_id, action_unique_id) " +
                    "VALUES (:channel, :filename, :actionId, :action_unique_id)";

            String actionSplitId = "";
            if (actionId != null && actionId.contains("_")) {
                actionSplitId = actionId.split("_")[0];
            } else {
                actionSplitId = actionId;
            }

            logger.debug("🔍 Extracted actionSplitId: {}", actionSplitId);  // Print split ID for debugging

            int insertedCount = firstEntityManager.createNativeQuery(sql)
                    .setParameter("channel", channel)
                    .setParameter("filename", filename)
                    .setParameter("actionId", actionSplitId)
                    .setParameter("action_unique_id", actionId)
                    .executeUpdate();

            logger.info("✅ Insert successful — Rows inserted: {}", insertedCount);
            return insertedCount;

        } catch (Exception e) {
            logger.error("❌ Error while inserting recording — Channel: {}, ActionId: {}, Error: {}",
                    channel, actionId, e.getMessage(), e);
            return 0;
        }
    }

    @Override
    @Transactional
    public boolean originateActionFailed(String actionId) {
//        String tenantId = TenantContext.getTenantId();

        String sql = "UPDATE [ivx].[contact_det_new_1] " +
                "SET rec_upt_date = GETDATE(),call_status = 'FAILED' " +
                "WHERE actionId = :actionId";
        try {
            Query query = firstEntityManager.createNativeQuery(sql);
            query.setParameter("actionId", actionId);
//            query.setParameter("tenantId", tenantId);
            int rowsUpdated = query.executeUpdate();
            return rowsUpdated > 0;
        } catch (Exception e) {
            logger.error("Error updating call_status for actionId {}: {}", actionId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional
    public SkillsetInfo fetchAndCacheSkillset(String normalizedDid) {
        try {
            logger.info("🔄 Fetching skillset for DID: {} from DB", normalizedDid);

            Query query = firstEntityManager.createNativeQuery(
                    CampaignQueryConstant.FETCH_SKILLSET_QUERY
            );
            query.setParameter("id", normalizedDid);

            Object[] result = (Object[]) query.getSingleResult();

            if (result != null && result.length >= 3) {
                String name = (String) result[0];
                String inboundLocation = (String) result[1];
                String inboundnormalizedDid = (String) result[2];
                String tenantId = (String) result[3];

                SkillsetInfo skillsetInfo = new SkillsetInfo();
                skillsetInfo.setSkillset(name);                // Directly set name
                skillsetInfo.setStrategy(inboundLocation);     // Directly set inbound_location
                skillsetInfo.setDidNumber(inboundnormalizedDid);      // Set DID
                skillsetInfo.setTenantId(tenantId);

                // Cache the result
                logger.info("DB result: {} -> {}", normalizedDid, skillsetInfo);

                return skillsetInfo;
            } else {
                logger.warn("⚠️ No result found in DB for DID: {}", normalizedDid);
                return null;
            }

        } catch (NoResultException nre) {
            logger.warn("⚠️ No matching record in DB for DID: {}", normalizedDid);
            return null;

        } catch (Exception ex) {
            logger.error("❌ Error fetching skillset for DID: {}. Reason: {}", normalizedDid, ex.getMessage(), ex);
            return null;
        }
    }

    @Override
    @Transactional
    public String inboundCRMInsertorUpdate(direct_inbound_call callDial) {
        String actionId = null;
        try {
            actionId = callDial.getLinkedid();

            String sql = "EXEC InsertorUpdateInBoundCrm ?, ?, ?, ?,?,?";

            firstJdbcTemplate.execute(sql, (PreparedStatementCallback<Boolean>) ps -> {
                ps.setString(1, callDial.getLinkedid());                // @linkedid
                ps.setString(2, callDial.getEnterInSystem());           // @enterInSystem
                ps.setString(3, callDial.getInboundcallerchannelid());  // @inboundcallerchannelid
                ps.setString(4, callDial.getCustomer());
                ps.setString(5, callDial.getTenantId());
                ps.setString(6, callDial.getSkillset());// @customer
                return ps.execute();
            });
            logger.info("Successfully insert or update crm for inbound on actionId: " + actionId);
            return "Successfully insert or update crm for inbound on actionId: " + actionId;

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred in CampaignDaoImpl::inboundCRMInsertorUpdate " + str.toString());
            return "Error occurred in CampaignDaoImpl::inboundCRMInsertorUpdate : " + actionId;
        }
    }


    @Override
    public List<String> getMobileNumbers(String campaignId) {
        Query query = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_CAMPIAGN_CONTACT_DET);

        query.setParameter("campaignId", campaignId);

        List<Object> rawNumbers = query.getResultList();

        return rawNumbers.stream()
                .map(Object::toString)
                .map(num -> {
                    String digits = num.replaceAll("\\D", "");
                    if (digits.length() > 11) {
                        return digits.substring(digits.length() - 11);
                    } else if (digits.length() == 10) {
                        return "0" + digits;
                    } else {
                        return digits;
                    }
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public int insertDialplanCallLog(String actionId, Timestamp enterIntoSystem, Timestamp disconnectTime,
                                     String status, String channel, String customerNo) {
        try {
            logger.info("📥 Starting call log insert — ActionId: {}, EnterIntoSystem: {}, DisconnectTime: {}, Channel: {}, Status: {}, Customer No: {}",
                    actionId, enterIntoSystem, disconnectTime, channel, status, customerNo);


            // Extract split ID if actionId contains "_"
            String actionSplitId = (actionId != null && actionId.contains("_"))
                    ? actionId.split("_")[0]
                    : actionId;

            logger.debug("🔍 Extracted actionSplitId: {}", actionSplitId);

            String sql = "INSERT INTO ivx.dialplan_call_log " +
                    "(actionId, enterIntoSystem, disconnectTime, status, channel,customerNo) " +
                    "VALUES (:actionId, :enterIntoSystem, :disconnectTime, :status, :channel,:customerNo)";

            int insertedCount = firstEntityManager.createNativeQuery(sql)
                    .setParameter("actionId", actionSplitId)
                    .setParameter("enterIntoSystem", enterIntoSystem)
                    .setParameter("disconnectTime", disconnectTime)
                    .setParameter("status", status)
                    .setParameter("channel", channel).setParameter("customerNo", customerNo)
                    .executeUpdate();

            logger.info("✅ Insert successful — Rows inserted: {}", insertedCount);
            return insertedCount;

        } catch (Exception e) {
            logger.error("❌ Error inserting call log — ActionId: {}, Channel: {}, Error: {}",
                    actionId, channel, e.getMessage(), e);
            return 0;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Map<String, List<String>>> getSupervisorSkillsets(String optionalTenantId) {
        Map<String, Map<String, List<String>>> resultMap = new HashMap<>();

        try {
            logger.info("🔍 Fetching supervisor-skillset mapping for {}",
                    optionalTenantId != null ? "Tenant: " + optionalTenantId : "all tenants");

            String queryStr = (optionalTenantId != null && !optionalTenantId.trim().isEmpty()) ?
                    CampaignQueryConstant.GET_SUPERVISOR_SKILLSETS_BY_TENANT :
                    CampaignQueryConstant.GET_SUPERVISOR_SKILLSETS_ALL_TENANTS;

            Query query = firstEntityManager.createNativeQuery(queryStr);
            if (queryStr.contains(":tenantId")) {
                query.setParameter("tenantId", optionalTenantId);
            }

            List<Object[]> resultList = query.getResultList();

            for (Object[] row : resultList) {
                String tenantId = row[0] != null ? row[0].toString() : "";
                String supervisor = row[1] != null ? row[1].toString() : "";
                String skillset = row[2] != null ? row[2].toString() : "";

                resultMap
                        .computeIfAbsent(tenantId, k -> new HashMap<>())
                        .computeIfAbsent(supervisor, k -> new ArrayList<>())
                        .add(skillset);
            }

            logger.info("✅ Fetched {} tenant(s).", resultMap.size());

        } catch (Exception e) {
            logger.error("❌ Error fetching supervisor-skillset mapping: {}", e.getMessage(), e);
        }

        return resultMap;
    }


    @Transactional(readOnly = true)
    public String getQueueDetailsCount(QueueDetailRequest request) {

        logger.info(
                "On QueueDetailsCount {} ", request.toString()
        );


        String sql = "EXEC dbo.GetQueueEventsWithFilterAndCount ?, ?, ?";

        try {
            // Parse and sanitize parameters
            String startDateStr = request.getStartDate();
            String endDateStr = request.getEndDate();
            String customerNo = request.getCustomerNo();

            Date startDate = null;
            Date endDate = null;

            try {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd"); // adjust to match your date format (e.g., yyyy-MM-dd'T'HH:mm:ss)

                if (startDateStr != null && !startDateStr.trim().isEmpty()) {
                    logger.info("📥 Parsing startDate: {}", startDateStr.trim());
                    startDate = sdf.parse(startDateStr.trim());
                    logger.info("✅ Parsed startDate to: {}", startDate);
                } else {
                    logger.info("ℹ No startDate provided or empty.");
                }

                if (endDateStr != null && !endDateStr.trim().isEmpty()) {
                    logger.info("📥 Parsing endDate: {}", endDateStr.trim());
                    endDate = sdf.parse(endDateStr.trim());
                    logger.info("✅ Parsed endDate to: {}", endDate);
                } else {
                    logger.info("ℹ No endDate provided or empty.");
                }

            } catch (Exception e) {
                logger.error("❌ Failed to parse date. Input value: startDate='{}', endDate='{}'. Error: {}",
                        startDateStr, endDateStr, e.getMessage(), e);
            }

            logger.info("📥 Calling GetQueueEventsWithFilterAndCount with parameters:");
            logger.info("➡ StartDate: {}", startDate != null ? startDate : "NULL");
            logger.info("➡ EndDate: {}", endDate != null ? endDate : "NULL");
            logger.info("➡ CustomerNo: {}", (customerNo != null && !customerNo.isEmpty()) ? customerNo : "NULL");

            // Execute SP and fetch count directly as String
            String totalCount = firstJdbcTemplate.queryForObject(
                    sql,
                    new Object[]{
                            (startDateStr != null) ? new java.sql.Date(startDate.getTime()) : null, // @StartDate
                            (startDateStr != null) ? new java.sql.Date(endDate.getTime()) : null,     // @EndDate
                            customerNo                                                            // @CustomerLast9
                    },
                    String.class
            );

            logger.info("✅ Retrieved total count: {}", totalCount);

            // Return total count directly
            return (totalCount != null) ? totalCount : "0";

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("❌ Exception in getQueueEventsCount: {}", str.toString());
            return "0"; // Return "0" in case of error
        }
    }

    @Override
    public String getNextSurveycdn() {
        try {
            String sql = "SELECT NEXT VALUE FOR [ivx].[surveycdn_seq]";

            Query query = firstEntityManager.createNativeQuery(sql);
            Number nextVal = (Number) query.getSingleResult();

            String value = String.valueOf(nextVal.intValue());
            logger.info("[✅] Next surveycdn sequence value: {}", value);

            return value;

        } catch (Exception e) {
            logger.error("[💥] Error getting next surveycdn sequence value", e);
            return "1"; // fallback value
        }
    }


    public void processAbandonedCallbacks() {
        logger.info("On processAbandonedCallbacks");
        String sql = "SELECT actionId, enterIntoSystem, status, customerNo " +
                "FROM ivx.dialplan_call_log " +
                "WHERE status <> 'OnQueue' and processed <> 'Y'";

        Query query = firstEntityManager.createNativeQuery(sql);

        try {
            @SuppressWarnings("unchecked")
            List<Object[]> results = query.getResultList();
            int success = 0, failed = 0;
            List<String> processedActionIds = new ArrayList<>();
            if (results != null && !results.isEmpty()) {
                logger.info("Fetched {} abandoned callback requests", results.size());
                for (Object[] record : results) {
                    CallbackRequest callbackRequest = new CallbackRequest();
                    String contactID = getcontactIDSequence();

                    String actionId =record[0] != null ? record[0].toString() : null;
                    callbackRequest.setID(String.valueOf(getNextCallbackId()));
                    callbackRequest.setSequenceID(actionId); // enterIntoSystem
                    callbackRequest.setContactId(contactID); // actionId
                    callbackRequest.setOriginator(record[3] != null ? record[3].toString() : null); // customerNo
                    callbackRequest.setSkillsetID("1");
                    callbackRequest.setSkillSet(record[2] != null ? record[2].toString() : null); // status
                    callbackRequest.setOriginatedStamp(record[1] != null
                            ? record[1].toString().substring(0, Math.min(record[1].toString().length(), 10))
                            : null); // disconnectTime
                    callbackRequest.setCreatedDate(LocalDate.now().toString());

                    try {
                        createCallback(callbackRequest);
//                        logger.info("On CallBack - "+callbackRequest.toString());
                        processedActionIds.add(actionId);
                        success++;
                        logger.info("[✅] Callback created for abandoned call.contactID = {} actionId={} ", contactID,callbackRequest.getSequenceID());
                    } catch (Exception ex) {
                        failed++;
                        logger.error("[💥] Failed to create callback for abandoned call. contactID={}, request={}",
                                contactID, callbackRequest, ex.getMessage());
                    }
                }
                processActionIdasprocessed(processedActionIds);
                logger.info("Abandoned callback processing done. total={}, success={}, failed={}",
                        results.size(), success, failed);

            } else {
                logger.info("No abandoned callback requests found.");
            }
        } catch (Exception e) {
            logger.error("Error fetching abandoned callback requests: {}", e.getMessage());
        }
    }

//    private void processActionIdasprocessed(List<String> processedActionIds) {
//        if (!processedActionIds.isEmpty()) {
//            String inClause = processedActionIds.stream()
//                    .filter(Objects::nonNull)
//                    .map(id -> "'" + id.replace("'", "''") + "'")
//                    .collect(Collectors.joining(","));
//
//            String updateSql = "UPDATE ivx.dialplan_call_log " +
//                    "SET processed = 'Y', processedOn = GETDATE() " +
//                    "WHERE actionId IN (" + inClause + ")";
//            int updated = firstEntityManager.createNativeQuery(updateSql).executeUpdate();
//            logger.info("Marked {} dialplan_call_log rows as processed. amd query {} ", updated,updateSql);
//        }
//    }
    private static final int BATCH_SIZE = 500; // stay under SQL Server param limit

    private void processActionIdasprocessed(List<String> processedActionIds) {
        if (processedActionIds == null || processedActionIds.isEmpty()) {
            logger.info("No actionIds provided to mark as processed.");
            return;
        }

        try {
            // filter + clean
            List<String> ids = processedActionIds.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .toList();

            if (ids.isEmpty()) {
                logger.info("No valid actionIds after filtering.");
                return;
            }

            int totalUpdated = 0;
            int batchCount = 0;

            for (int i = 0; i < ids.size(); i += BATCH_SIZE) {
                List<String> batch = ids.subList(i, Math.min(i + BATCH_SIZE, ids.size()));
                batchCount++;

                // placeholders (?, ?, ?)
                String placeholders = String.join(",", java.util.Collections.nCopies(batch.size(), "?"));
                String sql = "UPDATE ivx.dialplan_call_log " +
                        "SET processed = 'Y', processedOn = GETDATE() " +
                        "WHERE actionId IN (" + placeholders + ")";

                logger.debug("Executing batch {} with {} ids. SQL: {}", batchCount, batch.size(), sql);

                int updated = firstJdbcTemplate.update(sql, batch.toArray());
                totalUpdated += updated;

                logger.info("Batch {} complete. Updated {} rows out of {} ids.", batchCount, updated, batch.size());
            }

            logger.info("Finished marking dialplan_call_log. Total updated rows = {}", totalUpdated);

        } catch (Exception e) {
            logger.error("Error while marking actionIds as processed: {}", e.getMessage(), e);
        }
    }

    public String getcontactIDSequence() {
        try {
            String sql = "SELECT NEXT VALUE FOR [ivx].[contactIDSequence]";
            Query query = firstEntityManager.createNativeQuery(sql);
            Number nextVal = (Number) query.getSingleResult();
            logger.info("[✅] contactIDSequence Id sequence value: {}", nextVal);
            return String.valueOf(nextVal.longValue());
        } catch (Exception e) {
            logger.error("Error getting contactIDSequence from sequence", e);
            return "1";
        }
    }
    public String getNextCallbackId() {
        try {
            String sql = "SELECT NEXT VALUE FOR [ivx].[callback_id_seq]";
            Query query = firstEntityManager.createNativeQuery(sql);
            Number nextVal = (Number) query.getSingleResult();
            logger.info("[✅] Next Callback Id sequence value: {}", nextVal);
            return String.valueOf(nextVal.longValue());
        } catch (Exception e) {
            logger.error("Error getting next callback ID from sequence", e);
            return "1";
        }
    }

    @Override
    public void processAbandonedCall(String actionId) {
        logger.info("[🔍] Processing abandoned call for actionId={}", actionId);

        if (actionId == null || actionId.trim().isEmpty()) {
            logger.warn("[⚠️] actionId is null or empty. Skipping abandoned call processing.");
            return;
        }

        try {
            Query query = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_ABANDONED_BY_ACTIONID);
            query.setParameter("actionId", actionId);

            Object resultObj;
            try {
                resultObj = query.getSingleResult();
            } catch (NoResultException e) {
                logger.warn("[⚠️] No matching record found for actionId={}", actionId);
                return;
            } catch (NonUniqueResultException e) {
                logger.error("[💥] Multiple records found for actionId={}", actionId, e);
                return;
            }

            if (!(resultObj instanceof Object[] record) || record.length < 7) {
                logger.error("[❌] Unexpected result format for actionId={}: {}", actionId, resultObj);
                return;
            }

            String callStatus = record[6] != null ? record[6].toString() : null;
            logger.debug("[ℹ️] Call status for actionId={} is '{}'", actionId, callStatus);

//            if ("ABANDONED".equalsIgnoreCase(callStatus)) {
                try {
                    CallbackRequest callbackRequest = new CallbackRequest();
                    callbackRequest.setID(String.valueOf(getNextCallbackId()));
                    callbackRequest.setSequenceID(record[1] != null ? record[1].toString() : null);
                    callbackRequest.setContactId(record[0] != null ? record[0].toString() : null);
                    callbackRequest.setOriginator(record[3] != null ? record[3].toString() : null);
                    callbackRequest.setSkillsetID("1");
                    callbackRequest.setSkillSet(record[4] != null ? record[4].toString() : null);
                    callbackRequest.setOriginatedStamp(record[5] != null
                            ? record[5].toString().substring(0, Math.min(record[5].toString().length(), 10))
                            : null);
                    callbackRequest.setCreatedDate(LocalDate.now().toString());

                    try {
                        createCallback(callbackRequest);
                        logger.info("[✅] Callback created for abandoned call. actionId={}", actionId);
                    } catch (Exception ex) {
                        logger.error("[💥] Failed to create callback for abandoned call. actionId={}, request={}",
                                actionId, callbackRequest, ex);
                    }

                    logger.info("[✅] Callback created for abandoned call. actionId={}", actionId);

                } catch (Exception ex) {
                    logger.error("[💥] Failed to create callback for actionId={}", actionId, ex);
                }


        } catch (IllegalArgumentException e) {
            logger.error("[❌] Invalid query parameter for actionId={}", actionId, e);
        } catch (PersistenceException e) {
            logger.error("[💥] Database error while processing abandoned call for actionId={}", actionId, e);
        } catch (Exception e) {
            logger.error("[💥] Unexpected error while processing abandoned call for actionId={}", actionId, e);
        }finally {
            logger.info("On Finally blck to execute processAbandonedCallbacks");
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                try {
                    processAbandonedCallbacks();
                    logger.info("✅ Successfully processed abandoned callbacks.");
                } catch (Exception e) {
                    logger.error("💥 Error while processing abandoned callbacks: {}", e.getMessage(), e);
                    throw new RuntimeException(e);
                }
            }).whenComplete((result, throwable) -> {
                if (throwable != null) {
                    logger.error("⛔ Exception caught in whenComplete: {}", throwable.getMessage(), throwable);
                } else {
                    logger.info("🎯 Completed abandoned callbacks future execution.");
                }
            }).exceptionally(ex -> {
                logger.error("🔥 Exceptionally caught: {}", ex.getMessage(), ex);
                return null;
            });
        }
    }

    public String createCallback(CallbackRequest callbackRequest) {
        logger.info("📞 Creating callback request: {}", callbackRequest);

        String jsonRequest;

        String customerNo = callbackRequest.getOriginator();
        if (customerNo != null && customerNo.startsWith("+")) {
            // Remove '+' and next 2 chars (country code), then prepend '0'
            customerNo = "0" + customerNo.substring(3);
        } else if (customerNo != null && customerNo.startsWith("0")) {
            customerNo = customerNo;
        }

            try {
            jsonRequest =
                    "{"
                            + "\"ID\":\"" + callbackRequest.getID() + "\","
                            + "\"SequenceID\":\"" + callbackRequest.getSequenceID() + "\","
                            + "\"ContactId\":\"" + callbackRequest.getContactId() + "\","
                            + "\"Originator\":\"" + customerNo + "\","
                            + "\"SkillsetID\":\"" + callbackRequest.getSkillsetID() + "\","
                            + "\"SkillSet\":\"" + callbackRequest.getSkillSet() + "\","
                            + "\"OriginatedStamp\":\"" + callbackRequest.getOriginatedStamp() + "\","
                            + "\"CreatedDate\":\"" + callbackRequest.getCreatedDate() + "\""
                            + "}";
            logger.info("Callback API Payload: {} and api url {} and tenantid {}", jsonRequest,callbackCreateUrl,tenantId);
        } catch (Exception e) {
            logger.error("❌ Error building JSON for callback request", e);
            return "Error: " + e.getMessage();
        }

        // Step 2: Prepare HTTP POST request
        HttpPost httpPost = new HttpPost(callbackCreateUrl);
        httpPost.setHeader("Content-Type", "application/json");
        httpPost.setHeader("Tenantid", tenantId);
        httpPost.setEntity(new StringEntity(jsonRequest, StandardCharsets.UTF_8));

        // Step 3: Execute request
        try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
            HttpEntity responseEntity = response.getEntity();
            String responseBody = (responseEntity != null) ? EntityUtils.toString(responseEntity) : "";

            logger.info("📨 Callback API Response: {}", responseBody);

            int statusCode = response.getStatusLine().getStatusCode();
            if (statusCode == 200) {
                logger.info("✅ Callback created successfully");
                return "Success";
            } else {
                logger.warn("⚠ Callback API returned non-success status: {}", statusCode);
                return "Failed: " + responseBody;
            }
        } catch (Exception e) {
            logger.error("❌ Error calling Callback API", e);
            return "Error: " + e.getMessage();
        }
    }


    @Transactional(readOnly = true)
    public List<QueueEvent> getQueueEventsWithFilter(QueueDetailRequest request) {


        logger.info(
                "On QueueEventsWithFilter {} ", request.toString()
        );

        try {
            // Parse and sanitize parameters
            String startDateStr = request.getStartDate();
            String endDateStr = request.getEndDate();
            String customerNo = request.getCustomerNo();

            // Default limit and offset
            int pageSize = request.getLimit();
            int page = request.getOffset();

            String sql;
            if (page == 0 && pageSize == 0) {
                // Call version of the query without pagination
                sql = "EXEC dbo.GetQueueEventsWithFilterNoPagination ?, ?, ?";
            } else {
                // Call version with pagination
                sql = "EXEC dbo.GetQueueEventsWithFilter ?, ?, ?, ?, ?";
            }
            // Parse dates if provided, otherwise pass null
            Date startDate = null;
            Date endDate = null;

            try {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd"); // adjust to match your date format (e.g., yyyy-MM-dd'T'HH:mm:ss)

                if (startDateStr != null && !startDateStr.trim().isEmpty()) {
                    logger.info("📥 Parsing startDate: {}", startDateStr.trim());
                    startDate = sdf.parse(startDateStr.trim());
                    logger.info("✅ Parsed startDate to: {}", startDate);
                } else {
                    logger.info("ℹ No startDate provided or empty.");
                }

                if (endDateStr != null && !endDateStr.trim().isEmpty()) {
                    logger.info("📥 Parsing endDate: {}", endDateStr.trim());
                    endDate = sdf.parse(endDateStr.trim());
                    logger.info("✅ Parsed endDate to: {}", endDate);
                } else {
                    logger.info("ℹ No endDate provided or empty.");
                }

            } catch (Exception e) {
                logger.error("❌ Failed to parse date. Input value: startDate='{}', endDate='{}'. Error: {}",
                        startDateStr, endDateStr, e.getMessage(), e);
            }


            // Logging input parameters
            logger.info("📥 Calling GetQueueEventsWithFilter with parameters:");
            logger.info("➡ StartDate: {}", startDate != null ? startDate : "NULL");
            logger.info("➡ EndDate: {}", endDate != null ? endDate : "NULL");
            logger.info("➡ CustomerNo: {}", (customerNo != null && !customerNo.isEmpty()) ? customerNo : "NULL");
            logger.info("➡ Page: {}", page);
            logger.info("➡ PageSize: {}", pageSize);

            // Execute stored procedure
            List<QueueEvent> queueEvents = new ArrayList<>();
            Date finalStartDate = startDate;
            Date finalEndDate = endDate;
            if (page == 0 && pageSize == 0) {
                queueEvents = firstJdbcTemplate.query(sql, ps -> {
                    ps.setDate(1, (finalStartDate != null) ? new java.sql.Date(finalStartDate.getTime()) : null);
                    ps.setDate(2, (finalEndDate != null) ? new java.sql.Date(finalEndDate.getTime()) : null);
                    ps.setString(3, customerNo);
                }, (rs, rowNum) -> {
                    QueueEvent event = new QueueEvent();
                    event.setSkillset(rs.getString("skillset"));
                    event.setQueueEnterTime(rs.getTimestamp("queueentertime") != null
                            ? rs.getTimestamp("queueentertime").toLocalDateTime() : null);
                    event.setCallDisconnect(rs.getTimestamp("calldisconnect") != null
                            ? rs.getTimestamp("calldisconnect").toLocalDateTime() : null);
                    event.setDurationSeconds(rs.getString("duration"));
                    event.setCustomerPhone(rs.getString("customerphone"));
                    return event;
                });

            } else {
                queueEvents = firstJdbcTemplate.query(sql, ps -> {
                    ps.setDate(1, (finalStartDate != null) ? new java.sql.Date(finalStartDate.getTime()) : null);
                    ps.setDate(2, (finalEndDate != null) ? new java.sql.Date(finalEndDate.getTime()) : null);
                    ps.setString(3, customerNo);
                    ps.setInt(4, page);
                    ps.setInt(5, pageSize);
                }, (rs, rowNum) -> {
                    QueueEvent event = new QueueEvent();
                    event.setSkillset(rs.getString("skillset"));
                    event.setQueueEnterTime(rs.getTimestamp("queueentertime") != null
                            ? rs.getTimestamp("queueentertime").toLocalDateTime() : null);
                    event.setCallDisconnect(rs.getTimestamp("calldisconnect") != null
                            ? rs.getTimestamp("calldisconnect").toLocalDateTime() : null);
                    event.setDurationSeconds(rs.getString("duration"));
                    event.setCustomerPhone(rs.getString("customerphone"));
                    return event;
                });
            }

            // Log results
            if (queueEvents.isEmpty()) {
                logger.warn("⚠ No records found for the provided filters.");
            } else {
                logger.info("✅ Retrieved {} queue event(s).", queueEvents.size());
            }

            return queueEvents;

        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("❌ Exception in getQueueEventsWithFilter: {}", str.toString());
            return Collections.emptyList(); // Return empty list on error
        }
    }

    @Transactional
    public boolean isTransferToPhysicalAgent(String channelId) {
        try {
            String sql = "SELECT TOP 1 transfer_flag " +
                    "FROM ivx.ai_agent_transfer_log " +
                    "WHERE audio_socket_channel_id = :channel " +
                    "ORDER BY created_at DESC ";

            Query query = firstEntityManager.createNativeQuery(sql);
            query.setParameter("channel", channelId);

            Object result = query.getSingleResult();

            if (result != null) {
                String flagStr = result.toString().trim().toLowerCase();
                return "true".equals(flagStr);
            }

            return false;
        } catch (NoResultException e) {
            logger.warn("No transfer_flag found for channel: {}", channelId);
            return false;
        } catch (Exception e) {
            logger.error("Error while checking transfer_flag for channel {}: {}", channelId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    public List<TenantDTO> getTenantIdDetail() {
        try {
            String sql =
                    "SELECT [TenantId], [Name] FROM [ivx].[TenantInfo] ";

            @SuppressWarnings("unchecked")
            List<Object[]> rows = firstEntityManager
                    .createNativeQuery(sql)
                    .getResultList();

            if (rows == null || rows.isEmpty()) {
                return Collections.emptyList();
            }

            return rows.stream()
                    .filter(Objects::nonNull) // ignore null row arrays
                    .filter(r -> r.length >= 2) // ensure both TenantId & Name exist
                    .map(r -> {
                        String tenantId = r[0] != null ? r[0].toString().trim() : "";
                        String name     = r[1] != null ? r[1].toString().trim() : "";
                        return (!tenantId.isEmpty() && !name.isEmpty())
                                ? new TenantDTO(name, tenantId)  // label = Name, tenantId = TenantId
                                : null; // ignore rows with missing values
                    })
                    .filter(Objects::nonNull) // remove null-mapped rows
                    .collect(Collectors.toList());

        } catch (NoResultException e) {
            logger.warn("No tenant rows found in TenantInfo.");
            return Collections.emptyList();
        } catch (Exception e) {
            logger.error("Error while fetching TenantInfo: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public String getTenantIdbyActionId(String actionID) {
        String campid = "null";

        try {
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.GET_TENANT_ID_BY_ACTIONID);
            queryObj.setParameter("actionid", actionID);

            campid = (String) queryObj.getSingleResult();
        } catch (Exception e) {
            logger.error("Error occured in CampaignDaoImpl::getCampaignId" + e);
        }
        return campid;
    }
    
    
    public List<DynamicContactDetDto> getNewContactsForPreview(int count, String campaignid) {
        List<DynamicContactDetDto> contacts = new ArrayList<>();

        try {
            String tenantId = TenantContext.getTenantId();

            // Dynamically create the SQL query with TOP count for SQL Server
            String sqlQuery = "SELECT TOP " + count + " actionid, customer_mobile_number, campaign_id, call_status, TenantId " +
                              "FROM ivx.contact_det_new_1 " +
                              "WHERE call_status = 'New' " +
                              "AND TenantId = :tenantId " +
                              "AND (agent_userid IS NULL OR agent_userid = '' OR agent_userid = 'null') " +
                              "AND campaign_id = :campaignid " +
                              "AND campaign_stopstatus != 'NTC' " +
                              
                              "ORDER BY rec_add_dt ASC";

            // Create the query and set the tenantId and campaignid parameters
            Query query = firstEntityManager.createNativeQuery(sqlQuery, DynamicContactDetDto.class);
            query.setParameter("tenantId", tenantId);
            query.setParameter("campaignid", campaignid);

            // Execute the query and get the result list
            contacts = query.getResultList();
        } catch (Exception e) {
            logger.error("Error occurred while fetching new contacts: " + e.getMessage(), e);
        }

        return contacts;
    }


    @Override
    @Transactional
    public boolean assignContactsToAgent(String agentUserId, List<DynamicContactDetDto> newContacts,String campaignid) {
        boolean isAssigned = false;
        String tenantId = TenantContext.getTenantId(); 
        
        try {
            logger.info("Assigning " + newContacts.size() + " new contacts to Agent: " + agentUserId);

            if (newContacts.isEmpty()) {
                logger.warn("No 'New' contacts available to assign.");
                return false;
            }

            for (DynamicContactDetDto contact : newContacts) {
                String actionId = contact.getActionId();  
                String mobileNumber = contact.getCustomerMobileNumber();  
                String campaignId = contact.getCampaignId();  
                isAssigned = updateAgentDynamicContactPreview(actionId, agentUserId, campaignId, mobileNumber, tenantId);
            }

            return isAssigned;
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occurred while assigning contacts to Agent: " + str.toString());
            return false;
        }
    }

   
    @Transactional
    public boolean updateAgentDynamicContactPreview(String actionId, String agent_userid, String campaign_id,
                                             String customer_mobile_number,String tenantId) {
        boolean updateStatus;

        try {
            logger.info("Agent ID :" + agent_userid + " action ID :" + actionId + " :: Customer Mobile Number :"
                    + customer_mobile_number + " :: Campaign ID :" + campaign_id);
            Query queryObj = firstEntityManager.createNativeQuery(CampaignQueryConstant.UPDATE_DYANMIC_CONTACT_DET_CT);
            queryObj.setParameter("actionId", actionId);
            queryObj.setParameter("customer_mobile_number", customer_mobile_number);
            queryObj.setParameter("agent_userid", agent_userid);
            queryObj.setParameter("campaign_id", campaign_id);
            queryObj.setParameter("tenantId", tenantId);

            queryObj.executeUpdate();
            updateStatus = true;
            logger.info("Updated Agent Id for Dynamic Contact Details for the action ID " + actionId);
        } catch (Exception e) {
            StringWriter str = new StringWriter();
            e.printStackTrace(new PrintWriter(str));
            logger.error("Error occured in CampaignDaoImpl:: Update Agent id in Dynamic Contact " + str.toString());
            throw e;
        }
        return updateStatus;
    }


    @Override
    public List<String> getAgentsWithNewContacts(String tenantId, String campaign_id) {
        logger.info("Fetching agents with NEW contacts for tenantId: {} and campaignId: {}", tenantId, campaign_id);

        String sqlQuery = "SELECT DISTINCT agent_userid " +
                          "FROM ivx.contact_det_new_1 " +
                          "WHERE TenantId = :tenantId " +
                          "AND campaign_stopstatus != 'NTC' " +
                          "AND call_status = 'NEW' " +
                          "AND agent_userid IS NOT NULL " +
                          "AND agent_userid <> '' " +
                          "AND LOWER(agent_userid) <> 'null' " +
                          "AND campaign_id = :campaign_id";

        logger.debug("Executing SQL: {}", sqlQuery);

        Query query = firstEntityManager.createNativeQuery(sqlQuery);
        query.setParameter("tenantId", tenantId);
        query.setParameter("campaign_id", campaign_id);

        @SuppressWarnings("unchecked")
        List<String> agentUserIds = query.getResultList();

        logger.info("Fetched {} agent(s)", agentUserIds.size());
        logger.info("Agent User IDs returned: {}", agentUserIds);

        return agentUserIds;
    }
    
    

    @Override
    @Transactional
    public void createDynamicContactsBatch(List<DynamicContactDetDto> contacts, Map<String, String> mappingFields, boolean isIVR) throws Exception {
        if (contacts == null || contacts.isEmpty()) return;

        String tenantId = TenantContext.getTenantId();
        String timestamp = new SimpleDateFormat("yyyyMMddhhmmss").format(new Date());

        StringBuilder sql = new StringBuilder(
            "INSERT INTO ivx.contact_det_new_1 (campaign_id, campaign_name, customer_mobile_number, subskill_set, language, call_status, upload_history_id, rec_upt_date, call_retry_count, actionId, campaign_stopstatus, rec_add_dt, TenantId, outerCallerId, "
        );

        int dynamicFieldCount = mappingFields.size();
        for (int i = 1; i <= dynamicFieldCount; i++) {
            sql.append("reserve_").append(i);
            if (i < dynamicFieldCount) sql.append(",");
        }

        sql.append(") VALUES ");

        // Build values part
        for (int i = 0; i < contacts.size(); i++) {
            sql.append("(:campaignId").append(i).append(", :campaignName").append(i).append(", :mobile").append(i)
               .append(", :subskill").append(i).append(", :language").append(i).append(", :status").append(i)
               .append(", :historyId").append(i).append(", getdate(), '0', :actionId").append(i)
               .append(", 'NA', getdate(), :tenantId").append(i).append(", :outerCallerId").append(i).append(", ");

            for (int j = 1; j <= dynamicFieldCount; j++) {
                sql.append(":reserve_").append(i).append("_").append(j);
                if (j < dynamicFieldCount) sql.append(",");
            }

            sql.append(")");
            if (i < contacts.size() - 1) sql.append(", ");
        }

        Query query = firstEntityManager.createNativeQuery(sql.toString());

        for (int i = 0; i < contacts.size(); i++) {
            DynamicContactDetDto contact = contacts.get(i);
            query.setParameter("campaignId" + i, contact.getCampaignId());
            query.setParameter("campaignName" + i, contact.getCampaignName());
            query.setParameter("mobile" + i, contact.getCustomerMobileNumber());
            query.setParameter("subskill" + i, contact.getSubskill_set());
            query.setParameter("language" + i, "EN");
            query.setParameter("status" + i, contact.getCallStatus());
            query.setParameter("historyId" + i, contact.getHistoryId());
            query.setParameter("actionId" + i, getActionSequence());
            query.setParameter("tenantId" + i, tenantId);
            query.setParameter("outerCallerId" + i, contact.getOuterCallerId());

            Map<String, String> dynamicMap = contact.getMapDynamicFields();
            for (int j = 1; j <= dynamicFieldCount; j++) {
                String mappedKey = mappingFields.get("reserve_" + j);
                String value = (mappedKey != null && dynamicMap.containsKey(mappedKey)) ? dynamicMap.get(mappedKey) : null;
                query.setParameter("reserve_" + i + "_" + j, value);
            }
        }

        query.executeUpdate();
    }

    
    @Transactional
    public void bulkInsertDynamicContacts_bkp(List<DynamicContactDetDto> contactList,
                                          Map<String, String> mapDynamicMapFields) throws Exception {
    	long startTime= System.currentTimeMillis();
    	 logger.info("startTime : "+startTime);
        StringBuilder sql = new StringBuilder(
            "INSERT INTO ivx.contact_det_new_1 (campaign_id, campaign_name, customer_mobile_number, subskill_set, language, " +
            "call_status, upload_history_id, rec_upt_date, call_retry_count, actionId, campaign_stopstatus, rec_add_dt, " +
            "TenantId, outerCallerId");

        for (int j = 1; j <= mapDynamicMapFields.size(); j++) {
            sql.append(", reserve_").append(j);
        }

        sql.append(") VALUES (?, ?, ?, ?, ?, ?, ?, GETDATE(), ?, ?, ?, GETDATE(), ?, ?");
        for (int j = 1; j <= mapDynamicMapFields.size(); j++) {
            sql.append(", ?");
        }
        sql.append(")");

        List<String> actionIds = getNextSequenceBatch(contactList.size());

        List<Object[]> batchArgs = new ArrayList<>();
        int index = 0;
        for (DynamicContactDetDto contact : contactList) {
            List<Object> args = new ArrayList<>();
            args.add(contact.getCampaignId());
            args.add(contact.getCampaignName());
            args.add(contact.getCustomerMobileNumber());
            args.add(contact.getSubskill_set());
            args.add("EN"); // language
            args.add(contact.getCallStatus());
            args.add(contact.getHistoryId());
            args.add(0); // call_retry_count
            args.add(actionIds.get(index++)); // actionId
            args.add("NA"); // campaign_stopstatus
            args.add(TenantContext.getTenantId());
            args.add(contact.getOuterCallerId());

            // Add reserve_1...reserve_n
            Map<String, String> dynamicFields = contact.getMapDynamicFields();
            for (int j = 1; j <= mapDynamicMapFields.size(); j++) {
                String fieldKey = mapDynamicMapFields.get("reserve_" + j); // value is key in DTO map
                args.add(fieldKey != null ? dynamicFields.getOrDefault(fieldKey, null) : null);
            }

            batchArgs.add(args.toArray());
        }
        long batchInsertstartTime= System.currentTimeMillis();
   	 	logger.info("batch Insert startTime : "+batchInsertstartTime);
        firstJdbcTemplate.batchUpdate(sql.toString(), batchArgs);
        long end= System.currentTimeMillis();
        logger.info("end time : "+end);
        logger.info("batch Insert exec time : "+(end-batchInsertstartTime));
        
        long execution=end-startTime;
        logger.info("exec time : "+execution);
    }

    
    public List<String> getBulkActionSequences(int count) {

        List<String> sequenceList = new ArrayList<>();

        String sql = "SELECT TOP " + count + " NEXT VALUE FOR [dbo].[ActionIDSequence] AS seq_value " +
                     "FROM sys.all_objects";

        Query query = firstEntityManager.createNativeQuery(sql);

        @SuppressWarnings("unchecked")
        List<Object> resultList = query.getResultList();

        for (Object obj : resultList) {
            sequenceList.add(String.valueOf(obj));
        }

        return sequenceList;
    }
    
    
    
    public List<String> getNextSequenceBatch(int batchSize) {
        List<String> sequenceList = new ArrayList<>();
        String sequenceName = "ActionIDSequence";
        long startTime=System.currentTimeMillis();
        logger.info("Fetching Sequence startTime : "+startTime);

        StoredProcedureQuery query = firstEntityManager
            .createStoredProcedureQuery("dbo.GetNextSequenceBatch")
            .registerStoredProcedureParameter("SequenceName", String.class, ParameterMode.IN)
            .registerStoredProcedureParameter("BatchSize", Integer.class, ParameterMode.IN)
            .registerStoredProcedureParameter("StartValue", Long.class, ParameterMode.OUT)
            .setParameter("SequenceName", sequenceName)
            .setParameter("BatchSize", batchSize);

        query.execute();

        Long startValue = (Long) query.getOutputParameterValue("StartValue");
        if (startValue == null) {
            throw new RuntimeException("Failed to retrieve start value from sequence.");
        }

        for (long i = startValue; i < startValue + batchSize; i++) {
            sequenceList.add(String.valueOf(i));
        }
        
        long End=System.currentTimeMillis();
        logger.info("Fetching Sequence End Time : "+End);
        logger.info("Fetching Execution Time :"+(End-startTime));
        return sequenceList;
    }
    
    
    @Override
    @Transactional
    public boolean unassignContactsByAgentAndCampaign(String agentId, String campaignId) {
        String tenantId = TenantContext.getTenantId();
        int updatedCount = 0;

        try {
            Query query = firstEntityManager.createNativeQuery(
                "UPDATE ivx.contact_det_new_1 " +
                "SET agent_userid = NULL " +
                "WHERE agent_userid = :agentId " +
                "AND campaign_id = :campaignId " +
                "AND call_status = 'NEW' " +
                "AND tenantId = :tenantId " +
                "AND campaign_stopstatus != 'NTC'"
            );

            query.setParameter("agentId", agentId);
            query.setParameter("campaignId", campaignId);
            query.setParameter("tenantId", tenantId);

            updatedCount = query.executeUpdate();

            logger.info("Unassigned " + updatedCount + " contacts for agentId: " + agentId + ", campaignId: " + campaignId);
        } catch (Exception e) {
            logger.error("Error in unassigning contacts for agentId: " + agentId + ", campaignId: " + campaignId, e);
            throw e;
        }

        return updatedCount > 0;
    }
    @Transactional
    public void bulkInsertDynamicContacts(List<DynamicContactDetDto> contactList,
                                          Map<String, String> mapDynamicMapFields) throws Exception {
        if (contactList == null || contactList.isEmpty()) {
            logger.info("No contacts to insert.");
            return;
        }

        long startTime = System.currentTimeMillis();
        logger.info("Bulk insert start time: {}", startTime);

        int dynamicFieldsCount = mapDynamicMapFields != null ? mapDynamicMapFields.size() : 0;

        StringBuilder sql = new StringBuilder(
            "INSERT INTO ivx.contact_det_new_1 (" +
            "campaign_id, campaign_name, customer_mobile_number, subskill_set, language, " +
            "call_status, upload_history_id, rec_upt_date, call_retry_count, actionId, " +
            "campaign_stopstatus, rec_add_dt, TenantId, outerCallerId"
        );

        for (int j = 1; j <= dynamicFieldsCount; j++) {
            sql.append(", reserve_").append(j);
        }
        sql.append(") VALUES (?, ?, ?, ?, ?, ?, ?, GETDATE(), ?, ?, ?, GETDATE(), ?, ?");
        for (int j = 1; j <= dynamicFieldsCount; j++) {
            sql.append(", ?");
        }
        sql.append(")");

        List<String> actionIds = getNextSequenceBatch(contactList.size());

        final int batchSize = 500;
        int totalRecords = contactList.size();
        Timestamp currentTimestamp = new Timestamp(System.currentTimeMillis());

        for (int i = 0; i < totalRecords; i += batchSize) {
            int endIndex = Math.min(i + batchSize, totalRecords);
            List<DynamicContactDetDto> batchList = contactList.subList(i, endIndex);
            List<String> batchActionIds = actionIds.subList(i, endIndex);

            try {
                firstJdbcTemplate.batchUpdate(sql.toString(), new BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(PreparedStatement ps, int index) throws SQLException {
                        DynamicContactDetDto contact = batchList.get(index);
                        Map<String, String> dynamicFields = contact.getMapDynamicFields() != null
                                ? contact.getMapDynamicFields()
                                : Collections.emptyMap();

                        int paramIndex = 1;
                        ps.setString(paramIndex++, contact.getCampaignId());
                        ps.setString(paramIndex++, contact.getCampaignName());
                        ps.setString(paramIndex++, contact.getCustomerMobileNumber());
                        ps.setString(paramIndex++, contact.getSubskill_set());
                        ps.setString(paramIndex++, "EN"); 
                        ps.setString(paramIndex++, contact.getCallStatus());
                        ps.setObject(paramIndex++, contact.getHistoryId());
                        ps.setInt(paramIndex++, 0); 
                        ps.setString(paramIndex++, batchActionIds.get(index));
                        ps.setString(paramIndex++, "NA");
                        ps.setString(paramIndex++, TenantContext.getTenantId());
                        ps.setString(paramIndex++, contact.getOuterCallerId());

                        for (int j = 1; j <= dynamicFieldsCount; j++) {
                            String fieldKey = mapDynamicMapFields.get("reserve_" + j);
                            String value = (fieldKey != null) ? dynamicFields.getOrDefault(fieldKey, null) : null;
                            ps.setString(paramIndex++, value);
                        }
                    }

                    @Override
                    public int getBatchSize() {
                        return batchList.size();
                    }
                });

                logger.info("Batch [{} - {}] inserted successfully.", i + 1, endIndex);

            } catch (Exception e) {
                logger.error("Batch [{} - {}] insert failed: {}", i + 1, endIndex, e.getMessage(), e);
                throw e;
            }
        }

        long endTime = System.currentTimeMillis();
        logger.info("Bulk insert end time: {}", endTime);
        logger.info("Total inserted records: {}", totalRecords);
        logger.info("Total bulk insert execution time: {} ms", (endTime - startTime));
    }

}
