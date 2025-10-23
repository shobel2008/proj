package com.cognicx.ivx.service;


import com.cognicx.ivx.Dto.AgentDetailDTO;
import com.cognicx.ivx.Dto.CallFunction;
import com.cognicx.ivx.Dto.CallQueue;
import com.cognicx.ivx.Dto.QueueConfig;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.ami.connectagent;
import com.cognicx.ivx.ami.customerdisconnect;
import com.cognicx.ivx.ami.dialagent;
import com.cognicx.ivx.ami.queueenter;
import com.cognicx.ivx.asterisk.customEvent.direct_inbound_call;
import com.cognicx.ivx.controller.CampaignController;
import com.cognicx.ivx.dao.CampaignDao;
import com.cognicx.ivx.model.SkillSetDetail;
import com.cognicx.ivx.queue.QueueService;
import com.cognicx.ivx.response.CallFunctionResponse;
import com.cognicx.ivx.response.FeatureResponse;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.impl.ConferenceTransferService;
import com.cognicx.ivx.util.SingletonCache;
import com.cognicx.ivx.websocket.MyEventListener;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.asteriskjava.manager.TimeoutException;
import org.asteriskjava.manager.*;
import org.asteriskjava.manager.action.*;
import org.asteriskjava.manager.event.*;
import org.asteriskjava.manager.response.CommandResponse;
import org.asteriskjava.manager.response.ManagerError;
import org.asteriskjava.manager.response.ManagerResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.io.IOException;
import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Service
public class AsteriskService {

    @Autowired
    CampaignDao campaignDao;

    @Autowired
    @Lazy
    CampaignService campaignService;

    @Autowired
    RedisService redisService;

    @Autowired
    QueueService queueService;

    @Autowired
    @Lazy
    ConferenceTransferService conferenceTransferService;

    @Autowired
    CampaignController campaignController;
    private final ManagerConnection managerConnection;

    private final ScheduledExecutorService scheduler =
            Executors.newScheduledThreadPool(Runtime.getRuntime().availableProcessors() * 2);


    @Autowired
    public AsteriskService(ManagerConnection managerConnection) {
        this.managerConnection = managerConnection;
    }


    private boolean schedulerInitiated = false;
    private static final Logger logger = LogManager.getLogger(AsteriskService.class);
    static Map<String, Map<String, String>> eventCache = new ConcurrentHashMap<String, Map<String, String>>();
    static Map<String, Integer> eventQueueAbanCall = new ConcurrentHashMap<String, Integer>();
    static Map<String, Integer> eventcallAnswered = new ConcurrentHashMap<String, Integer>();
    static Map<String, Integer> eventCallOfferCount = new ConcurrentHashMap<String, Integer>();
    static List<String> abandonedIdDetails = new LinkedList<>();
    static Map<String, Integer> eventQueuewaitCall = new ConcurrentHashMap<String, Integer>();
    static Map<String, Integer> mapQueueLevelSLADetails = new ConcurrentHashMap<String, Integer>();

    static Map<String, Map<String, String>> actionIDChannelDetails = new ConcurrentHashMap<String, Map<String, String>>();

    private final List<String> listOfHangUpCustomer = new ArrayList<>();

    private final Set<String> activeChannels = ConcurrentHashMap.newKeySet();
    @Autowired
    MyEventListener eventListener;


    public void customerDetails(Map<String, String> stringStringMap, String confId) {
        actionIDChannelDetails.put(confId, stringStringMap);
    }

//    public void pushData() {
//        logger.info("Map : " + eventCache);
//        Map<String, Integer> mapagentNotReady = new ConcurrentHashMap<>();
//        Map<String, Integer> mapagentStaffed = new ConcurrentHashMap<>();
//        for (Map.Entry<String, Map<String, String>> entry : eventCache.entrySet()) {
//            String queueName = entry.getKey();
//            Map<String, String> mapQueueDetails = entry.getValue();
//            int staffCount = mapQueueDetails.size();
//            int readyStatus = (int) mapQueueDetails.entrySet().stream().filter(data -> data.getValue().equalsIgnoreCase("NotReady")).count();
//            mapagentStaffed.put(queueName, staffCount);
//            mapagentNotReady.put(queueName, readyStatus);
//            QueueReportDetails rep = new QueueReportDetails(queueName, staffCount, readyStatus);
//        }
//        eventListener.sendAgentNotReadyCount("agentnotready-queue", mapagentNotReady);
//        eventListener.sendAgentStaffedCount("agentstaffed-queue", mapagentStaffed);
//    }

    /*
     * public int getNotReadyCount(String queueName) { int count=0; try {
     * if(eventCache.containsKey(queueName)) { Map<String,String>
     * mapExtn=eventCache.get(queueName); long
     * readyStatus=mapExtn.entrySet().stream().filter(entry->
     * entry.getValue().equalsIgnoreCase("NotReady")).count();
     * count=(int)readyStatus; } }catch(Exception e) { e.printStackTrace(); } return
     * count; }
     *
     *
     * public int getStaffedCount(String queueName) { int count=0; try {
     * if(eventCache.containsKey(queueName)) { Map<String,String>
     * mapExtn=eventCache.get(queueName); count=mapExtn.size(); } }catch(Exception
     * e) { e.printStackTrace(); } return count; }
     */

    //queueenterdetails(q
    //dialagentdetails(dialage
    public void queueenterdetails(queueenter queueenterEvent) {
        try {
//            queueenter queueenterEvent = (queueenter) userEvent;
            initiateScheduler();
            String customerphone = queueenterEvent.getCustomer();
            String actionid = queueenterEvent.getActionid();
            String uniqueid = queueenterEvent.getCalluniqueid();
            String campaignname = queueenterEvent.getCampaignname();
            String queueid = queueenterEvent.getQueue();
            String callmode = queueenterEvent.getCallmode();
            String queueentertime = queueenterEvent.getQueueentertime();
            String tenantId = queueenterEvent.getTenantId();
            logger.info("tenantId : "+tenantId);
//            String queueentertimeUpdateTime = getUpdateTime(queueenterEvent.getQueueentertime()); //ForUAT
//			String updatedtime=getUpdateTime(queueentertime);
//            String[] parts = actionid.split("_");
//            String actionId = parts[0];  // This will be the actionId
//            String extractedUniqueId = parts[1];  // This will be the uniqueId
//            logger.debug("In QueueEnter ActionId : " + actionId + ", Call UniqueId : " + extractedUniqueId);

            if (callmode.contains("default")){
                logger.info("On Queue Enter {} ",queueenterEvent.toString());
                return;
            }

            String[] parts;
            String actionId = null;  // This will be the actionId// This will be the uniqueId
            if (actionid.contains("_")) {
                parts = actionid.split("_", 2); // Split into at most 2 parts
                actionId = parts[0];
                logger.info("In queueenterdetails ActionId: " + actionId + ", Call UniqueId: " + uniqueid);
            } else {
                actionId = actionid;
                uniqueid = actionid; // or "" if you prefer
                logger.info("In queueenterdetails ActionId: " + actionId + ", No UniqueId extracted,same actionId as uniqueid : " + uniqueid);
            }

            logger.debug("AsteriskService  queueenterEvent Method Invoked");
            logger.debug("customerphone :" + customerphone);
            logger.debug("actionid ID :" + actionId);
            logger.debug("uniqueid :" + uniqueid);
            logger.debug("campaignname :" + campaignname);
            logger.debug("queueid : " + queueid);
            logger.debug("callmode : " + callmode);
            logger.info("Queue enter value {}", queueenterEvent.toString());
            logger.info("queueentertime : " + queueentertime);
            logger.info("tenantId : "+tenantId);

//            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");


            if (queueentertime != null && !queueentertime.trim().isEmpty()) {
                queueentertime = formatDialTime(queueentertime);
                logger.info("on formatDialTime queueentertime : " + queueentertime);
            }else{
                queueentertime = LocalDateTime.now().toString();
                logger.info("on formatDialTime queueentertime : " + queueentertime);
                queueentertime = formatDialTime(queueentertime);
            }




//                if (queueentertime != null && !queueentertime.trim().isEmpty()) {
//                    try {
//                        logger.info("📥 Raw queueentertime input: {}", queueentertime);
//                        String cleanedTime = queueentertime.split("\\.")[0].replace("T", " ");
//                        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
//                        LocalDateTime parsed = LocalDateTime.parse(cleanedTime, formatter);
//                        queueentertime = parsed.toString();
//                        logger.info("✅ Parsed queueentertime: {}", queueentertime);
//                    } catch (DateTimeParseException e) {
//                        logger.error("❌ Failed to parse queueentertime '{}': {}", queueentertime, e.getMessage());
//                        queueentertime = "";
//                    }
//
//
//            }else{
//                logger.info("on formatDialTime queueentertime : " + queueentertime);
//                queueentertime = formatDialTime(queueentertime);
//            }
//
            logger.info("after parsed check queueentertime : " + queueentertime);
//            logger.info(" queueentertime updated time : " + queueentertimeUpdateTime);

            campaignDao.queueenterdetails(customerphone, actionId, uniqueid, campaignname, queueid, callmode, queueentertime,tenantId);
        } catch (Exception e) {
            logger.error("Error in AsteriskService::queueenterdetails event" + e.getMessage());
        }
    }

    public void dialagentdetails(dialagent dialagentdetailsEvent) {
        try {
            initiateScheduler();
//            dialagent dialagentdetailsEvent = (dialagent) userEvent;
            String customerphone = dialagentdetailsEvent.getCustomer();
            String actionid = dialagentdetailsEvent.getActionid();
            String uniqueid = dialagentdetailsEvent.getCalluniqueid();
            String campaignname = dialagentdetailsEvent.getCampaignid();
            String queueid = dialagentdetailsEvent.getQueue();
            String callmode = dialagentdetailsEvent.getCallmode();
            String dialstarttime = dialagentdetailsEvent.getDialstart();
//			String dialstarttime=getUpdateTime(dialagentdetailsEvent.getDialstart());//ForUAT
            String connectedagentextn = dialagentdetailsEvent.getConnectedagent();
            String updateddialtime = getUpdateTime(dialstarttime);
            if (callmode.contains("default")){
                logger.info("On dialagentdetailsEvent Enter {} ",dialagentdetailsEvent.toString());
                return;
            }
            String tenantid = dialagentdetailsEvent.getTenantId();
            String[] parts;
            String actionId = null;  // This will be the actionId// This will be the uniqueId
            if (actionid.contains("_")) {
                parts = actionid.split("_", 2); // Split into at most 2 parts
                actionId = parts[0];
                uniqueid = parts[1];
                logger.info("In dialagentdetails ActionId: " + actionId + ", Call UniqueId: " + uniqueid);
            } else {
                actionId = actionid;
                uniqueid = actionid; // or "" if you prefer
                logger.info("In dialagentdetails ActionId: " + actionId + ", No UniqueId extracted,same actionId as uniqueid : " + uniqueid);
            }

            logger.debug("AsteriskService  dialagentdetails Method Invoked");
            logger.debug("customerphone :" + customerphone);
            logger.debug("actionid ID :" + actionId);
            logger.debug("uniqueid :" + uniqueid);
            logger.debug("campaignname :" + campaignname);
            logger.debug("queueid : " + queueid);
            logger.debug("callmode : " + callmode);
            dialstarttime = formatDialTime(dialstarttime);
            logger.info("dialstarttime : " + dialstarttime);

            logger.debug("connectedagentextn : " + connectedagentextn);
            logger.debug("updated dail time : " + dialstarttime);
            logger.debug("Skillser on : " + dialagentdetailsEvent.getSkillset());
            campaignDao.dialagentdetails(customerphone, actionId, uniqueid, campaignname, queueid, callmode, dialstarttime, connectedagentextn, dialagentdetailsEvent.getSkillset(),tenantid);
        } catch (Exception e) {
            logger.error("Error in AsteriskService::dialagent event" + e);
        }
    }

    private String formatDialTime(String isoTimeStr) {
        logger.info("On formatDialTime {} ",isoTimeStr);
        String formattedTime = null;
        LocalDateTime dateTime = null;

        try {
            if (isoTimeStr == null || isoTimeStr.trim().isEmpty()) {
                logger.warn("formatDialTime called with null or empty input. Using current time.");
                dateTime = LocalDateTime.now();
            } else {
                logger.warn("Parsing date-time string: {}", isoTimeStr.trim());

                // Try parsing as LocalDateTime
                try {
                    dateTime = LocalDateTime.parse(isoTimeStr.trim());
                    logger.info("Parsed using LocalDateTime.parse");
                } catch (Exception e1) {
                    // Try parsing as OffsetDateTime
                    try {
                        OffsetDateTime offsetDateTime = OffsetDateTime.parse(isoTimeStr.trim());
                        dateTime = offsetDateTime.toLocalDateTime();
                        logger.info("Parsed using OffsetDateTime.parse");
                    } catch (Exception e2) {
                        // Try parsing as ZonedDateTime
                        try {
                            ZonedDateTime zonedDateTime = ZonedDateTime.parse(isoTimeStr.trim());
                            dateTime = zonedDateTime.toLocalDateTime();
                            logger.info("Parsed using ZonedDateTime.parse");
                        } catch (Exception e3) {
                            logger.error("❌ Unable to parse isoTimeStr: '{}'", isoTimeStr, e3);
                            dateTime = LocalDateTime.now();
                            logger.warn("Fallback to current time due to parse failure.");
                        }
                    }
                }
            }

            // Format output
            DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            formattedTime = dateTime.format(outputFormatter);
            logger.info("Formatted time: {}", formattedTime);

        } catch (Exception e) {
            logger.error("❌ Unexpected error while formatting dial time for input: '{}'", isoTimeStr, e);
        }

        return formattedTime;
    }



    public Integer getSLAGoal(String queueID,String tenantId) {
        Integer SLAgoal = null;
        try {

            if (mapQueueLevelSLADetails.containsKey(queueID)) {
                SLAgoal = mapQueueLevelSLADetails.get(queueID);
            } else {
                SLAgoal = campaignDao.getQueueSLA(queueID,tenantId);
                mapQueueLevelSLADetails.put(queueID, SLAgoal);
            }
        } catch (Exception e) {
            logger.error("Error in AsteriskService:: get SLA Goal" + e.getMessage());
        }
        return SLAgoal;
    }


    public void updateSLAGoal(String queueID, String SLAGoal) {
        try {
            Integer intSLAGoal = Integer.parseInt(SLAGoal);
            mapQueueLevelSLADetails.put(queueID, intSLAGoal);
        } catch (Exception e) {
            logger.error("Error in AsteriskService:: get SLA Goal" + e.getMessage());
        }
    }

//2025-08-03T08:29:12.185Z INFO  20244 --- [ForkJoinPool.commonPool-worker-21] [c.c.i.d.i.CampaignDaoImpl] 🔁 Calling T_InsertCallLog with actionId: 1066, phone: 06369117907, disposition: NO ANSWER, uniqueId: 0636911790720250803082810
//2025-08-03T08:29:12.185Z ERROR 20244 --- [ForkJoinPool.commonPool-worker-19] [c.c.i.s.AsteriskService] Error in AsteriskService::getWaitTime event
//java.time.format.DateTimeParseException: Text '2025-08-03 08:29:12' could not be parsed at index 10
//	at java.time.format.DateTimeFormatter.parseResolved0(DateTimeFormatter.java:2108) ~[?:?]
//	at java.time.format.DateTimeFormatter.parse(DateTimeFormatter.java:2010) ~[?:?]
//    public static Integer getWaitTime(String queueConnectedTime, String callConnectedTime) {
//        Integer intWaitTime = null;
//        try {
//
//            DateTimeFormatter queueFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
//            LocalDateTime queueConnectDateTime = LocalDateTime.parse(queueConnectedTime, queueFormatter);
//
//
//            LocalDateTime callConnectDateTime = LocalDateTime.parse(callConnectedTime);
//
//
//            long difference = ChronoUnit.SECONDS.between(queueConnectDateTime, callConnectDateTime);
//            intWaitTime = (int) difference;
//        } catch (Exception e) {
//            logger.error("Error in AsteriskService::getWaitTime event", e);
//        }
//        return intWaitTime;
//    }

    public Integer getWaitTime(String queueConnectedTime, String callConnectedTime) {
        Integer intWaitTime = null;

        if (queueConnectedTime == null || callConnectedTime == null) {
            logger.warn("⚠️ queueConnectedTime or callConnectedTime is null. Cannot calculate wait time.");
            return null;
        }

        try {
            LocalDateTime queueConnectDateTime = parseToLocalDateTime(queueConnectedTime);
            LocalDateTime callConnectDateTime = parseToLocalDateTime(callConnectedTime);

            if (queueConnectDateTime != null && callConnectDateTime != null) {
                long difference = ChronoUnit.SECONDS.between(queueConnectDateTime, callConnectDateTime);
                intWaitTime = (int) difference;
                logger.debug("✅ Wait time calculated: {} seconds ({} -> {})", intWaitTime, queueConnectedTime, callConnectedTime);
            } else {
                logger.warn("⚠️ Failed to parse one or both timestamps: queue='{}', call='{}'", queueConnectedTime, callConnectedTime);
            }
        } catch (Exception e) {
            logger.error("❌ Unexpected error while calculating wait time: queue='{}', call='{}'", queueConnectedTime, callConnectedTime, e);
        }

        return intWaitTime;
    }

    private LocalDateTime parseToLocalDateTime(String input) {
        List<DateTimeFormatter> formatters = Arrays.asList(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS")
        );

        for (DateTimeFormatter formatter : formatters) {
            try {
                return LocalDateTime.parse(input, formatter);
            } catch (DateTimeParseException ignored) {
                // try next format
            }
        }

        logger.warn("❌ Unable to parse datetime string '{}'", input);
        return null;
    }


//	public void customerdisconnectdetails(UserEvent userEvent) {
//		try {
//			customerdisconnect customerdisconnectEvent=(customerdisconnect) userEvent;
//			String customerphone=customerdisconnectEvent.getCustomer();
//			String actionid=customerdisconnectEvent.getActionid();
//			String uniqueid=customerdisconnectEvent.getCalluniqueid();
//			String campaignname=customerdisconnectEvent.getCampaignid();
//			String queueid=customerdisconnectEvent.getQueue();
//			String callmode=customerdisconnectEvent.getCallmode();
//			String calldisconnect=customerdisconnectEvent.getCalldisconnect();
////			String calldisconnect=getUpdateTime(customerdisconnectEvent.getCalldisconnect()); //ForUAT
//			String isabondoned=customerdisconnectEvent.getAbondoned();
////			String updatedisconnecttime=getUpdateTime(calldisconnect);
//            String[] parts = actionid.split("_");
//			String actionId = parts[0];  // This will be the actionId
//			String extractedUniqueId = parts[1];  // This will be the uniqueId
//			logger.info("In customerdisconnectdetails ActionId : "+actionId +", Call UniqueId : "+extractedUniqueId);
//
//			logger.info("AsteriskService  customerdisconnectdetails Method Invoked");
//			logger.info("customerphone :"+customerphone);
//			logger.info("actionid ID :"+actionId);
//			logger.info("uniqueid :"+uniqueid);
//			logger.info("campaignname :"+campaignname);
//			logger.info("queueid : "+queueid);
//			logger.info("callmode : "+callmode);
//			logger.info("calldisconnect : "+calldisconnect);
//			logger.info("updatedisconnecttime : "+ calldisconnect);
//			logger.info("isabondoned : "+isabondoned);
//			if(isabondoned==null || isabondoned.isEmpty() )
//			{
//				isabondoned="N";
//				logger.info("isabondoned : "+isabondoned);
//			}
//			else if(isabondoned.equalsIgnoreCase("TRUE"))
//			{
//				isabondoned="Y";
//				logger.info("isabondoned : "+isabondoned);
//			}
//			else
//			{
//				isabondoned="N";
//			}
//
//			campaignDao.customerdisconnectdetails(customerphone,actionId, uniqueid,campaignname, queueid, callmode, calldisconnect,isabondoned);
//			//campaignDao.updateadanoneddetailsincdr(customerphone,actionid);
//			if(isabondoned!=null && isabondoned.equalsIgnoreCase("Y"))
//			{
//				campaignDao.updateadanoneddetailsinCOnt(actionId,uniqueid);
//				campaignDao.updateadanoneddetailsincdr(actionId,uniqueid);
//				campaignDao.updatedCallRetry(actionId,uniqueid);
//			}
////			campaignDao.updateadanoneddetailsinCOnt(actionid,"");
////			campaignDao.updateadanoneddetailsincdr(actionid);
//
//		}catch(Exception e) {
//			logger.error("Error in AsteriskService::customerdisconnectdetails event" + e);
//		}
//	}

    public void customerdisconnectdetails(customerdisconnect customerdisconnectEvent) {
        try {
            initiateScheduler();
//            customerdisconnect customerdisconnectEvent = (customerdisconnect) userEvent;
            String customerphone = customerdisconnectEvent.getCustomer();
            String actionid = customerdisconnectEvent.getActionid();
            String uniqueid = customerdisconnectEvent.getCalluniqueid();
            String campaignname = customerdisconnectEvent.getCampaignid();
            String queueid = customerdisconnectEvent.getQueue();
            String callmode = customerdisconnectEvent.getCallmode();
            String calldisconnect = customerdisconnectEvent.getCalldisconnect();
            String isabondoned = customerdisconnectEvent.getAbondoned();
            String tenantId = customerdisconnectEvent.getTenantId();
            String updatedisconnecttime = getUpdateTime(calldisconnect);

            logger.info("customerdisconnectdetails : " + customerdisconnectEvent.toString());

            if (callmode.contains("default")){
                logger.info("On customerdisconnectdetails Enter {} ",customerdisconnectEvent.toString());
                return;
            }
            String[] parts;
            String actionId = null;  // This will be the actionId// This will be the uniqueId
            if (actionid.contains("_")) {
                parts = actionid.split("_", 2); // Split into at most 2 parts
                actionId = parts[0];
                logger.info("In customerdisconnectdetails ActionId: " + actionId + ", Call UniqueId: " + uniqueid);
            } else {
                actionId = actionid;
                uniqueid = actionid; // or "" if you prefer
                logger.info("In customerdisconnectdetails ActionId: " + actionId + ", No UniqueId extracted,same actionId as uniqueid : " + uniqueid);
            }
//            String[] parts = actionid.split("_");
//            String actionId = parts[0];  // This will be the actionId
//            String extractedUniqueId = parts[1];  // This will be the uniqueId
            logger.info("In customerdisconnectdetails ActionId : " + actionId + ", Call UniqueId : " + uniqueid);
            //Timestamp calldisconnect=null;
            Timestamp queueConnectedTime = null;
            String SLAmet = null;
            Integer intWaitTime = null;
            Integer intSLAGoal = 0;
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            String queuewaittime = null;
            logger.debug("AsteriskService  customerdisconnectdetails Method Invoked");
            logger.debug("customerphone :" + customerphone);
            logger.debug("actionid ID :" + actionId);
            logger.debug("uniqueid :" + uniqueid);
            logger.debug("campaignname :" + campaignname);
            logger.debug("queueid : " + queueid);
            logger.debug("callmode : " + callmode);
            logger.info("calldisconnect : " + calldisconnect);
            calldisconnect = formatDialTime(calldisconnect);
            logger.info("calldisconnect : " + calldisconnect);
            logger.info("updatedisconnecttime : " + updatedisconnecttime);
            logger.debug("isabondoned : " + isabondoned);

            if (isabondoned == null || isabondoned.isEmpty()) {
                isabondoned = "N";
                logger.info("isabondoned : " + isabondoned);
            } else if (isabondoned.equalsIgnoreCase("TRUE")) {
                isabondoned = "Y";
                logger.info("isabondoned : " + isabondoned);
                try {
                    queueConnectedTime = campaignDao.getQueueConnectedTime(actionId, uniqueid);
                    String queueConnectedTimeStr = queueConnectedTime.toLocalDateTime()
                            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS"));
                    String strQueueconnectTime =getUpdateTime(queueConnectedTimeStr);


                    logger.info(" queue connect time : "+strQueueconnectTime + "queue connect time : "+queueConnectedTime);
//                    String strQueueconnectTime = sdf.format(queueConnectedTime);

                    intWaitTime = getWaitTime(strQueueconnectTime, calldisconnect);
                    intSLAGoal = getSLAGoal(queueid,tenantId);
                    if (intWaitTime <= intSLAGoal) {
                        SLAmet = "Y";
                    } else {
                        SLAmet = "N";
                    }
                } catch (Exception e) {
                    logger.error("Error in AsteriskService::getqueuewaittime" + e);
                }

                if (intWaitTime != null) {
                    queuewaittime = convertSecondsToHoursMinutes(intWaitTime);
                    logger.info("queue wait  time in HH:MM:SS format : " + queuewaittime);
                }
                campaignDao.customerdisconnectAbnddetails(customerphone, actionId, uniqueid, campaignname, queueid, callmode, calldisconnect, isabondoned, queuewaittime,tenantId);
                campaignDao.insertQueuetimeCDR(actionId, uniqueid, queuewaittime,tenantId);
            } else {
                isabondoned = "N";
            }
            campaignDao.customerdisconnectdetails(customerphone, actionId, uniqueid, campaignname, queueid, callmode, calldisconnect, isabondoned,tenantId);
//			boolean customerdisconnectdetails(String customerphone, String actionid, String uniqueid, String campaignname, String queueid, String callmode, String calldisconnect, String isabondoned) throws Exception;

            //campaignDao.updateadanoneddetailsincdr(customerphone,actionid);
//            if (isabondoned != null && isabondoned.equalsIgnoreCase("Y")) {
//                campaignDao.updateadanoneddetailsinCOnt(actionId, uniqueid,tenantId);
//                campaignDao.updateadanoneddetailsincdr(actionId, uniqueid,tenantId);
//                campaignDao.updatedCallRetry(actionId, uniqueid,tenantId);
//            }
//			campaignDao.updateadanoneddetailsinCOnt(actionid,"");
//			campaignDao.updateadanoneddetailsincdr(actionid);

        } catch (Exception e) {
            logger.error("Error in AsteriskService::customerdisconnectdetails event" + e);
        }
    }


//	public String getMaxWaitTime(String queueID) {
//		String maxWaitTime="00:00:00";
//		try {
//			Integer intWaitTime=campaignDao.getMaxWaitTime(queueID);
//			logger.info("intWaitTime : "+intWaitTime);
//			if(intWaitTime!=null) {
//				maxWaitTime=convertSecondsToHoursMinutes(intWaitTime);
//				logger.info("maxWaitTime : "+maxWaitTime);
//			}
//			logger.info("intWaitTime : "+intWaitTime);
//		}catch(Exception e) {
//			logger.error("error in get max wait Time" + e);
//		}
//		return maxWaitTime;
//	}


    /*
     * public String getMaxWaitTime(String queueID) { String maxWaitTime =
     * "00:00:00"; try { Integer intWaitTime = campaignDao.getMaxWaitTime(queueID);
     * logger.info("intWaitTime : {}", intWaitTime);
     *
     * if (intWaitTime != null) { maxWaitTime =
     * convertSecondsToHoursMinutes(intWaitTime); logger.info("maxWaitTime : {}",
     * maxWaitTime); }
     *
     * logger.info("Final intWaitTime : {}", intWaitTime); } catch (Exception e) {
     * logger.error("Error in getMaxWaitTime for queueID {}: {}", queueID,
     * e.getMessage(), e); } return maxWaitTime; }
     */

    private String convertSecondsToHoursMinutes(int seconds) {
        if (seconds < 0) {
            return "00:00:00"; // Handle negative values appropriately
        }

        int hours = seconds / 3600;
        int minutes = (seconds % 3600) / 60;
        int secs = seconds % 60;

        return String.format("%02d:%02d:%02d", hours, minutes, secs);
    }


//	public Integer getSLAMetrics(String queueID){
//		Integer SLAMetrics=null;
//		try{
//			Calendar cal=Calendar.getInstance();
//			cal.set(Calendar.MONTH, cal.get(Calendar.MONTH)-1);
//			cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
//			cal.set(Calendar.HOUR_OF_DAY,cal.getActualMinimum(Calendar.HOUR_OF_DAY));
//			cal.set(Calendar.MINUTE,cal.getActualMinimum(Calendar.MINUTE));
//			cal.set(Calendar.SECOND,cal.getActualMinimum(Calendar.SECOND));
//			Date startDate=cal.getTime();
//			cal.set(Calendar.DAY_OF_MONTH,cal.getActualMinimum(Calendar.DAY_OF_MONTH));
//			Date endDate=cal.getTime();
//			Integer offeredCalls=campaignDao.getOfferedCalls(queueID, startDate, endDate);
//			Integer slmetcalls=campaignDao.getSLAMetCalls(queueID, startDate, endDate);
//			if(offeredCalls!=null && slmetcalls!=null && offeredCalls>0 && slmetcalls>0){
//				SLAMetrics=(slmetcalls/offeredCalls)*100;
//			}
//		}catch(Exception e){
//			logger.error("error in get SLA metrics" + e);
//		}
//		return SLAMetrics;
//	}


    public ResponseEntity<GenericResponse> getQueueSLA(String skillsetId) {

        GenericResponse genericResponse = new GenericResponse();
        Map<String, Integer> mapQueueSLAMetrics = new HashMap<>();
        Integer queueSLAMetrics = null;
        try {
            List<String> getSkillIIdbyQueueId = campaignDao.getSkillIIdbyQueueId(skillsetId);
//            queueSLAMetrics = getSLAMetrics(queueId);
            for (String queueId : getSkillIIdbyQueueId) {
                queueSLAMetrics += getSLAMetrics(queueId);
                logger.info("queueSLAMetrics" + queueSLAMetrics + " For Queue Id : " + queueId);
            }
            logger.info("Queue SLA Metrics " + queueSLAMetrics);

            if (queueSLAMetrics != null) {
                mapQueueSLAMetrics.put("QueueSLA", queueSLAMetrics);
                genericResponse.setStatus(200);
                genericResponse.setValue(mapQueueSLAMetrics);
                genericResponse.setMessage("Success");
            } else {
                logger.error("Error in asteriskservice:: Queue SLA Metrics NULL");
                mapQueueSLAMetrics.put("QueueSLA", 0);
                genericResponse.setStatus(200);
                genericResponse.setValue(mapQueueSLAMetrics);
                genericResponse.setMessage("No data Found");
            }
        } catch (Exception e) {
            logger.error("Error in asteriskservice::Queue SLA Metrics " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }

        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    /*
     * public static void main(String[] args) { Calendar cal =
     * Calendar.getInstance(); cal.set(Calendar.MONTH, cal.get(Calendar.MONTH) - 1);
     * cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
     * cal.set(Calendar.HOUR_OF_DAY, cal.getActualMinimum(Calendar.HOUR_OF_DAY));
     * cal.set(Calendar.MINUTE, cal.getActualMinimum(Calendar.MINUTE));
     * cal.set(Calendar.SECOND, cal.getActualMinimum(Calendar.SECOND)); Date
     * startdate = cal.getTime(); System.out.println(startdate); SimpleDateFormat
     * sdf = new SimpleDateFormat("yyyy-MM-dd hh:mm:ss");
     * System.out.println(sdf.format(startdate));
     *
     * cal.set(Calendar.DAY_OF_MONTH, cal.getActualMinimum(Calendar.DAY_OF_MONTH));
     * Date EndDate = cal.getTime(); System.out.println(EndDate); }
     */


//            Executors.newScheduledThreadPool(20); // or higher


    public void initiateScheduler() {
        if (!schedulerInitiated) {
            logger.info("Initiating Reset Scheduler");

            // Calculate time until midnight in minutes
            long now = System.currentTimeMillis();
            long initialDelayinMinutes = calculateInitialDelayUntilMidnight(now);
            logger.info("Initial delay is: " + initialDelayinMinutes + " minutes");

            // Schedule to run once every 24 hours (1440 minutes)
            scheduler.scheduleAtFixedRate(this::resetMap, initialDelayinMinutes, 1440, TimeUnit.MINUTES);
            schedulerInitiated = true;
        }
    }

    @PreDestroy
    public void destroy() {
        logger.info("Shutdown ....");
        scheduler.shutdownNow();
    }


    private void resetMap() {

        logger.info("Resetting the Daily Map");

        // Clear existing data structures
        if (eventCache != null) {
            eventCache.clear();
        }
        if (eventQueueAbanCall != null) {
            eventQueueAbanCall.clear();
        }
        if (eventcallAnswered != null) {
            eventcallAnswered.clear();
        }
        if (eventCallOfferCount != null) {
            eventCallOfferCount.clear();
        }
        if (abandonedIdDetails != null) {
            abandonedIdDetails.clear();
        }
        if (eventQueuewaitCall != null) {
            eventQueuewaitCall.clear();
        }

        // Reinitialize data structures
//        eventCache = new ConcurrentHashMap<>();
//        eventQueueAbanCall = new ConcurrentHashMap<>();
//        eventcallAnswered = new ConcurrentHashMap<>();
//        eventCallOfferCount = new ConcurrentHashMap<>();
//        abandonedIdDetails = new LinkedList<>();
//        eventQueuewaitCall = new ConcurrentHashMap<>();
        // mapQueueLevelSLADetails = new ConcurrentHashMap<>();
        String val = redisService.cleanSkillset();
        logger.info("Skillset Metrics cleared {} at {} ", val, LocalDateTime.now().toString());
        logger.info("Resetting Notification Map ");
        campaignService.clearMap();
        logger.info("Resetted Map ");
    }


    /*
     * private long calculateInitialDelayUntilMidnight() { long now =
     * System.currentTimeMillis(); Calendar cal=Calendar.getInstance();
     * cal.setTimeInMillis(now);
     * System.out.println("Calendar Time : "+cal.getTime()); long midnight = ((now /
     * 86400000) + 1) * 86400000; // Next midnight timestamp
     * cal.setTimeInMillis(midnight);
     * System.out.println("Calendar Midnight Time : "+cal.getTime()); long
     * delayMillis = midnight - now; // Delay in milliseconds
     *
     * // Convert milliseconds to minutes long delayMinutes = delayMillis / (1000 *
     * 60); // 1000 milliseconds in a second, 60 seconds in a minute long
     * delayHours=delayMinutes/60;
     * System.out.println("Delay in Hours :"+delayHours); return delayMinutes; }
     */


    private long calculateInitialDelayUntilMidnight(long now) {
        // Get the current time in the system's default time zone
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);

        // Set to midnight of the current day
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        // Move to the next midnight
        cal.add(Calendar.DAY_OF_MONTH, 1);

        long midnight = cal.getTimeInMillis();
        long delayMillis = midnight - now;

        // Convert milliseconds to minutes
        return delayMillis / (1000 * 60);
    }


    private static String getFormattedTime(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        return String.format("%tF %<tT %<tZ", cal); // %<tZ to include time zone
    }


//    public static void main(String[] args) {
//
//    	AsteriskService instance = new AsteriskService();
//        // Test delay calculation
//    	long now=System.currentTimeMillis();
//        long delayMinutes = instance.calculateInitialDelayUntilMidnight(now);
//        System.out.println("Delay until next midnight (in minutes): " + delayMinutes);
//        System.out.println("Current Time (UTC): " + getFormattedTime(now));
//        System.out.println("Next Midnight Time (UTC): " + getFormattedTime(now + delayMinutes * 60 * 1000));
//        System.out.println("Delay in Minutes: " + delayMinutes);
//        System.out.println("Delay in Hours: " + delayMinutes / 60);
//        // Initiate the scheduler
//    }


    public Integer getSLAMetrics(String queueID) {
        Integer SLAMetrics = null;
        try {
            Calendar cal = Calendar.getInstance();
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd hh:mm:ss");
            cal.set(Calendar.MONTH, cal.get(Calendar.MONTH) - 1);
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
            cal.set(Calendar.HOUR_OF_DAY, cal.getActualMinimum(Calendar.HOUR_OF_DAY));
            cal.set(Calendar.MINUTE, cal.getActualMinimum(Calendar.MINUTE));
            cal.set(Calendar.SECOND, cal.getActualMinimum(Calendar.SECOND));
            Date endDate = cal.getTime();
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMinimum(Calendar.DAY_OF_MONTH));
            Date startDate = cal.getTime();

            String callStartDate = sdf.format(startDate);
            String callEndDate = sdf.format(endDate);

            Integer offeredCalls = campaignDao.getOfferedCalls(queueID, callStartDate, callEndDate);
            logger.info("offered call count for the queue : " + offeredCalls + " : " + queueID + ":" + callStartDate + ":" + callEndDate);
            Integer slmetcalls = campaignDao.getSLAMetCalls(queueID, callStartDate, callEndDate);
            logger.info("sla met calls count for the queue : " + slmetcalls + " : " + queueID + ":" + callStartDate + ":" + callEndDate);
            if (offeredCalls != null && slmetcalls != null && offeredCalls > 0 && slmetcalls > 0) {
                //SLAMetrics=(slmetcalls/offeredCalls)*100;
                //SLAMetrics = (int) Math.round((slmetcalls * 100.0) / offeredCalls);
                double percentage = (double) slmetcalls / offeredCalls * 100.0;
                SLAMetrics = (int) Math.round(percentage);
                logger.info("sla metric for the queue : " + SLAMetrics + " : " + queueID);
            }
        } catch (Exception e) {
            logger.error("error in get SLA metrics" + e);
        }
        return SLAMetrics;
    }


//    private String getUpdateTime(String currentTimeStr) {
//        String updatedTimeStr = null;
//        try {
//            DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
//
//            LocalDateTime dateTime;
//
//            if (currentTimeStr.contains(".")) {
//                // If nanoseconds are present, cut off after seconds
//                String trimmed = currentTimeStr.substring(0, currentTimeStr.indexOf('.'));
//                dateTime = LocalDateTime.parse(trimmed);
//            } else {
//                dateTime = LocalDateTime.parse(currentTimeStr);
//            }
//
//            LocalDateTime updatedDateTime = dateTime.plusHours(4);
//            updatedTimeStr = updatedDateTime.format(outputFormatter);
//
//        } catch (Exception e) {
//            logger.error("Error parsing time in getUpdateTime(): {}", currentTimeStr, e);
//        }
//        return updatedTimeStr;
//    }


    private String getUpdateTime(String currentTimeStr) {
        String updatedTimeStr = null;
        try {
            if (currentTimeStr.length() > 23) {
                currentTimeStr = currentTimeStr.substring(0, 23);
            }

            DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");
            DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

            LocalDateTime localDateTime = LocalDateTime.parse(currentTimeStr, inputFormatter);
            LocalDateTime updatedDateTime = localDateTime.plusHours(4); // adjust timezone manually if needed
            updatedTimeStr = updatedDateTime.format(outputFormatter);

        } catch (Exception e) {
            logger.error("Error parsing time in getUpdateTime(): " + currentTimeStr, e);
        }
        return updatedTimeStr;
    }


    public Map<String, Map<String, Integer>> getSupervisorRTSocketData() {
        Map<String, Map<String, Integer>> mapRTData = new ConcurrentHashMap<>();
        try {
//            pushData();
            logger.info("Pushing data to Redis");
            redisService.pushData();
            logger.info("Pushing data to Redis Completed");

//            eventListener.sendQueuAbandonedCallDetails("callsabandoned-queue", eventQueueAbanCall);
//            eventListener.sendQueueWaitCallDetails("callswaiting-queue", eventQueuewaitCall);
//            eventListener.sendQueueAnsweredDetails("callsanswered-queue", eventcallAnswered);
//            eventListener.sendCallsOfferedcallDetails("callsoffered-queue", eventCallOfferCount);


            /*
             * mapRTData.put("callsabandoned-queue",eventQueueAbanCall);
             * mapRTData.put("callswaiting-queue",eventQueuewaitCall);
             * mapRTData.put("callsanswered-queue",eventcallAnswered);
             * mapRTData.put("callsoffered-queue",eventCallOfferCount);
             */

        } catch (Exception e) {
            logger.error("error RT Socket Data API " + e.getMessage());
        }
        return mapRTData;
    }


    public ResponseEntity<GenericResponse> getSupervisorRTData() {
        GenericResponse genericResponse = new GenericResponse();
        Map<String, Map<String, Integer>> mapRTData = new ConcurrentHashMap<String, Map<String, Integer>>();
        try {
            mapRTData = getSupervisorRTSocketData();
            if (mapRTData != null) {
                genericResponse.setStatus(200);
                genericResponse.setValue(mapRTData);
                genericResponse.setMessage("Success");
            } else {
                logger.error("Error in Asterisk Service:: RT Data is NULL");
                genericResponse.setStatus(400);
                genericResponse.setValue("Failure");
                genericResponse.setMessage("No data Found");
            }
        } catch (Exception e) {
            logger.error("Error in asteriskService::getSupervisorRTData " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }


    //	public void connectagentdetails(UserEvent userEvent) {
//		try {
//			connectagent connectagentEvent=(connectagent) userEvent;
//			String customerphone=connectagentEvent.getCustomer();
//			String actionid=connectagentEvent.getActionid();
//			String uniqueid=connectagentEvent.getCalluniqueid();
//			String campaignname=connectagentEvent.getCampaignid();
//			String queueid=connectagentEvent.getQueue();
//			String callmode=connectagentEvent.getCallmode();
//			String callconnecttime=connectagentEvent.getCallconnect();
////			String callconnecttime=getUpdateTime(connectagentEvent.getCallconnect()); //ForUAT
//
//			String connectedagentextn=connectagentEvent.getConnectedagent();
//			String updatedconnecttime=getUpdateTime(callconnecttime);
//			Timestamp queueConnectedTime=null;
//			String SLAmet=null;
//			Integer intWaitTime=null;
//			Integer intSLAGoal=null;
//			SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
//			logger.info("updated connect time : "+callconnecttime);
//			try{
//				queueConnectedTime=campaignDao.getQueueConnectedTime(actionid, uniqueid);
//				String strQueueconnectTime=sdf.format(queueConnectedTime);
//
//				intWaitTime=getWaitTime(strQueueconnectTime, callconnecttime);
//				intSLAGoal=getSLAGoal(queueid);
//				if(intWaitTime<=intSLAGoal) {
//					SLAmet="Y";
//				}else {
//					SLAmet="N";
//				}
//			}catch(Exception e) {
//				logger.error("Error in AsteriskService::getqueuewaittime" + e);
//			}
//
//			logger.info("AsteriskService  connectagentdetails Method Invoked");
//			logger.info("customerphone :"+customerphone);
//			logger.info("actionid ID :"+actionid);
//			logger.info("uniqueid :"+uniqueid);
//			logger.info("campaignname :"+campaignname);
//			logger.info("queueid : "+queueid);
//			logger.info("callmode : "+callmode);
//			logger.info("callconnecttime : "+callconnecttime);
//			logger.info("connectedagentextn : "+connectedagentextn);
//			logger.info("queueConnectedTime : "+queueConnectedTime);
//			logger.info("queuewaittime : "+intWaitTime);
//			String queuewaittime=null;
//			if(intWaitTime!=null)
//			{
//				queuewaittime=convertSecondsToHoursMinutes(intWaitTime);
//				logger.info("queue wait  time in HH:MM:SS format : "+queuewaittime);
//			}
//			campaignDao.connectagentdetails(customerphone,actionid, uniqueid,campaignname, queueid, callmode,callconnecttime,connectedagentextn,SLAmet,queuewaittime);
//			campaignDao.insertQueuetimeCDR(customerphone,actionid,uniqueid,queuewaittime);
//		}catch(Exception e) {
//			logger.error("Error in AsteriskService::connectagentdetails event" + e);
//		}
//	}
//}
    public void connectagentdetails(connectagent connectagentEvent) {
        try {
//            connectagent connectagentEvent = (connectagent) userEvent;



            String customerphone = connectagentEvent.getCustomer();
            String actionid = connectagentEvent.getActionid();
            String uniqueid = connectagentEvent.getCalluniqueid();
            String campaignname = connectagentEvent.getCampaignid();
            String queueid = connectagentEvent.getQueue();
            String callmode = connectagentEvent.getCallmode();
            String callconnecttime = connectagentEvent.getCallconnect();
            String connectedagentextn = connectagentEvent.getConnectedagent();
            String updatedconnecttime = getUpdateTime(callconnecttime);
            logger.info("Updated connect time: {}", updatedconnecttime);
            String tenantId = connectagentEvent.getTenantId();

            if (callmode.contains("default")){
                logger.info("On connectagentEvent Enter {} ",connectagentEvent.toString());
                return;
            }

            Timestamp queueConnectedTime = null;
            String SLAmet = null;
            Integer intWaitTime = null;
            Integer intSLAGoal = null;
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

            logger.info("Updated connect time: {}", callconnecttime);
            String actionId = null;
            try {
//                String[] parts = actionid.split("_");
//                actionId = parts[0];  // This will be the actionId
//                String extractedUniqueId = parts[1];

                String[] parts; // This will be the actionId// This will be the uniqueId
                if (actionid.contains("_")) {
                    parts = actionid.split("_", 2); // Split into at most 2 parts
                    actionId = parts[0];
                    logger.info("In connectagentdetails ActionId: " + actionId + ", Call UniqueId: " + uniqueid);
                } else {
                    actionId = actionid;
                    uniqueid = actionid; // or "" if you prefer
                    logger.info("In connectagentdetails ActionId: " + actionId + ", No UniqueId extracted,same actionId as uniqueid : " + uniqueid);
                }
                queueConnectedTime = campaignDao.getQueueConnectedTime(actionId, uniqueid);

                if (queueConnectedTime != null) {
                    String queueConnectedTimeStr = queueConnectedTime.toLocalDateTime()
                            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS"));
                    logger.info("queue connect time :"+ queueConnectedTimeStr);
                    String strQueueconnectTime =getUpdateTime(queueConnectedTimeStr);

                    logger.info("queue connect time after formatting :"+ strQueueconnectTime +"and updated connect time : "+updatedconnecttime);
                    intWaitTime = getWaitTime(strQueueconnectTime, updatedconnecttime);
                    logger.info("connectagentdetails Queue wait time in seconds: {}", intWaitTime);
                    intSLAGoal = getSLAGoal(queueid,tenantId);

                    SLAmet = (intWaitTime <= intSLAGoal) ? "Y" : "N";
                } else {
                    logger.info("No queue connected time found for actionid: {} and uniqueid: {}", actionid, uniqueid);
                }
            } catch (Exception e) {
                logger.error("Error in AsteriskService::getqueuewaittime", e);
            }

            logger.info("AsteriskService connectagentdetails Method Invoked");
            logger.info("customerphone: {}", customerphone);
            logger.info("actionid: {}", actionId);
            logger.info("uniqueid: {}", uniqueid);
            logger.info("campaignname: {}", campaignname);
            logger.info("queueid: {}", queueid);
            logger.info("callmode: {}", callmode);
            logger.info("callconnecttime: {}", formatDialTime(callconnecttime));
            callconnecttime = formatDialTime(callconnecttime);
            logger.info("connectedagentextn: {}", connectedagentextn);
            logger.info("queueConnectedTime: {}", queueConnectedTime);
            logger.info("queuewaittime: {}", intWaitTime);


            String queuewaittime = null;
            if (intWaitTime != null) {
                queuewaittime = convertSecondsToHoursMinutes(intWaitTime);
                logger.info("Queue wait time in HH:MM:SS format: {}", queuewaittime);
            }

            campaignDao.connectagentdetails(customerphone, actionId, uniqueid, campaignname, queueid, callmode, callconnecttime, connectedagentextn, SLAmet, queuewaittime,tenantId);
            campaignDao.insertQueuetimeCDR(actionId, uniqueid, queuewaittime,tenantId);

        } catch (Exception e) {
            logger.error("Error in AsteriskService::connectagentdetails event", e);
        }
    }

    @PostConstruct
    public void loadInitialData() {
        try {
//            String currentDate = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
//            List<QueueData> queueDataList = campaignDao.getAllQueueData(currentDate);
//            if (eventCallOfferCount == null) eventCallOfferCount = new ConcurrentHashMap<>();
//            if (eventcallAnswered == null) eventcallAnswered = new ConcurrentHashMap<>();
//            if (eventQueueAbanCall == null) eventQueueAbanCall = new ConcurrentHashMap<>();
//            for (QueueData data : queueDataList) {
//                String queueName = data.getQueueName();
//                eventCallOfferCount.put(queueName, data.getCallOfferCount());
//                eventcallAnswered.put(queueName, data.getCallAnsweredCount());
//                eventQueueAbanCall.put(queueName, data.getCallAbandonedCount());
//                logger.info("QueueData: {}", data.toString());
//            }
            getSupervisorRTSocketData();
            logger.info("Initial data loaded successfully.");
        } catch (Exception e) {
            logger.error("Unexpected error loading initial data: ", e);
        }
    }

    //    public String downloadHttpsAudioToTemp(String httpsUrl) throws IOException {
//        URL url = new URL(httpsUrl);
//        String tempId = UUID.randomUUID().toString();
//        String filename = tempId + ".wav";
//        File destination = new File(TEMP_AUDIO_DIR + filename);
//
//        try (InputStream input = url.openStream()) {
//            Files.copy(input, destination.toPath());
//        }
//
//        return filename.substring(0, filename.lastIndexOf('.')); // remove .wav for Playback
//    }
    private static final String TEMP_AUDIO_DIR = "/tmp/";

    public void playPromptOrMusic(String callerChannel) throws IOException {

        logger.info("Play Prompt on this channels : " + callerChannel);
        try {
            AgiAction agiAction = new AgiAction();
            agiAction.setChannel(callerChannel); // The active channel to play the audio to
            agiAction.setCommand("EXEC Playback acd_holdmusic"); // Playback command
            agiAction.setCommandId("PlayPromptOrMusic"); // Optional Command ID for tracking
            agiAction.setActionId(UUID.randomUUID().toString()); // Unique Action ID


            ManagerResponse response = managerConnection.sendAction(agiAction, 30000); // 30 seconds timeout


            if ("Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("Playback command executed successfully: {}", response.getMessage());
            } else {
                logger.error("Failed to execute Playback command. Response: {}, Message: {}",
                        response.getResponse(), response.getMessage());
            }
        } catch (Exception e) {
            logger.error("Error while executing Playback command: {}", e.getMessage(), e);
        }
    }

    public String getChannelVariable(String channel, String variable) {
        try {
            GetVarAction getVarAction = new GetVarAction();
            getVarAction.setChannel(channel);  // Set the channel name
            getVarAction.setVariable(variable);  // Set the variable name
            ManagerResponse response = managerConnection.sendAction(getVarAction, 30000);
            return response.getAttribute(variable);  // Get the variable value
        } catch (Exception e) {
            logger.error("Failed to retrieve variable {} for channel {}: {}", variable, channel, e.getMessage());
            return null;
        }
    }


    public String dial(String contactDet) {
        logger.info("Contact Details: {}", contactDet);

        try {
            String outcallerid = "+911213105627";
            String siptrunk = "callanywhere-jio";
            String trunktype = "sip";
            String cdrapi = "mycdrapi";
            String queuename = "fewestcalls";
            String actionid = UUID.randomUUID().toString();
            String campaignId = "C_01";
            String callmode = "autocall";
            String color = "blue";
            String custId = "cust001";

//

            // SEND ORIGINATE ACTION
            logger.info("Dialing customer phone number: {}", contactDet);
            actionid = UUID.randomUUID().toString();
            String dialstring = trunktype.equalsIgnoreCase("pjsip")
                    ? "PJSIP/" + contactDet + "@" + siptrunk
                    : "SIP/" + siptrunk + "/" + contactDet;
            logger.info("Dial string: {} and actionId : {}", dialstring, actionid);

            // ORIGINATE CALL
            OriginateAction originateAction = new OriginateAction();
            originateAction.setChannel(dialstring);
            originateAction.setCallerId(outcallerid);
            originateAction.setApplication("AGI");
            originateAction.setData("AGI:async");
//            ;
//            originateAction.setApplication("ChanSpy");
//            originateAction.setData("PJSIP/0022,qw");
            originateAction.setActionId(actionid);
            originateAction.setAsync(true);
            originateAction.setVariable("queueName", "Test");
            originateAction.setVariable("campaignId", campaignId);
            originateAction.setVariable("routingType", "Round Robin (M)");
            originateAction.setVariable("phone", contactDet);
            originateAction.setVariable("callStart", LocalDateTime.now().toString());

            if (managerConnection.getState() == ManagerConnectionState.CONNECTED) {
                logger.info("Manager connection is active. Sending originate action...");
                ManagerResponse response = managerConnection.sendAction(originateAction, 30000);

                if (response == null) {
                    logger.error("Response from Asterisk is null. Action might not have been sent correctly.");
//                    return;
                }


                logger.info("Response received: {}", response.getResponse());
                logger.info("Message: {}", response.getMessage());


                if ("Success".equals(response.getResponse())) {
                    logger.info("Call initiated successfully.");

//                    sendUserEvent(contactDet.getPhoneNumber(), originateAction.getChannel(), actionid);
                } else {
                    logger.warn("Failed to originate the call. Response: {}", response.getResponse());
                }
            } else {
                logger.warn("Manager connection is not connected.");
            }

        } catch (Exception e) {
            logger.error("An error occurred during the dial process: {}", e.getMessage(), e);
        }
        return "An error occurred during the dial process";
    }


    public void handleDeviceStateChange(DeviceStateChangeEvent event) {
        String device = event.getDevice();
        String state = event.getState();


        Double time = event.getTimestamp();
        Date receivedDate = event.getDateReceived();
        // Extract agent extension from the device string (e.g., PJSIP/1234 -> 1234)
        logger.info("Device : " + event.toString());
        logger.info("Time : " + time + "Date Recieved : " + receivedDate);

        state = mapDeviceStateToAgentStatus(state);
        device = extractValueAfterSlash(device);

        if (device != null) {

            if (state == null) {
                state = "INUSE";
            }
            logger.info("Updating on the Redis");
            logger.info("Agent Current Status: " + state + " | Device Extension: " + device);
            boolean val = redisService.agentLiveStatus(device, state);
            if (state.equalsIgnoreCase("NOT_INUSE") || state.equalsIgnoreCase("Available")) {
                sendQueueAgentUpdateEvent(device);
                logger.info("Agent {} is available {} : ", device, state);
            } else {
                logger.info("Agent {} is not available {} : ", device, state);
            }

            logger.info("Redis Update Response: " + val);
        } else {
            logger.info("Agent Current Status is not or empty : " + state + " | Device Extension: " + device);
        }

        if (device != null && !device.equalsIgnoreCase("null")) {
            if (state != null && (state.equalsIgnoreCase("UNAVAILABLE") || state.equalsIgnoreCase("Offline"))) {
                logger.info("update Agent Status as Offline in redis for this device : {} and state {} ", device, state);
                String response = redisService.updateAgentStatusasOffline(device);
                logger.info("And Update Response for Redis {} ", response);
            }
        }
    }

    public void sendQueueAgentUpdateEvent(String device) {
        logger.info("Invoke method on sending the message this agent available {} ", device);
        if (device == null) {
            return;
        }
        AgentDetailDTO agentDetailDTO = redisService.getUserDetail(device);

        if (agentDetailDTO == null){
            return;
        }

        List<String> skillSets = Optional.ofNullable(agentDetailDTO.getSkillSetDetails())
                .orElse(Collections.emptyList())
                .stream()
                .map(SkillSetDetail::getSkillSetName)
                .filter(name -> name != null && !name.trim().isEmpty()) // ignore null or empty
                .collect(Collectors.toList());

        if (skillSets.isEmpty()){
            return;
        }

        for (String skillSet : skillSets) {

            String campaignId = agentDetailDTO.getCampaignLogin();
            String type = agentDetailDTO.getAgentRequest().getType();
            MessageAgent agent = new MessageAgent();
            agent.setCampaignId(campaignId);
            agent.setSkillset(skillSet);
            agent.setType(type);
            agent.setStrategy(campaignService.getStrategy(campaignId));
            agent.setTenantId(agentDetailDTO.getAgentRequest().getTenantId());

            if (campaignId != null && !campaignId.isEmpty() && campaignId.contains("C_")) {
                agent.setType("OutBound");
            }

            logger.info("Invoke agent available in this details : {} ", agent.toString());

            if (type != null && type.equalsIgnoreCase("InBound")) {
                agent.setStrategy("rrmemory");
                agent.setType("InBound");
                agent.setSkillset(skillSet);
                agent.setCampaignId(null);
                String val = queueService.pushToQueueAgent(agent);
                logger.info("On Call Received Method -> Agent changed the status from push to queue for one InBound call handled on the queue: {}", val);

            } else if (agent != null &&
                    agent.getSkillset() != null && !agent.getSkillset().isEmpty() &&
                    agent.getCampaignId() != null && !agent.getCampaignId().isEmpty() &&
                    agent.getStrategy() != null && !agent.getStrategy().isEmpty() &&
                    agent.getType() != null && !agent.getType().isEmpty()) {
                CompletableFuture.runAsync(() -> queueService.pushToQueueAgent(agent));
                logger.info("Status from push to queue for one call handled on the queue: {}", agent.toString());
            } else {
                logger.info("Status: Missing or empty required fields in messageAgent");
            }
        }
    }

    private String mapDeviceStateToAgentStatus(String state) {
        switch (state) {
            case "NOT_INUSE":
                return "Available";
            case "INUSE":
                return "Busy";
            case "RINGING":
                return "Ringing";
            case "UNAVAILABLE":
                return "Offline";
            case "ONHOLD":
                return "On Hold";
            default:
                return "Offline";
        }
    }

    private String extractValueAfterSlash(String input) {
        if (input == null || input.isEmpty()) {
            return "null"; // Return "null" if the input is null or empty
        }

        // Check if the input starts with "PJSIP/" and process only if it matches
        if (input.startsWith("PJSIP/")) {
            String[] parts = input.split("/"); // Split the string around the slash
            if (parts.length > 1) {
                return parts[1]; // Return the part after "PJSIP/"
            }
        }

        return "null"; // Return "null" for inputs that don't match the pattern
    }

    private Map<String, Integer> stringMap = new HashMap<String, Integer>();

    private AgentDetailDTO getAgentDataRedis(DeviceStateChangeEvent event) {
        String pbxExt = extractValueAfterSlash(event.getDevice());
        String currentStatus = mapDeviceStateToAgentStatus(event.getState());

        logger.info("Agent : " + event.toString());
        logger.info("Event Ext : " + event.getDevice() + "  Status : " + event.getState());

        if (pbxExt != null && !pbxExt.isEmpty() && !pbxExt.equalsIgnoreCase("null")) {
            logger.info("PbxExt : " + pbxExt + " Current Status : " + currentStatus);

            String redisKey = "AgentDetail_" + pbxExt;
//            AgentDetailDTO agentDataRedis = redisService.retrieveAgentRedis(redisKey);
            AgentDetailDTO agentDataRedis = null;
            if (agentDataRedis == null) {
                logger.error("Agent data not found in Redis for key: " + redisKey);
                return null;
            }

            agentDataRedis.setPbxExtn(pbxExt);
            agentDataRedis.setStatus(currentStatus);

            AgentCallData agentCallDataRedis = agentDataRedis.getAgentCallData();
            if (agentCallDataRedis == null) {
                agentCallDataRedis = new AgentCallData();
            }

            Integer val = 0;
            switch (event.getState()) {
                case "INUSE":
                    agentCallDataRedis.setActive_call_count(agentCallDataRedis.getActive_call_count() + 1);
                    agentCallDataRedis.setTotal_ongoing(agentCallDataRedis.getTotal_ongoing() + 1);
                    agentCallDataRedis.setLast_call_start_time(LocalDateTime.now().toString());
                    stringMap.put(
                            agentDataRedis.getPbxExtn(),
                            stringMap.getOrDefault(agentDataRedis.getPbxExtn(), 0) + 1
                    );

                    agentCallDataRedis.setTotal_completed(stringMap.get(agentDataRedis.getPbxExtn()));
                    agentCallDataRedis.setOnCall(true);
                    break;

                case "NOT_INUSE":
                    agentCallDataRedis.setActive_call_count(Math.max(0, agentCallDataRedis.getActive_call_count() - 1));
                    agentCallDataRedis.setTotal_ongoing(Math.max(0, agentCallDataRedis.getTotal_ongoing() - 1));
                    agentCallDataRedis.setOnCall(false);
                    break;

                case "RINGING":
                    agentCallDataRedis.setQueued_count(agentCallDataRedis.getQueued_count() + 1);
                    break;

                case "ONHOLD":
                    agentCallDataRedis.setTotal_ongoing(agentCallDataRedis.getTotal_ongoing() + 1);
                    agentCallDataRedis.setOnCall(true);
                    break;

                default:
                    logger.info("Unhandled state: " + event.getState());
                    break;
            }

            agentDataRedis.setAgentCallData(agentCallDataRedis);

            logger.info("Updated Agent Data with Call Info: " + agentDataRedis.toJson());

            redisService.storeAgent(redisKey, agentDataRedis);
            List<SkillSetDetail> agentSkillSetRedis = agentDataRedis.getSkillSetDetails();

            if (agentSkillSetRedis != null && !agentSkillSetRedis.isEmpty()) {
                for (SkillSetDetail skillSet : agentSkillSetRedis) {
                    if (skillSet != null) {
                        String skill = skillSet.getSkillSetName(); // Assuming getSkill() method exists
                        if (skill != null && !skill.trim().isEmpty()) {
//                            queueService.pushToQueueAgent(skill);
                            logger.info("In Skill value : " + skill);
                        }
                    }
                }
            }
            return agentDataRedis;
        } else {
            logger.info("PbxExt is null");
            return null;
        }
    }


    public boolean moveCustomerToConference(String callerChannel, String conferenceRoom) {
        try {
            logger.info("Moving customer channel [{}] to conference room [{}]", callerChannel, conferenceRoom);

            AgiAction agiAction = new AgiAction();
            agiAction.setChannel(callerChannel);
            agiAction.setCommand("EXEC ConfBridge " + conferenceRoom);
            agiAction.setCommandId("MoveCustomerToConf");
            agiAction.setActionId(UUID.randomUUID().toString());

            ManagerResponse response = managerConnection.sendAction(agiAction, 5000);

            if ("Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("Customer successfully joined the conference room.");
                return true;
            } else {
                logger.warn("Failed to move customer to conference: {}", response.getMessage());
                return false;
            }
        } catch (Exception e) {
            logger.error("Exception while moving customer to conference: {}", e.getMessage(), e);
            return false;
        }
    }

    //    public String blindTransfer(String channel, String targetChannel) {
//        try {
//            System.out.println("Initiating Blind Transfer for Channel: " + channel + " to Target Channel: " + targetChannel);
//
//            AgiAction agiAction = new AgiAction();
//            agiAction.setChannel(channel);
//            agiAction.setCommand("EXEC BlindTransfer " + targetChannel); // Correct AGI command for blind transfer
//            agiAction.setActionId(UUID.randomUUID().toString());
//
//            ManagerResponse response = managerConnection.sendAction(agiAction, 30000);
//
//            if (response == null) {
//                return "Blind Transfer failed: Response is null";
//            } else {
//                return "Blind Transfer initiated: " + response.getMessage();
//            }
//        } catch (Exception e) {
//            e.printStackTrace();
//            return "Error in Blind Transfer: " + e.getMessage();
//        }
//    }


    public String bridge(String channel1, String channel2) throws IOException, TimeoutException {
        BridgeAction bridgeAction = new BridgeAction();
        bridgeAction.setChannel1(channel1);
        bridgeAction.setChannel2(channel2);
        bridgeAction.setActionId(UUID.randomUUID().toString());
        bridgeAction.setTone(true);


        logger.info("Manager connection is active. Sending originate action...");
        ManagerResponse response = managerConnection.sendAction(bridgeAction, 30000);

        if (response == null) {
            logger.error("Response from Asterisk is null. Action might not have been sent correctly.");
            return "Failed: Response is null";
        }

        logger.info("Response received: {}", response.getResponse());
        logger.info("Message: {}", response.getMessage());

        if ("Success".equals(response.getResponse())) {
            logger.info("Call initiated successfully.");
        } else {
            logger.info("Not Call initiated successfully.");
        }

        return response.toString();
    }

    public String initiateCallTransfer(String fromChannel, String targetExtension, String agentChannel) throws IOException, TimeoutException {

        String actionid = UUID.randomUUID().toString();

        String outcallerid = "+911213105627";

        // ORIGINATE CALL
        OriginateAction originateAction = new OriginateAction();
        originateAction.setChannel(agentChannel);
        originateAction.setCallerId(outcallerid);
        originateAction.setApplication("AGI");
        originateAction.setData("AGI:async");
        originateAction.setActionId(actionid);
        originateAction.setAsync(true);
        if (managerConnection.getState() == ManagerConnectionState.CONNECTED) {
            logger.info("Manager connection is active. Sending originate action...");
            ManagerResponse response = managerConnection.sendAction(originateAction, 30000);

            if (response == null) {
                logger.error("Response from Asterisk is null. Action might not have been sent correctly.");
                return "Failed: Response is null";
            }

            logger.info("Response received: {}", response.getResponse());
            logger.info("Message: {}", response.getMessage());

            if ("Success".equals(response.getResponse())) {
                logger.info("Call initiated successfully.");

                managerConnection.addEventListener(event -> {
                    if (event instanceof DialEndEvent) {
                        DialEndEvent dialEndEvent = (DialEndEvent) event;
                        // Extract the destination channel (the channel that answered the call
                        String destinationChannel = dialEndEvent.getDestination();
                        String dialStatus = dialEndEvent.getDialStatus();
                        logger.info("DialEndEvent received. DialStatus: {} and channel {} ", dialStatus, destinationChannel);

                        if ("ANSWER".equalsIgnoreCase(dialStatus) && destinationChannel != null) {
                            logger.info("Call answered, transferring to agent: {}", agentChannel);

                            RedirectAction redirectAction = new RedirectAction();
                            redirectAction.setChannel(destinationChannel);
                            redirectAction.setExtraChannel(fromChannel); // Existing agent's active channel
                            redirectAction.setContext("default"); // Ensure correct context
                            redirectAction.setExten(targetExtension); // Target Extension (not SIP channel)
                            redirectAction.setPriority(1);
                            redirectAction.setActionId(actionid);

                            try {
                                ManagerResponse transferResponse = managerConnection.sendAction(redirectAction, 30000);
                                if (transferResponse.getResponse().equals("Success")) {
                                    logger.info("Call transfer initiated successfully.");
                                } else {
                                    logger.warn("Call transfer failed: {}", transferResponse.getMessage());
                                }
                            } catch (Exception e) {
                                logger.error("Exception occurred while transferring the call: ", e);
                            }
                        } else {
                            logger.warn("Call was not answered. Status: {}", dialStatus);
                        }
                    }
                });
                return "Call initiated successfully, awaiting transfer";
            } else {
                logger.warn("Failed to originate the call. Response: {}", response.getResponse());
                return "Call initiation failed";
            }
        } else {
            logger.warn("Manager connection is not connected.");
            return "Manager connection not connected";
        }
    }

    public ManagerResponse callAgent(String agent, String ext, String conferenceRoom, String actionId,String tenantId) {
        ManagerResponse response = null;
        try {
            OriginateAction agiAction = new OriginateAction();
            agiAction.setChannel("PJSIP/" + ext);
            agiAction.setApplication("AGI");
            agiAction.setData("AGI:async");
            agiAction.setVariable("conferenceId", conferenceRoom);
            agiAction.setVariable("actionIdforCallFunction", actionId);
            agiAction.setVariable("campaignType", "Bargain");
            agiAction.setVariable("callMode", "Bargain");
            agiAction.setActionId(actionId);
            agiAction.setCallerId(agent);
            agiAction.setAccount("BarginOn_" + agent);
            agiAction.setVariable("tenantId", tenantId);
            agiAction.setVariable("AMI", "AMI");
            agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "BarginOn_" + agent);
            response = managerConnection.sendAction(agiAction, 30000);
            logger.info("Async AGI command executed." + response.toString());

            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                logger.warn("Async AGI command failed. Consider enabling Async AGI in the dial plan.");
                return response;
            } else {
                logger.info("Async AGI command executed successfully." + response.toString());
                return response;
            }
        } catch (Exception e) {
            logger.error("Error executing Async AGI command: {}", e.getMessage());
            return response;
        }
    }


    public ResponseEntity<GenericResponse> connectSupervisor(CallFunction callFunction) throws IOException, TimeoutException {
        GenericResponse genericResponse = new GenericResponse();
        CallFunctionResponse callFunctionResponse = new CallFunctionResponse();
//        genericResponse.setValue(callFunctionResponse);

        String tenantId = TenantContext.getTenantId();
        String supervisorExt = callFunction.getSupervisorExt();
        String agentExt = callFunction.getAgentExt();
        String calltype = callFunction.getCallType();
        ManagerResponse supervisorResponse = null;
        if (agentExt == null || agentExt.isEmpty() || supervisorExt == null || supervisorExt.isEmpty()) {
            genericResponse.setStatus(400); // Bad Request
            genericResponse.setMessage("Agent or Supervisor extension or calltype is null or empty.");
            genericResponse.setTimestamp(LocalDateTime.now().toString());
            genericResponse.setError("Missing required parameters");
            genericResponse.setPath("/callFunction");
            return ResponseEntity.status(HttpStatus.OK).body(genericResponse);
        }
        String actionId = UUID.randomUUID().toString();
        String dialString = "PJSIP/" + supervisorExt;

        logger.info("Connecting Supervisor: {} to listen to Agent: {} | ActionID: {} | CallType : {} ", supervisorExt, agentExt, actionId,calltype);

        OriginateAction originateSupervisor = new OriginateAction();
        if (!calltype.toLowerCase().equalsIgnoreCase("qb")) {
            originateSupervisor.setChannel(dialString);// sup
            originateSupervisor.setApplication("ChanSpy");
            String callerId = agentExt;
            switch (calltype.toLowerCase()) {
                case "q":
                    callerId = "ObserverOn_" + agentExt;
                    break;
                case "qb":
                    callerId = "BarginOn_" + agentExt;
                    break;
                case "qw":
                    callerId = "WhisperOn_" + agentExt;
                    break;
                default:
                    callerId = agentExt;
                    break;
            }
            originateSupervisor.setData("PJSIP/" + agentExt + "," + calltype.toLowerCase()); // whisper / w / B // agent
            originateSupervisor.setActionId(actionId);
            originateSupervisor.setAsync(true);
            originateSupervisor.setVariable("actionIdforCallFunction", actionId);
            originateSupervisor.setVariable("tenantId", tenantId);
            originateSupervisor.setAccount(callerId);
            originateSupervisor.setCallerId(agentExt);
            originateSupervisor.setVariable("PJSIP_HEADER(add,X-CallType)", callerId);

//            campaignController.setCrmHeader(originateSupervisor, null, conferenceTransferService.getActionID(agentExt));
            supervisorResponse = managerConnection.sendAction(originateSupervisor);
            logger.info("Supervisor Originate Response for {} : {}", calltype, supervisorResponse);


//        String customerNo;
//        originateSupervisor.setAccount();
//        originateSupervisor.setVariable("Crmdata",);
        } else {
            String conferenceRoom = conferenceTransferService.getRecentConferenceId(agentExt);
//            OriginateAction agiAction = new OriginateAction();
//            agiAction.setChannel(dialString);
//            agiAction.setApplication("AGI");
//            agiAction.setData("AGI:async");
//            agiAction.setAsync(true);
//            agiAction.setCallerId(agentExt);
//            agiAction.setAccount(agentExt);
//            agiAction.setVariable("conferenceId", conferenceRoom);
//            agiAction.setVariable("actionIdforCallFunction", actionId);
//            agiAction.setVariable("campaignType", "Bargain");
//            agiAction.setActionId(actionId);
//            logger.info("OriginateAction: Channel={}, App={}, Data={}",
//                    agiAction.getChannel(), agiAction.getApplication(), agiAction.getData());

            supervisorResponse = callAgent(agentExt, supervisorExt, conferenceRoom, actionId,tenantId);
            logger.info("Supervisor Originate Response for Bargain : {}", supervisorResponse);
            if (conferenceRoom == null) {
                logger.error("Failed to connect Supervisor: {}", conferenceRoom);
                callFunctionResponse.setSpyStatus("Failed");
                callFunctionResponse.setHangUpactionId(actionId);
                genericResponse.setStatus(400);
                genericResponse.setMessage("Supervisor connection failed: " + conferenceRoom);
                genericResponse.setError("Error: conferenceRoom is null " + conferenceRoom);
                genericResponse.setTimestamp(LocalDateTime.now().toString());
                genericResponse.setValue(callFunctionResponse);
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
            }
        }


        try {


            logger.info("Supervisor Originate Response: {}", supervisorResponse);

//            if (!"Success".equalsIgnoreCase(supervisorResponse.getResponse())) {
//                logger.error("Failed to connect Supervisor: {}", supervisorResponse.getMessage());
//                callFunctionResponse.setSpyStatus("Failed");
//                callFunctionResponse.setHangUpactionId(actionId);
//                genericResponse.setStatus(400);
//                genericResponse.setMessage("Supervisor connection failed: " + supervisorResponse.getMessage());
//                genericResponse.setError("Error: " + supervisorResponse.getMessage());
//                genericResponse.setTimestamp(LocalDateTime.now().toString());
//                genericResponse.setValue(callFunctionResponse);
//                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
//            }
            callFunctionResponse.setSpyStatus("Connected");
            callFunctionResponse.setHangUpactionId(actionId);
            genericResponse.setStatus(200);
            genericResponse.setMessage("Supervisor successfully connected and spying on Agent.");
            genericResponse.setTimestamp(LocalDateTime.now().toString());
            genericResponse.setError("Success: " + supervisorResponse.getMessage());
            genericResponse.setPath("/connectSupervisor");
            genericResponse.setValue(callFunctionResponse);
            return ResponseEntity.ok(genericResponse);
        } catch (Exception e) {
            logger.error("Error connecting Supervisor: {}", e.getMessage());
            callFunctionResponse.setSpyStatus("Failed");
            callFunctionResponse.setHangUpactionId(actionId);
            genericResponse.setStatus(400);
            genericResponse.setMessage("Supervisor connection failed");
            genericResponse.setError("Error");
            genericResponse.setTimestamp(LocalDateTime.now().toString());
            genericResponse.setValue(callFunctionResponse);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
    }


    public String createConferenceRoom(String conferenceRoom, String c) {
        try {
            logger.info("Creating conference room by originating a dummy channel into room: {}", conferenceRoom);

            OriginateAction originateAction = new OriginateAction();
            originateAction.setChannel(c); // or a valid SIP/channel
            originateAction.setApplication("ConfBridge");
            originateAction.setData(conferenceRoom);
            originateAction.setAsync(true);
            originateAction.setCallerId("ConferenceHost");

            ManagerResponse response = managerConnection.sendAction(originateAction, 5000);

            if ("Success".equalsIgnoreCase(response.getResponse())) {
                return "Conference room " + conferenceRoom + " created." + response.toString();
            } else {
                return "Failed to create conference room: " + response.toString();
            }

        } catch (Exception e) {
            e.printStackTrace();
            return "Error creating conference room " + conferenceRoom + ": " + e.getMessage();
        }
    }


//    public String addAgentToConference(String conferenceRoom, String agent) {
//        try {
//
//
//            System.out.println("Adding Agent " + agent + " to Conference Room " + conferenceRoom);
//
//            CommandAction commandAction = new CommandAction("confbridge join " + conferenceRoom + " SIP/" + agent);
//            ManagerResponse response = managerConnection.sendAction(commandAction, 5000);
//
//
//            return "Agent " + agent + " added to conference " + conferenceRoom + ": " + response.getResponse();
//        } catch (Exception e) {
//            e.printStackTrace();
//            return "Error adding agent " + agent + " to conference " + conferenceRoom;
//        }
//    }


    private boolean isChannelAlive(String targetChannel) {
        try {
            CoreShowChannelsAction showChannelsAction = new CoreShowChannelsAction();
            ResponseEvents events = managerConnection.sendEventGeneratingAction(showChannelsAction, 2000);

            if (events != null && events.getEvents() != null) {
                for (ManagerEvent event : events.getEvents()) {
                    if (event instanceof CoreShowChannelEvent) {
                        CoreShowChannelEvent channelEvent = (CoreShowChannelEvent) event;
                        String currentChannel = channelEvent.getChannel();

                        if (currentChannel != null && currentChannel.equalsIgnoreCase(targetChannel)) {
                            logger.info("Channel [{}] is alive", targetChannel);
                            return true;
                        }
                    }
                }
            }

            logger.warn("Channel [{}] not found among active channels", targetChannel);
            return false;

        } catch (Exception e) {
            logger.error("Error checking channel [{}] status: {}", targetChannel, e.getMessage(), e);
            return false;
        }
    }

//    public String getVariable(String channel, String varName) {

//        try {
//            GetVarAction getVar = new GetVarAction(channel, varName);
//            ManagerResponse response = managerConnection.sendAction(getVar, 1000); // Timeout 1 second
//
//            if ("Success".equalsIgnoreCase(response.getResponse())) {
//                String value = response.getAttribute("Value");
//                logger.info("Fetched variable [{}]: {}", varName, value);
//                return value;
//            } else {
//                logger.warn("Failed to fetch variable [{}] on channel [{}]", varName, channel);
//                return "";
//            }
//        } catch (Exception e) {
//            logger.error("Error fetching variable [{}] on channel [{}]: {}", varName, channel, e.getMessage());
//            return "";
//        }
//    }


    public String getVariable(String channel, String varName) {
        logger.info("Fetching variable {} from channel {}", varName, channel);
        if (!isChannelAlive(channel)) {
            return "";
        }
        try {
            GetVarAction getVar = new GetVarAction(channel, varName);
            logger.info("Fetching variable {} from channel {}", varName, channel);
            ManagerResponse response = managerConnection.sendAction(getVar, 1000);

            if ("Success".equalsIgnoreCase(response.getResponse())) {
                String value = response.getAttribute("Value");
                logger.info("Fetched variable [{}]: {}", varName, value);
                return value;
            } else {
                logger.warn("Variable [{}] not found", varName);
                return "";
            }

        } catch (TimeoutException e) {
            logger.error("Timeout while fetching variable [{}] on channel [{}]", varName, channel);
            return "";
        } catch (Exception e) {
            logger.error("Error fetching variable [{}]: {}", varName, e.getMessage());
            return "";
        }
    }

    private void sendToBackend(String channel, String actionId, String qString) {
        // Send via API or internal method
        logger.info("Sending call details to backend: channel={}, actionId={} , queueName={}", channel, actionId, qString);
    }

    public boolean updateCallStatus(String destinationChannel, String dialStatus, String actionId) {
        logger.info("Status update call status on channel {} , dialstatus {} , actionId {} ", destinationChannel, dialStatus, actionId);
        return campaignDao.updateCallStatus(destinationChannel, dialStatus, actionId);
    }

    public void onCallReceived(String channel, String queueName, MessageAgent messageAgent, CallQueue callQueue) throws IOException {
        logger.info("On Call Received : Channel {} and going to queue now ", channel);


//        if (channel.contains("PJSIP") || channel.contains("Local") || channel.contains("AudioSocket")) {
//            logger.info("Channel is SIP or PJSIP");
//            return;
//        }

        CompletableFuture.runAsync(() ->
        {
            try {
                String val = queueService.pushToQueue(callQueue);
                logger.info("Status from push to queue {} ", val);
            } catch (Exception e) {
                logger.info("On push to Queue Exception : {} ", e.getMessage());
            }
        });


//        playPromptOrMusic(channel);
        if (queueName != null && queueName.equalsIgnoreCase("INBOUND")) {
//            InboundRouteConfig inboundRouteConfig = campaignService.getInboundRouteConfig("17");
//            if (inboundRouteConfig != null) {
//                logger.info("Inbound New call received: Channel [{}], Queue [{}]", channel, inboundRouteConfig.toString());
//            }
            addChannelToTracking(channel);

            CompletableFuture.runAsync(() -> {
                try {
                    logger.info("InBound Channel on call received: Channel [{}], Queue [{}]", channel, callQueue.toString());
                    processMessageAgent(channel, messageAgent);
                } catch (Exception ex) {
                    logger.error("Error in async processing for channel [{}]: {}", channel, ex.getMessage());
                }
            });

            logger.info("Inbound Channel [{}] added to tracking for bridge monitoring.", channel);
            boolean isConnected = connectAgentorNot(channel);

            if (isConnected || !isChannelActive(channel)) {
                logger.info("Inbound Channel [{}] is already connected or hangup. Skipping IVR and MOH. ✅ ", channel);
                return; // ✅ Early exit
            }
            logger.info("Inbound Channel Started Music on Hold for channel [{}] with class [{}].", channel, "Default");
            scheduleIvrPrompt(channel, 15, 0, messageAgent);
            scheduleTimeout(channel, "200");
            logger.info("For Inbound Channel , Scheduled timeout handler for channel [{}] after [{}] seconds.", channel, "120");
        } else {
            QueueConfig config = campaignService.getQueueName(queueName);

            logger.info("New call received: Channel [{}], Queue [{}]", channel, config.getQueueName());

            addChannelToTracking(channel);
            logger.info("Channel [{}] added to tracking for bridge monitoring.", channel);


            boolean isConnected = connectAgentorNot(channel);

            if (isConnected || !isChannelActive(channel)) {
                logger.info("Channel [{}] is already connected or hangup. Skipping IVR and MOH. ✅ ", channel);
                return; // ✅ Early exit
            }

//        playPromptOrMusic(channel);

            logger.info("Started Music on Hold for channel [{}] with class [{}].", channel, config.getMusiconhold());
            scheduleIvrPrompt(channel, 30, 0, messageAgent);

            scheduleTimeout(channel, config.getTimeout());

            logger.info("Scheduled timeout handler for channel [{}] after [{}] seconds.", channel, config.getTimeout());
        }
    }

    private String checkCallInQueueorToAgent(CallQueue callQueue) {
        String isPresent = queueService.checkCallInQueueorToAgent(callQueue);
        if (isPresent != null) {
            if (isPresent.equalsIgnoreCase("true")) {
                return "true";
            } else {
                logger.info("Again push the details to queue ...");
                queueService.pushToQueue(callQueue);
                return "Again push the details to queue ..";
            }
        }
        return isPresent;
    }

    public boolean checkCallInQueueorToAgentFlag(CallQueue callQueue) {
        String isPresent = queueService.checkCallInQueueorToAgent(callQueue);
        if (isPresent != null) {
            if (isPresent.equalsIgnoreCase("true")) {
                return true;
            } else {
                return false;
            }
        }
        return false;
    }

    private boolean connectAgentorNot(String channel) {
        if (channel != null) {
            return conferenceTransferService.connectAgentorNot(channel);
        }
        return false;
    }

    private void waitForDtmfInput(String channel, int timeoutSec, Consumer<String> onDtmf) {
//        dtmfEventRegistry.listen(channel, timeoutSec, dtmf -> {
//            if (dtmf != null) {
//                logger.info("DTMF received [{}] on channel [{}]", dtmf, channel);
//            } else {
//                logger.info("No DTMF received on channel [{}] after timeout.", channel);
//            }
//            onDtmf.accept(dtmf);
//        });
    }


//    public void onCallReceived(String channel, String queueName) throws IOException {
//        QueueConfig config = campaignService.getQueueName(queueName);
//        logger.info("New call received: Channel [{}] , Queue [{}]", channel, config.getQueueName());
//
//        addChannelToTracking(channel);
//        logger.info("Channel [{}] added to tracking for bridge monitoring.", channel);
//
//        playPromptOrMusic(channel);
//        logger.info("Started Music on Hold for channel [{}] with class [{}].", channel, config.getMusiconhold());
//
//        scheduleIvrPrompt(channel, 30);
//        logger.info("Scheduled IVR prompt for channel [{}] after 30 seconds.", channel);
//
//        scheduleAgentCheck(channel);
//        logger.info("Scheduled periodic agent check for channel [{}].", channel);
//
//        scheduleTimeout(channel, config);
//        logger.info("Scheduled timeout handler for channel [{}] after [{}] seconds.", channel, config.getTimeout());
//    }

    ScheduledThreadPoolExecutor exec = (ScheduledThreadPoolExecutor) scheduler;

    public void addChannelToTracking(String channel) {
        activeChannels.add(channel);
    }

    private void processMessageAgent(String channel, MessageAgent messageAgent) {
        if (messageAgent == null) {
            logger.warn("Null messageAgent for channel [{}]", channel);
            return;
        }

        if ("INBOUND".equalsIgnoreCase(messageAgent.getType())) {
            messageAgent.setCampaignId(null);
            messageAgent.setType("InBound");
        }

        if (messageAgent.getSkillset() != null && messageAgent.getCampaignId() != null && messageAgent.getStrategy() != null) {
            String result = queueService.pushToQueueAgent(messageAgent);
            logger.info("Queue result for [{}]: {}", channel, result);
        } else {
            logger.warn("Invalid messageAgent properties for [{}]: {}", channel, messageAgent);
        }
    }


    public void scheduleIvrPrompt(String channel, int delaySeconds, int attempt, MessageAgent messageAgent) {
        if (attempt >= 5) {
            if (connectAgentorNot(channel) || !isChannelActive(channel))
                return;
            logger.info(" Max IVR attempts reached. Playing final prompt and hanging up.");
//            playPromptOrMusic(channel, "final_message"); //All our agents are currently unavailable. Please try again later or leave a message. Thank you.
            hangup(channel);
            return;
        }
        scheduler.schedule(() -> {
            try {
                logger.info("IVR prompt attempt {} for channel [{}]", attempt + 1, channel);

                if (connectAgentorNot(channel) || !isChannelActive(channel)) {
                    logger.info("Skipping IVR prompt: Channel [{}] is either connected or inactive", channel);
                    return;
                }

                customerHangUporNot(channel); // make sure it's thread-safe

                CompletableFuture.runAsync(() -> {
                    try {
                        processMessageAgent(channel, messageAgent);
                    } catch (Exception ex) {
                        logger.error("Error in async processing for channel [{}]: {}", channel, ex.getMessage());
                    }
                });

                // Retry logic
                if (attempt + 1 < 5) {
                    scheduleIvrPrompt(channel, 30, attempt + 1, messageAgent);
                } else {
                    logger.warn("Max IVR attempts reached for [{}]. Hanging up.", channel);
                    hangup(channel);
                }
            } catch (Exception e) {
                logger.error("Unexpected error in IVR scheduling for [{}]: {}", channel, e.getMessage(), e);
            }
        }, delaySeconds, TimeUnit.SECONDS);
    }


    //     scheduler.schedule(() -> {
//        logger.info("Playing IVR prompt for attempt {} on channel [{}]", attempt + 1, channel);
//        if (connectAgentorNot(channel) || !isChannelActive(channel))
//            return;
////            boolean wantsCallback = playPromptAndCaptureDTMF(channel, "asterisk_queue_msg");
////            logger.info("Is CallBack for this channel : " + wantsCallback);
//
//        logger.info("Checking the InBound channel is agent or not and customer is alive or not : " + channel);
//        customerHangUporNot(channel);
//
//
//        CompletableFuture.runAsync(() -> {
//            try {
//                if (messageAgent.getType().equalsIgnoreCase("INBOUND")) {
//
//                    messageAgent.setStrategy("InBound");
//                    messageAgent.setType("InBound");
//                    messageAgent.setSkillset("InBound");
//                    messageAgent.setCampaignId(null);
//                    String val = queueService.pushToQueueAgent(messageAgent);
//                    logger.info("On Call Received Method -> Status from push to queue for one InBound call handled on the queue: {}", val);
//                } else if (messageAgent != null &&
//                        messageAgent.getSkillset() != null && !messageAgent.getSkillset().isEmpty() &&
//                        messageAgent.getCampaignId() != null && !messageAgent.getCampaignId().isEmpty() &&
//                        messageAgent.getStrategy() != null && !messageAgent.getStrategy().isEmpty() &&
//                        messageAgent.getType() != null && !messageAgent.getType().isEmpty()) {
//                    String val = queueService.pushToQueueAgent(messageAgent);
//                    logger.info("On Call Received Method -> Status from push to queue for one call handled on the queue: {}", val);
//                } else {
//
//                    logger.info("Status: Missing or empty required fields in messageAgent");
//                }
//
//            } catch (Exception e) {
//                logger.info("Error on push to queue for one call handled on the queue {} ", e.getMessage());
//            }
//        });
//        if (false) {
////                registerCallback(channel);
//            CompletableFuture.runAsync(() -> {
//                try {
//                    registerCallback(channel);
//                } catch (Exception e) {
//                    logger.error("Error registering callback for channel [{}]: {}", channel, e.getMessage());
//                }
//            });
//            hangup(channel);
//        } else {
//            scheduleIvrPrompt(channel, 30, attempt, messageAgent);
//        }
//    }, delaySeconds, TimeUnit.SECONDS);
    private void customerHangUporNot(String channel) {
        logger.info("Is Customer hangup or not and agent is in call or not {} ", channel);
        if (channel.contains("PJSIP") && isChannelActive(channel)) {
            logger.info("Agent Channel and still in the call");
            String customer = conferenceTransferService.getCustomerChannel(channel);
            if (customer != null && isChannelActive(customer)) {
                logger.info("Customer is still in the call {} ", customer);
            } else {
                logger.info("Customer is not in the call {} ", customer);
                hangup(channel);
                logger.info("So, Hangup the Agent {} ", channel);
            }
        } else {
            logger.info("Customer is not in the call {} ", channel);
        }
    }

    private void registerCallback(String channel) {

    }

    public boolean isChannelActive(String channel) {
        return activeChannels.contains(channel);
    }


    public void removeChannelFromTracking(String channel) {
        activeChannels.remove(channel);
        logger.info("Channel [{}] removed from tracking (connected or hangup).", channel);
    }


    public void scheduleTimeout(String channel, String config) {
        int timeoutSeconds;
        try {
            timeoutSeconds = Integer.parseInt(config);
            logger.info("Scheduled timeout handler for channel [{}] after [{}] seconds.", channel, timeoutSeconds);
        } catch (NumberFormatException e) {
            logger.error("Invalid timeout value [{}] for channel [{}]. Must be an integer.", config, channel);
            return;
        }

        scheduler.schedule(() -> {
            try {
                if (connectAgentorNot(channel)) {
                    logger.info("Channel [{}] already connected, skipping timeout.", channel);
                    return;
                }

                if (!isChannelActive(channel)) {
                    logger.info("Channel [{}] is no longer active, skipping timeout.", channel);
                    return;
                }

                logger.info("Timeout reached for channel: [{}]. Hanging up...", channel);
                hangup(channel);
                logger.info("Hangup complete for channel: [{}]. Timeout thread ends.", channel);

            } catch (Exception e) {
                logger.error("Error while handling timeout for channel [{}]: {}", channel, e.getMessage(), e);
            }
        }, timeoutSeconds, TimeUnit.SECONDS);
    }


    public String hangup(String channel) {
        try {
            logger.info("Attempting to hang up channel: {}", channel);
            if (channel.contains("SIP/cognicx-local")){
                return "Local Channel";
            }
            if (channel.contains("SIP") && !channel.contains("PJSIP")){
                boolean isSurvey = conferenceTransferService.isSurveyCustomerOrNot(channel);
                logger.info("Check it on survey or not {} ",isSurvey);
                if (isSurvey){
                    return "On Survey";
                }
            }

            HangupAction hangupAction = new HangupAction();
            hangupAction.setChannel(channel); //

            ManagerResponse response = managerConnection.sendAction(hangupAction, 5000);

            if ("Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("Channel [{}] hangup successful. Message: {}", channel, response.getMessage());
                removeChannelFromTracking(channel);
            } else {
                logger.warn("Failed to hang up channel [{}]. Response: {}, Message: {}",
                        channel, response.getResponse(), response.getMessage());
            }
            return response.getResponse();
        } catch (Exception e) {
            logger.error("Error while hanging up channel [{}]: {}", channel, e.getMessage(), e);
            return "error";
        }
    }

    public String hangupbyActionId(String actionId) {
        String channel = "";
        try {
            channel = varMap.get(actionId);
            logger.info("Attempting to hang up channel: {}, actionId {} ", channel, actionId);
            if (channel==null){
                return "No Channel Found";
            }
            HangupAction hangupAction = new HangupAction();
            hangupAction.setChannel(channel);
            ManagerResponse response = managerConnection.sendAction(hangupAction, 5000);

            if ("Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("Channel [{}] hangup successful. Message: {}", channel, response.getMessage());
                removeChannelFromTracking(channel);
            } else {
                logger.warn("Failed to hang up channel [{}]. Response: {}, Message: {}",
                        channel, response.getResponse(), response.getMessage());
            }
            return response.getResponse();
        } catch (Exception e) {
            logger.error("Error while hanging up channel [{}]: {}", channel, e.getMessage(), e);
            return "error";
        } finally {
            removeChannelFromTracking(varMap.get(actionId));
            varMap.remove(actionId);
        }
    }

    public boolean playPromptAndCaptureDTMF(String callerChannel, String prompt) {
        AtomicBoolean callbackRequested = new AtomicBoolean(false);

        // Step 0: Register a DTMF listener BEFORE sending background
        ManagerEventListener dtmfListener = event -> {
            if (event instanceof DtmfEndEvent) {
                DtmfEndEvent dtmf = (DtmfEndEvent) event;
                String digit = dtmf.getDigit();
                String channel = dtmf.getChannel();

                if (channel != null && channel.contains(callerChannel)) {
                    logger.info("DTMF [{}] detected on channel [{}]", digit, channel);
                    if ("1".equals(digit)) {
                        callbackRequested.set(true);
                    }
                }
            }
        };

        try {
            managerConnection.addEventListener(dtmfListener); // 👈 Register before playing

            // Step 1: Play prompt using Background so it listens for input
            AgiAction backgroundAction = new AgiAction();
            backgroundAction.setChannel(callerChannel);
            backgroundAction.setCommand("EXEC Background " + prompt); // 👈 Background allows DTMF during playback
            backgroundAction.setCommandId("PlayPromptWithDTMF");
            backgroundAction.setActionId(UUID.randomUUID().toString());

            ManagerResponse response = managerConnection.sendAction(backgroundAction, 10000);

            if ("Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("Prompt [{}] started on channel [{}]", prompt, callerChannel);

                // Step 2: Give time for user input
                int waitMs = 6000; // 6 seconds
                int waited = 0;
                while (waited < waitMs && !callbackRequested.get()) {
                    Thread.sleep(500); // Check every 200 ms
                    waited += 200;
                }
                managerConnection.removeEventListener(dtmfListener);

                return callbackRequested.get();
            } else {
                logger.error("Failed to play prompt with Background: {}", response.getMessage());
            }

        } catch (Exception e) {
            logger.error("Error in playPromptAndCaptureDTMF: {}", e.getMessage(), e);
        } finally {
            managerConnection.removeEventListener(dtmfListener);
        }

        return false;
    }


    public boolean playPromptOrMusic(String callerChannel, String prompt) {
        try {
            // Step 1: Playback Prompt
            AgiAction playbackAction = new AgiAction();
            playbackAction.setChannel(callerChannel);
            playbackAction.setCommand("EXEC Playback " + prompt); // e.g., "custom/callback_prompt"
            playbackAction.setCommandId("PlayPrompt");
            playbackAction.setActionId(UUID.randomUUID().toString());

            ManagerResponse playbackResponse = managerConnection.sendAction(playbackAction, 10000);

            if (!"Success".equalsIgnoreCase(playbackResponse.getResponse())) {
                logger.error("Failed to play prompt [{}] on channel [{}]", prompt, callerChannel);
                return false;
            }

            logger.info("Prompt [{}] played successfully on channel [{}]", prompt, callerChannel);

            // Step 2: Wait for digit (max 5 seconds = 5000 ms)
            AgiAction waitDigitAction = new AgiAction();
            waitDigitAction.setChannel(callerChannel);
            waitDigitAction.setCommand("WAIT FOR DIGIT 5000"); // wait 5 seconds for user input
            waitDigitAction.setCommandId("WaitForDTMF");
            waitDigitAction.setActionId(UUID.randomUUID().toString());

            ManagerResponse digitResponse = managerConnection.sendAction(waitDigitAction, 6000);

            if ("Success".equalsIgnoreCase(digitResponse.getResponse())) {
                String resultCode = digitResponse.getMessage(); // Usually returns ASCII value of digit
                logger.info("DTMF received from channel [{}]: {}", callerChannel, resultCode);

                // ASCII '49' == key '1'
                return "49".equals(resultCode);
            } else {
                logger.warn("No DTMF input received on channel [{}].", callerChannel);
            }

        } catch (Exception e) {
            logger.error("Error in playPromptOrMusic for channel [{}]: {}", callerChannel, e.getMessage(), e);
        }

        return false;
    }

    Map<String, String> varMap = new ConcurrentHashMap<>();

    public void setSupervisorCalldetailsforhangup(String value, String channel) {
        varMap.put(value, channel);
    }


    public String startRecordingdd(String liveChannel, String filename) {
        try {
            MixMonitorAction mixMonitorAction = new MixMonitorAction();
            mixMonitorAction.setChannel(liveChannel);  // e.g., "PJSIP/1001-0000001a"
            mixMonitorAction.setFile("");
            mixMonitorAction.setOptions("");
            ManagerResponse response = managerConnection.sendAction(mixMonitorAction, 5000);
            return response.getResponse();
        } catch (Exception e) {
            e.printStackTrace();
            return "Error starting MixMonitor";
        }
    }


    public String startRecordingforInBound(direct_inbound_call dialBeginEvent, ConcurrentMap<String, Map<String, String>> channelVarMap) {
        try {

            String channel = dialBeginEvent.getInboundcallerchannelid();


            if (channel.contains("Local")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("DAHDI")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("Queue")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("mohinject")) {
                return "No Channel recording not started." + channel;
            }

            logger.info("Recording started for Inbound channel: {}", channel);
            String customer = dialBeginEvent.getCustomer();


            // Example: input string = "2025-07-03T02:00:45" or "2025-07-03 02:00:45"
            String enterInSystemStr = dialBeginEvent.getEnterInSystem();  // this returns a String
            DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");  // or "yyyy-MM-dd'T'HH:mm:ss" if 'T' is used
            LocalDateTime dateTime = LocalDateTime.parse(enterInSystemStr, inputFormatter);

            String callStartedTime = dateTime.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));

            String actionId = "unknown";

            if (channelVarMap != null && channelVarMap.containsKey(channel)) {
                Map<String, String> varMap = channelVarMap.get(channel);
                if (varMap.containsKey("actionId")) {
                    actionId = varMap.get("actionId");
                }
            }
            if (actionId == null || actionId.isEmpty() || actionId.equals("unknown")) {
                logger.warn("ActionId is null or empty for channel: {}", channel);
                return "ActionId is null or empty";
            }
            String safeChannel = channel.replaceAll("[^a-zA-Z0-9]", "_");
            String filename = String.format("REC_%s_%s_%s_%s.wav",
                    callStartedTime, customer, safeChannel, actionId);
            String options = "b";
            MixMonitorAction recordAction = new MixMonitorAction();
            recordAction.setChannel(channel);
            recordAction.setFile("/var/www/html/callrecording/" + filename);
            recordAction.setOptions(options);
            ManagerResponse response = managerConnection.sendAction(recordAction, 30000);
            updateRecordingonDB(channel, filename, actionId);
            logger.info("Recording started : {} at {} ", response.toString(), LocalDateTime.now());
            return "Recording started: " + response.toString() + " | File: " + filename;
        } catch (Exception e) {
            return "Error starting MixMonitor: " + e.getMessage();
        }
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

    public String startRecordingforCustomer(String channel, Map<String, String> varMap) {
        try {
            if (channel.contains("Local")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("DAHDI")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("Queue")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("mohinject")) {
                return "No Channel recording not started." + channel;
            }

            logger.info("Recording started for Inbound channel: {}", channel);


            String actionId = "unknown";

            String customer = null;

            String enterInSystemStr = null;

            String tenantId = "";
//            if (channelVarMap != null && channelVarMap.containsKey(channel)) {
            if (varMap != null) {
                if (varMap.containsKey("actionId")) {
                    actionId = varMap.get("actionId");
                    customer = varMap.get("customerNo");
                    enterInSystemStr = varMap.get("enterInSystem");
                    tenantId = varMap.get("tenantId");
                }
            }

            //enterInSystemStr
//            DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss"); // Matches 20250717143142
//            LocalDateTime dateTime = LocalDateTime.parse(enterInSystemStr, inputFormatter);

// Now format to your required output

            logger.info("Before Format Call Start Time: " + enterInSystemStr);

            String callStartedTime = convertToTargetFormat(enterInSystemStr);

            // check the enterinsystemstr is yyyyMMddHHmmss if not change it

            logger.info("Formatted Call Start Time: " + callStartedTime);


//            }
            if (actionId == null || actionId.isEmpty() || actionId.equals("unknown")) {
                logger.warn("ActionId is null or empty for channel: {}", channel);
                return "ActionId is null or empty";
            }

            String safeChannel = channel.replaceAll("[^a-zA-Z0-9]", "_");
            String filename = String.format("REC_%s_%s_%s_%s.wav",
                    callStartedTime, customer, safeChannel, actionId);
            String options = "b";
            MixMonitorAction recordAction = new MixMonitorAction();
            recordAction.setChannel(channel);
            recordAction.setFile("/var/www/html/callrecording/" + getTenantName(tenantId) + "/" + filename);
            recordAction.setOptions(options);
            ManagerResponse response = managerConnection.sendAction(recordAction, 30000);
            updateRecordingonDB(channel, filename, actionId);
            logger.info("Recording started and file {} and {} at {} ", filename, response.toString(), LocalDateTime.now());
            return "Recording started: " + response.toString() + " | File: " + filename;
        } catch (Exception e) {
            return "Error starting MixMonitor: " + e.getMessage();
        }
    }

    public String convertToTargetFormat(String enterinsystemstr) {
        String targetPattern = "yyyyMMddHHmmss";

        // If already in yyyyMMddHHmmss
        if (enterinsystemstr != null && enterinsystemstr.matches("\\d{14}")) {
            return enterinsystemstr;
        }

        // Common date formats to try
        String[] possiblePatterns = {
                "yyyy-MM-dd HH:mm:ss",
                "yyyy/MM/dd HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm:ss",  // ISO format
                "MM/dd/yyyy HH:mm:ss",
                "dd-MM-yyyy HH:mm:ss",
                "dd/MM/yyyy HH:mm:ss",
                "yyyyMMdd",              // Only date part
                "yyyy-MM-dd",            // Only date part
                "MM/dd/yyyy",
                "dd-MM-yyyy",
                "dd/MM/yyyy"
        };

        // Try parsing with each format
        for (String pattern : possiblePatterns) {
            try {
                SimpleDateFormat parser = new SimpleDateFormat(pattern);
                parser.setLenient(false); // strict parsing
                Date date = parser.parse(enterinsystemstr);

                // Format to yyyyMMddHHmmss
                SimpleDateFormat formatter = new SimpleDateFormat(targetPattern);
                return formatter.format(date);

            } catch (ParseException e) {
                // Ignore and try next format
            }
        }

        // If none of the formats work
        throw new IllegalArgumentException("Invalid date format: " + enterinsystemstr);
    }


    public String startRecording(DialBeginEvent dialBeginEvent, ConcurrentMap<String, Map<String, String>> channelVarMap) {
        try {

            String channel = dialBeginEvent.getDestination();


            if (channel.contains("Local")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("DAHDI")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("Queue")) {
                return "No Channel recording not started." + channel;
            }
            if (channel.contains("mohinject")) {
                return "No Channel recording not started." + channel;
            }

            logger.info("Recording started for channel: {}", channel);
            String customer = dialBeginEvent.getDialString();
            Date dateReceived = dialBeginEvent.getDateReceived();
            LocalDateTime ldt = dateReceived.toInstant()
                    .atZone(ZoneId.systemDefault())
                    .toLocalDateTime();
            String callStartedTime = ldt.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
            String actionId = "unknown";

            if (channelVarMap != null && channelVarMap.containsKey(channel)) {
                Map<String, String> varMap = channelVarMap.get(channel);
                if (varMap.containsKey("actionId")) {
                    actionId = varMap.get("actionId");
                }
            }
            if (actionId == null || actionId.isEmpty() || actionId.equals("unknown")) {
                logger.warn("ActionId is null or empty for channel: {}", channel);
                return "ActionId is null or empty";
            }
            String safeChannel = channel.replaceAll("[^a-zA-Z0-9]", "_");
            String filename = String.format("REC_%s_%s_%s_%s.wav",
                    callStartedTime, customer, safeChannel, actionId);
            String options = "b";
            MixMonitorAction recordAction = new MixMonitorAction();
            recordAction.setChannel(channel);
            recordAction.setFile("/var/www/html/callrecording/" + filename);
            recordAction.setOptions(options);
            ManagerResponse response = managerConnection.sendAction(recordAction, 30000);
            updateRecordingonDB(channel, filename, actionId);
            logger.info("Recording started : {} at {} ", response.toString(), LocalDateTime.now());
            return "Recording started: " + response.toString() + " | File: " + filename;
        } catch (Exception e) {
            return "Error starting MixMonitor: " + e.getMessage();
        }
    }

    private void updateRecordingonDB(String channel, String filename, String actionId) {
        logger.info("🔄 Updating recording for channel: {}, filename: {}, actionId: {}", channel, filename, actionId);

        if (channel == null || channel.isEmpty() || filename == null || filename.isEmpty() || actionId == null || actionId.isEmpty()) {
            logger.warn("❌ Invalid input - one or more parameters are null or empty.");
            return;
        }

        try {


            // Assuming a repository method like this exists:
            int rowsUpdated = campaignDao.updateRecording(channel, filename, actionId);

            if (rowsUpdated > 0) {
                logger.info("✅ Successfully updated recording entry for actionId: {}", actionId);
            } else {
                logger.warn("⚠️ No rows updated for actionId: {}. Possible mismatch or missing record.", actionId);
            }

        } catch (Exception e) {
            logger.error("❗ Error updating recording in DB for actionId: " + actionId, e);
        }
    }

    // Helper method to extract extension (PBX) from channel string like "PJSIP/7401-00000abc"
    private String extractExtension(String channel) {
        if (channel == null || !channel.contains("/")) return channel;
        String[] parts = channel.split("/");
        if (parts.length < 2) return channel;
        return parts[1].split("-")[0]; // returns "7401" from "PJSIP/7401-00000abc"
    }


    public String stopRecording(String channel) {
        try {
            StopMixMonitorAction stopAction = new StopMixMonitorAction();
            stopAction.setChannel(channel);

            ManagerResponse response = managerConnection.sendAction(stopAction, 5000);
            logger.info("Recording stopped: {} at {} ", response.toString(), LocalDateTime.now());
            return "Recording stopped: " + response.getResponse();

        } catch (Exception e) {
            return "Error stopping recording: " + e.getMessage();
        }
    }


    public String originateToConfBridge(String channel, String conferenceId) {
        try {
            OriginateAction action = new OriginateAction();
            action.setChannel(channel);                      // e.g., "SIP/1001"
            action.setApplication("ConfBridge");
            action.setData(conferenceId);                    // Conference Room ID
            action.setAsync(true);
            action.setCallerId("ConfBridgeJoin");

            logger.info("On originateToConfBridge");
            ManagerResponse response = managerConnection.sendAction(action);
            return "Originate to ConfBridge response: " + response.toString();

        } catch (Exception e) {
            e.printStackTrace();
            return "Error originating to ConfBridge: " + e.getMessage();
        }
    }

    public String bridgeIntoConf(String agentChannel, String conferenceId) throws IOException, TimeoutException {
        AgiAction action = new AgiAction();
        action.setChannel(agentChannel);
        action.setCommand("EXEC ConfBridge " + conferenceId);
        logger.info("On bridgeIntoConf");
        ManagerResponse response = managerConnection.sendAction(action, 30000);
        return "Originate to ConfBridge response: " + response.toString();
    }

    @Async
    public ManagerResponse executeAction(ManagerAction action) throws IOException, TimeoutException {
        return managerConnection.sendAction(action);
    }


    public ManagerResponse executeActionTimeout(ManagerAction action) throws IOException, TimeoutException {
        return managerConnection.sendAction(action, 30000);
    }


    public void stopMusicOnChannel(String channel) {
        try {
            CommandAction stopMusic = new CommandAction("moh stop " + channel);
            ManagerResponse response = managerConnection.sendAction(stopMusic, 3000);

            if ("Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("🛑 Music on hold stopped for channel {}", channel);
            } else {
                logger.warn("⚠️ Could not stop music for channel {}: {}", channel, response.getMessage());
            }
        } catch (Exception e) {
            logger.error("❌ Error stopping music for channel: {}", channel, e);
        }
    }


    public void playPromptOnChannel(String channel, String promptFile) {
        try {
            AgiAction agiAction = new AgiAction();
            agiAction.setChannel(channel); // e.g., "PJSIP/4070"
            agiAction.setCommand("EXEC Playback " + promptFile); // no extension
            agiAction.setCommandId("PlayPrompt_" + UUID.randomUUID());
            agiAction.setActionId(UUID.randomUUID().toString());

            ManagerResponse response = managerConnection.sendAction(agiAction, 5000);
            if ("Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("✅ Prompt '{}' played on {}", promptFile, channel);
            } else {
                logger.warn("⚠️ Failed to play prompt on {}: {}", channel, response.getMessage());
            }
        } catch (Exception e) {
            logger.error("❌ Error playing prompt on channel: {}", channel, e);
        }
    }


    //    @PreDestroy
    public void hangupAllChannels() {
        try {


            CommandAction commandAction = new CommandAction("core show channels concise");
            CommandResponse response = (CommandResponse) managerConnection.sendAction(commandAction);

            List<String> lines = response.getResult();
            for (String line : lines) {
                String[] parts = line.split("!");
                if (parts.length > 0) {
                    String channel = parts[0];
                    HangupAction hangup = new HangupAction(channel);
                    ManagerResponse hangupResponse = managerConnection.sendAction(hangup);
                    logger.info("Hanging up channel: " + channel + " -> " + hangupResponse.getMessage());
                }
            }

            managerConnection.logoff();
        } catch (Exception e) {
            logger.error("Error during hangupAllChannels: {}", e.getMessage(), e);
        }
    }


    public void handleExtensionStatus(ExtensionStatusEvent event) {

        String state = event.getStatustext();
        String device = event.getExten();
        Double time = event.getTimestamp();
        Date receivedDate = event.getDateReceived();
        // Extract agent extension from the device string (e.g., PJSIP/1234 -> 1234)
        logger.info("Device : " + event.toString());
        logger.info("Time : " + time + "Date Recieved : " + receivedDate);

        state = mapDeviceStateToAgentStatus(state);
        device = extractValueAfterSlash(device);

        if (device != null) {

            if (state == null) {
                state = "INUSE";
            }
            logger.info("Updating on the Redis");
            logger.info("Agent Current Status: " + state + " | Device Extension: " + device);
            boolean val = redisService.agentLiveStatus(device, state);
            if (state.equalsIgnoreCase("NOT_INUSE") || state.equalsIgnoreCase("Available")) {
                sendQueueAgentUpdateEvent(device);
                logger.info("Agent {} is available {} : ", device, state);
            } else {
                logger.info("Agent {} is not available {} : ", device, state);
            }

            logger.info("Redis Update Response: " + val);
        } else {
            logger.info("Agent Current Status is not or empty : " + state + " | Device Extension: " + device);
        }

        if (device != null && !device.equalsIgnoreCase("null")) {
            if (state != null && (state.equalsIgnoreCase("UNAVAILABLE") || state.equalsIgnoreCase("Offline"))) {
                logger.info("update Agent Status as Offline in redis for this device : {} and state {} ", device, state);
                String response = redisService.updateAgentStatusasOffline(device);
                logger.info("And Update Response for Redis {} ", response);
            }
        }
    }

    public String sendDisconnectMessageToChannelhangup(String channelName) {
        try {
            logger.info("Sending messages to SIP channel: {}", channelName);

            // First message
            SendTextAction firstMessage = new SendTextAction();
            firstMessage.setChannel(channelName);
            firstMessage.setMessage("Agent got hangup");
            firstMessage.setActionId(UUID.randomUUID().toString());


            // Second message
            SendTextAction secondMessage = new SendTextAction();
            secondMessage.setChannel(channelName);
            secondMessage.setMessage("Agent Wrap time start");
            secondMessage.setActionId(UUID.randomUUID().toString());

            ManagerResponse secondResponse = managerConnection.sendAction(secondMessage, 30000);
            logger.info("Second response: {}", secondResponse);
            ManagerResponse firstResponse = managerConnection.sendAction(firstMessage, 30000);
            logger.info("First response: {}", firstResponse);

            logger.info("Both messages sent to channel: {}", channelName);
            return "First: " + firstResponse.getMessage() + ", Second: " + secondResponse.getMessage();

        } catch (Exception e) {
            logger.error("Error sending messages to channel '{}': {}", channelName, e.getMessage(), e);
            return "Error: " + e.getMessage();
        }
    }

    public String SendMessageForAgentDisconnect(String channelName) {
        try {
            logger.info("Sending message to SIP for agent hangup : {}", channelName);

            SendTextAction sendTextAction = new SendTextAction();
            sendTextAction.setChannel(channelName); // example: "PJSIP/1001-00000012"
            sendTextAction.setMessage("Missed call customer hangup");
            sendTextAction.setActionId(UUID.randomUUID().toString());

            ManagerResponse response = managerConnection.sendAction(sendTextAction, 30000);

            logger.info("Response : " + response.toString());
            logger.info("Disconnect message sent to channel: " + channelName);
            return response.toString();
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Error sending disconnect message to channel: " + e.getMessage());
            return e.getMessage();
        }
    }



    public String sendDisconnectMessageToChannel(String channelName) {
        try {
            String actionId = UUID.randomUUID().toString();
            logger.info("Sending message to SIP for customer disconnect to agent: {} and ActionId {} ", channelName, actionId);

            SendTextAction sendTextAction = new SendTextAction();
            sendTextAction.setChannel(channelName); // example: "PJSIP/1001-00000012"
            sendTextAction.setMessage("Agent Wrap time start");
            sendTextAction.setActionId(actionId);


            ManagerResponse response = managerConnection.sendAction(sendTextAction, 30000);

            logger.info("Response : " + response.toString());
            logger.info("Disconnect message sent to channel: " + channelName);
            return response.toString();
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Error sending disconnect message to channel: " + e.getMessage());
            return e.getMessage();
        }
    }

    //    public void sendMessageToAllAgentChannels(String channel, List<String> agentChannels, String customerNo) {
//        String ext = null;
//
//        if (channel != null && channel.contains("PJSIP") && channel.contains("/") && customerNo == null) {
//            // Split on "/" first to get the second part
//            String[] parts = channel.split("/");
//            if (parts.length > 1 && parts[1].contains("-")) {
//                // Split on "-" to get the extension before suffix
//                ext = parts[1].split("-")[0];
//            }
//            logger.info("📞 HangUp agent extracted extension: {}", ext);
//            logger.info("✅ Agent Channels: {}", agentChannels);
//
//            // Use Stream to process agent channels
//            agentChannels.stream()
//                    .map(agentChannel -> {
//                        String response = sendAgentDisconnectMessageToChannel(agentChannel, ext);
//                        logger.info("🔄 Disconnected Agent [{}] with Ext [{}]: {}", agentChannel, ext, response);
//                        return response;
//                    })
//                    .forEach(resp -> {
//                        // Optional: process responses if needed
//                        logger.info(" Disconnect Response: " + resp);
//                    });
//
//        } else {
//            // Use Stream to process customer disconnects
//            agentChannels.stream()
//                    .map(agentChannel -> {
//                        String response = sendCustomerDisconnectMessageToChannel(agentChannel, customerNo);
//                        logger.info("🚨 Disconnected Customer [{}] on Agent [{}]: {}", customerNo, agentChannel, response);
//                        return response;
//                    })
//                    .forEach(resp -> {
//                        // Optional: process responses if needed
//                        logger.info(" Customer Disconnect Response: " + resp);
//                    });
//        }
//    }
    public void sendMessageToAllAgentChannels(String channel, List<String> agentChannels, String customerNo, String callID) {
        String ext;

        if (channel != null && channel.contains("PJSIP") && channel.contains("/") && customerNo == null) {
            logger.info("✅ Channel is a PJSIP channel and customerNo is null. and channel {} ", channel);

            // Extract extension from channel
            String[] parts = channel.split("/");
            if (parts.length > 1 && parts[1].contains("-")) {
                ext = parts[1].split("-")[0];
            } else {
                ext = null;
            }
            logger.info("📞 HangUp agent extracted extension: {}", ext);
            logger.info("✅ Agent Channels to Send disconnect message : {}", agentChannels);

            // Process agent disconnects using Stream
            if (ext != null && !ext.isEmpty() && callID != null) {
                agentChannels.stream()
                        .map(agentChannel -> {
                            String response = sendAgentDisconnectMessageToChannel(agentChannel, ext, callID);
                            logger.info("🔄 Agent [{}] disconnected with Ext [{}]. Response: {}", agentChannel, ext, response);
//                            hangup(agentChannel);
                            return response;
                        })
                        .forEach(response -> logger.info("📥 Disconnect Response: {}", response));
            } else {
                logger.warn("⚠️ Skipping agent disconnect: Extension (ext) is null or empty.");
            }

        } else {
            logger.info("✅ CustomerNo provided: {} and channel {} . Disconnected customer from agents.", customerNo, channel);

            // Process customer disconnects using Stream
            if (customerNo != null && !customerNo.isEmpty()) {
                agentChannels.stream()
                        .map(agentChannel -> {
//                            String response = sendCustomerDisconnectMessageToChannel(agentChannel, customerNo);
//                            logger.info("🚨 Customer [{}] disconnected on Agent [{}]. Response: {}", customerNo, agentChannel, response);
                            String response = hangup(agentChannel);
                            logger.info("🚨 Customer [{}] disconnected on Agent [{}]. Response: {}", customerNo, agentChannel, response);
                            logger.info("Hangup the agent, no customer {} ", agentChannel);
                            return response;
                        })
                        .forEach(response -> logger.info("📥 Customer Disconnect Response: {}", response));
            } else {
                logger.warn("⚠️ Skipping customer disconnect: CustomerNo is null or empty.");
            }

        }
    }


//    public void sendMessageToAllAgentChannels(String channel,List<String> agentChannels,String customerNo){
//        String ext = null;
//
//        if (channel != null &&  channel.contains("PJSIP") && channel.contains("/") && customerNo==null) {
//            // Split on "/" first to get the second part
//            String[] parts = channel.split("/");
//            if (parts.length > 1 && parts[1].contains("-")) {
//                // Split on "-" to get the extension before suffix
//                ext = parts[1].split("-")[0];
//            }
//            logger.info("HangUp agent Extracted extension: {}", ext);
//            logger.info("✅ Agent Channels: {}", agentChannels);
//            for (String agentChannel : agentChannels) {
//                sendAgentDisconnectMessageToChannel(agentChannel,ext);
//            }
//
//        }else{
//            for (String agentChannel : agentChannels) {
//                sendCustomerDisconnectMessageToChannel(agentChannel,customerNo);
//            }
//
//
//        }
//
//
//    }

    public String sendAgentDisconnectMessageToChannel(String channelName, String ext, String callID) {
        logger.info("📢 Sending disconnect message for Agent [{}] on Channel [{}] with CallID [{}]", ext, channelName, callID);

        try {
            // Create SendTextAction to send message to Asterisk
            SendTextAction sendTextAction = new SendTextAction();
            sendTextAction.setChannel(channelName);
            sendTextAction.setMessage("Participant " + ext + "_" + callID);
            sendTextAction.setActionId(callID);

            logger.debug("🚀 SendTextAction created: {}", sendTextAction);

            // Send action and wait for response (30s timeout)
            ManagerResponse response = managerConnection.sendAction(sendTextAction, 30000);

            logger.info("✅ Agent disconnect message sent successfully. Response: {}", response);

            return "Success: " + response.getMessage();
        } catch (Exception e) {
            logger.error("❌ Error sending disconnect message to channel [{}]: {}", channelName, e.getMessage(), e);
            return "Error: " + e.getMessage();
        }
    }


//    public String sendAgentDisconnectMessageToChannel(String channelName,String ext,String callID) {
//        try {
//            String actionId = callID;
//            logger.info("Sending message to SIP for Agent disconnected: {} and ActionId {} ", channelName,callID);
//
//            SendTextAction sendTextAction = new SendTextAction();
//            sendTextAction.setChannel(channelName); // example: "PJSIP/1001-00000012"
//            sendTextAction.setMessage("Agent Disconnected "+ext);
//            sendTextAction.setActionId(actionId);
//
//
//            ManagerResponse response1 = managerConnection.sendAction(sendTextAction, 30000);
//
//            SendTextAction sendTextAction2 = new SendTextAction();
//            sendTextAction2.setChannel(channelName); // example: "PJSIP/1001-00000012"
//            sendTextAction2.setMessage("Agent Disconnected "+ext+"_"+callID);
//            sendTextAction2.setActionId(actionId);
//
//            ManagerResponse response2 = managerConnection.sendAction(sendTextAction, 30000);
//
//            logger.info("Response : " + response1.toString());
//            logger.info("Response : " + response2.toString());
//            logger.info("Agent Disconnect message sent to channel: " + channelName);
//            return response1.toString()+"_"+response2.toString();
//        } catch (Exception e) {
//            e.printStackTrace();
//            logger.error("Error sending disconnect message to channel: " + e.getMessage());
//            return e.getMessage();
//        }
//    }

    public String sendCustomerDisconnectMessageToChannel(String channelName, String mobileNo) {
        try {
            String actionId = UUID.randomUUID().toString();
            logger.info("Sending message to SIP for Customer disconnected: {} and ActionId {} ", channelName, actionId);

//            SendTextAction sendTextAction = new SendTextAction();
//            sendTextAction.setChannel(channelName); // example: "PJSIP/1001-00000012"
//            sendTextAction.setMessage("Participant " + mobileNo);
//            sendTextAction.setActionId(actionId);
//
//
//            ManagerResponse response = managerConnection.sendAction(sendTextAction, 30000);

//            logger.info("Response : " + response.toString());
            logger.info("Customer Disconnect message sent to channel: " + channelName);
            return "response.toString(";
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Error sending disconnect message to channel: " + e.getMessage());
            return e.getMessage();
        }
    }


    public void setCustomerData(OriginateAction agiAction, String actionId) throws JsonProcessingException {
        campaignController.setCrmHeader(agiAction, "", actionId);
    }

//    public String playMusicHoldOnQueue(String conferenceId) throws IOException, TimeoutException {
//        OriginateAction action = new OriginateAction();
//        String channel = "Local/999@mohinject";
//        String actionId = "moh-" + UUID.randomUUID();
//
//        action.setChannel(channel);
//        action.setContext("mohinject");    // Set the context
//        action.setExten("999");            // Extension in that context
//        action.setPriority(1);             // Start from step 1
//        action.setAsync(true);
//        action.setCallerId("MOH");
//        action.setActionId(actionId);
//        action.setData("acd_holdmusic_neww");
//        action.setApplication("playback");
//        action.setVariable("confId", conferenceId);
//
//
//        ManagerResponse response = managerConnection.sendAction(action, 5000);
//        return "Playback started with actionId: " + actionId + " response : " + response.toString();
//    }


        public String playMusicIVRDTMFforInBound(String conferenceId,String tenantId) throws IOException, TimeoutException {
        OriginateAction action = new OriginateAction();
        String channel = "Local/666@mohinject";
        String actionId = UUID.randomUUID().toString();

        action.setChannel(channel);
        action.setContext("mohinject");    // Set the context
        action.setExten("666");            // Extension in that context
        action.setPriority(1);             // Start from step 1
        action.setAsync(true);
        action.setCallerId("MOH");
        action.setActionId(actionId);
        action.setApplication("Playback");
        action.setData(getWelcomeMusicFileName(tenantId));
        action.setVariable("confId", conferenceId);
        action.setVariable("AMI","AMI");
        ManagerResponse response = managerConnection.sendAction(action, 5000);
        return "Playback started with actionId: " + actionId + " response : " + response.toString();
    }

    public String playMusicIVRDTMF(String conferenceId,String tenantId) throws IOException, TimeoutException {
        OriginateAction action = new OriginateAction();
        String channel = "Local/888@mohinject";
        String actionId = UUID.randomUUID().toString();

        action.setChannel(channel);
        action.setContext("mohinject");    // Set the context
        action.setExten("888");            // Extension in that context
        action.setPriority(1);             // Start from step 1
        action.setAsync(true);
        action.setCallerId("MOH");
        action.setActionId(actionId);
        action.setApplication("Playback");
        action.setData(getWelcomeMusicFileName(tenantId));
        action.setVariable("confId", conferenceId);
        action.setVariable("AMI","AMI");
        ManagerResponse response = managerConnection.sendAction(action, 5000);
        return "Playback started with actionId: " + actionId + " response : " + response.toString();
    }


    public String getQueueMusicFileName(String tenantId) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantId);
                return "queueMusic"; // fallback default
            }

            return response.getQueueMusicFileName(); // <-- corrected: predictive not progressive
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantId, e);
            return "queueMusic"; // or "N/A"
        } catch (Exception e) {
            logger.error("Unexpected error while fetching getQueueMusicFileName for tenantId: {}", tenantId, e);
            return "queueMusic"; // or "N/A"
        }
    }

    public String getWelcomeMusicFileName(String tenantId) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantId);
                return "welcomeMusic"; // fallback default
            }

            return response.getWelcomeMusicFileName(); // <-- corrected: predictive not progressive
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantId, e);
            return "welcomeMusic"; // or "N/A"
        } catch (Exception e) {
            logger.error("Unexpected error while fetching getWelcomeMusicFileName for tenantId: {}", tenantId, e);
            return "welcomeMusic"; // or "N/A"
        }
    }

    public String playMusicHoldOnQueue(String conferenceId,String tenantId) throws IOException, TimeoutException {
        OriginateAction action = new OriginateAction();
        String channel = "Local/1000@mohinject";
        String actionId = UUID.randomUUID().toString();
        action.setChannel(channel);
        action.setContext("mohinject");    // Set the context
        action.setExten("1000");            // Extension in that context
        action.setPriority(1);             // Start from step 1
        action.setAsync(true);
        action.setCallerId("MOH");
        action.setActionId(actionId);
        action.setApplication("Playback");
        action.setData(getQueueMusicFileName(tenantId));
        action.setVariable("confId", conferenceId);
        action.setVariable("AMI","AMI");
        ManagerResponse response = managerConnection.sendAction(action, 5000);
        return "Playback started with actionId: " + actionId + " response : " + response.toString();
    }



    public String originateSilenceChannel(String conferenceId) {
        try {
            String actionId = UUID.randomUUID().toString();
            OriginateAction originateAction = new OriginateAction();
            originateAction.setChannel("Local/1000@conf-silence");
            originateAction.setContext("muted");
            originateAction.setExten("1000"); // Pass the conference ID here
            originateAction.setPriority(1);
            originateAction.setCallerId("1000");
            originateAction.setAsync(true);
            originateAction.setApplication("Playback");
            originateAction.setData("silence_file");
            originateAction.setVariable("confId", conferenceId);
            originateAction.setVariable("AMI","AMI");
            originateAction.setTimeout(10000); // 10 seconds to establish

            logger.info("📞 Originating silence channel for conference [{}]", conferenceId);

            // Send originate action
            ManagerResponse response = managerConnection.sendAction(originateAction);

            if (response instanceof ManagerError) {
                logger.error("❌ Failed to originate silence channel for conference [{}]: {}", conferenceId, response.getMessage());
            } else {
                logger.info("✅ Successfully originated silence channel for conference [{}]", conferenceId);
            }
            return "silence started with actionId: " + actionId + " response : " + response.toString();
        } catch (Exception e) {
            logger.error("❌ Exception while originating silence channel for conference [{}]: {}", conferenceId, e.getMessage(), e);
            return "Error : " + e.getMessage();
        }
    }


    public String playDialingOnCustomer(String conferenceId) throws IOException, TimeoutException {
        logger.info("🔗 On playDialingOnCustomer...{} ", conferenceId);
        OriginateAction action = new OriginateAction();
        String channel = "Local/1000@dialing";
        String actionId = UUID.randomUUID().toString();

        action.setChannel(channel);
        action.setContext("mohinject");    // Set the context
        action.setExten("1000");            // Extension in that context
        action.setPriority(1);             // Start from step 1
        action.setAsync(true);
        action.setCallerId("MOH");
        action.setActionId(actionId);
        action.setApplication("Playback");
        action.setData("dialing_tone");
        action.setVariable("confId", conferenceId);
        action.setVariable("AMI","AMI");
        ManagerResponse response = managerConnection.sendAction(action, 5000);
        return "Playback started with actionId: " + actionId + " response : " + response.toString();
    }


    public String playDisconnectingMessageOnAgent(String conferenceId) throws IOException, TimeoutException {
        logger.info("🔗 On playDisconnectingMessageOnAgent...{} ", conferenceId);
        OriginateAction action = new OriginateAction();
        String channel = "Local/1000@disconnecting";
        String actionId = UUID.randomUUID().toString();

        action.setChannel(channel);
        action.setContext("disconnecting");    // Set the context
        action.setExten("1000");            // Extension in that context
        action.setPriority(1);             // Start from step 1
        action.setAsync(true);
        action.setCallerId("DISCONNECT");
        action.setActionId(actionId);
        action.setApplication("Playback");
        action.setData("disconnectvoice");
        action.setVariable("confId", conferenceId);
        action.setVariable("AMI","AMI");
        ManagerResponse response = managerConnection.sendAction(action, 5000);
        return "Playback started with actionId: " + actionId + " response : " + response.toString();
    }
    public String playMusicOnCustomerbeforeHangup(String conferenceId) throws IOException, TimeoutException {
        OriginateAction action = new OriginateAction();
        String channel = "Local/999@hangup";
        String actionId = UUID.randomUUID().toString();

        action.setChannel(channel);
        action.setContext("mohinject");    // Set the context
        action.setExten("999");            // Extension in that context
        action.setPriority(1);             // Start from step 1
        action.setAsync(true);
        action.setCallerId("MOH");
        action.setActionId(actionId);
        action.setApplication("Playback");
        action.setData("Connect_Later");
        action.setVariable("confId", conferenceId);
        action.setVariable("AMI","AMI");
        ManagerResponse response = managerConnection.sendAction(action, 5000);
        return "Playback started with actionId: " + actionId + " response : " + response.toString();
    }


    public void playFileAndKickAll(String conferenceId) {
        try {
            logger.info("🔗 On playFileAndKickAll...{} ", conferenceId);
            String actionId = UUID.randomUUID().toString();
            String dialplanContext = "conf-play-then-kick";
            logger.info("🎯 Initiating playback and kick for Conference ID: " + conferenceId + " actionId " + actionId);

            OriginateAction originateAction = new OriginateAction();
            originateAction.setChannel("Local/888@" + dialplanContext);
            originateAction.setContext(dialplanContext);
            originateAction.setExten("888");
            originateAction.setPriority(1);             // Start from step 1
            originateAction.setAsync(true);
            originateAction.setCallerId("kick");
            originateAction.setActionId(actionId);
            originateAction.setApplication("Playback");
            originateAction.setData("Connect_Later");
            originateAction.setVariable("confId", conferenceId);
            originateAction.setVariable("AMI","AMI");
            originateAction.setActionId(actionId);

            logger.info("📞 Sending OriginateAction to Asterisk for Conference: " + conferenceId + " actionId " + actionId);
            ManagerResponse response = managerConnection.sendAction(originateAction);

            logger.info("🚀 OriginateAction sent to Asterisk for Conference: " + conferenceId + " response " + response);
            if ("Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("✅ Playback and kick initiated successfully for Conference: " + conferenceId + " actionId " + actionId);
            } else {
                logger.info("⚠️ Failed to initiate playback and kick: " + response.getMessage());
            }

        } catch (Exception e) {
            logger.error("❌ Error while initiating playback and kick: " + e.getMessage());
        }
    }

    public String playMusicHoldOnAgent(String conferenceId) throws IOException, TimeoutException {
        OriginateAction action = new OriginateAction();
        String uuid = UUID.randomUUID().toString();
        String channel = "Local/999@mohinject";
        String actionId = "moh-" + uuid;

        action.setChannel(channel);
        action.setContext("mohinject");    // Set the context
        action.setExten("999");            // Extension in that context
        action.setPriority(1);             // Start from step 1
        action.setAsync(true);
        action.setCallerId("MOH");
        action.setActionId(uuid);
        action.setApplication("Playback");
        action.setData("holdmusic");
        action.setVariable("confId", conferenceId);
        action.setVariable("holdChannel", conferenceId);
        action.setVariable("actionId", uuid);
        action.setVariable("AMI","AMI");
        ManagerResponse response = managerConnection.sendAction(action, 5000);
        return "Playback started with actionId: " + actionId + " response : " + response.toString();
    }

    public String playMusicUnHoldOnAgent(String conferenceId) {
        logger.info("PlayMusicUnHoldOnAgent conferenceId : {}", conferenceId);
        try {
            String holdChannelId = actionIDChannelDetails.get(conferenceId).get("ChannelId");
            return stopMusic(holdChannelId);
        } catch (IOException e) {
            logger.error("IOException while trying to unhold music on agent for conferenceId {}: {}", conferenceId, e.getMessage(), e);
            return "Failed to unhold music due to IO error: " + e.getMessage();
        } catch (TimeoutException e) {
            logger.error("TimeoutException while trying to unhold music on agent for conferenceId {}: {}", conferenceId, e.getMessage(), e);
            return "Failed to unhold music due to timeout: " + e.getMessage();
        } catch (Exception e) {
            logger.error("Unexpected error while trying to unhold music on agent for conferenceId {}: {}", conferenceId, e.getMessage(), e);
            return "Failed to unhold music due to unexpected error: " + e.getMessage();
        }
    }


    public String stopMusic(String mohChannelId) throws IOException, TimeoutException {
        HangupAction hangup = new HangupAction(mohChannelId);
        ManagerResponse response = managerConnection.sendAction(hangup, 3000);
        return "Playback stopped: " + response.getResponse() + " | " + response.toString();
    }


    public String playHoldOnConference(String conf, String type, String ext) {
        try {
            // Ensure conference ID is not null or empty
            if (conf == null || conf.isEmpty()) {
                return "Invalid conference ID provided.";
            }
            if (ext != null) {
                logger.info("Calling playHoldonAgent with Conference: {}, Type: {}, Ext: {}", conf, type, ext);
                String response = playHoldonAgent(conf, type, ext);
                logger.info("playHoldonAgent Response: {}", response);
                return response;
            } else {
                logger.warn("Extension (ext) is null. Skipping playHoldonAgent for Conference, instead playing for customer only : {}, Type: {}", conf, type);
            }


            String customerChannel = conferenceTransferService.getCustomerChannel("", conf);

            if (customerChannel == null || customerChannel.isEmpty()) {
                return "Customer channel not found.";
            }


            if (type != null && type.equalsIgnoreCase("mute")) {
                holdChannel(customerChannel, conf);
            } else {
                unholdChannel(customerChannel, conf);
            }
            return "Action completed successfully.";
        } catch (Exception e) {
            // Catch any other unexpected exceptions
            e.printStackTrace();
            return "An unexpected error occurred: " + e.getMessage();
        }
    }

    private String playHoldonAgent(String conf, String type, String ext) {
        logger.info("playHoldonAgent called for Conference: {}, Type: {}, Ext: {}", conf, type, ext);

        try {
            // Mute or Unmute the agent
            String muteResponse = conferenceTransferService.onSlientorRemoveSlientAgentFromConference(conf, type, ext);
            logger.info("Mute/Unmute Response: {}", muteResponse);

//            String muteResponse =
            String musicResponse;
            if ("mute".equalsIgnoreCase(type)) {
                // If muting, play hold music
                musicResponse = playMusicHoldOnAgent(conf);
                logger.info("Hold music played: {}", musicResponse);
            } else if ("unmute".equalsIgnoreCase(type)) {
                // If unmuting, stop hold music
                musicResponse = playMusicUnHoldOnAgent(conf);
                logger.info("Hold music stopped: {}", musicResponse);
            } else {
                logger.warn("Invalid type '{}' provided. Must be 'mute' or 'unmute'.", type);
                return "Invalid type: " + type;
            }

            return "Action completed: " + type + " | Mute Response: " + muteResponse + " | Music Response: " + musicResponse;

        } catch (Exception e) {
            logger.error("Exception in playHoldonAgent for Conference: {}, Type: {}, Ext: {} -> {}", conf, type, ext, e.getMessage(), e);
            return "Error performing action: " + e.getMessage();
        }
    }


    public String playHoldOnConference(String conf, String type) {
        try {
            // Ensure conference ID is not null or empty
            if (conf == null || conf.isEmpty()) {
                return "Invalid conference ID provided.";
            }

            String customerChannel = conferenceTransferService.getCustomerByConferenceId(conf);

            if (customerChannel == null || customerChannel.isEmpty()) {
                return "Customer channel not found.";
            }


            if (type != null && type.equalsIgnoreCase("mute")) {
                holdChannel(customerChannel, conf);
            } else {
                unholdChannel(customerChannel, conf);
            }
            return "Action completed successfully.";
        } catch (Exception e) {
            // Catch any other unexpected exceptions
            e.printStackTrace();
            return "An unexpected error occurred: " + e.getMessage();
        }
    }


    // Method to add a customer to the "hung up" list
    public void hangUpCustomer(String customer) {
        if (customer != null && !customer.isEmpty()) {
            listOfHangUpCustomer.add(customer);
        } else {
            // Handle the case where customer is null or empty (optional)
            System.out.println("Invalid customer name.");
        }
    }

    // Method to check if a customer is on the "hung up" list
    public boolean isCustomerHangup(String customer) {
        return customer != null && listOfHangUpCustomer.contains(customer);
    }

    public boolean holdChannel(String channel, String conferenceId) {
        try {
            logger.info(
                    "Initiating hold on the channel '{}' in conference '{}'",
                    channel, conferenceId
            );
            CommandAction kick = new CommandAction("confbridge kick " + conferenceId + " " + channel);
            managerConnection.sendAction(kick);
            logger.info("Kicked channel: {}", channel);
            RedirectAction redirect = new RedirectAction();
            redirect.setChannel(channel); // e.g., PJSIP/9001-000002a
            redirect.setContext("moh-hold"); // e.g., "moh-hold"
            redirect.setExten("start");
            redirect.setPriority(1);
            ManagerResponse response = managerConnection.sendAction(redirect);
            logger.info("Originate from park response: {}", response.toString());

            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public void playAudioToChannel(String channelName, String conferenceId, String audioFile) throws IOException, TimeoutException {
        logger.info(
                "Initiating playback of audio file '{}' to channel '{}' in conference '{}'",
                audioFile, channelName, conferenceId
        );
        // Set necessary variables for the dialplan to use
        managerConnection.sendAction(new SetVarAction(channelName, "AUDIO_FILE", audioFile));
        managerConnection.sendAction(new SetVarAction(channelName, "CONFID", conferenceId));

        // Redirect the channel to the playback context in the dialplan
        RedirectAction redirect = new RedirectAction();
        redirect.setChannel(channelName);
        redirect.setContext("playback-then-return");
        redirect.setExten("s");
        redirect.setPriority(1);

        // Send the action to Asterisk
        ManagerResponse response = managerConnection.sendAction(redirect);
        logger.info("Redirect Response: " + response.toString());
    }

    public boolean unholdChannel(String channel, String conferenceId) {
        logger.info(
                "UnHold on this channel '{}' in conference '{}'",
                channel, conferenceId
        );
        try {
            String cleanConferenceId = conferenceId.trim();
            RedirectAction redirect = new RedirectAction();
            redirect.setChannel(channel);
            redirect.setContext("confbridge-context");
            redirect.setExten(cleanConferenceId);
            redirect.setPriority(1);
            logger.info("Redirecting to context='confbridge-context', exten='{}'", conferenceId);


            ManagerResponse response = managerConnection.sendAction(redirect);
            logger.info("Unhold redirect response: {}", response.getMessage());

            return response.getMessage().toLowerCase().contains("success");
        } catch (Exception e) {
            logger.error("Failed to unhold channel {} to conference {}: {}", channel, conferenceId, e.getMessage());
            return false;
        }
    }

    public void returnChannelToConference(String channelName, String conferenceId) throws IOException, TimeoutException {
        // Set the CONFID variable again if needed
        logger.info("Returning channel '{}' to conference '{}'", channelName, conferenceId);

        managerConnection.sendAction(new SetVarAction(channelName, "CONFID", conferenceId));

        // Redirect the channel back to the conference
        RedirectAction redirect = new RedirectAction();
        redirect.setChannel(channelName);
        redirect.setContext("confbridge-return");
        redirect.setExten("s");
        redirect.setPriority(1);

        ManagerResponse response = managerConnection.sendAction(redirect);
        logger.info("STOP Redirect Response: " + response.toString());
    }

    public void setCrmHeaderbyMobile(OriginateAction agiAction, String customerNo) {
        campaignController.setCrmHeaderbyMobile(agiAction, customerNo);
    }

    public boolean originateActionFailed(String actionId) {
        logger.info("Orignate actionId is failed and updating as new on {} ", actionId);
        return campaignService.originateActionFailed(actionId);
    }

    public String inboundCRMInsertorUpdate(direct_inbound_call callDial) {
        logger.info("Inbound CRM Insert or Update for {} ", callDial.toString());
        return campaignService.inboundCRMInsertorUpdate(callDial);
    }

    public ManagerResponse restoreAgentToConference(String agentChannel, String conferenceId) {
        logger.info("Restoring agent channel '{}' back to conference '{}'", agentChannel, conferenceId);
        ManagerResponse response = null;
        try {
//            OriginateAction originateAction = new OriginateAction();
//            originateAction.setChannel(agentChannel);           // Agent's SIP or PJSIP channel
//            originateAction.setContext("confbridge-context");   // Context that handles ConfBridge join
//            originateAction.setExten(conferenceId);             // Conference ID as extension
//            originateAction.setPriority(1);                     // Start at priority 1
//            originateAction.setAsync(true);
//            originateAction.setCallerId("Conference");
//
//            ManagerResponse originateResponse = asteriskService.executeActionTimeout(originateAction);
//            logger.info("OriginateAction response: {}", originateResponse.getMessage());

            String cleanConferenceId = conferenceId.trim();
            RedirectAction redirect = new RedirectAction();
            redirect.setChannel(agentChannel);
            redirect.setContext("confbridge-context");
            redirect.setExten(cleanConferenceId);
            redirect.setPriority(1);
            logger.info("Redirecting to context='confbridge-context', exten='{}'", conferenceId);


            response = managerConnection.sendAction(redirect);
            logger.info("Unhold redirect response: {}", response.getMessage());


            if (!"Success".equalsIgnoreCase(response.getResponse())) {
                logger.error("Failed to originate call to agent channel '{}': {}", agentChannel, response.getMessage());
                return response;
            }

            logger.info("Agent channel '{}' successfully restored to conference '{}'.", agentChannel, conferenceId);
            return response;

        } catch (Exception e) {
            logger.error("Exception while restoring agent channel '{}' to conference '{}': {}", agentChannel, conferenceId, e.getMessage(), e);
            return response;
        }
    }

    public ManagerResponse makeAgentSilent(String agentChannel, String conferenceId) {
        logger.info("Making agent channel '{}' silent for conference '{}'", agentChannel, conferenceId);

        ManagerResponse response = null;
        try {
            // Step 1: Kick agent from the current conference

            CommandAction kick = new CommandAction("confbridge kick " + conferenceId + " " + agentChannel);
            managerConnection.sendAction(kick);
            logger.info("Kicked channel: {}", agentChannel);
//            ConfbridgeKickAction kickAction = new ConfbridgeKickAction();
//            kickAction.setConference(conferenceId);
//            kickAction.setChannel(agentChannel);
//
//            response = asteriskService.executeActionTimeout(kickAction);
//            logger.info("ConfbridgeKickAction response: {}", response.getMessage());
//
//            if (!"Success".equalsIgnoreCase(response.getResponse())) {
//                logger.error("Failed to kick agent channel '{}': {}", agentChannel, response.getMessage());
//                return response;
//            }

            // Step 2: Redirect agent channel to dummy context
            RedirectAction redirect = new RedirectAction();
            redirect.setChannel(agentChannel);
            redirect.setContext("silent-context"); // Your existing context
            redirect.setExten("s");         // Extension to hold agent
            redirect.setPriority(1);
            response = managerConnection.sendAction(redirect);
            logger.info("RedirectAction (silent) response: {}", response.getMessage());

            if (!"Success".equalsIgnoreCase(response.getResponse())) {
                logger.error("Failed to redirect agent channel '{}' to dummy context: {}", agentChannel, response.getMessage());
                return response;
            }

            logger.info("Agent channel '{}' successfully moved to silent state.", agentChannel);
            return response;

        } catch (Exception e) {
            logger.error("Exception while making agent channel '{}' silent: {}", agentChannel, e.getMessage(), e);
            return response;
        }
    }

    public SkillsetInfo fetchAndCacheSkillset(String normalizedDid) {
        logger.info("On Asterisk Service to Campaign Dao to fetch did details {} ", normalizedDid);
        return campaignDao.fetchAndCacheSkillset(normalizedDid);
    }


    public ManagerResponse makeQueueSilent(String localmohject, String conferenceId, String muteOrUnmute) {
        logger.info("Making Queue music channel '{}' {} for conference '{}'", localmohject, muteOrUnmute, conferenceId);

        ManagerResponse response = null;
        try {
            if ("mute".equalsIgnoreCase(muteOrUnmute)) {
                CommandAction muteAction = new CommandAction("confbridge mute " + conferenceId + " " + localmohject);
                response = managerConnection.sendAction(muteAction);
                logger.info("Muted channel {} and response : {}", localmohject, response);
            } else if ("unmute".equalsIgnoreCase(muteOrUnmute)) {
                CommandAction unmuteAction = new CommandAction("confbridge unmute " + conferenceId + " " + localmohject);
                response = managerConnection.sendAction(unmuteAction);
                logger.info("Unmuted channel {} and response : {}", localmohject, response);
            } else {
                logger.error("Invalid mute/unmute action: {}", muteOrUnmute);
            }

            return response;

        } catch (Exception e) {
            logger.error("Exception while making agent channel '{}' {}: {}", localmohject, muteOrUnmute, e.getMessage(), e);
            return response;
        }
    }


    public ManagerResponse restoreQueueToConference(String queueChannel, String conferenceId) {
        logger.info("Restoring Queue channel '{}' back to conference '{}'", queueChannel, conferenceId);
        ManagerResponse response = null;
        try {
            String cleanConferenceId = conferenceId.trim();
            RedirectAction redirect = new RedirectAction();
            redirect.setChannel(queueChannel);
            redirect.setContext("confbridge-context");
            redirect.setExten(cleanConferenceId);
            redirect.setPriority(1);
            logger.info("Redirecting to context='confbridge-context', exten='{}'", conferenceId);


            response = managerConnection.sendAction(redirect);
            logger.info("Unhold redirect response: {}", response.getMessage());


            if (!"Success".equalsIgnoreCase(response.getResponse())) {
                logger.error("Failed to originate call to Queue channel '{}': {}", queueChannel, response.getMessage());
                return response;
            }

            logger.info("Queue channel '{}' successfully restored to conference '{}'.", queueChannel, conferenceId);
            return response;

        } catch (Exception e) {
            logger.error("Exception while restoring Queue channel '{}' to conference '{}': {}", queueChannel, conferenceId, e.getMessage(), e);
            return response;
        }
    }

    public void insertDialplanCallLog(Map<String, String> stringStringMap,String channel) {

        logger.info("on AsteriskService parseAndHandleCallLog called with values: {} and channel {} ", stringStringMap,channel);

        if (stringStringMap==null || !stringStringMap.containsKey("__inboundsrc")){
            logger.error("stringStringMap is null");
            return;
        }


        try {
            String sipCallId = stringStringMap.getOrDefault("SIPCALLID", "").trim();
            String mappedActionId = stringStringMap.getOrDefault("actionId", "").trim();
            String enterIntoSystemStr = stringStringMap.getOrDefault("now", "").trim(); // Note: remove extra space after "now"

            String customerNo = stringStringMap.getOrDefault("__inboundsrc","").trim();
            // From LocalDateTime.now().toString() → ISO format
            String disconnectTimeStr = LocalDateTime.now().toString();  // "2025-07-27T03:55:10.123"

            String workStatus = stringStringMap.getOrDefault("workstatus", "").trim();
            boolean containsConferenceId = stringStringMap.keySet().stream()
                    .anyMatch(key -> key != null && key.toLowerCase().contains("conferenceid"));

            if (containsConferenceId) {
                logger.info("✅ conferenceId key exists in the map and workstatus {} ",workStatus);
                workStatus = "OnQueue";
            } else {
                logger.info("❌ No key containing 'conferenceId' found in the map and workstatus {} ",workStatus);
            }


            // Determine actionId
            String actionId;
            if (!sipCallId.isEmpty()) {
                actionId = sipCallId;
                logger.debug("✅ Using SIPCALLID as actionId: {}", actionId);
            } else if (!mappedActionId.isEmpty()) {
                actionId = mappedActionId;
                logger.debug("📄 Using fallback actionId from map: {}", actionId);
            } else {
                actionId = UUID.randomUUID().toString();
                logger.warn("⚠️ SIPCALLID and actionId missing. Generated new UUID: {}", actionId);
            }

            // Parse timestamps
            Timestamp enterIntoSystem = null;
            Timestamp disconnectTime = null;

            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

                if (!enterIntoSystemStr.isEmpty()) {
                    LocalDateTime ldt = LocalDateTime.parse(enterIntoSystemStr, formatter);
                    enterIntoSystem = Timestamp.valueOf(ldt);
                }

                disconnectTime = Timestamp.valueOf(LocalDateTime.parse(disconnectTimeStr));

                logger.info("✅ Parsed enterIntoSystem: {}", enterIntoSystem);
                logger.info("✅ Parsed disconnectTime: {}", disconnectTime);
            } catch (Exception parseEx) {
                logger.error("❌ Timestamp parsing failed. enterIntoSystem='{}', disconnectTime='{}'. Error: {}",
                        enterIntoSystemStr, disconnectTimeStr, parseEx.getMessage(), parseEx);
                return;
            }

            if (enterIntoSystem == null || disconnectTime == null) {
                logger.warn("⚠️ Missing timestamps. Aborting insert.");

            }

            // ✅ Delegate DB insert
            int result = campaignDao.insertDialplanCallLog(actionId, enterIntoSystem, disconnectTime, workStatus, channel,customerNo);


            logger.info("✅ Successfully inserted call log into database.{} ", result);


        } catch (Exception e) {
            logger.error("❌ Exception during parseAndHandleCallLog: {}", e.getMessage(), e);
        }
    }

    public SurveyRequest startSurveyCall(SurveyRequest req) {
        logger.info("On Invoked startSurveyCall {} ",req.toString());
        try {
            String confId = req.getConferenceId();

            String actionId = conferenceTransferService.getActionIdbyConfId(confId);
            String custCh = conferenceTransferService.getCustomerByConferenceId(confId);
            Set<String>channels = conferenceTransferService.getChannelsonConfId(confId);
            conferenceTransferService.updateCustomerasSurvey(confId);
            logger.info(" Redirecting channel {} to survey-feedback and on actionId {} ", custCh, actionId);

            if (custCh == null){
                logger.info("No Channel found for confId {} ", confId);
                req.setChannel(null);
                return req;
            }
            String surveycdn = campaignDao.getNextSurveycdn();
            req.setChannel(custCh);
            req.setUniqueId(actionId);
            managerConnection.sendAction(new SetVarAction(custCh, "uniqueId", actionId));
            managerConnection.sendAction(new SetVarAction(custCh, "originator", req.getOriginator()));
            managerConnection.sendAction(new SetVarAction(custCh, "surveycdn", surveycdn)); // increment for all each invoke
            managerConnection.sendAction(new SetVarAction(custCh, "surveyTransfer", req.getSurveyTransfer()));
            managerConnection.sendAction(new SetVarAction(custCh, "agentName", req.getAgentName()));
            managerConnection.sendAction(new SetVarAction(custCh, "agentId", req.getAgentId()));
            managerConnection.sendAction(new SetVarAction(custCh, "lang", req.getLang()));
            managerConnection.sendAction(new SetVarAction(custCh, "conferenceId", req.getConferenceId()));
            managerConnection.sendAction(new SetVarAction(custCh, "confId", req.getConferenceId()));
            managerConnection.sendAction(new SetVarAction(custCh, "AMI", "AMI"));

            String direction = (req.getDirection() == null || req.getDirection().trim().isEmpty())
                    ? "InBound"
                    : req.getDirection();

            managerConnection.sendAction(new SetVarAction(custCh, "direction", direction));


            CommandAction kick = new CommandAction("confbridge kick " + confId + " " + custCh);
            managerConnection.sendAction(kick);

            RedirectAction redirect = new RedirectAction();
            redirect.setChannel(custCh);
            redirect.setContext("survey-feedback");
            redirect.setExten("s");
            redirect.setPriority(1);

            ManagerResponse response = managerConnection.sendAction(redirect, 30000);
            logger.info("redirect response for confId {}: {}", confId, response);
            if (response.getResponse().equalsIgnoreCase("success")){
                channels.forEach(ch -> CompletableFuture.runAsync(() -> {
                    try {
                        ManagerResponse hangupResp = managerConnection.sendAction(new HangupAction(ch), 5000);
                        if (hangupResp != null && "Success".equalsIgnoreCase(hangupResp.getResponse())) {
                            logger.info("[✅] Hangup success for channel {}: {}", ch, hangupResp.getMessage());
                        } else {
                            logger.warn("[⚠️] Hangup failed for channel {} -> {}", ch,
                                    hangupResp != null ? hangupResp.getMessage() : "null response");
                        }
                    } catch (Exception e) {
                        logger.error("[💥] Error while hanging up channel {}: {}", ch, e.getMessage());
                    }
                }));
                return req;
            }else{
                req.setChannel(null);
                return req;
            }



        } catch (Exception e) {
            logger.error("Error starting survey call for request {}: {} : {}", req, e.getMessage());
            req.setChannel(null);
            return req;
        }
    }

    public void processAbandonedCall(String actionId) {
        logger.info("On processAbandonedCall for callback dcc {} ",actionId);
        campaignDao.processAbandonedCall(actionId);
        logger.info("after processAbandonedCall for callback dcc {} ",actionId);

    }


    public boolean isTransferToPhysicalAgent(String channel) {
        return campaignDao.isTransferToPhysicalAgent(channel);
    }

    public String getAvailableAgentforAI(String channel) {
        return campaignService.getAvailableAgentforScheduled(channel);
    }

}
