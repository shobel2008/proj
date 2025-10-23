package com.cognicx.ivx.service.impl;


import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.asterisk.AudioForkAction;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.AgentService;
import com.cognicx.ivx.service.AsteriskService;
import com.cognicx.ivx.service.RedisService;
import com.cognicx.ivx.websocket.MyEventListener;
import com.fasterxml.jackson.core.type.TypeReference;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.asteriskjava.manager.TimeoutException;
import org.asteriskjava.manager.action.*;
import org.asteriskjava.manager.response.CommandResponse;
import org.asteriskjava.manager.response.ManagerResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.net.ssl.*;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ConferenceTransferService {

    @Autowired
    @Lazy
    AsteriskService asteriskService;

    @Autowired
    @Lazy
    AgentService agentService;

    @Autowired
    RedisService redisService;

    @Autowired
    MyEventListener myEventListener;

    private static final Logger logger = LogManager.getLogger(ConferenceTransferService.class);

    @Value("${API_URL}")
    private String API_URL;

    @Value("${AUDIOSOCKET_PATH_PREFIX}")
    private String AUDIOSOCKET_PATH_PREFIX;

    @Value("${audiosocket.url}")
    private String AUDIOSOCKET_URL;

    // ai.audio.socket.tenantid
    @Value("${ai.audio.socket.tenantid}")
    private String audioSocketTenantId;

    private final Map<String, ChannelGroup> stringChannelGroupMap = new ConcurrentHashMap<>();

    private final ConcurrentMap<String, Map<String, String>> customerDetailVarMap = new ConcurrentHashMap<>();

    private final Map<String, String> conferenceHangupMap = new ConcurrentHashMap<>();

    private final Map<String, Map<String, String>> confIdToChannelMap = new ConcurrentHashMap<>();

    private final Map<String, ConferenceEntry> channelConferenceMap = new ConcurrentHashMap<>();

    private final Map<String, Map<String, Object>> conferenceRoomMap = new ConcurrentHashMap<>();


//    private final ManagerConnection managerConnection;
//
//    @Autowired
//    public ConferenceTransferService(ManagerConnection managerConnection) {
//        this.managerConnection = managerConnection;
//    }

    // ✅ Add or update channel -> callId mapping for a confId
    public void putConfIdToChannelMap(String confId, String channel, String callId) {
        Map<String, String> innerMap = confIdToChannelMap.computeIfAbsent(confId, k -> new ConcurrentHashMap<>());
        innerMap.put(channel, callId);
        logger.info("[✅] Added/Updated mapping: confId={}, channel={}, callId={}", confId, channel, callId);
    }

    // ✅ Get callId for a given confId and channel
    public String getCallId(String confId, String ext) {
        Map<String, String> innerMap = confIdToChannelMap.get(confId);
        if (innerMap != null) {
            for (Map.Entry<String, String> entry : innerMap.entrySet()) {
                String channelKey = entry.getKey();
                if (channelKey != null && channelKey.contains(ext)) {
                    String callId = entry.getValue();
                    logger.info("[📥] Found callId={} for confId={}, channel={} (matched with ext={})",
                            callId, confId, channelKey, ext);
                    return callId;
                }
            }
            logger.warn("[⚠️] No matching channel found for confId={} containing ext={}", confId, ext);
        } else {
            logger.warn("[⚠️] No mapping found for confId={}", confId);
        }
        return null;
    }


    // ✅ Remove a specific channel mapping for a confId
    public void removeChannel(String confId, String channel) {
        Map<String, String> innerMap = confIdToChannelMap.get(confId);
        if (innerMap != null) {
            String removed = innerMap.remove(channel);
            if (removed != null) {
                logger.info("[🗑️] Removed mapping for confId={}, channel={}, callId={}", confId, channel, removed);
            } else {
                logger.warn("[⚠️] No mapping found to remove for confId={}, channel={}", confId, channel);
            }
            // Cleanup outer map if inner map is empty
            if (innerMap.isEmpty()) {
                confIdToChannelMap.remove(confId);
                logger.info("[🗑️] Removed empty confId entry: {}", confId);
            }
        } else {
            logger.warn("[⚠️] No inner map found for confId={}", confId);
        }
    }

    // ✅ Remove entire confId mapping
    public void removeConfId(String confId) {
        Map<String, String> removedMap = confIdToChannelMap.remove(confId);
        if (removedMap != null) {
            logger.info("[🗑️] Removed entire confId entry: {}, with channels: {}", confId, removedMap.keySet());
        } else {
            logger.warn("[⚠️] No mapping found for confId={} to remove", confId);
        }
    }


    public void clearConferenceData(String conferenceId) {
        stringChannelGroupMap.remove(conferenceId);
        customerDetailVarMap.remove(conferenceId);
        conferenceHangupMap.values().removeIf(val -> val.equals(conferenceId));
    }


    public String originateToConfBridge(String channel) throws IOException, TimeoutException {
        String conferenceId = "ConfRoomID_" + UUID.randomUUID();
        ChannelGroup channelGroup = new ChannelGroup();
        channelGroup.setCustomerChannel(channel);
        stringChannelGroupMap.put(conferenceId, channelGroup);
        OriginateAction action = new OriginateAction();
        action.setChannel(channel);                      // e.g., "SIP/1001"
        action.setApplication("ConfBridge");
        action.setData(conferenceId);                    // Conference Room ID
        action.setAsync(true);
        action.setCallerId("ConfBridgeJoin");
        action.setVariable("ConfRoomID", conferenceId);
        action.setVariable("conferenceId", conferenceId);
        action.setVariable("AMI","AMI");
        logger.info("On originateToConfBridge : " + channel);
//        ManagerResponse response = asteriskService.executeAction(action);

//        if (response.getResponse().equals("Success")) {
//            logger.info("Successfully originated to the conference bridge.");
//        } else {
//            logger.info("Failed to originate to the conference bridge.");
        if (sendAddConferenceRequest(channel, conferenceId)) {
            logger.info("Successfully sent add conference request via API");
//            return CompletableFuture.completedFuture(conferenceId);
        } else {
            logger.error("Failed to send add conference request via API");
            return "error";
        }
        return conferenceId;
    }

    public boolean sendAddConferenceRequest(String channel, String conferenceId) {
        logger.info("On API to create conference room : " + conferenceId + " for channel : " + channel + " via API");
        logger.info("In API to Invoke time {} ", LocalDateTime.now());
        HttpURLConnection connection = null;
        try {
            // Prepare URL and connection
            URL url = new URL(API_URL);

            // Handle HTTPS connection
            if (url.getProtocol().toLowerCase().equals("https")) {
                // Create a trust manager that does not validate certificate chains
                TrustManager[] trustAllCerts = new TrustManager[]{
                        new X509TrustManager() {
                            public X509Certificate[] getAcceptedIssuers() {
                                return null;
                            }

                            public void checkClientTrusted(X509Certificate[] certs, String authType) {
                            }

                            public void checkServerTrusted(X509Certificate[] certs, String authType) {
                            }
                        }
                };

                // Install the all-trusting trust manager
                SSLContext sc = SSLContext.getInstance("TLS");
                sc.init(null, trustAllCerts, new SecureRandom());
                HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());

                // Create all-trusting host name verifier
                HostnameVerifier allHostsValid = (hostname, session) -> true;
                HttpsURLConnection.setDefaultHostnameVerifier(allHostsValid);

                connection = (HttpsURLConnection) url.openConnection();
            } else {
                connection = (HttpURLConnection) url.openConnection();
            }

            // Set headers and method
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            connection.setDoOutput(true);
            connection.setConnectTimeout(5000); // 10 seconds timeout
            connection.setReadTimeout(5000);    // 10 seconds timeout

            // Prepare JSON payload
            String jsonInputString = String.format("{\"channel\": \"%s\", \"conference_id\": \"%s\"}", channel, conferenceId);

            // Write JSON to output stream
            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = jsonInputString.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            int status = connection.getResponseCode();
            logger.info("Connection Status Code: " + status);
            logger.info("Hitted API at time {} ", LocalDateTime.now());
            if (status == HttpURLConnection.HTTP_OK || status == HttpURLConnection.HTTP_CREATED) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    logger.info("✅ API Response: " + response);
                }
                logger.info("Completed API at time {} ", LocalDateTime.now());
                return true;
            } else {
                // Read error stream for more details
                try (BufferedReader br = new BufferedReader(new InputStreamReader(connection.getErrorStream(), StandardCharsets.UTF_8))) {
                    StringBuilder errorResponse = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        errorResponse.append(responseLine.trim());
                    }
                    logger.error("❌ Failed with HTTP error code: " + status + ", Error details: " + errorResponse);
                } catch (Exception e) {
                    e.printStackTrace();
                    logger.error("❌ Failed with HTTP error code: " + status + ", Could not read error details");
                }
                return false;
            }
        } catch (IOException e) {
            e.printStackTrace();
            logger.error("❌ IOException occurred: " + e.getMessage(), e);
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("❌ General Exception occurred: " + e.getMessage(), e);
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

//    public boolean sendAddConferenceRequest(String channel, String conferenceId) {
//        logger.info("On API to create conference room : " + conferenceId + " for channel : " + channel + " via API");
//        HttpURLConnection connection = null;
//        try {
//            // Prepare URL and connection
//            URL url = new URL(API_URL);
//            connection = (HttpURLConnection) url.openConnection();
//
//            // Set headers and method
//            connection.setRequestMethod("POST");
//            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
//            connection.setDoOutput(true);
//
//            // Prepare JSON payload
//            String jsonInputString = String.format("{\"channel\": \"%s\", \"conference_id\": \"%s\"}", channel, conferenceId);
//
//            // Write JSON to output stream
//            try (OutputStream os = connection.getOutputStream()) {
//                byte[] input = jsonInputString.getBytes(StandardCharsets.UTF_8);
//                os.write(input, 0, input.length);
//            }
//
//            int status = connection.getResponseCode();
//            if (status == HttpURLConnection.HTTP_OK || status == HttpURLConnection.HTTP_CREATED) {
//                try (BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
//                    StringBuilder response = new StringBuilder();
//                    String responseLine;
//                    while ((responseLine = br.readLine()) != null) {
//                        response.append(responseLine.trim());
//                    }
//                    logger.info("✅ API Response: " + response);
//                }
//                return true;
//            } else {
//                logger.error("❌ Failed with HTTP error code: " + status);
//                return false;
//            }
//        } catch (IOException e) {
//            logger.error("❌ IOException occurred: " + e.getMessage());
//            return false;
//        } catch (Exception e) {
//            logger.error("❌ General Exception occurred: " + e.getMessage());
//            return false;
//        } finally {
//            if (connection != null) {
//                connection.disconnect();
//            }
//        }
//    }


    @Async
    public CompletableFuture<String> bridgeIntoConf(String agentChannel, String conferenceId, String type) throws IOException, TimeoutException {
        AgiAction action = new AgiAction();
        action.setChannel(agentChannel);
        action.setCommand("EXEC ConfBridge " + conferenceId);
        logger.info("On bridgeIntoConf");

        if (sendAddConferenceRequest(agentChannel, conferenceId)) {
            logger.info("Successfully sent add conference request via API");
        }

        String tenantid = getTenantIdbyConfId(conferenceId);

        if (tenantid != null && audioSocketTenantId != null && audioSocketTenantId.contains(tenantid)) {
            CompletableFuture.runAsync(() -> {
                try {
                    if (type != null &&
                            (type.equalsIgnoreCase("predictive") || type.equalsIgnoreCase("inbound"))) {

                        String customerChannel = getCustomerByConferenceId(conferenceId);
                        aiAudioSocketHandling(customerChannel, agentChannel, conferenceId);
                        logger.info("✅ Successfully sent add conference request via API [tenant={}]", tenantid);

                    } else {
                        logger.info("ℹ️ Type '{}' is not predictive or inbound, skipping aiAudioSocketHandling [tenant={}]", type, tenantid);
                    }
                } catch (Exception e) {
                    logger.error("❌ Error in aiAudioSocketHandling for tenant {}: {}", tenantid, e.getMessage(), e);
                }
            });
        } else {
            logger.info("ℹ️ Skipping aiAudioSocketHandling: tenant '{}' not in allowed list {}", tenantid, audioSocketTenantId);
        }


//        try {
//            if (type != null && (type.equalsIgnoreCase("predictive") || type.equalsIgnoreCase("inbound")
//            )) {
//                String customerChannel = getCustomerByConferenceId(conferenceId);
//                aiAudioSocketHandling(customerChannel, agentChannel, conferenceId);
//                logger.info("Successfully sent add conference request via API");
//            } else {
//                logger.info("Type is not predictive or inbound, skipping the aiAudioSocketHandling");
//            }
//        } catch (Exception e) {
//            logger.error("Error in aiAudioSocketHandling: " + e.getMessage(), e);
//        }


        if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceId)) {
            ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceId);

            if (agentChannel != null) {
                Set<String> val = channelGroup.getChannels();

                if (val == null) {
                    // If the set is null, initialize it
                    val = new HashSet<>();
                }

                val.add(agentChannel); // Add agentChannel without losing existing data
                if (agentChannel.contains("PJSIP")) {
                    channelGroup.setAnsweredorNot(true);
                }
                // Update the channelGroup with the new set (if needed)
                channelGroup.setChannels(val);

                logger.info("Updated channels: " + val);
            }

            if (type != null && (type.equalsIgnoreCase("predictive") || type.equalsIgnoreCase("inbound")
            )) {
                logger.info("Agent Channel: " + agentChannel + " is added to conferenceId: " + conferenceId + "for type: " + type);
                channelGroup.setAgentChannel(agentChannel);
                channelGroup.setAnsweredorNot(true);
            } else if (type.equalsIgnoreCase("BLIND") || type.equalsIgnoreCase("ATTEND")) {
                channelGroup.setAgentTranferChannel(agentChannel);
                channelGroup.setConfOrTransfer(true);

            } else if (type.equalsIgnoreCase("Bargain")) {
                channelGroup.setBargainChannelId(agentChannel);
                channelGroup.setConfOrTransfer(true);
            } else if (type.equalsIgnoreCase("Conference")) {
                channelGroup.setConfOrTransfer(true);
                if (channelGroup.getChannelOne() == null || channelGroup.getChannelOne().trim().isEmpty()) {
                    channelGroup.setChannelOne(agentChannel);
                } else if (channelGroup.getChannelTwo() == null || channelGroup.getChannelTwo().trim().isEmpty()) {
                    channelGroup.setChannelTwo(agentChannel);
                } else if (channelGroup.getChannelThree() == null || channelGroup.getChannelThree().trim().isEmpty()) {
                    channelGroup.setChannelThree(agentChannel);
                } else if (channelGroup.getChannelFour() == null || channelGroup.getChannelFour().trim().isEmpty()) {
                    channelGroup.setChannelFour(agentChannel);
                } else if (channelGroup.getChannelFive() == null || channelGroup.getChannelFive().trim().isEmpty()) {
                    channelGroup.setChannelFive(agentChannel);
                } else {
                    logger.warn("⚠️ No available channel slots for agentChannel: {} in conferenceId: {}", agentChannel, conferenceId);
                }
            }
            if (channelGroup.getChannels() == null) {
                logger.warn("⚠️ channelGroup.getChannels() is null. Initializing new Set for ConferenceRoom [{}]", conferenceId);
                channelGroup.setChannels(new HashSet<>());
            }

            // Add channel to channels set
            boolean added = channelGroup.getChannels().add(agentChannel);

            stringChannelGroupMap.put(conferenceId, channelGroup);
        }
//        ManagerResponse response = asteriskService.executeActionTimeout(action);
        return CompletableFuture.completedFuture("Originate to ConfBridge response: ");
    }

    //    private void aiAudioSocketHandling(String customerChannel, String agentChannel, String conferenceId) {
////        agentStatusUpdateRepository=
//        String customerNo = "";
//        String actionId = "";
//        String pbx = agentChannel.split("/")[1].split("-")[0];
//        String response  = agentService.audioSocketApiHandling(customerNo,actionId);
//       String response1 =  startBothAudioForks(actionId,pbx,customerNo,agentChannel,customerChannel);
//        startMixMonitor(customerChannel, actionId);
//    }
    private void aiAudioSocketHandling(String customerChannel, String agentChannel, String conferenceId) {
        logger.info(" AI Audio Socket Handling START | customerChannel={}, agentChannel={}, conferenceId={}",
                customerChannel, agentChannel, conferenceId);

        String customerNo = getCustomerNobyConfId(conferenceId);
        String actionId = getActionIdbyConfId(conferenceId);
        List<String> missing = new ArrayList<>();
        if (isBlank(customerChannel)) missing.add("customerChannel");
        if (isBlank(agentChannel)) missing.add("agentChannel");
        if (isBlank(conferenceId)) missing.add("conferenceId");
        if (isBlank(customerNo)) missing.add("customerNo");
        if (isBlank(actionId)) missing.add("actionId");

        if (!missing.isEmpty()) {
            logger.warn("⛔ Skipping AudioFork/MixMonitor: missing required fields -> {}", missing);
            logger.info("⏹ aiAudioSocketHandling END (validation failed)");
            return;
        }


        String pbx = parsePbxExtn(agentChannel);
        if (isBlank(pbx)) {
            logger.warn("⛔ Could not derive PBX extension from agentChannel='{}' (expected format: TECH/EXTN-XXXX)", agentChannel);
            logger.info("⏹ aiAudioSocketHandling END (pbx parse failed)");
            return;
        }
        logger.info("ℹ️  Derived pbx extn='{}' from agentChannel='{}'", pbx, agentChannel);


        try {
            if (actionId != null && actionId.contains("_")) {
                String oldActionId = actionId;
                actionId = actionId.substring(actionId.indexOf("_") + 1);
                logger.info("Extracted actionId after underscore: [{}] → [{}]", oldActionId, actionId);
            } else {
                logger.warn("actionId is null or does not contain underscore. Value: [{}]", actionId);
            }
        } catch (Exception e) {
            logger.error("❌ Exception while extracting actionId after underscore. actionId=[{}], error={}",
                    actionId, e.getMessage(), e);
        }



        try {
            String response = agentService.audioSocketApiHandling(customerNo, actionId);
            logger.info("✅ audioSocketApiHandling OK | actionId={} | resp={}", actionId, safe(response));
        } catch (Exception e) {
            logger.error("❌ audioSocketApiHandling FAILED | actionId={} | err={}", actionId, e.toString(), e);
        }


        try {
            String forkResp = startBothAudioForks(actionId, pbx, customerNo, agentChannel, customerChannel);
            logger.info("✅ startBothAudioForks OK | actionId={} | resp={}", actionId, safe(forkResp));
        } catch (Exception e) {
            logger.error("❌ startBothAudioForks FAILED | actionId={} | err={}", actionId, e.toString(), e);
        }


        try {
            startMixMonitor(customerChannel, actionId);
            logger.info("✅ startMixMonitor OK | channel={} | actionId={}", customerChannel, actionId);
        } catch (Exception e) {
            logger.error("❌ startMixMonitor FAILED | channel={} | actionId={} | err={}", customerChannel, actionId, e.toString(), e);
        }


        logger.info("⏹ aiAudioSocketHandling END | actionId={}", actionId);
    }


    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String safe(String s) {
        return s == null ? "null" : s.replace("\n", "\\n").replace("\r", "\\r");
    }


    private String parsePbxExtn(String agentChannel) {
        try {
            // TECH/EXTN-xxxx
            int slash = agentChannel.indexOf('/');
            int dash = agentChannel.indexOf('-', slash + 1);
            if (slash > 0 && dash > slash) {
                return agentChannel.substring(slash + 1, dash);
            }
        } catch (Exception ignore) { /* fallthrough */ }
        return null;
    }

    public void startMixMonitor(String channel, String actionId) {
        try {

            MixMonitorAction mix = new MixMonitorAction();
            mix.setChannel(channel);
            mix.setFile(AUDIOSOCKET_PATH_PREFIX + "/M_" + actionId + ".wav");
//            mix.setOptions(
//                    "r(" + AUDIOSOCKET_PATH_PREFIX + "/r_" + actionId + ".wav)" +
//                            "t(" + AUDIOSOCKET_PATH_PREFIX + "/t_" + actionId + ".wav)"
//            );
            mix.setOptions("b");
            mix.setActionId(UUID.randomUUID().toString());

            asteriskService.executeActionTimeout(mix);
            logger.info("✅ MixMonitor started on channel={} actionId={}", channel, actionId);
        } catch (Exception e) {
            logger.error("❌ Failed to start MixMonitor: {}", e.getMessage(), e);
        }
    }

    public String startBothAudioForks(String callId, String agentId, String customerNumber,
                                      String agentChannel, String customerChannel) {
        logger.info("On startBothAudioForks callId={} agentId={} customerNumber={} agentChannel={} customerChannel={}",
                callId, agentId, customerNumber, agentChannel, customerChannel);
        String baseWs = AUDIOSOCKET_URL + "/?event=start&callId=%s&agentId=%s&customerNumber=%s&channelid=%s&track=%s";

        String agentWsUrl = String.format(baseWs, callId, agentId, customerNumber, agentChannel, "agent");
        String customerWsUrl = String.format(baseWs, callId, agentId, customerNumber, customerChannel, "customer");

        logger.info("agentWsUrl={} customerWsUrl={}", agentWsUrl, customerWsUrl);
        try {
            // ----- Agent fork -----
            AudioForkAction agentFork = new AudioForkAction();
            agentFork.setChannel(agentChannel);
            agentFork.setWsServer(agentWsUrl);
            agentFork.setOptions("D(out)");
            agentFork.setCommand("StartAudioFork");
            agentFork.setActionId(UUID.randomUUID().toString());
            ManagerResponse agentResp = asteriskService.executeActionTimeout(agentFork);

            // ----- Customer fork -----
            AudioForkAction customerFork = new AudioForkAction();
            customerFork.setChannel(agentChannel);   // ✅ use customerChannel here
            customerFork.setWsServer(customerWsUrl);
            customerFork.setOptions("D(in)");
            customerFork.setCommand("StartAudioFork");
            customerFork.setActionId(UUID.randomUUID().toString());
            ManagerResponse custResp = asteriskService.executeActionTimeout(customerFork);

            return String.format(
                    "status=success, agent[actionId=%s, response=%s, message=%s], customer[actionId=%s, response=%s, message=%s]",
                    agentFork.getActionId(),
                    agentResp != null ? agentResp.getResponse() : "null",
                    agentResp != null ? agentResp.getMessage() : "null",
                    customerFork.getActionId(),
                    custResp != null ? custResp.getResponse() : "null",
                    custResp != null ? custResp.getMessage() : "null"
            );

        } catch (Exception e) {
            logger.info("Error on startBothAudioForks {} ", e.getMessage());
            return "status=error, message=" + e.getMessage();
        }
    }

//    public String startBothAudioForks(String actionId,String agentId,String customerNumber,String agentChannel,String customerChannel) {
//
//        try {
//            // ---------- Agent Side (track=agent, D(out)) ----------
//            String agentWsUrl = String.format(
//                    "ws://3.131.0.51:8080/?event=start&track=agent&callId=%s&agentId=%s&customerNumber=%s&channelid=%s",
//                    actionId, agentId, customerNumber, agentChannel
//            );
//            logger.info("agentWsUrl : "+agentWsUrl);
//            AudioForkAction agentFork = new AudioForkAction();
//            agentFork.setChannel(agentChannel);
//            agentFork.setWsServer(agentWsUrl);
//            agentFork.setOptions("D(out)");
//            agentFork.setCommand("StartAudioFork");
//            agentFork.setActionId(actionId + "_agent");
//
//            ManagerResponse agentResponse = asteriskService.executeAction(agentFork);
//            logger.info("customerResponse : "+agentResponse);
//            // ---------- Customer Side (track=customer, D(in)) ----------
//            String customerWsUrl = String.format(
//                    "ws://3.131.0.51:8080/?event=start&track=customer&callId=%s&agentId=%s&customerNumber=%s&channelid=%s",
//                    actionId, agentId, customerNumber, customerChannel
//            );
//
//            logger.info("customerWsUrl : "+customerWsUrl);
//            AudioForkAction customerFork = new AudioForkAction();
//            customerFork.setChannel(agentChannel);
//            customerFork.setWsServer(customerWsUrl);
//            customerFork.setOptions("D(in)");
//            customerFork.setCommand("StartAudioFork");
//            customerFork.setActionId(actionId + "_customer");
//
//            ManagerResponse customerResponse = asteriskService.executeAction(customerFork);
//
//            logger.info("customerResponse : "+customerResponse);
//            return ResponseEntity.ok(Map.of(
//                    "status", "success",
//                    "agentMessage", agentResponse.getMessage(),
//                    "customerMessage", customerResponse.getMessage()
//            ));
//
//        } catch (Exception e) {
//            Map<String, String> errorMap = new HashMap<>();
//            errorMap.put("status", "error");
//            errorMap.put("message", String.valueOf(e.getMessage()));
//            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorMap);
//        }
//    }

    public boolean blindTransfer(BlindTransfer blindTransfer) {
        List<String> channels = new ArrayList<>();
        try {
            String conferenceRoom = blindTransfer.getConferenceId();
            String agentChannel = "";
            String customerChannel = "";

            if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
                ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceRoom);
                agentChannel = channelGroup.getAgentChannel();
                if (agentChannel != null && !agentChannel.trim().isEmpty()) {
                    channels.add(agentChannel);
                    logger.info("✅ Agent channel added: {}", agentChannel);
                } else {
                    logger.warn("⚠️ Agent channel is null or empty for conferenceRoom: {}", conferenceRoom);
                }

                String transferChannel = channelGroup.getAgentTranferChannel();
                if (transferChannel != null && !transferChannel.trim().isEmpty()) {
                    channels.add(transferChannel);
                    logger.info("✅ Transfer channel added: {}", transferChannel);
                } else {
                    logger.warn("⚠️ Transfer channel is null or empty for conferenceRoom: {}", conferenceRoom);
                }
                if (channelGroup != null && channelGroup.getChannels() != null) {
                    String ext = (blindTransfer != null) ? blindTransfer.getFromExt() : null;
                    if (ext != null && !ext.isEmpty()) {
                        for (String ch : channelGroup.getChannels()) {
                            if (ch != null && ch.contains(ext)) { // or equalsIgnoreCase, etc.
                                channels.add(ch);
                            }
                        }
                        Collections.sort(channels); // optional
                    }
                }
                logger.info("Finally Channels for Blind Hangup {} and size {} ", blindTransfer.getFromExt(), channels.size());

                customerChannel = channelGroup.getCustomerChannel();
            }
            if (customerChannel != null) {
                logger.info("Customer on hold , while on blind transfer {} ", customerChannel);
                asteriskService.holdChannel(customerChannel, conferenceRoom);
            }
            String callId = blindTransfer.getCallID();
            logger.info("Agent got hangup from the call it blind transfer : " + agentChannel + " and callID - " + callId);
            OriginateAction agiAction = new OriginateAction();
            agiAction.setChannel("PJSIP/" + blindTransfer.getTransferToExt());
            agiAction.setApplication("AGI");
            agiAction.setData("AGI:async");
            agiAction.setAsync(true);
            String customerNo = blindTransfer.getCustomerNo();
            String fromExt = blindTransfer.getFromExt();
            String finalCallerId = (customerNo != null && !customerNo.isEmpty()) ? customerNo : fromExt;
            logger.info("On Blind Transfer for this Customer {} and finalCaller-ID {} ", customerNo, finalCallerId);
            agiAction.setCallerId(customerNo);
            agiAction.setAccount(customerNo);
            agiAction.setVariable("conferenceId", conferenceRoom);
            agiAction.setVariable("actionId", callId);
            agiAction.setVariable("callId", callId);
            agiAction.setVariable("tenantId", blindTransfer.getTenantId());
            agiAction.setVariable("campaignType", "Transfer");
            agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", blindTransfer.getActionId());
            agiAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", blindTransfer.getCustomerNo());
            agiAction.setVariable("PJSIP_HEADER(add,X-FromAgent)", blindTransfer.getFromExt());
            agiAction.setVariable("PJSIP_HEADER(add,X-ToAgent)", blindTransfer.getTransferToExt());
            agiAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
            agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "Blind");
            agiAction.setVariable("PJSIP_HEADER(add,X-CallMode)", "Transfer");
            agiAction.setVariable("PJSIP_HEADER(add,X-CALL-ID)", callId);
            agiAction.setVariable("PJSIP_HEADER(add,X-TenantId)", blindTransfer.getTenantId());
            asteriskService.setCrmHeaderbyMobile(agiAction, blindTransfer.getCustomerNo());
            agiAction.setVariable("transferType", "BLIND");
            agiAction.setVariable("AMI","AMI");

            ManagerResponse response = asteriskService.executeActionTimeout(agiAction);
            if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
                logger.info("blindTransfer Found ConferenceRoom [{}] in stringChannelGroupMap", conferenceRoom);
                addChannelToGroup(blindTransfer.getTransferToExt(), conferenceRoom);
                logger.info("blindTransfer Updated ChannelGroup for ConferenceRoom [{}] in stringChannelGroupMap", conferenceRoom);
            } else {
                logger.warn("blindTransfer ConferenceRoom [{}] not found in stringChannelGroupMap", conferenceRoom);
            }

            channels.stream()
                    .filter(ch -> ch != null && !ch.trim().isEmpty())
                    .forEach(ch -> {
                        try {
                            logger.info("📞 Hanging up channel for Blind Transfer : {}", ch);
                            asteriskService.hangup(ch);
                        } catch (Exception e) {
                            logger.error("❌ Failed to hang up channel for Blind Transfer '{}': {}", ch, e.getMessage(), e);
                        }
                    });

            logger.info("In Blind Transfer the particular channel : " + blindTransfer.getTransferToExt());
            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                logger.warn("Async AGI command failed. Consider enabling Async AGI in the dial plan.");
                return false;
            } else {
                logger.info("Async AGI command executed successfully." + response.toString());
                return true;
            }
        } catch (Exception e) {
            logger.error("Error executing Async AGI command: {}", e.getMessage(), e);
            return false;
        } finally {
            logger.info("blindTransfer finally block");
            channels = null;
        }
    }

    public boolean transferCall(BlindTransfer blindTransfer) throws IOException {
        if (blindTransfer == null) {
            return false;
        }

        if (blindTransfer.getType().equalsIgnoreCase("blind")) {
            return blindTransfer(blindTransfer);
        } else {
            return attendTransfer(blindTransfer);
        }


    }

    public ResponseEntity<GenericResponse> agentTransferCall(BlindTransfer blindTransfer) {
        GenericResponse genericResponse = new GenericResponse();

        String tenantId = TenantContext.getTenantId();

        if (blindTransfer == null || blindTransfer.getType() == null) {
            genericResponse.setStatus(400);
            genericResponse.setMessage("❌ Transfer details not found for call ");
            genericResponse.setValue(blindTransfer);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
        blindTransfer.setTenantId(tenantId);

        boolean success;
        String transferType = blindTransfer.getType().trim().toLowerCase();
        String callID = UUID.randomUUID().toString();
        logger.info("Agent from the call it  transfer : " + blindTransfer.getTransferToExt() + " and callID - " + callID);
        blindTransfer.setCallID(callID);
        if ("blind".equalsIgnoreCase(transferType)) {
            success = blindTransfer(blindTransfer); // returns boolean
            if (success) {
                genericResponse.setStatus(200);
                genericResponse.setMessage("✅ Blind transfer executed successfully.");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setMessage("❌ Blind transfer failed.");
            }
        } else {
            success = attendTransfer(blindTransfer); // returns boolean
            if (success) {
                genericResponse.setStatus(200);
                genericResponse.setMessage("✅ Attended transfer executed successfully.");
            } else {
                genericResponse.setStatus(400);
                genericResponse.setMessage("❌ Attended transfer failed.");
            }
        }

        genericResponse.setValue(blindTransfer);
        return ResponseEntity.status(genericResponse.getStatus()).body(genericResponse);
    }


    private boolean attendTransfer(BlindTransfer blindTransfer) {
        String conferenceRoom = blindTransfer.getConferenceId();
        try {
            asteriskService.playHoldOnConference(conferenceRoom, "mute");
        } catch (Exception e) {
            logger.error("Error playing music: {}", e.getMessage(), e);
        }
        return transfer(blindTransfer);
    }

    public boolean muteConferenceUser(String channel, String conferenceRoom) {
        try {
            ManagerAction muteAction = new ConfbridgeMuteAction(conferenceRoom, channel);
            ManagerResponse response = asteriskService.executeActionTimeout(muteAction);
            logger.info("In Mute the particular channel : " + channel);
            return "Success".equalsIgnoreCase(response.getResponse());
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean unmuteConferenceUser(String channel, String conferenceRoom) {
        try {
            ManagerAction unmuteAction = new ConfbridgeUnmuteAction(conferenceRoom, channel);
            ManagerResponse response = asteriskService.executeActionTimeout(unmuteAction);
            logger.info("In UnMute the particular channel : " + channel);
            return "Success".equalsIgnoreCase(response.getResponse());
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }


    public boolean transfer(BlindTransfer blindTransfer) {
        try {
            String conferenceRoom = blindTransfer.getConferenceId();
            OriginateAction agiAction = new OriginateAction();
            agiAction.setChannel("PJSIP/" + blindTransfer.getTransferToExt());
            agiAction.setApplication("AGI");
            agiAction.setData("AGI:async");
            agiAction.setAsync(true);
            agiAction.setCallerId(blindTransfer.getCustomerNo());
            agiAction.setAccount(blindTransfer.getCustomerNo());
            agiAction.setVariable("conferenceId", conferenceRoom);
            agiAction.setVariable("tenantId", blindTransfer.getTenantId());

            agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", blindTransfer.getActionId());
            agiAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", blindTransfer.getCustomerNo());
            agiAction.setVariable("PJSIP_HEADER(add,X-FromAgent)", blindTransfer.getFromExt());
            agiAction.setVariable("PJSIP_HEADER(add,X-ToAgent)", blindTransfer.getTransferToExt());
            agiAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
            agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "Attend");
            agiAction.setVariable("PJSIP_HEADER(add,X-CallMode)", "Transfer");
            agiAction.setVariable("campaignType", "Transfer");
            agiAction.setVariable("PJSIP_HEADER(add,X-CALL-ID)", blindTransfer.getCallID());
            agiAction.setVariable("callId", blindTransfer.getCallID());
            agiAction.setVariable("actionId", blindTransfer.getCallID());
            asteriskService.setCrmHeaderbyMobile(agiAction, blindTransfer.getCustomerNo());
            agiAction.setVariable("transferType", "ATTEND");
            agiAction.setVariable("AMI","AMI");
            agiAction.setVariable("PJSIP_HEADER(add,X-TenantId)", blindTransfer.getTenantId());
            ManagerResponse response = asteriskService.executeActionTimeout(agiAction);
            if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
                logger.info("transfer Found ConferenceRoom [{}] in stringChannelGroupMap", conferenceRoom);
                addChannelToGroup(blindTransfer.getTransferToExt(), conferenceRoom);
                logger.info("transfer Updated ChannelGroup for ConferenceRoom [{}] in stringChannelGroupMap", conferenceRoom);
            } else {
                logger.warn("transfer ConferenceRoom [{}] not found in stringChannelGroupMap", conferenceRoom);
            }
            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                logger.warn("Async AGI command failed for attendTransfer . Consider enabling Async AGI in the dial plan.");
                asteriskService.playHoldOnConference(conferenceRoom, "unmute");
                logger.info("Failed on Attend - Transfer the particular channel : " + blindTransfer.getTransferToExt());
                return false;
            } else {
                logger.info("Async AGI command for attend Transfer executed successfully." + response.toString());
                return true;
            }
        } catch (Exception e) {
            logger.error("Error executing Async AGI command fro attendTransfer : {}", e.getMessage(), e);
            return false;
        }
    }

    public boolean attendTransferbyHangUp(BlindTransfer blindTransfer) {
        String conferenceRoom = blindTransfer.getConferenceId();
        String currentAgent = blindTransfer.getFromExt();
        List<String> channels = new ArrayList<>();
        String agentChannel = "";
        String customerChannel = "";
        if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
            ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceRoom);

            agentChannel = channelGroup.getAgentChannel();
            String transferChannel = channelGroup.getAgentTranferChannel();
            customerChannel = channelGroup.getCustomerChannel();
            Set<String> groupChannels = channelGroup.getChannels();  // ✅ Correct: it's a Set

            if (groupChannels != null) {
                // Remove current agent extension match (e.g., "7890")


                // Add remaining channels to `channels` list, avoiding duplicates
                for (String ch : groupChannels) {
                    if (ch != null && !ch.trim().isEmpty() && !channels.contains(ch) && ch.contains(currentAgent)) {
                        channels.add(ch);
                        logger.info("✅ Added group channel: {}", ch);
                    }
                }
            }

            // Add agentChannel if valid
            if (agentChannel != null && !agentChannel.trim().isEmpty() && !channels.contains(agentChannel) && agentChannel.contains(currentAgent)) {
                channels.add(agentChannel);
                logger.info("✅ Agent channel added: {}", agentChannel);
            } else {
                logger.warn("⚠️ Agent channel is null or empty for conferenceRoom: {}", conferenceRoom);
            }

            // Add transferChannel if valid
            if (transferChannel != null && !transferChannel.trim().isEmpty() && !channels.contains(transferChannel) && transferChannel.contains(currentAgent)) {
                channels.add(transferChannel);
                logger.info("✅ Transfer channel added: {}", transferChannel);
            } else {
                logger.warn("⚠️ Transfer channel is null or empty for conferenceRoom: {}", conferenceRoom);
            }


            // You can use customerChannel below if needed
        }

//        List<String> channels = new ArrayList<>();
//        String val = asteriskService.hangup(agentChannel);
//        if (val.equalsIgnoreCase("success")) {
//            asteriskService.playHoldOnConference(conferenceRoom, "unmute");
//            return true;
//        } else {
//            return false;
//        }

        return hangupAllAndCheckAnySuccess(channels, conferenceRoom);
    }


    public boolean hangupAllAndCheckAnySuccess(List<String> channels, String conferenceRoom) {
        logger.info("Trying to hangup all channels={} for conferenceRoom='{}'", channels, conferenceRoom);

        try {
            List<Boolean> results = channels.stream()
                    .map(channel -> {
                        try {
                            String result = asteriskService.hangup(channel);
                            if ("success".equalsIgnoreCase(result)) {
                                logger.info("Hangup successful for channel='{}'", channel);
                                return true;
                            } else {
                                logger.warn("Hangup failed for channel='{}'. Response: {}", channel, result);
                                return false;
                            }
                        } catch (Exception e) {
                            logger.error("Exception while hanging up channel='{}': {}", channel, e.getMessage(), e);
                            return false;
                        }
                    })
                    .collect(Collectors.toList());

            boolean anySuccess = results.contains(true);

            if (anySuccess) {
                try {
                    asteriskService.playHoldOnConference(conferenceRoom, "unmute");
                    logger.info("Unmuting hold in conferenceRoom='{}'", conferenceRoom);
                } catch (Exception e) {
                    logger.error("Failed to unmute hold in conferenceRoom='{}': {}", conferenceRoom, e.getMessage(), e);
                    return false;
                }
                return true;
            } else {
                logger.warn("All hangup attempts failed. Hold remains active in conferenceRoom='{}'", conferenceRoom);
                return false;
            }
        } catch (Exception e) {
            logger.error("Unexpected error during hangup/unhold flow for conferenceRoom='{}': {}", conferenceRoom, e.getMessage(), e);
            return false;
        }
    }


    public boolean blindTransferbyHangUp(BlindTransfer blindTransfer) {
        String conferenceRoom = blindTransfer.getConferenceId();
        String agentChannel = "";
        String customerChannel = "";
        if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
            ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceRoom);
            agentChannel = channelGroup.getAgentChannel();
            customerChannel = channelGroup.getCustomerChannel();
        }
        if (asteriskService.hangup(customerChannel).equalsIgnoreCase("success")) {
            return asteriskService.hangup(agentChannel).equalsIgnoreCase("success");
        } else {
            return false;
        }

    }


    public String getCustomerChannel(String destinationChannel, String conferenceRoom) {
        if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
            ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceRoom);
            if (channelGroup != null) {
                return channelGroup.getCustomerChannel();
            }
        }
        return null; // If no match found or channelGroup is null
    }

    public String getConferenceRoomChannel(String conferenceRoom) {
        if (customerDetailVarMap == null) {
            logger.warn("[⚠️] customerDetailVarMap is null");
            return null;
        }

        if (!customerDetailVarMap.containsKey(conferenceRoom)) {
            logger.warn("[⚠️] No entry found for conferenceRoom: {}", conferenceRoom);
            return null;
        }

        Map<String, String> varMap = customerDetailVarMap.get(conferenceRoom);
        if (varMap == null) {
            logger.warn("[⚠️] varMap is null for conferenceRoom: {}", conferenceRoom);
            return null;
        }

        String conferenceRoomChannel = varMap.get("BRIDGEPEER");
        if (conferenceRoomChannel == null || conferenceRoomChannel.isEmpty()) {
            logger.warn("[⚠️] BRIDGEPEER not found or empty for conferenceRoom: {}", conferenceRoom);
            return null;
        }

        // Remove ";2" or any ";..." from the channel string
        int semicolonIndex = conferenceRoomChannel.indexOf(';');
        if (semicolonIndex != -1) {
            logger.debug("[ℹ️] Stripping semicolon suffix from channel: {}", conferenceRoomChannel);
            conferenceRoomChannel = conferenceRoomChannel.substring(0, semicolonIndex);
        }

        logger.info("[✅] Resolved conferenceRoomChannel for {}: {}", conferenceRoom, conferenceRoomChannel);
        return conferenceRoomChannel;
    }

    public String getCustomerChannel(String destinationChannel) {
        if (stringChannelGroupMap != null && !stringChannelGroupMap.isEmpty()) {
            for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
                ChannelGroup channelGroup = entry.getValue();
                if (channelGroup != null && destinationChannel.equals(channelGroup.getAgentChannel())) {
                    return channelGroup.getCustomerChannel();
                }
            }
        }
        return null; // If no match found
    }

    public String getAgentChannel(String destinationChannel) {
        if (stringChannelGroupMap != null && !stringChannelGroupMap.isEmpty()) {
            for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
                ChannelGroup channelGroup = entry.getValue();
                if (channelGroup != null && destinationChannel.equals(channelGroup.getCustomerChannel())) {
                    return channelGroup.getAgentChannel();
                }
            }
        }
        return null; // If no match found
    }

    public void addChannelToGroup(String pbxExt, String conferenceRoom) {
        ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceRoom);

        if (channelGroup != null) {

            if (pbxExt != null && !pbxExt.trim().isEmpty()) {
                String channel = "PJSIP/" + pbxExt;

                // Set AgentTransferChannel
                channelGroup.setAgentTranferChannel(channel);

                // Initialize channels set if null
                if (channelGroup.getChannels() == null) {
                    logger.warn("⚠️ channelGroup.getChannels() is null. Initializing new Set for ConferenceRoom [{}]", conferenceRoom);
                    channelGroup.setChannels(new HashSet<>());
                }

                // Add channel to channels set
                boolean added = channelGroup.getChannels().add(channel);

                if (added) {
                    logger.info("✅ Added channel [{}] to channelGroup for ConferenceRoom [{}]", channel, conferenceRoom);
                } else {
                    logger.info("ℹ️ Channel [{}] already exists in channelGroup for ConferenceRoom [{}]", channel, conferenceRoom);
                }

                // Put back into map (if map needs explicit update)
                stringChannelGroupMap.put(conferenceRoom, channelGroup);
            } else {
                logger.error("❌ Cannot add channel: pbxExt is null or empty for ConferenceRoom [{}]", conferenceRoom);
            }
        } else {
            logger.error("❌ No channelGroup found for ConferenceRoom [{}]", conferenceRoom);
        }

    }

    public String addAgentToConference(ConferenceRequest request) {
        try {
            String conferenceRoom = request.getConferenceRoom();
            OriginateAction agiAction = new OriginateAction();
            agiAction.setChannel("PJSIP/" + request.getPbxExt());
            agiAction.setApplication("AGI");
            agiAction.setData("AGI:async");
            agiAction.setAsync(true);
            agiAction.setCallerId(request.getFromExt());
            agiAction.setAccount(request.getFromExt());
            agiAction.setActionId(request.getCallID());
            agiAction.setVariable("PJSIP_HEADER(add,X-CALL-ID)", request.getCallID());
            agiAction.setVariable("callId", request.getCallID());
            agiAction.setVariable("actionId", request.getCallID());
            agiAction.setVariable("conferenceId", conferenceRoom);
            agiAction.setVariable("tenantId", request.getTenantId());
            agiAction.setVariable("campaignType", "Conference");
            agiAction.setVariable("AMI","AMI");
            if (customerDetailVarMap != null && customerDetailVarMap.containsKey(request.getConferenceRoom())) {
                if (customerDetailVarMap.get(request.getConferenceRoom()) != null) {
                    Map<String, String> varMap = customerDetailVarMap.get(request.getConferenceRoom());
                    String queueName = varMap.getOrDefault("queueName", "defaultQueue");
                    String actionId = varMap.getOrDefault("actionId", "defaultAction");
                    String campaignId = varMap.getOrDefault("campaignId", "defaultAction");
                    String strategy = varMap.getOrDefault("strategy", "defaultAction");
                    String campaignName = varMap.getOrDefault("campaignName", "defaultAction");
                    String callMode = varMap.getOrDefault("callMode", "defaultAction");
                    String callUniqueId = varMap.getOrDefault("callUniqueId", "defaultAction");
                    String customerNo = varMap.getOrDefault("customerNo", "defaultAction");

                    logger.info("Retrieved from VarSet: queueName = {}, actionId = {} , campaignId = {} , strategy = {} ", queueName, actionId, campaignId, strategy);


                    agiAction.setVariable("conferenceId", conferenceRoom);
                    agiAction.setVariable("tenantId", request.getTenantId());
                    agiAction.setVariable("PJSIP_HEADER(add,X-TenantId)", request.getTenantId());
                    agiAction.setVariable("PJSIP_HEADER(add,X-actionId)", actionId);
                    agiAction.setVariable("PJSIP_HEADER(add,X-CustomerNo)", customerNo);
                    agiAction.setVariable("PJSIP_HEADER(add,X-FromAgent)", request.getFromExt());
                    agiAction.setVariable("PJSIP_HEADER(add,X-ToAgent)", request.getPbxExt());
                    agiAction.setVariable("PJSIP_HEADER(add,X-ConferenceRoom)", conferenceRoom);
                    agiAction.setVariable("PJSIP_HEADER(add,X-CallType)", "Conference");
                    agiAction.setVariable("PJSIP_HEADER(add,X-CallMode)", "Conference");
                    agiAction.setVariable("transferType", "Conference");
                    asteriskService.setCrmHeaderbyMobile(agiAction, customerNo);
                    agiAction.setCallerId(customerNo);
                    agiAction.setAccount(customerNo);
                }
            }
            ManagerResponse response = asteriskService.executeActionTimeout(agiAction);
            if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
                logger.info("addAgentToConference Found ConferenceRoom [{}] in stringChannelGroupMap", conferenceRoom);
                addChannelToGroup(request.getPbxExt(), conferenceRoom);
                logger.info("addAgentToConference Updated ChannelGroup for ConferenceRoom [{}] in stringChannelGroupMap", conferenceRoom);
            } else {
                logger.warn("addAgentToConference ConferenceRoom [{}] not found in stringChannelGroupMap", conferenceRoom);
            }


            if (response == null || !"Success".equalsIgnoreCase(response.getResponse())) {
                logger.warn("Async AGI command failed for attendTransfer . Consider enabling Async AGI in the dial plan.");
                return "Error";
            } else {
                logger.info("Async AGI command for attend Transfer executed successfully." + response.toString());
                return "Success";
            }
        } catch (Exception e) {
            logger.error("Error executing Async AGI command fro attendTransfer : {}", e.getMessage(), e);
            return "Error";
        }
    }

    private long extractSuffixNumber(String channel) {
        try {
            String[] parts = channel.split("-");
            if (parts.length == 2) {
                return Long.parseLong(parts[1], 16); // parse hex to decimal
            }
        } catch (Exception e) {
            logger.warn("Failed to extract suffix from channel: {}", channel, e);
        }
        return 0; // fallback
    }

    public String kickAgentFromConference(ConferenceRequest request) {
        try {
            String agentChannel = "";
            if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(request.getConferenceRoom())) {
                ChannelGroup channelGroup = stringChannelGroupMap.get(request.getConferenceRoom());
                if (channelGroup != null && request.getPbxExt() != null) {

                    // Get all channels for this agent
                    List<String> matchedChannels = channelGroup.getChannels()
                            .stream()
                            .filter(s -> s.startsWith("PJSIP/" + request.getPbxExt() + "-")) // Only suffix channels
                            .sorted(Comparator.comparing(this::extractSuffixNumber)) // sort by suffix
                            .collect(Collectors.toList());

                    if (!matchedChannels.isEmpty()) {
                        logger.info("Matched channels for {}: {}", request.getPbxExt(), matchedChannels);

                        // 👉 For example, get the latest one (highest suffix)
                        agentChannel = matchedChannels.get(matchedChannels.size() - 1);
                        logger.info("Latest matched channel: " + agentChannel);

                        // 🟢 You can now kick this agentChannel or handle as needed
                        // kickLogic(agentChannel);

                    } else {
                        logger.info("No matching channel found for: {}", request.getPbxExt());
                        return "Agent not found in the conference";
                    }

                } else {
                    return "Channel group or PBX extension is null";
                }

                if (agentChannel.isEmpty()) {
                    return "Agent not found in the conference";
                }
            }
            ConfbridgeKickAction kickAction = new ConfbridgeKickAction();
            kickAction.setConference(request.getConferenceRoom());
            kickAction.setChannel(agentChannel);
            logger.info("Kicking agent from conference: {}", agentChannel);
//            asteriskService.hangup(agentChannel);
            ManagerResponse response = asteriskService.executeActionTimeout(kickAction);
            if ("Success".equals(response.getResponse())) {
                return "Agent " + agentChannel + " removed from conference " + request.getConferenceRoom();
            } else {
                return "Failed to remove agent: " + response.getMessage();
            }
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    public String muteAgentFromConference(ConferenceRequest request) {
        try {

            String agentChannel = null;
            String conf = request.getConferenceRoom();
            String ext = request.getFromExt();
            ChannelGroup channelGroup = stringChannelGroupMap.get(conf);
            if (channelGroup != null) {
                if (ext != null && !ext.isEmpty()) {
                    agentChannel =
                            Stream.of(
                                            channelGroup.getAgentChannel(),
                                            channelGroup.getAgentTranferChannel(),
                                            channelGroup.getChannelOne(),
                                            channelGroup.getChannelTwo(),
                                            channelGroup.getChannelThree(),
                                            channelGroup.getChannelFour(),
                                            channelGroup.getChannelFive()
                                    )
                                    .filter(ch -> containsExt(ch, ext))
                                    .findFirst()
                                    .orElse(null);
                }
            }

            // Fallbacks
            if (agentChannel == null || agentChannel.isEmpty()) {
                agentChannel = (ext != null) ? ext : ""; // or keep null if that’s preferred
            }
            ConfbridgeMuteAction muteAction = new ConfbridgeMuteAction();
            muteAction.setConference(request.getConferenceRoom());

            if (request.isCustomer()) {
//                muteAction.setChannel(customerChannel);
                asteriskService.playHoldOnConference(request.getConferenceRoom(), "mute");
            }
//                try {
//                    playHoldMusiconChannel(customerChannel);
//                }catch{
//                    logger.info("Play Hold Music on Channel {} ",e.getMessage());
//                }
//            }else {
//                muteAction.setChannel(agentChannel);
//            }


            ManagerResponse response = asteriskService.executeActionTimeout(muteAction);

            if ("Success".equals(response.getResponse())) {
                return "Agent " + agentChannel + " removed from conference " + request.getConferenceRoom();
            } else {
                return "Failed to remove agent: " + response.getMessage();
            }

        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    private static boolean containsExt(String channel, String ext) {
        return channel != null && ext != null && !ext.isEmpty() && channel.contains(ext);
    }

    public String unMuteAgentFromConference(ConferenceRequest request) {
        try {

            String agentChannel = null;
            String conf = request.getConferenceRoom();
            String ext = request.getFromExt();
            ChannelGroup channelGroup = stringChannelGroupMap.get(conf);
            if (channelGroup != null) {
                if (ext != null && !ext.isEmpty()) {
                    agentChannel =
                            Stream.of(
                                            channelGroup.getAgentChannel(),
                                            channelGroup.getAgentTranferChannel(),
                                            channelGroup.getChannelOne(),
                                            channelGroup.getChannelTwo(),
                                            channelGroup.getChannelThree(),
                                            channelGroup.getChannelFour(),
                                            channelGroup.getChannelFive()
                                    )
                                    .filter(ch -> containsExt(ch, ext))
                                    .findFirst()
                                    .orElse(null);
                }
            }

            // Fallbacks
            if (agentChannel == null || agentChannel.isEmpty()) {
                agentChannel = (ext != null) ? ext : ""; // or keep null if that’s preferred
            }
            ConfbridgeUnmuteAction unMuteAction = new ConfbridgeUnmuteAction();
            unMuteAction.setConference(request.getConferenceRoom());
            if (request.isCustomer()) {
//                unMuteAction.setChannel(customerChannel);
                asteriskService.playHoldOnConference(request.getConferenceRoom(), "unmute");
            }
//            else {
//                unMuteAction.setChannel(agentChannel);
//            }
            ManagerResponse response = asteriskService.executeActionTimeout(unMuteAction);

            if ("Success".equals(response.getResponse())) {
                return "Agent " + agentChannel + " removed from conference " + request.getConferenceRoom();
            } else {
                return "Failed to remove agent: " + response.getMessage();
            }

        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }


    public String onMuteorUnMuteAgentFromConference(String conferenceRoom, String type, String ext) {
        logger.info("onMuteorUnMuteAgentFromConference called for ConferenceRoom: {}, FromExt: {}, Action: {}",
                conferenceRoom, ext, type);
        try {
            String agentChannel = null;
            String customerChannel = null;

            if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
                ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceRoom);
                customerChannel = channelGroup.getCustomerChannel();

                if (channelGroup != null && ext != null) {
                    logger.debug("Checking agent channels for FromExt: {}", ext);

                    if (channelGroup.getAgentChannel() != null && channelGroup.getAgentChannel().contains(ext)) {
                        agentChannel = channelGroup.getAgentChannel();
                    } else if (channelGroup.getAgentTranferChannel() != null && channelGroup.getAgentTranferChannel().contains(ext)) {
                        agentChannel = channelGroup.getAgentTranferChannel();
                    } else if (channelGroup.getChannelOne() != null && channelGroup.getChannelOne().contains(ext)) {
                        agentChannel = channelGroup.getChannelOne();
                    } else if (channelGroup.getChannelTwo() != null && channelGroup.getChannelTwo().contains(ext)) {
                        agentChannel = channelGroup.getChannelTwo();
                    } else if (channelGroup.getChannelThree() != null && channelGroup.getChannelThree().contains(ext)) {
                        agentChannel = channelGroup.getChannelThree();
                    } else if (channelGroup.getChannelFour() != null && channelGroup.getChannelFour().contains(ext)) {
                        agentChannel = channelGroup.getChannelFour();
                    } else if (channelGroup.getChannelFive() != null && channelGroup.getChannelFive().contains(ext)) {
                        agentChannel = channelGroup.getChannelFive();
                    }
                }
                if (agentChannel == null || agentChannel.isEmpty()) {
                    logger.warn("Agent not found in the conference for FromExt: {}", ext);
                    return "Agent not found in the conference";
                }
            } else {
                logger.warn("No channel group found for ConferenceRoom: {}", conferenceRoom);
                return "Conference room not found";
            }

            ManagerResponse response = null;

            if ("mute".equalsIgnoreCase(type)) {
                logger.info("Muting agent channel: {} in conference: {}", agentChannel, conferenceRoom);
                ConfbridgeMuteAction muteAction = new ConfbridgeMuteAction();
                muteAction.setConference(conferenceRoom);
                muteAction.setChannel(agentChannel);
                response = asteriskService.executeActionTimeout(muteAction);
            } else {
                logger.info("Unmuting agent channel: {} in conference: {}", agentChannel, conferenceRoom);
                ConfbridgeUnmuteAction unMuteAction = new ConfbridgeUnmuteAction();
                unMuteAction.setConference(conferenceRoom);
                unMuteAction.setChannel(agentChannel);
                response = asteriskService.executeActionTimeout(unMuteAction);
            }

            if (response != null && "Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("Agent {} successfully {}d in conference {}", agentChannel, type, conferenceRoom);
                return "Agent " + agentChannel + " " + type + "d from conference " + conferenceRoom;
            } else {
                logger.error("Failed to {} agent: {} | Reason: {}", type, agentChannel, response != null ? response.getMessage() : "No response from Asterisk");
                return "Failed to " + type + " agent: " + (response != null ? response.getMessage() : "No response");
            }

        } catch (Exception e) {
            logger.error("Exception occurred while trying to {} agent in conference {}: {}", type, conferenceRoom, e.getMessage(), e);
            return "Error while trying to " + type + " agent: " + e.getMessage();
        }
    }

    public String onSlientorRemoveSlientAgentFromConference(String conferenceRoom, String type, String ext) {
        logger.info("onMuteorUnMuteAgentFromConference called for ConferenceRoom: {}, FromExt: {}, Action: {}",
                conferenceRoom, ext, type);
        try {
            String agentChannel = null;
            String customerChannel = null;

            if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceRoom)) {
                ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceRoom);
                customerChannel = channelGroup.getCustomerChannel();

                if (channelGroup != null && ext != null) {
                    logger.debug("Checking agent channels for FromExt: {}", ext);

                    if (channelGroup.getAgentChannel() != null && channelGroup.getAgentChannel().contains(ext)) {
                        agentChannel = channelGroup.getAgentChannel();
                    } else if (channelGroup.getAgentTranferChannel() != null && channelGroup.getAgentTranferChannel().contains(ext)) {
                        agentChannel = channelGroup.getAgentTranferChannel();
                    } else if (channelGroup.getChannelOne() != null && channelGroup.getChannelOne().contains(ext)) {
                        agentChannel = channelGroup.getChannelOne();
                    } else if (channelGroup.getChannelTwo() != null && channelGroup.getChannelTwo().contains(ext)) {
                        agentChannel = channelGroup.getChannelTwo();
                    } else if (channelGroup.getChannelThree() != null && channelGroup.getChannelThree().contains(ext)) {
                        agentChannel = channelGroup.getChannelThree();
                    } else if (channelGroup.getChannelFour() != null && channelGroup.getChannelFour().contains(ext)) {
                        agentChannel = channelGroup.getChannelFour();
                    } else if (channelGroup.getChannelFive() != null && channelGroup.getChannelFive().contains(ext)) {
                        agentChannel = channelGroup.getChannelFive();
                    }
                }
                if (agentChannel == null || agentChannel.isEmpty()) {
                    logger.warn("Agent not found in the conference for FromExt: {}", ext);
                    return "Agent not found in the conference";
                }
            } else {
                logger.warn("No channel group found for ConferenceRoom: {}", conferenceRoom);
                return "Conference room not found";
            }

            ManagerResponse response = null;

            if ("mute".equalsIgnoreCase(type)) {
                logger.info("Muting agent channel: {} in conference: {}", agentChannel, conferenceRoom);
//                ConfbridgeMuteAction muteAction = new ConfbridgeMuteAction();
//                muteAction.setConference(conferenceRoom);
//                muteAction.setChannel(agentChannel);
                response = asteriskService.makeAgentSilent(agentChannel, conferenceRoom);
            } else {
                logger.info("Unmuting agent channel: {} in conference: {}", agentChannel, conferenceRoom);
//                ConfbridgeUnmuteAction unMuteAction = new ConfbridgeUnmuteAction();
//                unMuteAction.setConference(conferenceRoom);
//                unMuteAction.setChannel(agentChannel);
//                response = asteriskService.executeActionTimeout(unMuteAction);
                if (agentChannel != null) {
                    logger.info("Unmute agent channel: {} in conference: {}", agentChannel, conferenceRoom);
                    response = asteriskService.restoreAgentToConference(agentChannel, conferenceRoom);
                } else {
                    logger.info("No agent channel: {} in conference: {}", agentChannel, conferenceRoom);
                }
            }
            String res = muteOrUnmuteSipChannelsInConference(conferenceRoom, type);


            if (response != null && "Success".equalsIgnoreCase(response.getResponse())) {
                logger.info("Agent {} successfully {}d in conference {}", agentChannel, type, conferenceRoom);
                return "Agent " + agentChannel + " " + type + "d from conference " + conferenceRoom + "All channel response : " + res;
            } else {
                logger.error("Failed to {} agent: {} | Reason: {}", type, agentChannel, response != null ? response.getMessage() : "No response from Asterisk");
                return "Failed to " + type + " agent: " + (response != null ? response.getMessage() : "No response") + " All channel response : " + res;
            }

        } catch (Exception e) {
            logger.error("Exception occurred while trying to {} agent in conference {}: {}", type, conferenceRoom, e.getMessage(), e);
            return "Error while trying to " + type + " agent: " + e.getMessage();
        }
    }

    public String muteOrUnmuteSipChannelsInConference(String conferenceId, String type) {
        logger.info("Starting to {} only SIP/PJSIP channels in conference '{}'", type, conferenceId);

        try {
            // Step 1: Use CommandAction to get active channels in the conference
            CommandAction listAction = new CommandAction("confbridge list " + conferenceId);
            CommandResponse listResponse = (CommandResponse) asteriskService.executeAction(listAction);
            List<String> sipChannels = new ArrayList<>();
            List<String> resultLines = listResponse.getResult();
            if (resultLines == null || resultLines.isEmpty()) {
                logger.warn("No channels found in conference '{}'", conferenceId);
//                return "No channels found in conference " + conferenceId;
                sipChannels = Optional.ofNullable(getAgentByConferenceId(conferenceId))
                        .orElse(Collections.emptyList()) // Fallback if null
                        .stream()
                        .filter(Objects::nonNull) // Remove any null entries in the list
                        .filter(channel -> channel.startsWith("SIP/") || channel.startsWith("PJSIP/")) // Filter SIP/PJSIP
                        .collect(Collectors.toList());
            } else {

                logger.info("Raw confbridge list output: {}", resultLines);

                for (String line : resultLines) {
                    if (line.startsWith("SIP/") || line.startsWith("PJSIP/")) {
                        String[] parts = line.trim().split("\\s+"); // split by whitespace
                        if (parts.length > 0) {
                            String channel = parts[0]; // First column is channel name
                            sipChannels.add(channel);
                        }
                    }
                }
            }
            // Step 2: Filter only SIP and PJSIP channels


            if (sipChannels.isEmpty()) {
                logger.warn("No SIP or PJSIP channels found in conference '{}'", conferenceId);
                return "No SIP/PJSIP channels found in conference " + conferenceId;
            }

            logger.info("Found {} SIP/PJSIP channels: {}", sipChannels.size(), sipChannels);

            // Step 3: Mute or unmute each SIP/PJSIP channel
            for (String channel : sipChannels) {
                ManagerResponse actionResponse;

                if ("mute".equalsIgnoreCase(type)) {
                    ConfbridgeMuteAction muteAction = new ConfbridgeMuteAction();
                    muteAction.setConference(conferenceId);
                    muteAction.setChannel(channel);

                    actionResponse = asteriskService.executeAction(muteAction);
                    logger.info("Muted channel '{}': {}", channel, actionResponse.getMessage());

                } else if ("unmute".equalsIgnoreCase(type)) {
                    ConfbridgeUnmuteAction unmuteAction = new ConfbridgeUnmuteAction();
                    unmuteAction.setConference(conferenceId);
                    unmuteAction.setChannel(channel);

                    actionResponse = asteriskService.executeAction(unmuteAction);
                    logger.info("Unmuted channel '{}': {}", channel, actionResponse.getMessage());

                } else {
                    logger.error("Invalid type '{}'. Must be 'mute' or 'unmute'.", type);
                    return "FAILED: Invalid type '" + type + "'. Must be 'mute' or 'unmute'.";
                }

                if (!"Success".equalsIgnoreCase(actionResponse.getResponse())) {
                    logger.warn("Action '{}' failed for channel '{}': {}", type, channel, actionResponse.getMessage());
                }
            }

            logger.info("Successfully completed '{}' for all SIP/PJSIP channels in conference '{}'", type, conferenceId);
            return "SUCCESS: All SIP/PJSIP channels " + type + "d in conference " + conferenceId;

        } catch (Exception e) {
            logger.error("Exception while trying to {} SIP/PJSIP channels in conference '{}': {}", type, conferenceId, e.getMessage());
            return "FAILED: Exception occurred - " + e.getMessage();
        }
    }


    public ManagerResponse makeAgentSilent(String agentChannel, String conferenceId) {
        logger.info("Making agent channel '{}' silent for conference '{}'", agentChannel, conferenceId);

        ManagerResponse response = null;
        try {
            // Step 1: Kick agent from the current conference

            CommandAction kick = new CommandAction("confbridge kick " + conferenceId + " " + agentChannel);
            asteriskService.executeAction(kick);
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
            response = asteriskService.executeActionTimeout(redirect);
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


            response = asteriskService.executeActionTimeout(redirect);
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


//    public void customerDetails(Map<String, String> stringStringMap, String conferenceId) {
//        customerDetailVarMap.put(conferenceId, stringStringMap);
//    }

    // Class-level maps
    private Map<String, Map<String, Object>> queueStatsMap = new ConcurrentHashMap<>();

    public void customerDetails(Map<String, String> stringStringMap, String conferenceId) {
        try {
            if (stringStringMap == null || conferenceId == null || conferenceId.isEmpty()) {
                logger.warn("❌ Invalid data: conferenceId or customer map is null/empty");
                return;
            }

            // Save customer details
            customerDetailVarMap.put(conferenceId, stringStringMap);

            // Process queueName
            String queueName = stringStringMap.get("queueName");
            if (queueName != null && !queueName.trim().isEmpty()) {
                LocalDate today = LocalDate.now();

                // Get existing stats or create new
                Map<String, Object> queueStats = queueStatsMap.getOrDefault(queueName, new HashMap<>());
                LocalDate lastUpdated = (LocalDate) queueStats.getOrDefault("date", today);

                if (!lastUpdated.equals(today)) {
                    queueStats.put("count", 1);
                    queueStats.put("date", today);
                    logger.info("🔄 Resetting count for queue [{}] as it's a new day", queueName);
                } else {
                    int currentCount = (int) queueStats.getOrDefault("count", 0);
                    queueStats.put("count", currentCount + 1);
                }

                // Update queueStatsMap
                queueStatsMap.put(queueName, queueStats);

                logger.debug("✅ Updated queueStatsMap for [{}]: {}", queueName, queueStats);
            } else {
                logger.warn("⚠️ queueName is null/empty in customer data. Skipping stats update.");
            }

        } catch (Exception e) {
            logger.error("🔥 Error in customerDetails for conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
        }
    }


    public Optional<String> getActionId(String conferenceId) {
        return Optional.ofNullable(customerDetailVarMap.get(conferenceId))
                .map(map -> map.get("actionId"));
    }

    public String getActionIdbyConfId(String conferenceId) {
        try {
            logger.info("[🔍] Fetching actionId for conferenceId={}", conferenceId);

            String actionId = Optional.ofNullable(customerDetailVarMap.get(conferenceId))
                    .map(map -> map.get("actionId"))
                    .orElse(null);

            if (actionId != null) {
                logger.info("[✅] Found actionId={} for conferenceId={}", actionId, conferenceId);
            } else {
                logger.warn("[⚠️] No actionId found for conferenceId={}", conferenceId);
            }

            return actionId;
        } catch (Exception e) {
            logger.error("[❌] Error while fetching actionId for conferenceId={}: {}", conferenceId, e.getMessage(), e);
            return null;
        }
    }

    public String getTenantIdbyConfId(String conferenceId) {
        try {
            logger.info("[🔍] Fetching TenantId for conferenceId={}", conferenceId);

            String tenantId = Optional.ofNullable(customerDetailVarMap.get(conferenceId))
                    .map(map -> map.get("tenantId"))
                    .orElse(null);

            if (tenantId != null) {
                logger.info("[✅] Found TenantId={} for conferenceId={}", tenantId, conferenceId);
            } else {
                logger.warn("[⚠️] No TenantId found for conferenceId={}", conferenceId);
            }

            return tenantId;
        } catch (Exception e) {
            logger.error("[❌] Error while fetching TenantId for conferenceId={}: {}", conferenceId, e.getMessage());
            return null;
        }
    }
    public String getCustomerNobyConfId(String conferenceId) {
        try {
            logger.info("[🔍] Fetching Customer No for conferenceId={}", conferenceId);

            String CustomerNo = Optional.ofNullable(customerDetailVarMap.get(conferenceId))
                    .map(map -> map.get("customerNo"))
                    .orElse(null);

            if (CustomerNo != null) {
                logger.info("[✅] Found CustomerNo={} for conferenceId={}", CustomerNo, conferenceId);
            } else {
                logger.warn("[⚠️] No CustomerNo found for conferenceId={}", conferenceId);
            }

            return CustomerNo;
        } catch (Exception e) {
            logger.error("[❌] Error while fetching CustomerNo for conferenceId={}: {}", conferenceId, e.getMessage(), e);
            return null;
        }
    }


    public String getActionID(String ext) {
        if (ext == null || ext.trim().isEmpty()) {
            return null;
        }

        String pbx = "PJSIP/" + ext;

        for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
            ChannelGroup channelGroup = entry.getValue();
            if (channelGroup == null || channelGroup.getAgentChannel() == null) {
                continue;
            }

            if (!channelGroup.getAgentChannel().contains(pbx)) {
                continue;
            }

            if (customerDetailVarMap == null || customerDetailVarMap.isEmpty()) {
                continue;
            }

            Map<String, String> customerVars = customerDetailVarMap.get(entry.getKey());
            if (customerVars == null) {
                continue;
            }

            String actionId = null;
//            if (actionId != null && !actionId.isEmpty()) {
//                return actionId;
//            }else{
//                actionId = customerVars.get("actionid");
//            }

            if (customerVars != null) {
                if (customerVars.containsKey("actionidforUI")
                        && customerVars.get("actionidforUI") != null
                        && !customerVars.get("actionidforUI").isEmpty()) {

                    actionId = customerVars.get("actionidforUI");

                } else if (customerVars.containsKey("actionid")
                        && customerVars.get("actionid") != null
                        && !customerVars.get("actionid").isEmpty()) {

                    actionId = customerVars.get("actionid");

                } else if (customerVars.containsKey("actionId")
                        && customerVars.get("actionId") != null
                        && !customerVars.get("actionId").isEmpty()) {

                    actionId = customerVars.get("actionId");

                } else {
                    logger.warn("[⚠️] No actionId found in customerVars for CallQueue. Returning null.");
                }
            }
            return actionId;

        }

        return null; // No match found
    }


    public String hangupConference(ConferenceRequest request) {
        if (request.getConferenceRoom() != null) {
            List<String> agentChannels = new ArrayList<>();
            String customerChannel = null;

            if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(request.getConferenceRoom())) {
                ChannelGroup channelGroup = stringChannelGroupMap.get(request.getConferenceRoom());

                if (channelGroup != null && request.getFromExt() != null) {
                    String fromExt = request.getFromExt();

                    if (channelGroup.getAgentTranferChannel() != null && channelGroup.getAgentTranferChannel().contains(fromExt)) {
                        agentChannels.add(channelGroup.getAgentTranferChannel());
                    }
                    if (channelGroup.getChannelOne() != null && channelGroup.getChannelOne().contains(fromExt)) {
                        agentChannels.add(channelGroup.getChannelOne());
                    }
                    if (channelGroup.getChannelTwo() != null && channelGroup.getChannelTwo().contains(fromExt)) {
                        agentChannels.add(channelGroup.getChannelTwo());
                    }
                    if (channelGroup.getChannelThree() != null && channelGroup.getChannelThree().contains(fromExt)) {
                        agentChannels.add(channelGroup.getChannelThree());
                    }
                    if (channelGroup.getChannelFour() != null && channelGroup.getChannelFour().contains(fromExt)) {
                        agentChannels.add(channelGroup.getChannelFour());
                    }
                    if (channelGroup.getChannelFive() != null && channelGroup.getChannelFive().contains(fromExt)) {
                        agentChannels.add(channelGroup.getChannelFive());
                    }
                }

                if (channelGroup != null) {
                    customerChannel = channelGroup.getCustomerChannel();
                }

                if (agentChannels.isEmpty()) {
                    return "Agent not found in the conference";
                }
            }

            if (request.isCustomer()) {
                return asteriskService.hangup(customerChannel);
            } else {
                // If multiple agent channels matched, hangup all of them
                for (String channel : agentChannels) {
                    asteriskService.hangup(channel);
                }
                return "Agent channels hung up: " + agentChannels.size();
            }
        }
        return null;
    }


    public boolean connectAgentorNot(String channel) {
        for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
            ChannelGroup group = entry.getValue();

            if (group.getCustomerChannel().equals(channel)) {
                String agent = group.getAgentChannel();
                String conferenceId = entry.getKey();
                List<String> agents = group.getChannels().stream().toList().stream().filter(s -> s.contains("PJSIP")).collect(Collectors.toList());

                logger.info("List of agent is conneceted {} ", agents);
                logger.info("🔗 Agent Channel: " + agent);
                logger.info("📞 Conference ID: " + conferenceId);

                if (agent != null && !agent.isEmpty() && agents.size() > 0) {
                    return true;
                } else {
                    return false;
                }
            }
        }
        return false; // Channel not found
    }

    public void customerHangup(String channel) {
        for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
            ChannelGroup group = entry.getValue();

            // Check if the provided channel is the customer's channel
            if (group.getCustomerChannel().equalsIgnoreCase(channel)) {
                String agent = group.getAgentChannel();
                String conferenceId = entry.getKey(); // Assuming the conference ID is stored as the map key
                String agentTransfer = group.getAgentTranferChannel();

                // Log the relevant information
                logger.info("🔗 Agent Channel: " + agent);
                logger.info("📞 Conference ID: " + conferenceId);

                // Hang up all associated channels that are not null
                hangupIfAllChannels(group, channel);

                // Handle agent's channel hangup
                if (agent != null && !agent.isEmpty()) {
                    try {
                        asteriskService.hangup(agent);
                        logger.info("Agent channel got disconnected {} , for this customer {} ", agent, channel);
                    } catch (Exception e) {
                        logger.error("Failed to hang up agent channel {} for customer {}: {}", agent, channel, e.getMessage());
                    }
                } else {
                    logger.info("No agent connected with this customer channel: " + channel);
                }

                // Optionally break the loop since we found the matching channel
                break;
            }
        }
    }

    // Method to hang up all non-null channels
    private void hangupIfAllChannels(ChannelGroup group, String customerChannel) {
        List<String> channelsToHangup = new ArrayList<>();

        // Add non-null channels to the list
        addChannelIfNotNull(channelsToHangup, group.getCustomerChannel());
        addChannelIfNotNull(channelsToHangup, group.getAgentChannel());
        addChannelIfNotNull(channelsToHangup, group.getAgentTranferChannel());
        addChannelIfNotNull(channelsToHangup, group.getChannelOne());
        addChannelIfNotNull(channelsToHangup, group.getChannelTwo());
        addChannelIfNotNull(channelsToHangup, group.getChannelThree());
        addChannelIfNotNull(channelsToHangup, group.getChannelFour());
        addChannelIfNotNull(channelsToHangup, group.getChannelFive());
        addChannelIfNotNull(channelsToHangup, group.getBargainChannelId());


        // Hang up all non-null channels and log the action
        for (String channel : channelsToHangup) {
            if (channel != null && !channel.isEmpty()) {
                try {
                    asteriskService.hangup(channel);
                    logger.info("Channel {} got disconnected for this customer {}", channel, customerChannel);
                } catch (Exception e) {
                    logger.error("Failed to hang up channel {} for customer {}: {}", channel, customerChannel, e.getMessage());
                }
            }
        }
    }

    // Helper method to add a channel to the list if it is not null or empty
    private void addChannelIfNotNull(List<String> channelsToHangup, String channel) {
        if (channel != null && !channel.isEmpty()) {
            channelsToHangup.add(channel);
        }
    }


    public String getCustomerByConferenceId(String conferenceId) {
        ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceId);
        if (channelGroup != null) {
            return channelGroup.getCustomerChannel();
        }
        return null;
    }

    public String getConferenceIdbyCustomerChannel(String channel) {
        logger.info("🔍 Searching for Conference ID by Customer Channel: {}", channel);

        if (stringChannelGroupMap != null) {
            for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
                ChannelGroup group = entry.getValue();

                String customerChan = group.getCustomerChannel();
                if (customerChan != null && customerChan.equals(channel)) {
                    String agent = group.getAgentChannel();
                    String conferenceId = entry.getKey();

                    logger.info("🔗 Agent Channel: {}", agent);
                    logger.info("📞 Conference ID Found: {}", conferenceId);

                    if (conferenceId != null && !conferenceId.isEmpty()) {
                        return conferenceId;
                    }
                }
            }
        }

        logger.warn("❌ No Conference ID found for channel: {}", channel);
        return null;
    }

    public List<String> getAgentByConferenceId(String conferenceId) {
        ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceId);
        if (channelGroup != null) {
            List<String> listOfChannels = new ArrayList<>();
            Set<String> seen = new HashSet<>();

            Stream.of(
                            channelGroup.getCustomerChannel(),
                            channelGroup.getAgentChannel(),
                            channelGroup.getAgentTranferChannel(),
                            channelGroup.getChannelOne(),
                            channelGroup.getChannelTwo(),
                            channelGroup.getChannelThree(),
                            channelGroup.getChannelFour(),
                            channelGroup.getChannelFive(), channelGroup.getBargainChannelId()
                    ).filter(ch -> ch != null && !ch.trim().isEmpty() && seen.add(ch))
                    .forEach(listOfChannels::add);

            return listOfChannels; // or do further processing
        }
        return Collections.emptyList(); // or return null based on method requirement

    }


    public boolean hangup(String pbx) {
        for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
            ChannelGroup group = entry.getValue();


            if (group != null && group.getAgentChannel() != null && group.getAgentChannel().contains(pbx)) {
                String agent = group.getAgentChannel();
                String conferenceId = entry.getKey(); // assuming you have this field
                String customer = group.getCustomerChannel();
                logger.info("🔗 Agent Channel: " + agent);

                asteriskService.sendDisconnectMessageToChannelhangup(agent);
                logger.info("📞 Conference ID: " + conferenceId);
                boolean isHangup = hangupIfAllChannelsNull(group, customer);


                if (agent != null && !agent.isEmpty() && isHangup) {
                    logger.info("Agent channel got disconnected {} , for this customer {} ", agent, customer);
                    asteriskService.hangup(agent);

                    asteriskService.hangup(customer);
                    return true;
                } else {
                    logger.info("No Agent connect with this customer channel : " + customer);
                }
            }
        }
        return false;
    }

    public String getPbxWithCustomer(String channel) {
        for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
            ChannelGroup group = entry.getValue();

            if (group.getCustomerChannel().equals(channel)) {
                String agent = group.getAgentChannel();
                logger.info("🔗 Agent Channel: " + agent);
                return agent;
            }
        }
        return null; // or return "UNKNOWN"; based on your logic
    }

    public void progressiveCallHangup(String destinationChannel, String conferenceId) {
        // Store destinationChannel as key, and conferenceId as value
        conferenceHangupMap.put(destinationChannel, conferenceId);
        // Optionally log or take action
        logger.info("Stored hangup info: " + destinationChannel + " -> " + conferenceId);
    }

    public String hangupbothCustomerandAgentForProgressive(Map<String, String> stringStringMap, String channel) {
        boolean isAgent = false;

        for (Map.Entry<String, String> entry : stringStringMap.entrySet()) {
            String variable = entry.getKey();
            String value = entry.getValue();
            logger.info("Variable: " + variable + ", Value: " + value);

//            if (conferenceHangupMap != null && conferenceHangupMap.containsKey(channel)) {
//                isAgent = true;
//            }
//
//            if (!isAgent) {
//                continue;
//            }

            if ("BRIDGEPEER".equalsIgnoreCase(variable) && !value.isEmpty() && value != null) {
                try {
                    asteriskService.hangup(value); // Hangup customer
                    logger.info("Customer channel got disconnected: {}, for this agent channel: {}", value, channel);

                    asteriskService.hangup(channel); // Hangup agent
                    logger.info("Agent channel got disconnected: {}, for this customer channel: {}", channel, value);

                    return "Both channels hung up successfully. Customer channel: " + value;
                } catch (Exception e) {
                    logger.error("Error hanging up channels", e);
                    return "Error during hangup: " + e.getMessage();
                } finally {
                    conferenceHangupMap.remove(channel); // Cleanup
                    logger.info("Removed channel {} from conferenceHangupMap", channel);
                }
            } else {
                asteriskService.hangup(channel);
            }
        }
        return "BRIDGEPEER not found. No action taken.";
    }


    public boolean progressiveCallStatus(Map<String, String> stringStringMap, String channel) {
        if (conferenceHangupMap == null || !conferenceHangupMap.containsKey(channel)) {
            return false; // Not an agent, or no conference mapping
        }

        for (Map.Entry<String, String> entry : stringStringMap.entrySet()) {
            String variable = entry.getKey();
            String value = entry.getValue();

            logger.info("Variable: " + variable + ", Value: " + value);

            if ("BRIDGEPEER".equalsIgnoreCase(variable) && value != null && !value.isEmpty()) {
                if (channel.contains("PJSIP") && !value.contains("PJSIP") && value.contains("SIP")) {
                    return true; // Agent has answered
                }
            }
        }

        return false; // No BRIDGEPEER entry or value was empty
    }

    public String getProgressiveCustomerChannel(Map<String, String> stringStringMap, String channel) {
        if (conferenceHangupMap == null || !conferenceHangupMap.containsKey(channel)) {
            return null; // Not an agent or not in a conference
        }

        for (Map.Entry<String, String> entry : stringStringMap.entrySet()) {
            String variable = entry.getKey();
            String value = entry.getValue();

            logger.info("getProgressiveCustomerChannel -> Variable: {}, Value: {}", variable, value);

            if ("BRIDGEPEER".equalsIgnoreCase(variable) && value != null && !value.isEmpty()) {
                // Ensure agent is PJSIP and customer is SIP (not PJSIP)
                if (channel.contains("PJSIP") && !value.contains("PJSIP") && value.contains("SIP")) {
                    return value; // Customer channel found
                }
            }
        }

        return null; // No matching BRIDGEPEER found
    }

    public void agentHangup(String channel) {
        if (stringChannelGroupMap == null || channel == null || channel.trim().isEmpty()) {
            logger.warn("❌ Either stringChannelGroupMap or input channel is null/empty.");
            return;
        }

        for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
            ChannelGroup group = entry.getValue();
            if (group == null) {
                logger.warn("⚠️ ChannelGroup is null for key: {}", entry.getKey());
                continue;
            }

            if (channel.equalsIgnoreCase(group.getAgentChannel())) {
                String customer = group.getCustomerChannel();
                String confId = entry.getKey();
                logger.info("🔄 Agent channel disconnected: {}, checking for customer channel: {}", channel, customer);

                if (customer != null && !customer.trim().isEmpty()) {
                    boolean result = hangupIfAllChannelsNull(group, customer);
                    logger.info("👉 Hangup triggered for customer: {} = {}", customer, result);
                } else {
                    logger.warn("⚠️ Customer channel is null or empty for disconnected agent: {}", channel);

                    String agentChannel = null;
                    String fromExt = channel;

                    if (fromExt != null && !fromExt.isEmpty()) {
                        if (group.getAgentTranferChannel() != null && group.getAgentTranferChannel().equalsIgnoreCase(fromExt)) {
                            agentChannel = group.getAgentTranferChannel();
                        } else if (group.getChannelOne() != null && group.getChannelOne().equalsIgnoreCase(fromExt)) {
                            agentChannel = group.getChannelOne();
                        } else if (group.getChannelTwo() != null && group.getChannelTwo().equalsIgnoreCase(fromExt)) {
                            agentChannel = group.getChannelTwo();
                        } else if (group.getChannelThree() != null && group.getChannelThree().equalsIgnoreCase(fromExt)) {
                            agentChannel = group.getChannelThree();
                        } else if (group.getChannelFour() != null && group.getChannelFour().equalsIgnoreCase(fromExt)) {
                            agentChannel = group.getChannelFour();
                        } else if (group.getChannelFive() != null && group.getChannelFive().equalsIgnoreCase(fromExt)) {
                            agentChannel = group.getChannelFive();
                        }

                        logger.info("🔍 Matched alternative agent channel for extension {}: {}", fromExt, agentChannel);
                    } else {
                        logger.warn("⚠️ Request or fromExt is null. Cannot resolve alternative agent channel.");
                    }
                }

                return; // once matched and handled, we can exit loop
            }
        }

        logger.warn("⚠️ No matching ChannelGroup found for agent channel: {}", channel);
    }


    private boolean hangupIfAllChannelsNull(ChannelGroup group, String customerChannel) {
        if (group == null) {
            logger.warn("⚠️ ChannelGroup is null for customerChannel: {}", customerChannel);
            return false;
        }

        boolean allEmpty = Stream.of(
                group.getAgentTranferChannel(),
                group.getChannelOne(),
                group.getChannelTwo(),
                group.getChannelThree(),
                group.getChannelFour(),
                group.getChannelFive()
        ).allMatch(ch -> ch == null || ch.trim().isEmpty());

        if (allEmpty) {
            logger.info("🔌 All channels are null/empty in ChannelGroup. Hanging up customer channel: {}", customerChannel);
            try {
                asteriskService.hangup(customerChannel);
            } catch (Exception e) {
                logger.error("❌ Error while hanging up customer channel: {}", customerChannel, e);
            }
            return true;
        }

        logger.info("✅ Active channels found in ChannelGroup. No hangup for: {}", customerChannel);
        return false;
    }


    public boolean isCustomerAlive(String channelId) {
        return asteriskService.isChannelActive(channelId);
    }


    public void removeChannelFromAllGroups(String channelToRemove) {
        logger.info("🗑️ removeChannelFromAllGroups -> channelToRemove: {}", channelToRemove);

        if (channelToRemove == null || channelToRemove.isEmpty()) {
            logger.warn("⚠️ Channel to remove is null or empty. Skipping removal.");
            return;
        }

        boolean anyMatch = false;
        String pbxExt;

        // Extract PBX extension (e.g., 9202 from PJSIP/9202-xxxxxx)
        if (channelToRemove.startsWith("PJSIP/")) {
            String[] parts = channelToRemove.split("[/-]");
            if (parts.length >= 2) {
                pbxExt = parts[1];
            } else {
                pbxExt = null;
            }
        } else {
            pbxExt = null;
        }
        logger.info("📞 Extracted PBX Extension: {}", pbxExt);

        for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
            String confRoom = entry.getKey();
            ChannelGroup group = entry.getValue();
            boolean updated = false;

            if (group == null) continue;

//            logger.info("📋 Checking ChannelGroup [{}]: {}", confRoom, group);

            // Check and remove from individual fields
            if (removeIfMatch(group::getCustomerChannel, group::setCustomerChannel, channelToRemove, pbxExt, "CustomerChannel", confRoom))
                updated = true;

            if (removeIfMatch(group::getAgentChannel, group::setAgentChannel, channelToRemove, pbxExt, "AgentChannel", confRoom))
                updated = true;

            if (removeIfMatch(group::getAgentTranferChannel, group::setAgentTranferChannel, channelToRemove, pbxExt, "AgentTranferChannel", confRoom))
                updated = true;

            if (removeIfMatch(group::getChannelOne, group::setChannelOne, channelToRemove, pbxExt, "ChannelOne", confRoom))
                updated = true;

            if (removeIfMatch(group::getChannelTwo, group::setChannelTwo, channelToRemove, pbxExt, "ChannelTwo", confRoom))
                updated = true;

            if (removeIfMatch(group::getChannelThree, group::setChannelThree, channelToRemove, pbxExt, "ChannelThree", confRoom))
                updated = true;

            if (removeIfMatch(group::getChannelFour, group::setChannelFour, channelToRemove, pbxExt, "ChannelFour", confRoom))
                updated = true;

            if (removeIfMatch(group::getChannelFive, group::setChannelFive, channelToRemove, pbxExt, "ChannelFive", confRoom))
                updated = true;

            // Remove from channel set
            Set<String> channels = group.getChannels();
            if (channels != null) {
                boolean removed = channels.removeIf(ch -> ch.equals(channelToRemove) || (pbxExt != null && ch.contains(pbxExt)));
                if (removed) {
                    logger.info("✅ Removed [{}] (or matching PBX Ext [{}]) from channels in room: {}", channelToRemove, pbxExt, confRoom);
                    group.setChannels(channels);
                    updated = true;
                }
            }

            if (updated) {
                anyMatch = true;
                stringChannelGroupMap.put(confRoom, group); // Update group if needed
                logger.debug("🔄 Updated ChannelGroup for conference room: {}", confRoom);
            }
        }

        if (!anyMatch) {
            logger.warn("⚠️ Channel [{}] (or PBX Ext [{}]) not found in any conference room.", channelToRemove, pbxExt);
        }
    }

    private boolean removeIfMatch(Supplier<String> getter, Consumer<String> setter, String channelToRemove, String pbxExt, String fieldName, String confRoom) {
        String currentValue = getter.get();
        if (currentValue != null && (currentValue.equals(channelToRemove) || (pbxExt != null && currentValue.contains(pbxExt)))) {
            logger.info("️ Removed [{}] from [{}] in room [{}] (Previous value: [{}])", channelToRemove, fieldName, confRoom, currentValue);
            setter.accept(null);
            return true;
        }
        return false;
    }


    public boolean areAllAgentChannelsCleared(String confRoom) {
        logger.info("Checking the all agent channels in room or not : {}", confRoom);
        ChannelGroup group = null;
        if (confRoom != null && !confRoom.isEmpty()) {
            group = stringChannelGroupMap.get(confRoom);
            if (group == null) {
                logger.warn("No ChannelGroup found for conference room: {}", confRoom);
                return false;
            }
        }
        logger.info("On areAllAgentChannelsCleared Channel Groups {} ", group.toString());


        // 1️⃣ Check all individual fields (excluding CustomerChannel)
        boolean allCleared =
                isNullOrEmptyNew(group.getAgentChannel()) &&
                        isNullOrEmptyNew(group.getAgentTranferChannel()) &&
                        isNullOrEmptyNew(group.getChannelOne()) &&
                        isNullOrEmptyNew(group.getChannelTwo()) &&
                        isNullOrEmptyNew(group.getChannelThree()) &&
                        isNullOrEmptyNew(group.getChannelFour()) &&
                        isNullOrEmptyNew(group.getChannelFive());

        if (!allCleared) {
            logger.info("❌ Found active agent channels (excluding CustomerChannel).");
            return false;
        }

        // 2️⃣ Check channels set for PJSIP only
        Set<String> channels = group.getChannels();
        if (channels != null && !channels.isEmpty()) {
            for (String ch : channels) {
                if (ch != null && ch.startsWith("PJSIP/")) {
                    logger.info("❌ Active PJSIP channel found: {}", ch);
                    return false; // Active PJSIP channel
                }
            }
        }

        logger.info("✅ All agent channels cleared (excluding CustomerChannel, ignoring SIP/).");
        return true; // No active PJSIP channels
    }

    private boolean isNullOrEmptyNew(String channel) {
        return channel == null || channel.trim().isEmpty();
    }


    public void removeChannelFromGroups(String channelToRemove, String confRoom) {
        logger.info("Removing channel {} from conference room: {}", channelToRemove, confRoom);
        if (channelToRemove == null || channelToRemove.isEmpty()) {
            logger.warn("Channel to remove is null or empty. Skipping removal.");
            return;
        }

        boolean anyMatch = false;

        // Extract PBX extension (e.g., 9202 from PJSIP/9202-xxxxxx)
        String pbxExt = null;
        if (channelToRemove.startsWith("PJSIP/")) {
            String[] parts = channelToRemove.split("[/-]");
            if (parts.length >= 2) {
                pbxExt = parts[1];
            }
        }
        logger.info("📞 Extracted PBX Extension: {}", pbxExt);

        // If a specific conference room is given
        if (confRoom != null && !confRoom.isEmpty()) {
            ChannelGroup group = stringChannelGroupMap.get(confRoom);
            if (group == null) {
                logger.warn("No ChannelGroup found for conference room: {}", confRoom);
                return;
            }

            logger.info("On removeChannelFromGroups Channel Groups {} ", group.toString());

            boolean updated = false;

            if (channelToRemove.equals(group.getCustomerChannel())) {
                group.setCustomerChannel(null);
                logger.info("Removed from Customer Channel in room: {}", confRoom);
                updated = true;
            }

            if (channelToRemove.equals(group.getAgentChannel()) ||
                    (group.getAgentChannel() != null && group.getAgentChannel().contains(pbxExt))) {
                group.setAgentChannel(null);
                logger.info("Removed from AgentChannel in room: {}", confRoom);
                updated = true;
            }

            if (channelToRemove.equals(group.getAgentTranferChannel()) ||
                    (group.getAgentTranferChannel() != null && group.getAgentTranferChannel().contains(pbxExt))) {
                group.setAgentTranferChannel(null);
                logger.info("Removed from AgentTransferChannel in room: {}", confRoom);
                updated = true;
            }

            if (channelToRemove.equals(group.getChannelOne()) ||
                    (group.getChannelOne() != null && group.getChannelOne().contains(pbxExt))) {
                group.setChannelOne(null);
                logger.info("Removed from ChannelOne in room: {}", confRoom);
                updated = true;
            }

            if (channelToRemove.equals(group.getChannelTwo()) ||
                    (group.getChannelTwo() != null && group.getChannelTwo().contains(pbxExt))) {
                group.setChannelTwo(null);
                logger.info("Removed from ChannelTwo in room: {}", confRoom);
                updated = true;
            }

            if (channelToRemove.equals(group.getChannelThree()) ||
                    (group.getChannelThree() != null && group.getChannelThree().contains(pbxExt))) {
                group.setChannelThree(null);
                logger.info("Removed from ChannelThree in room: {}", confRoom);
                updated = true;
            }

            if (channelToRemove.equals(group.getChannelFour()) ||
                    (group.getChannelFour() != null && group.getChannelFour().contains(pbxExt))) {
                group.setChannelFour(null);
                logger.info("Removed from ChannelFour in room: {}", confRoom);
                updated = true;
            }

            if (channelToRemove.equals(group.getChannelFive()) ||
                    (group.getChannelFive() != null && group.getChannelFive().contains(pbxExt))) {
                group.setChannelFive(null);
                logger.info("Removed from ChannelFive in room: {}", confRoom);
                updated = true;
            }

            Set<String> channels = group.getChannels();
            if (channels != null && (channels.remove(channelToRemove) || (pbxExt != null && channels.remove("PJSIP/" + pbxExt)))) {
                group.setChannels(channels);
                logger.info("✅ Removed {} from channels set in room: {}", channelToRemove, confRoom);
                updated = true;
            }

            if (updated) {
                anyMatch = true;
                stringChannelGroupMap.put(confRoom, group);
                logger.debug("Updated ChannelGroup for conference room: {}", confRoom);
            }
        }
        // If no specific conference room is given, fallback to all groups
        else {
            for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
                String room = entry.getKey();
                ChannelGroup group = entry.getValue();
                boolean updated = false;

                if (group == null) continue;

                if (channelToRemove.equals(group.getCustomerChannel())) {
                    group.setCustomerChannel(null);
                    logger.info("Removed from Customer Channel in room: {}", room);
                    updated = true;
                }

                if (channelToRemove.equals(group.getAgentChannel()) ||
                        (group.getAgentChannel() != null && group.getAgentChannel().contains(pbxExt))) {
                    group.setAgentChannel(null);
                    logger.info("Removed from AgentChannel in room: {}", room);
                    updated = true;
                }

                if (channelToRemove.equals(group.getAgentTranferChannel()) ||
                        (group.getAgentTranferChannel() != null && group.getAgentTranferChannel().contains(pbxExt))) {
                    group.setAgentTranferChannel(null);
                    logger.info("Removed from AgentTransferChannel in room: {}", room);
                    updated = true;
                }

                if (channelToRemove.equals(group.getChannelOne()) ||
                        (group.getChannelOne() != null && group.getChannelOne().contains(pbxExt))) {
                    group.setChannelOne(null);
                    logger.info("Removed from ChannelOne in room: {}", room);
                    updated = true;
                }

                if (channelToRemove.equals(group.getChannelTwo()) ||
                        (group.getChannelTwo() != null && group.getChannelTwo().contains(pbxExt))) {
                    group.setChannelTwo(null);
                    logger.info("Removed from ChannelTwo in room: {}", room);
                    updated = true;
                }

                if (channelToRemove.equals(group.getChannelThree()) ||
                        (group.getChannelThree() != null && group.getChannelThree().contains(pbxExt))) {
                    group.setChannelThree(null);
                    logger.info("Removed from ChannelThree in room: {}", room);
                    updated = true;
                }

                if (channelToRemove.equals(group.getChannelFour()) ||
                        (group.getChannelFour() != null && group.getChannelFour().contains(pbxExt))) {
                    group.setChannelFour(null);
                    logger.info("Removed from ChannelFour in room: {}", room);
                    updated = true;
                }

                if (channelToRemove.equals(group.getChannelFive()) ||
                        (group.getChannelFive() != null && group.getChannelFive().contains(pbxExt))) {
                    group.setChannelFive(null);
                    logger.info("Removed from ChannelFive in room: {}", room);
                    updated = true;
                }

                Set<String> channels = group.getChannels();
                if (channels != null) {
                    List<String> removedChannels = new ArrayList<>();

                    if (channels.remove(channelToRemove)) {
                        removedChannels.add(channelToRemove);
                    }

                    if (pbxExt != null) {
                        Iterator<String> iterator = channels.iterator();
                        while (iterator.hasNext()) {
                            String ch = iterator.next();
                            if (ch != null && ch.contains(pbxExt)) {
                                removedChannels.add(ch);
                                iterator.remove();
                            }
                        }
                    }

                    if (!removedChannels.isEmpty()) {
                        group.setChannels(channels);
                        logger.info("✅ Removed channels {} from channels set in room: {}", removedChannels, room);
                        updated = true;
                    }
                }

                if (updated) {
                    anyMatch = true;
                    stringChannelGroupMap.put(room, group);
                    logger.info("Updated ChannelGroup for conference room: {}", room);
                }
            }
        }

        if (!anyMatch) {
            logger.warn("Channel {} not found in any group.", channelToRemove);
        }
    }

//    public boolean isCustomerAvailable(String conferenceId) {
//        if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(conferenceId)) {
//            ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceId);
//            return channelGroup != null && channelGroup.getCustomerChannel() != null && !channelGroup.getCustomerChannel().isEmpty();
//        }
//        return false;
//    }

    public boolean isCustomerAvailable(String conferenceId) {
        try {
            if (conferenceId == null || conferenceId.isBlank()) {
                logger.info("isCustomerAvailableonConf: conferenceId is null/blank");
                return false;
            }

            if (stringChannelGroupMap == null || stringChannelGroupMap.isEmpty()) {
                logger.info("isCustomerAvailableonConf: stringChannelGroupMap is null/empty");
                return false;
            }
            if (!stringChannelGroupMap.containsKey(conferenceId)) {
                logger.info("isCustomerAvailableonConf: no stringChannelGroupMap details for conferenceId={}", conferenceId);
                return false;
            }
            ChannelGroup group = stringChannelGroupMap.get(conferenceId);
            if (group == null) {
                logger.info("isCustomerAvailableonConf: no ChannelGroup for conferenceId={}", conferenceId);
                return false;
            }
            String customerChannel = group.getCustomerChannel();
            boolean available = customerChannel != null && !customerChannel.isBlank();
            logger.info("isCustomerAvailableonConf: confId={} customerChannel='{}' available={}",
                    conferenceId, customerChannel, available);
            return available;

        } catch (Exception ex) {
            logger.error("isCustomerAvailableonConf: error for confId={} -> {}", conferenceId, ex.toString());
            return false;
        }
    }


    public void checkTransferCalltoHangup(String channel) {
        // Iterate through all entries in the channel group map
        for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
            String confId = entry.getKey();
            ChannelGroup channelGroup = entry.getValue();

            // Check if the channel is not part of the expected group
            if (channelGroup != null && channelGroup.getAgentTranferChannel() != null && channelGroup.getAgentTranferChannel().equalsIgnoreCase(channel)) {

                asteriskService.hangup(channelGroup.getCustomerChannel());
            } else {
                logger.info("Channel " + channel + " is in the expected group: " + channelGroup.toString());
            }
        }
    }

    public void checkTransferCallToHangup(String channel) {
        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("⚠️ checkTransferCallToHangup called with null or empty channel.");
            return;
        }

        logger.info("🔍 Checking transfer logic for channel [{}]", channel);

        try {
            // Extract extension from channel like PJSIP/4030-XYZ
            String ext = extractExtension(channel);
            if (ext == null) {
                logger.warn("⚠️ Could not extract extension from channel [{}]", channel);
                return;
            }

            for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
                String confId = entry.getKey();
                ChannelGroup channelGroup = entry.getValue();

                if (channelGroup == null) {
                    logger.warn("⚠️ ChannelGroup is null for conference [{}]", confId);
                    continue;
                }

                String agentTransferChannel = channelGroup.getAgentTranferChannel();
                String customerChannel = channelGroup.getCustomerChannel();

                if (agentTransferChannel == null || agentTransferChannel.trim().isEmpty()) {
                    logger.warn("⚠️ No transfer channel set for conference [{}]. Hanging up customer [{}]", confId, customerChannel);
                    asteriskService.hangup(customerChannel);
                    continue;
                }

                String transferExt = extractExtension(agentTransferChannel);

                if (ext.equalsIgnoreCase(transferExt)) {
                    logger.info("✅ Channel [{}] matches transfer channel [{}] in conference [{}]. Hanging up customer [{}]",
                            ext, transferExt, confId, customerChannel);
                    asteriskService.hangup(customerChannel);
                } else {
                    logger.warn("❌ Channel [{}] does not match transfer channel [{}] in conference [{}]. No action taken.",
                            ext, transferExt, confId);
                }
            }
        } catch (Exception e) {
            logger.error("🔥 Exception in checkTransferCallToHangup for channel [{}]: {}", channel, e.getMessage(), e);
        }
    }


    public boolean isHangup(String destinationChannel) {
        return asteriskService.isCustomerHangup(destinationChannel);
    }

    public void removeChannelDetails(String channel, String conString, String queueName) {
        logger.info("Removing channel details for: {}", channel);
//        conferenceHangupMap.remove(channel);

        try {
            logger.info("📥 Saving customerOnQueue to Redis for queue [{}]", queueName);
            redisService.saveCustomerOnQueueToRedis(queueName, getCustomeronQueue(queueName));
            logger.info("✅ Successfully saved customerOnQueue to Redis for queue [{}]", queueName);
        } catch (Exception e) {
            logger.error("🔥 Error saving customerOnQueue to Redis for queue [{}]: {}", queueName, e.getMessage(), e);
        }


        if (!channel.contains("PJSIP")) {
            logger.info("Channel is not PJSIP. Skipping removal.");
            return;
        }
        if (channel.contains("SIP")) {
            conferenceHangupMap.remove(channel);
            logger.info("Channel details removed for: {} from conferenceHangupMap", channel);
            stringChannelGroupMap.remove(conString);
            logger.info("Channel details removed for: {} from stringChannelGroupMap", channel);
            customerDetailVarMap.remove(conString);
            logger.info("Channel details removed for: {} from customerDetailVarMap", channel);
//            customerDetailVarMap.remove(channel);
//            logger.info("Channel details removed for: {} from customerDetailVarMap", channel);
//            stringChannelGroupMap.remove(channel);
//            logger.info("Channel details removed for: {} from stringChannelGroupMap", channel);
        }

    }

    public boolean isConnectorNot(String conferenceId) {
        if (stringChannelGroupMap.containsKey(conferenceId)) {
            ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceId);
            if (channelGroup != null) {
                String agent = channelGroup.getAgentChannel();
                String customer = channelGroup.getCustomerChannel();
                logger.info("Agent {} and customer {} are connect in this conferenceId {} ", agent, customer, conferenceId);
                if (agent != null && !agent.isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    public void saveToRedis() {
        redisService.saveMap("stringChannelGroupMap", stringChannelGroupMap);
        redisService.saveMap("customerDetailVarMap", customerDetailVarMap);
        redisService.saveMap("conferenceHangupMap", conferenceHangupMap);
        logger.info("Conference Data save to Redis.");
    }


    public void loadFromRedis() {
        loadMap("conferenceHangupMap", conferenceHangupMap, new TypeReference<Map<String, String>>() {
        });
        loadMap("stringChannelGroupMap", stringChannelGroupMap, new TypeReference<Map<String, ChannelGroup>>() {
        });
        loadMap("customerDetailVarMap", customerDetailVarMap, new TypeReference<ConcurrentMap<String, Map<String, String>>>() {
        });
        logger.info("Conference Data loaded from Redis.");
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

    public String getConferenceRoom(String agentExt) {
        try {
            if (agentExt == null || agentExt.isEmpty()) {
                logger.warn("⚠️ agentExt is null or empty.");
                return null; // Or return a default value if needed
            }

            for (Map.Entry<String, ChannelGroup> entry : stringChannelGroupMap.entrySet()) {
                try {
                    ChannelGroup channelGroup = entry.getValue();

                    if (channelGroup != null) {
                        boolean isMatch = false;

                        // Check if agentExt is contained in any String field
                        if (containsSafe(channelGroup.getAgentChannel(), agentExt)
                                || containsSafe(channelGroup.getAgentTranferChannel(), agentExt)
                                || containsSafe(channelGroup.getChannelOne(), agentExt)
                                || containsSafe(channelGroup.getChannelTwo(), agentExt)
                                || containsSafe(channelGroup.getChannelThree(), agentExt)
                                || containsSafe(channelGroup.getChannelFour(), agentExt)
                                || containsSafe(channelGroup.getChannelFive(), agentExt)) {
                            isMatch = true;
                        }

                        // Check if agentExt is contained in any channel of the Set
                        if (!isMatch && channelGroup.getChannels() != null) {
                            isMatch = channelGroup.getChannels().stream()
                                    .anyMatch(ch -> containsSafe(ch, agentExt));
                        }

                        if (isMatch) {
                            logger.info("✅ Found Conference Room [{}] for Agent [{}]", entry.getKey(), agentExt);
                            return entry.getKey();
                        }
                    }
                } catch (Exception e) {
                    logger.error("🔥 Error while checking Conference Room for Agent [{}]: {}", agentExt, e.getMessage(), e);
                }
            }

            logger.warn("❌ No Conference Room found for Agent [{}]", agentExt);
            return null;


        } catch (Exception e) {
            logger.error("🔥 Error in getConferenceRoom for Agent [{}]: {}", agentExt, e.getMessage(), e);
            return null; // Fail-safe
        }
    }

    private boolean containsSafe(String field, String searchText) {
        return field != null && searchText != null && field.contains(searchText);
    }


    public ChannelGroup getChannelGroupByKey(String key) {
        try {
            if (key == null || key.isEmpty()) {
                logger.warn("⚠️ Provided key is null or empty.");
                return null;
            }

            ChannelGroup channelGroup = stringChannelGroupMap.get(key);

            if (channelGroup != null) {
                logger.info("✅ Found ChannelGroup for key [{}]: {}", key, channelGroup);
                return channelGroup;
            } else {
                logger.warn("❌ No ChannelGroup found for key [{}]", key);
                return null;
            }

        } catch (Exception e) {
            logger.error("🔥 Error retrieving ChannelGroup for key [{}]: {}", key, e.getMessage(), e);
            return null;
        }
    }

    public void updatebargainChannelId(String channel, String conferenceId) {
        if (conferenceId == null || conferenceId.trim().isEmpty()) {
            logger.warn("⚠️ ConferenceId is null or empty. Skipping update.");
            return;
        }

        if (channel == null || channel.trim().isEmpty()) {
            logger.warn("⚠️ Channel is null or empty. Skipping update for ConferenceId [{}]", conferenceId);
            return;
        }

        ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceId);

        if (channelGroup != null) {
            // Update the field
            channelGroup.setBargainChannelId(channel);
            // Put back to the map to ensure it's refreshed
            stringChannelGroupMap.put(conferenceId, channelGroup);

            logger.info("✅ Updated bargainChannelId [{}] for ConferenceId [{}]", channel, conferenceId);
        } else {
            logger.warn("❌ No ChannelGroup found for ConferenceId [{}]. Creating new entry.", conferenceId);
            // Create a new ChannelGroup if not found
            ChannelGroup newChannelGroup = new ChannelGroup();
            newChannelGroup.setBargainChannelId(channel);
            stringChannelGroupMap.put(conferenceId, newChannelGroup);

            logger.info("🆕 Created new ChannelGroup and set bargainChannelId [{}] for ConferenceId [{}]", channel, conferenceId);
        }
    }

    public boolean isBargainChannel(String channel, String key) {
        try {
            if (key == null || key.trim().isEmpty()) {
                logger.warn("⚠️ Provided key (conferenceId) is null or empty. Skipping check.");
                return false;
            }

            if (channel == null || channel.trim().isEmpty()) {
                logger.warn("⚠️ Provided channel is null or empty. Skipping check for key [{}].", key);
                return false;
            }

            ChannelGroup channelGroup = stringChannelGroupMap.get(key);

            if (channelGroup != null && channelGroup.getBargainChannelId() != null) {
                if (channelGroup.getBargainChannelId().contains(channel)) {
                    logger.info("✅ Found channel [{}] as bargainChannelId in ConferenceId [{}]", channel, key);
                    return true;
                } else {
                    logger.info("❌ Channel [{}] is NOT part of bargainChannelId for ConferenceId [{}]", channel, key);

                    // Extract extension from channel like PJSIP/8899-abc123
                    String extn = null;
                    if (channel.startsWith("PJSIP/") && channel.contains("-")) {
                        extn = channel.substring(6, channel.indexOf('-'));
                        logger.info("🔍 Extracted extension [{}] from channel [{}]", extn, channel);
                    }

                    // (Optional) Check extension in another list
                    if (extn != null && (channelGroup.getBargainChannelId().contains(extn))) {
                        logger.info("✅ Found extracted extension [{}] in SomeOtherList for ConferenceId [{}]", extn, key);
                        return true;
                    }
                }
            } else {
                logger.warn("⚠️ No ChannelGroup found for ConferenceId [{}] or bargainChannelId is null.", key);
            }

            return false;

        } catch (Exception e) {
            logger.error("🔥 Error while checking bargainChannelId for channel [{}] in ConferenceId [{}]: {}", channel, key, e.getMessage(), e);
            return false;
        }
    }


    public boolean isAgentChannel(String key) {
        try {
            ChannelGroup channelGroup = stringChannelGroupMap.get(key);

            if (channelGroup != null && channelGroup.getAgentChannel() != null) {
                if (channelGroup.getAgentChannel().contains("PJSIP")) {
                    logger.info("✅ Found channel [{}] as getAgentChannel in ConferenceId [{}]", channelGroup.getAgentChannel(), key);
                    return true;
                } else {
                    logger.warn("❌ Channel [{}] is NOT part of getAgentChannel for ConferenceId [{}]", channelGroup.getAgentChannel(), key);
                    return false;
                }

            } else {
                logger.warn("⚠️ No ChannelGroup found for ConferenceId [{}] or AgentChannel is null.", key);
            }

            return false;

        } catch (Exception e) {
            logger.error("🔥 Error while checking AgentTranferChannel for channel in ConferenceId [{}]: {}", key, e.getMessage(), e);
            return false;
        }
    }

    public boolean isTransferChannel(String channel, String key) {
        try {
            if (key == null || key.trim().isEmpty()) {
                logger.warn("⚠️ Provided key (conferenceId) is null or empty. Skipping check.");
                return false;
            }

            if (channel == null || channel.trim().isEmpty()) {
                logger.warn("⚠️ Provided channel is null or empty. Skipping check for key [{}].", key);
                return false;
            }

            ChannelGroup channelGroup = stringChannelGroupMap.get(key);

            if (channelGroup != null && channelGroup.getAgentTranferChannel() != null) {
                if (channelGroup.getAgentTranferChannel().contains(channel)) {
                    logger.info("✅ Found channel [{}] as AgentTranferChannel in ConferenceId [{}]", channel, key);
                    return true;
                } else {
                    logger.warn("❌ Channel [{}] is NOT part of AgentTranferChannel for ConferenceId [{}]", channel, key);

                    // Extract extension from channel like PJSIP/8899-abc123
                    String extn = null;
                    if (channel.startsWith("PJSIP/") && channel.contains("-")) {
                        extn = channel.substring(6, channel.indexOf('-'));
                        logger.info("🔍 Extracted extension [{}] from channel [{}]", extn, channel);
                    }

                    // (Optional) Check extension in another list
                    if (extn != null && (channelGroup.getAgentTranferChannel().contains(extn))) {
                        logger.info("✅ Found extracted extension [{}] in SomeOtherList for ConferenceId [{}]", extn, key);
                        return true;
                    }
                }

            } else {
                logger.warn("⚠️ No ChannelGroup found for ConferenceId [{}] or AgentTranferChannel is null.", key);
            }

            return false;

        } catch (Exception e) {
            logger.error("🔥 Error while checking AgentTranferChannel for channel [{}] in ConferenceId [{}]: {}", channel, key, e.getMessage(), e);
            return false;
        }
    }

    public boolean isAllAvailable(String key, String ignoreChannel) {
        try {
            ChannelGroup channelGroup = stringChannelGroupMap.get(key);

            if (channelGroup == null) {
                logger.info("✅ No ChannelGroup found for ConferenceId [{}]. All agents are considered hung up.", key);
                return true; // No group means no active agents
            }

            // Check all agent channels except the ignoreChannel
            boolean allChannelsCleared =
                    (equalsIgnoreOrNull(channelGroup.getAgentTranferChannel(), ignoreChannel)) &&
                            (equalsIgnoreOrNull(channelGroup.getChannelOne(), ignoreChannel)) &&
                            (equalsIgnoreOrNull(channelGroup.getChannelTwo(), ignoreChannel)) &&
                            (equalsIgnoreOrNull(channelGroup.getChannelThree(), ignoreChannel)) &&
                            (equalsIgnoreOrNull(channelGroup.getChannelFour(), ignoreChannel)) &&
                            (equalsIgnoreOrNull(channelGroup.getChannelFive(), ignoreChannel)) &&
                            (channelGroup.getChannels() == null ||
                                    channelGroup.getChannels().stream()
                                            .allMatch(ch -> ch.equals(ignoreChannel)));

            if (allChannelsCleared) {
                logger.info("✅ All agent channels (ignoring [{}]) are cleared in ConferenceId [{}].", ignoreChannel, key);
                return true;
            } else {
                logger.info("❌ Some agent channels are still active in ConferenceId [{}] (excluding [{}]).", key, ignoreChannel);
                return false;
            }

        } catch (Exception e) {
            logger.error("🔥 Error while checking agent hangup status in ConferenceId [{}]: {}", key, e.getMessage(), e);
            return false; // Fail-safe: treat as not hung up
        }
    }

    // Helper method
    private boolean equalsIgnoreOrNull(String channel, String ignoreChannel) {
        return (channel == null || channel.trim().isEmpty() || channel.equals(ignoreChannel));
    }


    // Helper method to check null or empty
    private boolean isNullOrEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }


    public boolean isAgentAllHangup(String channel, String key) {
        try {
            if (key == null || key.trim().isEmpty()) {
                logger.warn("⚠️ Provided key (conferenceId) is null or empty. Skipping check.");
                return false; // No key means nothing is active
            }

            if (channel == null || channel.trim().isEmpty()) {
                logger.warn("⚠️ Provided channel is null or empty. Skipping check for key [{}].", key);
                return false; // No channel means treat as hung up
            }

            ChannelGroup channelGroup = stringChannelGroupMap.get(key);

            if (channelGroup == null) {
                logger.info("✅ No ChannelGroup found for ConferenceId [{}]. Agent [{}] is considered hung up.", key, channel);
                return false;
            }

            // Check all fields
            boolean isActive = equalsSafe(channelGroup.getAgentChannel(), channel)
                    || equalsSafe(channelGroup.getAgentTranferChannel(), channel)
                    || equalsSafe(channelGroup.getChannelOne(), channel)
                    || equalsSafe(channelGroup.getChannelTwo(), channel)
                    || equalsSafe(channelGroup.getChannelThree(), channel)
                    || equalsSafe(channelGroup.getChannelFour(), channel)
                    || equalsSafe(channelGroup.getChannelFive(), channel)
                    || (channelGroup.getChannels() != null && channelGroup.getChannels().contains(channel));

            if (!isActive) {
                logger.info("✅ Agent [{}] is fully hung up in ConferenceId [{}].", channel, key);
                return true;
            } else {
                logger.info("❌ Agent [{}] is still active in ConferenceId [{}].", channel, key);
                return false;
            }

        } catch (Exception e) {
            logger.error("🔥 Error while checking agent hangup for channel [{}] in ConferenceId [{}]: {}", channel, key, e.getMessage(), e);
            return false; // Fail-safe: treat as hung up
        }
    }

    // Null-safe equals
    private boolean equalsSafe(String str1, String str2) {
        return str1 != null && str2 != null && str1.equalsIgnoreCase(str2);
    }

    public String getCallIdForConferenceIdorTransfer(String confId) {
        String callId = null;

        if (confId != null && !confId.isEmpty()) {
            if (!customerDetailVarMap.containsKey(confId)) {
                logger.warn("[⚠️] No entry found for conferenceRoom: {}", confId);
                return null;
            }

            Map<String, String> varMap = customerDetailVarMap.get(confId);
            if (varMap != null && !varMap.isEmpty()) {
                callId = varMap.get("callId");
                logger.info("[✅] Found callId: {} for conferenceRoom: {}", callId, confId);
            }
        }
        return callId; // FIXED: Return callId, not confId
    }


    public void putConferenceId(String channel, String conferenceId) {
        if (channel == null || channel.trim().isEmpty() || conferenceId == null || conferenceId.trim().isEmpty()) {
            logger.warn("[⚠️] Invalid channel or conferenceId. Skipping insert.");
            return;
        }

        ConferenceEntry entry = new ConferenceEntry();
        entry.setConferenceId(conferenceId);
        entry.setTimestamp(System.currentTimeMillis());
        entry.setChannel(channel);

        channelConferenceMap.put(channel, entry);

        logger.info("[✅] Added/Updated channel={} with conferenceId={} at time={}",
                channel, conferenceId, entry.getTimestamp());
    }

    // ✅ Get recent conferenceId for a channel containing `ext`
    // ✅ Get the most recent conferenceId for any channel containing `ext`
    public String getRecentConferenceId(String ext) {
        if (ext == null || ext.trim().isEmpty()) {
            logger.warn("[⚠️] Provided ext is null or empty.");
            return null;
        }

        logger.info("[🔍] Looking for the most recent conferenceId in channels containing ext={}", ext);

        return channelConferenceMap.entrySet().stream()
                .filter(entry -> entry.getKey() != null && entry.getKey().contains(ext))
                .max(Comparator.comparingLong(e -> e.getValue().getTimestamp())) // get most recent
                .map(entry -> {
                    String conferenceId = entry.getValue().getConferenceId();
                    logger.info("[✅] Found most recent conferenceId={} for ext={} in channel={} (time={})",
                            conferenceId, ext, entry.getKey(), entry.getValue().getTimestamp());
                    return conferenceId;
                })
                .orElseGet(() -> {
                    logger.warn("[❌] No matching channel found for ext={}", ext);
                    return null;
                });
    }


    public boolean isAlreadyConforTransfer(String conferenceId) {
        logger.info("🔍 Checking if conference [{}] is marked as ConfOrTransfer...", conferenceId);

        try {


            ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceId);


            boolean result = channelGroup.isConfOrTransfer();
            logger.info("✅ Conference [{}] ConfOrTransfer status: {}", conferenceId, result);
            return result;
        } catch (Exception e) {
            logger.error("❌ Exception while checking ConfOrTransfer for conferenceId [{}]: {}", conferenceId, e.getMessage(), e);
            return false; // fail-safe default
        }
    }


    private String extractExtension(String channel) {
        if (channel == null || !channel.contains("/")) return null;
        try {
            String[] parts = channel.split("/"); // Split "PJSIP/4030-XYZ"
            if (parts.length >= 2) {
                String extPart = parts[1];        // "4030-XYZ"
                return extPart.split("-")[0];    // Take "4030" before "-"
            }
        } catch (Exception e) {
            logger.error("🔥 Failed to extract extension from channel [{}]: {}", channel, e.getMessage());
        }
        return null;
    }


    public Map<String, Object> getQueueDetails(String queue) {
        Map<String, Object> queueDetails = new HashMap<>();
        List<Map<String, String>> customerOnQueue = new ArrayList<>();

        try {
            // Get all customers on the given queue
            customerOnQueue = totalCallHandling(queue);

            int totalCustomers = 0;

            if (queueStatsMap != null && queue != null && !queue.trim().isEmpty()) {
                Map<String, Object> stats = queueStatsMap.get(queue);

                if (stats != null) {
                    Object countObj = stats.get("count");
                    if (countObj instanceof Integer) {
                        totalCustomers = (Integer) countObj;
                    } else {
                        logger.warn(" Count for queue [{}] is missing or invalid. Defaulting to 0.", queue);
                    }
                } else {
                    logger.info(" No stats found for queue [{}]. Defaulting to 0.", queue);
                }
            } else {
                logger.warn("❌ queueStatsMap is null or queue name is invalid.");
            }


            // Count how many customers are ANSWERED
            long answeredCount = customerOnQueue.stream()
                    .filter(c -> "ANSWERED".equalsIgnoreCase(c.get("status")))
                    .count();

            // Count how many customers are ON_QUEUE
            long onQueueCount = customerOnQueue.stream()
                    .filter(c -> "ON_QUEUE".equalsIgnoreCase(c.get("status")))
                    .count();

            // Calculate abandoned: total - answered - on_queue
            long abandonedCount = totalCustomers - answeredCount - onQueueCount;

            // Fill queue details
            queueDetails.put("totalCalltoday", totalCustomers);
            queueDetails.put("onGoing", totalCustomers); // assuming ongoing is total active calls
            queueDetails.put("onQueue", onQueueCount);
            queueDetails.put("abandoned", abandonedCount);
            queueDetails.put("answered", answeredCount);
            queueDetails.put("customerOnQueue", customerOnQueue); // add full list for details

            logger.info("✅ Queue [{}] details: Total={}, Answered={}, OnQueue={}, Abandoned={}",
                    queue, totalCustomers, answeredCount, onQueueCount, abandonedCount);

        } catch (Exception e) {
            logger.error("🔥 Failed to extract queue details for [{}]: {}", queue, e.getMessage(), e);
        }

        return queueDetails;
    }


    private List<Map<String, String>> totalCallHandling(String queue) {
        List<Map<String, String>> resultList = new ArrayList<>();
        List<Map<String, String>> customeronQueue = redisService.getCustomerOnQueueFromRedis(queue);
        try {

            if (customeronQueue == null || customeronQueue.isEmpty()) {
                logger.warn("⚠️ customeronQueue is null or empty. and calling the getCustomeronQueue method to process.");
                customeronQueue = getCustomeronQueue(queue);
            }

            for (Map<String, String> customer : customeronQueue) {
                try {
                    String confId = customer.get("conferenceId");

                    if (confId != null && !confId.isEmpty()) {
                        boolean isActive = isConferenceActive(confId);

                        if (isActive) {
                            // Additional condition: check if agent has answered
                            boolean agentAnswered = isAgentAnswered(confId); // Replace with actual method

                            if (agentAnswered) {
                                customer.put("status", "ANSWERED");
                            } else {
                                customer.put("status", "ON_QUEUE");
                            }

                            resultList.add(customer); // keep in list
                        } else {
                            logger.info("🔄 Conference [{}] inactive. Removing this customer from list.", confId);
                            // skip adding to resultList
                        }
                    } else {
                        logger.warn("❌ Missing conferenceId in customer: {}", customer);
                    }

                } catch (Exception innerEx) {
                    logger.error("❌ Error processing customer entry: {}", customer, innerEx);
                }
            }

            logger.info("✅ Processed total customers: [{}]", resultList.size());

        } catch (Exception ex) {
            logger.error("❌ Error in totalCallHandling: {}", ex.getMessage(), ex);
        }

        return resultList;
    }

    public boolean isAgentAnswered(String confId) {
        logger.info("Checking on agent is answered or not {} ", confId);
        try {
            if (isConferenceActive(confId)) {
                ChannelGroup channelGroup = stringChannelGroupMap.get(confId);
                if (channelGroup.isAnsweredorNot()) {
                    return true;
                }

                if (channelGroup != null && channelGroup.getChannels() != null) {
                    for (String channel : channelGroup.getChannels()) {
                        if (channel != null && channel.startsWith("PJSIP/")) {
                            logger.info("✅ Agent answered on channel [{}] for conference [{}]", channel, confId);
                            return true;
                        }
                    }
                    logger.info("ℹ️ No PJSIP channels found in conference [{}]", confId);
                } else {
                    logger.warn("⚠️ ChannelGroup or channels list is null for conference [{}]", confId);
                    return false;
                }
            } else {
                logger.info("❌ Conference [{}] is not active", confId);
                return false;
            }
        } catch (Exception e) {
            logger.error("❌ Error while checking agent answered for conference [{}]: {}", confId, e.getMessage());
            return false;
        }
        return false;
    }


    private boolean isConferenceActive(String confId) {
        if (stringChannelGroupMap != null && stringChannelGroupMap.containsKey(confId)) {
            return stringChannelGroupMap.containsKey(confId);
        }
        return false;
    }


    private List<Map<String, String>> getCustomeronQueue(String queue) {
        logger.info("ℹ️ Fetching customers on queue [{}] from Redis", queue);
        List<Map<String, String>> customerList = new ArrayList<>();

        try {
            if (customerDetailVarMap == null || customerDetailVarMap.isEmpty()) {
                logger.warn("⚠️ customerDetailVarMap is null or empty. Cannot fetch customers for queue [{}]", queue);
                return customerList;
            }

            for (Map.Entry<String, Map<String, String>> entry : customerDetailVarMap.entrySet()) {
                Map<String, String> innerMap = entry.getValue();

                if (innerMap != null && queue.equals(innerMap.get("queueName"))) {
                    Map<String, String> customerInfo = new HashMap<>();
                    customerInfo.put("customerNo", innerMap.getOrDefault("customerNo", ""));
                    customerInfo.put("queueEnterTime", innerMap.getOrDefault("enterInSystem", ""));
                    customerInfo.put("conferenceId", innerMap.getOrDefault("conferenceId", ""));
                    customerList.add(customerInfo);
                }
            }

            logger.info("✅ Found [{}] customers for queue [{}]", customerList.size(), queue);

        } catch (Exception e) {
            logger.error("❌ Error while fetching customers for queue [{}]: {}", queue, e.getMessage(), e);
        } finally {
            if (customerList.size() > 0) {
                logger.info("✅ Saving [{}] customers for queue [{}] to Redis", customerList.size(), queue);
                redisService.saveCustomerOnQueueToRedis(queue, customerList);
            }
        }
        return customerList;
    }


    public String getQueueCount() {
        logger.info("ℹ️ Calculating total unanswered ChannelGroups with SIP in customerChannel");

        if (stringChannelGroupMap == null || stringChannelGroupMap.isEmpty()) {
            logger.warn("⚠️ stringChannelGroupMap is null or empty. Returning count as 0.");
            return "0"; // Or return "NA" if you want to indicate "not applicable"
        }

        int count = (int) stringChannelGroupMap.values().stream()
                .filter(channelGroup ->
                        channelGroup != null &&                                     // Ignore null ChannelGroups
                                channelGroup.getCustomerChannel() != null &&               // Ignore if customerChannel is null
                                !channelGroup.getCustomerChannel().trim().isEmpty() &&     // Ignore if customerChannel is empty
                                channelGroup.getCustomerChannel().contains("SIP") &&       // Include only if customerChannel contains SIP
                                !channelGroup.isAnsweredorNot()                            // Only unanswered
                )
                .count();

        logger.info("📢 Total unanswered ChannelGroups with SIP in customerChannel: {}", count);

        return String.valueOf(count);
    }


    public String getQueueCountbySkillSet(String skillset, String tenantId) {
        logger.info("ℹ️ Calculating total unanswered ChannelGroups with SIP in customerChannel for skillset: {}", skillset);

        List<String> confIds = customerDetailVarMap.entrySet().stream()
                .filter(entry -> entry.getValue() != null
                        && !entry.getValue().isEmpty()
                        && entry.getValue().get("queueName") != null
                        && entry.getValue().get("queueName").equalsIgnoreCase(skillset)
                        && entry.getValue().get("tenantId") != null
                        && entry.getValue().get("tenantId").equalsIgnoreCase(tenantId))
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        logger.info("✅ Found [{}] conferences for skillset [{}] and tenantId {} ", confIds.size(), skillset, tenantId);

        if (stringChannelGroupMap == null || stringChannelGroupMap.isEmpty()) {
            logger.warn("⚠️ stringChannelGroupMap is null or empty. Returning count as 0.");
            return "0";
        }

        int count = (int) confIds.stream()
                .map(stringChannelGroupMap::get)
                .filter(channelGroup ->
                        channelGroup != null &&
                                channelGroup.getCustomerChannel() != null &&
                                !channelGroup.getCustomerChannel().trim().isEmpty() &&
                                channelGroup.getCustomerChannel().contains("SIP") &&
                                !channelGroup.isAnsweredorNot()
                )
                .count();

        logger.info("📢 Total unanswered ChannelGroups with SIP in customerChannel for skillset [{}]: {} and tenantId {} ", skillset, count, tenantId);

        return String.valueOf(count);
    }

    public String getPbxWithCustomerbyConfId(String confId) {
        logger.info("🔍 Looking up PBX for conference ID: {}", confId);

        if (confId == null || !stringChannelGroupMap.containsKey(confId)) {
            logger.warn("❌ No entry found for conference ID: {}", confId);
            return "N/A"; // or "UNKNOWN"
        }

        ChannelGroup group = stringChannelGroupMap.get(confId);

        if (group != null) {
            String agentChannel = group.getAgentChannel();
            logger.info("🔗 Agent Channel: {}", agentChannel);

            if (agentChannel != null && agentChannel.contains("/")) {
                // Extract the extension part only
                String[] parts = agentChannel.split("[/-]");
                if (parts.length >= 2) {
                    return parts[1]; // return just the extension
                }
            }
        }

        return "N/A"; // or "UNKNOWN"
    }

    public ResponseEntity<GenericResponse> unHoldTransferorConf(ConferenceRequest request) {
        logger.info("On unHoldTransferorConf {} ", request);
        GenericResponse genericResponse = new GenericResponse();
        if (request == null || request.getConferenceRoom() == null) {
            genericResponse.setStatus(400);
            genericResponse.setMessage("unHoldTransferorConf failed: getConferenceRoom ID is missing.");
            genericResponse.setValue(request);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(genericResponse);
        }
        String success = asteriskService.playHoldOnConference(request.getConferenceRoom(), "unmute");
        genericResponse.setStatus(200);
        genericResponse.setMessage("Customer un-hold successfully from the failed conference or transfer");
        genericResponse.setValue(request);
        genericResponse.setError(success);
        return ResponseEntity.ok(genericResponse);

    }

    public void sendConferenceToSocket(String conferenceId, String tenantIdbyChannel, String channel) {
        Map<String, Map<String, String>> confDetails = new HashMap<>();
        ChannelGroup channelGroup = stringChannelGroupMap.get(conferenceId);
        Map<String, String> confDetail = new HashMap<>();
        if (channelGroup == null) {
            logger.warn("No ChannelGroup found for conferenceId: {}", conferenceId);
            return;
        }

        // List of all channels to check
        List<String> allChannels = Arrays.asList(
                channelGroup.getAgentChannel(),
                channelGroup.getAgentTranferChannel(),
                channelGroup.getChannelOne(),
                channelGroup.getChannelTwo(),
                channelGroup.getChannelThree(),
                channelGroup.getChannelFour(),
                channelGroup.getChannelFive(),
                channelGroup.getBargainChannelId()
        );

        String customerChannel = channelGroup.getCustomerChannel();

        // Handle individual channels (agent, bargain, etc.)
        for (String ch : allChannels) {
            if (ch != null && !ch.trim().isEmpty()) {
                String ext = extractExtension(ch);
                if (channel.contains(ext)) {
                    confDetail.put(ext, "disconnected");
                } else {
                    confDetail.put(ext, "connected");
                }
            }
        }

        // Handle Set<String> group channels
        Set<String> groupChannels = channelGroup.getChannels();
        if (groupChannels != null) {
            for (String ch : groupChannels) {
                if (ch != null && !ch.trim().isEmpty()) {
                    String ext = extractExtension(ch);
                    if (!confDetail.containsKey(ext)) {
                        if (channel.contains(ext)) {
                            confDetail.put(ext, "disconnected");
                        } else {
                            confDetail.put(ext, "connected");
                        }
                    }
                }
            }
        }

        // Handle customerChannel specifically
        if (customerChannel != null && !customerChannel.trim().isEmpty()) {
            if (customerChannel.equalsIgnoreCase(channel)) {
                confDetail.put("Customer", "disconnected");
            }
            logger.info("🔗 Customer Channel: {}", customerChannel);
        } else {
            logger.info("🔗 Customer Channel is null or empty");
            confDetail.put("Customer", "disconnected");
        }
        confDetail.put("TenantId", tenantIdbyChannel);
        confDetails.put(conferenceId, confDetail);
        logger.info("Conference socket update for tenant [{}]: {}", tenantIdbyChannel, confDetail);

        myEventListener.sendConfRoomDetails(tenantIdbyChannel, confDetails);
    }

    public Map<String, Object> getConferenceGroup(String conferenceRoom) {
        try {
            logger.info("Fetching conference group for room: {}", conferenceRoom);

            if (!conferenceRoomMap.containsKey(conferenceRoom)) {
                logger.warn("No conference group found for room '{}'", conferenceRoom);
                return null;
            }

            Map<String, Object> confDetail = conferenceRoomMap.get(conferenceRoom);

            if (confDetail == null || confDetail.isEmpty()) {
                logger.warn("Conference group entry for room '{}' is empty", conferenceRoom);
                return null;
            }

            logger.info("Found conference group for room '{}': {}", conferenceRoom, confDetail);
            return confDetail;

        } catch (Exception e) {
            logger.error("Error retrieving conference group for room '{}': {}", conferenceRoom, e.getMessage(), e);
            return null;
        }
    }

    public void removeFromstoreConferenceGroup(String conferenceId) {
        Map<String, Object> confDetail = conferenceRoomMap.getOrDefault(conferenceId, new HashMap<>());
        logger.info("Conference Group remove for conferenceId [{}]: {}", conferenceId, confDetail);
        conferenceRoomMap.remove(conferenceId);
    }

    public void storeConferenceGroup(String conferenceId, String channel, String status) {
        try {

            logger.info("storeConferenceGroup called with conferenceId='{}', channel='{}', status='{}'",
                    conferenceId, channel, status);

            // Validate inputs
            if (conferenceId == null || conferenceId.isBlank()) {
                logger.warn("ConferenceId is null or empty, skipping store operation");
                return;
            }
            if (channel == null || channel.isBlank()) {
                logger.warn("Channel is null or empty for conferenceId '{}', skipping store operation", conferenceId);
                return;
            }
            if (status == null || status.isBlank()) {
                logger.warn("Status is null or empty for conferenceId '{}', skipping store operation", conferenceId);
                return;
            }
            if (!(channel.contains("SIP") || channel.contains("PJSIP"))) {
                logger.warn("Channel '{}' for conferenceId '{}' is not SIP/PJSIP, skipping store operation",
                        channel, conferenceId);
                return;
            }

            // Normalize status
            String normalizedStatus;
            switch (status.trim().toUpperCase()) {
                case "ANSWER":
                case "UP":
                case "ANSWERED":
                    normalizedStatus = "Connected";
                    break;

                case "NO ANSWER":
                case "NOANSWER":
                case "BUSY":
                    normalizedStatus = "Disconnected";
                    break;

                case "DISCONNECTED":
                    normalizedStatus = "Disconnected";
                    break;

                case "RING":
                case "RINGING":
                    normalizedStatus = "RINGING";
                    break;

                default:
                    normalizedStatus = "Disconnected";
                    logger.warn("Unknown status '{}' for conferenceId '{}', defaulting to Disconnected and channel {} ", status, conferenceId, channel);
            }

            // Decide the key
            String key;
            if (channel.contains("SIP") && !channel.contains("PJSIP")) {
                key = "Customer";
            } else {
                key = extractExtension(channel);
            }

            // Get existing map or create new
            Map<String, Object> confDetail = conferenceRoomMap.getOrDefault(conferenceId, new HashMap<>());
            @SuppressWarnings("unchecked")
            Set<String> channels = (Set<String>) confDetail.getOrDefault("channels", new HashSet<>());
            channels.add(channel);
            confDetail.put("channels", channels);
            confDetail.put(key, normalizedStatus);

            // Save back to main map
            conferenceRoomMap.put(conferenceId, confDetail);

            logger.info("Conference Group updated for conferenceId [{}]: {}", conferenceId, confDetail);

        } catch (Exception e) {
            logger.error("Error storing conference group for conferenceId '{}', channel '{}', status '{}': {}",
                    conferenceId, channel, status, e.getMessage(), e);
        }
    }

    public Set<String> getChannelsonConfId(String confId) {

        try {
            logger.info(" Fetching channels for confId={}", confId);

            if (confId == null || confId.trim().isEmpty()) {
                logger.warn(" Provided confId is null or empty.");
                return Collections.emptySet();
            }

            ChannelGroup channelGroup = stringChannelGroupMap.get(confId);
            if (channelGroup == null) {
                logger.warn(" No ChannelGroup found for confId={}", confId);
                return Collections.emptySet();
            }

            Set<String> channels = channelGroup.getChannels();
            if (channels == null || channels.isEmpty()) {
                logger.warn(" No channels found in ChannelGroup for confId={}", confId);
                return Collections.emptySet();
            }
            Set<String> pjsipChannels = channels.stream()
                    .filter(ch -> ch != null && ch.toUpperCase().startsWith("PJSIP/"))
                    .collect(Collectors.toSet());

            logger.info(" Found {} channel(s) for confId={}", channels.size(), confId);
            return pjsipChannels;

        } catch (Exception e) {
            logger.error(" Error while fetching channels for confId={}: {}", confId, e.getMessage());
            return Collections.emptySet();
        }
    }

    public boolean isSurveyCustomerOrNot(String channel) {
        try {
            String confId = getConferenceIdbyCustomerChannel(channel);
            if (confId == null) {
                logger.warn("❌ No Conference ID found for channel: {}", channel);
                return false;
            }

            ChannelGroup channelGroup = stringChannelGroupMap.get(confId);
            if (channelGroup == null) {
                logger.warn("❌ No ChannelGroup found for confId: {}", confId);
                return false;
            }

            boolean survey = channelGroup.isSurvey();
            logger.info("✅ Survey check for confId {}: {}", confId, survey);
            return survey;

        } catch (Exception e) {
            logger.error("⚠️ Error checking if survey customer for channel {}: {}", channel, e.getMessage(), e);
            return false;
        }
    }

    public void updateCustomerasSurvey(String confId) {
        try {
            if (confId == null || confId.trim().isEmpty()) {
                logger.warn("❌ updateCustomerasSurvey called with null/empty confId");
                return;
            }

            ChannelGroup channelGroup = stringChannelGroupMap.get(confId);
            if (channelGroup == null) {
                logger.warn("❌ No ChannelGroup found for confId: {}", confId);
                return;
            }

            channelGroup.setSurvey(true);
            stringChannelGroupMap.put(confId, channelGroup); // update map if needed

            logger.info("✅ Updated confId {} as survey customer", confId);
        } catch (Exception e) {
            logger.error("⚠️ Error updating confId {} as survey: {}", confId, e.getMessage(), e);
        }
    }

    public void hangupAiAgent(String channel) {
        AgentHangUpReq agentHangUpReq = new AgentHangUpReq();
        agentHangUpReq.setChannelId(channel);
        agentHangUpReq.setActionId(UUID.randomUUID().toString());
        agentHangUpReq.setPbxExt("talkai");
        agentService.agentMobileUserHangUp(agentHangUpReq);
    }
}

//    public void hangupbothCustomerandAgentForProgressive(){
//        String agent = conferenceHangupMap all channel,
//
//
//    }


//    public boolean removeCustomerDetails(){
//        customerDetailVarMap.remove("");
//    }
//}
