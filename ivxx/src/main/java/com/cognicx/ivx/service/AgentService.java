package com.cognicx.ivx.service;

import com.cognicx.ivx.Dto.AgentCallSummaryDto;
import com.cognicx.ivx.Dto.AgentDetailDTO;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.Request.AgentSocketRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;


public interface AgentService {
    ResponseEntity<GenericResponse> createCallbackSchedule(CallBackScheduleRequest callBackScheduleRequest);

    ResponseEntity<GenericResponse> agentAsteriskCampaignbasedLogin(AgentRequest agentRequest);

    ResponseEntity<GenericResponse> holdMusicAdd(MusicAddRequest musicAddRequest);

//    AgentStatusUpdateRequest updateAgentStatus(AgentStatusUpdateRequest userStatusRequest) throws Exception;

    ResponseEntity<GenericResponse> getCampaignDetail(String userGroup,String userType);

    ResponseEntity<GenericResponse> getDialplanList();

    ResponseEntity<GenericResponse> getCampaignbyDialplan(String dialplan);

    ResponseEntity<GenericResponse> agentAsteriskMultiLogin(AgentRequest agentRequest);

    //CustomerRequest createCustomer(CustomerRequest customerRequest);
    String updateAgentStatus(AgentRequest userStatusRequest) throws Exception;

    List<AgentStatusRequest> getAgentStatusList();

    List<NotReadyRequest> getNotReadyStatusList();

    AgentInteractionRequest saveAgentInteraction(AgentInteractionRequest agentInteraction) throws Exception;

    List<AgentInteractionRequest> getAgentInteractionList(String agentId,PageRequest request);

    String updateDispositonInagentInteraction(AgentDisposition agentDisposition);
    AgentActivityRequest saveAgentActToInteraction(AgentActivityRequest activityDetails);

    ResponseEntity<GenericResponse> getDispositionListforAgent(String pbxExt);

    ResponseEntity<GenericResponse> agentHangUp(AgentHangUpReq agentHangUpReq);

    ResponseEntity<GenericResponse> agentMobileUserHangUp(AgentHangUpReq agentHangUpReq);

    ResponseEntity<GenericResponse> getDispositionList(String disId);
    ResponseEntity<GenericResponse> getDispositionList();

    ResponseEntity<GenericResponse> filterAgentInteraction(FilterRequest filterRequest);

    String getAudioFile(String id);

    ResponseEntity<GenericResponse> customerInteraction(String customerNo);

    ResponseEntity<GenericResponse> dayActivity(String supervisor);


    public void agentStatusForWebSocket(String loginId,String status,AgentStateRequest stateRequest);

    public void userNotificationListener(String loginID, String message);
    public void userNotificationListener(String loginID, String message,String tenantId);
    ResponseEntity<GenericResponse> notificationClear(String id,String userId);

    ResponseEntity<GenericResponse> missedCallClear(String id, String userId);

    ResponseEntity<GenericResponse> getAllNotifications(String userId);

    ResponseEntity<GenericResponse> getAllMissedCalls(String userId);

    String agentAsteriskMultiLoginforlogout(AgentRequest agentRequest);

    String getSupervisor(String loginId);

    String getListOfAgentSummaryCount(String agentId);

    String getLeastStatus(String pbxExt);

    void sendAgentStatusOnly(String loginId, AgentSocketRequest agentSocketRequest);

    ResponseEntity<GenericResponse> getListCountforFilter(FilterRequest filterRequest);

    ResponseEntity<GenericResponse> uiLogs(UILogs uiLogs);

    ResponseEntity<GenericResponse> filterAgentInteractionforAll(FilterRequest filterRequest);

    List<AgentInteractionRequest> getAgentInteractionListforall(String agentId, PageRequest request);

    ResponseEntity<GenericResponse> agentQueueStatus(AgentQueueRequest status);

    List<AgentCampaignDetRequest> getCampaignDetListForAgent(String pbxExt, String pbxExt1);

    ResponseEntity<GenericResponse> agentSuperhangUp(AgentSuperHangup status);

    ResponseEntity<GenericResponse> searchBar(String number);

    ResponseEntity<GenericResponse> getAgentInteraction(String callUniqueId);

    ResponseEntity<GenericResponse> updateTranscript(String callUniqueId);

    AgentCallHistory getAgentCallHistory(String pbxExt);

    List<AgentDetailDTO> getAllUsers();

    ResponseEntity<GenericResponse> getAgentLiveStatus(String tenantId);

    String getAudioFilebyAMI(String id);

    ResponseEntity<GenericResponse> updateAiAgentTransfer(AiAgentTransferRequest aiAgentTransferRequest);

    ResponseEntity<GenericResponse> getAiAgentTransfer(String callUuid);
    
    ResponseEntity<GenericResponse> getAgentLiveStatusbyPBX(String pbxExt,String tenantId);
    
    ResponseEntity<GenericResponse> getSummary(String agentId);

    String audioSocketApiHandling(String customerNo, String actionId);

    ResponseEntity<GenericResponse> getAgentLiveStatusforALL(String tenantId);

    List<AgentInteractionRequest> getAgentInteractionListforallforAI(PageRequest request);
    List<String> getAgentIdsForSupervisor(String supervisorId);

    List<AgentInteractionRequest> getAgentInteractionListQA(PageRequest request);
}
