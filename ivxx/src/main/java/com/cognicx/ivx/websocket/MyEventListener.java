package com.cognicx.ivx.websocket;

import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.ami.QueueReportDetails;
import com.cognicx.ivx.dao.CampaignDao;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
public class MyEventListener {

    @Autowired
    SimpMessagingTemplate messagingTemplate;

    @Autowired
    CampaignDao campaignDao;

    private static final Logger logger = LogManager.getLogger(MyEventListener.class);

    public void sendMessageToClient(String topic, EventNotifier notifier) {
        String tenantId = notifier.getTenantId(); // ✅ Always get current tenant
        logger.info("In Send Message to Client {} ",notifier.toString());

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            messagingTemplate.convertAndSend("/topic/"  + topic, notifier);
            return;
        }
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, notifier);
    }

    public void sendMessageToClient(String topic, EventNotifier notifier, String tenantId) {

        logger.info("In Send Message to Client for tenantId {} ", tenantId);

        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, notifier);

    }

    public void sendTokenExpiryMessage(String Message, String sessionId) {
        logger.info("In Expiry message node");
        logger.info("In sendTokenExpiryMessage Session Id : " + sessionId);
        EventNotifier notify = new EventNotifier();
        notify.setMessage("Token Expired");
        notify.setCode("000");
        sendMessageToClient("event-updates/" + sessionId, notify);
    }


    public void sendTokenExpiryMessage(String Message, String sessionId, String tenantId) {
        logger.info("In Expiry message node");
        logger.info("In sendTokenExpiryMessage Session Id : " + sessionId + " and TenantId : " + tenantId);
        EventNotifier notify = new EventNotifier();
        notify.setMessage("Token Expired");
        notify.setCode("000");
        notify.setTenantId(tenantId);
//        sendMessageToClient("/topic/" + tenantId + "/event-updates/" + sessionId, notify);
        sendMessageToClient("event-updates/" + sessionId, notify);
    }

    public void send(String Message) {
        logger.info("In Expiry message node");
        EventNotifier notify = new EventNotifier();
        notify.setMessage("Token Expired");
        notify.setCode("000");
        sendMessageToClient("event-updates/", notify);
    }

    public void sendReportMessageToClient(String topic, QueueReportDetails queueDetails) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client");
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, queueDetails);
    }

    public void sendQueuAbandonedCallDetails(String topic, Map mapQueueCallAbandon) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client -sendQueuAbandonedCallDetails {} ", mapQueueCallAbandon);
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, mapQueueCallAbandon);
    }

    public void sendQueueAnsweredDetails(String topic, Map mapQueueAnsCall) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client - sendQueueAnsweredDetails {} ", mapQueueAnsCall);
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, mapQueueAnsCall);
    }


    public void sendQueueWaitCallDetails(String topic, Map mapQueueCallwait) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client- sendQueueWaitCallDetails {} ", mapQueueCallwait);
//        messagingTemplate.convertAndSend("/topic/" + topic, changeQueueNametoSkillName(mapQueueCallwait));

        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, mapQueueCallwait);
    }

    public void sendAgentStaffedCount(String topic, Map mapAgentStaffCount) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client - mapAgentStaffCount {} ", mapAgentStaffCount);
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, mapAgentStaffCount);
    }

    public void sendqueueMaxWaittime(String topic, Map mapQueuewaitTime) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client - mapQueueWaitTime {} ", mapQueuewaitTime);
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/queuemaxwaittime/" + topic, mapQueuewaitTime);
    }

    public void sendAgentNotReadyCount(String topic, Map mapAgentNotReady) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client - mapAgentNotReady {} ", mapAgentNotReady);
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, mapAgentNotReady);
    }


    public void sendToTenantTopic(String tenantId, String topic, Map<String, Integer> data) {
        logger.info("In Send Message to Client - sendToTenantTopic {} and topic  {} ", data, topic);
        if (tenantId != null && data != null && !data.isEmpty()) {
            messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, data);
        }
    }


    public void sendAgentStatus(String id, UserEventNotifier userEventNotifier) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant
        logger.info("Agent sendAgentStatus : " + userEventNotifier.toString());
        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot  sendAgentStatus update.");
            return;
        }
        logger.info("In sendAgentStatus the Agent Status");

        messagingTemplate.convertAndSend("/topic/" + tenantId + "/agent/" + id, userEventNotifier);
    }

    public void sendAgentStatusOnly(String id, AgentSocketRequest agentSocketRequest) {
        logger.info("sendAgentStatusOnly : " + agentSocketRequest.toString());
        String tenantId = agentSocketRequest.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot sendAgentStatusOnly update.");
            return;
        }
        logger.info("In sendAgentStatusOnly the Agent Status");

        messagingTemplate.convertAndSend("/topic/" + tenantId + "/agentStatus/" + id, agentSocketRequest);
    }

    public void sendSupervisor(String id, AgentStateRequest agentStateRequests) {
        String tenantId = agentStateRequests.getTenantId(); // ✅ Always get current tenant
        logger.info("Supervisor's Agent's Status : " + agentStateRequests.toString());
        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send agentStateRequests.");
            return;
        }
        logger.info("In Send the Supervisor Status");

        messagingTemplate.convertAndSend("/topic/" + tenantId + "/supervisor/" + id, agentStateRequests);
    }

    public void sendConfRoomDetails(String tenantId, Map<String,Map<String, String>> sendConfRoomDetails) {
        logger.info("Supervisor's Agent's Status : " + sendConfRoomDetails);

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send sendConfRoomDetails.");
            return;
        }
        logger.info("In Send the sendConfRoomDetails Status");

        messagingTemplate.convertAndSend("/topic/" + tenantId + "/conferenceRoom", sendConfRoomDetails);
    }

    public void sendNotificationListener(String loginID, NotificationEvent notificationEvent) {
        String tenantId = notificationEvent.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot sendNotificationListener.");
            return;
        }
        logger.info("send Notification Listener  : " + notificationEvent.toString());
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/notification/" + loginID, notificationEvent);
    }

    public void sendMissedCallEvent(String loginID, MissedCallEvent missedCallEvent) {
        String tenantId = missedCallEvent.getTenantId(); // ✅ Always get current tenant
        logger.info("send missed Call Event Listener  : " + missedCallEvent.toString());
        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot sendMissedCallEvent.");
            return;
        }

        messagingTemplate.convertAndSend("/topic/" + tenantId + "/missed/" + loginID, missedCallEvent);
    }

    //    public void sendRealTimeDashoard(List<CampaignRealTimeDashboard> campaignRTList) {
//    	String tenantId = TenantContext.getTenantId(); // ✅ Get from ThreadLocal
//
//        if (tenantId == null) {
//            logger.warn("Tenant ID is missing. Cannot send dashboard update.");
//            return;
//        }
//        logger.info("Sending Campaign Real Time Dashboard for Tenant :"+tenantId+ "and it's Size :" + campaignRTList.size());
//        messagingTemplate.convertAndSend("/topic/"+ tenantId +"/realtimedashboard", campaignRTList);
//    }
    public void sendRealTimeDashoard(List<CampaignRealTimeDashboard> campaignRTList) {
        if (campaignRTList == null || campaignRTList.isEmpty()) {
            logger.warn("Campaign list is empty. No dashboard updates to send.");
            return;
        }

        // Group campaigns by tenantId
        Map<String, List<CampaignRealTimeDashboard>> groupedByTenant = campaignRTList.stream()
                .filter(c -> c.getTenantId() != null && !c.getTenantId().trim().isEmpty())
                .collect(Collectors.groupingBy(c -> c.getTenantId().trim()));

        for (Map.Entry<String, List<CampaignRealTimeDashboard>> entry : groupedByTenant.entrySet()) {
            String tenantId = entry.getKey();
            List<CampaignRealTimeDashboard> dashboards = entry.getValue();

            logger.info("Sending Campaign Real Time Dashboard for Tenant: {} with {} entries", tenantId, dashboards.size());
            messagingTemplate.convertAndSend("/topic/" + tenantId + "/realtimedashboard", dashboards);
        }
    }


    public void sendRTDashonUserGroup(String userGroupName, List<CampaignRealTimeDashboard> campaignRTList) {
        try {
            if (campaignRTList == null || campaignRTList.isEmpty()) {
                logger.warn("Campaign real-time dashboard list is null or empty. Skipping update for user group '{}'.", userGroupName);
                return;
            }

            // Group dashboards by tenantId
            Map<String, List<CampaignRealTimeDashboard>> tenantWiseMap = campaignRTList.stream()
                    .filter(d -> d.getTenantId() != null && !d.getTenantId().trim().isEmpty())
                    .collect(Collectors.groupingBy(CampaignRealTimeDashboard::getTenantId));

            tenantWiseMap.forEach((tenantId, dashboards) -> {
                try {
                    logger.info("📊 Sending Campaign Real-Time Dashboard for User Group: '{}', Tenant: '{}', Entry Count: {}", userGroupName, tenantId, dashboards.size());
                    messagingTemplate.convertAndSend("/topic/" + tenantId + "/realtimedashboard/" + userGroupName, dashboards);
                } catch (Exception ex) {
                    logger.error("❌ Error sending dashboard for Tenant '{}', User Group '{}': {}", tenantId, userGroupName, ex.getMessage());
                }
            });

        } catch (Exception e) {
            logger.error("❌ General error while broadcasting dashboards for user group '{}': {}", userGroupName, e.getMessage(), e);
        }
    }


    public void sendCallsOfferedcallDetails(String topic, Map mapQueueCallOffered) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client : sendCallsOfferedcallDetails {} ", mapQueueCallOffered);

        messagingTemplate.convertAndSend("/topic/" + tenantId + "/" + topic, mapQueueCallOffered);
    }

    public void sendCampaignLiveStatus(CampaignLiveStatus campaignLiveStatus) {
        String tenantId = TenantContext.getTenantId(); // ✅ Always get current tenant

        if (tenantId == null) {
            logger.warn("Tenant ID is missing. Cannot send user group dashboard update.");
            return;
        }
        logger.info("In Send Message to Client : sendCampaignLiveStatus");
        messagingTemplate.convertAndSend("/topic/" + tenantId + "/campaignLivestatus", campaignLiveStatus);
    }

//    public void sendCampaignFrontStatus(CampaignStatus status) {
//        logger.info("In Send Message to Client : sendCampaignLiveStatus");
//        messagingTemplate.convertAndSend("/topic/campaignFrontstatus",status);
//    }

    public void sendRunningcampaignList(List<CampaignLiveStatus> statusList) {
        try {
            if (statusList == null || statusList.isEmpty()) {
                logger.warn("Campaign live status list is null or empty. Skipping sending to clients.");
                return;
            }

            // Group status entries by tenantId
            Map<String, List<CampaignLiveStatus>> tenantStatusMap = statusList.stream()
                    .filter(s -> s.getTenantId() != null && !s.getTenantId().trim().isEmpty())
                    .collect(Collectors.groupingBy(CampaignLiveStatus::getTenantId));

            tenantStatusMap.forEach((tenantId, tenantStatusList) -> {
                try {
                    logger.info("📢 Sending running campaign list for Tenant '{}', Count: {}", tenantId, tenantStatusList.size());
                    messagingTemplate.convertAndSend("/topic/" + tenantId + "/campaignFrontstatus", tenantStatusList);
                } catch (Exception e) {
                    logger.error("❌ Error sending campaign status to tenant '{}': {}", tenantId, e.getMessage(), e);
                }
            });

        } catch (Exception e) {
            logger.error("❌ General error while sending running campaign list: {}", e.getMessage(), e);
        }
    }


    private static final Map<String, String> skillNameandQueue = new ConcurrentHashMap<>();

    public Map<String, Integer> changeQueueNametoSkillName(Map<String, Integer> val) {
        Map<String, Integer> newVal = new ConcurrentHashMap<>();
        for (Map.Entry<String, Integer> entry : val.entrySet()) {
            String key = entry.getKey();
            Integer value = entry.getValue();

            try {
                if (skillNameandQueue.containsKey(key)) {
                    newVal.put(skillNameandQueue.get(key), value);
                    logger.info("Key  : " + key + " Value " + value);
                } else {
                    String skillset = campaignDao.getSkillSetbyID(key);
                    if (skillset != null) {
                        skillNameandQueue.put(key, skillset);
                        newVal.put(skillset, value);
                    } else {
                        logger.info("Skillset for key " + key + " is null. Skipping.");
                    }
                }
            } catch (Exception e) {
                logger.error("Error processing key " + key + ": " + e.getMessage());
                newVal = null;
                e.printStackTrace();
            }
        }
        return newVal;
    }

    public void sendTotalQueueMetrics(String topic, Map<String, Object> totalMetrics) {
        String tenantId = TenantContext.getTenantId();
        messagingTemplate.convertAndSend("/topic/" + TenantContext.getTenantId() + "/" + topic, totalMetrics);
    }


    public void sendSupervisorQueueMetrics(String topicName, Map<String, Object> data) {
        try {
            String supervisorId = (String) data.get("supervisorId");
            String tenantId = (String) data.get("tenantId");


            if (supervisorId == null || supervisorId.trim().isEmpty()) {
                logger.warn("❌ supervisorId missing in data. Cannot send to WebSocket.");
                return;
            }

            String destination = "/topic/" + tenantId + "/supervisor/" + supervisorId + "/" + topicName;

            messagingTemplate.convertAndSend(destination, data);

            logger.info("📡 Pushed supervisor metrics to [{}]: {}", destination, data);

        } catch (Exception e) {
            logger.error("🔥 Error sending supervisor metrics to WebSocket: {}", e.getMessage(), e);
        }
    }

    public void sendSupervisorQueueMetricsforTenantID(String topicName, Map<String, Object> data, String tenantId) {
        try {
            String supervisorId = (String) data.get("supervisorId");


            if (supervisorId == null || supervisorId.trim().isEmpty()) {
                logger.warn("❌ supervisorId missing in data. Cannot send to WebSocket.");
                return;
            }
///topic/tenant001/supervisor/TestSuper/supervisor-queue-metrics-TestSuper
            String destination = "/topic/" + tenantId + "/supervisor/" + supervisorId + "/" + topicName;
///topic/tenant001/supervisor/TestSuper/supervisor-queue-metrics-TestSuper
            messagingTemplate.convertAndSend(destination, data);

            logger.info("📡 Pushed supervisor metrics to [{}]: {}", destination, data);

        } catch (Exception e) {
            logger.error("🔥 Error sending supervisor metrics to WebSocket: {}", e.getMessage(), e);
        }
    }
}
