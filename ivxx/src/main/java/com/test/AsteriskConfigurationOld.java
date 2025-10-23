//package com.test;
//
//
//import com.cognicx.ivx.Dto.CallQueue;
//import com.cognicx.ivx.Request.MessageAgent;
//import com.cognicx.ivx.Request.UpdateAutoCallRequest;
//import com.cognicx.ivx.ami.connectagent;
//import com.cognicx.ivx.ami.customerdisconnect;
//import com.cognicx.ivx.ami.dialagent;
//import com.cognicx.ivx.ami.queueenter;
//import com.cognicx.ivx.asterisk.customEvent.UserEventConnectAgent;
//import com.cognicx.ivx.asterisk.customEvent.direct_inbound_call;
//import com.cognicx.ivx.asterisk.customEvent.usereventpredictivecall;
//import com.cognicx.ivx.controller.CampaignController;
//import com.cognicx.ivx.queue.QueueService;
//import com.cognicx.ivx.service.AsteriskService;
//import com.cognicx.ivx.service.RedisService;
//import com.cognicx.ivx.service.impl.ConferenceTransferService;
//import org.asteriskjava.live.*;
//import org.asteriskjava.manager.ManagerConnection;
//import org.asteriskjava.manager.ManagerEventListener;
//import org.asteriskjava.manager.TimeoutException;
//import org.asteriskjava.manager.event.*;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//
//import java.io.IOException;
//import java.time.Duration;
//import java.time.LocalDateTime;
//import java.util.HashMap;
//import java.util.Map;
//import java.util.concurrent.*;
//
//@Configuration
//public class AsteriskConfigurationOld implements ManagerEventListener, AsteriskServerListener {
//
//    private static final Logger logger = LoggerFactory.getLogger(AsteriskConfigurationOld.class);
//    private final QueueService queueService;
//    private final ConcurrentMap<String, Map<String, String>> channelVarMap = new ConcurrentHashMap<>();
//    private final Map<String, Boolean> channelStatus = new ConcurrentHashMap<>();
//
//    private final Map<String, String> callStartTime = new ConcurrentHashMap<>();
//
//    @Autowired
//    AsteriskService asteriskService;
//
//    @Autowired
//    CampaignController campaignService;
//
//    @Autowired
//    ConferenceTransferService conferenceTransferService;
//
//    @Autowired
//    RedisService redisService;
//
//    @Value("${asterisk.manager.host}")
//    private String host;
//    @Value("${asterisk.manager.port}")
//    private int port;
//    @Value("${asterisk.manager.username}")
//    private String username;
//    @Value("${asterisk.manager.password}")
//    private String password;
//
//
//    @Autowired
//    public AsteriskConfigurationOld(QueueService queueService) {
//        this.queueService = queueService;
//    }
//
//    @Bean
//    public ManagerConnection asteriskManagerConnection() throws Exception {
//        AsteriskServer asteriskServer = new DefaultAsteriskServer("44.193.143.42", 5038, "amiuser", "572b73c31395ea2e97e9742df8791535");
//        ManagerConnection managerConnection = asteriskServer.getManagerConnection();
//        try {
//            managerConnection.login();
//            logger.info("Asterisk is Connected Successfully...");
//            managerConnection.addEventListener(this);
//            managerConnection.setSocketTimeout(30000);
//            managerConnection.registerUserEventClass(direct_inbound_call.class);
//            managerConnection.registerUserEventClass(usereventpredictivecall.class);
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//        return managerConnection;
//    }
//
//    private final ExecutorService eventExecutor = Executors.newFixedThreadPool(10); // Tune based on CPU/Load
//
//    @Override
//    public void onManagerEvent(ManagerEvent event) {
//        // Delegate event processing to background thread
//        eventExecutor.submit(() -> process(event));
//    }
//
//
//    public void process(ManagerEvent event) {
//        logger.info("Event at Thread : {}", Thread.currentThread().getName());
//        try {
//            if (event instanceof UserEvent userEvent) {
//                logger.info("UserEvent received: {}", userEvent);
//
//                if (userEvent instanceof direct_inbound_call) {
//                    direct_inbound_call callDial = (direct_inbound_call) event;
//                    logger.info("Direct Inbound Call Event Invoked: {}", callDial);
//                    try {
////                        asteriskService.dialToagentExt(callDial);
//                        CallQueue callQueue = new CallQueue();
//                        callQueue.setCallId(callDial.getInboundcallerchannelid());
//                        callQueue.setAniNo(callDial.getCustomer());
//                        callQueue.setDnisNo(callDial.getCalleridnum());
//                        callQueue.setQueueName("InBound");
//                        callQueue.setEnterIntoSystem(callDial.getEnterInSystem());
//                        callQueue.setType("InBound");
//                        if (callDial.getExten().equalsIgnoreCase("+911213105618")) {
//                            CompletableFuture.runAsync(() -> {
//                                try {
//                                    asteriskService.playPromptOrMusic(callDial.getInboundcallerchannelid());
//                                } catch (IOException e) {
//                                    throw new RuntimeException(e);
//                                }
//                            });
//                            CompletableFuture.runAsync(() -> queueService.pushToQueue(callQueue));
//                        } else {
//                            logger.info("Call from diff DID Number " + callDial.getExten());
//                        }
//                    } catch (Exception e) {
//                        logger.error("Error while processing Direct Inbound Call: {}", e.getMessage(), e);
//                    }
//                    logger.info("Processed Direct Inbound Call to connect an agent.");
//                } else if (userEvent instanceof usereventpredictivecall predictiveEvent) {
//                    logger.info("Predictive Call Event received: {}", predictiveEvent);
//                    logger.info("Details - CustomerNo: {}, Language: {}, EnterInSystem: {}, UniqueId: {}, ActionId: {}", predictiveEvent.getCustomerNo(), predictiveEvent.getLanguage(), predictiveEvent.getEnterInSystem(), predictiveEvent.getUniqueId(), predictiveEvent.getActionId());
//                    String variableValue = asteriskService.getChannelVariable(predictiveEvent.getChannel(), "calluid");
//                    logger.info("In Predictive Call Retrieved Variable Value: {}", variableValue);
//                }
//
//            } else if (event instanceof UserEventConnectAgent userEventConnectAgent) {
//                logger.info("UserEventConnectAgent : {}" + userEventConnectAgent);
//                logger.info("UserEventConnectAgent received. Caller ID: {}", userEventConnectAgent.getCalleridnum());
//            } else if (event instanceof VarSetEvent varSetEvent) {
//                String channel = varSetEvent.getChannel();
//                String variable = varSetEvent.getVariable();
//                String value = varSetEvent.getValue();
//                if (!channel.contains("AudioSocket")) {
//                    logger.info("VarSetEvent received: channel={}, variable={}, value={}", channel, variable, value);
//                    if (variable.equalsIgnoreCase("actionIdforCallFunction")) {
//                        asteriskService.setSupervisorCalldetailsforhangup(value, channel);
//                    }
//                    channelVarMap.computeIfAbsent(channel, k -> new ConcurrentHashMap<>()).put(variable, value);
//                }else{
//                    logger.info("AudioSocket VarSetEvent received: channel={}, variable={}, value={}", channel, variable, value);
//                }
//            } else if (event instanceof OriginateResponseEvent responseEvent) {
//                logger.info("OriginateResponseEvent received: {}", responseEvent);
//                String response = responseEvent.getResponse();
//                String channel = responseEvent.getChannel();
//                String context = responseEvent.getContext();
//                String exten = responseEvent.getExten();
//                String reasonCode = String.valueOf(responseEvent.getReason());
//                logger.info("Originate Response - Channel: {}, Exten: {}, Context: {}, Response: {}, Reason: {}", channel, exten, context, response, reasonCode);
//                if ("Success".equalsIgnoreCase(response)) {
//                    logger.info("Originate succeeded for channel: {}", channel);
//                } else {
//                    logger.warn("Originate failed. Reason: {}", reasonCode);
//                }
//            } else if (event instanceof DialBeginEvent dialBeginEvent) {
//                logger.info("DialBeginEvent received: {}", dialBeginEvent);
//                String channel = dialBeginEvent.getDestination();
//                if (!channel.contains("AudioSocket")) {
//                    try {
//                        String file = asteriskService.startRecording(dialBeginEvent, channelVarMap);
//                        logger.info("Call Recording is started for channel: {}", file);
//                    } catch (Exception e) {
//                        logger.error("Error while starting call recording: {} ", e.getMessage());
//                    }
//                }else{
//                    logger.info("AudioSocket DialBeginEvent received: {}", dialBeginEvent);
//                }
//                logger.info("Caller: {}, Destination: {}, DialStatus: {}", dialBeginEvent.getCallerIdNum(), dialBeginEvent.getDestination(), dialBeginEvent.getDialStatus());
//            } else if (event instanceof DialEndEvent dialEndEvent) {
//                logger.info("DialEndEvent received: {}", dialEndEvent);
////                CompletableFuture.runAsync(() -> asteriskService.updateCallStatus(dialEndEvent.getDestination(), dialEndEvent.getDialStatus(), dial));
//                logger.info("Caller: {}, Destination: {}, DialStatus: {}", dialEndEvent.getCallerIdNum(), dialEndEvent.getDestination(), dialEndEvent.getDialStatus());
//                String channel = dialEndEvent.getDestination();
//                if (!channel.contains("AudioSocket")) {
//                    String destinationChannel = dialEndEvent.getDestination();
//                    String dialStatus = dialEndEvent.getDialStatus();
//
//                    String campaignType = null;
//                    if (destinationChannel != null) {
//                        if (channelVarMap != null && channelVarMap.containsKey(destinationChannel)) {
//                            Map<String, String> varMap = channelVarMap.get(destinationChannel);
//                            campaignType = varMap.getOrDefault("campaignType", "predictive");
//                        }
//                    }
//                    if ("RING".contains(dialStatus) || "Ring".contains(dialStatus) || "Ringing".equalsIgnoreCase(dialStatus) && destinationChannel != null && destinationChannel.contains("PJSIP") && campaignType != null && campaignType.equalsIgnoreCase("predictive")) {
//                        String customerChannel = conferenceTransferService.getCustomerChannel(destinationChannel);
//                        if (customerChannel != null) {
//                            if (channelVarMap != null && channelVarMap.containsKey(customerChannel)) {
//                                Map<String, String> varMap = channelVarMap.get(customerChannel);
//                                String queueName = varMap.getOrDefault("queueName", "defaultQueue");
//                                String actionId = varMap.getOrDefault("actionId", "defaultAction");
//                                String campaignId = varMap.getOrDefault("campaignId", "defaultAction");
//                                String strategy = varMap.getOrDefault("strategy", "defaultAction");
//                                String campaignName = varMap.getOrDefault("campaignName", "defaultAction");
//                                String callMode = varMap.getOrDefault("callMode", "defaultAction");
//                                String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultAction");
//                                String customerNo = varMap.getOrDefault("customerNo", "defaultAction");
//                                logger.info("Retrieved from VarSet: queueName = {}, actionId = {} , campaignId = {} , strategy = {} ", queueName, actionId, campaignId, strategy);
//                                dialagent dialagent = new dialagent(new Object());
//                                dialagent.setCustomer(customerNo);
//                                dialagent.setActionid(actionId);
//                                dialagent.setCalluniqueid(callUniqueId);
//                                dialagent.setQueue(queueName); // skillset name
//                                dialagent.setCallmode(callMode); //
//                                dialagent.setCampaignid(campaignName);
//                                dialagent.setDialstart(LocalDateTime.now().toString());
//                                dialagent.setConnectedagent(destinationChannel);
//                                logger.info("Dialing the agent for this  customer channel {} ", customerChannel);
//                                asteriskService.dialagentdetails(dialagent);
//
//                            } else {
//                                logger.warn("No VarSet data found for channel: {}", destinationChannel);
//                            }
//                        } else {
//                            logger.info(" Customer channel is null , this agent channel : {} ", destinationChannel);
//                        }
//                    }
//                    if ("ANSWER".equalsIgnoreCase(dialStatus) && destinationChannel != null && campaignType != null && campaignType.equalsIgnoreCase("predictive")) {
//                        if ("ANSWER".equalsIgnoreCase(dialStatus)) {
//
//
//                            if (destinationChannel.contains("PJSIP")) {
//                                String conferenceId;
//                                String type;
//                                if (channelVarMap != null && channelVarMap.containsKey(destinationChannel)) {
//                                    conferenceId = channelVarMap.get(destinationChannel).get("conferenceId");
//                                    type = channelVarMap.get(destinationChannel).get("transferType");
//                                } else {
//                                    type = null;
//                                    conferenceId = null;
//                                }
//                                CompletableFuture.runAsync(() ->
////                                try {
////                                    if (conferenceId != null) {
//                                {
//                                    try {
//                                        String bridged = conferenceTransferService.bridgeIntoConf(destinationChannel, conferenceId, type);
//                                        logger.info("On this ConferenceRoom : {} , Agent Channel Connected : {} ", conferenceId, destinationChannel);
//                                        logger.info("Call got bridged with channel: {}", bridged);
//                                    } catch (IOException e) {
//                                        throw new RuntimeException(e);
//                                    } catch (TimeoutException e) {
//                                        throw new RuntimeException(e);
//                                    }
//                                });
////                                    }
////                                } catch (Exception e) {
////                                    logger.error("Error on bridging agent into conference {} ", conferenceId);
////                                }
////                            });
//
//
//                            }
//                            logger.info("Call answered on channel: {}", destinationChannel);
//                            String redisQueue = getQueueName(channelVarMap.get(destinationChannel));
//                            if (!destinationChannel.contains("PJSIP")) {
//                                callStartTime.put(destinationChannel, LocalDateTime.now().toString());
//                                logger.info("DialString is null or empty. So it initially call answered by customer processing.");
//                                channelStatus.put(destinationChannel, false);
//                                CallQueue callQueue = new CallQueue();
//                                MessageAgent messageAgent = new MessageAgent();
//                                callQueue.setCallId(destinationChannel);
////                            callQueue.setAniNo(dialEndEvent.getCallerIdNum());
//                                callQueue.setDnisNo(dialEndEvent.getConnectedLineNum());
//                                if (destinationChannel != null && !destinationChannel.contains("PJSIP")) {
//                                    String val = conferenceTransferService.originateToConfBridge(destinationChannel);
//                                    conferenceTransferService.customerDetails(channelVarMap.get(destinationChannel), val);
//                                    logger.info("Channel on the conf : {} ", val);
//                                    callQueue.setConferenceId(val);
//                                }
//                                Map<String, String> varMap = channelVarMap.get(destinationChannel);
//                                String queueName;
//                                String actionId;
//                                if (varMap != null) {
//                                    queueName = varMap.getOrDefault("queueName", "defaultQueue");
//                                    actionId = varMap.getOrDefault("actionId", "defaultAction");
//                                    String actionidforUI = varMap.getOrDefault("actionidforUI", "defaultAction");
//                                    String campaignId = varMap.getOrDefault("campaignId", "defaultAction");
//                                    String strategy = varMap.getOrDefault("strategy", "defaultAction");
//                                    String campaignName = varMap.getOrDefault("campaignName", "defaultAction");
//                                    String callMode = varMap.getOrDefault("callMode", "defaultAction");
//                                    String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultAction");
//                                    String customerNo = varMap.getOrDefault("customerNo", "defaultAction");
//                                    logger.info("Retrieved from VarSet: queueName = {}, actionId = {} , campaignId = {} , strategy = {} ", queueName, actionId, campaignId, strategy);
//                                    callQueue.setCampaignId(campaignId);
//                                    callQueue.setQueueName(queueName);
//                                    callQueue.setActionId(actionidforUI);
//                                    callQueue.setStrategy(strategy);
//                                    callQueue.setCallUniqueId(callUniqueId);
//                                    callQueue.setAniNo(customerNo);
//
//                                    messageAgent.setSkillset(queueName);
//                                    messageAgent.setCampaignId(campaignId);
//                                    messageAgent.setType("OutBound");
//                                    messageAgent.setTenantId("");
//                                    messageAgent.setStrategy(strategy);
//                                    queueenter qe = new queueenter(new Object());
//                                    qe.setCustomer(customerNo);
//                                    qe.setActionid(actionId);
//                                    qe.setCalluniqueid(callUniqueId);
//                                    qe.setCampaignname(campaignName);
//                                    qe.setQueue(queueName); // skillset name
//                                    qe.setCallmode(callMode); //
//                                    qe.setQueueentertime(LocalDateTime.now().toString());
//                                    logger.info("Customer on this channel {}, enter into this Queue {}", customerNo, queueName);
//                                    asteriskService.queueenterdetails(qe);
//
//                                } else {
//                                    actionId = null;
//                                    queueName = null;
//                                    logger.warn("No VarSet data found for channel: {}", destinationChannel);
//                                }
//                                callQueue.setEnterIntoSystem(dialEndEvent.getDateReceived().toString());
//                                callQueue.setType("Outbound");
//
//                                if (queueName.equalsIgnoreCase("defaultQueue") && redisQueue == null) {
//                                    logger.info("Default");
//                                } else {
//                                    CompletableFuture.runAsync(() -> {
//                                        try {
//                                            logger.info("On Call Received and into the queue logic...");
//                                            asteriskService.onCallReceived(destinationChannel, queueName, messageAgent, callQueue);
//                                        } catch (IOException e) {
//                                            logger.error("On Call Received Exception : {} ", e.getMessage());
//                                        }
//                                    });
//                                    redisService.updateQueueMetrics(redisQueue, "CUSTOMER");
//                                  try {
//                                      String[] parts = actionId.split("_");
//                                      String actionID = parts[0];
//                                      asteriskService.updateCallStatus(destinationChannel, dialStatus, actionID);
//                                  }catch(Exception e){
//                                      logger.error("On Call Received Exception : {} ", e.getMessage());
//                                  }
//                                    CompletableFuture.runAsync(() ->
//                                    {
//                                        try {
//                                            String val = queueService.pushToQueueAgent(messageAgent);
//                                            logger.info("Status from push to queue for one call handled on the queue {} ", val);
//                                        } catch (Exception e) {
//                                            logger.info("On push to Queue Exception : {} ", e.getMessage());
//                                        }
//                                    });
//
//
////                        CompletableFuture.runAsync(() -> queueService.pushToQueueAgent(queueName));
//
//                                }
//                            } else {
//                                logger.info("DialString is " + dialEndEvent.getDialString() + ", So this call is answered by agent.");
//                                String customerChannel = conferenceTransferService.getCustomerChannel(destinationChannel);
//                                if (customerChannel != null) {
//                                    if (channelVarMap != null && channelVarMap.containsKey(customerChannel)) {
//                                        Map<String, String> varMap = channelVarMap.get(customerChannel);
//                                        String queueName = varMap.getOrDefault("queueName", "defaultQueue");
//                                        String actionId = varMap.getOrDefault("actionId", "defaultAction");
//                                        String campaignId = varMap.getOrDefault("campaignId", "defaultAction");
//                                        String strategy = varMap.getOrDefault("strategy", "defaultAction");
//                                        String campaignName = varMap.getOrDefault("campaignName", "defaultAction");
//                                        String callMode = varMap.getOrDefault("callMode", "defaultAction");
//                                        String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultAction");
//                                        String customerNo = varMap.getOrDefault("customerNo", "defaultAction");
//                                        logger.info("Retrieved from VarSet: queueName = {}, actionId = {} , campaignId = {} , strategy = {} ", queueName, actionId, campaignId, strategy);
//                                        connectagent connectagent = new connectagent(new Object());
//                                        connectagent.setCustomer(customerNo);
//                                        connectagent.setActionid(actionId);
//                                        connectagent.setCalluniqueid(callUniqueId);
//                                        connectagent.setQueue(queueName); // skillset name
//                                        connectagent.setCallmode(callMode); //
//                                        connectagent.setCampaignid(campaignId);
//                                        connectagent.setCallconnect(LocalDateTime.now().toString());
//                                        connectagent.setConnectedagent(destinationChannel);
//                                        String[] parts = actionId.split("_");
//                                        String actionID = parts[0];
//                                        logger.info("Dialing the agent for this  customer channel {} ", customerChannel);
//                                        asteriskService.updateCallStatus(destinationChannel, "ANSWERED", actionID);
//                                        asteriskService.connectagentdetails(connectagent);
//                                    } else {
//                                        logger.warn("No VarSet data found for channel: {}", destinationChannel);
//                                    }
//                                } else {
//                                    logger.info(" Customer channel is null , this agent channel : {} ", destinationChannel);
//                                }
//
//
//                                redisService.updateQueueMetrics(redisQueue, "AGENT");
//                                channelStatus.put(customerChannel, true);
//                            }
//                        }
//                    } else if ("ANSWER".equalsIgnoreCase(dialStatus) && destinationChannel != null && campaignType != null && campaignType.equalsIgnoreCase("predictive") && destinationChannel.contains("PJSIP")) {
//                        logger.info("Call answered on channel: {} and it's progressive call ", destinationChannel, campaignType);
//                    }
////
//                }else{
//                    logger.info("Channel is dome other {} ",channel );
//                }
//
//            } else if (event instanceof DialStateEvent dialStateEvent) {
//                logger.info("DialStateEvent received: {}", dialStateEvent);
//                logger.info("DialStateEvent received: {}", dialStateEvent);
//                logger.info("Caller: {}, Destination: {}, DialStatus: {}", dialStateEvent.getCallerIdNum(), dialStateEvent.getDestChannel(), dialStateEvent.getDialStatus());
//            } else if (event instanceof NewExtenEvent newExtenEvent) {
//                logger.info("NewExtenEvent received: {}", newExtenEvent);
//            } else if (event instanceof DialEvent dialEvent) {
//                logger.info("DialEvent received: {}", dialEvent);
//                logger.info("Caller: {}, Destination: {}, DialStatus: {}", dialEvent.getCallerIdNum(), dialEvent.getDestination(), dialEvent.getDialStatus());
//            } else if (event instanceof DeviceStateChangeEvent deviceStateChangeEvent) {
//                logger.info("DeviceStateChangeEvent received: {}", deviceStateChangeEvent);
//                asteriskService.handleDeviceStateChange(deviceStateChangeEvent);
////            } else if (event instanceof HangupEvent hangup) {
////                if (channelStatus.containsKey(hangup.getChannel())) {
////                    boolean isAnsweredByAgent = channelStatus.get(hangup.getChannel());
////                    Map<String, String> varMap = null;
////                    if (channelVarMap.containsKey(hangup.getChannel())) {
////                        varMap= channelVarMap.get(hangup.getChannel());
////
////                    }
////                    if (isAnsweredByAgent) {
////                        logger.info("Call answered by agent.");
////                        logger.info("Update call status for answered call.");
////                        assert varMap != null;
////                        asteriskService.updateCallStatus(hangup.getChannel(),"ANSWERED",varMap.get("actionId"));
////                    } else {
////                        logger.info("Call answered by customer. and it marked as abandoned");
////                        assert varMap != null;
////                        asteriskService.updateCallStatus(hangup.getChannel(),"ABANDONED",varMap.get("actionId"));
////
////                    }
////                }
////                asteriskService.removeChannelFromTracking(hangup.getChannel());
////                logger.info("Hangup event: {}", hangup.getChannel());
////            }
////
//
//            } else if (event instanceof HangupEvent hangup) {
//
//
//                String channel = hangup.getChannel();
//
//                logger.info("Hangup event received for channel: {}", channel);
//
////
////                if (channel.contains("AudioSocket")) {
////                    continue; // valid only inside a loop
////                }
//
//
//                if (!channel.contains("AudioSocket")) {
//
//
//                    try {
//                        String status = asteriskService.stopRecording(channel);
//                        logger.info("Call Recording is stopped for channel: {}", status);
//                    } catch (Exception e) {
//                        logger.info("Exception on Call Recording is stopped for channel: {}", e.getMessage());
//                    }
//                    String callStatus = "NO ANSWER";
//
//                    if (!channel.contains("PJSIP")) {
//                        logger.info("Customer channel got hangup ..");
//                        conferenceTransferService.customerHangup(channel);
//                    }
//                    if (hangup.getCause().equals("16")) {
//                        callStatus = "ANSWERED";
//                    } else if (hangup.getCause().equals("17")) {
//                        callStatus = "BUSY";
//                    } else if (hangup.getCause().equals("21")) {
//                        callStatus = "FAILED";
//                    }
//                    try {
//
//                        if (!channel.contains("PJSIP")) {
//                            if (channelStatus.containsKey(channel)) {
//                                boolean isAnsweredByAgent = channelStatus.get(channel);
//                                Map<String, String> varMap = channelVarMap.getOrDefault(channel, new HashMap<>());
//                                String actionId = varMap.getOrDefault("actionId", "unknown");
//                                String cause = hangup.getCause() != null ? String.valueOf(hangup.getCause()) : "unknown";
//
//                                logger.info("Channel {} hangup with cause: {}", channel, cause);
//
//
//                                if (isAnsweredByAgent) {
//                                    logger.info("Call was answered by agent - marking as ANSWERED");
//                                    callStatus = "ANSWERED";
//                                } else {
//                                    callStatus = "ABANDONED";
//                                    String redisQueue = getQueueName(channelVarMap.get(channel));
//                                    if (redisQueue != null) {
//                                        redisService.updateQueueMetrics(redisQueue, callStatus);
//                                    }
//                                    logger.info("Call was not answered by agent - marking as {}", callStatus);
//                                }
//                            }
//                            String actionId = null;
//                            if (channel != null && !channel.contains("PJSIP")) {
//                                if (channelVarMap != null && channelVarMap.containsKey(channel)) {
//                                    Map<String, String> varMap = channelVarMap.get(channel);
//                                    String queueName = varMap.getOrDefault("queueName", "defaultQueue");
//                                    actionId = varMap.getOrDefault("actionId", "defaultAction");
//                                    String campaignId = varMap.getOrDefault("campaignId", "defaultAction");
//                                    String strategy = varMap.getOrDefault("strategy", "defaultAction");
//                                    String campaignName = varMap.getOrDefault("campaignName", "defaultAction");
//                                    String callMode = varMap.getOrDefault("callMode", "defaultAction");
//                                    String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultAction");
//                                    String customerNo = varMap.getOrDefault("customerNo", "defaultAction");
//
//                                    logger.info("Retrieved from VarSet: queueName = {}, actionId = {} , campaignId = {} , strategy = {} ", queueName, actionId, campaignId, strategy);
//
//                                    customerdisconnect customerdisconnect = new customerdisconnect(new Object());
//                                    if (callStatus.equalsIgnoreCase("ABANDONED")) {
//                                        customerdisconnect.setAbondoned("TRUE");
//                                    } else {
//                                        customerdisconnect.setAbondoned(null);
//                                    }
//                                    customerdisconnect.setActionid(actionId);
//                                    customerdisconnect.setCalldisconnect(LocalDateTime.now().toString());
//                                    customerdisconnect.setCallmode(callMode);
//                                    customerdisconnect.setCustomer(customerNo);
//                                    customerdisconnect.setCampaignid(campaignName);
//                                    customerdisconnect.setQueue(queueName);
//                                    customerdisconnect.setCalluniqueid(callUniqueId);
//                                    asteriskService.customerdisconnectdetails(customerdisconnect);
//                                    logger.info("Customer Channel got disconnect and the callstatus {} ", callStatus);
//                                } else {
//                                    logger.warn("No VarSet data found for channel: {}", channel);
//                                }
//                            } else {
//                                logger.info(" Customer channel is null , this agent channel : {} ", channel);
//                            }
//
//                            if (!hangup.getChannel().contains("PJSIP") && actionId.equals("defaultAction")) {
//
//                                try {
//                                    logger.info ("updateCallDetail");
//                                    UpdateAutoCallRequest updateCallDetRequest = getUpdateCallDetRequest(hangup);
//                                    updateCallDetRequest.setDialstatus(callStatus);
//                                    updateCallDetRequest.setDisposition(callStatus);
//                                    campaignService.updateCallDetailSP(updateCallDetRequest);
//                                }catch (Exception e){
//                                    logger.info("updateCallDetail "+e.getMessage());
//                                }
//                            }
//                        } else {
//                            logger.info("Channel {} not being tracked, no status update needed", channel);
//                        }
//                    } catch (Exception e) {
//                        logger.error("Error processing hangup event for channel {}: {}", channel, e.getMessage(), e);
//                    } finally {
//                        try {
//                            channelVarMap.remove(channel);
//                            asteriskService.removeChannelFromTracking(channel);
//                            CompletableFuture.runAsync(() -> {
//                                if (!channel.contains("PJSIP")) {
//                                    try {
//                                        String queueName = getQueueName(channelVarMap.get(channel));
//                                        String response = queueService.removeChannelId(channel, queueName);
//                                        logger.info("Remove Channel Id if Present in queue {} ", response);
//                                    } catch (Exception e) {
//                                        logger.info("Error on Remove Channel Id in queue {} ", e.getMessage());
//                                    }
//                                } else {
//                                    logger.info("It Agent channel {} from  hangup tracking", channel);
//                                }
//                            });
//                            logger.info("Removed channel {} from tracking", channel);
//                        } catch (Exception e) {
//                            logger.error("Error removing channel {} from tracking: {}", channel, e.getMessage());
//                        }
//                    }
//                } else {
//                    logger.info("Some other channel     {} got hangup", channel);
//                }
//            } else if (event instanceof MixMonitorStartEvent mixMonitorStartEvent) {
//                logger.info("Call Started Recording on the customer Channel : " + mixMonitorStartEvent.getChannel());
//                logger.info("MixMonitorStartEvent received: {}", mixMonitorStartEvent);
//            } else if (event instanceof MixMonitorStopEvent mixMonitorStopEvent) {
//                logger.info("Call Stopped Recording on the customer Channel : " + mixMonitorStopEvent.getChannel());
//                logger.info("MixMonitorStopEvent received: {}", mixMonitorStopEvent);
//            } else if (event instanceof HangupRequestEvent hangupRequestEvent) {
//                logger.info("HangupRequestEvent received: {}", hangupRequestEvent);
//            } else if (event instanceof ChannelTalkingStartEvent channelTalkingStartEvent) {
//                logger.info("ChannelTalkingStartEvent received: {}", channelTalkingStartEvent);
//            } else if (event instanceof ChannelTalkingStopEvent channelTalkingStopEvent) {
//                logger.info("ChannelTalkingStopEvent received: {}", channelTalkingStopEvent);
//            }
//
//        } catch (
//                Exception e) {
//            logger.info("Error : " + e);
//        }
//    }
//
//    private UpdateAutoCallRequest getUpdateCallDetRequest(HangupEvent hangup) {
//        UpdateAutoCallRequest updateCallDetRequest = new UpdateAutoCallRequest();
//        updateCallDetRequest.setHanguptext(hangup.getCauseTxt());
//        updateCallDetRequest.setHangupcode(hangup.getCause().toString());
//        if (channelVarMap != null && channelVarMap.containsKey(hangup.getChannel())) {
//            Map<String, String> varMap = channelVarMap.get(hangup.getChannel());
//            String actionId = varMap.getOrDefault("actionId", "defaultAction");
//            String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultAction");
//            String customerNo = varMap.getOrDefault("customerNo", "defaultAction");
//
//            updateCallDetRequest.setActionid(actionId);
//            updateCallDetRequest.setCalluniqueid(callUniqueId);
//            String pbx = conferenceTransferService.getPbxWithCustomer(hangup.getChannel());
//            updateCallDetRequest.setPbxExtn(pbx);
//            updateCallDetRequest.setPhone(customerNo);
//            updateCallDetRequest.setCalltalktime("");
//        }
////        updateCallDetRequest.setHangupreason(hangup.);
//        if (callStartTime != null && callStartTime.containsKey(hangup.getChannel())) {
//            String startTimeStr = callStartTime.get(hangup.getChannel());
//            LocalDateTime startTime = LocalDateTime.parse(startTimeStr);
//            LocalDateTime endTime = LocalDateTime.now();
//
//            long durationInSeconds = Duration.between(startTime, endTime).getSeconds();
//
//            logger.info("Call started at: {} and ended at: {}", startTime, endTime);
//            updateCallDetRequest.setCallanswer(startTime.toString());
//            updateCallDetRequest.setCallstart(startTime.toString());
//            updateCallDetRequest.setCallend(endTime.toString());
//            updateCallDetRequest.setCallduration(String.valueOf(durationInSeconds));
//        }
//        updateCallDetRequest.setCallduration("");
//        return updateCallDetRequest;
//    }
//
//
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
//
//
//    @Override
//    public void onNewAsteriskChannel(AsteriskChannel channel) {
//        logger.info("New Asterisk Channel : " + channel.toString());
//    }
//
//    @Override
//    public void onNewMeetMeUser(MeetMeUser user) {
//
//    }
//
//    @Override
//    public void onNewAgent(AsteriskAgent agent) {
//
//    }
//
//    @Override
//    public void onNewQueueEntry(AsteriskQueueEntry entry) {
//
//    }
//
//
//
//
//}
//
///*
//else if (event instanceof VarSetEvent setEvent) {
//                String varName = setEvent.getVariable(); // Get the variable name
//                logger.info("Value of CRM: " + setEvent.toString());
//
//
//                if ("CRMDATA".equals(varName)) {
//                    String varValue = setEvent.getValue(); // Get the variable value
//                    logger.info("Value of CRMDATA: " + varValue);
//                    if (varValue.isEmpty() || varValue == null) {
//                        logger.info("Crm Data ");
//                    } else {
//                        try {
//                            ObjectMapper mapper = new ObjectMapper();
//                            varValue = varValue.replace("rn  ", "");
//                            JsonNode rootNode = mapper.readTree(varValue);
//
//                            // Extract top-level variables
//                            String actionId = rootNode.get("actionid").asText();
//                            String outCallerId = rootNode.get("outcallerid").asText();
//                            String sipTrunk = rootNode.get("siptrunk").asText();
//                            String trunkType = rootNode.get("trunktype").asText();
//                            String phone = rootNode.get("phone").asText();
//                            String agent = rootNode.get("agent").asText();
//                            String dialPlan = rootNode.get("dialplan").asText();
//                            String callMode = rootNode.get("callmode").asText();
//                            String campaignName = rootNode.get("campaingnname").asText();
//
//                            // Extract variables from var1 object
//                            JsonNode var1Node = rootNode.get("var1");
//                            String cif = var1Node.get("CIF").asText();
//                            String customerName = var1Node.get("CustomerName").asText();
//                            String bucket = var1Node.get("Bucket").asText();
//                            String totalOverdueAmount = var1Node.get("TotalOverdueAmount").asText();
//                            String outstanding = var1Node.get("Outstanding").asText();
//                            String nationality = var1Node.get("Nationality").asText();
//                            String callUniqueId = var1Node.get("calluniqueid").asText();
//                            String queue = var1Node.get("queue").asText();
//                            String queueName = var1Node.get("queueName").asText();
//                            String var1CampaignName = var1Node.get("campaingnname").asText();
//                            String var1ActionId = var1Node.get("actionid").asText();
//                            String actionIdForUI = var1Node.get("actionidforUI").asText();
//                            String actionIdForHangUp = var1Node.get("actionidforHangUp").asText();
//
//                            // Now you can use these variables as needed
//                            logger.info("Action ID: " + actionId);
//                            logger.info("Customer Name: " + customerName);
//                            logger.info("Campaign queue : " + queue);
//
//
//                        } catch (IOException e) {
//                            logger.error("Error parsing JSON: " + e.getMessage(), e);
//                        }
//                    }
//                }
// */