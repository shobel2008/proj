package com.cognicx.ivx.queue.impl;

import com.cognicx.ivx.Dto.CallQueue;
import com.cognicx.ivx.Dto.QueueConfig;
import com.cognicx.ivx.Request.MessageAgent;
import com.cognicx.ivx.dao.CampaignDao;
import com.cognicx.ivx.queue.QueueService;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.util.HashMap;
import java.util.Map;

@Service
public class QueueServiceImpl implements QueueService {
    private static final Logger logger = LogManager.getLogger(QueueServiceImpl.class);

    private static final ObjectMapper objectMapper = new ObjectMapper();

    private final CloseableHttpClient httpClient;

    @Value("${queue.push.message.api}")
    private String queuePushMessage;
    @Value("${queue.check.channelId.api}")
    private String checkChannelId;

    @Value("${queue.remove.channelId.api}")
    private String removeChannelId;

    @Autowired
    @Lazy
    CampaignDao campaignDao;

    public QueueServiceImpl(CloseableHttpClient httpClient) {
        this.httpClient = httpClient;
    }

    @Override
    public String pushToQueue(CallQueue callQueue)  {

        String campaignId = callQueue.getCampaignId();
        String queueName;
        if (campaignId == null || campaignId.isEmpty() || campaignId.equalsIgnoreCase("null")) {
            queueName = getQueueName("Voice", callQueue.getType(), callQueue.getQueueName(), callQueue.getTenantId());
        } else {
            queueName = getQueueName("Voice_" + campaignId, callQueue.getType(), callQueue.getQueueName(), callQueue.getTenantId());
        }

        logger.info("Pushing to Queue : " + callQueue.getCallId() + ", into the queue " + queueName);
        String jsonRequest;
        MessageAgent messageAgent = new MessageAgent();
//        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {

            // Build request payload
            try {
                Map<String, Object> messageBody = new HashMap<>();
                messageBody.put("callId", callQueue.getCallId());
                messageBody.put("queueName", callQueue.getQueueName());
                messageBody.put("aniNo", callQueue.getAniNo());
                messageBody.put("dnisNo", callQueue.getDnisNo());
                messageBody.put("type", callQueue.getType());
                messageBody.put("tenantId", callQueue.getTenantId());
                messageBody.put("campaignId", callQueue.getCampaignId());
                messageBody.put("actionId", callQueue.getActionId());
                messageBody.put("enterIntoSystem", callQueue.getEnterIntoSystem());
                messageBody.put("strategy", callQueue.getStrategy());
                messageBody.put("conferenceId", callQueue.getConferenceId());
                messageBody.put("callUniqueId", callQueue.getCallUniqueId());
                messageBody.put("tenantId", callQueue.getTenantId());

                String messageJson = objectMapper.writeValueAsString(messageBody);

                if (callQueue.getType().equalsIgnoreCase("OUTBOUND")) {
                    messageAgent.setCampaignId(callQueue.getCampaignId());
                    messageAgent.setSkillset(callQueue.getQueueName());
                    messageAgent.setType(callQueue.getType());
                    messageAgent.setTenantId(callQueue.getTenantId());
                    messageAgent.setStrategy(callQueue.getStrategy());

                } else {
                    messageAgent.setCampaignId(null);
                    messageAgent.setSkillset(callQueue.getQueueName());
                    messageAgent.setType("InBound");
                    messageAgent.setTenantId(callQueue.getTenantId());
                    messageAgent.setStrategy(callQueue.getStrategy());
                }

                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("queueName", queueName);
                requestBody.put("routingKey", queueName);
                requestBody.put("message", messageJson);
                requestBody.put("priority", 10);

                jsonRequest = objectMapper.writeValueAsString(requestBody);
                logger.info("Request Payload: {}", jsonRequest);

            } catch (Exception e) {
                logger.error("Error building JSON request", e);
                return "Error building request: " + e.getMessage();
            }
        try {
            HttpPost httpPost = new HttpPost(queuePushMessage);
            httpPost.setHeader("Content-Type", "application/json");
            httpPost.setHeader("Tenantid", callQueue.getTenantId());
            httpPost.setEntity(new StringEntity(jsonRequest));

            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                String responseBody = (responseEntity != null) ? EntityUtils.toString(responseEntity) : "";

                logger.info("Response from Queue Push API: {}", responseBody);

                if (response.getStatusLine().getStatusCode() == 200) {
                    try {
                      String responseAgent =  pushToQueueAgent(messageAgent);
                      logger.info("Push Message to agent listener {} and response {} ", messageAgent.toString(),responseAgent);
                    } catch (Exception e) {
                        logger.error("Error pushing message to agent queue", e);
                    }
                    return "Success";
                } else {
                    return "Failed: " + responseBody;
                }

            } catch (Exception e) {
                logger.error("Exception occurred during HTTP client setup", e.getMessage());
                return "Error: " + e.getMessage();
            }

        } catch (Exception e) {
            logger.error("Exception occurred during HTTP client setup", e);
            return "Error: " + e.getMessage();
        }
    }


    public String  pushToQueueAgent(MessageAgent message)  {
        logger.info("Pushing to Queue for agent on: {}", message);

        String jsonRequest;

//        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {

            // Step 1: Prepare message payload
            try {
                Map<String, Object> messageBody = new HashMap<>();
                messageBody.put("skillset", message.getSkillset());
                messageBody.put("campaignId", message.getCampaignId());
                messageBody.put("type", message.getType());
                messageBody.put("tenantId", message.getTenantId());
                messageBody.put("strategy", message.getStrategy());

                String jsonMessage = objectMapper.writeValueAsString(messageBody);
                logger.info("Message Payload: {}", jsonMessage);

                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("queueName", "CBM_Call_AgentActivity");
                requestBody.put("routingKey", "CBM_Call_AgentActivity");
                requestBody.put("message", jsonMessage);
                requestBody.put("priority", 5);

                jsonRequest = objectMapper.writeValueAsString(requestBody);
                logger.info("Final JSON Request: {}", jsonRequest);

            } catch (Exception e) {
                logger.error("❌ Error building JSON message", e);
                return "Error: " + e.getMessage();
            }
        try {
            // Step 2: Prepare HTTP POST
            HttpPost httpPost = new HttpPost(queuePushMessage);
            httpPost.setHeader("Content-Type", "application/json");
            httpPost.setHeader("Tenantid", message.getTenantId());
            httpPost.setEntity(new StringEntity(jsonRequest));

            // Step 3: Send and handle response
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                String responseBody = (responseEntity != null) ? EntityUtils.toString(responseEntity) : "";

                logger.info("Agent Queue Push Response: {}", responseBody);

                if (response.getStatusLine().getStatusCode() == 200) {
                    return "Success";
                } else {
                    return "Failed: " + responseBody;
                }

            } catch (Exception e) {
                logger.error("❌ Error pushing agent message to queue", e);
                return "Error: " + e.getMessage();
            }
    } catch (Exception e) {
        logger.error("❌ Error building HttpPost message", e);
        return "Error: " + e.getMessage();
    }

    }

    public String checkCallInQueueorToAgent(CallQueue queue) {
        logger.info("Check Call In Queue or ToAgent : {}", queue);
        String campaignId = queue.getCampaignId();
        String queueName;
        if (campaignId == null || campaignId.isEmpty() || campaignId.equalsIgnoreCase("null")) {
            queueName = getQueueName("Voice", queue.getType(), queue.getQueueName(), queue.getTenantId());
        } else {
            queueName = getQueueName("Voice_" + campaignId, queue.getType(), queue.getQueueName(), queue.getTenantId());
        }
        if (queueName == null || queueName.isEmpty()) {
            return "Failed: Queue Name is empty";
        }
        String jsonMessage;

//        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {

            // Step 1: Prepare message payload
            try {
                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("channelId", queue.getCallId());
                requestBody.put("QueueName", queueName);

                jsonMessage = objectMapper.writeValueAsString(requestBody);
//                    logger.info("Message Payload: {}", jsonMessage);
//                    jsonMessage = objectMapper.writeValueAsString(jsonMessage);
                logger.info("Final JSON Request for Check Call In Queue or ToAgent : {}", jsonMessage);

            } catch (Exception e) {
                logger.error("❌ Error building JSON message", e);
                return "Error: " + e.getMessage();
            }
        try {
            // Step 2: Prepare HTTP POST
            HttpPost httpPost = new HttpPost(checkChannelId);
            httpPost.setHeader("Content-Type", "application/json");
            httpPost.setHeader("Tenantid",  queue.getTenantId());
            httpPost.setEntity(new StringEntity(jsonMessage));

            // Step 3: Send and handle response
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                String responseBody = (responseEntity != null) ? EntityUtils.toString(responseEntity) : "";

                logger.info("Channel Id is Present or not Response: {}", responseBody);

                if (response.getStatusLine().getStatusCode() == 200) {
                    if ("Successfully".equalsIgnoreCase(responseBody)) {
                        return "true";
                    }
                } else {
                    return "Failed: " + responseBody;
                }

            } catch (Exception e) {
                logger.error("❌ Error  Check Call In Queue or ToAgent ", e);
                return "Error: " + e.getMessage();
            }

        } catch (Exception e) {
            logger.error("❌ Exception in HTTP client setup for agent queue", e);
            return "Error: " + e.getMessage();
        }

        return "Failed: ";
    }

    public String removeChannelId(String channel, String queuename,String tenantId)  {

        logger.info(" Remove Channel Id : {} and queue {} ", channel, queuename);

        String jsonMessage;

//        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {

            // Step 1: Prepare message payload
            try {
                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("channelId", channel);
                requestBody.put("QueueName", queuename);
                requestBody.put("skillSet",queuename);
                requestBody.put("tenantId",tenantId);

                jsonMessage = objectMapper.writeValueAsString(requestBody);
//                    logger.info("Message Payload: {}", jsonMessage);
//                    jsonMessage = objectMapper.writeValueAsString(jsonMessage);
                logger.info("Final JSON Request for removing the channel id : {}", jsonMessage);

            } catch (Exception e) {
                logger.error("❌ Error building JSON message on removeChannelId ", e);
                return "Error: " + e.getMessage();
            }
        try {
            // Step 2: Prepare HTTP POST
            HttpPost httpPost = new HttpPost(removeChannelId);
            httpPost.setHeader("Content-Type", "application/json");
            httpPost.setHeader("Tenantid", tenantId);
            httpPost.setEntity(new StringEntity(jsonMessage));

            // Step 3: Send and handle response
            try (CloseableHttpResponse response = httpClient.execute(httpPost)) {
                HttpEntity responseEntity = response.getEntity();
                String responseBody = (responseEntity != null) ? EntityUtils.toString(responseEntity) : "";
                logger.info("Remove channel from queue Response: {}", responseBody.toString());
                logger.info("Remove channel from queue Response: {}", responseBody);

                if (response.getStatusLine().getStatusCode() == 200) {
                    if ("Successfully".equalsIgnoreCase(responseBody)) {
                        return "true";
                    }
                } else {
                    return "Failed: " + responseBody;
                }

            } catch (Exception e) {
                logger.error("❌ Error removing message from queue", e);
                return "Error: " + e.getMessage();
            }
        } catch (Exception e) {
            logger.error("❌ Error building HttpPost on removeChannelId ", e);
            return "Error: " + e.getMessage();
        }

        return "Failed: ";
    }


//    public String pushToQueueAgent(MessageAgent message) {
//        logger.info("Pushing to Queue for agent on : " + message.toString());
//        try {
//
//            Map<String, Object> messageBody = new HashMap<>();
//            messageBody.put("skillset", message.getSkillset());
//            messageBody.put("campaignId", message.getCampaignId());
//            messageBody.put("type", message.getType());
//            messageBody.put("tenantId", message.getTenantId());
//            String jsonMessage = objectMapper.writeValueAsString(messageBody);
//
//            logger.info("Api Request {} for Agent Queue Push message value ", jsonMessage);
//
//            Map<String, Object> requestBody = new HashMap<>();
//            requestBody.put("queueName", "CBM_Call_AgentActivity");
//            requestBody.put("routingKey", "CBM_Call_AgentActivity");
//            requestBody.put("message", jsonMessage); // Ensure message is a String
//            requestBody.put("priority", 5);
//            String jsonRequest = objectMapper.writeValueAsString(requestBody);
//            logger.info("Api Request {} for Agent Queue Push ", jsonRequest);
//            HttpResponse<String> response = Unirest.post(queuePushMessage).header("Content-Type", "application/json").header("TENANTID", "997bcb75-50f0-476e-be86-f834da6ec33e").body(jsonRequest).asString();
//
//            if (response.getStatus() == 200) {
//                return "Success";
//            } else {
//                return "Failed: " + response.getBody();
//            }
//
//        } catch (Exception e) {
//            return "Error: " + e.getMessage();
//        }
//    }

    public String getQueueName(String channel, String routingType, String queueSubName, String tenantId) {
//        return "TenantId_" + tenantId + "_Test_" + channel + "_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
//        return "TenantId_" + tenantId + "_CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";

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

    public QueueConfig getQueueConfig(String queueName) {
        return campaignDao.getQueueConfig(queueName);
    }
}
