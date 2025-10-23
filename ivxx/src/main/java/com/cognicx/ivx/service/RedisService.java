package com.cognicx.ivx.service;

import com.cognicx.ivx.Dto.AgentDetailDTO;
import com.cognicx.ivx.Dto.QueueMetrics;
import com.cognicx.ivx.Request.AgentRequest;
import com.cognicx.ivx.Request.UserManagementDetRequest;
import com.fasterxml.jackson.core.type.TypeReference;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;

public interface RedisService {
    String createUser(UserManagementDetRequest userDetRequest);

    String updateAgent(UserManagementDetRequest userDetRequest);

    UserManagementDetRequest getUserByPbxExtn(String pbxExtn);

    boolean updateRedisKey(String redisSkillset, AgentRequest agentRequest);

    boolean createRedisKey(String redisSkillset, AgentRequest agentRequest);

    boolean checkIsAlreadythere(String redisSkillset);

    AgentDetailDTO retrieveAgentRedis(String redisKey);

    boolean storeAgent(String redisKey, AgentDetailDTO agentDataRedis);



    boolean storeQueueInfo(String queueName, QueueMetrics queueMetrics);



    Integer getAgentAvailableCount(String queue);
    
    Integer getAgentAvailableCount_T(String queue);


    boolean agentLiveStatus(String device, String state);

    List<AgentDetailDTO> getAllUsers();

    List<AgentDetailDTO> getAllUsers(String tenantId);

    public void updateQueueMetrics(String queueName, String fromStatus, String skillsetName,String waitCount,String tenantId )throws Exception ;

    AgentDetailDTO getUserDetail(String device);

    String updateAgentStatusasOffline(String device);

    String cleanSkillset();

    void addSkillsetIfNotExists(String skillName);
    void addSkillsetIfNotExists(String skillName,String tenantId);

    List<Map<String, String>> getAgentLiveStatusfortenantid(String tenantId);

    String getAgentLiveStatus(String ext);
    void pushData();

    void saveMap(String key, Map<?, ?> map);

    <T> T getMap(String key, TypeReference<T> type);
    
    String getAgentLiveStatusbyPBX(String pbxExt);


    
    List<Map<String, String>> getCustomerOnQueueFromRedis(String queue);

    void saveCustomerOnQueueToRedis(String queueName,List<Map<String, String>> customerOnQueue);
    
    public List<Map<String, String>> getAgentLiveStatustenantId(String tenantid);
    
    public String getAgentLiveStatusbyPBX(String ext,String tenantId) ;

    List<Map<String, String>> getAgentLiveStatusforALL(String tenantId);

    void updateAgentRoutingCount(String customerChannel, Map<String, Integer> stringIntegerMap);
}
