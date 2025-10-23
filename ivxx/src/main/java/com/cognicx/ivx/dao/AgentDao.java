package com.cognicx.ivx.dao;

import com.cognicx.ivx.Request.AgentRequest;
import com.cognicx.ivx.Request.CallBackScheduleRequest;
import com.cognicx.ivx.Request.MusicAddRequest;
import com.cognicx.ivx.Dto.AgentCallSummaryDto;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.websocket.MissedCallEvent;
import com.cognicx.ivx.websocket.NotificationEvent;

import java.util.List;

public interface AgentDao {

    boolean createCallbackSchedule(CallBackScheduleRequest callBackScheduleRequest);

    String agentAsteriskCampaignbasedLogin(AgentRequest agentRequest);

    boolean holdMusicAdd(MusicAddRequest musicAddRequest);

    List<Object[]> getCampaignDetforAgent(String userGroup, String userType);

    List<String> getDialplanList();

    List<String> getCampaignbyDialplan(String dialplan);

    String agentAsteriskMultiaction(AgentRequest agentRequest);

    //  CustomerRequest createCustomer(CustomerRequest customerRequest);
    String updateAgentStatus(AgentRequest userStatusRequest);

    List<AgentStatusRequest> getAgentStatusList();

    List<NotReadyRequest> getNotReadyStatusList();

    AgentInteractionRequest saveAgentInteraction(AgentInteractionRequest agentInteractionRequest);

    List<AgentInteractionRequest> getAgentInteractionList(String agentId,String tenantId,PageRequest request);

    String updateDispositonInagentInteraction(AgentDisposition agentDisposition);

    AgentActivityRequest saveAgentActToInteraction(AgentActivityRequest agentActivityRequest);

    List<String> getDispositionListforAgent(String disposition);

    List<Object[]> getDispositionCodeDetail(String dispId);

    boolean agentHangUp(AgentHangUpReq agentHangUpReq);

    boolean updateAgentDetailsBasedOnSupervisor(String supervisor);

    boolean agentMobileUserHangUp(AgentHangUpReq agentHangUpReq);

    List<Object[]> getSkillsetList(String pbxExt);

    String getDisposition(String skillSetName);

    String agentAsteriskMultiLogin(AgentRequest agentRequest);

    List<AgentInteractionRequest> filterAgentInteraction(FilterRequest filterRequest);

    List<String> getDispositionList();

    String getAudioFile(String id);

    List<CustomerInteraction> customerInteraction(String customerNo);



    List<Object[]> dayActivity(String supervisor);

    AgentStateRequest getAgentStatus(String loginID);

    String getRole(String loginId);

    boolean notificationClear(String id, String userId);

    boolean missedCallClear(String id, String userId);

    boolean missedCallStore(MissedCallEvent missedCallEvent);

    boolean notificationStore(NotificationEvent notificationEvent);

    List<MissedCallEvent> getAllMissedCalls(String userId);

    List<NotificationEvent> getAllNotifications(String userId);

    QueueDetails getQueueNameDet(String queueId);

    String getSupervisor(String loginId);

    String getListOfAgentSummaryCount(String agentId);

    String getLeastStatus(String pbxExt);

    String getListCountforFilter(FilterRequest filterRequest);

    boolean uiLogs(UILogs uiLogs);

    List<String> getSupervisorList(String userId);

    List<AgentInteractionRequest> filterAgentInteractionforall(FilterRequest filterRequest);

    List<AgentInteractionRequest> getAgentInteractionListForAll(String agentId,String tenantId, PageRequest request);

    AgentQueueStatus agentQueueStatus(AgentQueueRequest status);

    AgentSuperHangup agentSuperhangUp(AgentSuperHangup status);

    List<AgentInteractionRequest> searchBarNumber(String number);

    AgentInteractionRequest getAgentInteraction(String callUniqueId);



    boolean updateIsTranscript(String callUniqueId);

    AgentCallHistory getAgentCallHistory(String pbxExt);

    String updateDispositonInagentInteractionSP(AgentDisposition agentDisposition);

    String getAudioFilebyAMI(String id);

    AiAgentTransferRequest getAiAgentTransfer(String callUuid);

    boolean updateAiAgentTransfer(AiAgentTransferRequest aiAgentTransferRequest);
    
    public AgentCallSummaryDto getAgentCallSummary(String agentId);

    String audioSocketApiHandling(String customerNo, String actionId);
    
    List getAgentIdsForSupervisor(String agentId);

    List<AgentInteractionRequest> getAgentInteractionListQA(String tenantId, PageRequest request);
}
