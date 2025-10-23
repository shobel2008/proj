package com.cognicx.ivx.service.impl;


import com.cognicx.ivx.Dto.AgentDetailDTO;
import com.cognicx.ivx.Dto.QueueMetrics;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.dao.CampaignDao;
import com.cognicx.ivx.service.RedisService;
import com.cognicx.ivx.websocket.MyEventListener;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Service
public class RedisServiceImpl implements RedisService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    private final String USER_KEY = "UserDetail_";

    private static final Logger logger = LogManager.getLogger(RedisServiceImpl.class);

    @Autowired
    MyEventListener eventListener;


    @Autowired
    CampaignDao campaignDao;



    @Override
    public String createUser(UserManagementDetRequest userDetRequest) {
        try {
            // Validate input
            if (userDetRequest == null) {
                logger.error("Failed to create user: UserManagementDetRequest is null");
                return "Error: User data is missing";
            }

            if (userDetRequest.getPbxExtn() == null || userDetRequest.getPbxExtn().trim().isEmpty()) {
                logger.error("Failed to create user: PBX extension is missing");
                return "Error: PBX extension is required";
            }

            // Check if user already exists
            String redisKey = USER_KEY + userDetRequest.getPbxExtn();
//            Boolean exists = redisTemplate.opsForHash().hasKey(redisKey, userDetRequest.getPbxExtn());
//            if (Boolean.TRUE.equals(exists)) {
//                logger.warn("User with PBX extension {} already exists", userDetRequest.getPbxExtn());
////                return "Error: User with PBX extension " + userDetRequest.getPbxExtn() + " already exists";
//            }

            logger.info("Creating new user with PBX extension: {}", userDetRequest.getPbxExtn());

            // Map UserManagementDetRequest to AgentDetailDTO
            AgentDetailDTO agentDetailDTO = new AgentDetailDTO();

            // Set basic user information
            agentDetailDTO.setUserKey(userDetRequest.getUserKey());
            agentDetailDTO.setFirstName(userDetRequest.getFirstName());
            agentDetailDTO.setLastName(userDetRequest.getLastName());
            agentDetailDTO.setEmailId(userDetRequest.getEmailId());
            agentDetailDTO.setMobNum(userDetRequest.getMobNum());
            agentDetailDTO.setUserId(userDetRequest.getUserId());
            agentDetailDTO.setPassword(userDetRequest.getPassword());
            agentDetailDTO.setRole(userDetRequest.getRole());
            agentDetailDTO.setPbxExtn(userDetRequest.getPbxExtn());

            // Set agent-specific information
            agentDetailDTO.setAgent(userDetRequest.getAgent());
            agentDetailDTO.setSkillSet(userDetRequest.getSkillSet());
            agentDetailDTO.setSkillSetDetails(userDetRequest.getSkillSetDetails());
            agentDetailDTO.setDispositionDetRequests(userDetRequest.getDispositionDetRequests());
            agentDetailDTO.setAgentDetails(userDetRequest.getAgentDetails());
            agentDetailDTO.setStatus(userDetRequest.getStatus());
            if (userDetRequest.getAgentCallData() == null) {
                agentDetailDTO.setAgentCallData(new AgentCallData());
            }else{
                agentDetailDTO.setAgentCallData(userDetRequest.getAgentCallData());
            }
            agentDetailDTO.setTenantId(userDetRequest.getTenantId());
            // Set supervisor flag based on role
            if (userDetRequest.getRole() != null && userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
                agentDetailDTO.setSupervisor(true);
            } else {
                agentDetailDTO.setSupervisor(false);
            }

            // Set default values
            agentDetailDTO.setAvailable(false);
            agentDetailDTO.setCampaignLoginIn(null);
            agentDetailDTO.setCampaignLoginOut(null);
            agentDetailDTO.setCampaignLogin("");
            agentDetailDTO.setAgentRequest(new AgentRequest());

            // Save to Redis
            String fieldKey = agentDetailDTO.getPbxExtn();
            try {
                DataType keyType = redisTemplate.type(redisKey);
                logger.info("Redis key type for {}: {}", redisKey, keyType);

                if (keyType == DataType.HASH || keyType == DataType.NONE) {
                    // If it's a hash or doesn't exist — treat as hash
                    logger.info("Storing as hash: key={}, field={}", redisKey, fieldKey);
                    redisTemplate.opsForHash().put(redisKey, fieldKey, agentDetailDTO);
                } else if (keyType == DataType.STRING) {
                    logger.warn("Redis key {} is a STRING. Overwriting as STRING with AgentDetailDTO JSON", redisKey);
                    // Convert to JSON (optional depending on your serializer)
                    redisTemplate.opsForValue().set(redisKey, agentDetailDTO);
                } else {
                    logger.error("Unsupported Redis key type for {}: {}", redisKey, keyType);
                }

            } catch (Exception e) {
                logger.error("Error writing to Redis for key={}, field={}: {}", redisKey, fieldKey, e.getMessage(), e);
            }

            // Verify the data was stored correctly
//            AgentDetailDTO storedData = (AgentDetailDTO) redisTemplate.opsForHash().get(redisKey, agentDetailDTO.getPbxExtn());
//            if (storedData == null) {
//                logger.error("Failed to verify user creation for PBX extension: {}", agentDetailDTO.getPbxExtn());
//                return "Error: Failed to verify user creation";
//            }
            agentDetailDTO.setTenantId(userDetRequest.getTenantId());
            if (isValidAgent(agentDetailDTO)) { // in 24 hours and not null if agentDetailDTO.getAgentRequest().getType is indonud no need check the time and if outbound check quue login time
                try {
                    logger.info("Add the agent value in list...");
                    addOrUpdateUserInList(agentDetailDTO, false);
                } catch (Exception e) {
                    logger.warn("User created but failed to add to user list: {}", e.getMessage());
                    return "Error: Failed to create user - " + e.getMessage();
                }
            } else {
                logger.warn("⚠️ Agent not added to user list - Invalid queue login or type: {}", agentDetailDTO.getPbxExtn());
            }

            logger.info("Successfully created user with PBX extension: {}", agentDetailDTO.getPbxExtn());
            return "Success: User created successfully with PBX extension " + agentDetailDTO.getPbxExtn();
        } catch (Exception e) {
            logger.error("Error creating user: {}", e.getMessage(), e);
            return "Error: Failed to create user - " + e.getMessage();
        }
    }

    private static final DateTimeFormatter outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");


    public static boolean isValidAgent(AgentDetailDTO agentDetailDTO) {
        if (agentDetailDTO == null || agentDetailDTO.getAgentRequest() == null) {
            return false;
        }
        return true;
    }


    private final ObjectMapper objectMapper = new ObjectMapper();

    public void cleanOrReset() {
        redisTemplate.opsForHash().delete("userList");
    }

    public void cleanOrResetUserList(boolean resetInsteadOfRemove) {
        Map<Object, Object> userList = redisTemplate.opsForHash().entries(USER_LIST_KEY);

        logger.info("Processing user list with size: {}", userList.size());
        for (Map.Entry<Object, Object> entry : userList.entrySet()) {
            String key = String.valueOf(entry.getKey());
            String json = String.valueOf(entry.getValue());

            try {
                JsonNode node = objectMapper.readTree(json);
                String type = node.path("type").asText();
                String loginTimeStr = node.path("agentQueueLogin").asText();

                if (loginTimeStr != null && !loginTimeStr.isEmpty()) {
                    LocalDateTime loginTime = LocalDateTime.parse(loginTimeStr, outputFormatter);
                    Duration duration = Duration.between(loginTime, LocalDateTime.now());

                    if (duration.toHours() > 24) {
                        if (resetInsteadOfRemove) {
                            redisTemplate.opsForHash().delete("userList", key);
                            logger.info("♻️ Reset login time for user: " + key);
                        } else {
                            redisTemplate.opsForHash().delete("userList", key);
                            logger.info("🗑️ Removed user: " + key);
                        }
                    }
                }
            } catch (Exception e) {
                logger.error("❌ Failed for key: " + key + " - " + e.getMessage());
            }
        }
    }


//    @Override
//    public String createUser(UserManagementDetRequest userDetRequest) {
//        AgentDetailDTO agentDetailDTO = new AgentDetailDTO();
//        agentDetailDTO.setUserKey(userDetRequest.getUserKey());
//        agentDetailDTO.setFirstName(userDetRequest.getFirstName());
//        agentDetailDTO.setLastName(userDetRequest.getLastName());
//        agentDetailDTO.setEmailId(userDetRequest.getEmailId());
//        agentDetailDTO.setMobNum(userDetRequest.getMobNum());
//        agentDetailDTO.setUserId(userDetRequest.getUserId());
//        agentDetailDTO.setPassword(userDetRequest.getPassword());
//        agentDetailDTO.setRole(userDetRequest.getRole());
//        agentDetailDTO.setPbxExtn(userDetRequest.getPbxExtn());
//        agentDetailDTO.setAgent(userDetRequest.getAgent());
//        agentDetailDTO.setSkillSet(userDetRequest.getSkillSet());
//        agentDetailDTO.setSkillSetDetails(userDetRequest.getSkillSetDetails());
//        agentDetailDTO.setDispositionDetRequests(userDetRequest.getDispositionDetRequests());
//        agentDetailDTO.setAgentDetails(userDetRequest.getAgentDetails());
//        agentDetailDTO.setStatus(userDetRequest.getStatus());
//        if (userDetRequest.getRole().equalsIgnoreCase("Supervisor")) {
//            agentDetailDTO.setSupervisor(true);
//        } else {
//            agentDetailDTO.setSupervisor(false);
//        }
//        agentDetailDTO.setAgentCallData(userDetRequest.getAgentCallData());
//        agentDetailDTO.setAvailable(false);
//        agentDetailDTO.setCampaignLoginIn(new ArrayList<>());
//        agentDetailDTO.setCampaignLoginOut(new ArrayList<>());
//        agentDetailDTO.setCampaignLogin("");
//        agentDetailDTO.setAgentRequest(new AgentRequest());
//        String redisKey = USER_KEY + agentDetailDTO.getPbxExtn();
//        redisTemplate.opsForHash().put(redisKey, agentDetailDTO.getPbxExtn(), agentDetailDTO);
//        return "Success";
//    }


    @Override
    public String updateAgent(UserManagementDetRequest userDetRequest) {
        return null;
    }

    @Override
    public UserManagementDetRequest getUserByPbxExtn(String pbxExtn) {
        try {
            // Construct Redis key
            String redisKey = USER_KEY + pbxExtn;

            // Get AgentDetailDTO from Redis hash

//            (AgentDetailDTO) redisTemplate.opsForHash().get(redisKey, agentDetailDTO.getPbxExtn());

            AgentDetailDTO agentDetail = null;

            try {
                DataType keyType = redisTemplate.type(redisKey);
                logger.info("Redis key type for {}: {}", redisKey, keyType);

                if (keyType == DataType.HASH) {
                    // Get from hash
                    Object result = redisTemplate.opsForHash().get(redisKey, pbxExtn);
                    logger.info("Fetched from hash: {}", result);
                    agentDetail = (AgentDetailDTO) result;
                } else if (keyType == DataType.STRING) {
                    // Get simple string value
                    Object result = redisTemplate.opsForValue().get(redisKey);
                    logger.info("Fetched from string: {}", result);
                    agentDetail = (AgentDetailDTO) result;
                } else if (keyType == DataType.NONE) {
                    logger.warn("Redis key not found: {}", redisKey);
                } else {
                    logger.warn("Unsupported Redis type {} for key {}", keyType, redisKey);
                    agentDetail = new AgentDetailDTO();
                }
            } catch (Exception e) {
                logger.error("Error accessing Redis key {}: {}", redisKey, e.getMessage(), e);
                agentDetail = new AgentDetailDTO();
            }




            // Map AgentDetailDTO back to UserManagementDetRequest
            UserManagementDetRequest user = new UserManagementDetRequest();
            user.setUserKey(agentDetail.getUserKey());
            user.setFirstName(agentDetail.getFirstName());
            user.setLastName(agentDetail.getLastName());
            user.setEmailId(agentDetail.getEmailId());
            user.setMobNum(agentDetail.getMobNum());
            user.setUserId(agentDetail.getUserId());
            user.setPassword(agentDetail.getPassword());
            user.setRole(agentDetail.getRole());
            user.setPbxExtn(agentDetail.getPbxExtn());
            user.setAgent(agentDetail.getAgent());
            user.setSkillSet(agentDetail.getSkillSet());
            user.setSkillSetDetails(agentDetail.getSkillSetDetails());
            user.setDispositionDetRequests(agentDetail.getDispositionDetRequests());
            user.setAgentDetails(agentDetail.getAgentDetails());
            user.setStatus(agentDetail.getStatus());
            user.setSupervisor(agentDetail.isSupervisor());
            user.setAgentCallData(agentDetail.getAgentCallData());
            user.setAgentConnect(agentDetail.isAvailable());
            user.setTenantId(agentDetail.getTenantId());
            return user;
        } catch (Exception e) {
            logger.error("Error fetching user by pbxExtn: " + e.getMessage(), e);
            return null;
        }
    }

    public String def(AgentRequest agentRequest) {
        String queueName;
        String id = (agentRequest != null && agentRequest.getCampaignId() != null)
                ? agentRequest.getCampaignId().trim()
                : "";


        // Check for null, empty, or only-whitespace
        if (id != null && !id.trim().isEmpty() && id.charAt(0) == 'C') {
            queueName = getQueueName(
                    "Voice_" + id,
                    agentRequest.getType(),
                    agentRequest.getSkillSet(),
                    agentRequest.getTenantId()
            );
        } else {
            queueName = getQueueName(
                    "Voice",
                    agentRequest.getType(),
                    agentRequest.getSkillSet(),
                    agentRequest.getTenantId()
            );

            logger.info("On def fallback QueueName: {}", queueName);

            return queueName;
        }

        logger.info("On def QueueName: {}", queueName);
        return queueName;
    }

//  public String def(AgentRequest agentRequest) {
//  String queueName;
//  String id = agentRequest.getCampaignId();
//  if (id.charAt(0) == 'C') {
//      queueName = getQueueName("Voice_" + id, agentRequest.getType(), agentRequest.getSkillSet(), agentRequest.getTenantId());
//  } else {
////      queueName = getQueueName("Voice", agentRequest.getType(), agentRequest.getSkillSet(), agentRequest.getTenantId());
//
//      return "CBM_" + "Voice" + "_" + "InBound" + "_" + "InBound" + "_durable";
//  }
//  logger.info("On def QueueName: {}", queueName);
//
//  return queueName;
//}

    public String getQueueName(String channel, String routingType, String queueSubName, String tenantId) {
//        return "TenantId_" + tenantId + "_CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";

        if (routingType.equalsIgnoreCase("Inbound")) {
            return "TenantId_" + tenantId + "_CBM_" + channel + "_" + "InBound" + "_" + queueSubName + "_durable";
        } else if (routingType.equalsIgnoreCase("OutBound")) {
            routingType = "OutBound";
        } else {
            routingType = "Blend";
        }
//        return "CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";
        return "TenantId_" + tenantId + "_CBM_" + channel + "_" + routingType + "_" + queueSubName + "_durable";

    }


    @Override
    public boolean storeQueueInfo(String queueName, QueueMetrics queueObject) {
        try {
            logger.info("Storing queue information in Redis for queue: {}", queueName);
            ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();

            // Check if key already exists
            Boolean keyExists = redisTemplate.hasKey(queueName);
            Boolean skillExits = redisTemplate.hasKey(queueObject.getSkillsetName());
            if (skillExits != null && skillExits) {
                logger.info("Skillset key Is Already presented ...");
            } else {
              String  skillsetName =buildSkillsetTenantKey(queueObject.getSkillsetName(), queueObject.getTenantId());
                logger.info("Creating new entry in Redis with key for skillset : {}", skillsetName);
                valueOps.set(skillsetName, queueObject, getDurationUntilMidnight());
                logger.info("Successfully created new entry in Redis with key for skillset : {}",skillsetName);
            }

            if (keyExists != null && keyExists) {
                logger.info("Key already exists in Redis, accumulating values for key: {}", queueName);

                // Get existing object
                QueueMetrics existingMetrics = (QueueMetrics) valueOps.get(queueName);
                existingMetrics.setSkillsetName(queueObject.getSkillsetName());
                existingMetrics.setQueueName(queueObject.getQueueName());
                existingMetrics.setTenantId(queueObject.getTenantId());
                if (existingMetrics != null) {
                    // Update string fields if not null
                    if (queueObject.getSkillsetName() != null) {
                        existingMetrics.setSkillsetName(queueObject.getSkillsetName());
                    }

                    if (queueObject.getQueueName() != null) {
                        existingMetrics.setQueueName(queueObject.getQueueName());
                    }

                    // Accumulate numeric fields by adding new values to existing ones
                    if (queueObject.getAgentCount() >= 0) {
                        existingMetrics.setAgentCount(existingMetrics.getAgentCount() + queueObject.getAgentCount());
                    }

                    if (queueObject.getAgentOnSkillset() >= 0) {
                        existingMetrics.setAgentOnSkillset(existingMetrics.getAgentOnSkillset() + queueObject.getAgentOnSkillset());
                    }

                    if (queueObject.getAvailableAgent() >= 0) {
                        existingMetrics.setAvailableAgent(existingMetrics.getAvailableAgent() + queueObject.getAvailableAgent());
                    }

                    if (queueObject.getAgentOnCall() >= 0) {
                        existingMetrics.setAgentOnCall(existingMetrics.getAgentOnCall() + queueObject.getAgentOnCall());
                    }

                    if (queueObject.getAgentOnabonded() >= 0) {
                        existingMetrics.setAgentOnabonded(existingMetrics.getAgentOnabonded() + queueObject.getAgentOnabonded());
                    }

                    if (queueObject.getOfferedCall() >= 0) {
                        existingMetrics.setOfferedCall(existingMetrics.getOfferedCall() + queueObject.getOfferedCall());
                    }

                    if (queueObject.getWaitingCall() >= 0) {
                        existingMetrics.setWaitingCall(existingMetrics.getWaitingCall() + queueObject.getWaitingCall());
                    }

                    if (queueObject.getTotalCallonQueue() >= 0) {
                        existingMetrics.setTotalCallonQueue(existingMetrics.getTotalCallonQueue() + queueObject.getTotalCallonQueue());
                    }


                    valueOps.set(queueName, existingMetrics, getDurationUntilMidnight());
                    logger.info("Successfully accumulated values for queue in Redis with key: {}", queueName);
                } else {
                    valueOps.set(queueName, queueObject, getDurationUntilMidnight());
                    logger.info("Key existed but value was null, set new value for key: {}", queueName);
                }
            } else {
                logger.info("Creating new entry in Redis with key: {}", queueName);
                valueOps.set(queueName, queueObject, getDurationUntilMidnight());
                logger.info("Successfully created new entry in Redis with key: {}", queueName);
            }

            return true;
        } catch (Exception e) {
            logger.error("Error storing queue information in Redis: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    public boolean agentLiveStatus(String device, String state) {

        if (device == null || device.equalsIgnoreCase("null") || device.trim().isEmpty()) {
            logger.error("Failed to update agent live status: device/PBX extension is null or empty");
            return false;
        }

        if (state == null || state.equalsIgnoreCase("null") || state.trim().isEmpty()) {
            logger.error("Failed to update agent live status: state is null or empty");
            return false;
        }

        String asteriskStatusKey = "asterisk_agent_status";

        logger.info("Updating live status for agent: {}, new state: {}", device, state);


        try {
            Boolean statusListExists = redisTemplate.hasKey(asteriskStatusKey);
            if (Boolean.TRUE.equals(statusListExists)) {
                Map<Object, Object> existingStatuses = redisTemplate.opsForHash().entries(asteriskStatusKey);

                // Check if the device already exists, and log the status update
                if (existingStatuses.containsKey(device)) {
                    logger.info("Updating status for existing device: {}", device);
                } else {
                    logger.info("Adding new device status: {}", device);
                }

                // Update the device status
                existingStatuses.put(device, state);

                // Update the hash without deleting the key
                redisTemplate.opsForHash().putAll(asteriskStatusKey, existingStatuses);

                logger.info("Successfully updated global agent status list for device: {}", device);
            } else {
                // If key does not exist, create a new entry for the device
                Map<String, String> newStatusMap = new HashMap<>();
                newStatusMap.put(device, state);

                redisTemplate.opsForHash().putAll(asteriskStatusKey, newStatusMap);

                logger.info("Created new global agent status list for device: {}", device);
            }
            logger.info("Updated global agent status list for device: {}", device);
            return true;
        } catch (Exception e) {
            logger.error("Error updating global agent status list: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    public Integer getAgentAvailableCount(String queueName) {
        try {
            logger.info("Getting available agent count for queue: {}", queueName);
            ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();

            // Check if key exists
            Boolean keyExists = redisTemplate.hasKey(queueName);

            if (keyExists != null && keyExists) {
                QueueMetrics queueMetrics = (QueueMetrics) valueOps.get(queueName);

                if (queueMetrics != null) {
                    logger.info("Found queue metrics for queue: {}, available agent count: {}",
                            queueName, queueMetrics.getAvailableAgent());
                    return queueMetrics.getAvailableAgent();
                } else {
                    logger.warn("Queue metrics found but value is null for queue: {}", queueName);
                    return 0;
                }
            } else {
                logger.warn("No queue metrics found for queue: {}", queueName);
                return 0;
            }
        } catch (Exception e) {
            logger.error("Error retrieving available agent count from Redis for queue {}: {}",
                    queueName, e.getMessage(), e);
            return 0;
        }
    }

    @Override
    public Integer getAgentAvailableCount_T(String queueName) {
        try {
            logger.info("Getting available agent count for queue: {}", queueName);
            ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();

            // Check if key exists
            Boolean keyExists = redisTemplate.hasKey(queueName);

            if (keyExists != null && keyExists) {
                QueueMetrics queueMetrics = (QueueMetrics) valueOps.get(queueName);

                if (queueMetrics != null) {
                    logger.info("Found queue metrics for queue: {}, available agent count: {}",
                            queueName, queueMetrics.getAvailableAgent());
                    return queueMetrics.getAvailableAgent();
                } else {
                    logger.warn("Queue metrics found but value is null for queue: {}", queueName);
                    return 0;
                }
            } else {
                logger.warn("No queue metrics found for queue: {}", queueName);
                return 0;
            }
        } catch (Exception e) {
            logger.error("Error retrieving available agent count from Redis for queue {}: {}",
                    queueName, e.getMessage(), e);
            return 0;
        }
    }

    //    pu    blic String createUser(AgentDetailDTO agentDetailDTO) {

//        try {
//            if (agentDetailDTO == null || agentDetailDTO.getPbxExtn() == null) {
//                return "Error: Invalid user data provided";
//            }
//
//            String key = USER_KEY + agentDetailDTO.getPbxExtn();
//            String hashKey = agentDetailDTO.getPbxExtn();
//
//            // Check if user already exists
//            Boolean exists = redisTemplate.opsForHash().hasKey(key, hashKey);
//            if (Boolean.TRUE.equals(exists)) {
//                return "Error: User with PBX extension " + agentDetailDTO.getPbxExtn() + " already exists";
//            }
//
//            redisTemplate.opsForHash().put(key, hashKey, agentDetailDTO);
//
//            // Verify the data was stored correctly
//            AgentDetailDTO storedData = (AgentDetailDTO) redisTemplate.opsForHash().get(key, hashKey);
//            if (storedData == null) {
//                return "Error: Failed to verify user creation";
//            }
//
//            return "Success: User created successfully with PBX extension " + agentDetailDTO.getPbxExtn();
//        } catch (Exception e) {
//            logger.error("Error creating user: {}", e.getMessage(), e);
//            return "Error: Failed to create user - " + e.getMessage();
//        }
//    }
//
//    public String updateUser(AgentDetailDTO agentDetailDTO) {
//        try {
//            if (agentDetailDTO == null || agentDetailDTO.getPbxExtn() == null) {
//                return "Error: Invalid user data provided";
//            }
//
//            String key = USER_KEY + agentDetailDTO.getPbxExtn();
//            String hashKey = agentDetailDTO.getPbxExtn();
//
//            // Check if user exists before updating
//            Boolean exists = redisTemplate.opsForHash().hasKey(key, hashKey);
//            if (Boolean.FALSE.equals(exists)) {
//                return "Error: User with PBX extension " + agentDetailDTO.getPbxExtn() + " not found";
//            }
//
//            redisTemplate.opsForHash().put(key, hashKey, agentDetailDTO);
//
//            // Verify the data was updated correctly
//            AgentDetailDTO storedData = (AgentDetailDTO) redisTemplate.opsForHash().get(key, hashKey);
//            if (storedData == null) {
//                return "Error: Failed to verify user update";
//            }
//
//            return "Success: User updated successfully with PBX extension " + agentDetailDTO.getPbxExtn();
//        } catch (Exception e) {
//            logger.error("Error updating user: {}", e.getMessage(), e);
//            return "Error: Failed to update user - " + e.getMessage();
//        }
//    }

    private static final String USER_LIST_KEY = "userList";


    /**
     * Update a user and update in list
     */
    public String updateUser(AgentDetailDTO agentDetailDTO) {
        try {
            if (agentDetailDTO == null || agentDetailDTO.getPbxExtn() == null) {
                return "Error: Invalid user data provided";
            }

            logger.info("Started updating agent data on redis : " + agentDetailDTO.getPbxExtn() + " , from time : " + LocalDateTime.now());
            String key = USER_KEY + agentDetailDTO.getPbxExtn();
            String hashKey = agentDetailDTO.getPbxExtn();

            // Check if user exists before updating
            Boolean exists = redisTemplate.opsForHash().hasKey(key, hashKey);
            if (Boolean.FALSE.equals(exists)) {
                return "Error: User with PBX extension " + agentDetailDTO.getPbxExtn() + " not found";
            }

            AgentDetailDTO updated = getUpdating(key, hashKey, agentDetailDTO);

            // Update the user in hash
            redisTemplate.opsForHash().put(key, hashKey, updated);
            logger.info("Updated agent data on redis : " + updated.getPbxExtn() + " , to time : " + LocalDateTime.now());

            if (isValidAgent(agentDetailDTO)) { // in 24 hours and not null if agentDetailDTO.getAgentRequest().getType is indonud no need check the time and if outbound check quue login time
                try {
                    logger.info("Add the agent value in list...");
                    addOrUpdateUserInList(agentDetailDTO, true);
                    logger.info("Started created agent data as list on redis : " + agentDetailDTO.getPbxExtn() + " , to time : " + LocalDateTime.now());
                    logger.info("Updated agent data on redis  as list on time : " + LocalDateTime.now());
                } catch (Exception e) {
                    logger.warn("User created but failed to add to user list: {}", e.getMessage());
                    return "Error: Failed to create user - " + e.getMessage();
                }
            } else {
                logger.warn("⚠️ Agent not added to user list - Invalid queue login or type: {}", agentDetailDTO.getPbxExtn());
            }
            // Update in the list


            return "Success: User updated successfully";
        } catch (Exception e) {
            logger.error("Error updating user: {}", e.getMessage(), e);
            return "Error: Failed to update user - " + e.getMessage();
        }
    }

    /**
     * Helper method to get an existing AgentDetailDTO and update its fields with new data
     * This ensures that fields not included in the update request remain unchanged
     *
     * @param key Redis key for the hash
     * @param hashKey Hash key within the Redis hash
     * @param dataUpdate Object containing the fields to update
     * @return Updated AgentDetailDTO with all fields properly set
     */

    /**
     * Helper method to get an existing AgentDetailDTO and update its fields with new data
     * This ensures that fields not included in the update request remain unchanged
     * Only updates fields when the update value is different from the existing value
     *
     * @param key Redis key for the hash
     * @param hashKey Hash key within the Redis hash
     * @param dataUpdate Object containing the fields to update
     * @return Updated AgentDetailDTO with all fields properly set
     */
    private AgentDetailDTO getUpdating(String key, String hashKey, AgentDetailDTO dataUpdate) {
        try {
            // Retrieve the existing data from Redis
            AgentDetailDTO existingData = (AgentDetailDTO) redisTemplate.opsForHash().get(key, hashKey);

            // Create a new object to hold the updated values
            AgentDetailDTO updated = new AgentDetailDTO();

            // If no existing data, use only the update data
            if (existingData == null) {
                logger.warn("No existing data found for key: {}, hashKey: {}. Using update data as is.", key, hashKey);
                return dataUpdate;
            }

            // Update basic string fields - only update if the new value is different from existing
            updated.setUserKey(shouldUpdate(existingData.getUserKey(), dataUpdate.getUserKey()) ?
                    dataUpdate.getUserKey() : existingData.getUserKey());

            updated.setFirstName(shouldUpdate(existingData.getFirstName(), dataUpdate.getFirstName()) ?
                    dataUpdate.getFirstName() : existingData.getFirstName());

            updated.setLastName(shouldUpdate(existingData.getLastName(), dataUpdate.getLastName()) ?
                    dataUpdate.getLastName() : existingData.getLastName());

            updated.setPbxExtn(shouldUpdate(existingData.getPbxExtn(), dataUpdate.getPbxExtn()) ?
                    dataUpdate.getPbxExtn() : existingData.getPbxExtn());

            updated.setUserId(shouldUpdate(existingData.getUserId(), dataUpdate.getUserId()) ?
                    dataUpdate.getUserId() : existingData.getUserId());

            updated.setEmailId(shouldUpdate(existingData.getEmailId(), dataUpdate.getEmailId()) ?
                    dataUpdate.getEmailId() : existingData.getEmailId());

            updated.setMobNum(shouldUpdate(existingData.getMobNum(), dataUpdate.getMobNum()) ?
                    dataUpdate.getMobNum() : existingData.getMobNum());

            updated.setPassword("N/A");

            updated.setRole(shouldUpdate(existingData.getRole(), dataUpdate.getRole()) ?
                    dataUpdate.getRole() : existingData.getRole());

            updated.setAgent(shouldUpdate(existingData.getAgent(), dataUpdate.getAgent()) ?
                    dataUpdate.getAgent() : existingData.getAgent());

            updated.setSkillSet(shouldUpdate(existingData.getSkillSet(), dataUpdate.getSkillSet()) ?
                    dataUpdate.getSkillSet() : existingData.getSkillSet());

            updated.setStatus(shouldUpdate(existingData.getStatus(), dataUpdate.getStatus()) ?
                    dataUpdate.getStatus() : existingData.getStatus());

            // Update boolean fields - only if they're different
            if (updated.getAgentRequest().getCurrStatus().equalsIgnoreCase("Ready")) {
                updated.setAvailable(true);

            } else {
                updated.setAvailable(false);
            }

            if (updated.getRole().equalsIgnoreCase("Supervisor")) {
                updated.setSupervisor(true);
            } else {
                updated.setSupervisor(false);
            }
            // Update list fields - only if they're different
            updated.setSkillSetDetails(shouldUpdateList(existingData.getSkillSetDetails(), dataUpdate.getSkillSetDetails()) ?
                    dataUpdate.getSkillSetDetails() : existingData.getSkillSetDetails());

            updated.setDispositionDetRequests(shouldUpdateList(existingData.getDispositionDetRequests(), dataUpdate.getDispositionDetRequests()) ?
                    dataUpdate.getDispositionDetRequests() : existingData.getDispositionDetRequests());

            updated.setAgentDetails(shouldUpdateList(existingData.getAgentDetails(), dataUpdate.getAgentDetails()) ?
                    dataUpdate.getAgentDetails() : existingData.getAgentDetails());

            updated.setCampaignLoginIn(shouldUpdateSet(existingData.getCampaignLoginIn(), dataUpdate.getCampaignLoginIn()) ?
                    dataUpdate.getCampaignLoginIn() : existingData.getCampaignLoginIn());

            updated.setCampaignLoginOut(shouldUpdateSet(existingData.getCampaignLoginOut(), dataUpdate.getCampaignLoginOut()) ?
                    dataUpdate.getCampaignLoginOut() : existingData.getCampaignLoginOut());

            // Update complex objects - handle AgentCallData
            if (dataUpdate.getAgentCallData() != null) {
                if (existingData.getAgentCallData() != null) {
                    // Merge AgentCallData
                    AgentCallData mergedCallData = new AgentCallData();
                    AgentCallData existingCallData = existingData.getAgentCallData();
                    AgentCallData updateCallData = dataUpdate.getAgentCallData();

                    // Update call counts - only if they're different
                    mergedCallData.setActive_call_count(existingCallData.getActive_call_count());

                    // Update timestamps - only if they're different
                    mergedCallData.setLast_call_start_time(shouldUpdate(existingCallData.getLast_call_start_time(), updateCallData.getLast_call_start_time()) ?
                            updateCallData.getLast_call_start_time() : existingCallData.getLast_call_start_time());

                    boolean isNewCallEnded = shouldUpdate(existingCallData.getLast_call_end_time(), updateCallData.getLast_call_end_time());

// Set the latest call end time
                    mergedCallData.setLast_call_end_time(
                            isNewCallEnded ? updateCallData.getLast_call_end_time() : existingCallData.getLast_call_end_time()
                    );

// Set the completed count: increment only if it's a new completed call
                    int updatedCompletedCount = isNewCallEnded
                            ? existingCallData.getTotal_completed() + 1
                            : existingCallData.getTotal_completed();

                    mergedCallData.setTotal_completed(updatedCompletedCount);
                    // Update counts - only if they're different
                    mergedCallData.setTotal_ongoing(existingCallData.getTotal_ongoing());


                    mergedCallData.setQueued_count(existingCallData.getQueued_count());

                    // Special handling for onCall status
                    boolean wasOnCall = existingCallData.isOnCall();
                    boolean isNowOnCall = updateCallData.isOnCall();

                    // Only update if the status changed
                    if (wasOnCall != isNowOnCall) {
                        mergedCallData.setOnCall(isNowOnCall);

                        if (wasOnCall && !isNowOnCall) {
                            mergedCallData.setTotal_completed(existingCallData.getTotal_completed() + 1);
                        }
                    } else {
                        mergedCallData.setOnCall(existingCallData.isOnCall());
                    }

                    updated.setAgentCallData(mergedCallData);
                } else {
                    // If no existing call data, use update data
                    updated.setAgentCallData(dataUpdate.getAgentCallData());
                }
            } else {
                // If no update call data, use existing data
                updated.setAgentCallData(existingData.getAgentCallData());
            }

            // Update AgentRequest
            if (dataUpdate.getAgentRequest() != null) {
                if (existingData.getAgentRequest() != null) {
                    // Merge AgentRequest
                    AgentRequest mergedRequest = new AgentRequest();
                    AgentRequest existingRequest = existingData.getAgentRequest();
                    AgentRequest updateRequest = dataUpdate.getAgentRequest();

                    // Update all fields - only if they're different
                    mergedRequest.setId(shouldUpdate(existingRequest.getId(), updateRequest.getId()) ?
                            updateRequest.getId() : existingRequest.getId());

                    mergedRequest.setQueueId(shouldUpdate(existingRequest.getQueueId(), updateRequest.getQueueId()) ?
                            updateRequest.getQueueId() : existingRequest.getQueueId());

                    mergedRequest.setPbxExt(shouldUpdate(existingRequest.getPbxExt(), updateRequest.getPbxExt()) ?
                            updateRequest.getPbxExt() : existingRequest.getPbxExt());

                    mergedRequest.setAgentName(shouldUpdate(existingRequest.getAgentName(), updateRequest.getAgentName()) ?
                            updateRequest.getAgentName() : existingRequest.getAgentName());

                    mergedRequest.setAction(shouldUpdate(existingRequest.getAction(), updateRequest.getAction()) ?
                            updateRequest.getAction() : existingRequest.getAction());

                    mergedRequest.setReason(shouldUpdate(existingRequest.getReason(), updateRequest.getReason()) ?
                            updateRequest.getReason() : existingRequest.getReason());

                    mergedRequest.setActionId(shouldUpdate(existingRequest.getActionId(), updateRequest.getActionId()) ?
                            updateRequest.getActionId() : existingRequest.getActionId());

                    mergedRequest.setAsteriskStatus(shouldUpdate(existingRequest.getAsteriskStatus(), updateRequest.getAsteriskStatus()) ?
                            updateRequest.getAsteriskStatus() : existingRequest.getAsteriskStatus());

                    mergedRequest.setUpdatedTime(updateRequest.getUpdatedTime() != null ?
                            updateRequest.getUpdatedTime() : existingRequest.getUpdatedTime());

                    mergedRequest.setStatusTime(shouldUpdate(existingRequest.getStatusTime(), updateRequest.getStatusTime()) ?
                            updateRequest.getStatusTime() : existingRequest.getStatusTime());

                    // For status changes, store previous values
                    String newStatus = updateRequest.getCurrStatus();
                    String existingStatus = existingRequest.getCurrStatus();

                    if (shouldUpdate(existingStatus, newStatus)) {
                        mergedRequest.setCurrStatus(newStatus);
                        mergedRequest.setPrevAgentStatus(existingStatus);
                    } else {
                        mergedRequest.setCurrStatus(existingStatus);
                        mergedRequest.setPrevAgentStatus(existingRequest.getPrevAgentStatus());
                    }

                    String newReason = updateRequest.getReason();
                    String existingReason = existingRequest.getReason();

                    if (shouldUpdate(existingReason, newReason)) {
                        mergedRequest.setReason(newReason);
                        mergedRequest.setPrevReason(existingReason);
                    } else {
                        mergedRequest.setReason(existingReason);
                        mergedRequest.setPrevReason(existingRequest.getPrevReason());
                    }

                    mergedRequest.setTenantId(shouldUpdate(existingRequest.getTenantId(), updateRequest.getTenantId()) ?
                            updateRequest.getTenantId() : existingRequest.getTenantId());

                    mergedRequest.setSkillSet(shouldUpdate(existingRequest.getSkillSet(), updateRequest.getSkillSet()) ?
                            updateRequest.getSkillSet() : existingRequest.getSkillSet());

                    mergedRequest.setUserId(shouldUpdate(existingRequest.getUserId(), updateRequest.getUserId()) ?
                            updateRequest.getUserId() : existingRequest.getUserId());

                    mergedRequest.setType(shouldUpdate(existingRequest.getType(), updateRequest.getType()) ?
                            updateRequest.getType() : existingRequest.getType());

                    mergedRequest.setChannel(shouldUpdate(existingRequest.getChannel(), updateRequest.getChannel()) ?
                            updateRequest.getChannel() : existingRequest.getChannel());

                    mergedRequest.setCampaignId(shouldUpdate(existingRequest.getCampaignId(), updateRequest.getCampaignId()) ?
                            updateRequest.getCampaignId() : existingRequest.getCampaignId());

                    updated.setAgentRequest(mergedRequest);
                } else {
                    // If no existing request, use update data
                    updated.setAgentRequest(dataUpdate.getAgentRequest());
                }
            } else {
                // If no update request, use existing data
                updated.setAgentRequest(existingData.getAgentRequest());
            }

            logger.debug("Updated agent data for PBX extension: {}", updated.getPbxExtn());
            return updated;
        } catch (Exception e) {
            logger.error("Error updating agent data: {}", e.getMessage(), e);
            // If anything goes wrong, return the original update data
            return dataUpdate;
        }
    }

    /**
     * Helper method to determine if a field should be updated
     * Returns true if the update value is not null and different from the existing value
     */
    private boolean shouldUpdate(String existingValue, String updateValue) {
        // Only update if:
        // 1. Update value is not null
        // 2. Update value is different from existing value
        return updateValue != null && !updateValue.equals(existingValue);
    }

    /**
     * Helper method to determine if a list should be updated
     * Returns true if the update list is not null and different from the existing list
     */

    private boolean shouldUpdateSet(Set<String> existingSet, Set<String> updateSet) {
        // Only update if:
        // 1. Update set is not null
        // 2. Update set is different from existing set
        if (updateSet == null) {
            return false;
        }

        if (existingSet == null) {
            return true;
        }

        // Check if sets have different sizes
        if (existingSet.size() != updateSet.size()) {
            return true;
        }

        // Check if sets have different content
        return !existingSet.equals(updateSet);
    }

    private <T> boolean shouldUpdateList(List<T> existingList, List<T> updateList) {
        // Only update if:
        // 1. Update list is not null
        // 2. Update list is different from existing list
        if (updateList == null) {
            return false;
        }

        if (existingList == null) {
            return true;
        }

        // Check if lists have different sizes
        if (existingList.size() != updateList.size()) {
            return true;
        }

        // Check if lists have different content
        return !existingList.equals(updateList);
    }


    /**
     * Helper method to add or update a user in the list
     * This method handles all fields of the user object
     */
//    private void addOrUpdateUserInList(AgentDetailDTO user, boolean isUpdate) {
//        try {
//            // Get the current list size
//            Long size = redisTemplate.opsForList().size(USER_LIST_KEY);
//
//
//            if (size == null || size == 0) {
//                // If list is empty, just add the user
//                redisTemplate.opsForList().rightPush(USER_LIST_KEY, user);
//                logger.info("Added new user to empty list: {}", user.getPbxExtn());
//                return;
//            }
//
//            // Get all users from the list
//            List<Object> objects = redisTemplate.opsForList().range(USER_LIST_KEY, 0, -1);
//            if (objects == null) {
//                // If we can't get the list, just add the user
//                redisTemplate.opsForList().rightPush(USER_LIST_KEY, user);
//                logger.info("Added new user to list (couldn't retrieve existing list): {}", user.getPbxExtn());
//                return;
//            }
//
//            // Find if the user already exists in the list
//            boolean found = false;
//            for (int i = 0; i < objects.size(); i++) {
//                Object obj = objects.get(i);
//                if (obj instanceof AgentDetailDTO) {
//                    AgentDetailDTO existingUser = (AgentDetailDTO) obj;
//                    if (existingUser.getPbxExtn() != null &&
//                            existingUser.getPbxExtn().equals(user.getPbxExtn())) {
//                        // Found the user, update all fields
//                        redisTemplate.opsForList().set(USER_LIST_KEY, i, user);
//                        found = true;
//                        logger.info("Updated user in list at position {}: {}", i, user.getPbxExtn());
//                        break;
//                    }
//                }
//            }
//
//            // If not found and we're doing an update, something is wrong with our list
//            if (!found && isUpdate) {
//                logger.warn("User {} was supposed to be updated in list but wasn't found. Adding to list.",
//                        user.getPbxExtn());
//                redisTemplate.opsForList().rightPush(USER_LIST_KEY, user);
//            }
//            // If not found and we're adding a new user
//            else if (!found) {
//                redisTemplate.opsForList().rightPush(USER_LIST_KEY, user);
//                logger.info("Added new user to list: {}", user.getPbxExtn());
//            }
//        } catch (Exception e) {
//            logger.error("Error adding/updating user in list: {}", e.getMessage(), e);
//            // Don't throw, just log, as this is a helper method
//        }
//    }
    private void addOrUpdateUserInList(AgentDetailDTO user, boolean isUpdate) {
        try {

            ObjectMapper objectMapper = new ObjectMapper();
            String userJson = objectMapper.writeValueAsString(user);
            String userKey = user.getPbxExtn();
            String tenantId = null;

            if (user != null) {
                if (user.getAgentRequest() != null && user.getAgentRequest().getTenantId() != null) {
                    tenantId = user.getAgentRequest().getTenantId();
                    logger.debug("✅ Tenant ID from AgentRequest: {}", tenantId);
                } else if (user.getTenantId() != null) {
                    tenantId = user.getTenantId();
                    logger.debug("ℹ️ Fallback Tenant ID from User: {}", tenantId);
                } else {
                    logger.warn("⚠️ Both AgentRequest.tenantId and User.tenantId are null.");
                }
            } else {
                logger.warn("⚠️ User object is null.");
            }


            logger.info("Storing user in Redis hash as JSON: {}", userJson);

            // Store the JSON representation in the hash
            redisTemplate.opsForHash().put(USER_LIST_KEY + "_" + tenantId, userKey, userJson);
            redisTemplate.expire(USER_LIST_KEY + "_" + tenantId, getDurationUntilMidnight());

            if (isUpdate) {
                logger.info("Updated user in hash with key: {}", userKey);
            } else {
                logger.info("Added new user to hash with key: {}", userKey);
            }

        } catch (JsonProcessingException e) {
            logger.error("Error serializing user to JSON: {}", e.getMessage());
        } catch (Exception e) {
            logger.error("Error adding/updating user in hash: {}", e.getMessage());
        }
    }


    /**
     * Get all users from the list
     */
    public List<AgentDetailDTO> getAllUsers() {
        try {
            // Get all entries from the hash
            Map<Object, Object> userMap = redisTemplate.opsForHash().entries(USER_LIST_KEY);

            if (userMap == null || userMap.isEmpty()) {
                return new ArrayList<>();
            }

            List<AgentDetailDTO> users = new ArrayList<>();
            ObjectMapper objectMapper = new ObjectMapper();

            // Convert each JSON string back to AgentDetailDTO
            for (Object value : userMap.values()) {
                if (value instanceof String) {
                    try {
                        AgentDetailDTO user = objectMapper.readValue((String) value, AgentDetailDTO.class);
                        users.add(user);
                    } catch (JsonProcessingException e) {
                        logger.error("Error deserializing user from JSON: {}", e.getMessage(), e);
                    }
                }
            }

            return users;
        } catch (Exception e) {
            logger.error("Error retrieving all users: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }


    public List<AgentDetailDTO> getAllUsers(String tenantId) {
        try {
            // Get all entries from the hash
            Map<Object, Object> userMap = redisTemplate.opsForHash().entries(USER_LIST_KEY + "_" + tenantId);

            if (userMap == null || userMap.isEmpty()) {
                return new ArrayList<>();
            }

            List<AgentDetailDTO> users = new ArrayList<>();
            ObjectMapper objectMapper = new ObjectMapper();

            // Convert each JSON string back to AgentDetailDTO
            for (Object value : userMap.values()) {
                if (value instanceof String) {
                    try {
                        AgentDetailDTO user = objectMapper.readValue((String) value, AgentDetailDTO.class);
                        users.add(user);
                    } catch (JsonProcessingException e) {
                        logger.error("Error deserializing user from JSON: {}", e.getMessage(), e);
                    }
                }
            }

            return users;
        } catch (Exception e) {
            logger.error("Error retrieving all users: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }


//    public List<AgentDetailDTO> getAllUsers() {
//        try {
//            Long size = redisTemplate.opsForList().size(USER_LIST_KEY);
//            if (size == null || size == 0) {
//                return new ArrayList<>();
//            }
//
//            List<Object> objects = redisTemplate.opsForList().range(USER_LIST_KEY, 0, -1);
//            if (objects == null) {
//                return new ArrayList<>();
//            }
//
//            List<AgentDetailDTO> users = new ArrayList<>();
//            for (Object obj : objects) {
//                if (obj instanceof AgentDetailDTO) {
//                    users.add((AgentDetailDTO) obj);
//                }
//            }
//
//            return users;
//        } catch (Exception e) {
//            logger.error("Error retrieving all users: {}", e.getMessage(), e);
//            return new ArrayList<>();
//        }
//    }

    /**
     * Delete a user and remove from list
     */
    public String deleteUser(String pbxExtn) {
        try {
            if (pbxExtn == null || pbxExtn.trim().isEmpty()) {
                return "Error: PBX extension cannot be empty";
            }
            String key = USER_KEY + pbxExtn;
            AgentDetailDTO user = (AgentDetailDTO) redisTemplate.opsForHash().get(key, pbxExtn);
            if (user == null) {
                return "Error: User with PBX extension " + pbxExtn + " not found";
            }

            Long deleted = redisTemplate.opsForHash().delete(key, pbxExtn);

            removeUserFromList(pbxExtn, user.getAgentRequest().getTenantId());

            if (deleted != null && deleted > 0) {
                return "Success: User with PBX extension " + pbxExtn + " deleted successfully";
            } else {
                return "Error: Failed to delete user with PBX extension " + pbxExtn;
            }
        } catch (Exception e) {
            logger.error("Error deleting user with PBX extension {}: {}", pbxExtn, e.getMessage(), e);
            return "Error: Failed to delete user - " + e.getMessage();
        }
    }

    /**
     * Remove a user from the hash
     */
    private void removeUserFromList(String pbxExtn, String tenantId) {
        try {
            // Delete the entry from the hash
            redisTemplate.opsForHash().delete(USER_LIST_KEY + "_" + tenantId, pbxExtn);
            logger.info("Removed user from hash: {}", pbxExtn);
        } catch (Exception e) {
            logger.error("Error removing user from hash: {}", e.getMessage(), e);
        }
    }

    /**
     * Get a user by PBX extension
     */
    public AgentDetailDTO getUserByPbxExt(String pbxExtn) {
        try {
            String key = USER_KEY + pbxExtn;
            return (AgentDetailDTO) redisTemplate.opsForHash().get(key, pbxExtn);
        } catch (Exception e) {
            logger.error("Error getting user by PBX extension {}: {}", pbxExtn, e.getMessage(), e);
            return null;
        }
    }


    @Override

    public boolean checkIsAlreadythere(String key) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            logger.error("Error checking Redis key existence: " + e.getMessage(), e);
            return false;
        }
    }

    @Override
    public AgentDetailDTO retrieveAgentRedis(String redisKey) {
        try {
            if (!checkIsAlreadythere(redisKey)) {
                logger.warn("Redis key not found: {}", redisKey);
                return null;
            }
            AgentDetailDTO agentData = (AgentDetailDTO) redisTemplate.opsForHash().entries(redisKey);
            logger.info("Successfully retrieved agent details from Redis for key: {}", redisKey);
            return agentData;
        } catch (Exception e) {
            logger.error("Error retrieving agent details from Redis for key {}: {}", redisKey, e.getMessage(), e);
            return null;
        }
    }


    public boolean updateRedisKey(String key, AgentRequest agentRequest) {
        try {
            String redisKey = USER_KEY + agentRequest.getPbxExt();
//            AgentDetailDTO existing = (AgentDetailDTO) redisTemplate.opsForValue().get(redisKey);
            AgentDetailDTO existing = null;
            try {
                // 1. Check the key type from Redis
                DataType keyType = redisTemplate.getConnectionFactory()
                        .getConnection()
                        .type(redisKey.getBytes());

                logger.debug("Redis key type for {}: {}", redisKey, keyType);

                // 2. Based on type, choose the correct way to retrieve data
                switch (keyType.code()) {
                    case "hash":
                        Object hashValue = redisTemplate.opsForHash().get(redisKey, agentRequest.getPbxExt());
                        if (hashValue instanceof AgentDetailDTO) {
                            existing = (AgentDetailDTO) hashValue;
                        }
                        break;

                    case "string":
                        Object stringValue = redisTemplate.opsForValue().get(redisKey);
                        if (stringValue instanceof AgentDetailDTO) {
                            existing = (AgentDetailDTO) stringValue;
                        }
                        break;

                    case "none":
                        logger.warn("Redis key {} does not exist", redisKey);
                        break;

                    default:
                        logger.warn("Unsupported Redis type '{}' for key: {}", keyType.code(), redisKey);
                }

            } catch (Exception e) {
                logger.error("Redis access failed for key: {}, field: {}", redisKey, agentRequest.getPbxExt(), e);
                return false;
            }


            if (existing == null) {
                return false;
            }


            String action = agentRequest.getAction();
            if (action != null) {
                if ("login".equalsIgnoreCase(action)) {

                    logger.info("Agent {} logged in to queue: {} at {} ", agentRequest.getPbxExt(), agentRequest.getSkillSet(), LocalDateTime.now().toString());
//                    existing.getAgentRequest().setAgentQueueLogin(LocalDateTime.now().toString());
                    existing.setAgentQueueLogin(LocalDateTime.now().toString());
                } else if ("logout".equalsIgnoreCase(action)) {
                    logger.info("Agent {} logged out to queue: {} at {} ", agentRequest.getPbxExt(), agentRequest.getSkillSet(), LocalDateTime.now().toString());
//                    existing.getAgentRequest().setAgentQueueLogout(LocalDateTime.now().toString());
                    existing.setAgentQueueLogout(LocalDateTime.now().toString());
                }
            } else {
                logger.warn("Agent action is null.");
            }

            if (agentRequest.getCampaignId() != null && !agentRequest.getCampaignId().isEmpty()) {
                logger.info("Agent logged in the campaign {}", agentRequest.getCampaignId(), agentRequest.getPbxExt());
                existing.setCampaignLogin(agentRequest.getCampaignId());
            }

            if (agentRequest.getAction().equals("unpause") && agentRequest.getCurrStatus().equalsIgnoreCase("Ready")) {
                existing.setAvailable(true);
            } else {
                existing.setAvailable(false);
            }

            if (agentRequest.getCurrStatus() == null || agentRequest.getCurrStatus().isEmpty() || agentRequest.equals("null")) {
                existing.setAvailable(false);
                agentRequest.setCurrStatus("Not Ready");
                agentRequest.setPrevAgentStatus("Not Ready");
            }
            if (agentRequest.getCurrStatus().equalsIgnoreCase("Busy") || agentRequest.getCurrStatus().equalsIgnoreCase("OnCall")) {
                existing.setAvailable(false);
                existing.getAgentCallData().setOnCall(true);
                existing.getAgentCallData().setLast_call_start_time(LocalDateTime.now().toString());
            }
            if (agentRequest.getCurrStatus().equalsIgnoreCase("Ready") && agentRequest.getPrevAgentStatus().equalsIgnoreCase("ACW")) {
//                existing.setAvailable(true);
//                existing.getAgentCallData().setOnCall(false);
//                existing.getAgentCallData().setLast_call_end_time(LocalDateTime.now().toString());
                if (existing != null && existing.getAgentCallData() != null) {
                    AgentCallData existingCallData = existing.getAgentCallData();

                    boolean wasOnCall = existingCallData.isOnCall();
                    String prevEndTimeStr = existingCallData.getLast_call_end_time();
                    String newEndTimeStr = LocalDateTime.now().toString();

                    // Update basic states
                    existing.setAvailable(true);
                    existingCallData.setOnCall(false);
                    existingCallData.setLast_call_end_time(newEndTimeStr);

                    // Increment or reset total_completed based on date change
                    if (wasOnCall && isNewerTime(prevEndTimeStr, newEndTimeStr)) {
                        LocalDate prevDate = parseDateOnly(prevEndTimeStr);
                        LocalDate newDate = LocalDate.now();

                        if (prevDate != null) {
                            if (prevDate.equals(newDate)) {
                                logger.info("📞 Same day repeat call detected. Incrementing total completed count.");
                                existingCallData.setTotal_completed(existingCallData.getTotal_completed() + 1);
                            } else {
                                logger.info("🗓️ New day detected. Resetting total completed count to 1.");
                                existingCallData.setTotal_completed(1);
                            }
                        } else {
                            logger.warn("⚠️ Failed to parse previous date '{}'. Defaulting total completed to 1.", prevEndTimeStr);
                            existingCallData.setTotal_completed(1);
                        }
                    }

                }
            }

            if (agentRequest.getAction().equalsIgnoreCase("logout") && (agentRequest.getCampaignId() != null)) {
                logger.info("Agent {} logged out to queue: {} at {} ", agentRequest.getPbxExt(), agentRequest.getSkillSet(), LocalDateTime.now().toString());
                existing.setAgentQueueLogout(LocalDateTime.now().toString());
                if (existing.getCampaignLoginIn() != null) {
                    existing.getCampaignLoginIn().remove(agentRequest.getCampaignId());
                }
                existing.setCampaignLogin("N/A");
                if (existing.getCampaignLoginOut() != null) {
                    if (!existing.getCampaignLoginOut().contains(agentRequest.getCampaignId())) {
                        logger.info("Adding campaign ID {} to logout list for agent {}",
                                agentRequest.getCampaignId(), agentRequest.getPbxExt());
                        existing.getCampaignLoginOut().add(agentRequest.getCampaignId());
                    } else {
                        logger.debug("Campaign ID {} already exists in logout list for agent {}",
                                agentRequest.getCampaignId(), agentRequest.getPbxExt());
                    }
                }
            }
            if (agentRequest.getAction().equalsIgnoreCase("login") && (agentRequest.getCampaignId() != null)) {
                logger.info("Agent {} logged in to queue: {} at {} ", agentRequest.getPbxExt(), agentRequest.getSkillSet(), LocalDateTime.now().toString());
                existing.setAgentQueueLogin(LocalDateTime.now().toString());
                if (existing.getCampaignLoginOut() != null && existing.getCampaignLoginOut().contains(agentRequest.getCampaignId())) {
                    existing.getCampaignLoginOut().remove(agentRequest.getCampaignId());
                }
                existing.setCampaignLogin(agentRequest.getCampaignId());
                if (existing.getCampaignLoginIn() != null) {
                    // Check if the campaign ID is already in the list
                    if (!existing.getCampaignLoginIn().contains(agentRequest.getCampaignId())) {
                        logger.info("Adding campaign ID {} to login list for agent {}",
                                agentRequest.getCampaignId(), agentRequest.getPbxExt());
                        existing.getCampaignLoginIn().add(agentRequest.getCampaignId());
                    } else {
                        logger.debug("Campaign ID {} already exists in login list for agent {}",
                                agentRequest.getCampaignId(), agentRequest.getPbxExt());
                    }
                }
            }
            if ((agentRequest.getCampaignId() == null || agentRequest.getCampaignId().isEmpty()) && (agentRequest.getSkillSet() == null)) {
                logger.info("Campaign Id and Skillset is null or empty");
            } else {

                logger.info("Updating on the skillset agent available...");
                try {
                    updateOnSkillset(agentRequest);
                } catch (Exception e) {
                    logger.error("Error updating on the skillset agent available...");
                }
            }
            existing.setAgentRequest(agentRequest);
            existing.setTenantId(agentRequest.getTenantId());

            // in 24 hours and not null if agentDetailDTO.getAgentRequest().getType is indonud no need check the time and if outbound check quue login time

            if (isValidAgent(existing)) {
                try {
                    logger.info("Add the agent value in list...");
                    addOrUpdateUserInList(existing, true);
                    logger.info("Started created agent data as list on redis : " + existing.getPbxExtn() + " , to time : " + LocalDateTime.now());
                    logger.info("Updated agent data on redis  as list on time : " + LocalDateTime.now());
                    logger.info("Existing value : " + existing.toJson());
                } catch (Exception e) {
                    logger.warn("User created but failed to add to user list: {}", e.getMessage());
                    return false;
                }
            } else {
                logger.warn("⚠️ Agent not added to user list - Invalid queue login or type: {}", existing.getPbxExtn());
            }


            redisTemplate.opsForValue().set(redisKey, existing); // BAD if you want a hash later
            return true;
        } catch (Exception e) {
            logger.error("Error getting Redis key: " + e.getMessage(), e);
            return false;
        }
    }


    private final ExecutorService agentExec = Executors.newFixedThreadPool(4); // or inject

    public CompletableFuture<Boolean> addAgentToRedisAsync(AgentDetailDTO existing) {
        // Validate up front; no thread hop if it's already invalid
        if (!isValidAgent(existing)) {
            logger.warn("⚠️ Agent not added to user list - Invalid queue login or type: {}", existing.getPbxExtn());
            return CompletableFuture.completedFuture(false);
        }

        return CompletableFuture.supplyAsync(() -> {
                    try {
                        logger.info("Add the agent value in list...");
                        addOrUpdateUserInList(existing, true);

                        LocalDateTime now = LocalDateTime.now();
                        logger.info("Started created agent data as list on redis : {} , time: {}", existing.getPbxExtn(), now);
                        logger.info("Updated agent data on redis as list, time: {}", now);
                        logger.info("Existing value : {}", existing.toJson());

                        return true;
                    } catch (Exception e) {
                        logger.warn("User created but failed to add to user list: {}", e.getMessage(), e);
                        return false;
                    }
                }, agentExec)
                .orTimeout(5, TimeUnit.SECONDS) // optional: fail fast
                .whenComplete((ok, ex) -> {
                    if (ex != null) {
                        logger.error("Async addAgentToRedis failed for {}: {}", existing.getPbxExtn(), ex.toString(), ex);
                    } else if (Boolean.TRUE.equals(ok)) {
                        logger.info("✅ addAgentToRedisAsync completed for {}", existing.getPbxExtn());
                    } else {
                        logger.info("❌ addAgentToRedisAsync returned false for {}", existing.getPbxExtn());
                    }
                });
    }


    private boolean isNewerTime(String oldTime, String newTime) {
        try {
            if (oldTime == null || newTime == null) return false;
            return LocalDateTime.parse(newTime).isAfter(LocalDateTime.parse(oldTime));
        } catch (Exception e) {
            return false;
        }
    }

    private LocalDate parseDateOnly(String timestamp) {
        try {
            return LocalDateTime.parse(timestamp).toLocalDate();
        } catch (Exception e) {
            return null;
        }
    }


//

//    public void updateQueueMetrics(String queueName, String fromStatus) {
//        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
//        Boolean keyExists = redisTemplate.hasKey(queueName);
//        if (Boolean.TRUE.equals(keyExists)) {
//            try {
//                QueueMetrics queueMetrics = (QueueMetrics) valueOps.get(queueName);
//
//                if (queueMetrics != null) {
//                    QueueMetrics combinedMetrics =   (QueueMetrics) valueOps.get(queueMetrics.getSkillsetName());
//                    assert combinedMetrics != null;
//                    combinedMetrics.setQueueName(mergeQueueNames(combinedMetrics.getQueueName(), queueMetrics.getQueueName()));
//                    switch (fromStatus.toUpperCase()) {
//                        case "CUSTOMER" -> {
//                            queueMetrics.setTotalCallonQueue(queueMetrics.getTotalCallonQueue() + 1);
//                            queueMetrics.setOfferedCall(queueMetrics.getOfferedCall() + 1);
//                            queueMetrics.setWaitingCall(queueMetrics.getWaitingCall() + 1);
//
//                            combinedMetrics.setTotalCallonQueue(combinedMetrics.getTotalCallonQueue() + 1);
//                            combinedMetrics.setOfferedCall(combinedMetrics.getOfferedCall() + 1);
//                            combinedMetrics.setWaitingCall(combinedMetrics.getWaitingCall() + 1);
//                        }
//                        case "AGENT" -> {
//                            queueMetrics.setTotalCallonQueue(Math.max(queueMetrics.getTotalCallonQueue() - 1, 0));
//                            queueMetrics.setAnsweredCall(queueMetrics.getAnsweredCall() + 1);
//                            queueMetrics.setWaitingCall(Math.max(queueMetrics.getWaitingCall() - 1, 0));
//
//                            combinedMetrics.setTotalCallonQueue(Math.max(combinedMetrics.getTotalCallonQueue() - 1, 0));
//                            combinedMetrics.setAnsweredCall(combinedMetrics.getAnsweredCall() + 1);
//                            combinedMetrics.setWaitingCall(Math.max(combinedMetrics.getWaitingCall() - 1, 0));
//                        }
//                        case "ABANDONED" -> {
//                            queueMetrics.setTotalCallonQueue(Math.max(queueMetrics.getTotalCallonQueue() - 1, 0));
//                            queueMetrics.setWaitingCall(Math.max(queueMetrics.getWaitingCall() - 1, 0));
//                            queueMetrics.setAgentOnabonded(queueMetrics.getAgentOnabonded() + 1);
//
//                            combinedMetrics.setTotalCallonQueue(Math.max(combinedMetrics.getTotalCallonQueue() - 1, 0));
//                            combinedMetrics.setWaitingCall(Math.max(combinedMetrics.getWaitingCall() - 1, 0));
//                            combinedMetrics.setAgentOnabonded(combinedMetrics.getAgentOnabonded() + 1);
//
//                        }
//                        default -> logger.warn("Unknown fromStatus '{}'", fromStatus);
//                    }
//
//                    valueOps.set(queueName, queueMetrics);
//                    logger.info("Successfully updated queue metrics for queue: {}", queueName);
//                    valueOps.set(combinedMetrics.getSkillsetName(), combinedMetrics);
//                    logger.info("Successfully updated combined queue metrics for queue: {}", combinedMetrics.getSkillsetName());
//                }
//            } catch (Exception e) {
//                logger.error("Error updating queue metrics for queue {}: {}", queueName, e.getMessage(), e);
//            }finally {
//                pushData();
//                logger.info("Successfully pushData queue metrics for queue on socket: {}", queueName);
//            }
//        }
//    }

    private String getRedisKey(String queueName) {
        return queueName + "_" + LocalDate.now(); // e.g., support_2025-07-22
    }



    public String buildSkillsetTenantKey(String skillset, String tenantId) {
        logger.info("➡️ Building skillset-tenant key for skillset='{}', tenantId='{}'", skillset, tenantId);

        // Handle null or empty skillset
        if (skillset == null || skillset.trim().isEmpty()) {
            logger.warn("⚠️ Skillset is null or empty. Defaulting to 'skillset_null'");
            return "null";
        }

        skillset = skillset.trim();

        // If skillset contains multiple underscores, keep only first and second part
        if (skillset.contains("_")) {
            String[] parts = skillset.split("_");

            if (parts.length >= 2) {
                // Only use first two parts
                skillset = parts[0] + "_" + parts[1];
                logger.debug("🔄 Normalized skillset to first two parts: {}", skillset);
                return skillset; // Already has tenant info
            } else if (parts.length == 1) {
                skillset = parts[0];
            }
        }

        // Append tenantId if not null
        if (tenantId != null && !tenantId.trim().isEmpty()) {
            String result = skillset + "_" + tenantId;
            logger.info("✅ Appending tenantId: '{}'", result);
            return result;
        }

        // Fallback
        logger.warn("⚠️ TenantId is null or empty. Returning skillset: '{}'", skillset);
        return skillset;
    }

    public void updateQueueMetrics(String queueName, String fromStatus, String skillsetName, String waitCount, String tenantId) throws Exception {

        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();

        logger.info("Updating Queue Metrics {} and status {} and skillset {} and waitCount  {} ", queueName, fromStatus, skillsetName, waitCount);


        addSkillsetIfNotExists(skillsetName, tenantId);
        skillsetName =buildSkillsetTenantKey(skillsetName, tenantId);
        if (!Boolean.TRUE.equals(redisTemplate.hasKey(queueName))) {
            logger.info("Queue key '{}' does not exist in Redis", queueName);
            QueueMetrics queueMetrics = new QueueMetrics();

            queueMetrics.setQueueName(queueName);
            queueMetrics.setTenantId(tenantId);
            queueMetrics.setSkillsetName(skillsetName);

            if (queueName != null && queueName.contains("InBound")) {
                queueMetrics.setSkillsetName("Inbound");

                valueOps.set("Inbound_" + tenantId, queueMetrics, getDurationUntilMidnight());
            }
                queueMetrics.setSkillsetName(skillsetName);
                valueOps.set(skillsetName, queueMetrics, getDurationUntilMidnight());

            valueOps.set(queueName, queueMetrics, getDurationUntilMidnight());
        }

        QueueMetrics queueMetrics = null;
        try {
            queueMetrics = (QueueMetrics) valueOps.get(queueName);
            if (queueMetrics == null) {
                logger.warn("QueueMetrics is null for queue '{}'", queueName);
                return;
            }

            QueueMetrics combinedMetrics = (QueueMetrics) valueOps.get(skillsetName);
            if (combinedMetrics == null) {
                combinedMetrics = new QueueMetrics();
                logger.info("ℹ️ Creating new QueueMetrics for skillsetName='{}'", skillsetName);
                return;
            }

            int waitingCallCount = (waitCount != null && !waitCount.trim().isEmpty())
                    ? Integer.parseInt(waitCount.trim())
                    : 0;

            combinedMetrics.setWaitingCall(waitingCallCount);
            queueMetrics.setWaitingCall(waitingCallCount);


            // Avoid duplicate merge of queue names
            if (!combinedMetrics.getQueueName().contains(queueMetrics.getQueueName())) {
                logger.info("Merging queue names new '{}' and existing {} ", queueMetrics.getQueueName(), combinedMetrics.getQueueName());
                combinedMetrics.setQueueName(mergeQueueNames(combinedMetrics.getQueueName(), queueMetrics.getQueueName()));
            }

            if (fromStatus == null || fromStatus.isBlank()) {
                return;
            }

            switch (fromStatus.toUpperCase()) {
                case "CUSTOMER" -> {
                    increment(queueMetrics::getTotalCallonQueue, queueMetrics::setTotalCallonQueue, "TotalCallonQueue", "Queue");
                    increment(queueMetrics::getOfferedCall, queueMetrics::setOfferedCall, "OfferedCall", "Queue");
                    logger.info("combined metrics offered :"+ queueMetrics.getOfferedCall());
                    increment(combinedMetrics::getTotalCallonQueue, combinedMetrics::setTotalCallonQueue, "TotalCallonQueue", "Combined");
                    increment(combinedMetrics::getOfferedCall, combinedMetrics::setOfferedCall, "OfferedCall", "Combined");
                    logger.info("After combined metrics offered :"+ combinedMetrics.getOfferedCall());
                }
                case "AGENT" -> {
                    increment(queueMetrics::getAnsweredCall, queueMetrics::setAnsweredCall, "AnsweredCall", "Queue");
                    increment(combinedMetrics::getAnsweredCall, combinedMetrics::setAnsweredCall, "AnsweredCall", "Combined");
                }
                case "ABANDONED" -> {
                    increment(queueMetrics::getAgentOnabonded, queueMetrics::setAgentOnabonded, "AgentOnabonded", "Queue");
                    increment(combinedMetrics::getAgentOnabonded, combinedMetrics::setAgentOnabonded, "AgentOnabonded", "Combined");
                }
                default -> {
                    logger.info("⚠️ Unknown fromStatus '{}'", fromStatus);
                }
            }


            queueMetrics.setTenantId(tenantId);
            combinedMetrics.setTenantId(tenantId);
            valueOps.set(queueName, queueMetrics, getDurationUntilMidnight());
            if (queueName != null && queueName.contains("InBound")) {
                valueOps.set("Inbound_" + tenantId, combinedMetrics, getDurationUntilMidnight());
            } else {
                valueOps.set(skillsetName, combinedMetrics, getDurationUntilMidnight());
            }


            logger.info("Updated metrics for queue: {}, skillset: {}", queueName, skillsetName);

        } catch (Exception e) {
            logger.error("Error updating queue metrics for queue '{}': {}", queueName, e.getMessage(), e);
        } finally {
            pushDataForSkillset(skillsetName, queueMetrics.getTenantId());
            logger.info("Pushed updated queue metrics to socket for queue '{}'", queueName);
        }
    }


    private void increment(Supplier<Integer> getter, Consumer<Integer> setter, String label, String context) {
        int previous = getter.get() != null ? getter.get() : 0;
        int current = previous + 1;
        setter.accept(current);
        logger.info("🔢 [{}] [{}] - Previous: {}, Incremented: {}, Total: {}", context, label, previous, 1, current);
    }

    private void decrement(Supplier<Integer> getter, Consumer<Integer> setter) {
        setter.accept(Math.max(getter.get() - 1, 0));
    }


    @Override
    public AgentDetailDTO getUserDetail(String device) {
        String redisKey = USER_KEY + device;
//            AgentDetailDTO existing = (AgentDetailDTO) redisTemplate.opsForValue().get(redisKey);
        AgentDetailDTO existing = null;
        try {
            // 1. Check the key type from Redis
            DataType keyType = redisTemplate.getConnectionFactory()
                    .getConnection()
                    .type(redisKey.getBytes());

            logger.debug("Redis key type for {}: {}", redisKey, keyType);

            // 2. Based on type, choose the correct way to retrieve data
            switch (keyType.code()) {
                case "hash":
                    Object hashValue = redisTemplate.opsForHash().get(redisKey, device);
                    if (hashValue instanceof AgentDetailDTO) {
                        existing = (AgentDetailDTO) hashValue;
                        return existing;
                    }
                    break;

                case "string":
                    Object stringValue = redisTemplate.opsForValue().get(redisKey);
                    if (stringValue instanceof AgentDetailDTO) {
                        existing = (AgentDetailDTO) stringValue;
                        return existing;
                    }
                    break;

                case "none":
                    logger.warn("Redis key {} does not exist", redisKey);
                    break;

                default:
                    logger.warn("Unsupported Redis type '{}' for key: {}", keyType.code(), redisKey);
            }
            return existing;
        } catch (Exception e) {
            logger.error("Redis access failed for key: {}, field: {}", redisKey, device, e);
            return null;
        }
    }

//    @Override
//    public String updateAgentStatusasOffline(String device) {
//        AgentDetailDTO agentDetailDTO = getUserDetail(device);
//        String ext = agentDetailDTO.getPbxExtn();
//        String skillSet = agentDetailDTO.getAgentRequest().getSkillSet();
//        String campaignId = agentDetailDTO.getCampaignLogin();
//        String type = agentDetailDTO.getAgentRequest().getType();
//
//        String queueName = null;
//        if (campaignId.charAt(0) == 'C') {
//            queueName = getQueueName("Voice_" + campaignId, type, skillSet, "");
//        } else {
//            queueName = getQueueName("Voice",type, skillSet, "");
//        }
//        updateOnQueue(queueName,skillSet,device);
//        agentDetailDTO.setAvailable(false);
//        agentDetailDTO.getAgentRequest().setCurrStatus("Offline");
//        agentDetailDTO.getAgentCallData().setOnCall(false);
//        updateAgentList(agentDetailDTO);
//    }

    @Override
    public String updateAgentStatusasOffline(String device) {
        if (device == null && device.equalsIgnoreCase("null")) {
            logger.warn("Device is null");
            return "Device is null";
        }

        AgentDetailDTO agentDetailDTO = null;
        try {
            agentDetailDTO = getUserDetail(device);
        } catch (Exception e) {
            logger.error("Failed to get user detail for device {}: {}", device, e.getMessage(), e);
            return "Failed to retrieve agent details";
        }

//        String ext = null;
        String skillSet = null;
        String campaignId = null;
        String type = null;

        try {
//            ext = agentDetailDTO.getPbxExtn();
            skillSet = agentDetailDTO.getAgentRequest().getSkillSet();
            campaignId = agentDetailDTO.getCampaignLogin();
            type = agentDetailDTO.getAgentRequest().getType();
        } catch (Exception e) {
            logger.error("Error extracting agent properties for device {}: {}", device, e.getMessage(), e);
            return "Failed to extract agent data";
        }

        String queueName = null;
        String tenantId = agentDetailDTO != null && agentDetailDTO.getAgentRequest() != null && agentDetailDTO.getAgentRequest().getTenantId() != null && !agentDetailDTO.getAgentRequest().getTenantId().trim().isEmpty()
                ? agentDetailDTO.getAgentRequest().getTenantId().trim()
                : (agentDetailDTO != null && agentDetailDTO.getTenantId() != null && !agentDetailDTO.getTenantId().trim().isEmpty()
                ? agentDetailDTO.getTenantId().trim()
                : null);

        try {
            if (campaignId.charAt(0) == 'C') {
                queueName = getQueueName("Voice_" + campaignId, type, skillSet, tenantId);
            } else {
                queueName = getQueueName("Voice", type, skillSet, tenantId);
            }
        } catch (Exception e) {
            logger.error("Failed to get queue name for device {}: {}", device, e.getMessage(), e);
            return "Failed to get queue name";
        }


        try {
            updateOnQueue(queueName, skillSet, device, tenantId);
        } catch (Exception e) {
            logger.error("Failed to update agent on queue {}: {}", queueName, e.getMessage(), e);
        }

        try {
            agentDetailDTO.setAvailable(false);
            agentDetailDTO.getAgentRequest().setCurrStatus("Offline");
            agentDetailDTO.getAgentCallData().setOnCall(false);
        } catch (Exception e) {
            logger.error("Failed to update agent state flags for device {}: {}", device, e.getMessage(), e);
        }

        addSkillsetIfNotExists(agentDetailDTO.getAgentRequest().getSkillSet(), tenantId);
        try {
            updateAgentList(agentDetailDTO);
        } catch (Exception e) {
            logger.error("Failed to update agent list for device {}: {}", device, e.getMessage(), e);
            return "Failed to update agent list";
        }
        try {
            pushDataForSkillset(agentDetailDTO.getAgentRequest().getSkillSet(), tenantId);
        } catch (Exception e) {
            logger.error("Failed to pushData for device {}: {}", device, e.getMessage(), e);
        }
        return "Agent status set to offline successfully";
    }

    @Override
    public String cleanSkillset() {
        logger.info("Not Available Agent ");
        cleanOrReset();
        logger.info("On Skillset refresh ");
        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
        Set<String> setofQueues = (Set<String>) valueOps.get("skillsets");

        if (setofQueues == null) {
            logger.warn("No skillsets found in Redis under key 'skillsets'");
            return "NO SKILLSETS FOUND";
        }

        // Add new predefined queues


        for (String queue : setofQueues) {
            try {
                QueueMetrics queueMetrics = (QueueMetrics) valueOps.get(queue);

                if (queueMetrics == null) {
                    logger.warn("QueueMetrics is null for queue: {}", queue);
                    continue;
                }

                String queueName = queueMetrics.getQueueName();
                String skillsetName = queueMetrics.getSkillsetName();
                QueueMetrics refreshed = new QueueMetrics();
                refreshed.setQueueName(queueName);
                refreshed.setSkillsetName(skillsetName);
                valueOps.set(queue, refreshed, getDurationUntilMidnight());

                if (queueName != null && skillsetName != null) {
                    refreshQueue(queueName, skillsetName, valueOps);
                }
            } catch (Exception e) {
                logger.error("Failed to process queue {}: {}", queue, e.getMessage(), e);
                return "FAILURE";
            }
        }

        logger.info("Skillsets Got refresh at {} ", LocalDateTime.now().toString());
        return "SUCCESS";
    }


    private void refreshQueue(String queueName, String skillsetName, ValueOperations<String, Object> valueOps) {
        try {
            logger.info("refresh on the queue values {} ", queueName);
            if (queueName != null && !queueName.trim().isEmpty()) {
                String[] names = queueName.split(",");

                for (String name : names) {
                    name = name.trim(); // clean whitespace
                    if (name.isEmpty()) continue;

                    QueueMetrics existingMetrics = (QueueMetrics) valueOps.get(name);
                    QueueMetrics metrics = new QueueMetrics();
                    if (existingMetrics != null) {
                        logger.info("Existing queuename {} and name {} and skillset {} ", existingMetrics.getQueueName(), name, skillsetName);
                        metrics.setQueueName(existingMetrics.getQueueName()); // set correct queue name
                        metrics.setSkillsetName(skillsetName);
                        metrics.setTenantId(existingMetrics.getTenantId());
                        valueOps.set(name, metrics, getDurationUntilMidnight()); // save to Redis
                    }
                    logger.info("Refreshed queue: {}, skillset: {}", name, skillsetName);
                }
            }
        } catch (Exception e) {
            logger.error("Error refreshing queue for {}: {}", queueName, e.getMessage(), e);
        }
    }


    private void updateAgentList(AgentDetailDTO agentDetailDTO) {
        try {
            logger.info("Existing value on create : {}", agentDetailDTO.toJson());
            String redisKey = USER_KEY + agentDetailDTO.getPbxExtn();
            try {
                // 1. Get the key type from Redis
                DataType keyType = redisTemplate.getConnectionFactory()
                        .getConnection()
                        .type(redisKey.getBytes());

                logger.debug("Redis key type for {}: {}", redisKey, keyType);

                // 2. Put data based on type
                switch (keyType.code()) {
                    case "hash":
                        redisTemplate.opsForHash().put(
                                redisKey,
                                agentDetailDTO.getPbxExtn(),
                                agentDetailDTO
                        );
                        break;

                    case "string":
                        redisTemplate.opsForValue().set(
                                redisKey,
                                agentDetailDTO
                        );
                        break;

                    case "none":
                        logger.warn("Redis key {} does not exist. Defaulting to hash type for new entry.", redisKey);
                        redisTemplate.opsForHash().put(
                                redisKey,
                                agentDetailDTO.getPbxExtn(),
                                agentDetailDTO
                        );


                        break;

                    default:
                        logger.warn("Unsupported Redis type '{}' for key: {}", keyType.code(), redisKey);
                }

            } catch (Exception e) {
                logger.error("Redis put failed for key: {}, extn: {}", redisKey, agentDetailDTO.getPbxExtn(), e);
            }


            if (isValidAgent(agentDetailDTO)) { // in 24 hours and not null if agentDetailDTO.getAgentRequest().getType is indonud no need check the time and if outbound check quue login time
                try {
                    logger.info("Add the agent value in list...");
                    addOrUpdateUserInList(agentDetailDTO, true);
                    logger.info("Started created agent data as list on redis : " + agentDetailDTO.getPbxExtn() + " , to time : " + LocalDateTime.now());
                    logger.info("Updated agent data on redis  as list on time : " + LocalDateTime.now());
                } catch (Exception e) {
                    logger.warn("User created but failed to add to user list: {}", e.getMessage());
                }
            } else {
                logger.warn("⚠️ Agent not added to user list - Invalid queue login or type: {}", agentDetailDTO.getPbxExtn());
            }

        } catch (Exception e) {
            logger.error("Failed to update agent list for PBX ext [{}]: {}", agentDetailDTO.getPbxExtn(), e.getMessage(), e);
        }
    }


    private void updateOnQueue(String queueName, String skillSet, String device, String tenantId) {

        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();

        QueueMetrics queueMetrics = new QueueMetrics();
        addSkillsetIfNotExists(skillSet, tenantId);
        skillSet =buildSkillsetTenantKey(skillSet, tenantId);
        if (!Boolean.TRUE.equals(redisTemplate.hasKey(queueName))) {
            logger.info("Queue key '{}' does not exist in Redis", queueName);
            queueMetrics.setQueueName(queueName);
            if (queueName != null && queueName.contains("InBound")) {
                queueMetrics.setSkillsetName("Inbound");
                queueMetrics.setTenantId(tenantId);
                valueOps.set("Inbound", queueMetrics, getDurationUntilMidnight());
            } else {
                queueMetrics.setSkillsetName(skillSet);
                queueMetrics.setTenantId(tenantId);
                valueOps.set(skillSet, queueMetrics, getDurationUntilMidnight());
            }
            valueOps.set(queueName, queueMetrics, getDurationUntilMidnight());
        }
        try {
            queueMetrics = (QueueMetrics) valueOps.get(queueName);

            if (queueMetrics != null) {
                Set<String> availableAgents = Optional.ofNullable(queueMetrics.getAvailableAgents())
                        .orElseGet(HashSet::new);
                Set<String> onCallAgents = Optional.ofNullable(queueMetrics.getOnCallAgents())
                        .orElseGet(HashSet::new);
                Set<String> agentsQueue = Optional.ofNullable(queueMetrics.getAgentsOnQueue())
                        .orElseGet(HashSet::new);
                Set<String> agentPaused = Optional.ofNullable(queueMetrics.getPausedAgents())
                        .orElseGet(HashSet::new);
                Set<String> agentlogout = Optional.ofNullable(queueMetrics.getAgentlogoutNow())
                        .orElseGet(HashSet::new);
                Map<String, Set<String>> agentSets = Map.of(
                        "availableAgents", availableAgents,
                        "onCallAgents", onCallAgents,
                        "agentsQueue", agentsQueue,
                        "agentPaused", agentPaused,
                        "agentlogout", agentlogout
                );

                agentSets.forEach((name, set) -> {
                    if (set.contains(device)) {
                        set.remove(device);
                        logger.info("Removed '{}' from {}", device, name);
                    }
                });



                queueMetrics.setAvailableAgent(availableAgents.size());
                queueMetrics.setAgentOnCall(onCallAgents.size());
                queueMetrics.setAvailableAgents(availableAgents);
                queueMetrics.setAgentOnSkillset(agentsQueue.size());
                queueMetrics.setOnCallAgents(onCallAgents);
                queueMetrics.setAgentsOnQueue(agentsQueue);
                queueMetrics.setPausedAgents(agentPaused);
                queueMetrics.setAgentlogoutNow(agentlogout);
                valueOps.set(queueName, queueMetrics, getDurationUntilMidnight());

                logger.info("Successfully updating queue metrics for queue: {}", queueName);
                if (queueName != null && queueName.contains("InBound")) {
                    valueOps.set("Inbound", combinedQueuemetrics(queueMetrics), getDurationUntilMidnight());
                } else {
                    valueOps.set(skillSet, combinedQueuemetrics(queueMetrics), getDurationUntilMidnight());
                }
                logger.info("Successfully updated queue metrics for queue: {}", queueName);
            }
        } catch (Exception e) {
            logger.error("Error updating agent is unavailable queue {}: {}", queueName, e.getMessage(), e);
        } finally {
            pushDataForSkillset(skillSet, queueMetrics.getTenantId());
            logger.info("Successfully updated queue metrics for supervisor dashboard: {}", queueName);
        }
    }


    private void updateOnSkillset(AgentRequest agentRequest) {
        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
        String queueName = def(agentRequest);
        logger.info("Updating on skill-set queue: {}", queueName);
        String skillset = buildSkillsetTenantKey(agentRequest.getSkillSet(),agentRequest.getTenantId());
        QueueMetrics queueMetrics = new QueueMetrics();
        Boolean keyExists = redisTemplate.hasKey(queueName);
        if (Boolean.TRUE.equals(keyExists)) {
            logger.info("Queue {} exists in Redis", queueName);
            try {
                queueMetrics = (QueueMetrics) valueOps.get(queueName);
                queueMetrics.setTenantId(agentRequest.getTenantId());
                if (queueMetrics != null) {
                    String currentName = queueMetrics.getQueueName();
                    if (currentName == null || currentName.isEmpty()) {
                        queueMetrics.setQueueName(queueName);
                    } else if (!currentName.contains(queueName)) {
                        queueMetrics.setQueueName(currentName + "," + queueName);
                    }

                    String currStatus = agentRequest.getCurrStatus();
                    String prevStatus = agentRequest.getPrevAgentStatus();
                    String pbxExt = agentRequest.getPbxExt();

                    Set<String> availableAgents = Optional.ofNullable(queueMetrics.getAvailableAgents())
                            .orElseGet(HashSet::new);
                    Set<String> onCallAgents = Optional.ofNullable(queueMetrics.getOnCallAgents())
                            .orElseGet(HashSet::new);
                    Set<String> agentsQueue = Optional.ofNullable(queueMetrics.getAgentsOnQueue())
                            .orElseGet(HashSet::new);
                    Set<String> agentPaused = Optional.ofNullable(queueMetrics.getPausedAgents())
                            .orElseGet(HashSet::new);
                    Set<String> agentlogout = Optional.ofNullable(queueMetrics.getAgentlogoutNow())
                            .orElseGet(HashSet::new);

                    logger.info("Agent {} status update in queue: {} | From: {} ➝ To: {}", pbxExt, queueName, prevStatus, currStatus);


                    if (currStatus != null && !currStatus.isEmpty() && !"logout".equalsIgnoreCase(agentRequest.getAction()) && agentRequest.getType() != null && "Outbound".equalsIgnoreCase(agentRequest.getType())) {
                        agentsQueue.add(pbxExt);
                    }

                    logger.info("Agent Action: {}", agentRequest.getAction());


                    if ("logout".equalsIgnoreCase(agentRequest.getAction())) {
                        logger.info("Agent {} logged out from queue: {} at {} ", agentRequest.getPbxExt(), agentRequest.getSkillSet(), LocalDateTime.now().toString());
//                        agentRequest.setAgentQueueLogout(LocalDateTime.now().toString());
                        Optional.ofNullable(availableAgents).ifPresent(s -> s.remove(pbxExt));
                        Optional.ofNullable(onCallAgents).ifPresent(s -> s.remove(pbxExt));
                        Optional.ofNullable(agentsQueue).ifPresent(s -> s.remove(pbxExt));
                        Optional.ofNullable(agentPaused).ifPresent(s -> s.remove(pbxExt));

                        Optional.ofNullable(agentlogout).ifPresent(s -> {
                            if (!s.contains(pbxExt)) {
                                s.add(pbxExt);
                                logger.info("Added extension [{}] to agentlogout list.", pbxExt);
                            } else {
                                logger.debug("Extension [{}] already present in agentlogout list.", pbxExt);
                            }
                        });


                    }
                    if (!"logout".equalsIgnoreCase(agentRequest.getAction())) {
                        Optional.ofNullable(agentlogout).ifPresent(s -> {
                            if (s.contains(pbxExt)) {
                                s.remove(pbxExt);
                                logger.info("Remove extension [{}] from agentlogout set on status {} .", pbxExt, agentRequest.getCurrStatus());
                            } else {
                                logger.debug("Extension [{}] Not present in agentlogout set.", pbxExt);
                            }
                        });
                    }


                    if ("login".equalsIgnoreCase(agentRequest.getAction())) {
//                        logger.info("Agent {} logged in to queue: {} at {} ", agentRequest.getPbxExt(), agentRequest.getSkillSet(), LocalDateTime.now().toString());
//                        agentRequest.setAgentQueueLogin(LocalDateTime.now().toString());
                        Optional.ofNullable(agentsQueue).ifPresent(s -> {
                            if (!s.contains(pbxExt)) {
                                s.add(pbxExt);
                                logger.info("Added extension [{}] to agentsQueue list.", pbxExt);
                            } else {
                                logger.debug("Extension [{}] already present in agentsQueue list.", pbxExt);
                            }
                        });
                    }

                    // 1. Agent becomes Ready
                    if ("Ready".equalsIgnoreCase(currStatus)) {
                        Optional.ofNullable(availableAgents).ifPresent(s -> {
                                    if (!s.contains(pbxExt)) {
                                        s.add(pbxExt);
                                        logger.info("Added extension [{}] to availableAgents list.", pbxExt);
                                    } else {
                                        logger.debug("Extension [{}] already present in availableAgents list.", pbxExt);
                                    }
                                }
                        );


                        Optional.ofNullable(agentPaused).ifPresent(s -> {
                            if (s.contains(pbxExt)) {
                                s.remove(pbxExt);
                                logger.info("Added extension [{}] to agentPaused list.", pbxExt);
                            } else {
                                logger.debug("Extension [{}] Not present in agentPaused list.", pbxExt);
                            }
                        });


                        logger.info("Agent {} is now available. Total available: {}", pbxExt, availableAgents.size());

                        Optional.ofNullable(agentlogout).ifPresent(s -> {
                            if (s.contains(pbxExt)) {
                                s.remove(pbxExt);
                                logger.info("Remove extension [{}] to agentlogout list. Agent in Ready", pbxExt);
                            } else {
                                logger.debug(" Extension [{}] Not present in agentlogout set.", pbxExt);
                            }
                        });
                    }
                    if ("Not Ready".equalsIgnoreCase(currStatus) || "Not Connected".equalsIgnoreCase(currStatus) || "Break".equalsIgnoreCase(currStatus)) {

                        Optional.ofNullable(availableAgents).ifPresent(s -> s.remove(pbxExt));
                        if (agentPaused != null && !agentPaused.contains(pbxExt)) {
                            agentPaused.add(pbxExt);
                            logger.info("Added extension [{}] to agentPaused list.", pbxExt);
                        } else {
                            logger.debug("Extension [{}] already exists in agentPaused or agentPaused is null.", pbxExt);
                        }

                        logger.info("Agent {} is now paused. Total available: {}", pbxExt, availableAgents.size());

                    } else {
                        logger.info("Agent {} is already in status {} ", pbxExt, currStatus);
                    }

                    // 2. Agent goes OnCall
                    if ("OnCall".equalsIgnoreCase(currStatus) || "ACW".equalsIgnoreCase(currStatus)) {
                        if (onCallAgents != null && !onCallAgents.contains(pbxExt)) {
                            onCallAgents.add(pbxExt);
                            logger.info("Add extension [{}] to onCallAgents list.", pbxExt);
                            Optional.ofNullable(availableAgents).ifPresent(s -> s.remove(pbxExt));
                            logger.info("And Remove  extension [{}] to availableAgents list.", pbxExt);
                        } else {


                            logger.debug("Extension [{}] already remove in onCallAgents or onCallAgents is null.", pbxExt);
                        }

                        if (agentPaused != null && agentPaused.contains(pbxExt)) {
                            agentPaused.remove(pbxExt);
                            logger.info("Removed extension [{}] to agentPaused list.", pbxExt);
                        } else {
                            logger.debug("Extension [{}] already remove in agentPaused or agentPaused is null.", pbxExt);
                        }

                        Optional.ofNullable(availableAgents).ifPresent(s -> s.remove(pbxExt));
                        if ("Ready".equalsIgnoreCase(prevStatus)) {
                            Optional.ofNullable(availableAgents).ifPresent(s -> s.remove(pbxExt));
                        }
                        logger.info("Agent {} is now on call. On call count: {}", pbxExt, onCallAgents.size());
                    }

                    // 3. Agent moves to ACW (from OnCall)
                    else if ("ACW".equalsIgnoreCase(prevStatus) && ("Ready".equalsIgnoreCase(currStatus) || "Break".equalsIgnoreCase(currStatus))) {


                        Optional.ofNullable(onCallAgents).ifPresent(s -> s.remove(pbxExt));
                        logger.info("Agent {} moved to ACW. On call count: {}", pbxExt, onCallAgents.size());
                    }

                    // 4. Agent logs out or becomes not ready
                    else if (!"Ready".equalsIgnoreCase(currStatus)) {

                        Optional.ofNullable(availableAgents).ifPresent(s -> s.remove(pbxExt));

                        logger.info("Agent {} is no longer Ready. Available count: {}", pbxExt, availableAgents.size());

                        if ("Logout".equalsIgnoreCase(agentRequest.getAction())) {
                            logger.info("Agent {} logged out from queue: {} at {} ", agentRequest.getPbxExt(), agentRequest.getSkillSet(), LocalDateTime.now().toString());
//                            agentRequest.setAgentQueueLogout(LocalDateTime.now().toString());
                            Optional.ofNullable(availableAgents).ifPresent(s -> s.remove(pbxExt));
                            Optional.ofNullable(onCallAgents).ifPresent(s -> s.remove(pbxExt));
                            Optional.ofNullable(agentsQueue).ifPresent(s -> s.remove(pbxExt));

                            Optional.ofNullable(agentPaused).ifPresent(s -> s.remove(pbxExt));
                            Optional.ofNullable(agentlogout).ifPresent(s -> {
                                if (!s.contains(pbxExt)) {
                                    s.add(pbxExt);
                                    logger.info("Added extension [{}] to agentlogout list.", pbxExt);
                                } else {
                                    logger.debug("Extension [{}] already present in agentlogout list.", pbxExt);
                                }
                            });

                            logger.info("Agent {} logged out. Removed from on-call agents.", pbxExt);
                        }

                    }

                    // Update counts and sets
                    queueMetrics.setAvailableAgent(availableAgents.size());
                    queueMetrics.setAgentOnCall(onCallAgents.size());
                    queueMetrics.setAvailableAgents(availableAgents);
                    queueMetrics.setOnCallAgents(onCallAgents);
                    queueMetrics.setAgentsOnQueue(agentsQueue);
                    queueMetrics.setPausedAgents(agentPaused);
                    queueMetrics.setAgentlogoutNow(agentlogout);

                    QueueMetrics metrics = new QueueMetrics();
                    metrics.setQueueName(queueName);
                    metrics.setAgentOnCall(queueMetrics.getAgentOnCall());
                    metrics.setAvailableAgent(availableAgents.size());
                    metrics.setAgentOnCall(onCallAgents.size());
                    metrics.setAvailableAgents(availableAgents);
                    metrics.setOnCallAgents(onCallAgents);
                    metrics.setAgentsOnQueue(agentsQueue);
                    metrics.setPausedAgents(agentPaused);
                    metrics.setAgentlogoutNow(agentlogout);
                    metrics.setAgentOnSkillset(agentsQueue.size());
                    metrics.setTenantId(agentRequest.getTenantId());
                    valueOps.set(queueName, queueMetrics, getDurationUntilMidnight());
                    logger.info("Successfully updating queue metrics for queue: {}", queueName);

                    if (agentRequest.getType() != null && !agentRequest.getType().isEmpty() && "InBound".equalsIgnoreCase(agentRequest.getType())) {
                        valueOps.set("Inbound_" + agentRequest.getTenantId(), combinedQueuemetrics(metrics), getDurationUntilMidnight());
                        valueOps.set(skillset, combinedQueuemetrics(metrics), getDurationUntilMidnight());

                    } else {
                        valueOps.set(skillset, combinedQueuemetrics(metrics), getDurationUntilMidnight());
                    }
//                    valueOps.set(agentRequest.getSkillSet(), combinedQueuemetrics(metrics), getDurationUntilMidnight());
                    logger.info("Successfully updated queue metrics for queue: {}", queueName);


                    logger.info("Successfully updated queue metrics for supervisor dashboard: {}", queueName);
                } else {
                    logger.warn("Queue metrics found but value is null for queue: {}", queueName);
                }
            } catch (Exception e) {
                logger.error("Error updating queue metrics in Redis for queue {}: {}", queueName, e.getMessage(), e);
            } finally {
                pushDataForSkillset(skillset, queueMetrics.getTenantId());
            }
        } else {
            logger.info("No queue metrics found for queue: {}. Initializing new metrics.", queueName);
            handleMissingQueueMetrics(agentRequest, queueName, valueOps);
        }
    }

    private void handleMissingQueueMetrics(AgentRequest agentRequest, String queueName, ValueOperations<String, Object> valueOps) {
        logger.warn("No queue metrics found for queue: {}. Initializing new metrics.", queueName);

        QueueMetrics newMetrics = initializeNewQueueMetrics(agentRequest, queueName);

       String skillset = buildSkillsetTenantKey(agentRequest.getSkillSet(),agentRequest.getTenantId());
        // Also for supervisor dashboard
        QueueMetrics metrics = new QueueMetrics();
        metrics.setQueueName(queueName);
        metrics.setAgentOnCall(newMetrics.getAgentOnCall());
        metrics.setAvailableAgent(newMetrics.getAvailableAgent());
        metrics.setAgentOnSkillset(newMetrics.getAgentOnSkillset());
        metrics.setAvailableAgents(newMetrics.getAvailableAgents());
        metrics.setOnCallAgents(newMetrics.getOnCallAgents());
        metrics.setAgentsOnQueue(newMetrics.getAgentsOnQueue());
        metrics.setPausedAgents(newMetrics.getPausedAgents());
        metrics.setAgentlogoutNow(newMetrics.getAgentlogoutNow());
        metrics.setTenantId(agentRequest.getTenantId());
        valueOps.set(queueName, newMetrics, getDurationUntilMidnight());
        logger.info("Successfully updated queue metrics for queue: {}", queueName);
        if (agentRequest.getType() != null && !agentRequest.getType().isEmpty() && "InBound".equalsIgnoreCase(agentRequest.getType())) {
            valueOps.set("Inbound_" + agentRequest.getTenantId(), combinedQueuemetrics(metrics), getDurationUntilMidnight());
        } else {
            valueOps.set(skillset, combinedQueuemetrics(metrics), getDurationUntilMidnight());
        }
        logger.info("Initialized and stored new metrics for queue: {}", queueName);
        logger.info("Also updated metrics for supervisor dashboard: {}", queueName);

        pushDataForSkillset(agentRequest.getSkillSet(), agentRequest.getTenantId());
    }


    private QueueMetrics initializeNewQueueMetrics(AgentRequest agentRequest, String queueName) {
        logger.info("Initializing new queue metrics for queue: {}", queueName);
        QueueMetrics metrics = new QueueMetrics();
        metrics.setQueueName(queueName);

        Set<String> availableAgents = new HashSet<>();
        Set<String> onCallAgents = new HashSet<>();
        Set<String> agentsQueue = new HashSet<>();
        Set<String> agentPaused = new HashSet<>();
        Set<String> agentlogout = new HashSet<>();

        String currStatus = agentRequest.getCurrStatus();
        String prevStatus = agentRequest.getPrevAgentStatus();
        String pbxExt = agentRequest.getPbxExt();

        if (currStatus != null && !"logout".equalsIgnoreCase(agentRequest.getAction())
                && "Outbound".equalsIgnoreCase(agentRequest.getType())) {
            agentsQueue.add(pbxExt);
        }

        if ("logout".equalsIgnoreCase(agentRequest.getAction())) {
            agentlogout.add(pbxExt);
        }

        if ("login".equalsIgnoreCase(agentRequest.getAction())) {
            agentsQueue.add(pbxExt);
        }

        if ("Ready".equalsIgnoreCase(currStatus)) {
            availableAgents.add(pbxExt);
        }

        if ("OnCall".equalsIgnoreCase(currStatus) || "ACW".equalsIgnoreCase(currStatus)) {
            onCallAgents.add(pbxExt);
        }

        if ("Not Ready".equalsIgnoreCase(currStatus) || "Not Connected".equalsIgnoreCase(currStatus) || "Break".equalsIgnoreCase(currStatus)) {
            agentPaused.add(pbxExt);
        }

        metrics.setAvailableAgents(availableAgents);
        metrics.setOnCallAgents(onCallAgents);
        metrics.setAgentsOnQueue(agentsQueue);
        metrics.setPausedAgents(agentPaused);
        metrics.setAgentlogoutNow(agentlogout);
        metrics.setAvailableAgent(availableAgents.size());
        metrics.setAgentOnCall(onCallAgents.size());
        metrics.setAgentOnSkillset(agentsQueue.size());
        metrics.setTenantId(agentRequest.getTenantId());
        return metrics;
    }


    private String mergeQueueNames(String existingQueueNames, String newQueueNames) {
        Set<String> mergedNames = new LinkedHashSet<>(); // to preserve order and avoid duplicates

        if (existingQueueNames != null && !existingQueueNames.isBlank()) {
            String[] existingArray = existingQueueNames.split(",");
            for (String name : existingArray) {
                if (!name.trim().isEmpty()) {
                    mergedNames.add(name.trim());
                }
            }
        }

        if (newQueueNames != null && !newQueueNames.isBlank()) {
            String[] newArray = newQueueNames.split(",");
            for (String name : newArray) {
                if (!name.trim().isEmpty()) {
                    mergedNames.add(name.trim());
                }
            }
        }

        logger.info("Merged names : {} ", mergedNames);
        return String.join(",", mergedNames);
    }


    private QueueMetrics combinedQueuemetrics(QueueMetrics newMetrics) {

        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
        QueueMetrics existingMetrics = (QueueMetrics) valueOps.get(newMetrics.getQueueName());

        if (existingMetrics == null) {
            return newMetrics; // No existing, return incoming as is
        }

        QueueMetrics combined = new QueueMetrics();
        combined.setQueueName(mergeQueueNames(existingMetrics.getQueueName(), newMetrics.getQueueName()));
        combined.setSkillsetName(newMetrics.getSkillsetName());

        // Combine counts
        combined.setAgentCount(existingMetrics.getAgentCount() + newMetrics.getAgentCount());
        combined.setAgentOnSkillset(existingMetrics.getAgentOnSkillset() + newMetrics.getAgentOnSkillset());
        combined.setTotalCallonQueue(existingMetrics.getTotalCallonQueue());
        combined.setAgentOnabonded(existingMetrics.getAgentOnabonded());
        combined.setOfferedCall(existingMetrics.getOfferedCall());
        combined.setWaitingCall(existingMetrics.getWaitingCall());
        combined.setAnsweredCall(existingMetrics.getAnsweredCall());

        // Merge sets without duplicates
        combined.setAvailableAgents(mergeSets(existingMetrics.getAvailableAgents(), newMetrics.getAvailableAgents()));
        combined.setPausedAgents(mergeSets(existingMetrics.getPausedAgents(), newMetrics.getPausedAgents()));
        combined.setOnCallAgents(mergeSets(existingMetrics.getOnCallAgents(), newMetrics.getOnCallAgents()));
        combined.setAgentsOnQueue(mergeSets(existingMetrics.getAgentsOnQueue(), newMetrics.getAgentsOnQueue()));
        combined.setAgentlogoutNow(mergeSets(existingMetrics.getAgentlogoutNow(), newMetrics.getAgentlogoutNow()));
        combined.setAvailableAgent(combined.getAvailableAgents().size());
        combined.setAgentOnCall(combined.getOnCallAgents().size());
        combined.setAgentOnSkillset(combined.getAgentsOnQueue().size());
        return combined;
    }


    private Set<String> mergeSets(Set<String> set1, Set<String> set2) {
        Set<String> result = new HashSet<>();
        if (set1 != null) result.addAll(set1);
        if (set2 != null) result.addAll(set2);
        return result;
    }


    public boolean createRedisKey(String key, AgentRequest agentRequest) {
        try {
            // Fetch existing AgentDetailDTO if any
//            AgentDetailDTO existing = (AgentDetailDTO) redisTemplate.opsForValue().get("UserDetail_" + agentRequest.getPbxExt());
            key = USER_KEY + agentRequest.getPbxExt();
            AgentDetailDTO existing = (AgentDetailDTO) redisTemplate.opsForHash().get(key, agentRequest.getPbxExt());
            if (existing == null) {
                return false;
            }

//            if (existing == null) {
//                return false;
//            }

//            existing.setAvailable(agentRequest.getAction().equals("unpause") && agentRequest.getCurrStatus().equalsIgnoreCase("Ready"));
            if (agentRequest.getAction().equals("unpause") && agentRequest.getCurrStatus().equalsIgnoreCase("Ready")) {
                existing.setAvailable(true);
            } else {
                existing.setAvailable(false);
            }
            if (agentRequest.getCurrStatus().equalsIgnoreCase("Busy") || agentRequest.getCurrStatus().equalsIgnoreCase("OnCall")) {
                existing.setAvailable(false);
                existing.getAgentCallData().setOnCall(true);
                existing.getAgentCallData().setLast_call_start_time(LocalDateTime.now().toString());

            }
            if (agentRequest.getCurrStatus().equalsIgnoreCase("Ready") && agentRequest.getPrevAgentStatus().equalsIgnoreCase("ACW")) {
                existing.setAvailable(true);
                existing.getAgentCallData().setOnCall(false);
                existing.getAgentCallData().setLast_call_start_time(LocalDateTime.now().toString());
            }

            if (agentRequest.getCurrStatus().equalsIgnoreCase("logout") && (!agentRequest.getCampaignId().isEmpty() || agentRequest.getCampaignId() != null)) {
                if (!existing.getCampaignLoginIn().isEmpty()) {
                    existing.getCampaignLoginIn().remove(agentRequest.getCampaignId());
                }
                existing.setCampaignLogin("N/A");
                existing.getCampaignLoginOut().add(agentRequest.getCampaignId());
            }
            if (agentRequest.getCurrStatus().equalsIgnoreCase("login") && (!agentRequest.getCampaignId().isEmpty() || agentRequest.getCampaignId() != null)) {

                if (!existing.getCampaignLoginOut().isEmpty()) {
                    existing.getCampaignLoginOut().remove(agentRequest.getCampaignId());
                }
                existing.setCampaignLogin(agentRequest.getCampaignId());
                existing.getCampaignLoginIn().add(agentRequest.getCampaignId());
            }

            // Update only agentRequest field
            existing.setAgentRequest(agentRequest);

            // Save updated object back to Redis
            logger.info("Existing value on create : " + existing.toJson());
            redisTemplate.opsForHash().put(key, agentRequest.getPbxExt(), existing);


            return true;
        } catch (Exception e) {
            logger.error("Error creating Redis key: " + e.getMessage(), e);
            return false;
        }
    }


    /**
     * Inserts a new AgentDetailDTO object into Redis
     * @param redisKey The Redis key to use
     * @param agentDetailDTO The agent details to store
     * @return Success or error message
     */


    public boolean storeAgent(String redisKey, AgentDetailDTO agentDetailDTO) {
        try {
            // Check if key already exists


            Map<String, Object> agentData = new HashMap<>();

            // Add primitive fields
            agentData.put("userKey", agentDetailDTO.getUserKey());
            agentData.put("firstName", agentDetailDTO.getFirstName());
            agentData.put("lastName", agentDetailDTO.getLastName());
            agentData.put("pbxExtn", agentDetailDTO.getPbxExtn());
            agentData.put("userId", agentDetailDTO.getUserId());
            agentData.put("emailId", agentDetailDTO.getEmailId());
            agentData.put("mobNum", agentDetailDTO.getMobNum());
            agentData.put("password", agentDetailDTO.getPassword());
            agentData.put("role", agentDetailDTO.getRole());
            agentData.put("agent", agentDetailDTO.getAgent());
            agentData.put("skillSet", agentDetailDTO.getSkillSet());
            agentData.put("status", agentDetailDTO.getStatus());
            agentData.put("isAgentConnect", String.valueOf(agentDetailDTO.isAvailable()));
            agentData.put("isSupervisor", String.valueOf(agentDetailDTO.isSupervisor()));

            // Serialize complex objects to JSON
            ObjectMapper objectMapper = new ObjectMapper();

            agentData.put("skillSetDetails", objectMapper.writeValueAsString(agentDetailDTO.getSkillSetDetails()));
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
        return false;
    }

    private int safeSize(Collection<?> collection) {
        return (collection != null) ? collection.size() : 0;
    }

    private boolean isValidTenantId(String tenantId) {
        return tenantId != null && !tenantId.trim().isEmpty() && !"null".equalsIgnoreCase(tenantId.trim());
    }

    private String extractTenantIdFromQueue(String queueName) {
        try {
            if (queueName.contains("_")) {
                String[] parts = queueName.split("_", 2);
                if (parts.length == 2) {
                    return parts[1].trim();
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to extract tenantId from queue name '{}'", queueName);
        }
        return null;
    }
//    public void pushData() {
//        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
//        Set<String> setofQueues = (Set<String>) valueOps.get("skillsets");
//
//        if (setofQueues == null) {
//            setofQueues = new HashSet<>();
//        }
////        setofQueues.addAll(Set.of(
////                "CreditCard",
////                "Loan",
////                "Support",
////                "Production",
////                "Service",
////                "ACD_Queue",
////                "PersonalLoan",
////                "FinanceLoan",
////                "Testing", "Inbound"
////        ));
//        Map<String, Integer> mapagentNotReady = new HashMap<>();
//        Map<String, Integer> mapagentStaffed = new HashMap<>();
//        Map<String, Integer> mapOfferedCallCount = new HashMap<>();
//        Map<String, Integer> mapansweredCall = new HashMap<>();
//        Map<String, Integer> mapabandonedCall = new HashMap<>();
//        Map<String, Integer> mapWaitingCall = new HashMap<>();
//        Map<String, String> mapMaxWaittime = new HashMap<>();
//        if (setofQueues != null) {
//            setofQueues.forEach(queue -> {
//                try {
//                    QueueMetrics queueMetrics = (QueueMetrics) valueOps.get(queue);
//                    logger.info("Processing metrics for queue: {}", queue);
//                    if (queueMetrics != null) {
//                        /** Agent in Ready State */
//                        logger.info("QueueMetrics : " + queueMetrics.toString());
//                        queueMetrics.getAvailableAgent();
//                        queueMetrics.getOfferedCall();
//                       String tenantId = queueMetrics.getTenantId();
//
//                        int staffedagent = queueMetrics.getAgentsOnQueue() != null ? queueMetrics.getAgentsOnQueue().size() : 0;
//                        int agentNotReady = queueMetrics.getPausedAgents() != null ? queueMetrics.getPausedAgents().size() : 0;
//                        int offereCall = queueMetrics.getOfferedCall();
//                        int answeredCall = queueMetrics.getAnsweredCall();
//                        int abandonedCall = queueMetrics.getAgentOnabonded();
//                        int waitingCall = queueMetrics.getWaitingCall();
//                        //int maxWaitTime=
//
//                        mapagentNotReady.put(queue, agentNotReady);
//                        mapagentStaffed.put(queue, staffedagent);
//                        mapOfferedCallCount.put(queue, offereCall);
//                        mapansweredCall.put(queue, answeredCall);
//                        mapabandonedCall.put(queue, abandonedCall);
//                        mapWaitingCall.put(queue, waitingCall);
//                        mapMaxWaittime.put(queue, getMaxWaitTime(queue));
//
//                    } else {
//                        logger.info("No skillsets found in Redis for skillsets :" + queue);
//                    }
//                } catch (Exception e) {
//                    logger.error("Error processing metrics for queue: {}", queue, e);
//                }
//            });
//            eventListener.sendAgentNotReadyCount("agentnotready-queue", mapagentNotReady);
//            eventListener.sendAgentStaffedCount("agentstaffed-queue", mapagentStaffed);
//            eventListener.sendCallsOfferedcallDetails("callsoffered-queue", mapOfferedCallCount);
//            eventListener.sendQueueAnsweredDetails("callsanswered-queue", mapansweredCall);
//            eventListener.sendQueuAbandonedCallDetails("callsabandoned-queue", mapabandonedCall);
//            eventListener.sendQueueWaitCallDetails("callswaiting-queue", mapWaitingCall);
//
//        }
//    }

    private boolean isValid(String val) {
        return val != null && !val.trim().isEmpty() && !"null".equalsIgnoreCase(val.trim());
    }


    public void pushDataForSkillset(String skillset, String queueTenantId) {
        logger.info(
                "Pushing data for skillset '{}' and tenant '{}'", skillset, queueTenantId
        );


        if (!isValid(skillset) || !isValidTenantId(queueTenantId)) {
            logger.warn("❌ Invalid or missing skillset '{}' or tenantId '{}'. Aborting push.", skillset, queueTenantId);
            return;
        }


        try {
            logger.info("Before On pushDataForSupervisor for tenantId {} ", queueTenantId);
            pushDataForSupervisor(queueTenantId);
        } catch (Exception e) {
            logger.error("Failed to pushData For Supervisor for device ->  pushDataForSkillset {}: {}", skillset, e.getMessage());
        }

        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();

        Map<String, Integer> agentNotReadyMap = new HashMap<>();
        Map<String, Integer> agentStaffedMap = new HashMap<>();
        Map<String, Integer> offeredCallMap = new HashMap<>();
        Map<String, Integer> answeredCallMap = new HashMap<>();
        Map<String, Integer> abandonedCallMap = new HashMap<>();
        Map<String, Integer> waitingCallMap = new HashMap<>();

        try {
            QueueMetrics qm = null;
            if (skillset.contains("_")) {
                qm = (QueueMetrics) valueOps.get(skillset);
            } else {
                qm = (QueueMetrics) valueOps.get(skillset + "_" + queueTenantId);
            }
            if (qm == null) {
                logger.warn("⚠️ No QueueMetrics found in Redis for skillset '{}'", skillset);
                return;
            }

            logger.info("📊 Processing queue metrics for skillset '{}' and tenant '{}'", skillset, queueTenantId);

            agentNotReadyMap.put(skillset, safeSize(qm.getPausedAgents()));
            agentStaffedMap.put(skillset, safeSize(qm.getAgentsOnQueue()));
            offeredCallMap.put(skillset, qm.getOfferedCall());
            answeredCallMap.put(skillset, qm.getAnsweredCall());
            abandonedCallMap.put(skillset, qm.getAgentOnabonded());
            waitingCallMap.put(skillset, qm.getWaitingCall());

        } catch (Exception e) {
            logger.error("🔥 Exception while fetching metrics for skillset '{}': {}", skillset, e.getMessage(), e);
            return;
        }

        // 📤 Send metrics to WebSocket only if maps are not empty
        sendIfNotEmpty(agentNotReadyMap, queueTenantId, "agentnotready-queue");
        sendIfNotEmpty(agentStaffedMap, queueTenantId, "agentstaffed-queue");
        sendIfNotEmpty(offeredCallMap, queueTenantId, "callsoffered-queue");
        sendIfNotEmpty(answeredCallMap, queueTenantId, "callsanswered-queue");
        sendIfNotEmpty(abandonedCallMap, queueTenantId, "callsabandoned-queue");
        sendIfNotEmpty(waitingCallMap, queueTenantId, "callswaiting-queue");
    }

    private void sendIfNotEmpty(Map<String, Integer> map, String tenantId, String topic) {
        if (map != null && !map.isEmpty() && isValidTenantId(tenantId)) {
            logger.info("📡 Sending {} metrics to /topic/{}/{}", topic, tenantId, topic);
            eventListener.sendToTenantTopic(tenantId, topic, map);
        } else {
            logger.info("ℹ️ No data to send for topic '{}' and tenant '{}'", topic, tenantId);
        }
    }

    public void pushData() {

        try {
            String tenantId = TenantContext.getTenantId();
            if (tenantId==null || tenantId.isEmpty()){
                logger.warn("TenantId is null or empty");
            }else{
                pushDataForSupervisor(tenantId);
            }

        } catch (Exception e) {
            logger.error("Error while pushing data to WebSocket: {}", e.getMessage(), e);
        }
        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
        Set<String> setofQueues = (Set<String>) valueOps.get("skillsets");

        if (setofQueues == null || setofQueues.isEmpty()) {
            logger.warn("No queues found in Redis for key 'skillsets'");
            return;
        }


        // Tenant-wise grouped data maps
        Map<String, Map<String, Integer>> agentNotReadyByTenant = new HashMap<>();
        Map<String, Map<String, Integer>> agentStaffedByTenant = new HashMap<>();
        Map<String, Map<String, Integer>> offeredCallByTenant = new HashMap<>();
        Map<String, Map<String, Integer>> answeredCallByTenant = new HashMap<>();
        Map<String, Map<String, Integer>> abandonedCallByTenant = new HashMap<>();
        Map<String, Map<String, Integer>> waitingCallByTenant = new HashMap<>();

        for (String queue : setofQueues) {
            try {
                if (queue == null || queue.trim().isEmpty()) continue;

                QueueMetrics queueMetrics = (QueueMetrics) valueOps.get(queue);
                if (queueMetrics == null) {
                    logger.info("No QueueMetrics found in Redis for queue: {}", queue);
                    continue;
                }

                // 1. Try to extract tenantId from queue name: format "Loan_1234"
                String tenantId = extractTenantIdFromQueue(queue);

                // 2. Fallback to queueMetrics.getTenantId()
                if (!isValidTenantId(tenantId)) {
                    tenantId = queueMetrics.getTenantId();
                }

                // 3. Final check
                if (!isValidTenantId(tenantId)) {
                    logger.warn("Missing or invalid tenantId for queue: {}", queue);
                    continue;
                }

                // 4. Collect metrics
                int staffedAgent = safeSize(queueMetrics.getAgentsOnQueue());
                int agentNotReady = safeSize(queueMetrics.getPausedAgents());
                int offeredCall = queueMetrics.getOfferedCall();
                int answeredCall = queueMetrics.getAnsweredCall();
                int abandonedCall = queueMetrics.getAgentOnabonded();
                int waitingCall = queueMetrics.getWaitingCall();

                // 5. Store by tenant
                putToTenantMap(agentNotReadyByTenant, tenantId, queue, agentNotReady);
                putToTenantMap(agentStaffedByTenant, tenantId, queue, staffedAgent);
                putToTenantMap(offeredCallByTenant, tenantId, queue, offeredCall);
                putToTenantMap(answeredCallByTenant, tenantId, queue, answeredCall);
                putToTenantMap(abandonedCallByTenant, tenantId, queue, abandonedCall);
                putToTenantMap(waitingCallByTenant, tenantId, queue, waitingCall);

            } catch (Exception e) {
                logger.error("Exception while processing queue '{}': {}", queue, e.getMessage(), e);
            }
        }

        // 6. Send WebSocket events per tenant
        sendToAllTenants(agentNotReadyByTenant, "agentnotready-queue");
        sendToAllTenants(agentStaffedByTenant, "agentstaffed-queue");
        sendToAllTenants(offeredCallByTenant, "callsoffered-queue");
        sendToAllTenants(answeredCallByTenant, "callsanswered-queue");
        sendToAllTenants(abandonedCallByTenant, "callsabandoned-queue");
        sendToAllTenants(waitingCallByTenant, "callswaiting-queue");
    }


//    public void pushDataForSupervisor(String tenantId) throws Exception {
//        try {
//            // 1. Fetch supervisor-skillset mapping for the tenant
//            Map<String, Map<String, List<String>>> val = campaignDao.getSupervisorSkillsets(tenantId);
//
//            if (val == null || val.isEmpty() || !val.containsKey(tenantId)) {
//                logger.warn("No supervisor-skillset mapping found for tenant '{}'", tenantId);
//                return;
//            }
//
//            Map<String, List<String>> supervisorSkillsetsMap = val.get(tenantId);
//
//            for (Map.Entry<String, List<String>> entry : supervisorSkillsetsMap.entrySet()) {
//                String supervisorId = entry.getKey();
//                List<String> skillsets = entry.getValue();
//
//                if (skillsets == null || skillsets.isEmpty()) {
//                    logger.warn("No skillsets found for supervisor '{}'", supervisorId);
//                    continue;
//                }
//
//                Set<String> allQueues = new HashSet<>();
//
//                // 2. Collect all queues matching the supervisor's skillsets
//                for (String skillsetName : skillsets) {
//                    Set<String> queues = redisTemplate.keys("queue:*").stream()
//                            .filter(key -> {
//                                Object skillsetObj = redisTemplate.opsForHash().get(key, "skillset");
//                                return skillsetObj != null && skillsetName.equalsIgnoreCase(skillsetObj.toString());
//                            })
//                            .map(key -> key.replace("queue:", ""))
//                            .collect(Collectors.toSet());
//
//                    allQueues.addAll(queues);
//                }
//
//                if (allQueues.isEmpty()) {
//                    logger.warn("No queues found for supervisor '{}' across skillsets '{}'", supervisorId, skillsets);
//                    continue;
//                }
//
//                // 3. Prepare total counts
//                Map<String, QueueMetrics> allQueueMetrics = getOverallQueueMetrics();
//                Map<String, Object> overallTotals = getTotalQueueMetricsCached();
//
//                int overallOffered = (int) overallTotals.getOrDefault("totalOfferedCalls", 0);
//                int overallAnswered = (int) overallTotals.getOrDefault("totalAnsweredCalls", 0);
//                int overallAbandoned = (int) overallTotals.getOrDefault("totalAbandonedCalls", 0);
//
//                int totalQueues = 0;
//                int totalOffered = 0;
//                int totalAnswered = 0;
//                int totalAbandoned = 0;
//                int totalWaiting = 0;
//                int totalStaffed = 0;
//                int totalNotReady = 0;
//                int maxWaitSeconds = 0;
//
//                for (String queue : allQueues) {
//                    QueueMetrics qm = allQueueMetrics.get(queue);
//                    if (qm != null) {
//                        int offered = qm.getOfferedCall();
//                        int answered = qm.getAnsweredCall();
//                        int abandoned = qm.getAgentOnabonded();
//                        int waiting = qm.getWaitingCall();
//                        int staffed = qm.getAgentsOnQueue() != null ? qm.getAgentsOnQueue().size() : 0;
//                        int notReady = qm.getPausedAgents() != null ? qm.getPausedAgents().size() : 0;
//                        Integer waitSec = campaignDao.getMaxWaitTime(queue);
//
//                        totalQueues++;
//                        totalOffered += offered;
//                        totalAnswered += answered;
//                        totalAbandoned += abandoned;
//                        totalWaiting += waiting;
//                        totalStaffed += staffed;
//                        totalNotReady += notReady;
//                        maxWaitSeconds = Math.max(maxWaitSeconds, waitSec != null ? waitSec : 0);
//                    }
//                }
//
//                Map<String, Object> queueMetrics = new HashMap<>();
//                queueMetrics.put("totalQueues", totalQueues);
//                queueMetrics.put("offeredCalls", totalOffered);
//                queueMetrics.put("answeredCalls", totalAnswered);
//                queueMetrics.put("abandonedCalls", totalAbandoned);
//                queueMetrics.put("waitingCalls", totalWaiting);
//                queueMetrics.put("staffedAgents", totalStaffed);
//                queueMetrics.put("notReadyAgents", totalNotReady);
//                queueMetrics.put("maxWaitTime", convertSecondsToHoursMinutes(maxWaitSeconds));
//                queueMetrics.put("offeredPercent", overallOffered > 0 ? Math.round((totalOffered * 100.0) / overallOffered) : 0);
//                queueMetrics.put("answeredPercent", overallAnswered > 0 ? Math.round((totalAnswered * 100.0) / overallAnswered) : 0);
//                queueMetrics.put("abandonedPercent", overallAbandoned > 0 ? Math.round((totalAbandoned * 100.0) / overallAbandoned) : 0);
//                queueMetrics.put("maxWaitTimePercent", maxWaitSeconds > 0 ? Math.round((maxWaitSeconds * 100.0) / maxWaitSeconds) : 0);
//
//                Map<String, Object> payload = new HashMap<>();
//                payload.put("supervisorId", supervisorId);
//                payload.put("skillsets", skillsets);
//                payload.put("queueMetrics", queueMetrics);
//                payload.put("tenantId", tenantId);
//
//                logger.info("📤 Sending queue metrics for supervisor '{}', tenant '{}'", supervisorId, tenantId);
//                eventListener.sendSupervisorQueueMetricsforTenantID("supervisor-queue-metrics-" + supervisorId, payload, tenantId);
//            }
//        } catch (Exception e) {
//            logger.error("❌ Error in pushDataForSupervisor for tenant '{}': {}", tenantId, e.getMessage());
//
//        }
//    }


    public void pushDataForSupervisor(String tenantId) throws Exception {
        // 1. Fetch all skillsets from Redis

        logger.info("📤 Pushing data for supervisor for tenant '{}'", tenantId);

        if (tenantId == null || tenantId.trim().isEmpty()) {
            logger.warn("Tenant ID is null or empty. Skipping supervisor queue metrics computation.");
            return;
        }

        Map<String, Map<String, List<String>>> val = campaignDao.getSupervisorSkillsets(tenantId);

        if (val == null || val.isEmpty()) {
            logger.warn("No skillsets found in Redis for tenant '{}'", tenantId);
            return;
        }
        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();


        // val structure: tenantId -> (supervisorId -> skillsets)
        Map<String, List<String>> supervisorMap = val.get(tenantId);
        if (supervisorMap == null || supervisorMap.isEmpty()) {
            logger.warn("No supervisor skillsets found for tenant '{}'", tenantId);
            return;
        }

        for (Map.Entry<String, List<String>> entry : supervisorMap.entrySet()) {
            String supervisorId = entry.getKey();
            List<String> skillsets = entry.getValue();

            logger.info("Supervisor ID : "  +supervisorId);
            logger.info("supervisor skillsets : "+skillsets.toString());
            logger.info("tenantId : "+tenantId);
            // 3. Prepare total counts
//            Map<String, QueueMetrics> allQueueMetrics = getOverallQueueMetrics();
            Map<String, Object> overallTotals = getTotalQueueMetricsCached(tenantId);

            int overallOffered = (int) overallTotals.getOrDefault("totalOfferedCalls", 0);
            int overallAnswered = (int) overallTotals.getOrDefault("totalAnsweredCalls", 0);
            int overallAbandoned = (int) overallTotals.getOrDefault("totalAbandonedCalls", 0);
            int overallMaxWait = (int) overallTotals.getOrDefault("maxWaitTime", 0);
            logger.info("Overall totals - overallOffered={}, overallAnswered={}, overallAbandoned={}, overallMaxWait={}",
                    overallOffered, overallAnswered, overallAbandoned, overallMaxWait);

            int totalQueues = 0;
            int totalOffered = 0;
            int totalAnswered = 0;
            int totalAbandoned = 0;
            int totalWaiting = 0;
            int totalStaffed = 0;
            int totalNotReady = 0;
            int maxWaitSeconds = 0;

            for (String queue : skillsets) {

                if (queue == null || queue.trim().isEmpty() || tenantId == null || tenantId.trim().isEmpty()) {
                    continue; // Skip if either queue or tenantId is invalid
                }

                queue = queue+"_"+tenantId;
                logger.info("Checking QueueMetrics {} ",queue);

                QueueMetrics qm = (QueueMetrics) valueOps.get(queue);
                if (qm != null) {
                    int offered = qm.getOfferedCall();
                    int answered = qm.getAnsweredCall();
                    int abandoned = qm.getAgentOnabonded();
                    int waiting = qm.getWaitingCall();
                    int staffed = qm.getAgentsOnQueue() != null ? qm.getAgentsOnQueue().size() : 0;
                    int notReady = qm.getPausedAgents() != null ? qm.getPausedAgents().size() : 0;
                    Integer waitSec = campaignDao.getMaxWaitTime(queue);


                    logger.info("Queue '{}': offered={}, answered={}, abandoned={}, waiting={}, staffed={}, notReady={}, maxWaitSec={}",
                            queue, offered, answered, abandoned, waiting, staffed, notReady, waitSec);

                    totalQueues++;
                    totalOffered += offered;
                    totalAnswered += answered;
                    totalAbandoned += abandoned;
                    totalWaiting += waiting;
                    totalStaffed += staffed;
                    totalNotReady += notReady;
                    maxWaitSeconds = Math.max(maxWaitSeconds, waitSec != null ? waitSec : 0);

                }
            }
            logger.info("Accumulated totals - totalQueues={}, totalOffered={}, totalAnswered={}, totalAbandoned={}, totalWaiting={}, totalStaffed={}, totalNotReady={}, maxWaitSeconds={}",
                    totalQueues, totalOffered, totalAnswered, totalAbandoned, totalWaiting, totalStaffed, totalNotReady, maxWaitSeconds);

            Map<String, Object> queueMetrics = new HashMap<>();
            queueMetrics.put("totalQueues", totalQueues);
            queueMetrics.put("offeredCalls", totalOffered);
            queueMetrics.put("answeredCalls", totalAnswered);
            queueMetrics.put("abandonedCalls", totalAbandoned);
            queueMetrics.put("waitingCalls", totalWaiting);
            queueMetrics.put("staffedAgents", totalStaffed);
            queueMetrics.put("notReadyAgents", totalNotReady);
            queueMetrics.put("maxWaitTime", convertSecondsToHoursMinutes(maxWaitSeconds));
            double maxWaitTimePercent = overallMaxWait > 0
                    ? (maxWaitSeconds * 100.0) / overallMaxWait
                    : 0.0;

            if (maxWaitSeconds == overallMaxWait && overallMaxWait > 0) {
                maxWaitTimePercent = 100.0; // handle tie or exact match
            }
            queueMetrics.put("offeredPercent", overallOffered > 0 ? Math.round((totalOffered * 100.0) / overallOffered) : 0.0);
            queueMetrics.put("answeredPercent", overallAnswered > 0 ? Math.round((totalAnswered * 100.0) / overallAnswered) : 0.0);
            queueMetrics.put("abandonedPercent", overallAbandoned > 0 ? Math.round((totalAbandoned * 100.0) / overallAbandoned) : 0.0);
            queueMetrics.put("isMaxWaitTimeLeader", maxWaitSeconds == overallMaxWait);
            queueMetrics.put("maxWaitTimePercent", maxWaitTimePercent);


            Map<String, Object> payload = new HashMap<>();
            payload.put("supervisorId", supervisorId);
            payload.put("skillsets", skillsets);
            payload.put("queueMetrics", queueMetrics);
            payload.put("tenantId", tenantId);

            logger.info("📤 Sending queue metrics for supervisor '{}', tenant '{}'", supervisorId, tenantId);
            eventListener.sendSupervisorQueueMetricsforTenantID("supervisor-queue-metrics-" + supervisorId, payload, tenantId);
        }
    }

//


    private void putToTenantMap(Map<String, Map<String, Integer>> mainMap, String tenantId, String queue, int value) {
        Map<String, Integer> inner = mainMap.get(tenantId);
        if (inner == null) {
            inner = new HashMap<>();
            mainMap.put(tenantId, inner);
        }
        inner.put(queue, value);
    }


    private void sendToAllTenants(Map<String, Map<String, Integer>> mapByTenant, String topicSuffix) {
        mapByTenant.forEach((tenantId, queueData) -> {
            if (queueData != null && !queueData.isEmpty()) {
                eventListener.sendToTenantTopic(tenantId, topicSuffix, queueData);
            }
        });
    }


    public String getMaxWaitTime(String queueID) {
        String maxWaitTime = "00:00:00";
        try {
            Integer intWaitTime = campaignDao.getMaxWaitTime(queueID);
            logger.info("intWaitTime : {}", intWaitTime);
            if (intWaitTime == null) {
                logger.warn("No result found for queueID: {}", queueID);
            } else if (intWaitTime >= 0) {
                maxWaitTime = convertSecondsToHoursMinutes(intWaitTime);
                logger.info("maxWaitTime : {}", maxWaitTime);
            } else {
                logger.warn("Invalid intWaitTime received: {}", intWaitTime);
            }
            logger.info("Final intWaitTime : {}", intWaitTime);
        } catch (Exception e) {
            logger.error("Error in getMaxWaitTime for queueID {}: {}", queueID, e.getMessage(), e);
        }
        return maxWaitTime;
    }

    private String convertSecondsToHoursMinutes(int seconds) {
        if (seconds < 0) {
            return "00:00:00";
        }

        int hours = seconds / 3600;
        int minutes = (seconds % 3600) / 60;
        int secs = seconds % 60;

        return String.format("%02d:%02d:%02d", hours, minutes, secs);
    }


    public void addSkillsetIfNotExists(String newSkillset, String tenantId) {
        try {
            if (newSkillset == null || newSkillset.trim().isEmpty()) {
                logger.warn("Attempted to add null or empty skillset to Redis. Operation skipped.");
                return;
            }

            ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
            String redisKey = "skillsets"; // for all skillsets

            // Fetch the existing set from Redis
            Set<String> setOfQueues = (Set<String>) valueOps.get(redisKey);

            // Initialize if null
            if (setOfQueues == null) {
                logger.info("No existing skillsets found in Redis. Initializing new set.");
                setOfQueues = new HashSet<>();
            }

            newSkillset = buildSkillsetTenantKey(newSkillset, tenantId);

            if (!setOfQueues.contains(newSkillset) && newSkillset!=null) {
                setOfQueues.add(newSkillset);
                valueOps.set(redisKey, setOfQueues);
                logger.info("✅ Added new skillset '{}' to Redis under key '{}'", newSkillset, redisKey);
            } else {
                logger.info("ℹ️ Skillset '{}' already exists in Redis under key '{}'", newSkillset, redisKey);
            }
        } catch (Exception e) {
            logger.error("❌ Error while adding skillset '{}' for tenant '{}': {}", newSkillset, tenantId, e.getMessage(), e);
        }
    }


    public void addSkillsetIfNotExists(String newSkillset) {
        if (newSkillset == null || newSkillset.trim().isEmpty()) {
            logger.warn("Attempted to add null or empty skillset to Redis. Operation skipped.");
            return;
        }

        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();

        // Key for skillsets
        String redisKey = "skillsets";

        // Get the set from Redis
        Set<String> setOfQueues = (Set<String>) valueOps.get(redisKey);

        // Ensure set is initialized
        if (setOfQueues == null) {
            setOfQueues = new HashSet<>();
        }

        // Check if it exists, then add if not
        if (!setOfQueues.contains(newSkillset)) {
            setOfQueues.add(newSkillset);
            valueOps.set(redisKey, setOfQueues, getDurationUntilMidnight()); // update Redis
            logger.info("Added '{}' to skillsets in Redis", newSkillset);
        } else {
            logger.info("'{}' already exists in skillsets", newSkillset);
        }
    }

    @Override
    public List<Map<String, String>> getAgentLiveStatustenantId(String tenantid) {
        List<Map<String, String>> agentStatusList = new ArrayList<>();

        try {
            // Fetch all agents
            List<AgentDetailDTO> agentDetailDTOS = getAllUsers(tenantid);

            agentDetailDTOS.stream()
                    .filter(Objects::nonNull) // skip null AgentDetailDTO
                    .filter(agent -> agent.getAgentRequest() != null // skip if AgentRequest is null
                            && agent.getAgentRequest().getPbxExt() != null
                            && !agent.getAgentRequest().getPbxExt().trim().isEmpty()) // skip null/empty pbxExt
                    .forEach(agent -> {
                        Map<String, String> agentMap = new HashMap<>();
                        agentMap.put("pbxExt", agent.getAgentRequest().getPbxExt());

                        // Set status: Ready if available, else NotReady
                        if (Boolean.TRUE.equals(agent.isAvailable())) {
                            agentMap.put("status", "Ready");
                        } else {
                            agentMap.put("status", "NotReady");
                        }

                        agentStatusList.add(agentMap);
                    });

            logger.info("✅ Successfully processed {} agents with valid PBX extensions.", agentStatusList.size());

        } catch (Exception e) {
            logger.error("❌ Error while fetching agent live statuses: {}", e.getMessage(), e);
            return agentStatusList;
        }

        return agentStatusList;
    }

    @Override
    public List<Map<String, String>> getAgentLiveStatusfortenantid(String tenantId) {
        List<Map<String, String>> agentStatusList = new ArrayList<>();
        List<AgentDetailDTO> agentDetailDTOS = new ArrayList<>();

        try {
            // Fetch all agents
            if (tenantId!=null) {
                agentDetailDTOS = getAllUsers(tenantId);
            }
            else{
                agentDetailDTOS = getAllUsers();
            }

            agentDetailDTOS.stream()
                    .filter(Objects::nonNull) // skip null AgentDetailDTO
                    .filter(agent -> agent.getAgentRequest() != null // skip if AgentRequest is null
                            && agent.getAgentRequest().getPbxExt() != null
                            && !agent.getAgentRequest().getPbxExt().trim().isEmpty()
                            && agent.getAgentRequest().getCurrStatus()!=null
                            && !agent.getAgentRequest().getCurrStatus().trim().isEmpty()
                            && agent.getAgentRequest().getCurrStatus().equalsIgnoreCase("Ready")
                            && agent.isAvailable()
                    )
                    .forEach(agent -> {
                        Map<String, String> agentMap = new HashMap<>();
                        agentMap.put("pbxExt", agent.getAgentRequest().getPbxExt());
                        agentMap.put("userId", agent.getUserId());
                        agentMap.put("status",agent.getAgentRequest().getCurrStatus());
                        agentMap.put("reason",agent.getAgentRequest().getReason());
                        agentMap.put("TenantId",agent.getTenantId());
                        // Set status: Ready if available, else NotReady
//                        if (Boolean.TRUE.equals(agent.isAvailable())) {
//                            agentMap.put("status", "Ready");
//
//                        }
//                        else {
//                            agentMap.put("status", "NotReady");
//                        }

                        agentStatusList.add(agentMap);
                    });

            logger.info("✅ Successfully processed {} agents with valid PBX extensions.", agentStatusList.size());

        } catch (Exception e) {
            logger.error("❌ Error while fetching agent live statuses: {}", e.getMessage(), e);
            return agentStatusList;
        }

        return agentStatusList;
    }

    @Override
    public List<Map<String, String>> getAgentLiveStatusforALL(String tenantId) {
        List<Map<String, String>> agentStatusList = new ArrayList<>();
        List<AgentDetailDTO> agentDetailDTOS = new ArrayList<>();
//        String tenantId = TenantContext.getTenantId();
        try {
            // Fetch all agents
            if (tenantId!=null) {
                agentDetailDTOS = getAllUsers(tenantId);
            }
            else{
                agentDetailDTOS = getAllUsers();
            }

            agentDetailDTOS.stream()
                    .filter(Objects::nonNull) // skip null AgentDetailDTO
                    .filter(agent -> agent.getAgentRequest() != null // skip if AgentRequest is null
                            && agent.getAgentRequest().getPbxExt() != null
                            && !agent.getAgentRequest().getPbxExt().trim().isEmpty()
                            && agent.getAgentRequest().getCurrStatus()!=null
                            && !agent.getAgentRequest().getCurrStatus().trim().isEmpty()
                            && agent.getAgentRequest().getPrevAgentStatus()!=null
                            && !agent.getAgentRequest().getPrevAgentStatus().trim().isEmpty()
                    )
                    .forEach(agent -> {
                        Map<String, String> agentMap = new HashMap<>();
                        agentMap.put("pbxExt", agent.getAgentRequest().getPbxExt());
                        agentMap.put("userId", agent.getUserId());
                        agentMap.put("status",agent.getAgentRequest().getCurrStatus());
                        agentMap.put("reason",agent.getAgentRequest().getReason());
                        agentMap.put("TenantId",agent.getTenantId());
                        agentMap.put("prevStatus",agent.getAgentRequest().getPrevAgentStatus());
                        // Set status: Ready if available, else NotReady
//                        if (Boolean.TRUE.equals(agent.isAvailable())) {
//                            agentMap.put("status", "Ready");
//
//                        }
//                        else {
//                            agentMap.put("status", "NotReady");
//                        }

                        agentStatusList.add(agentMap);
                    });

            logger.info("✅ Successfully processed {} agents with valid PBX extensions.", agentStatusList.size());

        } catch (Exception e) {
            logger.error("❌ Error while fetching agent live statuses: {}", e.getMessage(), e);
            return agentStatusList;
        }

        return agentStatusList;
    }



    @Override
    public void updateAgentRoutingCount(String key, Map<String, Integer> newValues) {
        logger.info("On Redis to update agent routing count for key {} and values {} ",key,newValues);
        if (key == null || key.isEmpty()) {
            logger.warn("updateAgentRoutingCount skipped: key is null or empty");
            return;
        }

        if (newValues == null || newValues.isEmpty()) {
            logger.warn("updateAgentRoutingCount skipped for key={} : newValues is null or empty", key);
            return;
        }

        String redisKey = "CustomerChannel_" + key;

        try {
            // Overwrite existing value with new one
            redisTemplate.opsForValue().set(redisKey, newValues, getDurationUntilMidnight());

            logger.info("Updated agent routing count in Redis. key={}, values={}, expiry={}s",
                    redisKey, newValues, getDurationUntilMidnight().getSeconds());

        } catch (NullPointerException npe) {
            logger.error("NullPointerException in updateAgentRoutingCount: key={}, values={}, error={}",
                    redisKey, newValues, npe.toString(), npe);
        } catch (Exception e) {
            logger.error("Error while updating agent routing count: key={}, values={}, error={}",
                    redisKey, newValues, e.toString(), e);
        }
    }


    public Integer getAgentRoutingCount(String key, String innerKey) {
        logger.info("Fetching agent routing count for redisKey={} and innerKey={}", key, innerKey);

        if (key == null || key.isEmpty()) {
            logger.warn("getAgentRoutingCount skipped: key is null or empty");
            return 0;
        }

        if (innerKey == null || innerKey.isEmpty()) {
            logger.warn("getAgentRoutingCount skipped for redisKey={} : innerKey is null or empty", key);
            return 0;
        }

        String redisKey = "CustomerChannel_" + key;

        try {
            @SuppressWarnings("unchecked")
            Map<String, Integer> existingMap =
                    (Map<String, Integer>) redisTemplate.opsForValue().get(redisKey);

            if (existingMap == null) {
                logger.info("No entry found in Redis for redisKey={}, returning 0", redisKey);
                return 0;
            }

            Integer value = existingMap.getOrDefault(innerKey, 0);

            logger.info("Fetched routing count for redisKey={}, innerKey={} => value={}",
                    redisKey, innerKey, value);

            return value;

        } catch (ClassCastException cce) {
            logger.error("Type mismatch while reading redisKey={}, error={}", redisKey, cce.toString(), cce);
            return 0;
        } catch (Exception e) {
            logger.error("Error while fetching agent routing count: redisKey={}, innerKey={}, error={}",
                    redisKey, innerKey, e.toString(), e);
            return 0;
        }
    }




    @Override
    public String getAgentLiveStatus(String ext) {
        return null;
    }


    @Override
    public String getAgentLiveStatusbyPBX(String ext, String tenantId) {
        try {
            logger.info("🔎 Fetching agent status for extension: {} and TenantId {} ", ext, tenantId);

            // Fetch all agents
            List<AgentDetailDTO> agentDetailDTOS = getAllUsers(tenantId);

            // Find the agent matching the provided extension
            Optional<AgentDetailDTO> matchedAgent = agentDetailDTOS.stream()
                    .filter(Objects::nonNull) // skip null agent objects
                    .filter(agent -> agent.getAgentRequest() != null
                            && agent.getAgentRequest().getPbxExt() != null
                            && agent.getAgentRequest().getPbxExt().equals(ext))
                    .findFirst();

            if (matchedAgent.isPresent()) {
                AgentDetailDTO agent = matchedAgent.get();

                // Determine status based on availability
                String status = Boolean.TRUE.equals(agent.isAvailable()) ? "Ready" : "NotReady";
                logger.info("✅ Found status [{}] for extension: {}", status, ext);
                return status;
            } else {
                logger.warn("⚠️ No agent found for extension: {}", ext);
                return "NotReady";
            }

        } catch (Exception e) {
            logger.error("❌ Error fetching agent status for extension {}: {}", ext, e.getMessage(), e);
            return "Error";
        }
    }


    public Set<String> getSkillsetsFromRedis() {
        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
        Set<String> skillsets = (Set<String>) valueOps.get("skillsets");
        return skillsets != null ? skillsets : new HashSet<>();
    }

    private Duration getDurationUntilMidnight() {
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime midnight = now.toLocalDate().plusDays(1).atStartOfDay();
            logger.info("Current Time {} and Mignight {} ", now, midnight);
            return Duration.between(now, midnight);
        } catch (Exception e) {
            logger.error("❌ Failed to calculate duration until midnight: " + e.getMessage());
            return Duration.ofHours(10);
        }
    }


    public void saveMap(String key, Map<?, ?> map) {
        try {
            if (map == null || map.isEmpty()) {
                logger.warn("Skipping Redis save for key '{}' because map is empty", key);
                return;
            }

            redisTemplate.opsForValue().set(key, map);
            logger.info("Saved Redis key '{}' with {} entries", key, map.size());
        } catch (Exception e) {
            logger.error("Error saving map to Redis for key '{}': {}", key, e.getMessage(), e);
        }
    }


    public <T> T getMap(String key, TypeReference<T> typeRef) {
        try {
            Object obj = redisTemplate.opsForValue().get(key);
            if (obj == null) {
                logger.warn("Redis key '{}' not found or value is null", key);
                return null;
            }

            T result = objectMapper.convertValue(obj, typeRef);
            logger.info("Loaded Redis key '{}' with value of type {}", key, typeRef.getType());
            return result;
        } catch (Exception e) {
            logger.error("Error retrieving map from Redis for key '{}': {}", key, e.getMessage(), e);
            return null;
        }
    }

    @Override
    public String getAgentLiveStatusbyPBX(String pbxExt) {
        return null;
    }

    public Map<String, QueueMetrics> getOverallQueueMetrics(String tenantId) {


        // Fetch fresh data from Redis
        Map<String, QueueMetrics> metricsMap = new HashMap<>();
        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();

        Set<String> setofQueues = (Set<String>) valueOps.get("skillsets");
        if (setofQueues == null) {
            setofQueues = new HashSet<>();
        }

        for (String queue : setofQueues) {
            if (queue != null && (queue.contains(tenantId))) {
                try {
                    Object queueData = valueOps.get(queue);
                    if (queueData instanceof QueueMetrics) {
                        metricsMap.put(queue, (QueueMetrics) queueData);
                        logger.info("✅ Added metrics for queue: {}", queue);
                    } else {
                        logger.warn("⚠️ Data for queue '{}' is not of type QueueMetrics", queue);
                    }
                } catch (Exception e) {
                    logger.error("❌ Error retrieving metrics for queue '{}': {}", queue, e.getMessage(), e);
                }
            } else if (queue != null) {
                logger.debug("⏭️ Skipping queue '{}' as it doesn't match tenant '{}'", queue, tenantId);
            }
        }

        // Update cache

        return metricsMap;
    }


    public Map<String, Object> getTotalQueueMetricsCached(String tenantId) {
        Map<String, QueueMetrics> allQueueMetrics = getOverallQueueMetrics(tenantId); // cached version
        Map<String, Object> overallTotals = new HashMap<>();

        int totalOffered = 0;
        int totalAnswered = 0;
        int totalAgents = 0;
        int totalOnAbandoned = 0;
        int totalWaiting = 0;

        int maxWaitTimeAcrossQueues = 0;

        for (Map.Entry<String, QueueMetrics> entry : allQueueMetrics.entrySet()) {
            String queue = entry.getKey();
            QueueMetrics queueMetrics = entry.getValue();

            int offered = queueMetrics.getOfferedCall();
            int answered = queueMetrics.getAnsweredCall();
            int abandoned = queueMetrics.getAgentOnabonded();
            int waiting = queueMetrics.getWaitingCall();
            int agents = (queueMetrics.getAgentsOnQueue() != null) ? queueMetrics.getAgentsOnQueue().size() : 0;

            totalOffered += offered;
            totalAnswered += answered;
            totalOnAbandoned += abandoned;
            totalWaiting += waiting;
            totalAgents += agents;

            logger.info("From getTotalQueueMetricsCached Queue: {}, Offered: {}, Answered: {}, Abandoned: {}, Waiting: {}, Agents: {}",
                    queue, offered, answered, abandoned, waiting, agents);

            try {
                Integer waitTime = campaignDao.getMaxWaitTime(queue);
                if (waitTime != null) {
                    logger.info("From getTotalQueueMetricsCached Max wait time for queue {}: {} seconds", queue, waitTime);
                    if (waitTime > maxWaitTimeAcrossQueues) {
                        maxWaitTimeAcrossQueues = waitTime;
                    }
                } else {
                    logger.warn("⚠️ Null wait time returned for queue: {}", queue);
                }
            } catch (Exception e) {
                logger.warn("❌ Error fetching max wait time for queue {}: {}", queue, e.getMessage(), e);
            }
        }

        double answeredPercentage = (totalOffered > 0) ? ((double) totalAnswered / totalOffered) * 100 : 0;

        overallTotals.put("totalOfferedCalls", totalOffered);
        overallTotals.put("totalAnsweredCalls", totalAnswered);
        overallTotals.put("answeredPercentage", String.format("%.2f", answeredPercentage));
        overallTotals.put("totalAgents", totalAgents);
        overallTotals.put("totalAbandonedCalls", totalOnAbandoned);
        overallTotals.put("totalWaiting", totalWaiting);
        overallTotals.put("maxWaitTime", maxWaitTimeAcrossQueues);


        return overallTotals;
    }


    public Integer getMaxWaitTimeForQueue(String queue) {
        try {
            String redisKey = "QUEUE_MAX_WAIT_TIME:" + queue;  // Change this key format if needed
            String waitTimeStr = (String) redisTemplate.opsForValue().get(redisKey);

            if (waitTimeStr != null) {
                return Integer.parseInt(waitTimeStr);
            } else {
                logger.debug("No wait time found in Redis for queue: {}", queue);
            }
        } catch (Exception e) {
            logger.warn("Error retrieving max wait time for queue {}: {}", queue, e.getMessage(), e);
        }
        return 0;
    }

//    public void getSupervisorQueueMetricsPayload(String supervisorId) throws Exception {
//        ValueOperations<String, Object> valueOps = redisTemplate.opsForValue();
//
//        // TEMPORARY: Use a hardcoded or known skillset name
//        String skillsetName = "saless"; // <-- You can replace with any skillset for testing
//        logger.info("Using hardcoded skillset '{}' for supervisor '{}'", skillsetName, supervisorId);
//
//        // Fetch all queues from Redis (or wherever you have queue -> skillset mapping)
//        List<String> allQueues = redisTemplate.keys("queue:*").stream()
//                .filter(key -> redisTemplate.opsForHash().get(key, "skillset") != null)
//                .filter(key -> skillsetName.equalsIgnoreCase(
//                        String.valueOf(redisTemplate.opsForHash().get(key, "skillset"))))
//                .map(key -> key.replace("queue:", ""))
//                .collect(Collectors.toList());
//
//        if (allQueues.isEmpty()) {
//            logger.warn("No queues found for supervisor {} under skillset {}", supervisorId, skillsetName);
//            return;
//        }
//
//        // Continue as before...
////        Map<String, QueueMetrics> allQueueMetrics = getOverallQueueMetrics();
//        Map<String, Object> overallTotals = getTotalQueueMetricsCached();
//
//        int overallOffered = (int) overallTotals.getOrDefault("totalOfferedCalls", 0);
//        int overallAnswered = (int) overallTotals.getOrDefault("totalAnsweredCalls", 0);
//        int overallAbandoned = (int) overallTotals.getOrDefault("totalAbandonedCalls", 0);
//
//        List<Map<String, Object>> queueMetricsList = new ArrayList<>();
//
//        for (String queue : allQueues) {
//            QueueMetrics qm = (QueueMetrics) valueOps.get(queue);
////            QueueMetrics qm = allQueueMetrics.get(queue);
//            if (qm != null) {
//                int offered = qm.getOfferedCall();
//                int answered = qm.getAnsweredCall();
//                int abandoned = qm.getAgentOnabonded();
//
//                Map<String, Object> queueData = new HashMap<>();
//                queueData.put("queue", queue);
//                queueData.put("offeredCalls", offered);
//                queueData.put("answeredCalls", answered);
//                queueData.put("abandonedCalls", abandoned);
//                queueData.put("waitingCalls", qm.getWaitingCall());
//                queueData.put("staffedAgents", qm.getAgentsOnQueue() != null ? qm.getAgentsOnQueue().size() : 0);
//                queueData.put("notReadyAgents", qm.getPausedAgents() != null ? qm.getPausedAgents().size() : 0);
//
//                Integer waitSec = campaignDao.getMaxWaitTime(queue);
//                queueData.put("maxWaitTime", convertSecondsToHoursMinutes(waitSec != null ? waitSec : 0));
//
//                // Percentage contribution
//                queueData.put("offeredPercent", overallOffered > 0 ? (offered * 100.0) / overallOffered : 0.0);
//                queueData.put("answeredPercent", overallAnswered > 0 ? (answered * 100.0) / overallAnswered : 0.0);
//                queueData.put("abandonedPercent", overallAbandoned > 0 ? (abandoned * 100.0) / overallAbandoned : 0.0);
//
//                queueMetricsList.add(queueData);
//            }
//        }
//
//        Map<String, Object> payload = new HashMap<>();
//        payload.put("supervisorId", supervisorId);
//        payload.put("skillset", skillsetName);
//        payload.put("queueMetrics", queueMetricsList);
//
//        eventListener.sendSupervisorQueueMetrics("supervisor-queue-metrics-" + supervisorId, payload);
//    }

    public void saveValue(String key, Object value) {
        try {
            redisTemplate.opsForValue().set(key, value);
            int size = (value instanceof Map) ? ((Map<?, ?>) value).size()
                    : (value instanceof Set) ? ((Set<?>) value).size()
                    : -1;
            if (size >= 0) {
                logger.info("✅ Saved Redis key '{}' with {} entries", key, size);
            }
        } catch (Exception e) {
            logger.error("❌ Error saving key '{}' to Redis: {}", key, e.getMessage(), e);
        }
    }

    // Load value from Redis with type
    public <T> T getValue(String key, TypeReference<T> typeRef) {
        try {
            Object obj = redisTemplate.opsForValue().get(key);
            if (obj == null) {
                logger.warn("⚠️ Redis key '{}' not found or value is null", key);
                return null;
            }
            return objectMapper.convertValue(obj, typeRef);
        } catch (Exception e) {
            logger.error("❌ Error retrieving key '{}' from Redis: {}", key, e.getMessage(), e);
            return null;
        }
    }

    public void saveCustomerOnQueueToRedis(String queueName, List<Map<String, String>> newCustomerOnQueue) {
        logger.info("Saving customer on queue [{}] to Redis...", queueName);
        try {
            if (queueName == null || queueName.trim().isEmpty() || newCustomerOnQueue == null || newCustomerOnQueue.isEmpty()) {
                logger.warn("⚠️ Invalid queue name or empty new customer list. Skipping Redis update.");
                return;
            }

            String redisKey = getRedisKey(queueName);

            // Step 1: Fetch existing data from Redis
            List<Map<String, String>> existingList = getCustomerOnQueueFromRedis(queueName);

            // Step 2: Build a fast lookup map from existing data
            Map<String, Map<String, String>> conferenceMap = new HashMap<>(Math.max(existingList.size(), 16));
            for (Map<String, String> existingCustomer : existingList) {
                String confId = existingCustomer.get("conferenceId");
                if (confId != null && !confId.trim().isEmpty()) {
                    conferenceMap.put(confId, existingCustomer);
                }
            }

            // Step 3: Merge new data into the map (update or add)
            for (Map<String, String> newCustomer : newCustomerOnQueue) {
                String confId = newCustomer.get("conferenceId");
                if (confId != null && !confId.trim().isEmpty()) {
                    // Overwrite if exists, else insert
                    conferenceMap.put(confId, newCustomer);
                }
            }

            // Step 4: Save back to Redis as a list
            redisTemplate.opsForValue().set(redisKey, new ArrayList<>(conferenceMap.values()));
            logger.info("✅ Redis updated for key [{}] with {} customer(s).", redisKey, conferenceMap.size());

        } catch (Exception e) {
            logger.error("🔥 Failed to update Redis for queue [{}]: {}", queueName, e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, String>> getCustomerOnQueueFromRedis(String queueName) {
        logger.info("Getting customer on queue [{}] from Redis...", queueName);
        List<Map<String, String>> customerOnQueue = new ArrayList<>();

        try {
            if (queueName == null || queueName.trim().isEmpty()) {
                logger.warn("⚠️ Queue name is null or empty. Cannot fetch from Redis.");
                return customerOnQueue;
            }

            String redisKey = getRedisKey(queueName);

            // Fetch from Redis
            Object redisData = redisTemplate.opsForValue().get(redisKey);

            if (redisData != null && redisData instanceof List) {
                customerOnQueue = (List<Map<String, String>>) redisData;
                logger.info("✅ Retrieved {} customer(s) from Redis for key [{}]", customerOnQueue.size(), redisKey);
            } else {
                logger.info("ℹ️ No customer data found in Redis for key [{}]. Returning empty list.", redisKey);
            }

        } catch (Exception e) {
            logger.error("🔥 Failed to fetch customerOnQueue from Redis for queue [{}]: {}", queueName, e.getMessage(), e);
        }

        return customerOnQueue;
    }


}
