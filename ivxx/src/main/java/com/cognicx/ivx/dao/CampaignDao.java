package com.cognicx.ivx.dao;

import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import com.cognicx.ivx.Dto.*;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.asterisk.customEvent.direct_inbound_call;
import com.cognicx.ivx.model.VdnQueue;
import com.cognicx.ivx.response.LeadResponse;
import com.cognicx.ivx.response.QueueEvent;
import org.asteriskjava.manager.event.QueueMemberAddedEvent;
import org.asteriskjava.manager.event.QueueMemberPauseEvent;
import org.asteriskjava.manager.event.QueueMemberStatusEvent;

public interface CampaignDao {

    String createCampaign(CampaignDetRequest campaignDetRequest) throws Exception;

    Map<String, List<CampaignWeekDetRequest>> getCampaignWeekDet();
    
    Map<String, List<CampaignWeekDetRequest>> getCampaignWeekDet_T();

    List<Object[]> getCampaignDet(String userGroup);

    List<Object[]> getCampaignDet();

    boolean updateCampaignstatusOnComplete(String campaignId);

    boolean updateCampaign(CampaignDetRequest campaignDetRequest) throws Exception;

    boolean startResumeCampaignStatus(String campaginId, String frontStatus) throws Exception;

    boolean stopPauseCampaignStatus(String campaginId, String frontStatus) throws Exception;


    boolean updateCallDetail(UpdateCallDetRequest updateCallDetRequest) throws Exception;

    boolean createContact(ContactDetDto contactDetDto) throws Exception;

    Map<String, List<ContactDetDto>> getContactDet();


    boolean validateCampaignName(CampaignDetRequest campaignDetRequest);

    List<Object[]> getSummaryReportDet(ReportRequest reportRequest);

    List<Object[]> getSmsReportDet(ReportRequest reportRequest);
    //   public List<String> IsCallQueueAbandoned(String actionid);

    List<Object[]> getContactDetailReport(ReportRequest reportRequest);

    Map<String, List<Map<Object, Object>>> getCallRetryDetail(List<String> contactIdList);

    Map<String, List<Map<Object, Object>>> getCallRetryDetailAll(List<String> contactIdList);

    List<Object[]> getUploadHistory(ReportRequest reportRequest);

    boolean deleteContactByHistory(UpdateCallDetRequest updateCallDetRequest) throws Exception;

    Integer getTotalContactNo(String HistoryId);

    BigInteger insertUploadHistory(UploadHistoryDto uploadHistoryDto) throws Exception;

    List<CustomerDataDto> getCustomerData();

    List<RetryDetailsDet> getCallRetryDetails(String contact_id);

    RetryCountDto getRetryReport(ReportRequest reportRequest);

    RetryCountDto getRetryReport(ReportRequest reportRequest, String userGroup);

    List<Object[]> getLeadWiseSummary(ReportRequest reportRequest);

    List<Object[]> getLeadWiseSummary(ReportRequest reportRequest, String userGroup);

    List<Object[]> getCallVolumeReport(ReportRequest reportRequest);

    List<Object[]> getCallVolumeReport(ReportRequest reportRequest, String userGroup);

    boolean createDummyContact(ContactDetDto contactDetDto) throws Exception;

    //Added on 05/02/2024
    boolean getCampaignActiveStatus(CampaignDetRequest campaignActive);

    boolean getCampaignStatus(String campaignStatus);
  
    
    boolean getCampaignStatus_T(String campaignStatus,String tenantId);


    String getFrontCampaignStatus(CampaignStatus campaignStatus);

    String getFrontCampaignStatus(String campaignStatus);
    //Added on 14/02/2024
    
    
    String getFrontCampaignStatus_T(String campaignStatus,String tenantId);


    boolean insertCampaignStatus(CampaignDetRequest campDetRequest) throws Exception;

    boolean updateCampaignStatus(CampaignDetRequest campDetRequest) throws Exception;

    boolean updateCampaignStatusUploadContact(String campaignId) throws Exception;

    public Map<String, Integer> getETC(String campaignId,String tenantId) throws Exception;

    List<Object[]> getCampaignDetForRT(PageRequest pageRequest,String userGroup) throws Exception;

    List<Object[]> getCampaignDetForRT(PageRequest request);

    Integer getCampaignBasedContactCount(String campaignName,String tenantId) throws Exception;

    Integer getCampaginBasedContactStatus(String campaignName,String TenantId, String disposition) throws Exception;

//	boolean updateActiveContDetails(String calluid,String status,String productid,String connectedlinenum,String errorcode) throws Exception;
//
//	boolean insertActiveContDetails(String calluid,String status,String productid,String connectedlinenum) throws Exception;

//	Integer getActiveContDetails(String campaignID) throws Exception;

    Integer getActiveContErrorDetails(String campaignName,String tenantId, String[] errorcodes) throws Exception;

    boolean insertSurveyContactDet(Map<String, Object> mapSurveyContact) throws Exception;

    boolean createDnc(DNCDetRequest dNCDetRequest);

    List<Object[]> getdnsDet();

    boolean updateDns(DNCDetRequest dNCDetRequest);

    boolean createContactone(DncContactDto contactDetDto);

    Integer getCampBasedDNCSize(String campaignId,String tenantId);

    List<String> getCampaignBasedDNClist(String dncID);

    Map<String, List<SurveyContactDetDto>> getSurveyContactDet();

    int getCountToCall(String productID);

    boolean updateActiveContDetails(String calluid, String status, String productid, String connectedlinenum, String errorcode, String campaignName) throws Exception;

    boolean insertActiveContDetails(String calluid, String status, String productid, String connectedlinenum, String campaignName) throws Exception;

    Integer getActiveContDetails(String campaignID,String TenantId) throws Exception;

    Integer getCompletedCountDetails(String campaignName,String tenantId, Integer campaigncount) throws Exception;

    boolean DeleteContact(DncContactDto contactDetDto);

    boolean updateDeviceEvent(String state, String extn) throws Exception;

    boolean updateAgentLoginDetail(String state, String extn) throws Exception;

    boolean updateAgentLogoutDetail(String state, String extn) throws Exception;

    String getIdleAgentExtn() throws Exception;

    String getExtn() throws Exception;

    String getCampaignCompletedTimeRT(String campaign_id,String tenantId) throws Exception;

    String getDNCIDusingCampaignID(String campaignID);

    Integer getCampRetryCount(String campaignId,String tenantId);

    String getCampIdbasedonactionId(String actionId);

    String getLanguageBasedonActionId(String actionId);

    boolean updateSMSStatus(String actionId);

    boolean updateContactDetail(String campaignId, String contactNo, String actionId, String callStatus);

    boolean updateDynContactDetail(String campaignId, String contactNo, String actionId, String callStatus, String uniqueID);

    boolean updateDynContactDetail_T(String campaignId,String tenantId, String contactNo, String actionId, String callStatus, String uniqueID);


    int getinProgressCallCount(String campaignId);

    int getinProgressCallCount_T(String campaignId,String tenantId);

    boolean checkContactIsHangUp(String actionId, String phone);

    List<SurveyContactDetDto> getContactDetRetry(String campaignId, String retryCount);

    List<DynamicContactDetDto> getDynContactDetRetry(Map<String, String> mapDynamicMapField, String campaignId, String retryCount);

    List<DynamicContactDetDto> getDynContactDetRetry_T(Map<String, String> mapDynamicMapField, String campaignId,String tenantId, String retryCount);

    List<Object[]> getSmswebReportDet(String actionID);

    boolean updateNTCStatus(String campaginId);

    boolean updateNTCStatusbyActionId(String actionid);
    
    

    List<Object[]> makeInprogressintoNoAnswer(String campaignId);
    
    List<Object[]> makeInprogressintoNoAnswer_T(String campaignId,String tenantId);


    boolean saveRetryDetails(RetryDetailsDet retryDetailsDet, String campaignId, String actionId);

    Timestamp getRTCampaignStartDate(String campaignID, String TenantID);

    boolean updateNTCStatusinRetryDet(String campaign_id);

    boolean createDynamicContact(DynamicContactDetDto contactDetDto, Map<String, String> mapDynamicMapFields) throws Exception;

    List<Object[]> getContMappingDet(String account) throws Exception;
    
    List<Object[]> getContMappingDet_T(String account) throws Exception;


    List<DynamicContactDetDto> getDynamicContactDet(Map<String, String> mapDynamicFields, String campaign_id);

    List<DynamicContactDetDto> getDynamicContactDet_T(Map<String, String> mapDynamicFields, String campaign_id,String tenantId);

    boolean updateAgentDynamicContact(String actionId, String customer_mobile_number, String agent_userid, String campaignId);
    boolean updateAgentDynamicContactsBatch(List<DynamicContactDetDto> contactList);

    //List<DynamicContactDetDto> getAgentBasedContactDetail(Map<String,String> mapDynamicFields, String campaign_id,String agent_userid);
    //Map<String,List<DynamicContactDetDto>> getPreviewAgentBasedContactDetail(Map<String,String> mapDynamicFields, String agent_userid);
    Map<String, List<DynamicContactDetDto>> getcampBasedAssignedContactDetail(Map<String, String> mapDynamicFields, String campaign_id);
    //List<DynamicContactDetDto> getPreviewAgentBasedContactDetail(Map<String,String> mapDynamicFields, String agent_userid);

    //Map<String, List<DynamicContactDetDto>> getPreviewAgentBasedContactDetail(Map<String,String> mapDynamicFields,String agent_userid);
    //List<DynamicContactDetDto> getPreviewAgentBasedContactDetail(Map<String,String> mapDynamicFields,String agent_userid);
    boolean updateAssignedAgentDynamicContact(String actionId, String agent_userid, String campaign_id, String customer_mobile_number);

    Map<String, List<DynamicContactDetDto>> getSupervisorAgentContactDet(Map<String, String> mapDynamicFields, String agent_userid);

    boolean updateQueueMemberEvent(QueueMemberStatusEvent event);

    public String getAvailAgentFromQueue(String queue);

    public Integer getAgentAvailableCount(String queue);

    boolean insertQueueAgentDetails(QueueMemberStatusEvent event) throws Exception;

    boolean insertQueueMemberAddedEvent(QueueMemberAddedEvent event) throws Exception;
    DynamicContactDetDto getCustomerDetail(String customerNumber);

    boolean updateLeadDelinquentDetail(DynamicContactDetDto dynamicContactDetDto);

    List<DynamicContactDetDto> getLeadDelinquentDetail(Map<String, String> mapDynamicMapField, String actionId);

    List<DynamicContactDetDto> getSupervisorAgentContactDetail(Map<String, String> mapDynamicMapField, String supervisor);

    List<LeadResponse> getLeadDelinquentDetails(Map<String, String> mapDynamicMapField, String actionId);

    List<VdnQueue> getVdnQueueIdList();

    boolean schedulerStatus(String campaignId, String status, String tenantId);

    boolean statusCampaign(String campaignId, String status, String tenantId);

    String noOflinesUsed(String tenantId);

    List<DynamicContactDetDto> getDynContactscheduledList(Map<String, String> mapDynamicMapField, String campaignId, String retryCount);

    List<DynamicContactDetDto> getDynContactscheduledList_T(Map<String, String> mapDynamicMapField, String campaignId,String tenantId, String retryCount);

    Map<String, String> getCustomerDetailbyDynamic(Map<String, String> mapDynamicMapField, String customerNumber);

    List<Object[]> getCampaignDetActiveStatus();
    
    List<Object[]> getCampaignDetActiveStatus_T();

//	List<LeadResponse> getLeadDelinquentDetails(Map<String, String> mapDynamicMapField, String actionId);
//	List<DynamicContactDetDto>
//	 getLeadDelinquentDetail(Map<String, String> mapDynamicMapField, String actionId);

    boolean queueenterdetails(String customerphone, String actionid, String uniqueid, String campaignname, String queueid, String callmode, String queueentertime,String tenantId) throws Exception;

    boolean dialagentdetails(String customerphone, String actionid, String uniqueid, String campaignname, String queueid, String callmode, String dialstarttime, String connectedagentextn,String skillset,String tenantId) throws Exception;

    boolean connectagentdetails(String customerphone, String actionid, String uniqueid, String campaignname, String queueid, String callmode, String callconnecttime, String connectedagentextn, String SLAmet, String queuewaittime,String tenantId) throws Exception;

    boolean customerdisconnectdetails(String customerphone, String actionid, String uniqueid, String campaignname, String queueid, String callmode, String calldisconnect, String isabondoned,String tenantId);
    boolean customerdisconnectAbnddetails(String customerphone, String actionid, String uniqueid, String campaignname, String queueid, String callmode, String calldisconnect, String isabondoned,String queuewaittime,String tenantId);
    
    public Integer getMaxWaitTime(String queueid) throws Exception;

    public Timestamp getQueueConnectedTime(String actionid, String uniqueid);

    public Integer getQueueSLA(String queueID);

    public Integer getQueueSLA(String queueID,String tenantId);

    public Integer getOfferedCalls(String queueID, String startDate, String endDate);

    public Integer getSLAMetCalls(String queueID, String startDate, String endDate);

    String getSkillSetName(String queueId);

    List<Object[]> getTopRankedAgentId();

    Integer getACDOfferedCalls(String acdStartdate, String acdEndDate);

    //boolean updateadanoneddetails(String customerphone, String actionid, String uniqueid);

    public List<Object> getUserGroupDetails();

    boolean insertCDR(CampaignDetRequest campaigDetRequest, DynamicContactDetDto dynamicContactDetDto, String uniqueId);

    boolean updatecdrdetail(UpdateCallDetRequest updateCallDetRequest);

    public String getAvailAgentFromQueueProgressive(String queue);

    List<DncContactDto> getDNCdetail(String dncId);

    public List<Object> getAgentBasedCampaginIDs(String agentID);

    public List<Object> getSupervisorBasedAgents(String supervisor);

    public List<Object[]> getCampaignStartEndDate(String campaign_id);

    List<DynamicContactDetDto> getPreviewAgentBasedContactDetail(Map<String, String> mapDynamicFields, String agent_userid, List<String> listApplicableCamp);

    boolean insertQueuePausedAgentDetails(QueueMemberPauseEvent event);

    public String inQueueAbandoned(String actionid);

    public String IsCallQueueAbandoned(String actionid);

    //   public String IsCallQueueAbandoned(String queueid);
    public boolean updateadanoneddetailsinCOnt(String actionid, String uniqueid,String tenantId);

    public boolean updateadanoneddetailsincdr(String actionid, String uniqueid,String tenantId);

    boolean isContactthere(DncContactDto contactDetDto);

    boolean getAgentStatus(String agentExtn);

    boolean insertQueuetimeCDR(String actionid, String uniqueid, String queuewaittime,String tenantId);

    boolean updatedCallRetry(String actionid, String uniqueid,String tenantId);

    String getAvailAgentFromQueueProgressiveScheduled(String queue);

    boolean executeFetchAndIterateAgents(java.util.Date startDate, java.util.Date endDate);
    boolean executeFetchAndIterateAgentsSLA(java.util.Date startDate, java.util.Date endDate);
    boolean deleteAgentMetricsOldMonthRecords(java.util.Date startDate, java.util.Date endDate);
    Integer getagentconnectedcalls(String campaignName,String tenantId, String answered);

    Integer getbeforequeuedisconnectedcalls(String campaignName,String tenantId, String answered);

    boolean updateNTCStatusinCDR(String campaignId);

    Integer getCampaginAnsweredBasedContactStatus(String campaignName,String tenantId, String answered);
    boolean insertOrUpdateQueueData(String queueName,Map<String, Integer> queueMetrics,String recUpdatedDateTime) throws Exception;
    List<QueueData> getAllQueueData(String recUpdatedDateTime) throws Exception;


    boolean getCampaignisPreview(String string);

    List<CampaignLiveStatus> getCampaignisPreviewList();

    String isIVRCampaign(String campaignId);

    Map<String, String> tablePurging();

    List<Map<String, Object>> deleteOldRecords();

    boolean updateLastExecutionTimeInDB(long currentTime);

    long getLastExecutionTimeFromDB();

    String getSLAGOAL(String skillName);

    Object getRealTimeDataCount(String reportRequest);

    Object getRealTimeDataCountALL();

    Object getSummaryReportDetCount(ReportRequest userGroup);

    Object getContactDetailReportCount(ReportRequest userGroup);

    List<String> getSkillIIdbyQueueId(String skillsetId);

    String getSkillSetbyID(String key);

    public boolean isPresent(String name,String table);

    boolean updateCallDetailbySP(UpdateCallDetRequest updateCallDetRequest);

    boolean updateCallStatus(String destinationChannel,String dialStatus,String actionId);

    QueueConfig getQueueConfig(String queueName);

    String getStrategy(String campaignId);

    InboundRouteConfig getInboundRouteConfig(String id);

    int updateRecording(String channel, String filename, String actionId);

    boolean originateActionFailed(String actionId);

	String inboundCRMInsertorUpdate(direct_inbound_call callDial);
	
	public List<String> getMobileNumbers(String campaignId);
	
	 public SkillsetInfo fetchAndCacheSkillset(String normalizedDid);
	
	 int insertDialplanCallLog(String actionId, Timestamp enterIntoSystem, Timestamp disconnectTime, String workStatus, String channel, String customerNo);

	Map<String, Map<String, List<String>>> getSupervisorSkillsets(String tenantId);

    List<QueueEvent> getQueueEventsWithFilter(QueueDetailRequest request);

    String getQueueDetailsCount(QueueDetailRequest request);

    String getNextSurveycdn();

    void processAbandonedCall(String actionId);

    boolean isTransferToPhysicalAgent(String channel);

    List<TenantDTO> getTenantIdDetail();

    String getTenantIdbyActionId(String actionID);

    Integer getCampaginBasedContactStatusabnd(String campaignName, String tenantId, String abandoned, String aFalse);
    List<DynamicContactDetDto> getNewContactsForPreview(int count,String campaignid);
    boolean assignContactsToAgent(String agentUserId, List<DynamicContactDetDto> newContacts,String campaignid);
    
    List<String> getAgentsWithNewContacts(String tenantId,String campaignId);
void createDynamicContactsBatch(List<DynamicContactDetDto> contacts, Map<String, String> mappingFields, boolean isIVR) throws Exception;

public void bulkInsertDynamicContacts(List<DynamicContactDetDto> contactList, Map<String, String> mapDynamicMapFields) throws Exception ;


boolean unassignContactsByAgentAndCampaign(String agentId, String campaignId);




}
