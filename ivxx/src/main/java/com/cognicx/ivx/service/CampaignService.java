package com.cognicx.ivx.service;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;

import com.cognicx.ivx.Dto.*;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.asterisk.customEvent.direct_inbound_call;

import com.cognicx.ivx.response.QueueEvent;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;

import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.response.GenericResponseReport;

public interface CampaignService {

	ResponseEntity<GenericResponse> createCampaign(CampaignDetRequest campaignDetRequest);

	ResponseEntity<GenericResponse> getCampaignDetail(String userGroup);

	ResponseEntity<GenericResponse> updateCampaign(CampaignDetRequest campaignDetRequest);

	ResponseEntity<GenericResponse> startResumeCampaignStatus(String campaginId,String frontStatus);
	ResponseEntity<GenericResponse> stopPauseCampaignStatus(String campaginId,String frontStatus);
	ResponseEntity<GenericResponse> updateCallDetail(UpdateCallDetRequest updateCallDetRequest);

	boolean createContact(ContactDetDto contactDetDto);

	List<CampaignDetRequest> getCampaignDetList(String userGroup);

	List<CampaignDetRequest> getCampaignDetList();
	List<CampaignRealTimeDashboard> getRealTimeDashboard(PageRequest request);

	Map<String, List<ContactDetDto>> getContactDet();

	ResponseEntity<GenericResponse> validateCampaignName(CampaignDetRequest campaignDetRequest);

	ResponseEntity<GenericResponseReport> summaryReport(ReportRequest reportRequest);
	ResponseEntity<GenericResponseReport> smsReport(ReportRequest reportRequest);
	ResponseEntity<GenericResponseReport> detailReport(ReportRequest reportRequest);

	ResponseEntity<InputStreamResource> downloadDetailReport(ReportRequest reportRequest);

	ResponseEntity<InputStreamResource> downloadSummaryReport(ReportRequest reportRequest);
	ResponseEntity<InputStreamResource> downloadsmsReport(ReportRequest reportRequest);


	ResponseEntity<GenericResponse> getUploadHistory(ReportRequest reportRequest);

	ResponseEntity<GenericResponse> deleteContactByHistory(UpdateCallDetRequest updateCallDetRequest);

	BigInteger insertUploadHistory(UploadHistoryDto uploadHistoryDto);

	List<CustomerDataDto> getCustomerData();

	ResponseEntity<GenericResponse> getRetryReport(ReportRequest reportRequest) throws Exception;

	ResponseEntity<GenericResponse> getRetryReport(ReportRequest reportRequest,String userGroup) throws Exception;
	ResponseEntity<GenericResponseReport> getLeadWiseSummary(ReportRequest reportRequest);
	ResponseEntity<GenericResponseReport> getLeadWiseSummary(ReportRequest reportRequest,String userGroup);
	ResponseEntity<GenericResponseReport> getCallVolumeReport(ReportRequest reportRequest);
	ResponseEntity<GenericResponseReport> getCallVolumeReport(ReportRequest reportRequest,String userGroup);
	boolean createDummyContact(ContactDetDto contactDetDto);

	//Added on 05/02/2024	
	boolean getCampaignStatus(String CampaignStatus);
	boolean getCampaignStatus_T(String CampaignStatus,String tenantId);

	boolean getCampaignStatus(CampaignStatus CampaignStatus);
	boolean getCampaignActiveStatus(CampaignDetRequest campaignActive);

	// Added on 1st March 2024
	ResponseEntity<GenericResponse> getRealTimeDashboard(PageRequest request,String userGroup);
	List<CampaignRealTimeDashboard> getRealTimeData(PageRequest request,String userGroup) throws Exception;

	boolean insertSurveyContactDet(List<Map<String,Object>> listSurveyContact);

	boolean updateCampaignStatusUploadContact(String campaignId) throws Exception;

	String getFrontCampStatus(CampaignStatus campaignStatus) throws Exception;

	String getFrontCampStatus(String campaignStatus) throws Exception;
	
	String getFrontCampStatus_T(String campaignStatus,String tenantId) throws Exception;


	public Map<String, Integer> getETC(String campaignId) throws Exception;

	String getDummySurveyResponse();
	ResponseEntity<GenericResponse> createDnc(DNCDetRequest dNCDetRequest);

	ResponseEntity<GenericResponse> getDnsDetail();

	ResponseEntity<GenericResponse> updateDns(DNCDetRequest dNCDetRequest);

	boolean createContactone(DncContactDto contactDetDto);

	List<String> getDNSDetList(String dncID);

	Map<String, List<SurveyContactDetDto>> getSurveyContDet();

	int getCountToCall(String productID);

	List<DNCDetRequest> getDNSDetailList();

	ResponseEntity<GenericResponse> updateContact(DncContactDto contactDetDto);

	ResponseEntity<GenericResponse> DeleteContact(DncContactDto contactDetDto);

	String getDNCIDusingCampaignID(String campaignId);

	boolean updateContactDetail(String campaignId, String phone, String actionId, String inProgress);

	boolean updateDynContactDetail(String campaignId, String phone, String actionId, String inProgress,String uniqueID);

	boolean updateDynContactDetail_T(String campaignId,String tenantId, String phone, String actionId, String inProgress,String uniqueID);

	int getinProgressCallCount(String campaignID);

	int getinProgressCallCount_T(String campaignID,String tenantId);

	boolean checkContactIsHangUp(String actionId, String phone);

	List<SurveyContactDetDto> getContactDetRetry(String campaignId, String retryCount);

	List<DynamicContactDetDto> getDynContactDetRetry(String campaignId, String retryCount);
	
	List<DynamicContactDetDto> getDynContactDetRetry_T(String campaignId,String tenantId, String retryCount);


	ResponseEntity<GenericResponse> stopCampaignStatus(String campaignId, String stop);

	boolean updateNTCStatus(String campaignId);

	boolean makeInprogressintoNoAnswer(String campaignId);
	
	boolean makeInprogressintoNoAnswer_T(String campaignId,String tenantId);


	boolean createDynamicContact(DynamicContactDetDto dynContactDetDto);
	Map<String, String> getContMappDetail();

	//	ResponseEntity<GenericResponse> getDynamicContactDet();
	List<DynamicContactDetDto> getDynamicContactDet(String campaign_id);
	List<DynamicContactDetDto> getDynamicContactDet_T(String campaign_id,String tenantId);

	
	ResponseEntity<GenericResponse> updateAgentDynamicContact(List<DynamicContactDetDto> dynamiccontactDetList);
	ResponseEntity<GenericResponse> updateAssignedAgentDynamicContact(List<DynamicContactDetDto> dynamiccontactDetList);
	ResponseEntity<GenericResponse> updateAgentDynamicContactBatch(List<DynamicContactDetDto> dynamicContactDetList);
	//List<DynamicContactDetDto> getAgentBasedContactDetail(String campaign_id,String agent_userid);
	//Map<String,List<DynamicContactDetDto>> getAgentBasedContactDetail(String campaign_id);
//	 Map<String,List<DynamicContactDetDto>> getPreviewAgentBasedContactDetail(String agent_userid);
	// List<DynamicContactDetDto> getPreviewAgentBasedContactDetail(String agent_userid);
	Map<String,List<DynamicContactDetDto>> getAgentBasedContactDetail(String campaign_id);
	List<DynamicContactDetDto> getPreviewAgentBasedContactDetail(String agent_userid);
//	  List<DynamicContactDetDto> getSupervisorAgentContactDet(String Supervisor);

	String getExtn();
	String getAvailAgentFromQueue(String Queue);
	public Integer getAgentAvailableCount(CampaignDetRequest Queue);

	public Integer getAgentAvailableCount_T(CampaignDetRequest Queue);

	ResponseEntity<GenericResponse>  getCustomerDetail(String customerNumber);

	ResponseEntity<GenericResponse> getLeadDelinquentDetail(String actionId);

	ResponseEntity<GenericResponse> updateLeadDelinquentDetail(DynamicContactDetDto dynamicContactDetDto);

	List<DynamicContactDetDto> getSupervisorAgentContactDetail(String agent_userid);

	ResponseEntity<GenericResponse> getVdnQueueIdList();

	ResponseEntity<GenericResponse> statusCampaign(String campaignId, String campaignStatus, String tenantId);

	ResponseEntity<GenericResponse> noOflinesUsed(String tenantId);

	List<DynamicContactDetDto> getDynContactscheduledList(String campaignId, String retryCount);
	
	List<DynamicContactDetDto> getDynContactscheduledList_T(String campaignId,String tenantId, String retryCount);


	List<CampaignDetRequest> getCampaignDetActiveStatus();
	
	List<CampaignDetRequest> getCampaignDetActiveStatus_T();


	List<CampaignRequest> getCampaignNameList();

    String getSkillSetName(String queueId);

	ResponseEntity<GenericResponse> getBestAgent();
	ResponseEntity<GenericResponse> getACDCallsOfferedCount() ;

//	ResponseEntity<GenericResponse> createLeadDelinquent(DynamicContactDetDto );
	
	 boolean insertCDR(CampaignDetRequest campaigDetRequest,DynamicContactDetDto dynamicContactDetDto,String uniqueId);
	 public String getAvailAgentFromQueueProgressive(String queue);	
	 ResponseEntity<GenericResponse> getDNCdetail(String dncId);

	boolean getAgentStatus(String agentExtn);

	String getAvailAgentFromQueueProgressiveScheduled(String queue);

	void calculateAHTandSLA();

	ResponseEntity<GenericResponse> getCampaignisPreviewList();

    String isIVRCampaign(String campaignId);

    void clearMap();

	Map<String, String> tablePurge();

	List<Map<String, Object>> deleteOldRecords();

	boolean updateLastExecutionTimeInDB(long currentTime);

	long getLastExecutionTimeFromDB();

	ResponseEntity<GenericResponse> getRealTimeDataCount(String userGroup);

	ResponseEntity<GenericResponse> getRealTimeAllCount();

	ResponseEntity<GenericResponseReport> detailReportCount(ReportRequest reportRequest);

	ResponseEntity<GenericResponseReport> summaryReportCount(ReportRequest reportRequest);

    ResponseEntity<GenericResponse> validateDncName(DNCDetRequest request);

	ResponseEntity<GenericResponse> updateCallDetailbySP(UpdateCallDetRequest updateCallDetRequest);

    QueueConfig getQueueName(String queueName);

    String getStrategy(String campaignId);

    boolean updateCallStatus(String destinationChannel, String dialStatus, String actionId);

	String getAvailableAgent(String skillName, String routingStrategy, String campaignId,String tenantId);

	String getAvailableAgentforScheduled(String tenantId);

	InboundRouteConfig getInboundRouteConfig(String id);

    Map<String, String> getCustomerDetailbyDynamic(String customerNo);

    boolean originateActionFailed(String actionId);

	String inboundCRMInsertorUpdate(direct_inbound_call callDial);

	 public List<String> getMobileNumbers(String campaignId);

	ResponseEntity<InputStreamResource> downloadAbandonedReport(QueueDetailRequest reportRequest);

	ResponseEntity<InputStreamResource> downloadAbandonedReportPdf(QueueDetailRequest reportRequest);

	String getQueueDetailsCount(QueueDetailRequest request);

	List<QueueEvent> getQueueDetails(QueueDetailRequest request);

	String getFrontCampaignStatus_T(String campaignId, String tenantId);

    List<TenantDTO> getTenantIdDetail();

    String getTenantIdbyActionId(String actionID);
    ResponseEntity<GenericResponse> assignContactsToAgent(String agentUserId, int count,String campaignid);
    ResponseEntity<GenericResponse> unassignContactPreview(String agentid,String campaignid);
    
    
    ResponseEntity<GenericResponse> getAgentsDetailwithContact(String campaignId);
//	void queuedata(String queueid);
    List<DynamicContactDetDto> createDynamicContactsBatch(List<DynamicContactDetDto> contacts);
}
