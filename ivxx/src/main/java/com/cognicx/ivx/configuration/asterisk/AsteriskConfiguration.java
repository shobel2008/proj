package com.cognicx.ivx.configuration.asterisk;


import com.cognicx.ivx.Dto.CallQueue;
import com.cognicx.ivx.Dto.CallStatusEvent;
import com.cognicx.ivx.Dto.FinalCallStatus;
import com.cognicx.ivx.Request.MessageAgent;
import com.cognicx.ivx.Request.SkillsetInfo;
import com.cognicx.ivx.Request.UpdateAutoCallRequest;
import com.cognicx.ivx.ami.connectagent;
import com.cognicx.ivx.ami.customerdisconnect;
import com.cognicx.ivx.ami.dialagent;
import com.cognicx.ivx.ami.queueenter;
import com.cognicx.ivx.asterisk.customEvent.UserEventConnectAgent;
import com.cognicx.ivx.asterisk.customEvent.direct_inbound_call;
import com.cognicx.ivx.asterisk.customEvent.heineken_ivr;
import com.cognicx.ivx.asterisk.customEvent.usereventpredictivecall;
import com.cognicx.ivx.controller.CampaignController;
import com.cognicx.ivx.queue.QueueService;
import com.cognicx.ivx.response.FeatureResponse;
import com.cognicx.ivx.service.AsteriskService;
import com.cognicx.ivx.service.RedisService;
import com.cognicx.ivx.service.impl.ConferenceTransferService;
import com.cognicx.ivx.util.SingletonCache;
import com.fasterxml.jackson.core.type.TypeReference;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.asteriskjava.live.*;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.ManagerEventListener;
import org.asteriskjava.manager.TimeoutException;
import org.asteriskjava.manager.action.AgiAction;
import org.asteriskjava.manager.action.CommandAction;
import org.asteriskjava.manager.action.HangupAction;
import org.asteriskjava.manager.action.OriginateAction;
import org.asteriskjava.manager.event.*;
import org.asteriskjava.manager.response.CommandResponse;
import org.asteriskjava.manager.response.ManagerResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;


@Configuration
public class AsteriskConfiguration implements ManagerEventListener, AsteriskServerListener {

//    private static final Logger logger = LogManager.getLogger(AsteriskConfiguration.class);


    @Value("${inbound.dnid}")
    private String inboundDnid;

    @Value("${ai.audio.socket}")
    private String aiAudioSocket;

    @Value("${ai.audio.socket.did}")
    private String aiAudioSocketforDID;

    @Value("${ai.audio.socket.tenantid}")
    private String audioSocketTenantId;

    @Value("${agent.routing.count}")
    private int agentRoutingCount;

    private final ScheduledExecutorService executorService = Executors.newSingleThreadScheduledExecutor();
    private final ConcurrentHashMap<String, Map<String, Integer>> agentRoutingCountHandling = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> callUuidforInbound = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> aiCallTransferChannelsMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, DialEndEvent> forWelcome = new ConcurrentHashMap<>();
    private static final Logger logger = LogManager.getLogger(AsteriskConfiguration.class);
    private final QueueService queueService;
    private final ConcurrentMap<String, Map<String, String>> channelVarMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> channelStatus = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> callStatus = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, String> progressiveCallStatus = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Map<String, String>> ringallChannels = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CallStatusEvent> callStatusEventMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CallQueue> CallQueueMap = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, direct_inbound_call> inboundCallMap = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, List<String>> confChannels = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, String> inboundCallStatus = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> hangUpCheck = new ConcurrentHashMap<>();

    //    private final Set<String>alreadyPushforSame = new LinkedHashSet<>();
    private final Set<String> alreadyPushforSame = Collections.synchronizedSet(new LinkedHashSet<>());

    private final Set<String> alreadyUpdated = Collections.synchronizedSet(new LinkedHashSet<>());

    private final ConcurrentHashMap<String, List<String>> ChanSpyChannelForHangUp = new ConcurrentHashMap<>();
    private final ExecutorService eventExecutor = Executors.newFixedThreadPool(10); // Tune based on CPU/Load


    @Autowired
    @Lazy
    AsteriskService asteriskService;

    @Autowired
    @Lazy
    CampaignController campaignService;

    @Autowired
    ConferenceTransferService conferenceTransferService;

    @Autowired
    RedisService redisService;


    @Autowired
    private Environment environment;


    private String host;

    @Value("${asterisk.manager.port}")
    private int port;
    @Value("${asterisk.manager.username}")
    private String username;
    @Value("${asterisk.manager.password}")
    private String password;


    private static Map<String, SkillsetInfo> didSkillsetMap = new ConcurrentHashMap<>();


    @Autowired
    public AsteriskConfiguration(QueueService queueService, ConferenceTransferService conferenceTransferService) {
        this.queueService = queueService;
        this.conferenceTransferService = conferenceTransferService;
    }

    @Bean
    public ManagerConnection asteriskManagerConnection() throws Exception {
        String hostname = environment.getRequiredProperty("asterisk.manager.host");
        logger.info("Which ami ip : {} got connected ", hostname);
        AsteriskServer asteriskServer = new DefaultAsteriskServer(hostname, 5038, "amiuser", "572b73c31395ea2e97e9742df8791535");
        ManagerConnection managerConnection = asteriskServer.getManagerConnection();
        try {
            managerConnection.login();
            logger.info("Asterisk is Connected Successfully...");
            managerConnection.addEventListener(this);
            managerConnection.setSocketTimeout(30000);
            managerConnection.registerUserEventClass(direct_inbound_call.class);
            managerConnection.registerUserEventClass(usereventpredictivecall.class);
            managerConnection.registerUserEventClass(heineken_ivr.class);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return managerConnection;
    }

    public SkillsetInfo getSkillsetForDid(String didNumber) {
        try {
            // Normalize DID: remove "+" if present
            String normalizedDid = (didNumber != null && didNumber.startsWith("+"))
                    ? didNumber.substring(1)
                    : didNumber;

            logger.info("📞 Normalized DID: {}", normalizedDid);

            // Initialize map if null
            if (didSkillsetMap == null) {
                logger.warn("⚠️ didSkillsetMap was null. Initializing new cache.");
                didSkillsetMap = new ConcurrentHashMap<>();
            }

            // Check if DID exists in cache
            if (didSkillsetMap.containsKey(normalizedDid)) {
                SkillsetInfo cachedSkillset = didSkillsetMap.get(normalizedDid);
                if (cachedSkillset != null) {
                    logger.info("✅ Found in cache: {} -> {}", normalizedDid, cachedSkillset.toString());
                    return cachedSkillset;
                } else {
                    logger.warn("⚠️ Cached value for DID {} is null. Will refetch from DB...", normalizedDid);
                }
            } else {
                logger.info("⚠️ DID {} not found in cache. Fetching from DB...", normalizedDid);
            }

            // Fetch from DB
            SkillsetInfo skillsetFromDb = asteriskService.fetchAndCacheSkillset(normalizedDid);

            if (skillsetFromDb != null) {
                // Cache the value
                didSkillsetMap.put(normalizedDid, skillsetFromDb);
                logger.info("✅ Cached DID: {} -> {}", normalizedDid, skillsetFromDb);
            } else {
                logger.warn("❌ No skillset found in DB for DID: {}", normalizedDid);
            }

            return skillsetFromDb;

        } catch (Exception ex) {
            logger.error("❌ Exception while fetching skillset for DID: {}", didNumber, ex);
            return null;
        }
    }


    @Override
    public void onManagerEvent(ManagerEvent event) {
        if (event != null) {
            eventExecutor.submit(() -> process(event));
        } else {
            // Optional: log or handle null event case
            logger.info("Received null ManagerEvent.");
        }
    }


    public String getActionIdFromChannel(String channel) {
        String actionId;

        if (channelVarMap != null && channelVarMap.containsKey(channel)) {
            Map<String, String> vars = channelVarMap.get(channel);

            if (vars != null && vars.get("SIPCALLID") != null && !vars.get("SIPCALLID").trim().isEmpty()) {
                actionId = vars.get("SIPCALLID").trim();
                logger.info("🔁 Reusing SIPCALLID from channelVarMap: " + actionId);
            } else {
                actionId = UUID.randomUUID().toString();
                logger.info("⚠️ SIPCALLID missing or blank. Generated new UUID: " + actionId);
            }
        } else {
            actionId = UUID.randomUUID().toString();
            logger.info("❌ channelVarMap missing or no entry for channel. Generated new UUID: " + actionId);
        }

        return actionId;
    }

    public void process(ManagerEvent event) {
        logger.info("Event at Thread : {}", Thread.currentThread().getName());
        try {
            if (event instanceof UserEvent userEvent) {
                logger.info("UserEvent received: {}", userEvent);
                if (userEvent instanceof direct_inbound_call) {

                    direct_inbound_call callDial = (direct_inbound_call) event;


                    String channel = callDial.getChannel();
                    logger.info("Direct Inbound Call Event Invoked: {}", callDial);

                    if (callDial.getExten() != null && inboundDnid.contains(callDial.getExten())) {
                        try {
                            // inboundDnid , split and check tjhis
                            String[] inboundDnidArray = inboundDnid.split(",");
                            logger.info("Checking inbound DIDs [{}] against call extension [{}]", inboundDnid, callDial.getExten());

                            boolean matchFound = false;
                            for (String dnid : inboundDnidArray) {
                                dnid = dnid.trim(); // Trim spaces
                                if (callDial.getExten().contains(dnid)) {
                                    logger.info("Matched inbound DID [{}] with call extension [{}]", dnid, callDial.getExten());
                                    matchFound = true;
                                    break; // Found a match, no need to check further
                                }
                            }

                            if (matchFound) {
//                        sendDialCommand(callDial.getInboundcallerchannelid(), callDial.getExten(), privateChannel, callDial.getCalluuid());
//                        logger.info("Dial command sent successfully");
                                dialAIAgent(callDial);
//                        }else{
//                            logger.info("Dial command failed, again dialing");
//                            if (sendDialCommand(callDial.getInboundcallerchannelid(),callDial.getExten(),privateChannel,callDial.getCalluuid())) {
//                                logger.info("Dial command sent successfully");
//                                dialAIAgent(callDial);
//                            }else{
//                                logger.info("Dial command failed, again dialing");
//                            }
//                        }


                            } else {
                                logger.info("Call not from inbound DID: {}", callDial.getExten());
                            }
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    } else {

                        if (channel.contains("SIP/172.31.41.141") ||
                                channel.contains("SIP/cognicx-local") ||
                                channel.contains("AudioSocket/") ||
                                channel.contains("PJSIP/talkai")) {

                            logger.info("Different new Channel: {}", channel);
                            return;
                        }

                        logger.info("Direct Inbound Call Event Invoked: {}", callDial);
                        if (callDial.getInboundcallerchannelid().contains("SIP/172") || callDial.getInboundcallerchannelid().contains("SIP/cognicx-local")) {
                            logger.info("Different new Channel: {}", callDial.getInboundcallerchannelid());
                            return;
                        }
                        if (callDial.getInboundcallerchannelid().contains("SIP/cognicx-local")) {
                            logger.info("Different new Channel {} ", callDial.getInboundcallerchannelid());
                            return;
                        }


                        try {
//                        asteriskService.dialToagentExt(callDial);
//                        if (callDial.getInboundDnid()!=null){
                            SkillsetInfo skillsetInfo = getSkillsetForDid(callDial.getInboundDnid());

                            logger.info("SkillsetInfo : {} for this Inbound  DID {} and ext {} ", skillsetInfo.toString(), callDial.getInboundDnid(), callDial.getExten());
//                        }
                            CallQueue callQueue = new CallQueue();
                            MessageAgent messageAgent = new MessageAgent();
                            callQueue.setCallId(callDial.getInboundcallerchannelid());
                            callQueue.setAniNo(callDial.getCustomer());
                            callQueue.setDnisNo(callDial.getCalleridnum());
                            callQueue.setQueueName(skillsetInfo.getSkillset());
                            callQueue.setStrategy(skillsetInfo.getStrategy());
                            callQueue.setTenantId(skillsetInfo.getTenantId());

                            String enterInSystemStr = callDial.getEnterInSystem();  // this returns a String
                            DateTimeFormatter inputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");  // or "yyyy-MM-dd'T'HH:mm:ss" if 'T' is used
                            LocalDateTime dateTime = LocalDateTime.parse(enterInSystemStr, inputFormatter);

                            String callStartedTime = dateTime.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));

                            callQueue.setEnterIntoSystem(callStartedTime);
                            callQueue.setType("InBound");
                            messageAgent.setStrategy(skillsetInfo.getStrategy());
                            messageAgent.setType("InBound");
                            messageAgent.setSkillset(skillsetInfo.getSkillset());
                            messageAgent.setCampaignId("");
                            messageAgent.setTenantId(skillsetInfo.getTenantId());

                            callDial.setTenantId(skillsetInfo.getTenantId());
                            callDial.setSkillset(skillsetInfo.getSkillset());

//                        if (callDial.getExten().contains(inboundDnid)) {
                            String actionId = getActionIdFromChannel(callDial.getInboundcallerchannelid());
                            callQueue.setActionId(actionId);
                            channelVarMap
                                    .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                    .put("actionId", actionId);

                            channelVarMap
                                    .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                    .put("actionid", actionId);
                            channelVarMap
                                    .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                    .put("queueName", skillsetInfo.getSkillset());
                            channelVarMap
                                    .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                    .put("AMI", "AMI");

                            channelVarMap
                                    .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                    .put("enterInSystem", callStartedTime);

                            channelVarMap
                                    .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                    .put("callMode", "InBound");
                            channelVarMap
                                    .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                    .put("customerNo", callDial.getCustomer());

                            channelVarMap
                                    .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                    .put("tenantId", skillsetInfo.getTenantId());
//                            "callMode"

                            logger.info("InBound Customer Into Conference : handleCustomerAnswer {} and actionId {} ", callDial.getInboundcallerchannelid(), actionId);

                            callDial.setLinkedid(actionId);

//                        try {
//                            String status = asteriskService.startRecordingforInBound(callDial, channelVarMap);
//                            logger.info("Call Recording is started for InBound channel: {}", status);
//                        } catch (Exception e) {
//                            logger.error("Error while starting InBound call recording: {} ", e.getMessage());
//                        }


                            try {
                                String conferenceId = conferenceTransferService.originateToConfBridge(callDial.getInboundcallerchannelid());
                                if (conferenceId != null) {
                                    logger.info("InBound ConferenceId: {}", conferenceId);
                                    conferenceTransferService.customerDetails(channelVarMap.get(callDial.getInboundcallerchannelid()), conferenceId);
                                    channelVarMap
                                            .computeIfAbsent(callDial.getInboundcallerchannelid(), k -> new ConcurrentHashMap<>())
                                            .put("conferenceId", conferenceId);


                                    logger.info("InBound Channel on conference: {} and Actionid for InBound {} ", conferenceId, actionId);
                                    callQueue.setConferenceId(conferenceId);


                                    if (callDial.getInboundcallerchannelid() != null

                                    ) {
//                                        if (callDial.getInboundcallerchannelid().contains("PJSIP")){
                                        logger.info("InBound getInboundcallerchannelid : {}", callDial.getInboundcallerchannelid());
//                                         return;
//                                        }


                                        String tenantID = getTenantIdbyChannel(callDial.getInboundcallerchannelid());
                                        logger.info("Channel on conference: {} and TenantID {} ", conferenceId, tenantID);
                                        CallQueueMap.put(callDial.getInboundcallerchannelid(), callQueue);
                                        inboundCallMap.put(callDial.getInboundcallerchannelid(), callDial);

                                        logger.info("Handling the queue details {}, for InBound channel {} ", callQueue.toString(), callDial.getInboundcallerchannelid());
                                        if (getIsWelcomeMusic(tenantID)) {

                                            try {
                                                logger.info("Start to Play Music on the Customer channel and tenantID ." + tenantID);
                                                String val = asteriskService.playMusicIVRDTMFforInBound(conferenceId, tenantID);
                                                logger.info("Play Music on the Customer channel {} ", val);
                                            } catch (Exception e) {
                                                logger.error("Error in conference setup: {}", e.getMessage(), e);
                                            }

//                        playMusicIVRDTMF
                                            try {
                                                logger.info("Start to Slience on the Customer channel .");
                                                String val = asteriskService.originateSilenceChannel(conferenceId);
                                                logger.info("Slience on the Customer channel {} ", val);
                                            } catch (Exception e) {
                                                logger.error("Error in conference setup for Slience : {}", e.getMessage(), e);
                                            }
                                            Map<String, String> varMap = null;
                                            String queueName = null;
                                            String redisQueue = null;
                                            String callMode = null;
                                            if (channelVarMap != null && channelVarMap.containsKey(callDial.getInboundcallerchannelid())) {
                                                varMap = channelVarMap.get(callDial.getInboundcallerchannelid());
                                                redisQueue = getQueueName(varMap);
                                            }
                                            if (varMap != null) {
                                                queueName = varMap.getOrDefault("queueName", "defaultQueue");
                                                actionId = varMap.getOrDefault("actionId", "defaultAction");
                                                String actionidforUI = varMap.getOrDefault("actionidforUI", "defaultAction");
                                                String strategy = varMap.getOrDefault("strategy", "rrmemory");
                                                String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultId");
                                                String customerNo = varMap.getOrDefault("customerNo", "unknown");
                                                String queueEnterTime = varMap.getOrDefault("now", LocalDateTime.now().toString());

                                                logger.info("HandleCustomerAnswer -> VarMap values: queueName={}, actionIdForUI={}, campaignId={}, strategy={}, callMode={}, callUniqueId={}, customerNo={}, actionID={},queueEnterTime={} ",
                                                        queueName, actionidforUI, "InBound Call"
                                                        , strategy, callMode, callUniqueId, customerNo, actionId, queueEnterTime);
                                                try {
                                                    if (!actionId.equalsIgnoreCase("defaultAction")) {
                                                        queueenter qe = new queueenter(new Object());
                                                        qe.setCustomer(customerNo);
                                                        qe.setActionid(actionId);
                                                        qe.setCalluniqueid(callUniqueId);
                                                        qe.setCampaignname("InBound Call");
                                                        qe.setQueue(queueName);
                                                        qe.setCallmode(callMode);
                                                        qe.setQueueentertime(queueEnterTime);
                                                        qe.setSkillset(queueName);
                                                        qe.setTenantId(getTenantIdbyChannel(callDial.getInboundcallerchannelid()));
                                                        logger.info("Customer {} entering queue {} and queueEnterTime {} ", customerNo, queueName, queueEnterTime);
                                                        asteriskService.queueenterdetails(qe);
                                                    } else {
                                                        logger.warn("Action ID is default for channel: {} on queueenter ", callDial.getInboundcallerchannelid());
                                                    }
                                                } catch (Exception e) {
                                                    logger.error("Error creating queue enter details: {}", e.getMessage(), e);
                                                }
                                            }
                                            if (redisQueue != null) {
                                                try {
                                                    logger.info("updating on the queue metric for Inbound call from customer and in queue now ");
                                                    redisService.updateQueueMetrics(redisQueue, "CUSTOMER", queueName, conferenceTransferService.getQueueCountbySkillSet(queueName, getTenantIdbyChannel(callDial.getInboundcallerchannelid())), getTenantIdbyChannel(callDial.getInboundcallerchannelid()));
                                                } catch (Exception e) {
                                                    logger.error("Error updating Redis queue metrics: {}", e.getMessage(), e);
                                                }
                                            }
                                        } else {
                                            pushQueuetoInbound(callDial.getInboundcallerchannelid(), conferenceId);
                                        }

//                                        try {
//                                            logger.info("Start to Play Music on the Customer InBound channel and TenantId : ." + getTenantIdbyChannel(channel));
//                                            String val = asteriskService.playMusicHoldOnQueue(conferenceId, getTenantIdbyChannel(channel));
//                                            logger.info("Play Music on the Customer channel {} ", val);
//                                        } catch (Exception e) {
//                                            logger.error("Error in conference setup: {}", e.getMessage(), e);
//                                        }


//                                    try {
//                                        logger.info("Start to Slience on the Customer channel .");
//                                        String val = asteriskService.originateSilenceChannel(conferenceId);
//                                        logger.info("Slience on the Customer channel {} ", val);
//                                    } catch (Exception e) {
//                                        logger.error("Error in conference setup for Slience : {}", e.getMessage(), e);
//                                    }
                                    } else {
                                        logger.info("Call is from PJSIP");
                                    }

                                    inboundCallStatus.put(callDial.getInboundcallerchannelid(), "CUSTOMER");
                                    logger.info("On Calling InBound CRM Inserted or Updated");
                                    try {
                                        CompletableFuture.runAsync(() -> {
                                            try {
                                                asteriskService.inboundCRMInsertorUpdate(callDial);
                                                logger.info("InBound CRM Inserted or Updated Successfully");
                                            } catch (Exception e) {
                                                logger.error("Error on updating on the data crm for inbound : ", e.getMessage());
                                            }
                                        }, Executors.newCachedThreadPool());

                                    } catch (Exception e) {
                                        logger.error("Error on updating on the data crm for inbound : ", e.getMessage());
                                    }

//                                    try {

//                                        } catch {
//                                            logger.info("Redis Queue is null for inbound");
//                                        }
                                } else {
                                    logger.info("ConferenceId is null");
                                }


//                            })
//                            .exceptionally(ex -> {
//                                logger.error("Error in conference setup: {}", ex.getMessage(), ex);
//                                return null;
//                            });
                            } catch (IOException | TimeoutException e) {
                                throw new RuntimeException(e);
                            }


//                            CompletableFuture.runAsync(() -> {
//                                try {
//                                    asteriskService.onCallReceived(callDial.getInboundcallerchannelid(), "InBound", messageAgent, callQueue);
//                                } catch (IOException e) {
//                                    throw new RuntimeException(e);
//                                }
//                            }, Executors.newCachedThreadPool());


//                        } else {
//                            logger.info("Call from diff DID Number " + callDial.getExten() + " or : "+callDial.getCalleridnum());
//                        }
                        } catch (Exception e) {
                            logger.error("Error while processing Direct Inbound Call: {}", e.getMessage(), e);
                        }
//                        SkillsetInfo skillsetInfo = getSkillsetForDid(callDial.getInboundDnid());
//
//                        logger.info("SkillsetInfo : {} for this Inbound  DID {} and ext {} ", skillsetInfo.toString(), callDial.getInboundDnid(), callDial.getExten());
//
//                        CompletableFuture.runAsync(() -> {
//                            try {
//                                MessageAgent messageAgent = new MessageAgent();
//                                messageAgent.setTenantId(skillsetInfo.getTenantId());
//                                messageAgent.setStrategy(skillsetInfo.getStrategy());
//                                messageAgent.setType("InBound");
//                                messageAgent.setSkillset(skillsetInfo.getSkillset());
//                                messageAgent.setCampaignId(null);
//                                String val = queueService.pushToQueueAgent(messageAgent);
//                                logger.info("On Call Received Method -> Status from push to queue for one InBound call handled on the queue: {}", val);
//
//
//                            } catch (Exception e) {
//                                logger.info("Error on push to queue for one call handled on the queue {} ", e.getMessage());
//                            }
//                        }, Executors.newCachedThreadPool());

                        logger.info("Processed Direct Inbound Call to connect an agent.");
                    }
                } else if (userEvent instanceof usereventpredictivecall predictiveEvent) {
                    logger.info("Predictive Call Event received: {}", predictiveEvent);
                    logger.info("Details - CustomerNo: {}, Language: {}, EnterInSystem: {}, UniqueId: {}, ActionId: {}", predictiveEvent.getCustomerNo(), predictiveEvent.getLanguage(), predictiveEvent.getEnterInSystem(), predictiveEvent.getUniqueId(), predictiveEvent.getActionId());
                    String variableValue = asteriskService.getChannelVariable(predictiveEvent.getChannel(), "calluid");
                    logger.info("In Predictive Call Retrieved Variable Value: {}", variableValue);
                } else if (userEvent instanceof heineken_ivr) {
                    heineken_ivr callDial = (heineken_ivr) event;
                    logger.info("heineken_ivr Inbound Call Event Invoked: {}", callDial);
                }

            } else if (event instanceof UserEventConnectAgent userEventConnectAgent) {
                logger.info("UserEventConnectAgent : {}" + userEventConnectAgent);
                logger.info("UserEventConnectAgent received. Caller ID: {}", userEventConnectAgent.getCalleridnum());
            } else if (event instanceof VarSetEvent varSetEvent) {

                String channel = varSetEvent.getChannel();

                String variable = varSetEvent.getVariable();
                String value = varSetEvent.getValue();


                logger.info("VarSetEvent received: channel={}, variable={}, value={}", channel, variable, value);
                if (variable.equalsIgnoreCase("DIALEDPEERNAME")
                        && channel.contains("PJSIP") && value != null
                ) {
                    progressiveCallStatus.put(value, channel);
                }

                if (variable.equalsIgnoreCase("actionIdforCallFunction")) {
                    asteriskService.setSupervisorCalldetailsforhangup(value, channel);
                }
                if ("BRIDGEPEER".equalsIgnoreCase(variable)) {
                    logger.info("BridgePeer Variable Value: {} and channel {} ", value, channel);
//                        String conferenceId = conferenceTransferService.getConferenceIdbyCustomerChannel(channel);

                }

                if ("ringall".equalsIgnoreCase(variable)) {
                    logger.info("RingAll Variable Value: {} and channel: {}", value, channel);

                    ringallChannels.compute(value, (key, channelMap) -> {
                        if (channelMap == null) {
                            channelMap = new HashMap<>();
                        }
                        channelMap.putIfAbsent(channel, "InProgress"); // or any status/info
                        return channelMap;
                    });

                    logger.info("✅ Updated RingAll Channel Map: {}", ringallChannels);
                }


                if ("confId".equalsIgnoreCase(variable) || "conferenceId".equalsIgnoreCase(variable)) {
                    logger.info("ConfId Variable Value: {} and channel {} ", value, channel);
                    if (value != null && channel != null) {
                        confChannels.computeIfAbsent(value, k -> new ArrayList<>()).add(channel);
                        logger.info("Local {} ", confChannels.toString());
                    }
                }
                if (value != null && !value.equalsIgnoreCase("null") && !value.isEmpty() && !value.isBlank()) {
                    channelVarMap.computeIfAbsent(channel, k -> new ConcurrentHashMap<>()).put(variable, value);
                } else {
                    logger.info("Variable Value is null {} and value {}", variable, value);
                }


            } else if (event instanceof OriginateResponseEvent responseEvent) {
                logger.info("OriginateResponseEvent received: {}", responseEvent);
                String response = responseEvent.getResponse();
                String channel = responseEvent.getChannel();
                String context = responseEvent.getContext();
                String exten = responseEvent.getExten();
                String reasonCode = String.valueOf(responseEvent.getReason());
                String actionId = responseEvent.getActionId();
                String data = responseEvent.getData();
                String application = responseEvent.getApplication();
                String onExt = responseEvent.getCallerIdNum();

                if (application.equalsIgnoreCase("ChanSpy") && onExt != null) {
                    logger.info("ChanSpy Event Invoked: {} and onExt: {}", responseEvent, onExt);

                    CompletableFuture.runAsync(() -> {
                        try {
                            if (onExt != null && !onExt.trim().isEmpty()) {
                                if (channel != null && !channel.trim().isEmpty()) {
                                    // Automatically create a new list if onExt key is missing
                                    List<String> channelsList = ChanSpyChannelForHangUp.computeIfAbsent(onExt, key -> {
                                        logger.info("🆕 No existing entry for onExt [{}]. Creating new list.", key);
                                        return new ArrayList<>();
                                    });

                                    // Add channel only if not already present
                                    if (!channelsList.contains(channel)) {
                                        channelsList.add(channel);
                                        logger.info("✅ Added channel [{}] to ChanSpyChannelForHangUp for onExt [{}]", channel, onExt);
                                    } else {
                                        logger.info("ℹ️ Channel [{}] already exists for onExt [{}]. Skipping.", channel, onExt);
                                    }
                                } else {
                                    logger.warn("⚠️ Skipped adding null/empty channel for onExt [{}]", onExt);
                                }
                            } else {
                                logger.warn("⚠️ Skipped processing because onExt is null or empty.");
                            }
                        } catch (Exception e) {
                            logger.error("🔥 Error while adding channel [{}] for onExt [{}]: {}", channel, onExt, e.getMessage(), e);
                        }
                    });


//                    if (ChanSpyChannelForHangUp!=null && ChanSpyChannelForHangUp.containsKey(onExt)) {
//                        logger.info("ChanSpy ChannelForHangUp already exists for onExt: {}", onExt);
//
//                        List<String> channelsList = ChanSpyChannelForHangUp.get(onExt);
//
//                        if (channelsList == null) {
//                            // No existing list for this onExt, create new
//                            channelsList = new ArrayList<>();
//                            if (channel != null && !channel.trim().isEmpty()) {
//                                channelsList.add(channel);
//                                logger.info(" Created new list and added channel: {} for onExt: {}", channel, onExt);
//                            } else {
//                                logger.warn(" Skipped adding null/empty channel for new onExt: {}", onExt);
//                            }
//                            ChanSpyChannelForHangUp.put(onExt, channelsList);
//                        } else {
//                            // Existing list found
//                            if (channel != null && !channel.trim().isEmpty() && !channelsList.contains(channel)) {
//                                channelsList.add(channel);
//                                logger.info(" Added channel: {} to existing list for onExt: {}", channel, onExt);
//                            } else if (channelsList.contains(channel)) {
//                                logger.info("Channel: {} already exists for onExt: {}. Skipping.", channel, onExt);
//                            } else {
//                                logger.warn("Skipped adding null/empty channel for existing onExt: {}", onExt);
//                            }
//                        }
//                    }
                }

                logger.info("Originate Response - Channel: {}, Exten: {}, Context: {}, Response: {}, Reason: {} , Action ID : {} ", channel, exten, context, response, reasonCode, actionId);
                if ("Success".equalsIgnoreCase(response)) {
                    logger.info("Originate succeeded for channel: {}", channel);
                } else {
                    logger.info("Originate failed for this channel {} and on this actionId {} , so making as new again ", channel, actionId);
                    asteriskService.originateActionFailed(actionId);
                    logger.warn("Originate failed. Reason: {}", reasonCode);
                }
            } else if (event instanceof BridgeEnterEvent bridgeEnterEvent) {
                logger.info("🔵 Bridge Enter Event: {}", bridgeEnterEvent);
            } else if (event instanceof BridgeLeaveEvent bridgeLeaveEvent) {
                logger.info("🟠 Bridge Leave Event: {}", bridgeLeaveEvent);
            } else if (event instanceof BridgeCreateEvent bridgeCreateEvent) {
                logger.info("🟢 Bridge Create Event: {}", bridgeCreateEvent);
            } else if (event instanceof BridgeDestroyEvent bridgeDestroyEvent) {
                logger.info("🔴 Bridge Destroy Event: {}", bridgeDestroyEvent);
            } else if (event instanceof BridgeMergeEvent bridgeMergeEvent) {
                logger.info("🟣 Bridge Merge Event: {}", bridgeMergeEvent);
            } else if (event instanceof NewStateEvent newStateEvent) {
                logger.info("NewStateEvent received: {}", newStateEvent);
                String channel = newStateEvent.getChannel();

                String stateDesc = newStateEvent.getChannelStateDesc();

                logger.info("📞 Channel [{}] changed state to [{}]", channel, stateDesc);
                if (channel.contains("SIP/172.31.41.141") ||
                        channel.contains("SIP/cognicx-local") ||
                        channel.contains("AudioSocket/3.131.0.51") ||
                        channel.contains("PJSIP/talkai")) {

                    logger.info("Different new Channel: {}", channel);
                    return;
                }
                String status = newStateEvent.getChannelStateDesc();
                callStatus.put(channel, status);

                if (status.equalsIgnoreCase("UP")) {
                    logger.info("newStateEvent Channel is {} and on status {} ", channelStatus, status);
                    channelStatus.put(channel, true);
                }

                conferenceTransferService.storeConferenceGroup(getConferenceIdByChannel(channel), channel, status);
                logger.info("NewStateEvent processing ringing state for channel [{}] with status ", channel, status);
                if (channel.contains("PJSIP")) {
                    logger.info("NewStateEvent processing ringing state for channel [{}] with status [{}]", channel, status);

                    CompletableFuture.runAsync(() -> {
                        try {
                            logger.info("NewStateEvent processing ringing state for channel [{}] with status [{}]", channel, status);
                            handleRingingState(channel, status);
                        } catch (Exception e) {
                            logger.error("Error while processing ringing state for channel [{}] with status [{}]: {}", channel, status, e.getMessage(), e);
                        }
                    }).thenRun(() -> {
                        logger.info("Completed processing ringing state for channel [{}] with status [{}]", channel, status);
                    }).exceptionally(ex -> {
                        logger.error("Async task failed for channel [{}] with status [{}]: {}", channel, status, ex.getMessage(), ex);
                        return null;
                    });
                } else {
                    logger.info("Skipping ringing state processing for non-pjsip channel [{}] with status [{}]", channel, status);
                }

                if (channel.contains("PJSIP") && status.equalsIgnoreCase("RINGING")) {
                    scheduleAfterSeconds(channel, 300);
                } else if (!channel.contains("PJSIP") && channel.contains("SIP")) {
                    scheduleAfterSeconds(channel, 300);
                } else {
                    logger.info("Channel {} is not a PJSIP channel or not ringing", channel);
                }

                logger.info("From new state event channel : {}", channel);
                logger.info("NewStateEvent received: {}", newStateEvent);
                Map<String, String> varMap = channelVarMap.get(channel);
                if (varMap == null) {
                    logger.warn("No varMap found for channel: {}", channel);
                    return;
                }


                String conferenceId = varMap.getOrDefault("conferenceId", "unknown");
                boolean type = varMap.containsKey("ringall");
                if ("unknown".equalsIgnoreCase(conferenceId) || conferenceId.isEmpty()) {
                    logger.warn("Invalid or missing conferenceId for channel: {}", channel);
                    return;
                }
                if (status.equalsIgnoreCase("UP") && type) {
                    try {
                        upsertChannelStatus(conferenceId, channel, "ANSWERED");
                        logger.info("Channel status updated for channel: {} and status: {}", conferenceId, "ANSWERED");
                    } catch (Exception e) {
                        logger.error("Error updating channel status: {}", e.getMessage(), e);
                    }
                } else {
                    logger.info("Channel status not updated for channel: {} and conferenceId : {} and  status: {}", channel, conferenceId, "ANSWERED");
                }


                logger.info("From new state event");
                logger.info("Ringall or not {} and values are {} ", type, varMap);
                if (type) {
                    logger.info("For Ringall , Agent answered the call. Channel: {} and dialstatus {} ", channel, status);
                    hangupOtherChannel(conferenceId);
                } else {
                    logger.info("Not Ringall, Agent on call. Channel: {} and dialStatus {} ", channel, status);
                }


            } else if (event instanceof DialBeginEvent dialBeginEvent) {
                logger.info("DialBeginEvent received: {}", dialBeginEvent);
                String channel = dialBeginEvent.getDestination();
                if (channel.contains("SIP/172.31.41.141") ||
                        channel.contains("SIP/cognicx-local") ||
                        channel.contains("AudioSocket/3.131.0.51") ||
                        channel.contains("PJSIP/talkai")) {

                    logger.info("Different new Channel: {}", channel);
                    return;
                }
                String dialStatus = dialBeginEvent.getDialStatus();
                if (channel.contains("LOCAL")) {
                    logger.info("Skipping LOCAL channel: {}", channel);
                    return;
                }
                if (!channel.contains("AudioSocket") && !channel.contains("PJSIP") && !channel.contains("LOCAL")) {
//                    try {
//                        String status = asteriskService.startRecording(dialBeginEvent, channelVarMap);
//                        logger.info("Call Recording is started for channel: {}", status);
//                    } catch (Exception e) {
//                        logger.error("Error while starting call recording: {} ", e.getMessage());
//                    }


//                    CompletableFuture<String> conferenceFuture = null;
//
//                        try {
//                            logger.info("Customer into conference {} ",channel);
//                            conferenceFuture = conferenceTransferService.originateToConfBridge(channel);
//                            String conferenceId = conferenceFuture.get();
//                            conferenceTransferService.customerDetails(channelVarMap.get(channel), conferenceId);
//                            logger.info("Channel on conference: {}", conferenceId);
//                        } catch (Exception e) {
//                            logger.error("Error creating conference bridge: {}", e.getMessage(), e);
//                        }


                } else {
                    logger.info("AudioSocket DialBeginEvent received: {}", dialBeginEvent);
                }

                if (channel.contains("PJSIP") && channelVarMap != null && channelVarMap.containsKey(channel)) {
                    Map<String, String> varMap = channelVarMap.get(channel);
                    if (varMap == null) {
                        logger.warn("No varMap found for channel: {}", channel);
                        return;
                    }

                    String conferenceId = varMap.getOrDefault("conferenceId", "unknown");
                    if ("unknown".equalsIgnoreCase(conferenceId) || conferenceId.isEmpty()) {
                        logger.warn("Invalid or missing conferenceId for channel: {}", channel);
                        return;
                    }


                    String ringall = varMap.getOrDefault("ringall", "unknown");
                    if (!conferenceTransferService.isConnectorNot(conferenceId) && ringall.equalsIgnoreCase("ringall")) {
                        logger.info("Already agent is connected disconnect the call");
                        asteriskService.hangup(channel);
                        return;
                    }

                    String customerChannel = conferenceTransferService.getCustomerChannel(channel, conferenceId);
                    logger.info("On PJSIP channel: {}, resolved customerChannel: {}", channel, customerChannel);

                    if (customerChannel != null && inboundCallStatus != null && inboundCallStatus.containsKey(customerChannel)) {
                        logger.info("Customer channel found in inboundCallStatus map: {} amd connect with agent {} ", customerChannel, channel);
                        inboundCallStatus.put(customerChannel, "AGENT");
                    } else {
                        logger.info("Customer channel not found in inboundCallStatus map: {}", customerChannel);
                    }


                    Map<String, String> customerVarMap = channelVarMap.get(customerChannel);
                    if (customerVarMap == null) {
                        logger.warn("No varMap found for customer channel: {}", customerChannel);
                        return;
                    }

                    String queueName = customerVarMap.getOrDefault("queueName", "defaultQueue");
                    String actionId = customerVarMap.getOrDefault("actionId", "defaultAction");
                    String campaignId = customerVarMap.getOrDefault("campaignId", "defaultCampaign");
                    String strategy = customerVarMap.getOrDefault("strategy", "defaultStrategy");
                    String campaignName = customerVarMap.getOrDefault("campaignName", "defaultCampaign");
                    String callMode = customerVarMap.getOrDefault("callMode", "defaultMode");
                    String callUniqueId = customerVarMap.getOrDefault("callUniqueId", "defaultId");
                    String customerNo = customerVarMap.getOrDefault("customerNo", "unknown");
                    conferenceId = customerVarMap.getOrDefault("conferenceId", "unknown");

                    try {
                        boolean type = customerVarMap.containsKey("ringall");
//                        if (dialStatus.equalsIgnoreCase("ANSWER")) {

                        logger.info("Ringall or not {} and values are {} ", type, varMap);
                        if (type) {
                            logger.info("For Ringall , Agent answered the call. Channel: {} and dialstatus {} ", channel, dialStatus);
                            hangupOtherChannel(conferenceId);
                        } else {
                            logger.info("Not Ringall, Agent on call. Channel: {} and dialStatus {} ", channel, dialStatus);
                        }
//                        }
                    } catch (Exception e) {
                        logger.error("Error in hangupOtherChannel {}: {}", channel, e.getMessage(), e);
                    }

                    try {
                        if (!"defaultAction".equalsIgnoreCase(actionId)) {
                            dialagent agent = new dialagent(new Object());
                            agent.setCustomer(customerNo);
                            agent.setActionid(actionId);
                            agent.setCalluniqueid(callUniqueId);
                            agent.setQueue(queueName);
                            agent.setCallmode(callMode);
                            agent.setCampaignid(campaignName);
                            agent.setDialstart(LocalDateTime.now().toString());
                            agent.setConnectedagent(channel);
                            agent.setSkillset(queueName);
                            agent.setTenantId(
                                    getTenantIdbyChannel(channel)
                            );

                            logger.info("Dialing agent - Channel: {}, ActionID: {}, Customer: {}", channel, actionId, customerNo);
                            asteriskService.dialagentdetails(agent);
                        } else {
                            logger.info("Invalid or missing actionId for customer channel: {} → actionId: {}", customerChannel, actionId);
                        }
                    } catch (Exception e) {
                        logger.error("Exception while creating dial agent details for channel: {} → {}", channel, e.getMessage(), e);
                    }


                    logger.info("Caller: {}, Destination: {}, DialStatus: {}", dialBeginEvent.getCallerIdNum(), dialBeginEvent.getDestination(), dialBeginEvent.getDialStatus());
                }


                updateCallStatusonMap(channel, dialStatus);
                callStatus.put(channel, dialStatus);
                conferenceTransferService.storeConferenceGroup(getConferenceIdByChannel(channel), channel, dialStatus);

            } else if (event instanceof DialEndEvent dialEndEvent) {

                logger.info("DialEndEvent received: {}", dialEndEvent);

                try {
                    String destination = dialEndEvent.getDestination();
                    String channel = dialEndEvent.getChannel();

                    if (destination != null && !destination.isEmpty()
                            && channel != null && !channel.isEmpty()) {
                        aiCallTransferChannelsMap.put(destination, channel);
                    } else {
                        logger.warn("Null/empty values in dialEndEvent. destination={}, channel={}",
                                destination, channel);
                    }
                } catch (Exception e) {
                    logger.error("Error while putting into aiCallTransferChannelsMap", e);
                }

                String channel = dialEndEvent.getDestination();
                String dialStatus = dialEndEvent.getDialStatus();

                if (channel.contains("SIP/172.31.41.141") ||
                        channel.contains("SIP/cognicx-local") ||
                        channel.contains("AudioSocket/3.131.0.51") ||
                        channel.contains("PJSIP/talkai")) {

                    logger.info("Different new Channel: {}", channel);
                    return;
                }

                try {
                    if (!isAMIChannel(channel)) {
                        logger.warn("Channel [{}] is not an AMI channel. Skipping further processing.", channel);
                        return;
                    }
                } catch (Exception e) {
                    logger.error("❌ Exception while checking AMI channel for [{}]: {}", channel, e.getMessage(), e);
                    return;
                }

                if (dialStatus.equalsIgnoreCase("ANSWER")) {
                    logger.info("dialEndEvent Channel is {} and on status {} and channel {} ", channelStatus, dialStatus, channel);
                    channelStatus.put(channel, true);
                }

                conferenceTransferService.storeConferenceGroup(getConferenceIdByChannel(channel), channel, dialStatus);

                if (!channel.contains("PJSIP") && !channel.contains("LOCAL")) {
                    if (dialStatus.equalsIgnoreCase("ANSWER")) {

                        forWelcome.put(channel, dialEndEvent);
                        logger.info("Customer answered the call on channel: {}. Proceeding to handleCustomerAnswer.", channel);
                        handleCustomerAnswer(channel, dialEndEvent);

                    } else {
                        logger.warn("Call not answered by customer. Dial status: {} on channel: {}", dialStatus, channel);
                    }
                } else {
                    logger.info("Call was answered by agent. DialString: {}. Channel: {} and dial status {} ",
                            dialEndEvent.getDialString(), channel, dialStatus);

                    // If needed, handle agent answer here
                    // handleAgentAnswer(channel, conferenceId);
                }


//                if (!channel.contains("PJSIP") && !channel.contains("LOCAL")
//                && dialStatus.equalsIgnoreCase("ANSWER") && !dialStatus.equalsIgnoreCase("NOANSWER")
//                ) {
//                    handleCustomerAnswer(channel, dialEndEvent);
//                } else {
//                    logger.info("DialString: {}. Call answered by agent on channel: {}",
//                            dialEndEvent.getDialString(), channel);
////                    handleAgentAnswer(channel, conferenceId);
//                }

                if (channel.contains("PJSIP")) {
//                    logger.info("DialEndEvent received: {}", dialEndEvent);
                    String customerChannel = getCustomerChannel(channel);
                    if (customerChannel != null && !customerChannel.isEmpty() && !asteriskService.isChannelActive(customerChannel)) {
                        logger.info("From DialEndEvent Check customer channel: {}", customerChannel);
                        hangUpAgent(customerChannel);
                    } else {
                        logger.info("From DialEndEvent Customer channel is null : " + channel);
                    }
                }
                updateCallStatusonMap(channel, dialStatus);
                callStatus.put(channel, dialStatus);
// Skip processing for AudioSocket channels
                if (channel.contains("AudioSocket")) {
                    logger.info("Skipping AudioSocket channel: {}", channel);
                    return;
                } else {
                    logger.info("Not AudioSocket channel and channel is {} ", channel);
                }


                String campaignType = null;
                String conferenceId = null;
                String transferType = null;
                Map<String, String> varMap = null;
                if (channel != null && channelVarMap != null && channelVarMap.containsKey(channel)) {
                    varMap = channelVarMap.get(channel);
                    if (channel.contains("Local/999@mohinject")) {
                        if (varMap.containsKey("holdChannel")) {
                            logger.info("Hold/UnHold Data Handling for hangup");
                            varMap.put("ChannelId", channel);
                            asteriskService.customerDetails(varMap, varMap.get("confId"));
                        }
                    }
                    campaignType = varMap.getOrDefault("callMode", "unknown");
                    conferenceId = varMap.get("conferenceId");
                    transferType = varMap.get("transferType");
                    if (dialStatus.equalsIgnoreCase("ANSWER") && channel.contains("PJSIP")) {
                        logger.info(
                                "Channel {} and status {} and conferenceId {} ",
                                channel,
                                dialStatus, conferenceId
                        );
                        hangUpCheck.put(conferenceId, channel);
                    }

                    if (conferenceTransferService.getCustomerByConferenceId(conferenceId) == null) {
                        logger.info("Conference ID not found in customer map: {}", conferenceId);
                    }
                    logger.info("Caller: {}, Destination: {}, DialStatus: {}, Campaign Type: {}, Conference ID: {}, Transfer Type : {}",
                            dialEndEvent.getCallerIdNum(), channel, dialStatus, campaignType, conferenceId, transferType);
                } else {
                    logger.info("Channel not found in channelVarMap: {}", channel);
                }

                if (channel.contains("Local")) {
                    logger.info("Skipping LOCAL channel: {}", channel);
                    return;
                } else {
                    logger.info("Not Local channel and channel is {} ", channel);
                }

                logger.info("Processing event - Caller: {}, Destination: {}, DialStatus: {}",
                        dialEndEvent.getCallerIdNum(), channel, dialStatus);

                if (dialStatus.equalsIgnoreCase("ANSWER") && varMap != null && varMap.containsKey("transferType")) {
                    logger.info("Transfer type is ANSWER {} ", channel);
                    String type = varMap.get("transferType");
                    if (type.equalsIgnoreCase("BLIND")) {
                        logger.info("Transfer type is BLIND");
                        String confId = varMap.get("conferenceId");
                        String customerString = conferenceTransferService.getCustomerByConferenceId(confId);
                        asteriskService.unholdChannel(customerString, confId);
                        logger.info("UnHold Channel {} ", customerString);
                    }
                }

                if (dialStatus.equalsIgnoreCase("ANSWER") && varMap != null && varMap.containsKey("ringall")) {
                    try {
                        upsertChannelStatus(conferenceId, channel, "ANSWERED");
                        logger.info("Channel status updated for channel: {} and status: {}", conferenceId, "ANSWERED");
                    } catch (Exception e) {
                        logger.error("Error updating channel status: {}", e.getMessage(), e);
                    }
                } else {
                    logger.info("Channel status not updated for channel: {} and conferenceId : {} and  status: {}", channel, conferenceId, "ANSWERED");
                }


                if (channel.contains("PJSIP") && dialStatus.equalsIgnoreCase("ANSWER")) {
                    logger.info("PJSIP channel answered. Channel: {}", channel);
                    try {

                        String customerChannel = conferenceTransferService.getCustomerChannel(channel, conferenceId);
                        if (!customerChannel.contains("PJSIP")) {
                            // Store queue name before removing from channelVarMap
                            String queueName = null;


                            // Safe retrieval of queue name
                            if (channelVarMap != null) {
                                varMap = channelVarMap.get(customerChannel);
                                if (varMap != null) {
                                    queueName = getQueueName(varMap);
                                }
                            }

                            logger.info("Queue Name {} ", queueName);
                            if (queueName != null) {
                                String response = queueService.removeChannelId(customerChannel, queueName, getTenantIdbyChannel(customerChannel));
                                logger.info("Removed channel from queue {}: {}", queueName, response);
                            } else {
                                logger.info("Could not determine queue name for channel {}, skipping queue removal", customerChannel);
                            }
                        } else {
                            logger.debug("Skipping queue removal for agent channel: {}", customerChannel);
                        }
                    } catch (Exception e) {
                        logger.error("Error in async queue removal for channel of customer {}: {}", channel, e.getMessage(), e);
                    }

                } else {
                    logger.info("Skipping queue removal for channel: {}", channel);
                }

                if (channel.contains("PJSIP") && conferenceId != null) {
                    try {
//                        if (dialStatus.equalsIgnoreCase("ANSWER")) {
                        boolean type = varMap.containsKey("ringall");
                        logger.info("Ringall or not {} and values are {} ", type, varMap);
                        if (type) {
                            logger.info("For Ringall , Agent answered the call. Channel: {} and dialstatus {} ", channel, dialStatus);
                            hangupOtherChannel(conferenceId);
                        } else {
                            logger.info("Not Ringall, Agent on call. Channel: {} and dialStatus {} ", channel, dialStatus);
                        }
//                        }
                    } catch (Exception e) {
                        logger.error("Error in hangupOtherChannel {}: {}", channel, e.getMessage(), e);
                    }
                    boolean isCustomerAvailable = conferenceTransferService.isCustomerAvailable(conferenceId);
                    String customerChannel = conferenceTransferService.getCustomerByConferenceId(conferenceId);
                    if (isCustomerAvailable) {
                        logger.info("Customer is available in conference {}", conferenceId);

                        logger.info("Customer Channel: {}", customerChannel);
                        if (customerChannel != null && !customerChannel.isEmpty() && asteriskService.isChannelActive(customerChannel)) {
                            logger.info("Customer Channel: {}", customerChannel);
                        }
                    } else {
                        logger.info("Customer is not available in conference {} and send a message to sip {}", conferenceId, channel);
//                        asteriskService.sendDisconnectMessageToChannel(channel);
                        if (callStatus.containsKey(channel) && (callStatus.get(channel).equalsIgnoreCase("ANSWER") || callStatus.get(channel).equalsIgnoreCase("UP"))) {
                            logger.info("Agent connect with the customer {} ", channel);
                            asteriskService.sendDisconnectMessageToChannel(channel);
                        } else {
                            logger.info(
                                    "Agent not connect with agent {} ", channel
                            );
                            asteriskService.SendMessageForAgentDisconnect(channel);
                        }

                        asteriskService.hangup(channel);
                        String queueName = null;

                        // Safe retrieval of queue name
                        if (channelVarMap != null) {
                            varMap = channelVarMap.get(customerChannel);
                            if (varMap != null) {
                                queueName = getQueueName(varMap);
                            }
                        }
                        try {
                            logger.info("Remove the customer channel {} from queue {} ", customerChannel, queueName);
                            queueService.removeChannelId(customerChannel, queueName, getTenantIdbyChannel(customerChannel));
                        } catch (Exception e) {
                            logger.error("Error while removing channel from queue: {}", e.getMessage(), e);
                        }
                        logger.info("So hangup the agent {} ", channel);
                        logger.info("Caller {}, Customer Channel {} got rejected or disconnected the call {}, call status {},", dialEndEvent.getCallerIdNum(), channel, dialStatus);
                    }
                } else {
                    logger.info("Not PJSIP channel answered. Channel: {}", channel);
                }

                if (channel.contains("PJSIP") && (dialStatus.equalsIgnoreCase("NOANSWER") || dialStatus.equalsIgnoreCase("BUSY"))) {


                    logger.info("Caller: {}, Destination: {}, DialStatus: {}",
                            dialEndEvent.getCallerIdNum(), channel, dialStatus);
                    logger.info("Caller {} , Agent Channel {} got rejected or disconnected the call {} , call status {} ,", dialEndEvent.getCallerIdNum(), channel, dialStatus);

                    callStatus.put(channel, "NOANSWER");
                    String customerChannel = conferenceTransferService.getCustomerByConferenceId(conferenceId);
//                    if (getRoutingCount(customerChannel,channel)==agentRoutingCount){
//
//                    }

                    CompletableFuture.runAsync(() -> {
                                try {
                                    logger.info("Agent Routing Count of the customer channel {} from agent {} on dialEndEvent", customerChannel, channel);
                                    updateAgentRoutingCount(customerChannel, channel);
                                } catch (Exception e) {
                                    // Extra guard — though updateAgentRoutingCount already has try/catch
                                    logger.error("Exception inside async updateAgentRoutingCount (customerChannel={}, channel={}): {}",
                                            customerChannel, channel, e.toString(), e);
                                }
                            })
                            .orTimeout(10, TimeUnit.SECONDS) // cancel if task doesn’t complete within 10s
                            .exceptionally(ex -> {
                                logger.error("Error in updateAgentRoutingCountAsync (customerChannel={}, channel={}): {}",
                                        customerChannel, channel, ex.toString(), ex);
                                return null; // swallow exception so it won’t bubble up
                            });


//                    agentRoutingCountHandling.computeIfAbsent() // key as customerChannel, and inside map - key as channel (PJSIP/3920-iwoewe) only as 3920 as key, get the key value if null or empty handle 1and if not null or empty any value 1 or 2 increment
                    logger.info("Before Attempting to handle call for channel on  (NOANSWER/BUSY) status from agent : {}", channel);

                    campaignType = varMap.getOrDefault("callMode", "unknown");
                    if ("predictive".equalsIgnoreCase(campaignType) || "inbound".equalsIgnoreCase(campaignType)) {

                        logger.info("Predictive Campaign - Caller: {}, Destination: {}, DialStatus: {}",
                                dialEndEvent.getCallerIdNum(), channel, dialStatus);
                        conferenceId = varMap.getOrDefault("conferenceId", "unknown");


                        //naresh

                        if (dialStatus != null &&
                                (dialStatus.equalsIgnoreCase("NOANSWER") || dialStatus.equalsIgnoreCase("BUSY"))) {

                            logger.info("📞 DialStatus [{}] detected for conferenceId [{}]. Triggering noanswer flow...", dialStatus, conferenceId);

                            try {
                                ringingOrNoAnsweronAgentPlayMusiconCustomer(conferenceId, "noanswer");
                            } catch (Exception e) {
                                logger.error("🚨 Error while handling noanswer flow for conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
                            }

                        } else {
                            logger.debug("ℹ️ DialStatus [{}] does not require noanswer handling.", dialStatus);
                        }

// Execution will continue here *only if hangup wasn't performed*

                        if (customerChannel != null && !customerChannel.isEmpty() && asteriskService.isChannelActive(customerChannel)

//                                && conferenceTransferService.isConnectorNot(conferenceId)
                        ) {
                            logger.info("InBound or Predictive Campaign - Customer Channel: {}", customerChannel);
                            try {

                                if (CallQueueMap != null && CallQueueMap.containsKey(customerChannel) && !asteriskService.isCustomerHangup(customerChannel)) {

                                    if (!alreadyPushforSame.contains(channel)) {
                                        CallQueue callQueue = CallQueueMap.get(customerChannel);
                                        if (callQueue != null) {
                                            logger.info("From Hangup InBound or Predictive Campaign - Call Queue: {}", callQueue);

                                            // Use a shared executor instead of creating a new one each time
                                            CompletableFuture.runAsync(() -> {
                                                try {
                                                    logger.info("From (NOANSWER/BUSY)  Hangup Processing call into queue: {} for agent {} ", callQueue.getQueueName(), channel);
                                                    queueService.pushToQueue(callQueue);
                                                } catch (Exception e) {
                                                    logger.error("Unexpected error in pushToQueue : {}", e.getMessage(), e);
                                                }
                                            });

                                            logger.info("After On call Received method");
                                            logger.info("Customer pushed back to queue successfully.");
                                            alreadyPushforSame.add(channel);
                                        } else {
                                            logger.warn("CallQueue object is null for channel: {}", channel);
                                        }
                                    } else {
                                        logger.info("Already pushed customer to queue for channel: {}", channel);
                                    }
                                } else {
                                    logger.info("Customer has already hung up or channel not in CallQueueMap: {}", channel);
                                }


//                                    if (alreadyPushforSame != null && alreadyPushforSame.contains(channel)) {
//                                        CallQueue callQueue = CallQueueMap.get(customerChannel);
//                                        if (callQueue != null) {
//                                            logger.info("InBound or Predictive Campaign - Call Queue: {}", callQueue);
//                                            if (callQueue != null && !asteriskService.checkCallInQueueorToAgentFlag(callQueue)) {
//                                                CompletableFuture.runAsync(() -> {
//                                                    try {
//                                                        logger.info("Processing call into queue: {}", callQueue.getQueueName());
//                                                        queueService.pushToQueue(callQueue);
//                                                    } catch (Exception e) {
//                                                        logger.error("Unexpected error in pushToQueue : {}", e.getMessage(), e);
//                                                    }
//                                                }, Executors.newCachedThreadPool());
//
//                                                logger.info("After On call Received method");
//                                                logger.info("Customer pushed back to queue successfully.");
//                                            } else {
//                                                logger.info("CallQueue object is null for channel: " + channel);
//                                            }
//                                        } else {
//
//                                        }
//                                    } else {
//
//                                    }
//                                }else{
//
//                                }
                            } catch (Exception e) {
                                logger.error("Error while processing Inbound or predictive campaign: {}", e.getMessage());
                            }
                        } else {
                            logger.info("Some One agent is already connected {} ", channel);
                        }
                    }
                } else {
                    logger.info("Caller: {}, Destination: {}, DialStatus: {}",
                            dialEndEvent.getCallerIdNum(), channel, dialStatus);
                }
                conferenceTransferService.storeConferenceGroup(getConferenceIdByChannel(channel), channel, dialStatus);

// Retrieve campaign type from channel variables


// Handle predictive campaign ringing state
//                if ((dialStatus.contains("RING") || dialStatus.contains("Ring") || "Ringing".equalsIgnoreCase(dialStatus))
//                        && channel != null && channel.contains("PJSIP")
//                        && "predictive".equalsIgnoreCase(campaignType)) {
//
//                    try {
//                        handlePredictiveRingingState(channel);
//                    } catch (Exception e) {
//                        logger.error("Error handling predictive ringing state for channel {}: {}", channel, e.getMessage(), e);
//                    }
//                }

// Handle answer state
                if ("ANSWER".equalsIgnoreCase(dialStatus) && channel != null) {
                    asteriskService.addChannelToTracking(channel);
                    logger.info("DialString: {}. Call answered by agent on channel: {}",
                            dialEndEvent.getDialString(), channel);
                    updateCallStatusonMap(channel, dialStatus);
                    try {
                        if ("predictive".equalsIgnoreCase(campaignType) || "INBOUND".equalsIgnoreCase(campaignType)

                                || campaignType.equalsIgnoreCase("Bargain") || transferType != null
                        ) {
                            if (channel.contains("PJSIP")) {
                                conferenceTransferService.putConferenceId(channel, conferenceId);
                                handlePredictiveAgentAnswer(channel);


                            } else {
                                logger.info("Call is progressive type with campaign: {}", campaignType);
                            }
                        } else {
                            logger.info("Call is other type as : {} or transfer {} ", campaignType, transferType);
                        }
                        // Non-PJSIP channel handling for customer answers

                        if (channel.contains("SIP/172.31.41.141") ||
                                channel.contains("SIP/cognicx-local") ||
                                channel.contains("AudioSocket/3.131.0.51") ||
                                channel.contains("PJSIP/talkai")) {

                            logger.info("Different new Channel: {}", channel);
                            return;
                        }


                    } catch (Exception e) {
                        logger.error("Error handling answer state for channel {}: {}", channel, e.getMessage(), e);
                    }
                }
            } else if (event instanceof DialStateEvent dialStateEvent) {
                logger.info("DialStateEvent received: {}", dialStateEvent);
                logger.info("DialStateEvent received: {}", dialStateEvent);
                logger.info("Caller: {}, Destination: {}, DialStatus: {}", dialStateEvent.getCallerIdNum(), dialStateEvent.getDestChannel(), dialStateEvent.getDialStatus());

                String channel = dialStateEvent.getDestChannel();
                if (channel.contains("SIP/172.31.41.141") ||
                        channel.contains("SIP/cognicx-local") ||
                        channel.contains("AudioSocket/3.131.0.51") ||
                        channel.contains("PJSIP/talkai")) {

                    logger.info("Different new Channel: {}", channel);
                    return;
                }
                try {
                    if (!isAMIChannel(channel)) {
                        logger.warn("Channel [{}] is not an AMI channel. Skipping further processing.", channel);
                        return;
                    }
                } catch (Exception e) {
                    logger.error("❌ Exception while checking AMI channel for [{}]: {}", channel, e.getMessage(), e);
                    return;
                }


                String dialStatus = dialStateEvent.getDialStatus();
                if (channel != null && channel.contains("AudioSocket")) {
                    logger.info("Skipping AudioSocket channel: {}", channel);
                    return;
                }
                conferenceTransferService.storeConferenceGroup(getConferenceIdByChannel(channel), channel, dialStatus);
                String campaignType = null;
                String conferenceId = null;
                String transferType = null;
                Map<String, String> varMap = null;
                if (channel != null && channelVarMap != null && channelVarMap.containsKey(channel)) {
                    varMap = channelVarMap.get(channel);
                    campaignType = varMap.getOrDefault("campaignType", "UNKNOWN");
                    conferenceId = varMap.get("conferenceId");
                    transferType = varMap.get("transferType");
                }

                String customerChannel = conferenceTransferService.getCustomerByConferenceId(conferenceId);

                conferenceTransferService.storeConferenceGroup(getConferenceIdByChannel(channel), channel, dialStatus);
                if ((dialStatus.contains("RING") || dialStatus.contains("Ring") || "RINGING".equalsIgnoreCase(dialStatus))
                        && channel != null && conferenceId != null && (campaignType.equalsIgnoreCase("predictive") ||

                        campaignType.equalsIgnoreCase("INBOUND")
                        || campaignType.equalsIgnoreCase("Bargain") || transferType != null
                )

                ) {

//                    if (campaignType != null && !campaignType.equalsIgnoreCase("Bargain") && !campaignType.equalsIgnoreCase("Transfer") && !campaignType.equalsIgnoreCase("Conference")
//                    ) {
//                        logger.info(" CampaignType [{}] is not 'Bargain' for conferenceId [{}]. Triggering ringing flow...", campaignType, conferenceId);
//
//                        try {
//                            ringingOrNoAnsweronAgentPlayMusiconCustomer(conferenceId, "ringing");
//                        } catch (Exception e) {
//                            logger.error(" Error while handling ringing flow for conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
//                        }
//
//                    } else {
//                        logger.info(" CampaignType [{}] is 'Bargain'. Skipping ringing flow for conferenceId [{}].", campaignType, conferenceId);
//                    }


                    if (campaignType.equalsIgnoreCase("Bargain")) {
                        conferenceTransferService.updatebargainChannelId(channel, conferenceId);
                        logger.info("Bargain Channel {} ", channel);
                    }
                    try {
                        handlePredictiveRingingState(channel, conferenceId);
                    } catch (Exception e) {
                        logger.error("Error handling predictive ringing state for channel {}: {}", channel, e.getMessage(), e);
                    }
                }


            } else if (event instanceof NewExtenEvent newExtenEvent) {
                logger.info("NewExtenEvent received: {}", newExtenEvent);
            } else if (event instanceof DialEvent dialEvent) {
                logger.info("DialEvent received: {}", dialEvent);

//                aiCallTransferChannelsMap.put(dialEvent.getDestination(), dialEvent.getChannel());
                try {
                    String destination = dialEvent.getDestination();
                    String channel = dialEvent.getChannel();

                    if (destination != null && !destination.isEmpty()
                            && channel != null && !channel.isEmpty()) {
                        aiCallTransferChannelsMap.put(destination, channel);
                    } else {
                        logger.warn("Null/empty values in dialEndEvent. destination={}, channel={}",
                                destination, channel);
                    }
                } catch (Exception e) {
                    logger.error("Error while putting into aiCallTransferChannelsMap", e);
                }


                if (dialEvent.getDialStatus() != null) {
                    callStatus.put(dialEvent.getChannel(), dialEvent.getDialStatus());
                } else {
                    logger.warn("Dial status is null for channel '{}', skipping update.", dialEvent.getChannel());
                }
                conferenceTransferService.storeConferenceGroup(getConferenceIdByChannel(dialEvent.getChannel()), dialEvent.getChannel(), dialEvent.getDialStatus());

                logger.info("Caller: {}, Destination: {}, DialStatus: {}", dialEvent.getCallerIdNum(), dialEvent.getDestination(), dialEvent.getDialStatus());
            } else if (event instanceof DeviceStateChangeEvent deviceStateChangeEvent) {
                logger.info("DeviceStateChangeEvent received: {}", deviceStateChangeEvent);
                asteriskService.handleDeviceStateChange(deviceStateChangeEvent);
            } else if (event instanceof ExtensionStatusEvent extensionStatusEvent) {
                logger.info("ExtensionStatusEvent received: {}", extensionStatusEvent);
//                asteriskService.handleExtensionStatus(extensionStatusEvent);
            } else if (event instanceof ConfbridgeStartEvent confbridgeStartEvent) {
                logger.info("Conference started: {} ",
                        confbridgeStartEvent.toString());
            } else if (event instanceof ConfbridgeJoinEvent confbridgeJoinEvent) {
                logger.info("Joined conference {}",
                        confbridgeJoinEvent.toString());


                try {

                    if (confbridgeJoinEvent.getChannel().contains("PJSIP/")) {
                        logger.info("Call Recording is starting for InBound channel: {}", confbridgeJoinEvent.getChannel());
                        String customerChannel = conferenceTransferService.getCustomerByConferenceId(confbridgeJoinEvent.getConference());
                        if (channelVarMap != null && channelVarMap.containsKey(customerChannel)) {
                            Map<String, String> varMap = channelVarMap.get(customerChannel);

                            if (varMap != null && (varMap.containsValue("InBound") || varMap.containsValue("predictive"))) {
                                if (!alreadyUpdated.contains(customerChannel)) {
                                    alreadyUpdated.add(customerChannel);
                                    String status = asteriskService.startRecordingforCustomer(customerChannel, varMap);
                                    logger.info("✅ Call recording started for customer channel [{}]: {}", customerChannel, status);
                                } else {
                                    logger.info("Call Recording already started {} ", customerChannel);
                                }
                            } else {
                                logger.warn("⚠️ Recording not started. Channel [{}] does not have 'InBound' or 'predictive' in varMap: {}",
                                        customerChannel, varMap);
                            }
                        } else {
                            logger.error("❌ channelVarMap is null or does not contain customer channel [{}]", customerChannel);
                        }

                    } else {
                        logger.info("Call Recording is not started it not present in map : {}", confbridgeJoinEvent.getChannel());
                    }
                } catch (Exception e) {
                    logger.info("Call Recording is not started it not present in map : {}", confbridgeJoinEvent.getChannel());
                    logger.error("Error while starting InBound call recording: {} ", e.getMessage());
                }


            } else if (event instanceof ConfbridgeLeaveEvent) {
                ConfbridgeLeaveEvent confbridgeLeaveEvent = (ConfbridgeLeaveEvent) event;
                logger.info("ConfbridgeLeaveEvent received: {}", confbridgeLeaveEvent);
                logger.info("ConfbridgeLeaveEvent received channel : " + confbridgeLeaveEvent.getChannel());

//                logger.info("confbridgeLeaveEvent received channel and sending the leave message to other: " + confbridgeLeaveEvent.getChannel());
//                sendMessage(confbridgeLeaveEvent.getChannel(),confbridgeLeaveEvent.getConference());

//                if (confbridgeLeaveEvent.getChannel().contains("SIP") && !confbridgeLeaveEvent.getChannel().contains("PJSIP")) {
//                    logger.info("On HangupEvent,Checking the customer to hnagup or not , on this conf {} and customer {} ", confbridgeLeaveEvent.getConference(), confbridgeLeaveEvent.getChannel());
//                    handleHangupRequestEvent(confbridgeLeaveEvent.getChannel());
//
//
//                }

                try {
                    if (confbridgeLeaveEvent.getChannel().contains("Local/888@mohinject")) {
                        logger.info("On pushQueue,Checking the customer to hnagup or not , on this conf {} and customer {} ", confbridgeLeaveEvent.getConference(), confbridgeLeaveEvent.getChannel());
                        pushQueue(conferenceTransferService.getCustomerByConferenceId(confbridgeLeaveEvent.getConference()), confbridgeLeaveEvent.getConference());
                    }
                    if (confbridgeLeaveEvent.getChannel().contains("Local/666@mohinject")) {
                        logger.info("On pushQueue for Inbound call ,Checking the customer to hnagup or not , on this conf {} and customer {} ", confbridgeLeaveEvent.getConference(), confbridgeLeaveEvent.getChannel());
                        pushQueuetoInbound(conferenceTransferService.getCustomerByConferenceId(confbridgeLeaveEvent.getConference()), confbridgeLeaveEvent.getConference());
                    }
                } catch (Exception e) {
                    logger.error("Error in conference setup: {}", e.getMessage(), e);
                }

                try {
                    List<String> channelList = confChannels.get(confbridgeLeaveEvent.getConference());
                    if (channelList != null && confbridgeLeaveEvent.getChannel().contains("Local/1000@mohinject")) {
                        boolean removed = channelList.removeIf(channel -> channel.contains("Local/1000@mohinject"));
                        if (removed) {
                            logger.info("Channel '{}' removed from conferenceId '{}'", confbridgeLeaveEvent.getChannel(), confbridgeLeaveEvent.getConference());
                        } else {
                            logger.warn("Channel '{}' not found in conferenceId '{}'", confbridgeLeaveEvent.getChannel(), confbridgeLeaveEvent.getConference());
                        }
                    } else {
                        logger.warn("No channels found for conferenceId '{}'. Nothing to remove.", confbridgeLeaveEvent.getConference());
                    }
                } catch (Exception e) {
                    logger.error("Error while removing channel '{}' from conferenceId '{}': {}", confbridgeLeaveEvent.getChannel(), confbridgeLeaveEvent.getConference(), e.getMessage());
                }
                if (confbridgeLeaveEvent.getChannel().contains("Local/888@conf-play-then-kick")) {
                    logger.info("It Local/888@conf-play-then-kick channel kick all the calls {} ", confbridgeLeaveEvent.getChannel());
                    kickAllParticipants(confbridgeLeaveEvent.getConference());
                }

                if (confbridgeLeaveEvent.getChannel().contains("SIP") && !confbridgeLeaveEvent.getChannel().contains("PJSIP")) {
                    logger.info("Removing the customer channel from queue , when this channel {} remove from conf {} ", confbridgeLeaveEvent.getChannel(), confbridgeLeaveEvent.getConference());
                    removeChannelfromMemoryandQueue(confbridgeLeaveEvent.getConference());
                }


                if (isTransferChannel(confbridgeLeaveEvent.getChannel())

                        && isOnHold(confbridgeLeaveEvent.getChannel(), confbridgeLeaveEvent.getConference())
                ) {
                    logger.info("It Transfer channel check it active or not {} ", confbridgeLeaveEvent.getChannel());
                    conferenceTransferService.checkTransferCallToHangup(confbridgeLeaveEvent.getChannel());
                }

                if (confbridgeLeaveEvent.getChannel().contains("PJSIP") && !conferenceTransferService.isCustomerAvailable(confbridgeLeaveEvent.getConference())) {
                    logger.info("Agent ConfbridgeLeaveEvent received channel : " + confbridgeLeaveEvent.getChannel());
                    asteriskService.hangup(confbridgeLeaveEvent.getChannel());
                }
                if (confbridgeLeaveEvent.getChannel().contains("Local/1000@mohinject")) {
                    if (confChannels.get(confbridgeLeaveEvent.getConference()).contains("Local/1000@dialing")) {
                        logger.info("Customer on dialing  {} and ringing on agent end", confbridgeLeaveEvent.getChannel());
                    }


                    if (confbridgeLeaveEvent.getConference() != null) {
                        logger.info("Conference {} ended", confbridgeLeaveEvent.getConference());
                        String conferenceId = confbridgeLeaveEvent.getConference();
                        String customerChannel = conferenceTransferService.getCustomerByConferenceId(conferenceId);
//                        String status = inboundCallStatus.get(customerChannel);
                        if (conferenceTransferService.isAgentAnswered(confbridgeLeaveEvent.getConference())
                                || hangUpCheck.containsKey(confbridgeLeaveEvent.getConference())
                        ) {
                            logger.info("On Conference {} customer and agent connected", conferenceId);
                        } else {
                            logger.info("On Conference {} customer and agent not connected and customer {} ", conferenceId, customerChannel);
                            asteriskService.hangup(customerChannel);
                            logger.info("HangUp the customer {} timeout on queue {} ", conferenceId);
                        }
                    }
                } else {
                    logger.info(" Agent ConfbridgeLeaveEvent received channel : " + confbridgeLeaveEvent.getChannel());
                }
            } else if (event instanceof BridgeLeaveEvent bridgeLeaveEvent) {
                logger.info("Bridge leave event {} ", bridgeLeaveEvent);
            } else if (event instanceof BridgeEnterEvent bridgeEnterEvent) {
                logger.info("Bridge enter event {} ", bridgeEnterEvent);
            } else if (event instanceof ConfbridgeEndEvent confbridgeEndEvent) {
                logger.info("Conference ended: {}",
                        confbridgeEndEvent.toString());
            } else if (event instanceof HangupEvent hangup) {
                String channel = hangup.getChannel();
                logger.info("HangUpEvent : " + hangup);
                logger.info("HangupEvent: Channel={}, UniqueId={}, Cause={}, CauseTxt={}, CallerIdNum={}, CallerIdName={}, ConnectedLineNum={}, ConnectedLineName={}, Exten={}, Context={}, Privilege={}, Timestamp={}",
                        hangup.getChannel(),
                        hangup.getUniqueId(),
                        hangup.getCause(),
                        hangup.getCauseTxt(),
                        hangup.getCallerIdNum(),
                        hangup.getCallerIdName(),
                        hangup.getConnectedLineNum(),
                        hangup.getConnectedLineName(),
                        hangup.getExten(),
                        hangup.getContext(),
                        hangup.getPrivilege(),
                        hangup.getDateReceived());

                logger.info("Hangup event received for channel: {}", channel);
//                try {
//                    if (channel.contains("SIP") && channel.contains("PJSIP") && isAMIChannel(channel)) {
//                        asteriskService.playDisconnectingMessageOnAgent(getConferenceIdByChannel(channel));
//                    }
//                } catch (Exception e) {
//                    logger.error("Error on playDialingOnCustomer for confID " + getConferenceIdByChannel(channel) + " and Channel " + channel + " error : " + e.getMessage());
//                }


                try {
                    logger.info("Channel hangup try to remove the channel from queue");
                    if (channel != null && (channel.startsWith("SIP/") || channel.startsWith("PJSIP/"))) {
                        removeChannelIdfromQueue(channel);
                    }

                } catch (Exception e) {
                    logger.error("Remove channel from queue channel " + channel + " error : " + e.getMessage());
                }

                if (hangup.getChannel().contains("Audio")) {
                    String audiochannel = aiCallTransferChannelsMap.get(hangup.getChannel());

                    if (audiochannel != null && asteriskService.isTransferToPhysicalAgent(hangup.getChannel())) {
                        logger.info(" Found mapping for Audio channel: {} → {}", hangup.getChannel(), audiochannel);
                        try {

                            attemptAgentDialAsync(audiochannel);
                            logger.info(" Agent dial initiated for channel: {}", audiochannel);
                        } catch (Exception e) {
                            logger.error("Error : {}", e.getMessage(), e);
                        }
                    } else {
                        logger.warn(" No matching channel found in map for hangup event channel: {}", hangup.getChannel());

                        if (audiochannel.contains("talkai")) {
                            logger.info(" Hangup AI agent on channel: {}", audiochannel);
                            conferenceTransferService.hangupAiAgent(audiochannel);
                        } else {
                            logger.info(" Hangup agent on channel: {}", audiochannel);
                        }
                        hangup(audiochannel);
                    }
                } else {
                    logger.info("Hangup event received for channel for checking : {}", hangup.getChannel());
                }

                if (hangup.getChannel().contains("Audio")) {
                    return;
                }

                String conferenceId = getConferenceIdByChannel(channel);
                String tenantId = getTenantIdbyChannel(channel);
                conferenceTransferService.storeConferenceGroup(conferenceId, channel, "Disconnected");
                boolean inQueue = false;
                try {
                    inQueue = confChannels.getOrDefault(conferenceId, Collections.emptyList())
                            .stream()
                            .anyMatch(ch -> ch.startsWith("Local/1000@mohinject"));
                    logger.info("Channel contains or not {} and channels {} in conf {} and is present {} ", channel, confChannels.get(conferenceId), conferenceId, inQueue);

                } catch (Exception e) {
                    logger.error("Error on confChannels remove channel {} and error mesage {} ", channel, e.getMessage());
                }
                if (channel.contains("SIP") && !channel.contains("PJSIP")) {
                    logger.info("📞 [Disconnect] Handling customer disconnect for channel: {}", channel);
                    handleCustomerDisconnect(channel);
                }
//                if (channel != null && (channel.startsWith("SIP/") || channel.startsWith("PJSIP/"))
//                ) {
//                    removeChannelIdfromQueue(channel);
//                    try {
//                        if (conferenceId!=null) {
//                            conferenceTransferService.sendConferenceToSocket(conferenceId, tenantId, channel);
//                        }else{
//                            logger.info("ConfId is null");
//                        }
//                    } catch (Exception e) {
//                        logger.info("❌ Error on the conf Socket details for channel '{}': {}", channel, e.getMessage());
//                    }
//                } else {
//                    logger.info("Skipping non-SIP/PJSIP channel: {}", channel);
//                }


                try {
                    List<String> channelList = confChannels.get(conferenceId);
                    if (channelList != null) {
                        boolean removed = channelList.remove(channel);
                        if (removed) {
                            logger.info("Channel '{}' removed from conferenceId '{}'", channel, conferenceId);
                        } else {
                            logger.warn("Channel '{}' not found in conferenceId '{}'", channel, conferenceId);
                        }
                    } else {
                        logger.warn("No channels found for conferenceId '{}'. Nothing to remove.", conferenceId);
                    }
                } catch (Exception e) {
                    logger.error("Error while removing channel '{}' from conferenceId '{}': {}", channel, conferenceId, e.getMessage(), e);
                }

                logger.info("[Start] Initiating async customer hangup handling for channel: {}", channel);
                if (channel.contains("SIP") &&
                        !channel.contains("PJSIP")
                ) {
//                    alreadyUpdated.add(channel);
                    CompletableFuture.runAsync(() -> {
                        try {
                            logger.info("[Process] Calling processCustomerChannelHangup for channel: {}", channel);
                            processCustomerChannelHangup(channel, hangup);
                            logger.info("[Complete] Customer hangup processing completed for channel: {}", channel);
                        } catch (Exception e) {
                            logger.error("[Error] Failed to process customer channel hangup for '{}': {}", channel, e.getMessage(), e);
                        }
                    }).thenRun(() -> {
                        logger.info("[Post-Hangup] Agent channel '{}' hangup processed — status update may be required.", channel);
                    });


                    kickAllParticipants(conferenceId);
//                    try {
//                        logger.info("On Method call of insertDialplanCallLog");
//                        if (channelVarMap.containsKey(channel)) {
//                            CompletableFuture.runAsync(() -> {
//                                try {
//                                    Map<String, String> dataMap = channelVarMap.get(channel);
//                                    asteriskService.insertDialplanCallLog(dataMap, channel);
//                                } catch (Exception e) {
//                                    logger.error("❌ Async insertDialplanCallLog failed for channel: {} — Error: {}", channel, e.getMessage(), e);
//                                }
//                            });
//                        } else {
//                            logger.warn("⚠️ channelVarMap does not contain key: {}", channel);
//                        }
//                        logger.info("Return from insertDialplanCallLog");
//                    } catch (Exception e) {
//                        logger.error("Error while insertDialplanCallLog {} ", e.getMessage());
//                    }
                    logger.info("Remove from queue the customer  {} ", channel);


                    asyncCleanupChannelAndConference(channel, conferenceId);
//                    removeChannelIdfromQueue(channel);
//                    kickAllParticipants(conferenceId);
//                    clearAllEntriesForChannelOrConfId(conferenceId);
//                    clearAllEntriesForChannelOrConfId(channel);
                }

//                if (channel.contains("SIP")  && !channel.contains("PJSIP")
//                        && !conferenceTransferService.isAgentAnswered(conferenceId)
//                        )  {
//                    logger.info("checking HangUp the customer channel , connected or not with agent {} ", channel);
//                    String actionId = conferenceTransferService.getActionIdbyConfId(conferenceId);
//                    CompletableFuture.runAsync(() -> {
//                        try {
//                            asteriskService.processAbandonedCall(actionId);
//                        } catch (Exception e) {
//                            logger.error("Error while processing abandoned call for actionId: {}", actionId);
//                        }
//                    });
//
//                }

                if (channel.contains("PJSIP")) {
                    logger.info("checking HangUp the supervisor channel {} ", channel);
                    hangupSupervisorChanSpyChannels(channel);
                }

                conferenceTransferService.removeChannelFromGroups(channel, conferenceId);
                conferenceTransferService.removeChannelFromAllGroups(channel);

                logger.info("On HangupEvent , Remove from the memory , for channel {} on conferenceId {} ", channel, conferenceId);
                String customerChannel = conferenceTransferService.getCustomerByConferenceId(conferenceId);

//                if (channel.contains("PJSIP")) {
//                    Map<String, String> varMap;
//                    logger.info("📞 Handling call for agent channel [{}] (NOANSWER/BUSY) on HangUpEvent", channel);
//                    logger.info("🔗 Conference ID: [{}], Customer Channel: [{}]", conferenceId, customerChannel);
//
//                    if (channelVarMap != null && channelVarMap.containsKey(channel)) {
//                        varMap = channelVarMap.get(channel);
////                        CallQueueMap.remove(customerChannel);
//                        logger.info("Remove from queue the customer and from in memory also  {} ", customerChannel);
////                        removeChannelIdfromQueue(customerChannel);
//                        if (varMap != null && (varMap.containsValue("InBound") || varMap.containsValue("predictive"))) {
//                            logger.debug("🔁 Initiating hangup for Customer Channel [{}] (Conference ID: [{}], Agent Channel: [{}])",
//                                    customerChannel, conferenceId, channel);
//                            if (conferenceTransferService.isAllAvailable(conferenceId, channel)) {
//                                logger.info(
//                                        "Before Calling kick all "
//                                );
//                                removeChannelIdfromQueue(customerChannel);
//                                String finalConferenceId2 = conferenceId;
//                                CompletableFuture.runAsync(() -> {
//                                    logger.info(" Kick all channels in conferenceId [{}]", finalConferenceId2);
//                                    kickAllParticipants(finalConferenceId2);
//                                });
//
//                                logger.info("✅ All agent channel cleared for Customer Channel [{}]. Result: {}", customerChannel, "Agent is not Hungup");
//                                List<String> channels = confChannels.get(conferenceId);
//                                if (channels != null && !channels.isEmpty()) {
//                                    String finalConferenceId1 = conferenceId;
//                                    CompletableFuture.runAsync(() -> {
//                                        channels.stream()
//                                                .filter(localchannel -> localchannel.contains("Local"))
//                                                .forEach(localchannel -> {
//                                                    logger.info("🔇 Making queue silent for channel [{}]", localchannel);
//                                                    asteriskService.makeQueueSilent(localchannel, finalConferenceId1, "mute");
//                                                });
//                                    });
//                                } else {
//                                    logger.warn("No channels found or channels list is empty for conferenceId [{}]", conferenceId);
//                                }
//
//
//
//                            } else {
//                                logger.info("✅ Hangup completed for Customer Channel [{}]. Result: {}", customerChannel, "Agent is not Hungup");
//                            }
//                        } else {
//                            logger.warn("⚠️ Hangup skipped. Customer Channel {} or agent Channel [{}] does not have 'InBound' or 'predictive' in varMap: {}",
//                                    customerChannel, channel,varMap);
//                        }
//                    } else {
//                        logger.error("❌ Hangup failed. channelVarMap is null or missing Customer Channel [{}] (Conference ID: [{}], Agent Channel: [{}]).",
//                                customerChannel, conferenceId, channel);
//                    }
//
//                } else {
//                    logger.info("🚫 Skipping hangup. NOT Agent Channel [{}] and hangup event {} .",channel, hangup);
//                }


                if (isTransferChannel(channel)
                        && isOnHold(channel, conferenceId)
                ) {
                    logger.info("It Transfer channel check it active or not {} ", channel);
                    conferenceTransferService.checkTransferCallToHangup(channel);
                }

                String finalConferenceId = conferenceId;
                String finalCustomerChannel = customerChannel;
                CompletableFuture.runAsync(() -> {
                    if (channel.contains("SIP") && !channel.contains("PJSIP")) {
                        logger.info("On HangupEvent,Checking the customer to hnagup or not , on this conf {} and customer {} ", finalConferenceId, finalCustomerChannel);
                        handleHangupRequestEvent(channel);
                    }
                });
                logger.info("On HangupEvent,Checking the customer to hnagup or not , on this conf {} and customer {} ", conferenceId, customerChannel);
                if (conferenceTransferService.areAllAgentChannelsCleared(conferenceId) && !isAnyAgentRingingOnConfId(conferenceId)
                        && channel.contains("PJSIP")
                ) {

                    if (conferenceTransferService.isAgentAnswered(conferenceId)
                            && !inQueue
                    ) {
                        logger.info("On Hangup, no agent connect with the customer so, hangup the customer {} on this conferencce {}", customerChannel, conferenceId);
                        String status = asteriskService.hangup(customerChannel);
                        logger.info("✅ Hangup completed for Customer Channel [{}]. Result: {}", customerChannel, status);
                    } else {
                        logger.info("On Hangup, no agent connect with the customer so, routing again the customer {} on this conferencce {}", customerChannel, conferenceId);
                    }

                } else {
                    logger.info("On Hangup, Agent is still connected with the customer so, do not hangup the customer {} on this conferencce {}", customerChannel, conferenceId);
                }

//
                if (conferenceTransferService.areAllAgentChannelsCleared(conferenceId) && !isAnyAgentRingingOnConfId(conferenceId)) {
                    logger.info("On HangupEvent, no agent connect with the customer so, hangup the customer {} on this conferencce {}", customerChannel, conferenceId);
                    logger.info("🔗 Conference ID: [{}], Customer Channel: [{}]", conferenceId, customerChannel);
//
                    if (channelVarMap != null
                            && channelVarMap.containsKey(customerChannel) && channel.contains("PJSIP")
                            && channelVarMap.get(customerChannel) != null
                            && (channelVarMap.get(customerChannel).containsValue("InBound")
                            || channelVarMap.get(customerChannel).containsValue("predictive"))) {
                        logger.info("🔁 Initiating hangup for Customer Channel [{}] (Conference ID: [{}], Agent Channel: [{}])",
                                customerChannel, conferenceId, channel);

                        if (conferenceTransferService.isAgentAnswered(conferenceId) || hangUpCheck.containsKey(conferenceId)
                                || (channelStatus.containsKey(channel) && channelStatus.get(channel))) {
                            logger.info("On HangupEvent Checking the condition for hangup the customer {} ", conferenceId);
                            String status = "Before hangup";
                            if (!conferenceTransferService.isAlreadyConforTransfer(conferenceId) &&
                                    !inQueue
                            ) {
                                status = asteriskService.hangup(customerChannel);
                                logger.info("✅ HangupEvent completed for Customer Channel [{}]. Result: {}", customerChannel, status);
                            }
                        } else {
                            logger.info("⏭️ Skip hangup: Channel [{}] is not in answered state.", channel);
                        }
                    } else {
//                        String status = asteriskService.hangup(customerChannel);
                        logger.info("✅ not match HangupEvent completed for Customer Channel [{}]. ", customerChannel);
                    }
                }

                if (channel.contains("SIP")) {
                    conferenceTransferService.removeChannelFromAllGroups(channel);
                }

//                asteriskService.sendDisconnectMessageToChannelhangup(channel);


                if (conferenceTransferService.isBargainChannel(channel, conferenceId)) {
                    conferenceTransferService.removeChannelFromAllGroups(channel);
                    logger.info("On HangupEvent Receivied agent channel is a bargain channel  ," + channel);
                    if (conferenceTransferService.isAgentChannel(conferenceId)) {
                        logger.info("On HangupEvent Agent is not yet disconnected");
                    } else {
                        logger.info("On HangupEvent Agent is already disconnected");
                        asteriskService.hangup(conferenceTransferService.getCustomerByConferenceId(conferenceId));
                    }
                    return;
                }

                if (conferenceTransferService.isTransferChannel(channel, conferenceId)) {
                    conferenceTransferService.removeChannelFromAllGroups(channel);
                    logger.info("On HangupEvent Receivied agent channel is a Transfer channel  ," + channel);
                    if (conferenceTransferService.isAgentChannel(conferenceId)) {
                        logger.info("On HangupEvent Agent is not yet disconnected");
                    } else {
                        logger.info("On HangupEvent Agent is already disconnected");
                        asteriskService.hangup(conferenceTransferService.getCustomerByConferenceId(conferenceId));
                    }
                    return;

                }


//                if (conferenceTransferService.isAgentAllHangup(channel,conferenceId)){
//                    logger.info("All agent are hangup, so hangup the customer channel");
//                    String customer = conferenceTransferService.getCustomerByConferenceId(conferenceId);
//                    asteriskService.hangup(customer);
//                    logger.info("HangUp the customer {} there no one in conf {} ", conferenceId);
//                }

                if (conferenceTransferService.areAllAgentChannelsCleared(conferenceId) && !isAnyAgentRingingOnConfId(conferenceId)
                        && channel.contains("PJSIP")
                ) {
                    if (conferenceTransferService.isAgentAnswered(conferenceId)
                            && !inQueue
                    ) {
                        logger.info("On Hangup, no agent connect with the customer so, hangup the customer {} on this conferencce {}", customerChannel, conferenceId);
                        String status = asteriskService.hangup(customerChannel);
                        logger.info("✅ Hangup completed for Customer Channel [{}]. Result: {}", customerChannel, status);
                    } else {
                        logger.info("On Hangup, no agent connect with the customer so, routing again the customer {} on this conferencce {}", customerChannel, conferenceId);
                    }

                } else {
                    logger.info("On Hangup, Agent is still connected with the customer so, do not hangup the customer {} on this conferencce {}", customerChannel, conferenceId);
                }


                if (channel.contains("AudioSocket")) {
                    logger.info("Skipping AudioSocket channel: {}", channel);
                    return;
                }
                if (channel.contains("LOCAL")) {
                    logger.info("Skipping LOCAL channel: {}", channel);
                    return;
                }


                if (channel.contains("PJSIP") && callStatus.containsKey(channel) && callStatus.get(channel).equalsIgnoreCase("RINGING")) {
                    String campaignType = "";
                    conferenceId = "";
                    Map<String, String> varMap = null;
                    if (channel != null && channelVarMap != null && channelVarMap.containsKey(channel)) {
                        varMap = channelVarMap.get(channel);
                        campaignType = varMap.getOrDefault("callMode", "unknown");
                        conferenceId = varMap.get("conferenceId");
                        String transferType = varMap.get("transferType");
                        logger.info("Caller: {}, Destination: {}, cause : {}, Campaign Type: {}, Conference ID: {}",
                                hangup.getCallerIdNum(), channel, hangup.getCause(), campaignType, conferenceId);
                    }
                    logger.info("Caller: {}, Destination: {}",
                            hangup.getCallerIdNum(), channel);
                    logger.info("Caller {} , Agent Channel {} got rejected or disconnected the call {} , status {} ,", hangup.getCallerIdNum(), channel, hangup.getCause());

                    campaignType = varMap.getOrDefault("callMode", "unknown");
                    if ("predictive".equalsIgnoreCase(campaignType) || "inbound".equalsIgnoreCase(campaignType)) {

                        logger.info("Predictive Campaign - Caller: {}, Destination: {}, Cause : {}",
                                hangup.getCallerIdNum(), channel, hangup.getCause());
                        conferenceId = varMap.getOrDefault("conferenceId", "unknown");
                        customerChannel = conferenceTransferService.getCustomerByConferenceId(conferenceId);

                        if (customerChannel != null && !customerChannel.isEmpty() && asteriskService.isChannelActive(customerChannel)

//                                && conferenceTransferService.isConnectorNot(conferenceId)
                        ) {
                            logger.info("InBound or Predictive Campaign - Customer Channel: {}", customerChannel);
                            try {


                                if (CallQueueMap != null && CallQueueMap.containsKey(customerChannel) && !asteriskService.isCustomerHangup(customerChannel)) {

                                    if (!alreadyPushforSame.contains(channel)) {
                                        CallQueue callQueue = CallQueueMap.get(customerChannel);
                                        if (callQueue != null) {
                                            logger.info("From Hangup InBound or Predictive Campaign - Call Queue: {}", callQueue);

                                            // Use a shared executor instead of creating a new one each time
                                            CompletableFuture.runAsync(() -> {
                                                try {
                                                    logger.info("From (RINGING) Hangup Processing call into queue: {}", callQueue.getQueueName());
                                                    queueService.pushToQueue(callQueue);
                                                } catch (Exception e) {
                                                    logger.error("Unexpected error in pushToQueue : {}", e.getMessage(), e);
                                                }
                                            });

                                            logger.info("After On call Received method");
                                            logger.info("Customer pushed back to queue successfully.");
                                            alreadyPushforSame.add(channel);
                                        } else {
                                            logger.warn("CallQueue object is null for channel: {}", channel);
                                        }

                                        String finalCustomerChannel1 = customerChannel;
                                        CompletableFuture.runAsync(() -> {
                                                    try {
                                                        logger.info("Agent Routing Count of the customer channel {} from agent {} on HangupEvent", finalCustomerChannel1, channel);
                                                        updateAgentRoutingCount(finalCustomerChannel1, channel);
                                                    } catch (Exception e) {
                                                        // Extra guard — though updateAgentRoutingCount already has try/catch
                                                        logger.error("Exception inside async updateAgentRoutingCount (customerChannel={}, channel={}): {}",
                                                                finalCustomerChannel1, channel, e.toString(), e);
                                                    }
                                                })
                                                .orTimeout(10, TimeUnit.SECONDS) // cancel if task doesn’t complete within 10s
                                                .exceptionally(ex -> {
                                                    logger.error("Error in updateAgentRoutingCountAsync (customerChannel={}, channel={}): {}",
                                                            finalCustomerChannel1, channel, ex.toString(), ex);
                                                    return null; // swallow exception so it won’t bubble up
                                                });


                                    } else {
                                        logger.info("Already pushed customer to queue for channel: {}", channel);
                                    }
                                } else {
                                    logger.info("Customer has already hung up or channel not in CallQueueMap: {}", channel);
                                }

//                                if (CallQueueMap != null && CallQueueMap.containsKey(customerChannel) && !asteriskService.isCustomerHangup(customerChannel)) {
//
//                                    if (!alreadyPushforSame.contains(channel)) {
//                                        CallQueue callQueue = CallQueueMap.get(customerChannel);
//                                        if (callQueue != null) {
//                                            logger.info("From Hangup InBound or Predictive Campaign - Call Queue: {}", callQueue);
//                                            if (callQueue != null) {
//                                                CompletableFuture.runAsync(() -> {
//                                                    try {
//                                                        logger.info("From (RINGING) Hangup Processing call into queue: {}", callQueue.getQueueName());
//                                                        queueService.pushToQueue(callQueue);
//                                                    } catch (Exception e) {
//                                                        logger.error("Unexpected error in pushToQueue : {}", e.getMessage(), e);
//                                                    }
//                                                }, Executors.newCachedThreadPool());
//
//                                                logger.info("After On call Received method");
//                                                logger.info("Customer pushed back to queue successfully.");
//                                                alreadyPushforSame.add(channel);
//                                            } else {
//                                                logger.info("CallQueue object is null for channel: " + channel);
//                                            }
//                                        } else {
//                                            logger.info("CallQueue object is null for channel: " + channel);
//                                        }
//                                    }else{
//                                        logger.info("From Hangup InBound or Predictive Campaign - Call Queue: {}", CallQueueMap.get(customerChannel));
//                                    }
//                                } else {
//                                    logger.info("Customer is already hangup {} ", channel);
//                                }
                            } catch (Exception e) {
                                logger.error("Error while processing Inbound or predictive campaign: {}", e.getMessage());
                            }
                            logger.info("Pushing to queue for agent disconnected channel {} and call status of agent {} ", channel, hangup.getCause());
                        } else {
                            logger.info("Some One agent is already connected {} ", channel);
                        }
                    }
                }

                if (!channel.contains("PJSIP")) {
                    List<String> agents = getConferenceAgents(channel);
                    if (agents != null && agents.size() > 0) {
                        logger.info("Agent channel got hangup: {} ", channel);
                        for (String agent : agents) {
                            logger.info("Send Message that customer got hangup in conference : {} ", agent);
//                            asteriskService.sendDisconnectMessageToChannel(agent);
                            if (callStatus.containsKey(agent) && (callStatus.get(agent).equalsIgnoreCase("ANSWER") || callStatus.get(agent).equalsIgnoreCase("UP"))) {
                                logger.info("Agent connect with the customer {} ", agent);
                                asteriskService.sendDisconnectMessageToChannel(agent);
                            } else {
                                logger.info(
                                        "Agent not connect with agent {} ", agent
                                );
                                asteriskService.SendMessageForAgentDisconnect(agent);
                            }
                        }
                    }
                }


                if (!channel.contains("PJSIP")) {
                    logger.info("Customer channel got hangup: {}", channel);
                    asteriskService.hangUpCustomer(channel);

                    CompletableFuture.runAsync(() -> {
                        try {
                            logger.info("Processing on hangUpAgent: {}", channel);
                            hangUpAgent(channel);
                        } catch (Exception e) {
                            logger.error("Unexpected error in hangUpAgent : {}", e.getMessage(), e);
                        }
                    }, Executors.newCachedThreadPool());
                }

                if (!channel.contains("PJSIP")) {
                    // Store queue name before removing from channelVarMap
                    String queueName = null;

                    // Safe retrieval of queue name
                    if (channelVarMap != null) {
                        Map<String, String> varMap = channelVarMap.get(channel);
                        if (varMap != null) {
                            queueName = getQueueName(varMap);
                        }
                    }

                    logger.info("Queue Name {} ", queueName);
                    if (queueName != null) {
                        String response = queueService.removeChannelId(channel, queueName, getTenantIdbyChannel(customerChannel));
                        logger.info("Removed channel from queue {}: {}", queueName, response);
                    } else {
                        logger.info("Could not determine queue name for channel {}, skipping queue removal", channel);
                    }
                } else {
                    logger.debug("Skipping queue removal for agent channel: {}", channel);
                }


                try {
                    if (channel.contains("SIP")) {
                        logger.info("Customer channel got hangup: {}", channel);
                        try {
                            String status = asteriskService.stopRecording(channel);
                            logger.info("Call recording stopped for channel: {}", status);
                        } catch (Exception e) {
                            logger.warn("Failed to stop recording for channel {}: {}", channel, e.getMessage());
                        }
                    } else {
                        logger.info("Agent channel got hangup: {}", channel);
                    }
                    if (!channel.contains("PJSIP") && channel.contains("SIP")) {
                        logger.info("Customer channel got hangup: {}", channel);
                        try {
                            conferenceTransferService.customerHangup(channel);
                            logger.info("Try to hangup the agent for this Customer channel got hangup: {}", channel);
                            logger.info("Agent are hangup or not {} ", findAgentorConnectInConferenceId(channel));
                        } catch (Exception e) {
                            logger.error("Error in customer hangup process: {}", channel, e.getMessage(), e);
                        }
                    }


                    if (channel.contains("PJSIP")) {
                        logger.info("Agent channel got hangup: {}", channel);
                        try {
                            conferenceTransferService.agentHangup(channel);
                            logger.info("Try to hangup the agent for this Customer channel got hangup, if customer is not in transfer or conf : {}", channel);
                        } catch (Exception e) {
                            logger.error("Error in agent hangup process: {}", channel, e.getMessage(), e);
                        }
                    }


                } catch (Exception e) {
                    logger.error("Error processing hangup event for channel {}: {}", channel, e.getMessage(), e);
                } finally {
                    cleanupChannelTracking(channel);
                }
                asyncCleanupChannelAndConference(channel, "");

            } else if (event instanceof MixMonitorStartEvent mixMonitorStartEvent) {
                logger.info("Call Started Recording on the customer Channel : " + mixMonitorStartEvent.getChannel());
                logger.info("MixMonitorStartEvent received: {}", mixMonitorStartEvent);
            } else if (event instanceof MixMonitorStopEvent mixMonitorStopEvent) {
                logger.info("Call Stopped Recording on the customer Channel : " + mixMonitorStopEvent.getChannel());
                logger.info("MixMonitorStopEvent received: {}", mixMonitorStopEvent);
            } else if (event instanceof HangupRequestEvent hangupRequestEvent) {
                logger.info("HangupRequestEvent received: {}", hangupRequestEvent);
                String channel = hangupRequestEvent.getChannel();
                if (channel.contains("SIP/172.31.41.141") ||
                        channel.contains("SIP/cognicx-local") ||
                        channel.contains("AudioSocket/3.131.0.51") ||
                        channel.contains("PJSIP/talkai")) {

                    logger.info("Different new Channel: {}", channel);
                    return;
                }
                // Run the entire block asynchronously
                String conferenceId = getConferenceIdByChannel(channel);
                if (channel.contains("SIP") || channel.contains("PJSIP")) {
                    logger.info("Remove from queue the customer  {} ", channel);
                    removeChannelIdfromQueue(channel);
                } else {
                    logger.info("On HangupRequestEvent not SIP channel {} ", hangupRequestEvent.getChannel());
                }


                if (channel.contains("PJSIP")) {
                    logger.info("checking HangUp the supervisor channel {} ", channel);
                    hangupSupervisorChanSpyChannels(channel);
                }
                conferenceTransferService.removeChannelFromGroups(channel, conferenceId);
//                conferenceTransferService.removeChannelFromGroups(channel, conferenceId);
                conferenceTransferService.removeChannelFromAllGroups(channel);
                String customerChannel = conferenceTransferService.getCustomerByConferenceId(conferenceId);
                logger.info("On hangupRequestEvent , Remove from the memory , for channel {} ", channel);
//                if (channel.contains("PJSIP") && hangupRequestEvent.getCause()==0) {
//                    Map<String, String> varMap;
//
//
//                    logger.info("📞 Handling call for agent channel [{}] (NOANSWER/BUSY) on HangupRequestEvent", channel);
//                    logger.info("🔗 Conference ID: [{}], Customer Channel: [{}]", conferenceId, customerChannel);
//
//                    if (channelVarMap != null && channelVarMap.containsKey(customerChannel)) {
//                        varMap = channelVarMap.get(customerChannel);
//
//                        if (varMap != null && (varMap.containsValue("InBound") || varMap.containsValue("predictive"))) {
//                            logger.debug("🔁 Initiating hangup for Customer Channel [{}] (Conference ID: [{}], Agent Channel: [{}])",
//                                    customerChannel, conferenceId, channel);
//
//                            if (conferenceTransferService.isAllAvailable(conferenceId,channel)){
//                                String status = asteriskService.hangup(customerChannel);
//                                logger.info("✅ Hangup completed for Customer Channel [{}]. Result: {}", customerChannel, status);
//                            }else{
//                                logger.info("✅ Hangup completed for Customer Channel [{}]. Result: {}", customerChannel, "Agent is not Hungup");
//                            }
//
//                        } else {
//                            logger.warn("⚠️ Hangup skipped. Customer Channel [{}] does not have 'InBound' or 'predictive' in varMap: {}",
//                                    customerChannel, varMap);
//                        }
//                    } else {
//                        logger.error("❌ Hangup failed. channelVarMap is null or missing Customer Channel [{}] (Conference ID: [{}], Agent Channel: [{}]).",
//                                customerChannel, conferenceId, channel);
//                    }
//
//                } else {
//                    logger.info("🚫 Skipping hangup. Agent Channel [{}] and hangup event {} ", channel,hangupRequestEvent);
//                }

//                if (conferenceTransferService.areAllAgentChannelsCleared(conferenceId)){
//                    logger.info("On HangupRequestEvent, no agent connect with the customer so, hangup the customer {} on this conferencce {}",customerChannel,conferenceId);
//                    String status = asteriskService.hangup(customerChannel);
//                    logger.info("✅ HangupRequestEvent completed for Customer Channel [{}]. Result: {}", customerChannel, status);
//                }

                if (channel.contains("SIP")) {
                    conferenceTransferService.removeChannelFromAllGroups(channel);
                }
                CompletableFuture.runAsync(() -> {
                    if (channel.contains("SIP") && !channel.contains("PJSIP")) {
                        logger.info("On HangupEvent,Checking the customer to hnagup or not , on this conf {} and customer {} ", conferenceId, customerChannel);
                        handleHangupRequestEvent(channel);
                    }
                });
                logger.info("On HangupRequestEvent,Checking the customer to hnagup or not , on this conf {} and customer {} ", conferenceId, customerChannel);
//                if (conferenceTransferService.areAllAgentChannelsCleared(conferenceId) && !isAnyAgentRingingOnConfId(conferenceId)) {
//                    logger.info("On HangupRequestEvent, no agent connect with the customer so, hangup the customer {} on this conferencce {}", customerChannel, conferenceId);
//                    logger.info("🔗 Conference ID: [{}], Customer Channel: [{}]", conferenceId, customerChannel);
////
//                    if (channelVarMap != null
//                            && channelVarMap.containsKey(customerChannel)
//                            && channelVarMap.get(customerChannel) != null
//                            && (channelVarMap.get(customerChannel).containsValue("InBound") && channel.contains("PJSIP")
//                            || channelVarMap.get(customerChannel).containsValue("predictive"))) {
//                        logger.info("🔁 Initiating HangupRequestEvent for Customer Channel [{}] (Conference ID: [{}], Agent Channel: [{}])",
//                                customerChannel, conferenceId, channel);
//
//                        if (conferenceTransferService.isAgentAnswered(conferenceId) || hangUpCheck.containsKey(conferenceId)
//                                || (channelStatus.containsKey(channel) && channelStatus.get(channel))) {
////                        if (conferenceTransferService.isAgentAnswered(conferenceId)) {
//                            logger.info("On HangupRequestEvent Checking the condition for hangup the customer {} ", conferenceId);
//                            String status = "Before hangup";
//                            if (!conferenceTransferService.isAlreadyConforTransfer(conferenceId)) {
//                                status = asteriskService.hangup(customerChannel);
//                                logger.info("✅ HangupRequestEvent completed for Customer Channel [{}]. Result: {}", customerChannel, status);
//                            }
//                        } else {
//                            logger.info("⏭️ Skip hangup: Channel [{}] is not in answered state.", channel);
//                        }
//
//                    } else {
////                        String status = asteriskService.hangup(customerChannel);
//                        logger.info("✅ not HangupRequestEvent completed for Customer Channel [{}]. ", customerChannel);
//                    }
//                }
                if (channel.contains("SIP") && !channel.contains("PJSIP")) {
                    logger.info("Customer channel got hangup: {}", channel);
                    asteriskService.hangUpCustomer(channel);
                }


                if (conferenceTransferService.isBargainChannel(channel, conferenceId)) {
                    conferenceTransferService.removeChannelFromAllGroups(channel);
                    logger.info("Receivied agent channel is a bargain channel  ," + channel);
                    if (conferenceTransferService.isAgentChannel(conferenceId)) {
                        logger.info("Agent is not yet disconnected");
                    } else {
                        logger.info("Agent is already disconnected");
                        asteriskService.hangup(conferenceTransferService.getCustomerByConferenceId(conferenceId));
                    }
                    return;
                }

                if (conferenceTransferService.isTransferChannel(channel, conferenceId)) {
                    conferenceTransferService.removeChannelFromAllGroups(channel);
                    logger.info("Receivied agent channel is a Transfer channel  ," + channel);
                    if (conferenceTransferService.isAgentChannel(conferenceId)) {
                        logger.info("Agent is not yet disconnected");
                    } else {
                        logger.info("Agent is already disconnected");
                        asteriskService.hangup(conferenceTransferService.getCustomerByConferenceId(conferenceId));
                    }
                    return;

                }


//                if (conferenceTransferService.isAgentAllHangup(channel,conferenceId)){
//                    logger.info("All agent are hangup, so hangup the customer channel");
//                    String customer = conferenceTransferService.getCustomerByConferenceId(conferenceId);
//                    asteriskService.hangup(customer);
//                    logger.info("HangUp the customer {} there no one in conf {} ", conferenceId);
//                }


                if (channel != null && inboundCallStatus != null && inboundCallStatus.containsKey(channel)) {
                    String status = inboundCallStatus.get(channel);
                    if ("AGENT".equalsIgnoreCase(status)) {
                        logger.info("Call is Answered by Agent, hangup request received for channel: {}", channel);
                    } else if ("CUSTOMER".equalsIgnoreCase(status)) {

                        Map<String, String> varMap = null;
                        String queueName = null;
                        String redisQueue = null;
                        if (channelVarMap != null && channelVarMap.containsKey(channel)) {
                            varMap = channelVarMap.get(channel);
                            queueName = varMap.get("queueName");
                            redisQueue = getQueueName(varMap);
                        }
                        if (redisQueue != null) {
                            try {
                                logger.info("updating on the queue metric call answer by customer in queue now {} ", redisQueue);
                                redisService.updateQueueMetrics(redisQueue, "CUSTOMER", queueName, conferenceTransferService.getQueueCountbySkillSet(queueName, getTenantIdbyChannel(channel)), getTenantIdbyChannel(channel));
                            } catch (Exception e) {
                                logger.error("Error updating Redis queue metrics: {}", e.getMessage(), e);
                            }
                        } else {
                            logger.info("redisQueue is null for channel: {}", channel);
                        }
                    }
                } else {
                    logger.info("Call is NOT inbound, hangup request received for channel: {}", channel);
                }


            } else if (event instanceof ChannelTalkingStartEvent channelTalkingStartEvent) {
                logger.info("ChannelTalkingStartEvent received: {}", channelTalkingStartEvent);
            } else if (event instanceof ChannelTalkingStopEvent channelTalkingStopEvent) {
                logger.info("ChannelTalkingStopEvent received: {}", channelTalkingStopEvent);
            } else if (event instanceof MusicOnHoldStartEvent mohEvent) {
                logger.info("MusicOnHoldStartEvent received: {}", mohEvent);
            } else if (event instanceof MusicOnHoldStopEvent onHoldStopEvent) {
                logger.info("MusicOnHoldStopEvent received: {}", onHoldStopEvent);
            }

        } catch (
                Exception e) {
            logger.info("Error : " + e);
        }
    }

    private void pushQueuetoInbound(String inboundCallerChannelId, String conferenceId) {
        logger.info("pushQueuetoInbound -> Start to Play Music on the Customer InBound channel and TenantId : ." + inboundCallerChannelId);
        try {
            String tenantId = getTenantIdbyChannel(inboundCallerChannelId);
            logger.info("Start to Play Music on the Customer InBound channel and TenantId : ." + tenantId);
            String val = asteriskService.playMusicHoldOnQueue(conferenceId, tenantId);
            logger.info("Play Music on the Customer channel {} ", val);
        } catch (Exception e) {
            logger.error("Error in conference setup: {}", e.getMessage(), e);
        }

        Map<String, String> varMap = null;
        String queueName = null;
        String redisQueue = null;
        String callMode = null;
        if (channelVarMap != null && channelVarMap.containsKey(inboundCallerChannelId)) {
            varMap = channelVarMap.get(inboundCallerChannelId);
            redisQueue = getQueueName(varMap);
        }
        if (varMap != null) {
            queueName = varMap.getOrDefault("queueName", "defaultQueue");
            String actionId = varMap.getOrDefault("actionId", "defaultAction");
            String actionidforUI = varMap.getOrDefault("actionidforUI", "defaultAction");
            String strategy = varMap.getOrDefault("strategy", "rrmemory");
            String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultId");
            String customerNo = varMap.getOrDefault("customerNo", "unknown");
            String queueEnterTime = varMap.getOrDefault("now", LocalDateTime.now().toString());

            logger.info("HandleCustomerAnswer -> VarMap values: queueName={}, actionIdForUI={}, campaignId={}, strategy={}, callMode={}, callUniqueId={}, customerNo={}, actionID={},queueEnterTime={} ",
                    queueName, actionidforUI, "InBound Call"
                    , strategy, callMode, callUniqueId, customerNo, actionId, queueEnterTime);
            try {
                if (!actionId.equalsIgnoreCase("defaultAction")) {
                    queueenter qe = new queueenter(new Object());
                    qe.setCustomer(customerNo);
                    qe.setActionid(actionId);
                    qe.setCalluniqueid(callUniqueId);
                    qe.setCampaignname("InBound Call");
                    qe.setQueue(queueName);
                    qe.setCallmode(callMode);
                    qe.setQueueentertime(queueEnterTime);
                    qe.setSkillset(queueName);
                    qe.setTenantId(getTenantIdbyChannel(inboundCallerChannelId));
                    logger.info("Customer {} entering queue {} and queueEnterTime {} ", customerNo, queueName, queueEnterTime);
                    asteriskService.queueenterdetails(qe);
                } else {
                    logger.warn("Action ID is default for channel: {} on queueenter ", inboundCallerChannelId);
                }
            } catch (Exception e) {
                logger.error("Error creating queue enter details: {}", e.getMessage(), e);
            }
        }
        if (redisQueue != null) {
            try {
                String tenantId = getTenantIdbyChannel(inboundCallerChannelId);
                logger.info("updating on the queue metric for Inbound call from customer and in queue now ");
                redisService.updateQueueMetrics(redisQueue, "CUSTOMER", queueName, conferenceTransferService.getQueueCountbySkillSet(queueName, tenantId), tenantId);
            } catch (Exception e) {
                logger.error("Error updating Redis queue metrics: {}", e.getMessage(), e);
            }
        }
        String inboundDnidno = null;
        if (inboundCallMap != null && inboundCallMap.containsKey(inboundCallerChannelId)) {
            inboundDnidno = inboundCallMap.get(inboundCallerChannelId).getInboundDnid();

            logger.info("Pushing call to inbound queue. ChannelId={}, ConferenceId={}, InboundDnid={}",
                    inboundCallerChannelId, conferenceId, inboundDnid);
        } else {
            logger.warn("Inbound call not found in inboundCallMap. ChannelId={}, ConferenceId={}",
                    inboundCallerChannelId, conferenceId);
        }
        SkillsetInfo skillsetInfo = getSkillsetForDid(inboundDnidno);
        CompletableFuture.runAsync(() -> {
            try {
                if (CallQueueMap != null && CallQueueMap.containsKey(inboundCallerChannelId)) {
                    CallQueue callQueue = CallQueueMap.get(inboundCallerChannelId);

                    MessageAgent messageAgent = new MessageAgent();
                    messageAgent.setTenantId(skillsetInfo.getTenantId());
                    messageAgent.setStrategy(skillsetInfo.getStrategy());
                    messageAgent.setType("InBound");
                    messageAgent.setSkillset(skillsetInfo.getSkillset());
                    messageAgent.setCampaignId(null);

                    logger.info("Processing inbound call. ChannelId={}, TenantId={}, Skillset={}",
                            inboundCallerChannelId, skillsetInfo.getTenantId(), skillsetInfo.getSkillset());

                    asteriskService.onCallReceived(inboundCallerChannelId, "InBound", messageAgent, callQueue);

                    logger.info("Call processed successfully. ChannelId={}", inboundCallerChannelId);
                } else {
                    logger.warn("CallQueueMap does not contain channelId={} or CallQueueMap is null",
                            inboundCallerChannelId);
                }
            } catch (Exception e) {
                logger.error("Error while processing inbound call. ChannelId={}, Error={}",
                        inboundCallerChannelId, e.getMessage(), e);
            }
        }, Executors.newCachedThreadPool());


//                        } else {
//                            logger.info("Call from diff DID Number " + callDial.getExten() + " or : "+callDial.getCalleridnum());
//                        }


        logger.info("SkillsetInfo : {} for this Inbound  DID {} ", skillsetInfo.toString(), inboundDnid);

        CompletableFuture.runAsync(() -> {
            try {
                MessageAgent messageAgent = new MessageAgent();
                messageAgent.setTenantId(skillsetInfo.getTenantId());
                messageAgent.setStrategy(skillsetInfo.getStrategy());
                messageAgent.setType("InBound");
                messageAgent.setSkillset(skillsetInfo.getSkillset());
                messageAgent.setCampaignId(null);
                String val = queueService.pushToQueueAgent(messageAgent);
                logger.info("On Call Received Method -> Status from push to queue for one InBound call handled on the queue: {}", val);


            } catch (Exception e) {
                logger.info("Error on push to queue for one call handled on the queue {} ", e.getMessage());
            }
        }, Executors.newCachedThreadPool());

        logger.info("Processed Direct Inbound Call to connect an agent.");


    }

    private void dialAIAgent(direct_inbound_call callDial) throws Exception {
        String audioSocketTarget;
        if (callDial != null && callDial.getPort() != null) {
            audioSocketTarget = "AudioSocket/" + aiAudioSocket + callDial.getPort() + "/" + callDial.getCalluuid();

            logger.info("Audio Socket Target: {} this call from Web_UI ", audioSocketTarget);
        } else {
            audioSocketTarget = "AudioSocket/" + aiAudioSocketforDID + "/" + callDial.getCalluuid();
            logger.info("Audio Socket Target: {} this call from DID ", audioSocketTarget);
        }

        String inboundChannel = callDial.getInboundcallerchannelid();
        logger.info("Inbound Channel: {}", inboundChannel);
        logger.info("Call UUID: {}", callDial.getCalluuid());

        logger.info("Audio Socket Target: {}", audioSocketTarget);
        callUuidforInbound.put(inboundChannel, callDial.getCalluuid());
        logger.info("For this channel {}, uuid is upload {} ", inboundChannel, callDial.getCalluuid());
        AgiAction agiAction = new AgiAction();
        agiAction.setChannel(inboundChannel); // example: SIP/1001-00000012
        agiAction.setCommand("EXEC Dial " + audioSocketTarget);
        agiAction.setActionId(callDial.getCalluuid());
        ManagerResponse response = asteriskManagerConnection().sendAction(agiAction);
        logger.info("Response for dialAIAgent: {}", response.toString());
        logger.info("Action ID for dialAIAgent:  {}", callDial.getCalluuid());
        logger.info("Channel for dialAIAgent:  {}", callDial.getInboundcallerchannelid());
    }

    private void removeChannelfromMemoryandQueue(String conference) {
        String customerChannel = conferenceTransferService.getCustomerByConferenceId(conference);
        if (customerChannel != null) {
            removeChannelIdfromQueue(customerChannel);
            CallQueueMap.remove(customerChannel);
            logger.info("Removed the values from removeChannelfromMemoryandQueue customer channel {} and confId {} ", customerChannel, conference);
        } else {
            logger.info("Customer channel is null for conference {} ", conference);
        }
    }

    private boolean isTransferChannel(String channel) {
        logger.info("On Check of tranfer or not {} ", channel);
        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("⚠️ isTransferChannel called with null or empty channel.");
            return false;
        }


        if (!channelVarMap.containsKey(channel)) {
            logger.info("ℹ️ channelVarMap does not contain channel [{}]", channel);
            return false;
        }

        Map<String, String> innerMap = channelVarMap.get(channel);
        if (innerMap == null) {
            logger.warn("⚠️ channelVarMap inner map is null for channel [{}]", channel);
            return false;
        }

        boolean isTransfer = innerMap.containsValue("BLIND") || innerMap.containsValue("ATTEND");

        logger.info("🔍 Channel [{}] isTransfer: {}", channel, isTransfer);

        return isTransfer;
    }

    private boolean isAMICall(String channel) {
        logger.info("On Check of AMI call  or not {} ", channel);
        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("⚠️ isTransferChannel called with null or empty channel.");
            return false;
        }


        if (!channelVarMap.containsKey(channel)) {
            logger.info("ℹ️ channelVarMap does not contain channel [{}]", channel);
            return false;
        }

        Map<String, String> innerMap = channelVarMap.get(channel);
        if (innerMap == null) {
            logger.warn("⚠️ channelVarMap inner map is null for channel [{}]", channel);
            return false;
        }

        boolean isAMI = innerMap.containsKey("confId") || innerMap.containsValue("conferenceId");

        logger.info("🔍 Channel [{}] isTransfer: {}", channel, isAMI);

        return isAMI;
    }


    public List<String> getPjsipChannelsByConferenceId(String conferenceId) {
        logger.info("🔍 Searching for PJSIP channels with conferenceId [{}] in channelVarMap...", conferenceId);

        List<String> matchingPjsipChannels = new ArrayList<>();

        try {
            for (Map.Entry<String, Map<String, String>> entry : channelVarMap.entrySet()) {
                String channelKey = entry.getKey();
                Map<String, String> innerMap = entry.getValue();

                logger.info("🔎 Checking channel [{}] with variables: {}", channelKey, innerMap);

                // Check if inner map contains conferenceId and channel is PJSIP
                if (innerMap != null && innerMap.containsValue(conferenceId) && channelKey.startsWith("PJSIP/")) {
                    logger.info("✅ Found PJSIP channel [{}] belonging to conferenceId [{}]", channelKey, conferenceId);
                    matchingPjsipChannels.add(channelKey);
                }
            }

            logger.info("📋 Total PJSIP channels found for conferenceId [{}]: {}", conferenceId, matchingPjsipChannels.size());
            return matchingPjsipChannels;
        } catch (Exception e) {
            logger.error("❌ Error while fetching PJSIP channels for conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    private boolean isAnyAgentRingingOnConfId(String conferenceId) {
        logger.info("🔍 Checking if any agent is ringing in conference [{}]...", conferenceId);

        try {
            List<String> agents = getPjsipChannelsByConferenceId(conferenceId);
            logger.debug("👥 PJSIP Agents in conference [{}]: {}", conferenceId, agents);

            for (String agentChannel : agents) {
                String status = callStatus.get(agentChannel);

                logger.info("🔎 Checking agent channel [{}] with status [{}]", agentChannel, status);

                if (status != null && (status.toLowerCase().contains("ring") || status.contains("Ring") || status.equalsIgnoreCase("RINGING"))) {
                    logger.info("✅ Agent [{}] is currently in ringing state (status: [{}]) in conference [{}]", agentChannel, status, conferenceId);
                    return true; // Found a ringing agent
                }
            }

            logger.info("❌ No agents are in ringing state in conference [{}]", conferenceId);
            return false; // No ringing agents found
        } catch (Exception e) {
            logger.error("❌ Exception while checking agents for conference [{}]: {}", conferenceId, e.getMessage(), e);
            return false;
        }
    }


    private void hangupSupervisorChanSpyChannels(String channel) {
        logger.info("HangupRequestEvent received for channel check whether a supervisor call or not : {}", channel);
        String ext = null;

        if (channel != null && channel.contains("/")) {
            // Split on "/" first to get the second part
            String[] parts = channel.split("/");
            if (parts.length > 1 && parts[1].contains("-")) {
                // Split on "-" to get the extension before suffix
                ext = parts[1].split("-")[0];
            }
        }

        logger.info("✅ Extracted extension: {}", ext);
        if (ChanSpyChannelForHangUp.containsKey(ext)) {
            List<String> stringList = ChanSpyChannelForHangUp.get(ext);

            if (stringList != null && !stringList.isEmpty()) {
                // Stream: filter out null/empty channels and send disconnect messages
                stringList.stream()
                        .filter(Objects::nonNull) // skip null entries
                        .map(String::trim)        // remove leading/trailing spaces
                        .filter(s -> !s.isEmpty()) // skip empty strings
                        .distinct()                // avoid duplicate channels
                        .forEach(chanSpyChannel -> {
                            asteriskService.sendDisconnectMessageToChannel(chanSpyChannel);
                            logger.info("✅ Sent disconnect message for channel: {}", chanSpyChannel);

                            // Hangup for each channel
                            asteriskService.hangup(chanSpyChannel);
                            logger.info("✅ Hangup invoked for channel: {}", chanSpyChannel);
                        });

            } else {
                logger.warn("⚠️ No channels found in list for ext: {}", ext);
            }
        } else {
            logger.info("ℹ️ No entry found in ChanSpyChannelForHangUp for ext: {}", ext);
        }
    }

    private String sendSipMessage(String channel) {
        logger.info("Sending SIP message for channel: {}", channel);
        if (callStatus != null && callStatus.containsKey(channel) && !callStatus.get(channel).equalsIgnoreCase("ANSWER")
                && !callStatus.get(channel).equalsIgnoreCase("ANSWERED")
                && !callStatus.get(channel).equalsIgnoreCase("UP")
        ) {
            logger.info("Call Status {} ", callStatus.get(channel));
            logger.info("Call Status {} ", callStatus);
            return asteriskService.SendMessageForAgentDisconnect(channel);
        } else {
            logger.info("Call Status {} ", callStatus);
            logger.info("Send message for this channel is ignore it answered {} ", channel);
            return "NO Message Sended";
        }
    }

    public void scheduleAfterSeconds(String channel, int sec) {
        logger.info("Scheduling SIP message after " + sec + " seconds");

        if (channel.contains("PJSIP")) {
            logger.info("Scheduling SIP message for PJSIP channel: {}", channel);
            scheduler.schedule(() -> sendSipMessage(channel), sec, TimeUnit.SECONDS);
        } else {
            logger.info("Customer Channel {} ", channel);
            scheduler.schedule(() -> sendSipMessage(channel), sec, TimeUnit.SECONDS);
        }
    }

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    private String getCustomerChannel(String channel) {
        if (channel.contains("PJSIP")) {
            String conferenceId = null;
            if (channelVarMap != null && channelVarMap.containsKey(channel)) {
                Map<String, String> varMap = channelVarMap.get(channel);
                conferenceId = varMap.get("conferenceId");
            }

            String customerChannel = conferenceTransferService.getCustomerByConferenceId(conferenceId);

            if (asteriskService.isChannelActive(customerChannel)) {
                logger.info("Customer channel is active for agent channel: {}", channel);
                return null;
            }
            if (customerChannel == null) {
                logger.info("Customer channel is null for agent channel: {}", channel);
                return null;
            }
            return customerChannel;
        }
        return null;
    }

    private void hangUpAgent(String channel) {
        if (channel == null || channel.isEmpty()) {
            logger.warn("Channel is null or empty. Skipping hangup.");
            return;
        }

        logger.info("This channel {} got hangup", channel);
        // Case: Non-PJSIP channel
        if (channel.contains("PJSIP")) {
            logger.info("Agent channel {} got hangup", channel);

            if (callStatus.containsKey(channel) && (callStatus.get(channel).equalsIgnoreCase("ANSWER") || callStatus.get(channel).equalsIgnoreCase("UP"))) {
                logger.info("Agent connect with the customer {} ", channel);
                asteriskService.sendDisconnectMessageToChannel(channel);
            } else {
                logger.info(
                        "Agent not connect with agent {} ", channel
                );
                asteriskService.SendMessageForAgentDisconnect(channel);
            }
            logger.info("Sent message that customer disconnected");
            return;
        }

        if (channelVarMap != null && channelVarMap.containsKey(channel)) {
            Map<String, String> varMap = channelVarMap.get(channel);
            String conferenceId = varMap.get("conferenceId");
            String callId = varMap.get("callId");
            logger.info("Conference ID: {} and call ID {} ", conferenceId, callId);
            conferenceTransferService.putConfIdToChannelMap(conferenceId, channel, callId);
            if (conferenceId != null && !conferenceId.isEmpty()) {
                List<String> agents = conferenceTransferService.getAgentByConferenceId(conferenceId);
                logger.info("Agents are conference in it : {}", agents.toString());
                if (agents != null && !agents.isEmpty() && callId != null) {
                    for (String agent : agents) {
                        if (agent != null && !agent.isEmpty() && asteriskService.isChannelActive(agent) && callId != null) {
                            logger.info("Agent channel {} got hangup", agent);
                            String ext = "";
                            String[] parts = channel.split("/");
                            if (parts.length > 1 && parts[1].contains("-")) {
                                ext = parts[1].split("-")[0];
                            } else {
                                ext = null;
                            }
//                            asteriskService.sendAgentDisconnectMessageToChannel(agent, ext, callId);
                            if (callStatus.containsKey(agent) && (callStatus.get(agent).equalsIgnoreCase("ANSWER") || callStatus.get(agent).equalsIgnoreCase("UP"))) {
                                logger.info("Agent connect with the customer {} ", agent);
                                asteriskService.sendDisconnectMessageToChannel(agent);
                            } else {
                                logger.info(
                                        "Agent not connect with agent {} ", agent
                                );
                                asteriskService.SendMessageForAgentDisconnect(agent);
                            }
                            logger.info("Sent message that customer disconnected");
                            if (conferenceTransferService.isCustomerAvailable(conferenceId)) {
                                asteriskService.hangup(agent);
                            }
                        }
                    }
                }
                {
                    logger.info("Fallback: loop through channelVarMap to find agents for the same conferenceId");
                    for (Map.Entry<String, Map<String, String>> entry : channelVarMap.entrySet()) {
                        String ch = entry.getKey();
                        Map<String, String> chVarMap = entry.getValue();
                        logger.info("In Key {} and Value {} ", ch, chVarMap.toString());
                        if (chVarMap != null && conferenceId.equals(chVarMap.get("conferenceId"))) {
                            logger.info("Fallback hangup: Agent channel {} in same conferenceId {}", ch, conferenceId);
                            if (ch.contains("PJSIP")) {
//                                asteriskService.sendDisconnectMessageToChannel(ch);

                                if (callStatus.containsKey(ch) && (callStatus.get(ch).equalsIgnoreCase("ANSWER") || callStatus.get(ch).equalsIgnoreCase("UP"))) {
                                    logger.info("Agent connect with the customer {} ", ch);
                                    asteriskService.sendDisconnectMessageToChannel(ch);
                                } else {
                                    logger.info(
                                            "Agent not connect with agent {} ", ch
                                    );
                                    asteriskService.SendMessageForAgentDisconnect(ch);
                                }
                                logger.info("Sent message that customer disconnected");
                            } else {
                                logger.info("No message that customer channel");
                            }
                            logger.info("In Same conference got disconnected {} ", ch);
                            asteriskService.hangup(ch);
                        }
                    }
                }
            }
        } else {
            logger.info("ChannelVarMap is null or empty. Skipping hangup.");
        }

    }

    public String getCallIDfromChannel(String channel) {
        try {
            if (channel == null || channel.trim().isEmpty()) {
                logger.warn("⚠️ Provided channel is null or empty. Skipping search.");
                return null;
            }
            // Check if channel exists in the map
            if (channelVarMap.containsKey(channel)) {
                Map<String, String> innerMap = channelVarMap.get(channel);

                if (innerMap != null && innerMap.containsKey("conferenceId")) {
                    String callId = innerMap.get("callId");

                    conferenceTransferService.putConfIdToChannelMap(innerMap.get("conferenceId"), channel, callId);
                    logger.info("✅ Found callId [{}] for channel [{}]", callId, channel);
                    return callId;
                } else {
                    logger.warn("⚠️ No callId found for channel [{}] in inner map.", channel);
                }
            } else {
                logger.info("❌ Channel [{}] not found in channelVarMap.", channel);
            }
            return null; // Not found
        } catch (Exception e) {
            logger.error("🔥 Error retrieving callId for channel [{}]: {}", channel, e.getMessage(), e);
            return null;
        }
    }

    private String findAgentorConnectInConferenceId(String channel) {
        logger.info("🔍 Finding agents in conference for customer channel: {}", channel);

        try {
            String conferenceId = conferenceTransferService.getConferenceIdbyCustomerChannel(channel);
            logger.debug("📞 Retrieved Conference ID: {}", conferenceId);

            if (conferenceId != null && !conferenceId.isEmpty()) {
                List<String> agents = conferenceTransferService.getAgentByConferenceId(conferenceId);
                if (agents == null) {
                    agents = new ArrayList<>();
                }

                getListAgentChannelinConf(conferenceId, agents);

                logger.info("Agent are in the conferenceRoom: {}", agents.toString());
                if (!agents.isEmpty()) {
                    for (String agent : agents) {
                        try {
                            logger.info("🔌 Hanging up agent channel: {}", agent);
                            asteriskService.hangup(agent);
                        } catch (Exception e) {
                            logger.error("❌ Failed to hangup agent: {}", agent, e);
                        }
                    }
                    return "✅ Agents disconnected from conference: " + conferenceId + "and agents are : " + agents.toString();
                } else {
                    logger.warn("⚠️ No agents found for conference ID: {}", conferenceId);
                }
            } else {
                logger.warn("❌ Conference ID not found for customer channel: {}", channel);
            }
        } catch (Exception ex) {
            logger.error("❌ Error in findAgentorConnectInConferenceId for channel: {}", channel, ex);
        }

        return null;
    }


    private void getListAgentChannelinConf(String conferenceId, List<String> agents) {
        if (conferenceId == null || conferenceId.isEmpty()) {
            logger.warn("⚠️ Invalid conference ID passed to getListAgentChannelinConf");
            return;
        }

        if (channelVarMap == null || channelVarMap.isEmpty()) {
            logger.warn("⚠️ channelVarMap is null or empty");
            return;
        }

        for (Map.Entry<String, Map<String, String>> entry : channelVarMap.entrySet()) {
            String channelKey = entry.getKey();
            Map<String, String> vars = entry.getValue();

            if (vars != null) {
                String confId = vars.get("conferenceId");
                if (confId != null && conferenceId.equals(confId)) {
                    logger.debug("📎 Matching agent channel found: {} in conference: {}", channelKey, conferenceId);
                    if (!agents.contains(channelKey)) {
                        agents.add(channelKey);
                    }
                }
            }
        }
    }

    private List<String> getConferenceAgents(String channel) {
        List<String> agentsInSameConference = new ArrayList<>();

        // Check if the input channel exists and has a conferenceId
        if (channelVarMap.containsKey(channel) && channelVarMap.get(channel).get("conferenceId") != null) {
            String conferenceId = channelVarMap.get(channel).get("conferenceId");

            // Iterate all entries to find agents with the same conferenceId
            for (Map.Entry<String, Map<String, String>> entry : channelVarMap.entrySet()) {
                Map<String, String> vars = entry.getValue();
                if (vars != null && conferenceId.equals(vars.get("conferenceId"))) {
                    agentsInSameConference.add(entry.getKey()); // add channel name
                }
            }
        }

        return agentsInSameConference;
    }


    private void sendMessageToSipForCustomerDisconnect(String channel) {


        logger.info("Sending message to SIP for customer disconnect to channel: {}", channel);


        if (channel.contains("SIP") && !channel.contains("AudioSocket") && !channel.contains("PJSIP")) {
            String conferenceId = null;
            if (channelVarMap != null) {
                Map<String, String> varMap = channelVarMap.get(channel);
                if (varMap != null) {
                    conferenceId = varMap.get("conferenceId");
                }
                if (conferenceId != null) {
                    List<String> agents = conferenceTransferService.getAgentByConferenceId(conferenceId);
                    if (agents != null && !agents.isEmpty()) {
                        for (String agent : agents) {
                            if (agent != null && !agent.isEmpty()) {
                                if (agent.contains("PJSIP")) {
                                    logger.info("Sending message to SIP for customer disconnect to agent: {}", agent);
                                    if (callStatus.containsKey(agent) && (callStatus.get(agent).equalsIgnoreCase("ANSWER") || callStatus.get(agent).equalsIgnoreCase("UP"))) {
                                        logger.info("Agent connect with the customer {} ", agent);
                                        if (callStatus.containsKey(agent) && (callStatus.get(agent).equalsIgnoreCase("ANSWER") || callStatus.get(agent).equalsIgnoreCase("UP"))) {
                                            logger.info("Agent connect with the customer {} ", agent);
                                            asteriskService.sendDisconnectMessageToChannel(agent);
                                        } else {
                                            logger.info(
                                                    "Agent not connect with agent {} ", agent
                                            );
                                            asteriskService.SendMessageForAgentDisconnect(agent);
                                        }
                                    } else {
                                        logger.info(
                                                "Agent not connect with agent {} ", agent
                                        );
                                        asteriskService.SendMessageForAgentDisconnect(agent);
                                    }
                                    asteriskService.hangup(agent);
                                } else {
                                    List<String> agentChannels = getConferenceAgents(agent);
                                    if (agentChannels != null && !agentChannels.isEmpty()) {
                                        logger.info("Sending message to SIP for customer disconnect to agent: {}", agent);
                                        if (callStatus.containsKey(agent) && (callStatus.get(agent).equalsIgnoreCase("ANSWER") || callStatus.get(agent).equalsIgnoreCase("UP"))) {
                                            logger.info("Agent connect with the customer {} ", agent);


                                            if (callStatus.containsKey(agent) && (callStatus.get(agent).equalsIgnoreCase("ANSWER") || callStatus.get(agent).equalsIgnoreCase("UP"))) {
                                                logger.info("Agent connect with the customer {} ", agent);
                                                asteriskService.sendDisconnectMessageToChannel(agent);
                                            } else {
                                                logger.info(
                                                        "Agent not connect with agent {} ", agent
                                                );
                                                asteriskService.sendDisconnectMessageToChannel(agent);
                                                asteriskService.SendMessageForAgentDisconnect(agent);
                                            }
                                        } else {
                                            logger.info(
                                                    "Agent not connect with agent {} ", agent
                                            );
                                            asteriskService.SendMessageForAgentDisconnect(agent);
                                        }
                                        asteriskService.hangup(agent);
                                    }

                                }
                            } else {
                                logger.info("Agent is null or empty for conferenceId: {}", conferenceId);
                            }
                        }
                    }
                }
            }
        } else {
            logger.info("Channel is AudioSocket or PJSIP, skipping SIP message sending.");
        }
    }

    private void updateCallStatusonMap(String channel, String eventCallStatus) {
        logger.info("Updating Call Status on Map for Channel: {}", channel);

        // Ignore non-SIP/PJSIP channels
        if (eventCallStatus == null && eventCallStatus.isEmpty()) {
            logger.info("Ignoring non-SIP/PJSIP channel: {} and dialStatus is  {} ", channel, eventCallStatus);
            return;
        }

        // Check if channelVarMap contains this channel and has a non-empty actionId
        if (!channelVarMap.containsKey(channel) || channelVarMap.get(channel) == null) {
            logger.warn("No channelVarMap entry found for channel: {}", channel);
            return;
        } else {
            logger.info("✅ channelVarMap entry found for channel [{}]:", channel);
            channelVarMap.get(channel).forEach((key, value) ->
                    logger.info(" Channel {}    → {} = {}", channel, key, value)
            );
        }

        String actionId = channelVarMap.get(channel).get("actionId");

        if (channel.contains("PJSIP")) {
            actionId = channelVarMap.get(channel).get("actionidforHangUp");
        }

        logger.info("ActionId for UI: {}", actionId);
        if (actionId == null || actionId.trim().isEmpty()) {
            logger.warn("No valid actionId found for channel: {}", channel);
            return;
        }
        boolean isAgent = channel.contains("PJSIP");
        CallStatusEvent callStatusEvent = callStatusEventMap.getOrDefault(actionId, new CallStatusEvent());

        if (eventCallStatus.equalsIgnoreCase("ANSWER") && callStatusEvent != null) {

            if (isAgent) {
                callStatusEvent.setAgent(true);
                callStatusEvent.setAgentChannel(channel);
                callStatusEvent.setAgentAnsweredAt(LocalDateTime.now().toString());
            } else {
                callStatusEvent.setCustomer(true);
                callStatusEvent.setCustomerChannel(channel);
                callStatusEvent.setCustomerAnsweredAt(LocalDateTime.now().toString());
            }
        } else {
            callStatusEvent = new CallStatusEvent();
            if (isAgent) {
                callStatusEvent.setAgent(true);
                callStatusEvent.setAgentChannel(channel);
                callStatusEvent.setAgentAnsweredAt(LocalDateTime.now().toString());
                callStatusEvent.setAgentCallStatus(eventCallStatus);
            } else {
                callStatusEvent.setCustomer(true);
                callStatusEvent.setCustomerChannel(channel);
                callStatusEvent.setCustomerAnsweredAt(LocalDateTime.now().toString());
                callStatusEvent.setCustomerCallStatus(eventCallStatus);
            }
        }
        callStatusEventMap.put(actionId, callStatusEvent);
        logger.info("Updated CallStatusEvent for actionId {}: {}", actionId, callStatusEvent.toString());

    }

    private FinalCallStatus updateCallFinalCallStatus(String actionId, String callType) {
        CallStatusEvent event = callStatusEventMap.get(actionId);
        String status = "NO ANSWER";
        String callStartTime = null;

        if (event == null) {
            logger.warn("No CallStatusEvent found for actionId: {}", actionId);
            return new FinalCallStatus(status, null);
        }

        boolean agentAnswered = event.isAgent();
        boolean customerAnswered = event.isCustomer();
        String agentCallStatus = event.getAgentCallStatus();
        String customerCallStatus = event.getCustomerCallStatus();
        String customerChannel = event.getCustomerChannel();
        String agentChannel = event.getAgentChannel();
        String callCustomerAt = event.getCustomerAnsweredAt();
        String callAgentAt = event.getAgentAnsweredAt();

        // Compute call start time based on earliest non-null answer timestamp
        if (callType != null && !callType.equalsIgnoreCase("defaultAction")) {

            if (callType.equalsIgnoreCase("progressive")) {
                if (callAgentAt != null) {
                    callStartTime = callAgentAt;
                }

                if (agentChannel != null && agentAnswered) {
                    String customerChannelforProgressive = conferenceTransferService.getProgressiveCustomerChannel(channelVarMap.get(agentChannel), agentChannel);
                    if (customerChannelforProgressive != null) {
                        status = "ANSWERED";
                    } else {
                        if (callStatus != null && callStatus.containsKey(customerChannelforProgressive)) {

                            status = callStatus.get(customerChannelforProgressive);
                            logger.info("Call Status for Progressive Call: {} and customer channel {} ", status, customerChannelforProgressive);
                            if (status.equalsIgnoreCase("NO ANSWER") || status.equalsIgnoreCase("NOANSWER")) {
                                status = "NO ANSWER";
                            } else if (status.equalsIgnoreCase("BUSY")) {
                                status = "BUSY";
                            } else {
                                status = status;
                            }
                        }
                    }
                } else if (agentChannel != null && !agentAnswered && agentCallStatus != null) {
                    status = agentCallStatus;
                    logger.info("Call Status for Agent status on Call: {} and Agent channel {} ", status, agentChannel);
                    if (status.equalsIgnoreCase("NO ANSWER") || status.equalsIgnoreCase("NOANSWER")) {
                        status = "NO ANSWER";
                    } else if (status.equalsIgnoreCase("BUSY")) {
                        status = "BUSY";
                    } else {
                        status = agentCallStatus;
                    }
                } else {
                    status = "NO ANSWER";
                }
            } else {

                if (callAgentAt != null && callCustomerAt != null) {
                    callStartTime = callAgentAt.compareTo(callCustomerAt) <= 0 ? callAgentAt : callCustomerAt;
                } else if (callAgentAt != null) {
                    callStartTime = callAgentAt;
                } else if (callCustomerAt != null) {
                    callStartTime = callCustomerAt;
                }

                // Call status logic
                if (agentAnswered && customerAnswered) {
                    status = "ANSWERED";
                } else if (!agentAnswered && customerAnswered) {
                    status = "NO ANSWER";
                } else {
                    if (customerChannel != null && customerCallStatus != null) {
                        if (customerCallStatus.equalsIgnoreCase("NO ANSWER") || customerCallStatus.equalsIgnoreCase("NOANSWER")) {
                            status = "NO ANSWER";
                        } else if (customerCallStatus.equalsIgnoreCase("BUSY")) {
                            status = "BUSY";
                        }
                    } else if (agentChannel != null && agentCallStatus != null) {
                        if (agentCallStatus.equalsIgnoreCase("NO ANSWER") || agentCallStatus.equalsIgnoreCase("NOANSWER")) {
                            status = "NO ANSWER";
                        } else if (agentCallStatus.equalsIgnoreCase("BUSY")) {
                            status = "NO ANSWER";
                        }
                    }
                }
            }
        } else {
            logger.info("Call Type is defaultAction");
        }

        logger.info("Final call status for actionId {} set as: {}", actionId, status);
        return new FinalCallStatus(status, callStartTime);
    }


    /**
     * Creates and populates an UpdateAutoCallRequest object from hangup event data
     *
     * @param hangup The hangup event containing call termination details
     * @return Populated UpdateAutoCallRequest object
     *
     */
    private UpdateAutoCallRequest getUpdateCallDetRequest(HangupEvent hangup) {
        String channel = hangup.getChannel();
        String actionId = null;
        String callMode = null;
        String callStartTime = null;

        UpdateAutoCallRequest request = new UpdateAutoCallRequest();

        try {
            // Set hangup details
            if (hangup.getCauseTxt() != null) {
                request.setHanguptext(hangup.getCauseTxt());
            }

            if (hangup.getCause() != null) {
                request.setHangupcode(hangup.getCause().toString());
            }

            // Set channel-specific data from varMap
            if (channelVarMap != null && channelVarMap.containsKey(channel)) {
                Map<String, String> varMap = channelVarMap.get(channel);

                actionId = varMap.getOrDefault("actionId", "defaultAction");
                request.setActionid(actionId);
                logger.info("ActionId for channel {}: {}", channel, actionId);

//                actionId = varMap.getOrDefault("actionidforUI", "defaultAction");
                logger.info("ActionId UI for channel {}: {}", channel, actionId);
                String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultAction");
                String customerNo = varMap.getOrDefault("customerNo", "defaultAction");
                callMode = varMap.getOrDefault("callMode", "defaultAction");
                callStartTime = varMap.getOrDefault("callStartTime", "defaultAction");

                request.setCalluniqueid(callUniqueId);
                request.setPhone(customerNo);

//                try {
//                    String pbx = conferenceTransferService.getPbxWithCustomer(channel);
//                    request.setPbxExtn(pbx);
//                } catch (Exception e) {
//                    logger.warn("Could not get PBX extension for channel {}: {}", channel, e.getMessage());
//                }
            } else {
                logger.warn("No varMap data available for channel: {}", channel);
            }
            FinalCallStatus finalCallStatus = new FinalCallStatus("NO ANSWER", LocalDateTime.now().toString());

            try {
                // Set call timing information if available
                if (actionId != null
                        && !actionId.equalsIgnoreCase("defaultAction")
                        && callStatusEventMap != null
                        && callStatusEventMap.containsKey(actionId)) {

                    logger.info("Final call {} status for actionId {} set as: {}", callMode, actionId);

                    finalCallStatus = updateCallFinalCallStatus(actionId, callMode);

                } else {
                    logger.info("No call status event found for actionId: {}", actionId);
                    finalCallStatus.setCallStartTime(callStartTime);
                    logger.info("{} status for actionId {} set as: {}", callMode, actionId, callStatus.get(channel));
                }

            } catch (Exception e) {
                logger.error("Error while setting final call status for actionId {}: {}", actionId, e.getMessage(), e);
            }


//            FinalCallStatus   finalCallStatus =


            String startTimeStr = finalCallStatus.getCallStartTime();
            LocalDateTime startTime = LocalDateTime.parse(startTimeStr);
            LocalDateTime endTime = LocalDateTime.now();

            // Calculate call duration
            long durationInSeconds = Duration.between(startTime, endTime).getSeconds();

            logger.info("Call duration for channel {}: {} seconds ({})",
                    channel, durationInSeconds, formatDuration(durationInSeconds));

            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

            request.setCallanswer(startTime.format(formatter));
            request.setCallstart(startTime.format(formatter));
            request.setCallend(endTime.format(formatter));
            request.setCallduration(String.valueOf(durationInSeconds));
            request.setDisposition(finalCallStatus.getCallStatus());
            request.setDialstatus(finalCallStatus.getCallStatus());


            request.setCalltalktime(String.valueOf(durationInSeconds));

        } catch (Exception e) {
            logger.error("Error creating update call request for channel {}: {}", channel, e.getMessage(), e);
        }

        return request;
    }

    /**
     * Formats duration in seconds to human-readable format (HH:MM:SS)
     */
    private String formatDuration(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long remainingSeconds = seconds % 60;

        return String.format("%02d:%02d:%02d", hours, minutes, remainingSeconds);
    }

    /**
     * Gets the formatted queue name from channel variables
     *
     * @param channelVars The channel variables map containing queue information
     * @return Formatted queue name or null if no variables available
     */
    private String getQueueName(Map<String, String> channelVars) {
        if (channelVars == null) {
            logger.debug("Channel variables map is null, cannot determine queue name");
            return null;
        }

        try {
            String callMode = channelVars.getOrDefault("callMode", "defaultQueue");
            String queueName = channelVars.getOrDefault("queueName", "defaultQueue");
            String campaignId = channelVars.getOrDefault("campaignId", "");
            String tenantId = channelVars.getOrDefault("tenantId", "");

            // Determine the channel type based on campaign ID
            String channelType;
            if (campaignId == null || campaignId.isEmpty() || !campaignId.contains("_") || "null".equalsIgnoreCase(campaignId)
                    && callMode.equalsIgnoreCase("Inbound")
            ) {
                return "TenantId_" + tenantId + "_CBM_" + "Voice" + "_" + "Inbound" + "_" + queueName + "_durable";
//                return "CBM_" + "Voice" + "_" + "InBound" + "_" + queueName + "_durable";
            } else {
                channelType = "Voice_" + campaignId;
            }

            // Create the formatted queue name
            return getQueueNameCreate(channelType, "OutBound", queueName, tenantId);
        } catch (Exception e) {
            logger.error("Error getting queue name from channel variables: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Creates a formatted queue name using the specified parameters
     *
     * @param channel     The channel type identifier
     * @param routingType The routing type (inbound/outbound)
     * @param queueSubName The queue sub-name or skill name
     * @param tenantId    The tenant ID (can be null)
     * @return Formatted queue name string
     */
    public String getQueueNameCreate(String channel, String routingType, String queueSubName, String tenantId) {
        return "TenantId_" + tenantId + "_CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
//        return "CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
    }
//    private String getQueueName(Map<String, String> stringStringMap) {
//        Map<String, String> varMap = stringStringMap;
//        String queueName;
//        String actionId;
//        if (varMap != null) {
//            queueName = varMap.getOrDefault("queueName", "defaultQueue");
//            actionId = varMap.getOrDefault("actionId", "defaultAction");
//            String campaignId = varMap.getOrDefault("campaignId", "defaultAction");
//            String strategy = varMap.getOrDefault("strategy", "defaultAction");
//
//            if (campaignId == null || campaignId.isEmpty() || campaignId.equalsIgnoreCase("null")) {
//                queueName = getQueueNameCreate("Voice", "OutBound", queueName, null);
//            } else {
//                queueName = getQueueNameCreate("Voice_" + campaignId, "OutBound", queueName, null);
//            }
//            return queueName;
//        } else {
//            return null;
//        }
//    }
//
//    public String getQueueNameCreate(String channel, String routingType, String queueSubName, String tenantId) {
//        return "CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
//    }


    @Override
    public void onNewAsteriskChannel(AsteriskChannel channel) {
        logger.info("New Asterisk Channel : " + channel.toString());
    }

    @Override
    public void onNewMeetMeUser(MeetMeUser user) {

    }

    @Override
    public void onNewAgent(AsteriskAgent agent) {

    }

    @Override
    public void onNewQueueEntry(AsteriskQueueEntry entry) {

    }


    /**
     * Handles the predictive campaign ringing state for an agent channel
     */
    private void handlePredictiveRingingState(String agentChannel, String conferenceId) {

        logger.info("On Agent Ringing Into bridge into the conference {} and channel {} ", conferenceId, agentChannel);

        String transferType = null;
        String type = null;
        if (channelVarMap != null && channelVarMap.containsKey(agentChannel)) {
            Map<String, String> varMapAgent = channelVarMap.get(agentChannel);
            conferenceId = varMapAgent.get("conferenceId");
            transferType = varMapAgent.get("transferType");
            type = varMapAgent.get("callMode");
        }

        String customerChannel = conferenceTransferService.getCustomerChannel(conferenceId);
        if (customerChannel == null && !type.equalsIgnoreCase("Bargain")) {
            logger.info("Customer channel is null for agent channel: {}", agentChannel);
            return;
        }


//        String conferenceId = null;
//        if (customerChannel != null) {
//            try {
//                conferenceId = conferenceTransferService.originateToConfBridge(customerChannel);
//                conferenceTransferService.customerDetails(channelVarMap.get(customerChannel), conferenceId);
//                logger.info("Channel on conference: {}", conferenceId);
//            } catch (Exception e) {
//                logger.error("Error creating conference bridge: {}", e.getMessage(), e);
//            }
//        }


        try {
            logger.info("Agent channel on to conference on handlePredictiveRingingState : " + agentChannel);
            type = transferType != null && !transferType.trim().isEmpty() ? transferType.trim() : type;
            logger.info("Agent channel on to conference handlePredictiveAgentAnswer type : {} ", type);
            conferenceTransferService.bridgeIntoConf(agentChannel, conferenceId, type)
                    .thenAccept(result -> {
                        logger.info("Bridge result: {}", result);

                    });
        } catch (IOException e) {
            logger.error("Error bridging agent into conference {}: {}", conferenceId, e.getMessage(), e);
        } catch (TimeoutException e) {
            logger.error("Error bridging agent into conference {}: {}", conferenceId, e.getMessage(), e);
        }
    }

    /**
     * Handles agent answer in predictive campaign
     */
    private void handlePredictiveAgentAnswer(String agentChannel) {

        logger.info("On Agent Answer into bridge into the conference : {}", agentChannel);
        try {
            CompletableFuture.runAsync(() -> {
                String conferenceId = null;
                String transferType = null;
                String type = null;
                if (channelVarMap != null && channelVarMap.containsKey(agentChannel)) {
                    Map<String, String> varMap = channelVarMap.get(agentChannel);
                    conferenceId = varMap.get("conferenceId");
                    transferType = varMap.get("transferType");
                    type = varMap.get("callMode");

                }


                logger.warn("Conference ID {} and transfer type {} for agent channel: {}", conferenceId, transferType, agentChannel);


                try {
                    logger.info(" Agent channel on to conference handlePredictiveAgentAnswer : " + agentChannel);
                    type = transferType != null && !transferType.trim().isEmpty() ? transferType.trim() : type;
                    logger.info("Agent channel on to conference handlePredictiveAgentAnswer type : {} ", type);
                    hangUpCheck.put(conferenceId, agentChannel);
                    conferenceTransferService.bridgeIntoConf(agentChannel, conferenceId, type)
                            .thenAccept(result -> {
                                logger.info("Bridge result: {}", result);

                                // Do something with the result
                            });
                } catch (IOException e) {
                    logger.error("Error bridging agent into conference {}: {}", conferenceId, e.getMessage(), e);
                } catch (TimeoutException e) {
                    logger.error("Error bridging agent into conference {}: {}", conferenceId, e.getMessage(), e);
                } finally {
                    logger.info("Conference bridge created - Room: {}, Agent Channel: {}, Bridged: {}",
                            conferenceId, agentChannel, "true");
                }


                if (confChannels != null && confChannels.containsKey(conferenceId)) {
                    List<String> channels = confChannels.get(conferenceId);
                    if (channels != null && !channels.isEmpty()) {
                        logger.info("List of channels {}  ", channels.toString());
                        stopMusicOnChannelsParallel(channels);
                    } else {
                        logger.warn("No channels found for conferenceId: {}", conferenceId);
                    }


//                    startRecordingforCustomer

                }
//                CompletableFuture<String> bridgeFuture;
//                try {
//                    bridgeFuture = conferenceTransferService.bridgeIntoConf(agentChannel, conferenceId, transferType);
//                    String bridged = bridgeFuture.get();
//                    logger.info("Conference bridge created - Room: {}, Agent Channel: {}, Bridged: {}",
//                            conferenceId, agentChannel, bridged);
//                } catch (IOException e) {
//                    logger.error("Error bridging agent into conference {}: {}", conferenceId, e.getMessage(), e);
//                } catch (Exception e) {
//                    logger.error("Unexpected error in conference bridging: {}", e.getMessage(), e);
//                }
            }, Executors.newCachedThreadPool());

            String conferenceId = null;
            if (channelVarMap != null && channelVarMap.containsKey(agentChannel)) {
                Map<String, String> varMap = channelVarMap.get(agentChannel);
                conferenceId = varMap.get("conferenceId");
            }

            // Handle agent connection
            String customerChannel = conferenceTransferService.getCustomerChannel(agentChannel, conferenceId);

            if (customerChannel == null) {
                logger.info("Customer channel is null for agent channel: {}", agentChannel);
                return;
            }

            if (channelVarMap == null || !channelVarMap.containsKey(customerChannel)) {
                logger.warn("No VarSet data found for customer channel: {}", customerChannel);
                return;
            }

            Map<String, String> varMap = channelVarMap.get(customerChannel);
            String queueName = varMap.getOrDefault("queueName", "defaultQueue");
            String actionId = varMap.getOrDefault("actionId", "defaultAction");
            String campaignId = varMap.getOrDefault("campaignId", "defaultCampaign");
            String strategy = varMap.getOrDefault("strategy", "defaultStrategy");
            String campaignName = varMap.getOrDefault("campaignName", "defaultCampaign");
            String callMode = varMap.getOrDefault("callMode", "defaultMode");
            String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultId");
            String customerNo = varMap.getOrDefault("customerNo", "unknown");

            try {
                Map<String, String> varMapAgent = channelVarMap.get(agentChannel);

                String redisQueue = getQueueName(varMap);
                logger.info("Redis queue name: {} and by agent {} and queue name {} and callMode {} ", redisQueue, agentChannel, queueName, callMode);
                if (varMapAgent != null) {
                    callMode = varMap.getOrDefault("callMode", null);
                    logger.info("Redis queue name: {} and by agent {} and queue name {} and agent callMode {} ", redisQueue, agentChannel, queueName, callMode);
                    if (callMode != null && (callMode.equalsIgnoreCase("INBOUND") || callMode.equalsIgnoreCase("Predictive")) && redisQueue != null && !redisQueue.isEmpty()) {
                        logger.info("Redis queue name: {} and by agent {} and queue name {} and agent callMode {} ", redisQueue, agentChannel, queueName, callMode);
                        if (redisQueue != null) {
                            redisService.updateQueueMetrics(redisQueue, "AGENT", queueName, conferenceTransferService.getQueueCountbySkillSet(queueName, getTenantIdbyChannel(customerChannel)), getTenantIdbyChannel(customerChannel));
                        } else {
                            logger.info("Redis queue is null for customer channel: {}", customerChannel);
                        }
                    } else {
                        logger.info("Redis queue is null or agent callMode {} is differecne for agent channel: {}", callMode, agentChannel);
                    }
                } else {
                    logger.info("Agent Channel details ine not here");
                }

                if (actionId != null && !actionId.isEmpty() && !actionId.equalsIgnoreCase("defaultAction")) {
                    connectagent connect = new connectagent(new Object());
                    connect.setCustomer(customerNo);
                    connect.setActionid(actionId);
                    connect.setCalluniqueid(callUniqueId);
                    connect.setQueue(queueName);
                    connect.setCallmode(callMode);
                    connect.setCampaignid(campaignId);
                    connect.setCallconnect(LocalDateTime.now().toString());
                    connect.setConnectedagent(agentChannel);
                    connect.setSkillset(queueName);
                    connect.setTenantId(getTenantIdbyChannel(customerChannel));
                    String actionID = extractActionId(actionId);
                    logger.info("Agent connected for customer channel: {} on connectagent ", customerChannel);
//                    asteriskService.updateCallStatus(agentChannel, "ANSWERED", actionID);
                    asteriskService.connectagentdetails(connect);


                    if (customerChannel != null) {
                        logger.info("Agent answered the customer call on this channel {}", customerChannel);
                        channelStatus.put(customerChannel, true);
                    }
                } else {
                    logger.info("ActionId is null or empty. on  connectagent.");
                }
            } catch (Exception e) {
                logger.error("Error handling agent connection: {}", e.getMessage(), e);
            }
        } catch (Exception e) {
            logger.error("Error in predictive agent answer handling: {}", e.getMessage(), e);
        }
    }

    /**
     * Handles customer answer in outbound campaigns
     */
    private void handleCustomerAnswer(String customerChannel, DialEndEvent dialEndEvent) {
        logger.info("DialString is null or empty. Processing customer answer on channel: {}", customerChannel);
//

        try {

//            CompletableFuture.runAsync(() -> {


            if (customerChannel != null && !customerChannel.contains("PJSIP") && !customerChannel.contains("Local")) {

                logger.info("Customer Into Conference : handleCustomerAnswer {}", customerChannel);
                try {
                    String conferenceId = conferenceTransferService.originateToConfBridge(customerChannel);
                    if (conferenceId != null) {
                        logger.info("ConferenceId: {}", conferenceId);
                        conferenceTransferService.customerDetails(channelVarMap.get(customerChannel), conferenceId);

                        channelVarMap
                                .computeIfAbsent(customerChannel, k -> new ConcurrentHashMap<>())
                                .put("conferenceId", conferenceId);


                        try {
                            upsertChannelStatus(conferenceId, customerChannel, "InProgress");
                        } catch (Exception e) {
                            logger.error("Error updating channel status: {}", e.getMessage(), e);
                        }

                        String tenantID = getTenantIdbyChannel(customerChannel);
                        logger.info("Channel on conference: {} and TenantID {} ", conferenceId, tenantID);
                        if (getIsWelcomeMusic(tenantID)) {

                            try {
                                logger.info("Start to Play Music on the Customer channel and tenantID ." + tenantID);
                                String val = asteriskService.playMusicIVRDTMF(conferenceId, tenantID);
                                logger.info("Play Music on the Customer channel {} ", val);
                            } catch (Exception e) {
                                logger.error("Error in conference setup: {}", e.getMessage(), e);
                            }

//                        playMusicIVRDTMF
                            try {
                                logger.info("Start to Slience on the Customer channel .");
                                String val = asteriskService.originateSilenceChannel(conferenceId);
                                logger.info("Slience on the Customer channel {} ", val);
                            } catch (Exception e) {
                                logger.error("Error in conference setup for Slience : {}", e.getMessage(), e);
                            }

                        } else {
                            try {
                                String tenantId = getTenantIdbyChannel(customerChannel);
                                pushQueue(customerChannel, conferenceId);
                                logger.info("pushQueue executed successfully for tenantId={}, customerChannel={}, conferenceId={}",
                                        tenantId, customerChannel, conferenceId);
                            } catch (Exception e) {
                                logger.error("Failed to execute pushQueue for tenantId={}, customerChannel={}, conferenceId={}",
                                        getTenantIdbyChannel(customerChannel), customerChannel, conferenceId, e);
                            }

//                            try {
//                                logger.info("Start to Play Music on the Customer channel and tenantId : " + getTenantIdbyChannel(customerChannel));
//                                String val = asteriskService.playMusicHoldOnQueue(conferenceId, getTenantIdbyChannel(customerChannel));
//                                logger.info("Play Music on the Customer channel {} ", val);
//                            } catch (Exception e) {
//                                logger.error("Error in conference setup: {}", e.getMessage(), e);
//                            }

//                        try {
//                            logger.info("Start to Slience on the Customer channel .");
//                            String val = asteriskService.originateSilenceChannel(conferenceId);
//                            logger.info("Slience on the Customer channel {} ", val);
//                        } catch (Exception e) {
//                            logger.error("Error in conference setup for Slience : {}", e.getMessage(), e);
//                        }

                        }
                    } else {
                        logger.info("ConferenceId is null");
                    }
//                            })
//                            .exceptionally(ex -> {
//                                logger.error("Error in conference setup: {}", ex.getMessage(), ex);
//                                return null;
//                            });
                } catch (IOException | TimeoutException e) {
                    throw new RuntimeException(e);
                }
            }

//            });

        } catch (Exception e) {
            logger.error("Error handling customer answer: {}", e.getMessage());
        }
    }

    private boolean getIsWelcomeMusic(String tenantIdByChannel) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantIdByChannel);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantIdByChannel);
                return false; // fallback default
            }

            String welcomeMusicVal = response.getWelcomeMusic();
            return welcomeMusicVal != null && "true".equalsIgnoreCase(welcomeMusicVal); // assuming FeatureResponse has a boolean getter
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantIdByChannel, e);
            return false;
        } catch (Exception e) {
            logger.error("Unexpected error while fetching welcomeMusic for tenantId: {}", tenantIdByChannel, e);
            return false;
        }
    }


    /**
     * Helper method to extract action ID from format "actionId_suffix"
     */
    private String extractActionId(String fullActionId) {
        if (fullActionId != null && fullActionId.contains("_")) {
            String[] parts = fullActionId.split("_");
            return parts[0];
        }
        return fullActionId;
    }


    /**
     * Determines call status based on hangup cause and channel data
     */
    private String determineCallStatus(HangupEvent hangup, String channel) {

        String callStatus = "NO ANSWER";
        String cause = hangup.getCause() != null ? String.valueOf(hangup.getCause()) : "unknown";

        // First determine status based on hangup cause
        if ("16".equals(cause)) {
            callStatus = "ANSWERED";
        } else if ("17".equals(cause)) {
            callStatus = "BUSY";
        } else if ("21".equals(cause)) {
            callStatus = "FAILED";
        }

        // For customer channels, check if answered by agent
        if (!channel.contains("PJSIP")) {
//            logger.info("Channel Status map {} ", channelStatus.toString());
            boolean isAnsweredByAgent = conferenceTransferService.isAgentAnswered(getConferenceIdByChannel(channel));
            logger.info("Channel {} hangup with cause: {}, agent answered: {}", channel, cause, isAnsweredByAgent);

            if (isAnsweredByAgent) {
                logger.info("Call was answered by agent - marking as ANSWERED");
                callStatus = "ANSWERED";
            } else {
                callStatus = "NO ANSWER";
                logger.info("Call was not answered by agent - marking as {}", callStatus);

                // Update queue metrics for abandoned calls

            }
        }

        return callStatus;
    }

    /**
     * Process customer channel (non-PJSIP) hangup
     */
    private void processCustomerChannelHangup(String channel, HangupEvent hangup) {
        logger.info("On process hangup for customer {}", channel);
        String actionId = null;

        if (!channel.contains("SIP")) {
            logger.info("Only SIP Channel {} not other channel", channel);
            return;
        }
        if (progressiveCallStatus != null && progressiveCallStatus.containsKey(channel)) {
            channel = progressiveCallStatus.get(channel);
        }

        if (channelVarMap == null || !channelVarMap.containsKey(channel)) {
            logger.warn("No VarSet data found for channel: {}", channel);
            return;
        }


        try {
            if (channel == null || channel.trim().isEmpty()) {
                logger.warn("⚠️ Channel is null or empty. Cannot determine call status.");
                return;
            }

            // Skip if PJSIP channel (not a customer channel)
//            if (channel.contains("PJSIP")) {
//                logger.info("⏭️ Skipping call update: {} is a PJSIP agent channel", channel);
//                return;
//            }

            if (channelVarMap.containsKey(channel) && channelVarMap.get(channel).containsValue("progressive")) {
                logger.info("It's Progressive channel {} ", channelVarMap.get(channel));
            }

//                boolean isAnswered = conferenceTransferService.progressiveCallStatus(varMap, channel);
            String confId = null;
            try {
                confId = getConferenceIdByChannel(channel);
            } catch (Exception e) {
                logger.error("Error on getting conf channel {} and confId {} and error message {}", channel, confId, e.getMessage());
            }

            if (confId == null || confId.trim().isEmpty()) {
                logger.warn("⚠️ Conference ID not found for channel: {}", channel);
                confId = "";  // fallback, avoid null pointer
            }

            // Build update request
            hangup.setChannel(channel);
            UpdateAutoCallRequest updateRequest = getUpdateCallDetRequest(hangup);
            updateRequest.setTenantid(getTenantIdbyChannel(channel));
            updateRequest.setPbxExtn(conferenceTransferService.getPbxWithCustomerbyConfId(confId));


            String callstatus = determineCallStatus(hangup, channel);
            if (callStatus.containsKey(channel)) {
                String rawStatus = callStatus.get(channel);
                logger.info("📥 Fetched raw call status from map for {}: {}", channel, rawStatus);

                if (rawStatus != null) {
                    String normalizedStatus = rawStatus.trim().toUpperCase();
                    switch (normalizedStatus) {
                        case "NO ANSWER":
                        case "NOANSWER":
                            callstatus = "NO ANSWER";
                            break;
                        case "BUSY":
                            callstatus = "BUSY";
                            break;
                        default:
                            logger.info("ℹ️ Unrecognized call status '{}', defaulting to NO ANSWER", normalizedStatus);
                            callstatus = "NO ANSWER";
                    }
                } else {
                    logger.warn("⚠️ Status in map is null for channel: {}", channel);
                }
            } else {
                logger.warn("⚠️ No call status found in map for channel: {}", channel);
            }

            // Evaluate call status logic
            if (confId != null && conferenceTransferService.isCustomerAvailable(confId)) {
                logger.info("✅ Customer is available for confId: {}", confId);
                if (conferenceTransferService.isAgentAnswered(confId)) {
                    callstatus = "ANSWERED";
                } else {
                    callstatus = callStatus.getOrDefault(channel, "NO ANSWER");
                }
            } else {
                logger.info("❌ Customer not available for confId: {} and callStatus {} ", confId, callStatus.get(channel));
                String currentStatus = callStatus.get(channel);

                if (currentStatus == null || currentStatus.trim().isEmpty()
                        || "Ringing".equalsIgnoreCase(currentStatus)
                        || "PROGRESS".equalsIgnoreCase(currentStatus)
                ) {
                    callstatus = "NO ANSWER";
                } else {
                    callstatus = "ANSWERED";
                }
            }

            // Normalize callStatus map value if exists

            String cause = (hangup != null) ? hangup.getCauseTxt() : null;

            if (cause != null) {
                String c = cause.trim().toLowerCase(Locale.ROOT);
                if (c.contains("busy")) {
                    callstatus = "BUSY";
                } else if (c.contains("no answer") || c.contains("no-answer") || c.contains("noanswer")) {
                    callstatus = "NO ANSWER";
                }
            }

            // Finalize update request
            String status = callStatus.get(channel);
            updateRequest.setDialstatus(status != null ? status : callstatus);
            updateRequest.setDisposition(callstatus);
            logger.info("Before Final UpdateAutoCallRequest: {}", updateRequest);

//            String startTime = channelVarMap.get(channel).get("startTime");
            String startTimeStr = null;
            String endTimeStr = null;
            long durationInSeconds;
            try {
                String callDuration = "00:00:00"; // default
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                // Extract start & end as Strings
                startTimeStr = updateRequest.getCallstart();
                endTimeStr = updateRequest.getCallend();

                // Fallback handling
                if (startTimeStr == null || startTimeStr.trim().isEmpty()) {
                    startTimeStr = channelVarMap.get(channel).get("callStartTime");
                    logger.info("Fallback: Using channelVarMap startTime = {}", startTimeStr);
                }
                if (endTimeStr == null || endTimeStr.trim().isEmpty()) {
                    endTimeStr = LocalDateTime.now().format(formatter);
                    logger.info("Fallback: Using current system time as endTime = {}", endTimeStr);
                }

                // Parse to LocalDateTime
                LocalDateTime startTime = LocalDateTime.parse(startTimeStr, formatter);
                LocalDateTime endTime = LocalDateTime.parse(endTimeStr, formatter);

                // Calculate duration
                durationInSeconds = Duration.between(startTime, endTime).getSeconds();
                long hours = durationInSeconds / 3600;
                long minutes = (durationInSeconds % 3600) / 60;
                long seconds = durationInSeconds % 60;

                callDuration = String.format("%02d:%02d:%02d", hours, minutes, seconds);
                logger.info("📞 Call Duration calculated successfully: {}", callDuration);

                updateRequest.setCalltalktime(String.valueOf(durationInSeconds));
                updateRequest.setCallstart(startTimeStr);
                updateRequest.setCallend(endTimeStr);
                updateRequest.setCallduration(String.valueOf(durationInSeconds));

            } catch (Exception e) {
                logger.error("❌ Failed to calculate call duration. Request start={}, end={}, error={}",
                        updateRequest.getCallstart(), updateRequest.getCallend(), e.getMessage(), e);
            }


            logger.info("After Final UpdateAutoCallRequest: {}", updateRequest);


            // Run update in async block
            String finalChannel = channel;
            CompletableFuture.runAsync(() -> {
                try {
                    if (updateRequest != null && updateRequest.getActionid() != null && !updateRequest.getActionid().equalsIgnoreCase("defaultAction")) {
                        logger.info("📤 Updating call details for ActionID: {}", updateRequest.getActionid());
                        campaignService.updateCallDetailSP(updateRequest);
                    } else {
                        logger.info(" No update required or invalid ActionID for channel: {}", finalChannel);
                    }
                } catch (Exception e) {
                    logger.error("Error in async update for channel {}: {}", finalChannel, e.getMessage(), e);
                }
            }).thenRun(() -> logger.info("✅ Call status update async completed for channel: {}", finalChannel));
            String finalConfId = confId;

            String finalCallstatus = callstatus;
            logger.info("Before Final Channel {} , ConfId {} , CallStatus {} ", channel, confId, callstatus);
//            CompletableFuture.runAsync(() -> {
            try {
                String finalcallstatus = finalCallstatus;
                logger.info("ON final Channel {} , ConfId {} , CallStatus {} ", finalChannel, finalConfId, finalCallstatus);
                String redisQueue = getQueueName(channelVarMap.get(finalChannel));
                String queueName = channelVarMap.get(finalChannel).getOrDefault("queueName", "defaultQueue");
                if (redisQueue != null && !queueName.equalsIgnoreCase("defaultQueue")) {
                    boolean isAbandoned = conferenceTransferService.isAgentAnswered(finalConfId);
                    logger.info("updateQueueMetrics Is Abandoned {} and callStatus {} and queueName {}", isAbandoned, callStatus, queueName);
                    if (finalConfId != null && conferenceTransferService.isCustomerAvailable(finalConfId)) {
                        logger.info("✅ Customer is available for confId: {}", finalConfId);
                        if (isAbandoned) {
                            finalcallstatus = "ANSWERED";
                        } else {
                            try {
                                status = callStatus.get(finalChannel);

                                if ("ANSWERED".equalsIgnoreCase(status.trim()) ||
                                        "ANSWER".equalsIgnoreCase(status.trim()) || "UP".equalsIgnoreCase(status.trim())
                                ) {
                                    finalcallstatus = "ABANDONED";
                                    logger.info("Channel [{}] marked as ABANDONED (status={})", finalChannel, status);
                                } else if ("BUSY".equalsIgnoreCase(status.trim()) || "NO ANSWER".equalsIgnoreCase(status.trim())) {
                                    finalcallstatus = status.trim().toUpperCase();
                                    logger.info("Channel [{}] kept same status: {}", finalChannel, finalcallstatus);
                                } else {
                                    finalcallstatus = "NO ANSWER";
                                    logger.warn("Channel [{}] had unexpected status [{}], defaulting to NO ANSWER", finalChannel, status);
                                }
                            } catch (Exception e) {
                                finalcallstatus = "NO ANSWER";
                                logger.error("❌ Exception while determining final call status for channel [{}]: {}", finalChannel, e.getMessage(), e);
                            }
                        }
                    } else {
                        finalcallstatus = finalcallstatus;
                    }
                    logger.info("updateQueueMetrics Is Abandoned {} and callStatus {} and queueName {}", isAbandoned, finalcallstatus, queueName);
                    redisService.updateQueueMetrics(redisQueue, finalcallstatus, queueName, conferenceTransferService.getQueueCountbySkillSet(queueName, getTenantIdbyChannel(finalChannel)), getTenantIdbyChannel(finalChannel));
                } else {
                    logger.info("RedisQueue {} and queuename {}  is invalid for channel {} ", redisQueue, queueName, finalChannel);
                }
            } catch (Exception e) {
                logger.error("Error updating queue metrics: {}", e.getMessage(), e);
            }
//            }).thenRun(() -> logger.info("✅ Call status update async completed for channel: {}", finalChannel));

        } catch (Exception e) {
            logger.error("❌ Exception while updating call details for channel {}: {}", channel, e.getMessage(), e);
        }

    }

    private void handleCustomerDisconnect(String channel) {
        try {
            Map<String, String> varMap = channelVarMap.getOrDefault(channel, Collections.emptyMap());

            String queueName = varMap.getOrDefault("queueName", "defaultQueue");
            String actionId = varMap.getOrDefault("actionId", "defaultAction");
            String campaignId = varMap.getOrDefault("campaignId", "defaultAction");
            String strategy = varMap.getOrDefault("strategy", "defaultAction");
            String campaignName = varMap.getOrDefault("campaignName", "defaultAction");
            String callMode = varMap.getOrDefault("callMode", "defaultAction");
            String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultAction");
            String customerNo = varMap.getOrDefault("customerNo", "defaultAction");
            String confId = varMap.getOrDefault("conferenceId", "");
            String tenantId = varMap.getOrDefault("tenantId", "");

            logger.info("📞 [Disconnect Init] Channel: {}, Queue: {}, ActionId: {}, CampaignId: {}, Strategy: {}, TenantId: {}",
                    channel, queueName, actionId, campaignId, strategy, tenantId);

            boolean isAbandoned = conferenceTransferService.isAgentAnswered(confId);
            logger.info("🔍 [Abandon Check] Channel: {}, ConfId: {}, Agent Answered: {}", channel, confId, isAbandoned);

            String abandoned = isAbandoned ? "FALSE" : "TRUE";

            if (confId != null && !conferenceTransferService.isCustomerAvailable(confId)) {
                abandoned = "FALSE";
                logger.info("On Customer Available check and mark as status abandoned as {} and channel {} ", abandoned, channel);
            }

            if (!"defaultAction".equals(actionId)) {
                customerdisconnect disconnect = new customerdisconnect(new Object());

                disconnect.setAbondoned(abandoned);
                disconnect.setActionid(actionId);
                disconnect.setCalldisconnect(LocalDateTime.now().toString());
                disconnect.setCallmode(callMode);
                disconnect.setCustomer(customerNo);
                disconnect.setCampaignid(campaignName);
                disconnect.setQueue(queueName);
                disconnect.setCalluniqueid(callUniqueId);
                disconnect.setSkillset(queueName);
                disconnect.setTenantId(tenantId);  // Or use tenantId directly

                logger.info("📤 [Disconnect Record] Preparing to save disconnect: ActionId={}, Customer={}, CallUniqueId={}",
                        actionId, customerNo, callUniqueId);

                asteriskService.customerdisconnectdetails(disconnect);

                logger.info("✅ [Disconnect Saved] Customer disconnect recorded successfully for ActionId={}", actionId);
            } else {
                logger.warn("⚠️ [Missing ActionId] No valid actionId found for channel: {} — skipping disconnect record", channel);
            }

        } catch (Exception e) {
            logger.error("❌ [Disconnect Error] Error while handling customer disconnect for channel '{}': {}", channel, e.getMessage(), e);
        }
    }


    /**
     * Clean up channel tracking data
     */
    /**
     * Cleans up channel tracking data from all tracking systems
     *
     * @param channel The channel identifier to clean up
     */
    private void cleanupChannelTracking(String channel) {
        if (channel == null || channel.isEmpty()) {
            logger.warn("Attempted to clean up null or empty channel");
            return;
        }
        if (channel.contains("PJSIP")) {
            logger.info("cleanup for PJSIP channel: {}", channel);
            checkTransferCalltoHangup(channel);
        }

        conferenceTransferService.removeChannelFromAllGroups(channel);
        if (channelVarMap.containsKey(channel)) {
            String confId = channelVarMap.get("channel").get("conferenceId");
            conferenceTransferService.removeChannel(confId, channel);
        }
        logger.info("Starting cleanup for channel: {}", channel);

        try {
            // Remove from channelVarMap


            if (channelVarMap != null && channelVarMap.containsKey(channel)) {
                String val = conferenceTransferService.hangupbothCustomerandAgentForProgressive(channelVarMap.get(channel), channel);
                logger.info("Hangup Both channels {} , customer {} and agent {}", channel, val, channel);
            }


            // Remove from asterisk tracking
            try {
                asteriskService.removeChannelFromTracking(channel);
                logger.debug("Removed channel from asterisk tracking: {}", channel);
            } catch (Exception e) {
                logger.error("Error removing channel from asterisk tracking: {}", e.getMessage(), e);
            }

            // Remove channel from queue if it's a customer channel - run asynchronously
            CompletableFuture.runAsync(() -> {
                try {
                    if (!channel.contains("PJSIP")) {
                        // Store queue name before removing from channelVarMap
                        String queueName = null;

                        // Safe retrieval of queue name
                        if (channelVarMap != null) {
                            Map<String, String> varMap = channelVarMap.get(channel);
                            if (varMap != null) {
                                queueName = getQueueName(varMap);
                            }
                        }

                        logger.info("Queue Name {} ", queueName);
                        if (queueName != null) {
                            String response = queueService.removeChannelId(channel, queueName, getTenantIdbyChannel(channel));
                            logger.info("Removed channel from queue {}: {}", queueName, response);
                        } else {
                            logger.info("Could not determine queue name for channel {}, skipping queue removal", channel);
                        }
                    } else {
                        logger.debug("Skipping queue removal for agent channel: {}", channel);
                    }
                } catch (Exception e) {
                    logger.error("Error in async queue removal for channel {}: {}", channel, e.getMessage(), e);
                }
            }, Executors.newCachedThreadPool()).exceptionally(ex -> {
                logger.error("Unhandled exception in async queue cleanup: {}", ex.getMessage(), ex);
                return null;
            });


            // Remove from channelStatus if present
            if (channelStatus != null && channelStatus.containsKey(channel)) {
                channelStatus.remove(channel);
                logger.debug("Removed channel from status tracking: {}", channel);
            }
            if (channelVarMap != null) {
                Map<String, String> removedVars = channelVarMap.remove(channel);
                if (removedVars == null) {
                    logger.info("Removed channel variables for {}", channel);
                }
            }

            logger.info("Successfully completed cleanup for channel: {}", channel);

            removeChannelData(channel);
            logger.info("Successfully completed cleanup for channel on : {}", channel);
        } catch (Exception e) {
            logger.error("Error during channel cleanup for {}: {}", channel, e.getMessage(), e);
        } finally {
            asyncCleanupChannelAndConference(channel, "");
        }
    }

    public void upsertChannelStatus(String conferenceId, String channel, String status) {
        if (ringallChannels != null) {
            ringallChannels.compute(conferenceId, (conf, channelMap) -> {
                if (channelMap == null) {
                    channelMap = new ConcurrentHashMap<>();
                }
                channelMap.put(channel, status);
                logger.info("🔄 Upserted status of channel [{}] in conference [{}] to [{}]", channel, conferenceId, status);
                return channelMap;
            });
        } else {
            logger.info("ringallChannels is null");
        }
    }


    public void hangupOtherChannel(String conferenceId) {
        logger.info("🔄 Starting hangupOtherChannel for conference '{}'.", conferenceId);
        if (ringallChannels == null) {
            return;
        }
        if (!ringallChannels.containsKey(conferenceId)) {
            logger.warn("Conference '{}' not found in ringallChannels.", conferenceId);
            return;
        }

        Map<String, String> channelMap = ringallChannels.get(conferenceId);

        if (channelMap == null || channelMap.isEmpty()) {
            logger.warn("No channels found for conference '{}'.", conferenceId);
            return;
        }

        String firstAnsweredChannel = null;

        // Step 1: Get the first ANSWERED PJSIP channel in insertion order
        for (Map.Entry<String, String> entry : channelMap.entrySet()) {
            String channel = entry.getKey();
            String status = entry.getValue();

            logger.info("🔍 Checking channel: {} with status: {}", channel, status);
            if (channel.contains("PJSIP") && "ANSWERED".equalsIgnoreCase(status)) {
                firstAnsweredChannel = channel;
                logger.info("✅ First ANSWERED channel '{}' found in conference '{}'.", channel, conferenceId);
                break;
            }
        }

        // Step 2: Only proceed to hang up if one channel is ANSWERED
        if (firstAnsweredChannel != null) {
            for (Map.Entry<String, String> entry : channelMap.entrySet()) {
                String channel = entry.getKey();

                if (channel.contains("PJSIP") && !channel.equals(firstAnsweredChannel)) {
                    logger.info("❌ Hanging up extra channel '{}' in conference '{}'.", channel, conferenceId);
                    asteriskService.SendMessageForAgentDisconnect(channel);
                    asteriskService.hangup(channel);
                }
            }
        } else {
            logger.info("⚠️ No ANSWERED channel found for conference '{}'. No channels will be hung up.", conferenceId);
        }
    }


    private void checkTransferCalltoHangup(String channel) {
        conferenceTransferService.checkTransferCalltoHangup(channel);
    }


    public void removeChannelData(String key) {

        if (channelVarMap.containsKey(key)) {
            Map<String, String> innerMap = channelVarMap.get(key);

            if (innerMap != null && innerMap.containsKey("actionId") && innerMap.containsKey("conferenceId")) {
                String actionId = innerMap.get("actionId");
                String conferenceId = innerMap.get("conferenceId");
                String queueName = innerMap.get("queueName");
                logger.info("Action ID: " + actionId);
                logger.info("Conference ID: " + conferenceId);
                ringallChannels.remove(conferenceId);
                callStatusEventMap.remove(actionId);
                confChannels.remove(conferenceId);

                conferenceTransferService.removeChannelDetails(key, conferenceId, queueName);
                logger.info("Successfully completed cleanup for channel on conference memory : {}", key);

            } else {
                logger.info("Inner map is missing required keys.");
            }
        } else {
            logger.info("No data found for channel key: " + key);
        }


        channelStatus.remove(key);
        callStatus.remove(key);


        CallQueueMap.remove(key);
        channelVarMap.remove(key);
        alreadyUpdated.remove(key);
//        inboundCallStatus.remove(key);
        logger.info("Remove the value from the in-memory for this channel {} ", key);
    }


    @PostConstruct
    public void loadFromRedis() {
        logger.info("Loaded started data from Redis into memory.");
        loadMap("channelVarMap", channelVarMap, new TypeReference<ConcurrentMap<String, Map<String, String>>>() {
        });
        loadMap("channelStatus", channelStatus, new TypeReference<Map<String, Boolean>>() {
        });
        loadMap("callStatus", callStatus, new TypeReference<Map<String, String>>() {
        });
        loadMap("ringallChannels", ringallChannels, new TypeReference<Map<String, Map<String, String>>>() {
        });
        loadMap("callStatusEventMap", callStatusEventMap, new TypeReference<Map<String, CallStatusEvent>>() {
        });
        loadMap("callQueueMap", CallQueueMap, new TypeReference<Map<String, CallQueue>>() {
        });
        loadMap("confChannels", confChannels, new TypeReference<Map<String, List<String>>>() {
        });

        loadMap("inboundCallStatus", inboundCallStatus, new TypeReference<Map<String, String>>() {
        });
        loadMap("hangUpCheck", hangUpCheck, new TypeReference<Map<String, String>>() {
        });
//        loadSet("alreadyPushforSame", alreadyPushforSame, new TypeReference<Set<String>>() {});


        loadMap("chanSpyChannelForHangUp", ChanSpyChannelForHangUp, new TypeReference<Map<String, List<String>>>() {
        });
        conferenceTransferService.loadFromRedis();
        logger.info("Loaded data from Redis into memory.");
    }

    @PreDestroy
    public void saveToRedis() {
        redisService.saveMap("channelVarMap", channelVarMap);
        redisService.saveMap("channelStatus", channelStatus);
        redisService.saveMap("callStatus", callStatus);
        redisService.saveMap("ringallChannels", ringallChannels);
        redisService.saveMap("callStatusEventMap", callStatusEventMap);
        redisService.saveMap("callQueueMap", CallQueueMap);
        redisService.saveMap("confChannels", confChannels);
        conferenceTransferService.saveToRedis();
        logger.info("Saved data from memory to Redis.");
    }


    private <T> void loadMap(String key, Map target, TypeReference<T> type) {
        try {
            T data = redisService.getMap(key, type);
            if (data != null) {
                target.putAll((Map<?, ?>) data);
                logger.info("Successfully loaded map for key '{}' with {} entries", key, ((Map<?, ?>) data).size());
            } else {
                logger.warn("No data found in Redis for key '{}'", key);
            }
        } catch (Exception e) {
            logger.error("Error loading map from Redis for key '{}': {}", key, e.getMessage(), e);
        }
    }

//    private final ImmutableMap<String, Pair<Supplier<Object>, TypeReference<?>>> redisDataMap =
//            ImmutableMap.<String, Pair<Supplier<Object>, TypeReference<?>>>builder()
//                    .put("channelVarMap", Pair.of(() -> channelVarMap, new TypeReference<ConcurrentMap<String, Map<String, String>>>() {}))
//                    .put("channelStatus", Pair.of(() -> channelStatus, new TypeReference<Map<String, Boolean>>() {}))
//                    .put("callStatus", Pair.of(() -> callStatus, new TypeReference<Map<String, String>>() {}))
//                    .put("ringallChannels", Pair.of(() -> ringallChannels, new TypeReference<Map<String, Map<String, String>>>() {}))
//                    .put("callStatusEventMap", Pair.of(() -> callStatusEventMap, new TypeReference<Map<String, CallStatusEvent>>() {}))
//                    .put("callQueueMap", Pair.of(() -> CallQueueMap, new TypeReference<Map<String, CallQueue>>() {}))
//                    .put("confChannels", Pair.of(() -> confChannels, new TypeReference<Map<String, List<String>>>() {}))
//                    .put("inboundCallStatus", Pair.of(() -> inboundCallStatus, new TypeReference<Map<String, String>>() {}))
//                    .put("hangUpCheck", Pair.of(() -> hangUpCheck, new TypeReference<Map<String, String>>() {}))
//                    .put("alreadyPushforSame", Pair.of(() -> alreadyPushforSame, new TypeReference<Set<String>>() {}))
//                    .put("chanSpyChannelForHangUp", Pair.of(() -> ChanSpyChannelForHangUp, new TypeReference<Map<String, List<String>>>() {}))
//                    .build();
//
//    @PostConstruct
//    @SuppressWarnings("unchecked")
//    public void loadFromRedis() {
//        redisDataMap.forEach((key, pair) -> {
//            try {
//                // Check in-memory cache first
//                Object cached = caffeineCache.getIfPresent(key);
//                if (cached != null) {
//                    logger.info("Loaded '{}' from in-memory cache.", key);
//                    return;
//                }
//
//                Object target = pair.getLeft().get();
//                TypeReference<?> typeRef = pair.getRight();
//
//                Object data = redisService.getValue(key, typeRef);
//                if (data != null) {
//                    if (target instanceof Map && data instanceof Map) {
//                        ((Map) target).putAll((Map) data);
//                    } else if (target instanceof Set && data instanceof Set) {
//                        ((Set) target).addAll((Set) data);
//                    }
//                    caffeineCache.put(key, target); // Cache it
//                    logger.info("✅ Loaded {} entries for Redis key '{}'",
//                            (data instanceof Map) ? ((Map) data).size() : ((Set<?>) data).size(), key);
//                } else {
//                    logger.warn("⚠️ No data found in Redis for key '{}'", key);
//                }
//            } catch (Exception e) {
//                logger.error("❌ Failed to load Redis key '{}': {}", key, e.getMessage(), e);
//            }
//        });
//    }
//
//    @PreDestroy
//    public void saveToRedis() {
//        redisDataMap.forEach((key, pair) -> {
//            try {
//                Object source = pair.getLeft().get();
//                redisService.saveValue(key, source);
//                caffeineCache.invalidate(key); // Clear cache after save
//            } catch (Exception e) {
//                logger.error("❌ Failed to save Redis key '{}': {}", key, e.getMessage(), e);
//            }
//        });
//        logger.info("✅ Completed saving all Redis data.");
//    }

    public String getConferenceIdByChannel(String channel) {
        try {
            if (channel == null || channel.trim().isEmpty()) {
                logger.warn("⚠️ Provided channel is null or empty. Skipping search.");
                return null;
            }

            // Check if channel exists in the map
            if (channelVarMap.containsKey(channel)) {
                Map<String, String> innerMap = channelVarMap.get(channel);

                if (innerMap != null && innerMap.containsKey("conferenceId")) {
                    String conferenceId = innerMap.get("conferenceId");
                    logger.info("✅ Found conferenceId [{}] for channel [{}]", conferenceId, channel);
                    return conferenceId;
                } else {
                    logger.warn("⚠️ No conferenceId found for channel [{}] in inner map.", channel);
                }
            } else {
                logger.info("❌ Channel [{}] not found in channelVarMap.", channel);
            }

            return null; // Not found

        } catch (Exception e) {
            logger.error("🔥 Error retrieving conferenceId for channel [{}]: {}", channel, e.getMessage(), e);
            return null;
        }
    }

    public String getConferenceIdByLocalChannel(String channel) {
        try {
            if (channel == null || channel.trim().isEmpty()) {
                logger.warn("⚠️ Provided channel is null or empty. Skipping search.");
                return null;
            }

            // Check if channel exists in the map
            if (channelVarMap.containsKey(channel)) {
                Map<String, String> innerMap = channelVarMap.get(channel);

                if (innerMap != null && innerMap.containsKey("confId")) {
                    String conferenceId = innerMap.get("confId");
                    logger.info("✅ Found conferenceId [{}] for channel [{}]", conferenceId, channel);
                    return conferenceId;
                } else {
                    logger.warn("⚠️ No conferenceId found for channel [{}] in inner map.", channel);
                }
            } else {
                logger.info("❌ Channel [{}] not found in channelVarMap.", channel);
            }

            return null; // Not found

        } catch (Exception e) {
            logger.error("🔥 Error retrieving conferenceId for channel [{}]: {}", channel, e.getMessage(), e);
            return null;
        }
    }

    public List<String> getConferenceIdAndMatchingChannels(String channel) {
        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("[⚠️] Provided channel is null or empty.");
            return Collections.emptyList();
        }

        logger.info("[🔍] Looking for conferenceId using channel={} ", channel);


        String conferenceId = getConferenceIdByChannel(channel);
        if (conferenceId == null) {
            logger.warn("[❌] No conferenceId found for channel={} and confId={}", channel, conferenceId);
            return Collections.emptyList();
        }

        logger.info("[✅] Found conferenceId={} for channel={} and confId={}", conferenceId, channel, conferenceId);

        // Now find all channels with the same conferenceId
        List<String> matchingChannels = channelVarMap.entrySet().parallelStream()
                .filter(entry -> {
                    Map<String, String> innerMap = entry.getValue();
                    return innerMap != null
                            && innerMap.containsValue(conferenceId);
                })

                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        logger.info("[📦] Found {} channels sharing conferenceId={}: {}", matchingChannels.size(), conferenceId, matchingChannels);

        return matchingChannels;
    }


    public void removeChannelIdfromQueue(String channel) {
        logger.info("Channel got hangup and remove from queue {} ", channel);
        String queueName = null;
       /* if (channel == null || !channel.contains("SIP") || channel.contains("PJSIP")) {
            logger.info("⛔ Skipping non-SIP channel: {}", channel);
            return;
        }*/

        // Safe retrieval of queue name
        if (channelVarMap != null) {
            Map<String, String> varMap = channelVarMap.get(channel);
            logger.info(" Remove Channel ID {} from Queue, and Channel Var Map {} ",channel, varMap.toString());
            if (varMap != null) {
                queueName = getQueueName(varMap);
            }
        }

        logger.info("Queue Name {} ", queueName);
        if (queueName != null) {
            String response = queueService.removeChannelId(channel, queueName, getTenantIdbyChannel(channel));
            logger.info("Removed channel from queue {}: {}", queueName, response);
        } else {
            logger.info("Could not determine queue name for channel {}, skipping queue removal", channel);
        }
    }


    public void sendMessage(String channel, String confId) {
        logger.info("➡️ sendMessage invoked for channel: [{}], conferenceId: [{}]", channel, confId);

        if (channelVarMap != null && channelVarMap.containsKey(channel)) {
            Map<String, String> varMap = channelVarMap.get(channel);
            if (varMap != null && varMap.containsKey("callId")) {
                String callId = varMap.get("callId");
                logger.info("📞 Retrieved CallID [{}] for channel [{}]", callId, channel);

                List<String> agents = conferenceTransferService.getAgentByConferenceId(confId);
                logger.info("👥 Agents in conference [{}]: {}", confId, agents);

                if (agents != null && !agents.isEmpty() && callId != null) {
                    // Filter only PJSIP channels
                    List<String> pjsipAgents = agents.stream()
                            .filter(agent -> agent != null && agent.contains("PJSIP"))
                            .collect(Collectors.toList());

                    logger.info("✅ PJSIP Agent channels for conference [{}]: {}", confId, pjsipAgents);

                    if (!pjsipAgents.isEmpty() && callId != null) {
                        logger.info("Sending message on callid {} ", callId);
                        asteriskService.sendMessageToAllAgentChannels(channel, pjsipAgents, null, callId);
                    } else {
                        logger.warn("⚠️ No PJSIP agent channels found in conference [{}]", confId);
                    }
                } else {
                    logger.warn("⚠️ No agents found or CallID is null for conference [{}]", confId);
                }
            } else {
                logger.warn("⚠️ callId not found in channelVarMap for channel [{}]", channel);
            }
        } else {
            logger.warn("⚠️ channelVarMap does not contain entry for channel [{}]", channel);
        }
    }


    public void hangupConferenceFromDialplan(String conferenceId) throws Exception {
        OriginateAction originateAction = new OriginateAction();

        // Use Local channel to trigger dialplan
        originateAction.setChannel("Local/s@play-and-exit-conference");
        originateAction.setContext("play-and-exit-conference");
        originateAction.setExten("s");
        originateAction.setPriority(1);
        originateAction.setAsync(true);
        originateAction.setTimeout(30_000); // Enough time for audio + command

        // Pass the conferenceId into the dialplan
        originateAction.setVariable("conferenceId", conferenceId);

        // Optional: set Action ID for tracking
        originateAction.setActionId("HangupConference-" + conferenceId);

        // Send the action
        ManagerResponse response = asteriskManagerConnection().sendAction(originateAction, 30000);

        if (response != null && "Success".equalsIgnoreCase(response.getResponse())) {
            logger.info("Successfully initiated hangup for conference {} via dialplan.", conferenceId);
        } else {
            logger.error("Failed to trigger hangup for conference {}: {}", conferenceId, response.getMessage());
        }
    }

    private boolean isAnsweredStatus(String status) {
        if (status == null) {
            return false;
        }

        String normalized = status.trim().toUpperCase();

        // ✅ Exclude NOANSWER, NO ANSWER, BUSY
        if (normalized.contains("NOANSWER") || normalized.contains("NO ANSWER") || normalized.contains("BUSY")) {
            return false;
        }

        // ✅ Check for desired statuses
        return normalized.equals("ANSWER")
                || normalized.equals("ANSWERED")
                || normalized.equals("UP")
                || normalized.equals("AGENT")
                || normalized.contains("ANSWER"); // contains "ANSWER" to match partials
    }


    public void handleHangupRequestEvent(String channel) {
        logger.info("hangup all parties customer disconnected {} ", channel);
        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("⚠️ Skipping HangupRequestEvent: Channel is null or empty");
            return;
        }

        CompletableFuture.runAsync(() -> {
            List<String> pjsipKeys = new ArrayList<>();

            try {
                // Collect PJSIP keys if channel contains SIP
                if (channel.contains("SIP")) {
                    List<String> matchedChannels = getConferenceIdAndMatchingChannels(channel);
                    if (matchedChannels != null) {
                        pjsipKeys = matchedChannels
                                .parallelStream()
                                .filter(Objects::nonNull)                // null check
                                .map(String::trim)                       // trim
                                .filter(s -> !s.isEmpty())               // skip empty
                                .filter(s -> s.contains("PJSIP"))        // only PJSIP
                                .collect(Collectors.toList());
                    }
                }

                // If channel contains PJSIP
                if (channel.contains("PJSIP")) {

                    logger.info("📞 HangupRequestEvent received for channel: {}", channel);
                    // Uncomment if you need to send message to agents
                    // asteriskService.sendMessageToAllAgentChannels(channel, pjsipKeys, null, getCallIDfromChannel(channel));

                } else if (channel.contains("SIP") && !channel.contains("PJSIP")) {
                    logger.info("✅ Channel contains SIP but not PJSIP: {}", channel);

                    if (channelVarMap != null && channelVarMap.containsKey(channel)) {
                        Map<String, String> innerMap = channelVarMap.get(channel);
                        if (innerMap != null) {
                            String customerNo = innerMap.getOrDefault("customerNo", "unknown");

                            asteriskService.sendMessageToAllAgentChannels(channel, pjsipKeys, customerNo, null);
                            logger.info("✅ Sent message to agents on Channel [{}] with CustomerNo [{}]", channel, customerNo);
                        } else {
                            logger.warn("⚠️ channelVarMap inner map is null for channel [{}]", channel);
                        }
                    } else {
                        logger.warn("⚠️ channelVarMap is missing data for channel [{}]", channel);
                    }

                } else {
                    logger.info("✅ Channel does not contain SIP or PJSIP: {}", channel);
                }

            } catch (Exception e) {
                logger.error("🔥 Error processing HangupRequestEvent for channel [{}]: {}", channel, e.getMessage(), e);
            }
        });

        if (channel.contains("SIP")) {
            String confId = conferenceTransferService.getConferenceIdbyCustomerChannel(channel);
            kickAllParticipants(confId);
        }
    }

    public void kickAllParticipants(String conferenceId) {
        logger.info("⚡ Sending command to  kick participants: conferenceId is {} ", conferenceId);
        if (conferenceId == null || conferenceId.trim().isEmpty()) {
            logger.warn("⚠️ Cannot kick participants: conferenceId is null or empty");
            return;
        }

        try {
            String command = "confbridge kick " + conferenceId + " all";
            logger.info("⚡ Sending command to Asterisk: {}", command);

            // Send the command
            CommandAction commandAction = new CommandAction(command);
            CommandResponse response = (CommandResponse) asteriskManagerConnection().sendAction(commandAction);

            // Log the response
            if (response.getResult() != null && !response.getResult().isEmpty()) {
                logger.info("✅ Asterisk Response:");
                response.getResult().forEach(line -> logger.info("👉 {}", line));
            } else {
                logger.warn("⚠️ No response from Asterisk for command: {}", command);
            }

            logger.info("🎯 Successfully kicked all participants from conference [{}]", conferenceId);

        } catch (Exception e) {
            logger.error("🔥 Error kicking participants from conference [{}]: {}", conferenceId, e.getMessage(), e);
        } finally {
            logger.info("🔔 Starting concurrent hangup for all agent channels in conference [{}]", conferenceId);

            try {
                // Run the hangup logic asynchronously for this conferenceId
                CompletableFuture.runAsync(() -> {
                    try {
                        // Fetch channels from channelVarMap where conferenceId matches
                        List<String> matchingChannels = channelVarMap.entrySet()
                                .parallelStream()
                                .filter(entry -> {
                                    Map<String, String> innerMap = entry.getValue();
                                    return innerMap != null && innerMap.containsValue(conferenceId);
                                })
                                .map(Map.Entry::getKey)
                                .collect(Collectors.toList());

                        // Fetch channels from confChannels map for the same conference
                        List<String> confBridgeChannels = confChannels.get(conferenceId);

                        if (confBridgeChannels == null) {
                            confBridgeChannels = List.of(); // Avoid null
                        }

                        logger.info("📞 Channels from channelVarMap: {}", matchingChannels);
                        logger.info("📞 Channels from confChannels map: {}", confBridgeChannels);

                        // Combine both lists and remove duplicates
                        List<String> allChannels = Stream.concat(matchingChannels.stream(), confBridgeChannels.stream())
                                .filter(Objects::nonNull)              // Remove nulls
                                .map(String::trim)                    // Trim whitespace
                                .filter(s -> !s.isEmpty())            // Skip empty
                                .distinct()                           // Deduplicate
                                .collect(Collectors.toList());

                        if (allChannels.isEmpty()) {
                            logger.warn("⚠️ No active channels found for conference [{}]. Nothing to hang up.", conferenceId);
                        } else {
                            logger.info("🔄 Combined list of unique channels to hang up for conference [{}]: {}", conferenceId, allChannels);

                            allChannels.parallelStream().forEach(channel -> {
                                logger.info("✅ Hanging up channel [{}]", channel);
                                asteriskService.hangup(channel);
                            });
                        }

                        logger.info("🎯 Completed concurrent hangup for conference [{}]", conferenceId);

                    } catch (Exception e) {
                        logger.error("🔥 Error during hangup for conference [{}]: {}", conferenceId, e.getMessage(), e);
                    }
                });
            } catch (Exception ex) {
                logger.error("🔥 Failed to launch concurrent hangup for conference [{}]: {}", conferenceId, ex.getMessage(), ex);
            }
        }
    }


    public void ringingOrNoAnsweronAgentPlayMusiconCustomer(String conferenceId, String status) {
        logger.info("▶️ Handling customer for conferenceId [{}] with status [{}]", conferenceId, status);

        try {
            if (confChannels != null && confChannels.containsKey(conferenceId)) {
                List<String> channels = confChannels.get(conferenceId);

                if (channels != null && !channels.isEmpty()) {
                    logger.debug("✅ Found channels for conferenceId [{}]: {}", conferenceId, channels);

                    for (String localchannel : channels) {
                        if (localchannel == null) {
                            logger.warn("⚠️ Found null channel in conferenceId [{}], skipping...", conferenceId);
                            continue;
                        }

                        logger.debug("🔄 Processing channel [{}] for status [{}]", localchannel, status);

                        if (status.equalsIgnoreCase("ringing")) {
                            if (localchannel.contains("Local/1000@mohinject")) {
                                logger.info("🔇 Making queue silent for channel [{}]", localchannel);
                                asteriskService.makeQueueSilent(localchannel, conferenceId, "mute");
                            }
                        } else if (status.equalsIgnoreCase("noanswer")) {
                            if (localchannel.contains("Local/1000@dialing")) {
                                logger.info("📞 Hanging up dialing channel [{}]", localchannel);
                                asteriskService.hangup(localchannel);
                            }
                            if (localchannel.contains("Local/1000@mohinject")) {
                                logger.info("🔇 Making queue silent for channel [{}]", localchannel);
                                asteriskService.makeQueueSilent(localchannel, conferenceId, "unmute");
                            }
                        }
                    }

                    if (status.equalsIgnoreCase("ringing")) {
                        logger.info("🎶 Playing dialing tone on customer for conferenceId [{}]", conferenceId);
                        asteriskService.playDialingOnCustomer(conferenceId);
                    }
                } else {
                    logger.warn("⚠️ No channels found for conferenceId [{}]", conferenceId);
                }
            } else {
                logger.warn("❌ confChannels map is null or missing entry for conferenceId [{}]", conferenceId);
            }
        } catch (IOException e) {
            logger.error("❗ IOException occurred while handling conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
        } catch (TimeoutException e) {
            logger.error("⏳ TimeoutException occurred for conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
        } catch (Exception e) {
            logger.error("🚨 Unexpected exception occurred for conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
        }
    }

    public void handleRingingState(String channel, String status) {
        String callMode = null;
        String transferType = null;
        Map<String, String> varMap = null;
        String conferenceId = null;
        String campaignType = null;

        // Check if channel and channelVarMap are valid, and if the channel exists in channelVarMap
        if (channel != null && channelVarMap != null && channelVarMap.containsKey(channel)) {
            varMap = channelVarMap.get(channel);
            callMode = varMap.getOrDefault("callMode", "UNKNOWN");
            transferType = varMap.get("transferType");
            conferenceId = varMap.get("conferenceId");
            campaignType = varMap.get("campaignType");
        }

        // Get customer channel info by conferenceId


        // Check if status indicates "RINGING" and if conditions are met to proceed with ringing handling
        if ((status.contains("RING") || status.contains("Ring") || "RINGING".equalsIgnoreCase(status) || status.contains("Ringing"))
                && channel != null && conferenceId != null
                && ((campaignType.equalsIgnoreCase("predictive") || campaignType.equalsIgnoreCase("InBound")) && !campaignType.equalsIgnoreCase("Transfer")
                && !campaignType.equalsIgnoreCase("Conference")
        )) {

            try {
                // Trigger the method to handle ringing music
                ringingOrNoAnsweronAgentPlayMusiconCustomer(conferenceId, "ringing");
                logger.info("Successfully triggered ringing flow for conferenceId [{}] with status [{}]", conferenceId, status);
            } catch (Exception e) {
                // Log detailed error information if something goes wrong
                logger.error("Error while handling ringing flow for conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
            }
        } else {
            logger.info("No action taken for conferenceId [{}] due to invalid status or conditions. Status: [{}], campaignType: [{}], transferType: [{}]",
                    conferenceId, status, callMode, transferType);
        }
    }

    public void stopMusicOnChannelsParallel(List<String> channels) {
        logger.info("🔄 Handling stopMusic request for {} channel(s) and channels {} ", channels.size(), channels.toString());
        if (channels == null || channels.isEmpty()) {
            logger.warn("⚠ No channels provided for stopping music.");
            return;
        }

        logger.info("🎵 Starting parallel stopMusic process for {} channel(s)", channels.size());

        // Thread pool for parallel execution
        ExecutorService executor = Executors.newFixedThreadPool(5); // Adjust pool size as needed
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (String localchannel : channels) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                if (localchannel != null && localchannel.contains("Local/1000")) {
                    try {
                        logger.info("➡ Stopping music on Local channel: {}", localchannel);
                        asteriskService.hangup(localchannel);  // Pass Local/ channel to stop music
                        logger.info("✅ Music stopped and channel hung up: {}", localchannel);

                        asteriskService.stopMusic(localchannel);
                        logger.info("✅ Successfully executed stopMusic on channel: {}", localchannel);
                    } catch (Exception e) {
                        logger.error("❌ Failed to stop music on channel: {} - {}", localchannel, e.getMessage(), e);
                    }
                } else {
                    logger.info("ℹ Skipping channel (not Local/1000): {}", localchannel);
                }
            }, executor);

            futures.add(future);
        }

        // Wait for all parallel tasks to complete
        CompletableFuture<Void> allFutures = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
        try {
            allFutures.join();
            logger.info("✅ Completed parallel stopMusic tasks for all channels.");
        } catch (Exception ex) {
            logger.error("❌ Error while waiting for parallel stopMusic tasks: {}", ex.getMessage(), ex);
        } finally {
            executor.shutdown();
        }
    }

    public void clearAllEntriesForChannelOrConfId(String target) {

        logger.info("Inside clearAllEntriesForChannelOrConfId {} ", target);
        if (target == null || target.trim().isEmpty()) return;

        Predicate<String> containsTarget = s -> s != null && s.contains(target);


        channelStatus.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()));
        callStatus.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()) || containsTarget.test(entry.getValue()));

        ringallChannels.entrySet().removeIf(entry ->
                containsTarget.test(entry.getKey()) ||
                        entry.getValue().entrySet().stream().anyMatch(e ->
                                containsTarget.test(e.getKey()) || containsTarget.test(e.getValue()))
        );

        callStatusEventMap.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()));
        CallQueueMap.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()));

        confChannels.entrySet().removeIf(entry ->
                containsTarget.test(entry.getKey()) ||
                        entry.getValue().stream().anyMatch(containsTarget)
        );

        inboundCallStatus.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()) || containsTarget.test(entry.getValue()));
        hangUpCheck.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()) || containsTarget.test(entry.getValue()));

        alreadyPushforSame.removeIf(containsTarget);

        ChanSpyChannelForHangUp.entrySet().removeIf(entry ->
                containsTarget.test(entry.getKey()) ||
                        entry.getValue().stream().anyMatch(containsTarget)
        );
        progressiveCallStatus.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()) || containsTarget.test(entry.getValue()));


        aiCallTransferChannelsMap.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()) || containsTarget.test(entry.getValue()));


        callUuidforInbound.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()) || containsTarget.test(entry.getValue()));
        channelVarMap.entrySet().removeIf(entry ->
                containsTarget.test(entry.getKey()) ||
                        entry.getValue().entrySet().stream().anyMatch(e ->
                                containsTarget.test(e.getKey()) || containsTarget.test(e.getValue()))
        );

        agentRoutingCountHandling.entrySet().removeIf(entry ->
                containsTarget.test(entry.getKey()) ||
                        entry.getValue().entrySet().stream().anyMatch(e ->
                                containsTarget.test(e.getKey()) || containsTarget.test(String.valueOf(e.getValue())))
        );
        forWelcome.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()));
        inboundCallMap.entrySet().removeIf(entry -> containsTarget.test(entry.getKey()));

        logger.info("[✅] Cleared entries related to '{}'", target);
        logger.info("Map sizes after cleanup:");
        logger.info("channelVarMap: {}", channelVarMap.size());
        logger.info("channelStatus: {}", channelStatus.size());
        logger.info("callStatus: {}", callStatus.size());
        logger.info("ringallChannels: {}", ringallChannels.size());
        logger.info("callStatusEventMap: {}", callStatusEventMap.size());
        logger.info("CallQueueMap: {}", CallQueueMap.size());
        logger.info("confChannels: {}", confChannels.size());
        logger.info("inboundCallStatus: {}", inboundCallStatus.size());
        logger.info("hangUpCheck: {}", hangUpCheck.size());
        logger.info("alreadyPushforSame: {}", alreadyPushforSame.size());
        logger.info("ChanSpyChannelForHangUp: {}", ChanSpyChannelForHangUp.size());
        logger.info("progressiveCallStatus : {} ", progressiveCallStatus.size());
        logger.info("aiCallTransferChannelsMap : {} ", aiCallTransferChannelsMap.size());
        logger.info("callUuidforInbound : {} ", callUuidforInbound.size());
        logger.info("agentRoutingCountHandling : {} ", agentRoutingCountHandling.size());
        logger.info(" forWelcome : {} ", forWelcome.size());
        logger.info(" inboundCallMap : {} ", inboundCallMap.size());
        Runtime runtime = Runtime.getRuntime();
        long free = runtime.freeMemory() / (1024 * 1024);
        long total = runtime.totalMemory() / (1024 * 1024);
        long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        long max = runtime.maxMemory() / (1024 * 1024);

        logger.info("🔍 JVM Memory Usage (MB) — Used: {}, Free: {}, Total: {}, Max: {}", used, free, total, max);
    }

    //today
    @Scheduled(cron = "0 20 0 * * ?") // Runs every day at 12:20 AM
    public void clearMapsAndLog() {
        logger.info("[✅] Scheduled cleanup started at 12:20 AM");

        // Set all maps/sets = null
        channelVarMap.clear();
        channelStatus.clear();
        callStatus.clear();
        ringallChannels.clear();
        callStatusEventMap.clear();
        CallQueueMap.clear();
        confChannels.clear();
        inboundCallStatus.clear();
        hangUpCheck.clear();
        alreadyPushforSame.clear();
        ChanSpyChannelForHangUp.clear();
        progressiveCallStatus.clear();
        aiCallTransferChannelsMap.clear();
        callUuidforInbound.clear();
        agentRoutingCountHandling.clear();
        forWelcome.clear();
        inboundCallMap.clear();

        logger.info("channelVarMap: {}", channelVarMap.size());
        logger.info("channelStatus: {}", channelStatus.size());
        logger.info("callStatus: {}", callStatus.size());
        logger.info("ringallChannels: {}", ringallChannels.size());
        logger.info("callStatusEventMap: {}", callStatusEventMap.size());
        logger.info("CallQueueMap: {}", CallQueueMap.size());
        logger.info("confChannels: {}", confChannels.size());
        logger.info("inboundCallStatus: {}", inboundCallStatus.size());
        logger.info("hangUpCheck: {}", hangUpCheck.size());
        logger.info("alreadyPushforSame: {}", alreadyPushforSame.size());
        logger.info("ChanSpyChannelForHangUp: {}", ChanSpyChannelForHangUp.size());
        logger.info("progressiveCallStatus : {} ", progressiveCallStatus.size());
        logger.info("aiCallTransferChannelsMap : {} ", aiCallTransferChannelsMap.size());
        logger.info("callUuidforInbound : {} ", callUuidforInbound.size());
        logger.info("agentRoutingCountHandling : {} ", agentRoutingCountHandling.size());
        logger.info(" forWelcome : {} ", forWelcome.size());
        logger.info(" inboundCallMap : {} ", inboundCallMap.size());
        logger.info("✅ All maps and sets have been reset to null.");

        Runtime runtime = Runtime.getRuntime();
        long free = runtime.freeMemory() / (1024 * 1024);
        long total = runtime.totalMemory() / (1024 * 1024);
        long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        long max = runtime.maxMemory() / (1024 * 1024);

        logger.info("🔍 JVM Memory Usage (MB) — Used: {}, Free: {}, Total: {}, Max: {}", used, free, total, max);
    }

    public void asyncCleanupChannelAndConference(String channel, String conferenceId) {
        logger.info("🔄 Starting async cleanup for channel: {}, conferenceId: {}", channel, conferenceId);
        try {
            List<CompletableFuture<Void>> tasks = new ArrayList<>();

//            tasks.add(CompletableFuture.runAsync(() -> removeChannelIdfromQueue(channel)));
//            tasks.add(CompletableFuture.runAsync(() -> kickAllParticipants(conferenceId)));
//            tasks.add(CompletableFuture.runAsync(() -> clearAllEntriesForChannelOrConfId(conferenceId)));
//            tasks.add(CompletableFuture.runAsync(() -> clearAllEntriesForChannelOrConfId(channel)));

            tasks.add(CompletableFuture.runAsync(() -> {
                try {
                    removeChannelIdfromQueue(channel);
                } catch (Exception e) {
                    logger.error("❌ Error in removeChannelIdfromQueue for channel={}: {}", channel, e.getMessage(), e);
                }
            }));

            tasks.add(CompletableFuture.runAsync(() -> {
                try {
                    kickAllParticipants(conferenceId);
                } catch (Exception e) {
                    logger.error("❌ Error in kickAllParticipants for conferenceId={}: {}", conferenceId, e.getMessage(), e);
                }
            }));

            tasks.add(CompletableFuture.runAsync(() -> {
                try {
                    clearAllEntriesForChannelOrConfId(conferenceId);
                } catch (Exception e) {
                    logger.error("❌ Error in clearAllEntriesForChannelOrConfId for conferenceId={}: {}", conferenceId, e.getMessage(), e);
                }
            }));

            tasks.add(CompletableFuture.runAsync(() -> {
                try {
                    clearAllEntriesForChannelOrConfId(channel);
                } catch (Exception e) {
                    logger.error("❌ Error in clearAllEntriesForChannelOrConfId for channel={}: {}", channel, e.getMessage(), e);
                }
            }));


            CompletableFuture<Void> combined = CompletableFuture.allOf(tasks.toArray(new CompletableFuture[0]));

            combined.whenComplete((result, ex) -> {
                if (ex != null) {
                    logger.error("❌ Cleanup failed for channel: {}, conf: {}. Reason: {}", channel, conferenceId, ex.getMessage(), ex);
                } else {
                    logger.info("✅ Async cleanup completed for channel: {}, conferenceId: {}", channel, conferenceId);
                }
            });
        } catch (Exception e) {
            logger.error("❌ Cleanup failed for channel: {}, conf: {}. Reason: {}", channel, conferenceId, e.getMessage(), e);
        }
    }

    public String getTenantIdbyChannel(String channel) {
        logger.info("On get TenantId by Channel {} ", channel);
        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("⚠️ getTenantIdbyChannel called with null or empty channel.");
            return null;
        }

        Map<String, String> vars = channelVarMap.get(channel);

        if (vars == null) {
            logger.info("No variables found for channel: {}", channel);
            return null;
        }

        String tenantId = vars.get("tenantId");

        if (tenantId != null) {
            logger.info("Found tenantId [{}] for channel [{}]", tenantId, channel);
        } else {
            logger.info("TenantId not found for channel: {}", channel);
        }

        return tenantId;
    }

    public boolean isAMIChannel(String channel) {
        logger.info("On isAMIChannel for Channel [{}]", channel);

        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("⚠️ isAMIChannel called with null or empty channel.");
            return false;
        }

        Map<String, String> vars = channelVarMap.get(channel);
        if (vars == null) {
            logger.info("No variables found for channel: {}", channel);
            return false;
        }

        String ami = vars.get("AMI");

        if (ami != null && !ami.trim().isEmpty()) {
            logger.info("✅ Found AMI variable [{}] for channel [{}]", ami, channel);
            return true;
        } else {
            logger.info("❌ AMI variable not found for channel: {}", channel);
            return false;
        }
    }

    public String getTenantIdbyChannelforAI(String channel) {
        logger.info("On get TenantId by AI Channel {} ", channel);
        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("⚠️ getTenantIdbyChannel called with null or empty channel.");
            return null;
        }

        Map<String, String> vars = channelVarMap.get(channel);

        if (vars == null) {
            logger.info("No variables found for channel: {}", channel);
            return null;
        }

        String tenantId = vars.get("__tenantid");

        if (tenantId != null) {
            logger.info("Found tenantId [{}] for channel [{}]", tenantId, channel);
        } else {
            logger.info("TenantId not found for channel: {}", channel);
        }

        return tenantId;
    }


    public boolean isOnHold(String channel, String conferenceId) {
        logger.info("Checking isOnHold: channel='{}', conferenceId='{}'", channel, conferenceId);

        List<String> channels = confChannels.get(conferenceId);

        boolean isOnHold = channels.contains(channel) && channels.contains("Local/999@mohinject");
        logger.info("isOnHold result for channel='{}', conferenceId='{}' => {}", channel, conferenceId, isOnHold);

        return isOnHold;
    }

    public String hangup(String channel) {
        try {
            logger.info("Attempting to hang up channel: {}", channel);
            HangupAction hangupAction = new HangupAction();
            hangupAction.setChannel(channel); //
            ManagerResponse response = asteriskManagerConnection().sendAction(hangupAction);
            logger.info("Channel [{}] hangup successful. Message: {}", channel, response.getMessage());
            return response.getResponse();
        } catch (Exception e) {
            logger.error("Error while hanging up channel [{}]: {}", channel, e.getMessage(), e);
            return "error";
        }
    }

    public void attemptAgentDialAsync(String channel) {
        int maxAttempts = 3;
        int retryDelaySeconds = 5;


        Runnable task = new Runnable() {
            private int attempt = 1;

            @Override
            public void run() {
                try {

                    if (!aiCallTransferChannelsMap.containsKey(channel) && !aiCallTransferChannelsMap.containsValue(channel)) {
                        logger.info("Channel '{}' NOT found in map. Exiting on connecting agent...", channel);
                        return;
                    }


                    String tenantId = getTenantIdbyChannelforAI(channel);
                    if (tenantId == null || tenantId.trim().isEmpty()
                            || tenantId.equalsIgnoreCase("null")
                    ) {
                        tenantId = audioSocketTenantId;
                    }

                    String availableAgent = asteriskService.getAvailableAgentforAI(tenantId);


                    if (availableAgent == null || availableAgent.trim().isEmpty()) {
                        // Handle no agent found case
                        logger.warn("⚠️ No available agent for AI (tenantId={}).", getTenantIdbyChannelforAI(channel));
                    } else {
                        // Proceed with available agent
                        logger.info("✅ Available agent: {}", availableAgent);
                    }

                    if (availableAgent != null && !availableAgent.trim().isEmpty() && !"null".equalsIgnoreCase(availableAgent)) {
                        logger.info("✅ Valid agent '{}' found on attempt {}. Dialing now...", availableAgent, attempt);


//                        sendCrmDataToSipHeader(directInboundCall, channel);

                        dialActualAgent(channel, availableAgent);
                        // Exit: no further retries
                        return;
                    }

                    if (attempt < maxAttempts) {
                        logger.warn("⚠️ Attempt {}: No agent found. Will retry in {} seconds...", attempt, retryDelaySeconds);
                        attempt++;
                        executorService.schedule(this, retryDelaySeconds, TimeUnit.SECONDS);
                    } else {
                        logger.error("❌ All {} attempts exhausted. No agent available for channel: {}", maxAttempts, channel);
                        hangup(channel);
                    }
                } catch (Exception e) {
                    logger.error(" Error on attempt {} while checking/dialing agent: {}", attempt, e.getMessage(), e);
                }
            }
        };

        executorService.execute(task); // Start the first attempt immediately
    }


    private void dialActualAgent(String inboundChannel, String availableAgent) throws Exception {
        if (inboundChannel == null || availableAgent == null) {
            logger.warn("❌ Cannot dial: inboundChannel or availableAgent is null. inboundChannel={}, availableAgent={}",
                    inboundChannel, availableAgent);
            return;
        }

        if (!aiCallTransferChannelsMap.containsKey(inboundChannel) && !aiCallTransferChannelsMap.containsValue(inboundChannel)) {
            logger.info("Channel '{}' NOT found in map. Exiting on connecting agent...", inboundChannel);
            return;
        }


        String uuid = callUuidforInbound != null ? callUuidforInbound.getOrDefault(inboundChannel, UUID.randomUUID().toString()) : null;
        String physicalAgent = "PJSIP/" + availableAgent;

//        uuid = UUID.randomUUID().toString();
        logger.info("📞 Dialing agent. Inbound Channel: {}, UUID: {}", inboundChannel, uuid);
        logger.info("🎯 Agent Target: {}", physicalAgent);

        try {
            AgiAction agiAction = new AgiAction();
            agiAction.setChannel(inboundChannel);
            agiAction.setCommand("EXEC Dial " + physicalAgent + ",,b(demo-transfered-call^addheader^1^(" + uuid + "))");
//b(demo-transfered-call^addheader^1)"
            agiAction.setActionId(uuid);
//
//            String json = buildCrmDataJsonForSipHeader(inboundCallObject.get(inboundChannel));
//            originateAndBridgeAgentToCustomer(inboundChannel,physicalAgent,"bridge-agent",json);
            ManagerResponse response = asteriskManagerConnection().sendAction(agiAction);

            if (response != null) {
                logger.info("✅ AGI Dial Response: {}", response.toString());
            } else {
                logger.warn("⚠️ Received null response from AGI action.");
            }
        } catch (Exception e) {
            logger.error("🔥 Exception while dialing actual agent. inboundChannel={}, agent={}, error={}",
                    inboundChannel, availableAgent, e.getMessage());
        }
        logger.info("📌 Dial complete. Action ID: {}, Channel: {}", uuid, inboundChannel);
    }

    public void updateAgentRoutingCount(String customerChannel, String rawChannel) {
        try {
            logger.info("On update Agent Routing Count customer {} and pbx channel {} ", customerChannel, rawChannel);
            if (customerChannel == null || customerChannel.isEmpty()) {
                logger.warn("Skipping update: customerChannel is null or empty.");
                return;
            }

            if (rawChannel == null || rawChannel.isEmpty()) {
                logger.warn("Skipping update: rawChannel is null or empty. customerChannel={}", customerChannel);
                return;
            }

            // Extract extension from raw channel (e.g., "PJSIP/3920-xxxx" -> "3920")
            String[] parts = rawChannel.split("[/-]");
            if (parts.length < 2) {
                logger.warn("Invalid rawChannel format: {} for customerChannel={}", rawChannel, customerChannel);
                return;
            }

            String extension = parts[1];

            // Ensure outer map exists
            Map<String, Integer> innerMap =
                    agentRoutingCountHandling.computeIfAbsent(customerChannel, k -> new ConcurrentHashMap<>());

            // Insert if not present or null, else increment
            innerMap.compute(extension, (ext, count) -> {
                if (count == null) {
                    logger.info("Extension {} not present for customerChannel={}, initializing count=1",
                            extension, customerChannel);
                    return 1;
                } else {
                    int newVal = count + 1;
                    logger.info("Incrementing extension {} for customerChannel={}, oldCount={}, newCount={}",
                            extension, customerChannel, count, newVal);
                    return newVal;
                }
            });

            int updatedValue = innerMap.getOrDefault(extension, 0);
            logger.info("Updated routing count: customerChannel={}, extension={}, newCount={}",
                    customerChannel, extension, updatedValue);

        } catch (Exception e) {
            logger.error("Error updating agent routing count. customerChannel={}, rawChannel={}",
                    customerChannel, rawChannel, e.getMessage());
        } finally {
            logger.info("Update Agent Routing on Redis for customer {} ", customerChannel);
            redisService.updateAgentRoutingCount(customerChannel, agentRoutingCountHandling.computeIfAbsent(customerChannel, k -> new ConcurrentHashMap<>()));
        }
    }

    public int getRoutingCount(String customerChannel, String rawChannel) {
        try {
            if (customerChannel == null || rawChannel == null) {
                return 0;
            }
            String[] parts = rawChannel.split("[/-]");
            if (parts.length < 2) {
                logger.warn("Invalid rawChannel format: {} for customerChannel={}", rawChannel, customerChannel);
                return 0;
            }

            String extension = parts[1];

            int count = agentRoutingCountHandling
                    .getOrDefault(customerChannel, Map.of())
                    .getOrDefault(extension, 0);

            logger.info("Fetch routing count: customerChannel={}, extension={}, count={}",
                    customerChannel, extension, count);

            return count;
        } catch (Exception e) {
            logger.error("Error fetching routing count. customerChannel={}, rawChannel={}",
                    customerChannel, rawChannel);
            return 0;
        }
    }


    public void pushQueue(String customerChannel, String conferenceId) {

        logger.info("Customer channel: {} is answered", customerChannel);
        DialEndEvent dialEndEvent = null;

        if (forWelcome != null && forWelcome.containsKey(customerChannel)) {
            dialEndEvent = forWelcome.get(customerChannel);

            if (dialEndEvent != null) {
                logger.info("DialEndEvent found for channel {} -> {}", customerChannel, dialEndEvent);
            } else {
                logger.warn("DialEndEvent is null for channel {}", customerChannel);
            }
        } else {
            logger.warn(" forWelcome map is null or does not contain key: {}", customerChannel);
        }


        try {
            logger.info("Start to Play Music on the Customer channel and tenantId : " + getTenantIdbyChannel(customerChannel));
            String val = asteriskService.playMusicHoldOnQueue(conferenceId, getTenantIdbyChannel(customerChannel));
            logger.info("Play Music on the Customer channel {} ", val);
        } catch (Exception e) {
            logger.error("Error in conference setup: {}", e.getMessage(), e);
        }

        CallQueue callQueue = new CallQueue();
        MessageAgent messageAgent = new MessageAgent();
        callQueue.setCallId(customerChannel);
        callQueue.setDnisNo(dialEndEvent.getConnectedLineNum());

        // Create conference bridge for customer


        Map<String, String> varMap = null;
        String queueName;
        String actionId = "defaultAction";
        String redisQueue = null;
        String callMode = null;

        if (channelVarMap != null && channelVarMap.containsKey(customerChannel)) {
            varMap = channelVarMap.get(customerChannel);
            redisQueue = getQueueName(varMap);

            if (varMap != null) {
                queueName = varMap.getOrDefault("queueName", "defaultQueue");
                actionId = varMap.getOrDefault("actionId", "defaultAction");
                String actionidforUI = varMap.getOrDefault("actionidforUI", "defaultAction");
                String campaignId = varMap.getOrDefault("campaignId", "defaultCampaign");
                String strategy = varMap.getOrDefault("strategy", "defaultStrategy");
                String campaignName = varMap.getOrDefault("campaignName", "defaultCampaign");
                callMode = varMap.getOrDefault("callMode", "defaultMode");
                String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultId");
                String customerNo = varMap.getOrDefault("customerNo", "unknown");
                conferenceId = varMap.getOrDefault("conferenceId", "defaultConference");
                String tenantId = varMap.getOrDefault("tenantId", "tenantId");
                logger.info("HandleCustomerAnswer -> VarMap values: queueName={}, actionIdForUI={}, campaignId={}, strategy={}, callMode={}, callUniqueId={}, customerNo={}, actionID={} , tenantId={}",
                        queueName, actionidforUI, campaignId, strategy, callMode, callUniqueId, customerNo, actionId, tenantId);


                // Set callQueue properties
                callQueue.setConferenceId(conferenceId);
                callQueue.setCampaignId(campaignId);
                callQueue.setQueueName(queueName);
                callQueue.setActionId(actionidforUI);
                callQueue.setStrategy(strategy);
                callQueue.setCallUniqueId(callUniqueId);
                callQueue.setAniNo(customerNo);
                callQueue.setTenantId(tenantId);

                // Set messageAgent properties
                messageAgent.setSkillset(queueName);
                messageAgent.setCampaignId(campaignId);
                messageAgent.setType("OutBound");
                messageAgent.setTenantId(tenantId);
                messageAgent.setStrategy(strategy);

                conferenceTransferService.customerDetails(channelVarMap.get(customerChannel), conferenceId);


                if (redisQueue != null) {
                    try {
//                            logger.info("updating on the queue metric call answer by customer in queue now ");
                        logger.info("updateQueueMetrics Is customer {} and callStatus {} and queueName {} and redisQueue {}", "CUSTOMER", callStatus, queueName, redisQueue);
                        redisService.updateQueueMetrics(redisQueue, "CUSTOMER", queueName, conferenceTransferService.getQueueCountbySkillSet(queueName, getTenantIdbyChannel(customerChannel)), getTenantIdbyChannel(customerChannel));
                    } catch (Exception e) {
                        logger.error("Error updating Redis queue metrics: {}", e.getMessage(), e);
                    }
                }
                try {
                    if (!actionId.equalsIgnoreCase("defaultAction")) {
                        queueenter qe = new queueenter(new Object());
                        qe.setCustomer(customerNo);
                        qe.setActionid(actionId);
                        qe.setCalluniqueid(callUniqueId);
                        qe.setCampaignname(campaignName);
                        qe.setQueue(queueName);
                        qe.setCallmode(callMode);
                        qe.setQueueentertime(LocalDateTime.now().toString());
                        qe.setSkillset(queueName);
                        qe.setTenantId(tenantId);
                        logger.info("Customer {} entering queue {}", customerNo, queueName);
                        asteriskService.queueenterdetails(qe);
                    } else {
                        logger.warn("Action ID is default for channel: {} on queueenter ", customerChannel);
                    }
                } catch (Exception e) {
                    logger.error("Error creating queue enter details: {}", e.getMessage(), e);
                }
            } else {
                queueName = "defaultQueue";
                logger.warn("No VarSet data found for channel: {}", customerChannel);
            }
        } else {
            queueName = "defaultQueue";
        }

        Date dateReceived = dialEndEvent.getDateReceived();
        LocalDateTime ldt = dateReceived.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime();
        String callStartedTime = ldt.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));

        callQueue.setEnterIntoSystem(callStartedTime);
        callQueue.setType("Outbound");


        channelVarMap
                .computeIfAbsent(customerChannel, k -> new ConcurrentHashMap<>())
                .put("enterInSystem", callStartedTime);
        CallQueueMap.put(customerChannel, callQueue);

        logger.info("Handling the queue details {}, for Predictive or OutBound channel {} ", callQueue.toString(), customerChannel);


        if (
                (!queueName.equalsIgnoreCase("defaultQueue") || redisQueue != null)
                        &&
                        (callMode != null && (callMode.equalsIgnoreCase("Predictive")
                                ||
                                callMode.equalsIgnoreCase("InBound")
                        )
                        )) {
            CompletableFuture.runAsync(() -> {
                try {
                    logger.info("Processing call into queue: {}", queueName);
                    asteriskService.onCallReceived(customerChannel, queueName, messageAgent, callQueue);
                } catch (IOException e) {
                    logger.error("Error in onCallReceived: {}", e.getMessage(), e);
                } catch (Exception e) {
                    logger.error("Unexpected error in onCallReceived: {}", e.getMessage(), e);
                }
            }, Executors.newCachedThreadPool());

            logger.info("After On call Received method");


            try {
                if (actionId != null) {
                    String actionID = extractActionId(actionId);
                    logger.info("Update call status on the call on the status {}", actionId);
                    asteriskService.updateCallStatus(customerChannel, dialEndEvent.getDialStatus(), actionID);
                }
            } catch (Exception e) {
                logger.error("Error updating call status: {}", e.getMessage(), e);
            }

            CompletableFuture.runAsync(() -> {
                try {
                    if (!messageAgent.getType().equalsIgnoreCase("OutBound")) {


                        messageAgent.setCampaignId(null);
                        messageAgent.setType("InBound");


                        String result = queueService.pushToQueueAgent(messageAgent);
                        logger.info("HandleCustomerAnswer is InBound -> Status from push to queue for one call handled on the queue: {}", result);

                    } else if (messageAgent != null &&
                            messageAgent.getSkillset() != null && !messageAgent.getSkillset().isEmpty() &&
                            messageAgent.getCampaignId() != null && !messageAgent.getCampaignId().isEmpty() &&
                            messageAgent.getStrategy() != null && !messageAgent.getStrategy().isEmpty() &&
                            messageAgent.getType() != null && !messageAgent.getType().isEmpty()) {

//                            String val = queueService.pushToQueueAgent(messageAgent);
                        String result = queueService.pushToQueueAgent(messageAgent);
                        logger.info("HandleCustomerAnswer -> Status from push to queue for one call handled on the queue: {}", result);

                    } else {

                        logger.info("HandleCustomerAnswer -> Status: Missing or empty required fields in messageAgent");
                    }

                } catch (Exception e) {
                    logger.error("Error in push to queue: {}", e.getMessage(), e);
                }
            }, Executors.newCachedThreadPool());
        } else {
            logger.info("Using default queue. No queue agent push required.");
        }
    }


}



