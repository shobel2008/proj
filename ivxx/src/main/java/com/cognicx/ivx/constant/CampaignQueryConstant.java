package com.cognicx.ivx.constant;

public class CampaignQueryConstant {

    public static final String INSERT_CAMPAIGN_DET = "INSERT INTO ivx.campaign_det(campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,end_date,end_time,ftp_location,ftp_credentials,file_name,dncId,groupname,DailingMode,Queue,dispositionID,Dailingoption,queueName,campaignType,skillName,forceacw,acwseconds,autoanswer,autoanswervalue,noanswer,routingStrategy,serviceLevelGoal,TenantId)"
            + "VALUES (:campaignId,:name,:desc,:status,:maxAdvTime,:retryDelay,:retryCount,:concurrentCall,:startDate,:startTime,:endDate,:endTime,:ftpLocation,:ftpCredentials,:fileName,:dncId,:groupname,:DailingMode,:Queue,:dispositionID,:Dailingoption,:queueName,:campaignType,:skillName,:forceacw,:acwseconds,:autoanswer,:autoanswervalue,:noanswer,:routingStrategy,:serviceLevelGoal,:tenantId)";

    public static final String INSERT_CAMPAIGN_WEEK_DET = "insert into ivx.campaign_week_det (campaign_id,day,status,start_time,end_time,TenantId) values(:campaignId,:day,:status,:startTime,:endTime,:tenantId)";
    public static final String GET_CAMPAIGN_ID = "select count(*) from  ivx.campaign_det ";
    //    public static final String GET_CAMPAIGN_DET = "SELECT campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,campaign_det.end_date,end_time,ftp_location,ftp_credentials,file_name,call_before,dncId,groupname,DailingMode,dispositionID FROM ivx.campaign_det";

    //    public static final String GET_CAMPAIGN_DET = "SELECT campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,campaign_det.end_date,end_time,ftp_location,ftp_credentials,file_name,call_before,dncId,groupname,DailingMode,Queue,dispositionID FROM ivx.campaign_det";

    public static final String GET_CAMPAIGN_DET = "SELECT campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,campaign_det.end_date,end_time,ftp_location,ftp_credentials,file_name,dncId,groupname,DailingMode,Queue,dispositionID,Dailingoption,queueName,campaignType,forceacw ,acwseconds ,autoanswer ,autoanswervalue,noanswer ,skillName ,routingStrategy ,serviceLevelGoal  FROM ivx.campaign_det  where TenantId=:tenantId  order by rec_add_dt desc";

//	public static final String GET_CAMPAIGN_DET_ACTIVE_STATUS = "SELECT campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,campaign_det.end_date,end_time,ftp_location,ftp_credentials,file_name,dncId,groupname,DailingMode,Queue,dispositionID,Dailingoption,queueName FROM ivx.campaign_det where status = '1' order by rec_add_dt desc";

//	public static final String GET_CAMPAIGN_DET_ACTIVE_STATUS = "SELECT cs.campaign_id, cd.name, cd.description, cd.status, cd.max_adv_time, cd.retry_delay, cd.retry_count, cd.concurrent_call, cd.start_date, cd.start_time, cd.end_date, cd.end_time, cd.ftp_location, cd.ftp_credentials, cd.file_name, cd.dncId, cd.groupname, cd.DailingMode, cd.Queue, cd.dispositionID, cd.Dailingoption, cd.queueName FROM ivx.[campaign_status] cs INNER JOIN ivx.campaign_det cd ON cs.campaign_id = cd.campaign_id WHERE cs.campaign_status = '1' AND cs.campaign_frontendstatus = 'Running' AND cd.status = '1' ORDER BY cd.rec_add_dt DESC";

    //	public static final String GET_CAMPAIGN_DET_ACTIVE_STATUS= "SELECT cs.campaign_id, cd.name, cd.description, cd.status, cd.max_adv_time, cd.retry_delay, cd.retry_count, cd.concurrent_call, cd.start_date, cd.start_time, cd.end_date, cd.end_time, cd.ftp_location, cd.ftp_credentials, cd.file_name, cd.dncId, cd.groupname, cd.DailingMode, cd.Queue, cd.dispositionID, cd.Dailingoption, cd.queueName FROM ivx.[campaign_status] cs INNER JOIN ivx.campaign_det cd ON cs.campaign_id = cd.campaign_id WHERE cs.campaign_status = '1' AND cs.campaign_frontendstatus = 'Running' AND cd.status = '1' AND (cd.end_date >= CAST(GETDATE() AS DATE) OR (cd.end_date = CAST(GETDATE() AS DATE) AND cd.end_time >= CAST(GETDATE() AS TIME))) ORDER BY cd.rec_add_dt DESC";
    public static final String GET_CAMPAIGN_DET_ACTIVE_STATUS_SP = "exec T_sp_GetActiveCampaigns :tenantId";
    public static final String GET_CAMPAIGN_DET_ACTIVE_STATUS_SP_T = "exec sp_GetActiveCampaigns";

    public static final String GET_CAMPAIGN_DET_ACTIVE_STATUS = "SELECT DISTINCT cs.campaign_id, cd.name, cd.description, cd.status, cd.max_adv_time, cd.retry_delay, cd.retry_count, cd.concurrent_call, cd.start_date, cd.start_time, cd.end_date, cd.end_time, cd.ftp_location, cd.ftp_credentials, cd.file_name, cd.dncId, cd.groupname, cd.DailingMode, cd.Queue, cd.dispositionID, cd.Dailingoption, cd.queueName, cd.rec_add_dt FROM ivx.campaign_status cs INNER JOIN ivx.campaign_det cd ON cs.campaign_id = cd.campaign_id WHERE cs.campaign_status = '1' AND cs.campaign_frontendstatus = 'Running' AND cd.status = '1' AND DailingMode <> 'Preview' AND cd.end_date >= CAST(GETDATE() AS DATE)  AND cd.TenantId = :tenantId ORDER BY cd.rec_add_dt DESC";
    public static final String GET_CAMPAIGN_DET_BY_USERGROUP = "SELECT campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,campaign_det.end_date,end_time,ftp_location,ftp_credentials,file_name,dncId,groupname,DailingMode,Queue,dispositionID,Dailingoption,queueName,campaignType,forceacw ,acwseconds ,autoanswer ,autoanswervalue,noanswer ,skillName ,routingStrategy ,serviceLevelGoal,TenantId  FROM ivx.campaign_det where TenantId=:tenantId and groupname=:groupName order by rec_add_dt desc";
//    public static final String GET_CAMPAIGN_DET_BY_USERGROUP = "SELECT campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,campaign_det.end_date,end_time,ftp_location,ftp_credentials,file_name,dncId,groupname,DailingMode,Queue,dispositionID,Dailingoption,queueName,campaignType FROM ivx.campaign_det where groupname=:groupName order by rec_add_dt desc";

    //public static final String GET_CAMPAIGN_DET = "SELECT campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,campaign_det.end_date,end_time,ftp_location,ftp_credentials,file_name,call_before,dncId,groupname,DailingMode,Queue,dispositionID FROM ivx.campaign_det  order by campaign_id desc";
    // public static final String GET_CAMPAIGN_DET_BY_USERGROUP = "SELECT campaign_id,name,description,status,max_adv_time,retry_delay,retry_count,concurrent_call,start_date,start_time,campaign_det.end_date,end_time,ftp_location,ftp_credentials,file_name,call_before,dncId,groupname,DailingMode,Queue,dispositionID FROM ivx.campaign_det where groupname=:groupName";

    public static final String GET_CAMPAIGN_WEEK_DET = "SELECT campaign_week_id,campaign_id,day,status,start_time,end_time from ivx.campaign_week_det where TenantId=:tenantId ";
    public static final String GET_CAMPAIGN_WEEK_DET_T = "SELECT campaign_week_id,campaign_id,day,status,start_time,end_time,TenantId from ivx.campaign_week_det ";

    // public static final String UPDATE_CAMPAIGN_DET = "UPDATE ivx.campaign_det SET name = :name,status = :status,max_adv_time = :maxAdvTime,retry_delay = :retryDelay,retry_count = :retryCount,concurrent_call = :concurrentCall,start_date = :startDate,start_time = :startTime,end_date = :endDate,end_time = :endTime,ftp_location = :ftpLocation,ftp_credentials = :ftpCredentials,rec_updt_dt = getdate(),call_before=:callBefore,file_name=:fileName, dncId=:dncId,groupname=:groupname, DailingMode=:DailingMode,Queue=:Queue,dispositionID=:dispositionID WHERE campaign_id = :campaignId";

    public static final String UPDATE_CAMPAIGN_DET = "UPDATE ivx.campaign_det SET name = :name,status = :status,max_adv_time = :maxAdvTime,retry_delay = :retryDelay,retry_count = :retryCount,concurrent_call = :concurrentCall,start_date = :startDate,start_time = :startTime,end_date = :endDate,end_time = :endTime,ftp_location = :ftpLocation,ftp_credentials = :ftpCredentials,rec_updt_dt = getdate(),file_name=:fileName, dncId=:dncId,groupname=:groupname, DailingMode=:DailingMode,Queue=:Queue,dispositionID=:dispositionID,Dailingoption=:Dailingoption,queueName=:queueName,campaignType=:campaignType,  skillName = :skillName, forceacw = :forceacw, acwseconds = :acwseconds, autoanswer = :autoanswer,autoanswervalue = :autoanswervalue, noanswer = :noanswer, routingStrategy = :routingStrategy,serviceLevelGoal = :serviceLevelGoal where TenantId=:tenantId and campaign_id = :campaignId";

    //    public static final String UPDATE_CAMPAIGN_DET = "UPDATE ivx.campaign_det SET name = :name,status = :status,max_adv_time = :maxAdvTime,retry_delay = :retryDelay,retry_count = :retryCount,concurrent_call = :concurrentCall,start_date = :startDate,start_time = :startTime,end_date = :endDate,end_time = :endTime,ftp_location = :ftpLocation,ftp_credentials = :ftpCredentials,rec_updt_dt = getdate(),file_name=:fileName, dncId=:dncId,groupname=:groupname, DailingMode=:DailingMode,Queue=:Queue,dispositionID=:dispositionID,Dailingoption=:Dailingoption,queueName=:queueName,campaignType=:campaignType WHERE campaign_id = :campaignId";
    public static final String UPDATE_CAMPAIGN_WEEK_DET = "UPDATE ivx.campaign_week_det SET day=:day, status=:status, start_time=:startTime, end_time=:endTime where TenantId=:tenantId and campaign_week_id=:campaignWeekId";

    public static final String UPDATE_CALL_DET = "UPDATE ivx.contact_det_new_1 SET caller_response=:callerResponse, call_status=:callStatus, call_duration=:callDuration, call_retry_count=:retryCount,rec_upt_date=getdate() where TenantId=:tenantId and contact_id=:contactId";

    //public static final String INSERT_CONTACT_DET = "insert into ivx.contact_det_new_1 (campaign_id,campaign_name,doctor_name,patient_name,contact_number,appointment_date,language,call_status,upload_history_id) values(:campaignId,:campaignName,:doctorName,:patientName,:contactNo,:appDate,:language,:callStatus,:historyId)";

    public static final String INSERT_CONTACT_DET = "insert into ivx.contact_det_new_1 (campaign_id,campaign_name,last_four_digits,customer_mobile_number,total_due,minimum_payment,due_date,language,call_status,upload_history_id,TenantId) values(:campaignId,:campaignName,:last_four_digits,:customer_mobile_number,:total_due,:minimum_payment,:due_date,:language,:callStatus,:historyId,:tenantId)";
    //    public static final String INSERT_CONTACT_DET_CT = "insert into ivx.contact_det_new_1 (campaign_id,campaign_name,subskill_set,customer_mobile_number,language,call_status,upload_history_id,rec_upt_date,call_retry_count,due_date,actionId) values(:campaignId,:campaignName,:subskill_set,:customer_mobile_number,:language,:callStatus,:historyId,getdate(),'0',:due_date,:actionId)";

    public static final String INSERT_CONTACT_DET_CT = "insert into ivx.contact_det_new_1 (campaign_id,campaign_name,last_four_digits,customer_mobile_number,total_due,minimum_payment,subskill_set,language,call_status,upload_history_id,rec_upt_date,call_retry_count,due_date,actionId,campaign_stopstatus,TenantId) values(:campaignId,:campaignName,:last_four_digits,:customer_mobile_number,:total_due,:minimum_payment,:subskill_set,:language,:callStatus,:historyId,getdate(),'0',:due_date,:actionId,'NA',:tenantId)";
    //public static final String GET_CONTACT_DET = "select campaign_id,campaign_name,doctor_name,patient_name,contact_number,appointment_date,language,contact_id,call_retry_count,rec_upt_date,call_status from ivx.contact_det_new_1 where call_status !='ANSWERED' order by appointment_date asc";

    public static final String GET_CONTACT_DET = "select campaign_id,campaign_name,last_four_digits,customer_mobile_number,total_due,minimum_payment,due_date,language,contact_id,call_retry_count,rec_upt_date,call_status from ivx.contact_det_new_1 where TenantId=:tenantId and call_status !='ANSWERED' order by appointment_date asc";


    public static final String VALIDATE_CAMPAIGN_NAME = "select count(1) from ivx.[campaign_det] where TenantId=:tenantId and name=:name";

    //    public static final String GET_SUMMARY_REPORT_DET = "select campaign_name,format(due_date,'dd-MMM-yyyy'),count(contact_id) as totalContact,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
    //            + "  SUM(CASE WHEN call_status in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as connectedCall,"
    //            + "  SUM(CASE WHEN call_status='NOT ANSWERED'  THEN 1 ELSE 0 END) as answered,"
    //            + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy,"
    //            + "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed,"
    //            + "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled,"
    //            + "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled,"
    //            + "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse,"
    //            + "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as others"
    //            + "  from ivx.contact_det"
    //            + "  where cast(due_date as date) between :startDate and :endDate and campaign_id =:name"
    //            + "  group by campaign_name,format(due_date,'dd-MMM-yyyy')";
    /*
     * public static final String GET_SUMMARY_REPORT_DET =
     * "select campaign_name,format(due_date,'dd-MMM-yyyy'),count(contact_id) as totalContact,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
     * + "  SUM(CASE WHEN call_status='ANSWERED'  THEN 1 ELSE 0 END) as answered," +
     * "  SUM(CASE WHEN call_status='NO ANSWER'  THEN 1 ELSE 0 END) as notanswered,"
     * + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy," +
     * "  SUM(CASE WHEN call_status='FAILED'  THEN 1 ELSE 0 END) as notreachable," +
     * "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed," +
     * "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled," +
     * "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled," +
     * "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse," +
     * "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NO ANSWER','FAILED')  THEN 1 ELSE 0 END) as others"
     * + "  from ivx.contact_det" +
     * "  where cast(due_date as date) between :startDate and :endDate and campaign_id =:name"
     * + "  group by campaign_name,format(due_date,'dd-MMM-yyyy')";
     */

    public static final String GET_SUMMARY_REPORT_DET = "select campaign_name,format(rec_add_dt,'dd-MMM-yyyy'),count(contact_id) as totalContact,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
            + "  SUM(CASE WHEN call_status='ANSWERED'  THEN 1 ELSE 0 END) as answered,"
            + "  SUM(CASE WHEN call_status='NO ANSWER'  THEN 1 ELSE 0 END) as notanswered,"
            + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy,"
            + "  SUM(CASE WHEN call_status='FAILED'  THEN 1 ELSE 0 END) as notreachable,"
            + "  SUM(CASE WHEN call_status='DNC'  THEN 1 ELSE 0 END) as dnc,"
            + "  SUM(CASE WHEN call_status='Abandoned'  THEN 1 ELSE 0 END) as Abandoned,"
            + "  SUM(CASE WHEN call_status='VOICE MAIL'  THEN 1 ELSE 0 END) as voicemail,"
            + "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed,"
            + "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled,"
            + "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled,"
            + "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse,"
            + "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NO ANSWER','FAILED','Abandoned','DNC','VOICE MAIL')  THEN 1 ELSE 0 END) as others"
            + "  from ivx.contact_det_new_1"
            + "  where cast(rec_add_dt as date) between :startDate and :endDate and campaign_id =:name  AND TenantId = :tenantId "
            + "  group by campaign_name,format(rec_add_dt,'dd-MMM-yyyy')";

    public static final String GET_SUMMARY_REPORT_DET_SP = "EXEC T_sp_GetCampaignCallSummary :startDate,:tenantId, :endDate, :campaignId,:offset,:limit";


    //public static final String GET_CONTACT_DET_REPORT = "SELECT contact_id,campaign_id,campaign_name,doctor_name,patient_name,contact_number,format(appointment_date,'dd-MMM-yyyy hh:mm:ss tt'),caller_response ,call_status ,call_duration ,call_retry_count FROM cx .contact_det_new_1 where";

//	public static final String GET_CONTACT_DET_REPORT =
    //		"SELECT contact_id,campaign_id,campaign_name,customer_mobile_number,format(rec_add_dt,'dd-MMM-yyyy hh:mm:ss tt'),caller_response ,call_status ,call_duration ,call_retry_count,reserve_1 FROM ivx.contact_det_new_1 where ";
//public static final String GET_CONTACT_DET_REPORT =	"SELECT c.contact_id, c.campaign_id, c.campaign_name, c.customer_mobile_number, FORMAT(c.rec_add_dt, 'dd-MMM-yyyy hh:mm:ss tt') AS rec_add_dt_formatted, c.caller_response, c.call_status, c.call_duration, c.call_retry_count, c.reserve_1, (SELECT TOP 1 cd.call_status FROM ivx.call_detail_report cd WHERE cd.uniqueid = c.uniqueid) AS customerAnswered, (SELECT TOP 1 cd.agent_id FROM ivx.call_detail_report cd WHERE cd.uniqueid = c.uniqueid) AS agentId FROM ivx.contact_det_new_1 c WHERE ";
//

    public static final String GET_CONTACT_DET_SURVEY_DET = "";
    public static final String GET_CALL_RETRY_DET = "select contact_id,call_status,format(rec_add_dt,'dd-MMM-yyyy hh:mm:ss tt') from ivx.call_retry_det where TenantId=:tenantId and contact_id in (:contactIdList) order by contact_id asc,rec_add_dt asc";

    public static final String GET_CALL_RETRY_DET_SP = "EXEC T_sp_GetCallRetryDetails :tenantId,:contactIdList";

    public static final String GET_CALL_RETRY_SURVEY_DET = "select contact_id,call_status,format(rec_add_dt,'dd-MMM-yyyy hh:mm:ss tt') from ivx.call_retry_det where TenantId=:tenantId and contact_id in (:contactIdList) order by contact_id asc";

    public static final String INSERT_CALL_RETRY_DET = "insert into ivx.call_retry_det (contact_id,call_status,retry_count,call_duration,contact_number,rec_add_dt,campaign_id,campaign_stopstatus,actionId,uniqueId,TenantId) values (:contactId,:callStatus,:retryCount,:callDuration,:contact_number,getdate(),:campaign_id,'NA',:actionId,:uniqueId,:tenantId)";

    public static final String GET_UPLOAD_HISTORY_DETIALS = "select upload_history_id,campaign_id,campaign_name,uploaded_on,file_name from ivx.upload_history_det where TenantId=:tenantId and status=1 and cast(uploaded_on as date) between :startDate and :endDate";

    public static final String DELETE_CONTACT_BY_HISTORY = "delete from ivx.contact_det_new_1 where TenantId=:tenantId and upload_history_id=:historyId";

    public static final String GET_CUSTOMER_DATA = " select customer_data_id,last_four_digits,customer_mobile_number,total_due,minimum_payment,due_date,status from ivx.customer_data where TenantId=:tenantId and status = 'Active' ";
    public static final String GET_CALL_RETRY_COUNT = " select call_retry_count from ivx.contact_det_new_1 where TenantId=:tenantId and contact_id = :contact_id ";

    public static final String GET_CONTACT_DET_BY_DATE_RANGE = "select campaign_id,campaign_name,customer_mobile_number,language,contact_id,call_retry_count,rec_upt_date,call_status from ivx.contact_det_new_1 where TenantId=:tenantId and cast(rec_add_dt as date) BETWEEN :startDate AND :endDate AND (:campaign_id IS NULL OR campaign_id = :campaign_id)";
//			"where campaign_id =:campaign_id and cast(due_date as date) between :startDate and :endDate ";

    public static final String GET_CONTACT_DET_BY_DATE_RANGE_SURVEY = "select campaign_id,campaign_name,last_four_digits,customer_mobile_number,total_due,minimum_payment,due_date,language,contact_id,call_retry_count,rec_upt_date,call_status from ivx.contact_det_new_1 where TenantId=:tenantId and cast(due_date as date) between :startDate and :endDate ";
    public static final String GET_CONTACT_DET_BY_DATE_RANGE_BY_USER_GROUP = "select campaign_id,campaign_name,last_four_digits,customer_mobile_number,total_due,minimum_payment,due_date,language,contact_id,call_retry_count,rec_upt_date,call_status from ivx.contact_det_new_1 where TenantId=:tenantId and cast(due_date as date) between :startDate and :endDate AND groupname=:userGroup";
    public static final String GET_CALL_RETRY_DETAILS = " select call_retry_id,contact_id,call_status,rec_add_dt,retry_count,call_duration from ivx.call_retry_det where TenantId=:tenantId and contact_id = :contact_id ";
    //ANSWERED,RINGING,NO ANSWER,BUSY,NOT REACHABLE,DNC,OTHERS

    public static final String GET_LEAD_WISE_SUMMARY_REPORT_DET = "select count(contact_id) as totaluploadedcontacts,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
            + "  SUM(CASE WHEN call_status in ('ANSWERED','BUSY','NO ANSWER','NOT ANSWERED','Abandoned','VOICE MAIL','FAILED')  THEN 1 ELSE 0 END) as connectedCall,"
            + "  SUM(CASE WHEN call_status='ANSWERED'  THEN 1 ELSE 0 END) as answered,"
            + "  SUM(CASE WHEN call_status='NO ANSWER'  THEN 1 ELSE 0 END) as notanswered,"
            + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy,"
            + "  SUM(CASE WHEN call_status='FAILED'  THEN 1 ELSE 0 END) as notreachable,"
            + "  SUM(CASE WHEN call_status='DNC'  THEN 1 ELSE 0 END) as dnc,"
            + "  SUM(CASE WHEN call_status='Abandoned'  THEN 1 ELSE 0 END) as Abandoned,"
            + "  SUM(CASE WHEN call_status='VOICE MAIL'  THEN 1 ELSE 0 END) as voicemail,"
            + "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed,"
            + "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled,"
            + "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled,"
            + "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse,"
            + "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NO ANSWER','NOT ANSWERED','FAILED','DNC','Abandoned','VOICE MAIL')  THEN 1 ELSE 0 END) as others"
            + "  from ivx.contact_det_new_1 "
//			+ "  where cast(call_start_time as date) between :startDate and :endDate and campaign_id=:campaign_id";
            + " WHERE cast(rec_upt_date as date) BETWEEN :startDate AND :endDate AND (:campaign_id IS NULL OR campaign_id = :campaign_id) AND TenantId = :tenantId ";
    public static final String GET_LEAD_WISE_SUMMARY_REPORT_DET_SURVEY = "select count(actionId) as totalContact,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
            + "  SUM(CASE WHEN call_status in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as connectedCall,"
            + "  SUM(CASE WHEN call_status='ANSWERED'  THEN 1 ELSE 0 END) as answered,"
            + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy,"
            + "  SUM(CASE WHEN call_status='NOANSWER'  THEN 1 ELSE 0 END) as notanswered,"
            + "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed,"
            + "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled,"
            + "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled,"
            + "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse,"
            + "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as others"
            + "  from ivx.survey_contact"
            + "  where cast(rec_add_dt as date) between :startDate and :endDate AND TenantId = :tenantId ";

    public static final String GET_LEAD_WISE_SUMMARY_REPORT_DET_BY_USER_GROUP = "select count(contact_id) as totalContact,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
            + "  SUM(CASE WHEN call_status in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as connectedCall,"
            + "  SUM(CASE WHEN call_status='ANSWERED'  THEN 1 ELSE 0 END) as answered,"
            + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy,"
            + "  SUM(CASE WHEN call_status='NOANSWER'  THEN 1 ELSE 0 END) as notanswered,"
            + "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed,"
            + "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled,"
            + "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled,"
            + "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse,"
            + "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as others"
            + "  from ivx.contact_det_new_1"
            + "  where cast(rec_add_dt as date) between :startDate and :endDate AND groupname=:userGroup AND TenantId = :tenantId ";

    public static final String GET_CALL_VOLUME_REPORT_DET_SP = "EXEC T_sp_GetCallVolumeReport :startDate, :endDate, :campaign_id,:tenantId";

    public static final String GET_CONTACT_DET_BY_DATE_RANGE_SP = "EXEC T_sp_GetContactDetailsByDateRange :startDate, :endDate, :campaign_id,:tenantId";
    public static final String GET_LEAD_WISE_SUMMARY_REPORT_DET_SP = "EXEC T_sp_GetLeadWiseSummaryReport :startDate, :endDate, :campaign_id,:tenantId";
    public static final String GET_CALL_VOLUME_REPORT_DET = "select format(rec_add_dt,'dd-MMM-yyyy'),count(contact_id) as totalContact,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
            + "  SUM(CASE WHEN call_status in ('ANSWERED','BUSY','NO ANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as connectedCall,"
            + "  SUM(CASE WHEN call_status='ANSWERED'  THEN 1 ELSE 0 END) as answered,"
            + "  SUM(CASE WHEN call_status='NO ANSWER'  THEN 1 ELSE 0 END) as notanswered,"
            + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy,"
            + "  SUM(CASE WHEN call_status='FAILED'  THEN 1 ELSE 0 END) as notreachable,"
            + "  SUM(CASE WHEN call_status='Abandoned'  THEN 1 ELSE 0 END) as Abandoned,"
            + "  SUM(CASE WHEN call_status='VOICE MAIL'  THEN 1 ELSE 0 END) as voicemail,"
            + "  SUM(CASE WHEN call_status='DNC'  THEN 1 ELSE 0 END) as dnc,"
            + "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed,"
            + "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled,"
            + "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled,"
            + "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse,"
            + "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED','VOICE MAIL','Abandoned','FAILED','NO ANSWER')  THEN 1 ELSE 0 END) as others"
            + "  from ivx.contact_det_new_1"
//			+ "  where campaign_id=:campaign_id and cast(call_start_time as date) between :startDate and :endDate "
            + " WHERE cast(rec_add_dt as date) BETWEEN :startDate AND :endDate AND (:campaign_id IS NULL OR campaign_id = :campaign_id) AND TenantId = :tenantId "
            + "  group by format(rec_add_dt,'dd-MMM-yyyy')";

    public static final String GET_CALL_VOLUME_REPORT_DET_SURVEY = "select format(due_date,'dd-MMM-yyyy'),count(actionId) as totalContact,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
            + "  SUM(CASE WHEN call_status in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as connectedCall,"
            + "  SUM(CASE WHEN call_status='ANSWERED'  THEN 1 ELSE 0 END) as answered,"
            + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy,"
            + "  SUM(CASE WHEN call_status='NOANSWER'  THEN 1 ELSE 0 END) as notanswered,"
            + "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed,"
            + "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled,"
            + "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled,"
            + "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse,"
            + "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as others"
            + "  from ivx.survey_contact"
            + "  where cast(due_date as date) between :startDate and :endDate AND TenantId = :tenantId  "
            + "  group by format(due_date,'dd-MMM-yyyy')";
    public static final String GET_CALL_VOLUME_REPORT_DET_BY_USER_GROUP = "select format(due_date,'dd-MMM-yyyy'),count(contact_id) as totalContact,SUM(CASE WHEN call_status!='New' THEN 1 ELSE 0 END) as contactCalled,"
            + "  SUM(CASE WHEN call_status in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as connectedCall,"
            + "  SUM(CASE WHEN call_status='ANSWERED'  THEN 1 ELSE 0 END) as answered,"
            + "  SUM(CASE WHEN call_status='BUSY'  THEN 1 ELSE 0 END) as busy,"
            + "  SUM(CASE WHEN call_status='NOANSWER'  THEN 1 ELSE 0 END) as notanswered,"
            + "  SUM(CASE WHEN caller_response='1'  THEN 1 ELSE 0 END) as confirmed,"
            + "  SUM(CASE WHEN caller_response='2'  THEN 1 ELSE 0 END) as cancelled,"
            + "  SUM(CASE WHEN caller_response='3'  THEN 1 ELSE 0 END) as rescheduled,"
            + "  SUM(CASE WHEN caller_response='0'  THEN 1 ELSE 0 END) as noresponse,"
            + "  SUM(CASE WHEN call_status not in ('ANSWERED','BUSY','NOANSWER','NOT ANSWERED')  THEN 1 ELSE 0 END) as others"
            + "  from ivx.contact_det_new_1"
            + "  where cast(rec_add_dt as date) between :startDate and :endDate AND TenantId = :tenantId  "
            + "  group by format(rec_add_dt,'dd-MMM-yyyy') AND groupname=:userGroup";


    public static final String INSERT_DUMMY_CONTACT_DET = "insert into ivx.dbo.dummy_det (campaign_id,mobile_number,unix_time,due_date,contact_id) values(:campaign_id,:mobile_number,:unix_time,:due_date,:contact_id)";

    //Added on 05/02/2024
    public static final String GET_CAMPAIGN_STATUS = "select campaign_status from ivx.[campaign_status] where campaign_id=:campaign_id AND TenantId = :tenantId";
    public static final String GET_CAMPAIGN_FRONT_STATUS = "select campaign_frontendstatus from ivx.[campaign_status] where campaign_id=:campaign_id AND TenantId = :tenantId";
    public static final String GET_CAMPAIGN_ACTIVE_STATUS = "select status from ivx.[campaign_det] where campaign_id=:campaign_id AND TenantId = :tenantId";

    //Added on 14/02/2024
    public static final String INSERT_CAMPAIGN_STATUS = "insert into ivx.campaign_status (campaign_id,campaign_status,campaign_frontendstatus,TenantId) values (:campaignId,:campaign_status,:campaign_frontendstatus,:tenantId)";
    public static final String INSERT_CAMPAIGN_STATUS_NEW = "insert into ivx.campaign_status (campaign_id,campaign_status,campaign_frontendstatus,TenantId) values (:campaignId,:campaign_status,:campaign_frontendstatus,:tenantId)";


    public static final String UPDATE_CAMPAIGN_STATUS = "update ivx.campaign_status SET campaign_status=:campaign_status where campaign_id=:campaignId AND TenantId = :tenantId";
    public static final String UPDATE_CAMPAIGN_FRONT_STATUS = "update ivx.campaign_status SET campaign_status=:campaign_status,campaign_frontendstatus=:campaign_frontendstatus where campaign_id=:campaignId AND TenantId = :tenantId";

    public static final String UPDATE_CAMPAIGN_STATUS_ON_UPLOADCONTACT = "update ivx.campaign_status SET campaign_frontendstatus=:campaign_frontendstatus where campaign_id=:campaignId AND TenantId = :tenantId";

    //	public static final String GET_CAMPAIGN_DET_RT = "select campaign_id,name,status,start_date,end_date,start_time,end_time,concurrent_call,dncId,retry_count FROM ivx.campaign_det where status=1 order by rec_add_dt desc";
    public static final String GET_CAMPAIGN_DET_RT = "select campaign_id,name,status,start_date,end_date,start_time,end_time,concurrent_call,dncId,retry_count,TenantId FROM ivx.campaign_det where  status=1  order by rec_add_dt desc OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

    public static final String GET_CAMPAIGN_BASED_COUNT = "select COUNT(*) from ivx.survey_contact_det where MainSkillset=:campaignname AND TenantId = :tenantId";

    public static final String GET_CAMPAIGN_BASED_CONT_STATUS = "select COUNT(*) from ivx.survey_contact_det where MainSkillset=:campaignname AND call_status=:disposition AND TenantId = :tenantId";

    //    public static final String INSERT_ACTIVE_CONTACT_DET = "insert into ivx.active_contact_det (calluid,productid,connectedlinenum,status) values (:calluid,:productid,:connectedlinenum,:status)";

    //    public static final String UPDATE_ACTIVE_CONTACT_DET = "update ivx.active_contact_det SET status=:status,errorcode=:errorcode where calluid=:calluid and productid=:productid and connectedlinenum=:connectedlinenum";

    //    public static final String GET_ACTIVE_CONTACT_DET = "select COUNT(*) from ivx.active_contact_det where productid=:campaignId AND status=:status";

    public static final String GET_ACTIVE_CONTACT_ERR_DET = "select COUNT(*) from ivx.active_contact_det where productid=:campaignname AND TenantId = :tenantId  AND errorcode in (";

    //    public static final String INSERT_SURVEY_CONTACT_DET = "insert into ivx.survey_contact_det (phone,actionId,Survey_Lang,MainSkillset,subSkillset) values (:phone,:actionId,:Survey_Lang,:MainSkillset,:subSkillset)";

    //    public static final String GET_SURVEY_CONTACT_DET = "select subSkillset,phone,actionId, Survey_Lang,MainSkillset from ivx.survey_contact_det";


    public static final String INSERT_dNS_DET = "INSERT INTO ivx.DNC_Details(DNC_Name,description,TenantId) VALUES (:DNC_Name,:description,:tenantId)";
    public static final String GET_dns_DET = "Select DNCID,DNC_Name,description from ivx.DNC_Details where TenantId = :tenantId order by DNCID desc";
    public static final String UPDATE_DNS_DET = "UPDATE ivx.DNC_Details SET DNC_Name=:DNC_Name,description = :description where DNCID=:DNCID AND TenantId = :tenantId";
    public static final String INSERT_CONTACT_DET1 = "insert into ivx.DNC_Contact (dncId,contactNumber,TenantId) values(:DNCID,:contactNumber,:tenantId)";

    public static final String GET_SURVEY_CALL_RETRY_COUNT = "select call_retry_count from ivx.survey_contact_det where actionId = :actionId AND TenantId = :tenantId";
    public static final String GET_DNC_CONTACT = "select count(*) from ivx.contact_det_new_1 where call_status='DNC' and campaign_id =:campaign_id and campaign_stopstatus!='NTC' AND TenantId = :tenantId";
    public static final String GET_DNC_CONTACT_DET = "select contactNumber from ivx.DNC_Contact where dncId=:DNCID AND TenantId = :tenantId";

    public static final String UPADTE_SURVEY_CALL_DET = "UPDATE ivx.survey_contact_det SET  call_status=:callStatus, call_duration=:callDuration, call_retry_count=:retryCount,rec_upt_date=getdate() where actionId=:actionId AND TenantId = :tenantId";
    //    public static final String UPADTE_SURVEY_CALL_DET = "UPDATE ivx.survey_contact_det SET caller_response=:callerResponse, call_status=:callStatus, call_duration=:callDuration, call_retry_count=:retryCount,rec_upt_date=getdate() where contact_id=:contactId";
    public static final String GET_DNCID_BY_CAMPAIGN_ID = "select dncId from ivx.campaign_det where campaign_id=:campaign_id AND TenantId = :tenantId";
    public static final String UPDATE_CAMPAIGN_STATUS_ON_COMPLETE = "update ivx.campaign_status SET campaign_frontendstatus=:campaign_frontendstatus where campaign_id=:campaignId AND TenantId = :tenantId";

    //public static final String COUNT_ACTIVE_CONTACT_DET = "SELECT COUNT(*) FROM ivx.active_contact_det WHERE productid=:productid and status=:status";

    public static final String COUNT_ACTIVE_CONTACT_DET = "SELECT COUNT(*) FROM ivx.active_contact_det WHERE productid=:productId  AND TenantId = :tenantId AND status=:status and connectTime >= DATEADD(second, -20, GETDATE())";

    //public static final String INSERT_ACTIVE_CONTACT_DET = "insert into ivx.active_contact_det (calluid,productid,connectedlinenum,status,connectTime) values (:calluid,:productid,:connectedlinenum,:status,GETDATE())";

    public static final String INSERT_SURVEY_CONTACT_DET = "insert into ivx.survey_contact_det (phone,actionId,Survey_Lang,MainSkillset,subSkillset,call_status,rec_upt_date,call_retry_count,TenantId) values (:phone,:actionId,:Survey_Lang,:MainSkillset,:subSkillset,:call_status,getdate(),'0',:tenantId)";
    //    public static final String GET_SURVEY_CONTACT_DET = "select subSkillset,phone,actionId, Survey_Lang,MainSkillset,call_status from ivx.survey_contact_det where call_status !='ANSWERED'";
    public static final String GET_SURVEY_CONTACT_DET = "select MainSkillset,phone,actionId, Survey_Lang,subSkillset,call_status,rec_upt_date,call_retry_count from ivx.survey_contact_det where call_status !='ANSWERED' AND TenantId = :tenantId";

    public static final String INSERT_ACTIVE_CONTACT_DET = "insert into ivx.active_contact_det (calluid,productid,connectedlinenum,status,campaignname,connectTime,TenantId) values (:calluid,:productid,:connectedlinenum,:status,:campaignname,GETDATE(),:tenantId)";


    public static final String UPDATE_ACTIVE_CONTACT_DET = "update ivx.active_contact_det SET status=:status,errorcode=:errorcode,connectTime=GETDATE() where calluid=:calluid AND TenantId = :tenantId and  campaignname=:campaignname and connectedlinenum=:connectedlinenum";
    public static final String GET_ACTIVE_CONTACT_DET = "select COUNT(*) from ivx.active_contact_det where campaignname=:campaignname AND TenantId = :tenantId AND status=:status";
    public static final String GET_COMPLETED_CALL_COUNT = "select count(*) from ivx.survey_contact_det where call_status != 'ANSWERED' AND TenantId = :tenantId and call_retry_count>=:campaigncount";

    //	public static final String GET_CAMPAIGN_DET_RT_BY_USERGROUP = "select campaign_id,name,status,start_date,end_date,start_time,end_time,concurrent_call,dncId,retry_count FROM ivx.campaign_det where  groupname=:userGroup and status=1 order by rec_add_dt desc";
    public static final String GET_CAMPAIGN_DET_RT_BY_USERGROUP =
            "SELECT campaign_id, name, status, start_date, end_date, start_time, end_time, concurrent_call, dncId, retry_count,TenantId " +
                    "FROM ivx.campaign_det " +
                    "WHERE groupname = :groupname " +
                    "AND status = 1 " +
                    "AND campaign_id IN ( " +
                    "    SELECT campaign_id FROM ivx.campaign_status " +
                    "    WHERE campaign_frontendstatus IN ('Pause', 'Completed', 'Running', 'Stop') " +
                    ") " +
                    "ORDER BY rec_add_dt DESC " +
                    "OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY;";

    public static final String GET_CAMPAIGN_DET_RT_BY_USERGROUP_BY_TENANTID =
            "SELECT campaign_id, name, status, start_date, end_date, start_time, end_time, concurrent_call, dncId, retry_count,TenantId " +
                    "FROM ivx.campaign_det " +
                    "WHERE groupname = :groupname " +
                    "AND status = 1 and TenantId =:tenantid " +
                    "AND campaign_id IN ( " +
                    "    SELECT campaign_id FROM ivx.campaign_status " +
                    "    WHERE campaign_frontendstatus IN ('Pause', 'Completed', 'Running', 'Stop') and TenantId =:tenantid " +
                    ") " +
                    "ORDER BY rec_add_dt DESC " +
                    "OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY;";

//    public static final String GET_CAMPAIGN_DET_RT_BY_USERGROUP = "select campaign_id,name,status,start_date,end_date,start_time,end_time,concurrent_call,dncId,retry_count FROM ivx.campaign_det where  groupname=:userGroup and status=1 order by rec_add_dt desc OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

    //    public static final String GET_CAMPAIGN_DET_RT_BY_USERGROUP =  "SELECT cd.campaign_id, cd.name, cd.status, cd.start_date, cd.end_date, cd.start_time, cd.end_time, cd.concurrent_call, cd.dncId, cd.retry_count FROM ivx.campaign_det cd WHERE cd.groupname = :groupname AND cd.status = 1 AND EXISTS (SELECT 1 FROM ivx.campaign_status cs WHERE cs.campaign_id = cd.campaign_id AND cs.campaign_status = 1) ORDER BY cd.rec_add_dt DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";
    public static final String DELETE_CONTACT_DET1 = "Delete from ivx.DNC_Contact where dncId=:DNCID AND TenantId = :tenantId and contactNumber=:contactNumber";

    public static final String INSERT_SURVEY_CONTACT_DET_CT = "insert into ivx.contact_det_new_1 (customer_mobile_number,language,campaign_name,subskill_set,call_status,rec_upt_date,call_retry_count,due_date,campaign_id,actionId,Agent_ID,campaign_stopstatus,TenantId) values (:phone,:Survey_Lang,:MainSkillset,:subSkillset,:call_status,getdate(),'0',:due_date,:campaign_id,:actionId,:Agent_ID,'NA',:tenantId)";
    public static final String GET_COMPLETED_CALL_COUNT_CT = "select count(*) from ivx.contact_det_new_1 where call_status != 'ANSWERED'  AND TenantId = :tenantId and call_retry_count>=:campaigncount and campaign_name=:campaignName and campaign_stopstatus!='NTC'";

    //    public static final String GET_SURVEY_CONTACT_DET_CT = "select campaign_name,customer_mobile_number,actionId, language,subskill_set,call_status,rec_upt_date,call_retry_count from ivx.contact_det_new_1 where call_status !='ANSWERED'";

    public static final String GET_SURVEY_CONTACT_DET_CT = "select campaign_name,customer_mobile_number,actionId, language,subskill_set,call_status,rec_upt_date,call_retry_count,last_four_digits,total_due,minimum_payment,due_date from ivx.contact_det_new_1 where call_status = 'NEW' AND TenantId = :tenantId and campaign_stopstatus!='NTC'";

    public static final String UPADTE_SURVEY_CALL_DET_CT = "UPDATE ivx.contact_det_new_1 SET caller_response=:callerResponse, call_status=:callStatus, call_duration=:callDuration, call_retry_count=:retryCount,rec_upt_date=getdate(),SMS_Triggered=:SMS_Triggered,call_start_time=:call_start_time,call_end_time=:call_end_time  where actionId=:actionId  AND TenantId = :tenantId";
    public static final String GET_SURVEY_CALL_RETRY_COUNT_CT = "select call_retry_count from ivx.contact_det_new_1 where actionId = :actionId AND TenantId = :tenantId";
    public static final String GET_CAMPAIGN_BASED_COUNT_CT = "select COUNT(*) from ivx.contact_det_new_1 where campaign_name=:campaignname and campaign_stopstatus!='NTC' AND TenantId = :tenantId";
    public static final String GET_CAMPAIGN_BASED_CONT_STATUS_CT = "select COUNT(*) from ivx.contact_det_new_1 where campaign_name=:campaignname AND call_status=:disposition and campaign_stopstatus!='NTC' AND TenantId = :tenantId";
    public static final String UPDATE_AGENT_DEVICE_STATUS = "update ivx.agent_status_det SET  state=:state, rec_upt_date=getdate() where device=:device AND TenantId = :tenantId";

    public static final String GET_AGENT_LOG_IDLETIME = "SELECT TOP 1 userId,Device from ivx.agent_status_det where State='NOT_INUSE' AND TenantId = :tenantId ORDER BY rec_upt_date";

    public static final String UPDATE_AGENT_LOGIN_STATUS = "update ivx.agent_status_det SET  rec_upt_date=getdate(),rec_login_date=getdate(),logstatus=1,state=:state where device=:device AND TenantId = :tenantId";

    public static final String UPDATE_AGENT_LOGOUT_STATUS = "update ivx.agent_status_det SET  rec_upt_date=getdate(),rec_logout_date=getdate(),logstatus=0,state=:state where device=:device AND TenantId = :tenantId";

    public static final String GET_AVAIL_AGENT_FORCAMPAIGN = "SELECT TOP 1 * FROMivx.[agent_status_det] where State='Reachable' AND TenantId = :tenantId ORDER BY [rec_upt_date]";

    public static final String GET_CAMPAIGN_END_DATE_ID = "SELECT TOP 1 end_date,end_time,campaign_id FROM ivx.[campaign_det] where name=:name AND TenantId = :tenantId";

    public static final String GET_CAMPAIGN_END_DATE = "SELECT TOP 1 end_date,end_time FROM ivx.[campaign_det] where name=:name AND TenantId = :tenantId";

    public static final String UPDATE_CAMPAIGN_STATUS_BASED_ON_DNC = "update ivx.contact_det_new_1 set call_status='DNC' where [customer_mobile_number]=:contactNumber and call_status='NEW' AND TenantId = :tenantId";

    public static final String DELETE_DNC_ON_CAMPAIGN_DET = "update ivx.contact_det_new_1 set call_status='NEW' where [customer_mobile_number]=:contactNumber and call_status='DNC' AND TenantId = :tenantId";


    public static final String GET_ACTIONID_SEQUENCE = "SELECT NEXT VALUE FOR [dbo].[ActionIDSequence] ";

    public static final String GET_BUSY_COUNT = "select count(*) from ivx.call_retry_det where call_status = 'BUSY' and campaign_id=:campaign_id and campaign_stopstatus!='NTC' AND TenantId = :tenantId";
    public static final String GET_NO_ANSWER_COUNT = "select count(*) from ivx.call_retry_det where call_status = 'NO ANSWER' and campaign_id=:campaign_id and campaign_stopstatus!='NTC' AND TenantId = :tenantId";
    public static final String GET_ANSWERED_COUNT = "select count(*) from ivx.call_retry_det where call_status = 'ANSWERED' and campaign_id=:campaign_id and campaign_stopstatus!='NTC' AND TenantId = :tenantId";
    public static final String GET_ANSWER_DURATION = "select sum(call_duration) from ivx.[call_retry_det]where call_status = 'ANSWERED' and campaign_id=:campaign_id and campaign_stopstatus!='NTC' AND TenantId = :tenantId";
    public static final String GET_FAILED_COUNT = "select count(*) from ivx.call_retry_det where call_status = 'FAILED' and campaign_id=:campaign_id and campaign_stopstatus!='NTC' AND TenantId = :tenantId";

    public static final String GET_ABANDONED_COUNT = "select count(*) from ivx.call_retry_det where call_status = 'ABANDONED' and campaign_id=:campaign_id and campaign_stopstatus!='NTC' AND TenantId = :tenantId";

    public static final String GET_CAMPAIGNID_FOR_RETRY_DET = "select campaign_id,customer_mobile_number,contact_id from ivx.contact_det_new_1 where actionId =:actionId AND TenantId = :tenantId";

    public static final String CHECK_CONTACT_NUMBER = "select count(*) from ivx.contact_det_new_1 where customer_mobile_number =:customer_mobile_number and campaign_id =:campaign_id AND TenantId = :tenantId";

    public static final String GET_CAMPAIGN_COMPLETED_TIME_RT = "SELECT top 1 rec_add_dt FROM ivx.[call_retry_det] where campaign_id =:campaign_id AND TenantId = :tenantId ORDER BY rec_add_dt DESC";

    public static final String GET_CAMP_RETRY_DET_BASED_ON_ACTIONID = "SELECT top 1 campaign_id  FROM ivx.[contact_det_new_1] where actionId =:actionId";
    public static final String GET_CAMP_RETRY_COUNT_ON_ACTIONID = "SELECT top 1 call_retry_count  FROM ivx.[contact_det_new_1] where actionId =:actionId";

    public static final String GET_CAMP_RETRY_DET = "SELECT top 1 retry_count FROM ivx.[campaign_det] where campaign_id =:campaign_id AND TenantId = :tenantId";

    public static final String GET_SMS_REPORT_DET = "SELECT campaign_id,Agent_ID,customer_mobile_number,call_status,survey_rating,call_start_time,call_end_time, call_retry_count,SMS_Triggered,SMS_Triggered_DateTime,actionId FROM ivx.contact_det_new_1 where campaign_id=:campaignId  AND TenantId = :tenantId and cast(rec_upt_date as date) between :startDate and :endDate ORDER BY rec_add_dt DESC";

    public static final String GET_LANGUAGE_BASED_ON_ACTIONID = "SELECT language FROM ivx.[contact_det_new_1] where actionId =:actionId AND TenantId = :tenantId";

    //    public static final String UPDATE_SMS_TRIGGERED = "update ivx.contact_det_new_1 set SMS_Triggered='YES' where actionId =:actionId ";

    public static final String GET_CONTACT_DET_RETRY = "select campaign_name,customer_mobile_number,actionId, language,subskill_set,call_status,rec_upt_date,call_retry_count,last_four_digits,total_due,minimum_payment,due_date FROM ivx.contact_det_new_1 WHERE campaign_id = :campaignId AND call_retry_count <= :retryCount AND call_status!='New' AND call_status!='ANSWERED' AND call_status!='InProgress' AND call_status!='INVALID NO' and call_status!='DNC' and campaign_stopstatus!='NTC' AND TenantId = :tenantId";

    public static final String UPDATE_SMS_TRIGGERED = "update ivx.contact_det_new_1 set SMS_Triggered='YES',SMS_Triggered_DateTime=getdate() where actionId =:actionId AND TenantId = :tenantId ";

    public static final String GET_SMS_WEB_REPORT = "SELECT top 1 surveylinkstarttime,surveylinkendtime,report FROM [dbo].[survey_reports] where actionId =:actionId AND TenantId = :tenantId";
    //	public static final String UPDATE_NTC_STATUS = "update ivx.contact_det_new_1 set campaign_stopstatus='NTC' where campaign_id =:campaign_id";
    public static final String UPDATE_NTC_STATUS = "update ivx.contact_det_new_1 set campaign_stopstatus='NTC' where campaign_id =:campaign_id AND TenantId = :tenantId";

    public static final String UPDATE_NTC_STATUS_BY_ACTIONID = "update ivx.contact_det_new_1 set campaign_stopstatus='NTC' where actionId =:actionId AND TenantId = :tenantId";
    public static final String UPDATE_NTC_STATUS_IN_RETRY_DET = "update ivx.call_retry_det set campaign_stopstatus='NTC' where campaign_id =:campaign_id AND TenantId = :tenantId";
    public static final String INPROGRESS_LIST = "select contact_id,customer_mobile_number,call_retry_count,actionId,uniqueId from ivx.contact_det_new_1 where campaign_id=:campaign_id  AND TenantId = :tenantId and call_status='InProgress' and rec_upt_date < DATEADD(minute, -15, GETDATE())";
    public static final String GET_CAMPAIGN_START_TIME_RT = "SELECT TOP 1 rec_add_dt FROM ivx.[call_retry_det] WHERE campaign_id = :campaign_id  AND TenantId = :tenantId AND campaign_stopstatus != 'NTC' ORDER BY rec_add_dt ASC";
    public static final String GET_CONT_MAP_DET = "SELECT [number_of_field],[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11], " +
            " [reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_mapping_det] where account=:account AND TenantId = :tenantId";
//	public static final String GET_DYANMIC_CONTACT_DET_CT = "select campaign_id,campaign_name,customer_mobile_number,actionId,agent_userid,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11] FROM [cbmcx].ivx.[contact_det_new_1] where campaign_id=:campaign_id ";
//	public static final String GET_DYANMIC_CONTACT_DET_CT = "select campaign_id,campaign_name,customer_mobile_number,actionId,agent_userid,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11] FROM [cbmcx].ivx.[contact_det_new_1] where campaign_id=:campaign_id and call_status!='ANSWERED'";

//	public static final String GET_DYANMIC_CONTACT_RETRY = "select campaign_id,campaign_name,customer_mobile_number,actionId,agent_userid,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11] FROM [cbmcx].ivx.[contact_det_new_1] where campaign_id = :campaignId AND call_retry_count <= :retryCount AND call_status!='New' AND call_status!='ANSWERED' AND call_status!='InProgress' AND call_status!='INVALID NO' and call_status!='DNC' and campaign_stopstatus!='NTC'";
//	public static final String GET_DYANMIC_CONTACT_RETRY = "select campaign_id,campaign_name,customer_mobile_number,actionId,agent_userid,call_status,call_retry_count,language,rec_upt_date,   [reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11] FROM [cbmcx].ivx.[contact_det_new_1] where campaign_id = :campaignId AND call_retry_count <= :retryCount AND call_status!='New' AND call_status!='ANSWERED' AND call_status!='InProgress' AND call_status!='INVALID NO' and call_status!='DNC' and campaign_stopstatus!='NTC'";

    public static final String GET_DYANMIC_CONTACT_RETRY = "select campaign_id,campaign_name,customer_mobile_number,actionId,agent_userid,call_status,call_retry_count,language,rec_upt_date,outerCallerId,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where campaign_id = :campaignId AND TenantId = :tenantId AND call_retry_count <= :retryCount AND call_status!='New' AND call_status!='ANSWERED' AND call_status!='InProgress' AND call_status!='INVALID NO' and call_status!='DNC' and campaign_stopstatus!='NTC' and call_status!='Scheduled' order by actionId asc";
    //	public static final String GET_DYANMIC_CONTACT_DET_CT = "select campaign_id,campaign_name,customer_mobile_number,actionId,agent_userid,call_status,call_retry_count,language,rec_upt_date,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11] FROM [cbmcx].ivx.[contact_det_new_1] where campaign_id=:campaign_id and campaign_stopstatus!='NTC'";
    public static final String UPDATE_DYANMIC_CONTACT_DET_CT = "update ivx.contact_det_new_1 set agent_userid=:agent_userid where actionId =:actionId and customer_mobile_number=:customer_mobile_number and campaign_id=:campaign_id and TenantId=:tenantId";
    public static final String UPDATE_BATCH_DYANMIC_CONTACT_DET_CT = 
    	    "UPDATE ivx.contact_det_new_1 " +
    	    "SET agent_userid=:agent_userid " +
    	    "WHERE actionId=:actionId AND customer_mobile_number=:customer_mobile_number " +
    	    "AND campaign_id=:campaign_id AND TenantId=:tenantId";

    public static final String GET_DYANMIC_CONTACT_DET_CT = "select campaign_id,campaign_name,customer_mobile_number,actionId,agent_userid,call_status,call_retry_count,language,rec_upt_date,upload_history_id,outerCallerId,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where campaign_id=:campaign_id  AND TenantId = :tenantId and call_status='New' and call_status!='Scheduled' and campaign_stopstatus!='NTC' order by actionId asc";

    public static final String UPDATE_ASSIGNED_DYANMIC_CONTACT_DET_CT = "update ivx.contact_det_new_1 set agent_userid as NULL where actionId =:actionId and customer_mobile_number=:customer_mobile_number and campaign_id=:campaign_id AND TenantId = :tenantId";

    //public static final String GET_CAMPAIGN_START_END_TIME = "select campaign_id,campaign_name, FROM [cbmcx].ivx.[contact_det_new_1] where agent_userid=:agent_userid";


    //public static final String GET_AGENT_BASED_CONTACT_DET = "select campaign_id,campaign_name,customer_mobile_number,agent_userid,actionId,call_status,disposition,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11] FROM [cbmcx].ivx.[contact_det_new_1] where agent_userid=:agent_userid";
    //public static final String GET_CONTACT_ASSIGNED_TO_AGENT = "select count(*) from ivx.contact_det_new_1 where customer_mobile_number =:customer_mobile_number and campaign_id =:campaign_id";
    public static final String GET_CAMPAIGN_BASED_CONTACT_DET = "select campaign_id,campaign_name,customer_mobile_number,agent_userid,actionId,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where campaign_id=:campaign_id AND TenantId = :tenantId";

    public static final String GET_ASSIGNED_AGENT_BASED_ON_SUPERVISOR = "select Agent FROM ivx.[agent_sup_mapping] where Supervisor=:Supervisor";
    public static final String GET_SUPERVISOR_BASED_ON_CONTACT = "select campaign_id,campaign_name,customer_mobile_number,agent_userid,actionId,call_status,disposition,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where agent_userid=:agent_userid AND TenantId = :tenantId";

    public static final String GET_AGENT_BASED_CONTACT_STATUS_DET = "select campaign_id,campaign_name,customer_mobile_number,agent_userid,actionId,call_status,disposition,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where agent_userid=:agent_userid AND TenantId = :tenantId";
    public static final String GET_AGENT_SKILSET = "select SkillSet from ivx.[usermanagement_det] where UserId=:UserId AND TenantId = :tenantId";


    //	public static final String GET_QUEUE_AGENT_DET="select count(*) from ivx.[new_agent_status_det] where agentID=:agentID";
    public static final String GET_QUEUE_AGENT_DET = "select count(*) from ivx.[queue_agent_status_det] where agentID=:agentID and queue_name=:queue_name ";
    public static final String GET_QUEUE_PAUSED_AGENT_DET = "select count(*) from ivx.[queue_agent_status_det] where stateinterface=:extn and queue_name=:queue_name ";


    //public static final String INSERT_QUEUE_AGENT_DET = "insert into ivx.new_agent_status_det (agentID,agent_status,queue_name,loginTime,rec_upt_date,queue,MemberName,interface,stateinterface,membership,penalty,callstaken,lastcall,lastpause,incall,status,paused,pausedreason,ringinuse,wrapuptime) values (:agentID,:agent_status,:queue_name,:loginTime,GETDATE(),:queue,:MemberName,:interface,:stateinterface,:membership,:penalty,:callstaken,:lastcall,:lastpause,:incall,:status,:paused,:pausedreason,:ringinuse,:wrapuptime)";
//	public static final String INSERT_QUEUE_AGENT_DET = "insert into ivx.new_agent_status_det (agentID,agent_status,queue_name,loginTime,rec_upt_date,MemberName,interface,stateinterface,membership,penalty,callstaken,lastcall,lastpause,incall,paused,pausedreason,ringinuse,wrapuptime) values (:agentID,:agent_status,:queue_name,:loginTime,GETDATE(),:member,:interface,:stateinterface,:membership,:penalty,:callstaken,:lastcall,:lastpause,:incall,:paused,:pausedreason,:ringinuse,:wrapuptime)";

    //	public	static	final String	INSERT_QUEUE_AGENT_DET	= "insert into ivx.new_agent_status_det (agentID,agent_status,queue_name,loginTime,rec_upt_date,MemberName,interface,stateinterface,membership,penalty,callstaken,lastcall,lastpause,incall,paused,pausedreason,ringinuse,wrapuptime) values (:agentID,:agent_status,:queue_name,:loginTime,GETDATE(),:member,:interface,:stateinterface,:membership,:penalty,:callstaken,:lastcall,:lastpause,:incall,:paused,:pausedreason,:ringinuse,:wrapuptime)";
    public static final String INSERT_QUEUE_AGENT_DET = "insert into ivx.queue_agent_status_det (agentID, agent_status, queue_name, rec_upt_date, MemberName, interface, stateinterface,paused, pausedreason,TenantId) values (:agentID, :agent_status, :queue_name, current_timestamp, :member, :interface, :stateinterface, :paused, :pausedreason,:tenantId)";
//			"insert into ivx.queue_agent_status_det (agentID,agent_status,queue_name,loginTime,rec_upt_date,MemberName,interface,stateinterface,membership,penalty,callstaken,lastcall,lastpause,incall,paused,pausedreason,ringinuse,wrapuptime) values (:agentID,:agent_status,:queue_name,:loginTime,GETDATE(),:member,:interface,:stateinterface,:membership,:penalty,:callstaken,:lastcall,:lastpause,:incall,:paused,:pausedreason,:ringinuse,:wrapuptime)";


    public static final String UPDATE_QUEUE_AGENT_DET = "update ivx.queue_agent_status_det set agent_status=:agent_status,rec_upt_date=GETDATE(),paused=:paused,pausedreason=:pausedreason where stateinterface=:extn and queue_name=:queue_name AND TenantId = :tenantId";
//	public	static	final String UPDATE_QUEUE_AGENT_DET_1	= "update ivx.queue_agent_status_det set agent_status=:agent_status,rec_upt_date=GETDATE(),paused=:paused,pausedreason=:pausedreason where agentID=:agentID and queue_name=:queue_name";

    //	public static final String UPDATE_QUEUE_AGENT_DET = "update ivx.new_agent_status_det set agent_status=:agent_status,queue_name=:queue_name,loginTime=:loginTime,rec_upt_date=GETDATE() where agentID=:agentID";

    //	public static final String GET_AVAIL_AGENT_FROM_QUEUE ="select top(1) agentID from [cbmcx].ivx.[queue_agent_status_det]  where [agent_status]='1'  and queue_name=:queue order by rec_upt_date";
//	public static final String GET_AVAIL_AGENT_FROM_QUEUE	="select top(1) agentID,stateinterface from [cbmcx].ivx.[queue_agent_status_det]  where [agent_status]='1'  and queue_name=:queue order by rec_upt_date";
    public static final String GET_AVAIL_AGENT_FROM_QUEUE = "select top(1) agentID,stateinterface from ivx.[queue_agent_status_det]  where [agent_status]='1'  AND TenantId = :tenantId and paused='0' and queue_name=:queue order by rec_upt_date";
    public static final String GET_AVAIL_AGENT_FROM_QUEUE_PROGRESSIVE = "select top(1) agentID,stateinterface from ivx.[queue_agent_status_det]  where [agent_status]='1' AND TenantId = :tenantId and paused='0' and queue_name=:queue order by rec_upt_date asc";
    public static final String GET_AVAIL_AGENT_FROM_QUEUE_PROGRESSIVE_SCHEDULED = "select top(1) agentID,stateinterface from ivx.[queue_agent_status_det]  where [agent_status]='1' AND TenantId = :tenantId and paused='0' order by rec_upt_date asc";
    public static final String GET_COUNT_AVAIL_AGENT_FROM_QUEUE = "select  count(*) from ivx.[queue_agent_status_det]  where [agent_status]IN (1, 6, 2) AND TenantId = :tenantId and paused='0' and queue_name=:queue";
    public static final String GET_CONTACT_DET_BY_CUSTOMERNUMBER = "select campaign_id,campaign_name,customer_mobile_number,agent_userid,actionId,call_status,[language],call_retry_count,upload_history_id,rec_upt_date,contact_id,subskill_set,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where customer_mobile_number=:customerNumber AND TenantId = :tenantId";
    public static final String GET_LEAD_DELINQUENT_DETAIL = "select [campaign_id],campaign_name,actionId,customer_mobile_number,disposition,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where actionId=:actionId ";
    public static final String GET_CUSTOMER_DETAIL = "select [campaign_id],campaign_name,actionId,customer_mobile_number,disposition,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where customer_mobile_number LIKE :customer_mobile_number AND TenantId = :tenantId order by rec_upt_date desc";
    public static final String GET_SKILLSET_QUEUEID = "SELECT skillName,VDNQueueId from ivx.skillset_det_new where TenantId = :tenantId";
    //	public	static final String UPDATE_QUEUE_AGENT_DET = "update ivx.new_agent_status_det set agent_status=:agent_status,loginTime=:loginTime,rec_upt_date=GETDATE() where agentID=:agentID and queue_name=:queue_name";

    //			"update ivx.queue_agent_status_det set agent_status=:agent_status,loginTime=:loginTime,rec_upt_date=GETDATE() where agentID=:agentID and queue_name=:queue_name";
    public static final String ACTIVE_STATUS_CAMPAIGN_ID = "update ivx.campaign_det SET status = :status where campaign_id = :campaign_id AND TenantId = :tenantId";
//	public static final String GET_NO_LINES_USED = "select concurrent_call from ivx.campaign_det where campaign_id=(select campaign_id from ivx.campaign_status where campaign_frontendstatus = 'Running')";

    public static final String GET_NO_LINES_USED = "SELECT cd.concurrent_call FROM ivx.campaign_det cd INNER JOIN ivx.campaign_status cs ON cd.campaign_id = cs.campaign_id WHERE cs.campaign_frontendstatus = 'Running' AND cd.TenantId = :tenantId ";
    public static final String GET_DYANMIC_CONTACT_SCHEDULED = "select campaign_id,campaign_name,customer_mobile_number,actionId,agent_userid,call_status,call_retry_count,language,rec_upt_date,outerCallerId,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where campaign_id = :campaignId AND TenantId = :tenantId  AND call_retry_count <= :retryCount AND campaign_stopstatus!='NTC' and call_status='Scheduled' order by actionId asc";
    public static final String INSERT_QUEUE_EVENT_DET = "insert into ivx.queue_event_det (customerphone,actionid,uniqueid,campaignname,queueid,callmode,queueentertime,queueenterflag,skillset,TenantId) values (:customerphone,:actionid,:uniqueid,:campaignname,:queueid,:callmode,:queueentertime,'Y',:queueid,:tenantId)";
    public static final String UPDATE_QUEUE_EVENT_DET = "UPDATE ivx.[queue_event_det] SET callconnecttime=:callconnecttime,SLAmet=:SLAmet,queuewaittime=:queuewaittime WHERE actionid=:actionid and uniqueid=:uniqueid AND TenantId = :tenantId ";
    public static final String UPDATE_DIAL_QUEUE_EVENT_DET = "UPDATE ivx.[queue_event_det] SET  customerphone=:customerphone,campaignname=:campaignname,queueid=:queueid,callmode = :callmode,dialstarttime=:dialstarttime,connectedagentextn=:connectedagentextn,queueenterflag='N',skillset=:skillset WHERE  actionid=:actionid and uniqueid=:uniqueid AND TenantId = :tenantId ";
    public static final String INSERT_QUEUE_ABANDONED_EVENT_DET = "insert into ivx.queue_event_det (customerphone,actionid,uniqueid,campaignname,queueid,callmode,calldisconnect,isabondoned,queueenterflag,TeanantId) values (:customerphone,:actionid,:uniqueid,:campaignname,:queueid,:callmode,:calldisconnect,:isabondoned,'N',:tenantId)";
    //	public static final String GET_MAX_WAIT_QUEUE_TIME= "SELECT TOP 1 DATEDIFF(SECOND, queueentertime, GETDATE()) AS MAXTIME FROM [cbmcx].ivx.[queue_event_det]  where queueid=:queueid and queueenterflag='N' ORDER BY queueentertime ASC";
//    public static final String GET_MAX_WAIT_QUEUE_TIME = "SELECT TOP 1 DATEDIFF(SECOND, queueentertime, GETDATE()) AS MAXTIME FROM ivx.[queue_event_det]  where queueid=:queueid and queueenterflag='Y' AND CONVERT(DATE, queueentertime) = CONVERT(DATE, GETDATE()) ORDER BY queueentertime ASC";
    public static final String GET_MAX_WAIT_QUEUE_TIME = "SELECT TOP 1 DATEDIFF(SECOND, queueentertime, GETDATE()) AS MAXTIME FROM ivx.[queue_event_det]  where skillset=:skillset  AND TenantId = :tenantId and queueenterflag='Y' AND CONVERT(DATE, queueentertime) = CONVERT(DATE, GETDATE()) ORDER BY queueentertime ASC";

    //		"SELECT TOP 1 DATEDIFF(SECOND, queueentertime, GETDATE()) AS MAXTIME FROM [cbmcx].ivx.[queue_event_det]  where queueid=:queueid and queueenterflag='Y' ORDER BY queueentertime DESC";
//		"SELECT TOP 1 DATEDIFF(SECOND, queueentertime, GETDATE()) AS MAXTIME FROM ivx.[queue_event_det]  where queueid=:queueid and queueenterflag='Y' ORDER BY queueentertime ASC";


    public static final String GET_QUEUE_WAIT_TIME = "select queueentertime from ivx.queue_event_det where actionid=:actionid and uniqueid=:uniqueid ";
    public static final String GET_QUEUE_SLA_VALUE = "select [ServiceLevelGoal] from ivx.[skillset_det_new] where skillName=:VDNQueueId AND TenantId = :tenantId ";


    public static final String GET_OFFERED_CALLS = "SELECT count(*) FROM ivx.[queue_event_det]  where queueid=:queueid  AND TenantId = :tenantId and queueentertime between :startTime and :endTime";
    public static final String GET_SLAMET_CALLS = "SELECT count(*) FROM ivx.[queue_event_det]  where queueid=:queueid  AND TenantId = :tenantId and queueentertime between :startTime and :endTime";

    public static final String GET_SKILLSETNAME_BY_QUEUEID = " SELECT TOP 1 skillName FROM ivx.campaign_det WHERE queueName =:VDNQueueId AND TenantId = :tenantId ";

    public static final String GET_SKILLSET_BY_QUEUEID = "SELECT TOP 1 sd.skillsetid FROM ivx.skillset_det_new sd JOIN ivx.campaign_det cd ON sd.skillName = cd.skillName WHERE cd.queueName = :VDNQueueId AND cd.TenantId = :tenantId  ";

    public static final String GET_AGENT_PERFORMANCE = "SELECT TOP (1) [AgentID], RANK() OVER (ORDER BY CASE WHEN [AverageHandleTimeInSeconds] IS NULL THEN 1 ELSE 0 END,[AverageHandleTimeInSeconds] ASC,CASE WHEN [SLAPercentage] IS NULL THEN 1 ELSE 0 END, [SLAPercentage] DESC) AS Rank FROM ivx.[AgentMetrics] where TenantId = :tenantId  ORDER BY Rank";
    //	public static final String GET_ACD_OFFERED_CALLS ="SELECT count(*) FROM ivx.[call_detail_report]  where direction='Inbound' and start_date_time between :startTime and :endTime";
    public static final String GET_ACD_OFFERED_CALLS = "SELECT count(*) FROM ivx.[call_detail_report]  where direction='Inbound'  AND TenantId = :tenantId and start_date_time between :startTime and :endTime";

    //	public static final String UPDATE_QUEUE_ABANDONED_EVENT_DET = "update ivx.queue_event_det set customerphone=:customerphone,actionid=:actionid,uniqueid=:uniqueid,campaignname=:campaignname,queueid=:queueid,callmode=:callmode,calldisconnect=:calldisconnect,isabondoned=:isabondoned,queueenterflag='N'";
    public static final String UPDATE_QUEUE_ABANDONED_EVENT_DET = "update ivx.queue_event_det set customerphone=:customerphone,campaignname=:campaignname,callmode=:callmode,calldisconnect=:calldisconnect,isabondoned=:isabondoned,queueenterflag='N',queueid=:queueid where actionid=:actionid and uniqueid=:uniqueid AND TenantId = :tenantId ";

    public static final String Update_Q_ABDND_IN_CONTACT_TABLE = "update ivx.call_detail_report set call_status='Abandoned' where customerphone=:customerphone and actionid=:actionid and uniqueId=:uniqueId AND TenantId = :tenantId ";
    //	public static final String Update_Q_ABDND_IN_CONTACT_TABLE = "update ivx.call_detail_report set call_status='Abandoned' where customerphone=:customerphone and actionid=:actionid and uniqueid=:uniqueid";
    public static final String GET_USERGROUP_NAMES = "SELECT distinct(usergroupName)  FROM ivx.usergroup_det where TenantId = :tenantId ";
    //	public static final String INSERT_CDR_DET = "insert into ivx.call_detail_report (campaign_id,campaign_name,action_id,vdn_number,ani) values (:campaign_id,:campaign_name,:action_id,:vdn_number,:ani)";
    public static final String INSERT_CDR_DET = "insert into ivx.call_detail_report (campaign_id,campaign_name,action_id,vdn_number,ani,upload_history_id,created_date,uniqueid,campaign_stopstatus,skill_set,TenantId) values (:campaign_id,:campaign_name,:action_id,:vdn_number,:ani,:upload_history_id,GETDATE(),:uniqueId,'NA',:skill_set,:tenantId)";

    //		"insert into ivx.call_detail_report (campaign_id,campaign_name,action_id,vdn_number,ani,upload_history_id,created_date,uniqueid,skill_set) values (:campaign_id,:campaign_name,:action_id,:vdn_number,:ani,:upload_history_id,GETDATE(),:uniqueId,:skill_set)";
    public static final String GET_ACTION_ID_AVAIL = "select actionId from ivx.contact_det_new_1 where actionId=:actionId AND TenantId = :tenantId ";
    //08/07
//	public	static	final String UPDATE_CDR_DET	= "update ivx.call_detail_report set call_status=:call_status,call_retry_count=:retryCount,start_date_time=:call_start_time,end_date_time=:call_end_time,retry_first_attempt=:retry_first_attempt where actionId=:actionId";
    public static final String UPDATE_CDR_DET = "update ivx.call_detail_report set call_status=:call_status,retry_count=:retryCount,start_date_time=:call_start_time,end_date_time=:call_end_time,retry_first_attempt=:retry_first_attempt,campaign_stopstatus='NA',campaign_name=:campaign_name,campaign_id=:campaign_id where action_id=:actionId and uniqueid=:uniqueid AND TenantId = :tenantId ";    //	public static final String UPDATE_CDR_DET = "update ivx.call_detail_report set call_status=:call_status,call_retry_count=:retryCount,start_date_time=:call_start_time,end_date_time=:call_end_time where actionId=:actionId";
    public static final String GET_DNC_CONTACT_LIST = "select contactNumber FROM ivx.[DNC_Contact] where dncId=:dncId and TenantId = :tenantId ";

    public static final String GET_AGENT_BASED_CONTACT_DET = "select campaign_id,campaign_name,customer_mobile_number,agent_userid,actionId,call_status,disposition,outerCallerId,[reserve_1],[reserve_2],[reserve_3],[reserve_4],[reserve_5],[reserve_6],[reserve_7],[reserve_8],[reserve_9],[reserve_10],[reserve_11],[reserve_12],[reserve_13],[reserve_14],[reserve_15],[reserve_16],[reserve_17],[reserve_18],[reserve_19],[reserve_20],[reserve_21],[reserve_22],[reserve_23],[reserve_24],[reserve_25],[reserve_26],[reserve_27],[reserve_28],[reserve_29],[reserve_30] FROM ivx.[contact_det_new_1] where agent_userid=:agent_userid  AND TenantId = :tenantId and campaign_id in (";


    //	public static final String GET_AGENTBASED_CAMPAIGNIDS = " select distinct campaign_id from ivx.[contact_det_new_1] where agent_userid=:agent_userid";
    public static final String GET_AGENTBASED_CAMPAIGNIDS = "SELECT DISTINCT cdn1.campaign_id FROM ivx.[contact_det_new_1] cdn1 JOIN ivx.[campaign_status] cs ON cdn1.campaign_id = cs.campaign_id WHERE cdn1.agent_userid = :agent_userid AND cs.campaign_frontendstatus = 'Running' AND cdn1.TenantId = :tenantId ";
    public static final String GET_CAMPAIGN_START_AND_END_DATE = "SELECT TOP 1 start_date,end_date,start_time,end_time FROM ivx.[campaign_det] where campaign_id=:campaign_id AND TenantId = :tenantId ";

    public static final String GET_ACTIVE_CAMPAIGN_STATUS = "select campaign_status from ivx.[campaign_status] where campaign_id=:campaign_id AND TenantId = :tenantId ";
//	public	static	final	String	Update_Q_ABDND_IN_CDR= "update ivx.call_detail_report set call_status='Abandoned' where ani=:ani and action_id=:actionid";

    public static final String Update_Q_ABDND_IN_CONTACT_DET = "update ivx.contact_det_new_1 set call_status='ABANDONED',call_retry_count=:call_retry_count where actionId=:actionId AND TenantId = :tenantId ";
    //
    public static final String Update_Q_ABDND_IN_CDR = "update ivx.call_detail_report set call_status='ABANDONED' where action_id=:actionid AND TenantId = :tenantId ";


    public static final String UPDATE_IN_CALL_RETRY_TABLE = "update ivx.call_retry_det set call_status='ABANDONED' where actionId=:actionId and uniqueId=:uniqueId AND TenantId = :tenantId ";

    public static final String GET_ABANDONED_BASEDON_ACTIONID = "select TOP 1 isabondoned from ivx.[queue_event_det] where actionid=:actionid AND TenantId = :tenantId   order by queueentertime desc";
    public static final String UPDATE_QUEUE_WAIT_TIME_CDR = "UPDATE ivx.[call_detail_report] SET  agentqwait_time=:queuewaittime WHERE action_id=:actionid and uniqueid=:uniqueid AND TenantId = :tenantId ";
//	public static final String UPDATE_QUEUE_WAIT_TIME_CDR = "UPDATE ivx.[call_detail_report] SET  agentqwait_time=:queuewaittime WHERE action_id=:actionid and uniqueid=:uniqueid";


    public static final String GET_ACTION_UNIQUEID_AVAIL = "select count(*) from ivx.[call_detail_report] where action_id=:actionid and uniqueid=:uniqueid AND TenantId = :tenantId ";
    public static final String INSERT_CALL_DET_IN_CDR = "INSERT INTO ivx.call_detail_report (campaign_id,action_id, call_status,retry_count,retry_first_attempt,created_date,start_date_time,end_date_time,uniqueid,campaign_name,ani,TenantId) VALUES (:campaign_id,:action_id, :callStatus,:retryCount,'1', GETDATE(),:call_start_time,:call_end_time,:uniqueid,:campaign_name,:ani,:tenantId)";
    public static final String GET_CAMPAIGN_ID_CDR = "select campaign_id from  ivx.contact_det_new_1 where actionId=:actionid AND TenantId = :tenantId ";

    public static final String GET_CAMPAIGN_NAME_CDR = "select campaign_name from  ivx.contact_det_new_1 where actionId=:actionid AND TenantId = :tenantId ";

    public static final String GET_CAMPAIGN_RT_ANSWERED_COUNT = "SELECT COUNT(*) FROM ivx.contact_det_new_1 WHERE campaign_name = :campaignname AND TenantId = :tenantId  AND call_status = :disposition AND campaign_stopstatus != 'NTC'";

    public static final String GET_CAMPAIGN_RT_ANSWERED_COUNT_IN_CDR = "select COUNT(*) from ivx.call_detail_report where campaign_name=:campaignname  AND TenantId = :tenantId AND call_status=:disposition and (campaign_stopstatus != 'NTC' OR campaign_stopstatus IS NULL)";
//			"select COUNT(*) from ivx.call_detail_report where campaign_name=:campaignname AND call_status=:disposition";

    public static final String GET_CAMPAIGN_RT_ANSWEREDSUCC_COUNT = "select COUNT(*) from ivx.call_detail_report where campaign_name=:campaignname AND TenantId = :tenantId  AND call_status=:disposition and agent_id is not null and (campaign_stopstatus != 'NTC' OR campaign_stopstatus IS NULL)";

    //			"select COUNT(*) from ivx.call_detail_report where campaign_name=:campaignname AND call_status=:disposition and agent_id is not null";
    public static final String GET_CAMPAIGN_RT_ANSWEREDDISC_COUNT = "select COUNT(*) from ivx.call_detail_report where campaign_name=:campaignname AND TenantId = :tenantId  AND call_status=:disposition and agent_id is null and (campaign_stopstatus != 'NTC' OR campaign_stopstatus IS NULL)";

//			"select COUNT(*) from ivx.call_detail_report where campaign_name=:campaignname AND call_status=:disposition and agent_id is null";

    public static final String UPDATE_NTC_STATUS_IN_CDR = "update ivx.call_detail_report set campaign_stopstatus='NTC' where campaign_id =:campaign_id AND TenantId = :tenantId ";
    public static final String UPDATE_QUEUE_DATA = "UPDATE ivx.[queue_data_supervisor] SET call_offer_count = :callOfferCount,call_answered_count = :callAnsweredCount, call_abandoned_count = :callAbandonedCount,rec_updated_date_time = GETDATE() WHERE queue_name = :queueName AND TenantId = :tenantId ";


    public static final String INSERT_QUEUE_DATA = "INSERT INTO ivx.[queue_data_supervisor] (queue_name, call_offer_count, call_answered_count, call_abandoned_count, rec_updated_date_time,TenantId) VALUES (:queueName, :callOfferCount, :callAnsweredCount, :callAbandonedCount, GETDATE(),:tenantId)";


    public static final String CHECK_DATA_AVAILABILITY = "SELECT COUNT(*) FROM queue_data WHERE queue_name=:queueName  AND TenantId = :tenantId AND rec_updated_date_time=GETDATE()";

    public static final String GET_SUPERVISOR_DATA_RT = "SELECT TOP 1 * FROM ivx.queue_data_supervisor	WHERE queue_name =:queueName  AND TenantId = :tenantId AND CAST(rec_updated_date_time AS DATE) = CAST(GETDATE() AS DATE) ORDER BY rec_updated_date_time DESC";
//	public static final String GET_CONTACT_DET_REPORT =	"SELECT c.contact_id, c.campaign_id, c.campaign_name, c.customer_mobile_number, FORMAT(c.rec_add_dt, 'dd-MMM-yyyy hh:mm:ss tt') AS rec_add_dt_formatted, c.caller_response, c.call_status, c.call_duration, c.call_retry_count, c.reserve_1, (SELECT TOP 1 CASE WHEN cd.call_status = 'ANSWERED' THEN CASE WHEN cd.agent_id IS NULL OR cd.agent_id = 'NULL' OR cd.agent_id = '' THEN 'Disconnected Before entering into Queue.' ELSE 'Connected With Agent : ' + cd.agent_id END WHEN cd.call_status = 'ABANDONED' OR cd.call_status = 'Missed Call' THEN 'Disconnect In Queue' ELSE '-' END FROM ivx.call_detail_report cd WHERE cd.uniqueid = c.uniqueid ORDER BY cd.created_date) AS status FROM ivx.contact_det_new_1 c where ";

    public static final String GET_CONTACT_DET_REPORT = "SELECT c.contact_id, c.campaign_id, c.campaign_name, c.customer_mobile_number, FORMAT(c.rec_add_dt, 'dd-MMM-yyyy hh:mm:ss tt') AS rec_add_dt_formatted, c.caller_response, c.call_status, c.call_duration, c.call_retry_count, c.reserve_1, CASE WHEN cd.call_status = 'ANSWERED' THEN CASE WHEN cd.agent_id IS NULL OR cd.agent_id = 'NULL' OR cd.agent_id = '' THEN 'Disconnected Before entering into Queue.' ELSE 'Connected With Agent: ' + cd.agent_id END WHEN cd.call_status = 'ABANDONED' OR cd.call_status = 'Missed Call' THEN 'Disconnect In Queue' ELSE '-' END AS status FROM ivx.contact_det_new_1 c LEFT JOIN ivx.call_detail_report cd ON c.uniqueid = cd.uniqueid where cd.TenantId = :tenantId and";
    public static final String GET_CONTACT_DET_REPORT_AGENT_BASED_SP = "EXEC T_sp_GetContactDetailsReport :startDate, :endDate, :campaignId, :contactNo, :callerResponse,:tenantId, :offset,:limit";
    public static final String IS_PREVIEW_CAMPAIGN_ID = "select count(*) from ivx.campaign_det where campaign_id =:campaign_id AND TenantId = :tenantId  and DailingMode='Preview'";
    public static final String IS_IVR_CAMPAIGN_ID = "select count(*) from ivx.campaign_det where campaign_id =:campaign_id  AND TenantId = :tenantId and campaignType='IVR based CBM'";
    public static final String PREVIEW_CAMPAIGN_LIST = "SELECT distinct(campaign_id) FROM ivx.[campaign_status] where campaign_frontendstatus = 'Running'  AND TenantId = :tenantId and campaign_id in( select campaign_id from ivx.campaign_det where DailingMode='Preview')";

    public static final String GET_CONTACT_DET_REPORT_IVR = "SELECT contact_id,campaign_id,campaign_name,last_four_digits,customer_mobile_number,total_due,minimum_payment,format(due_date,'dd-MMM-yyyy hh:mm:ss tt'),caller_response ,call_status ,call_duration ,call_retry_count,reserve_1,reserve_4 FROM ivx .contact_det_new_1 where  cd.TenantId = :tenantId and";

    public static final String GET_CONTACT_DET_REPORT_IVR_SP = "EXEC T_sp_GetContactDetailsIVR :startDate, :endDate, :campaignId, :contactNo, :callerResponse,:tenantId,:offset,:limit";

    public static final String GET_CAMPAIGN_DET_RT_COUNT =
            "SELECT COUNT(cs.campaign_id) AS TotalCount FROM ivx.[campaign_status] cs " +
                    "INNER JOIN ivx.campaign_det cd  ON cs.campaign_id = cd.campaign_id " +
                    "WHERE cd.status = 1  AND cd.TenantId = :tenantId " +
                    "AND (cs.campaign_frontendstatus <> 'Start'" +
                    "AND cs.campaign_frontendstatus <> 'notready' " +
                    "AND cs.campaign_frontendstatus IS NOT NULL)";
//			"select Count(campaign_id) FROM ivx.campaign_det where status=1";

    public static final String GET_CAMPAIGN_DET_RT_BY_USERGROUP_COUNT =
            "SELECT COUNT(cs.campaign_id) AS TotalCount FROM ivx.[campaign_status] cs " +
                    "INNER JOIN ivx.campaign_det cd  ON cs.campaign_id = cd.campaign_id " +
                    "WHERE cd.groupname = :userGroup  AND cd.TenantId = :tenantId AND cd.status = 1 AND (cs.campaign_frontendstatus <> 'Start' " +
                    "AND cs.campaign_frontendstatus <> 'notready' AND cs.campaign_frontendstatus IS NOT NULL)";


//    public static final String GET_SUMMARY_REPORT_DET_COUNT = "select count(*)"
//            + "  from ivx.contact_det_new_1"
//            + "  where cast(rec_add_dt as date) between :startDate and :endDate and campaign_id =:name AND TenantId = :tenantId "
//            + "  group by campaign_name,format(rec_add_dt,'dd-MMM-yyyy')";
    
    public static final String GET_SUMMARY_REPORT_DET_COUNT = "select count(*)"
            + "  from ivx.contact_det_new_1"
            + "  where cast(rec_add_dt as date) between :startDate and :endDate and campaign_id =:name AND TenantId = :tenantId ";
            

    public static final String GET_CONTACT_DET_REPORT_COUNT = "SELECT count(contact_id) FROM ivx.contact_det_new_1 where TenantId = :tenantId and ";


    public static final String GET_QUEUEID_BY_SKILLSETID = "SELECT cd.[queueName] FROM ivx.[campaign_det] cd JOIN ivx.[skillset_det_new] ss ON cd.skillName = ss.skillName WHERE cd.status = '1'  AND cd.TenantId = :tenantId AND ss.skillsetId =:skillsetId";
    public static final String GET_QUEUE_CONFIG_BY_NAME =
            "SELECT TOP 1 * FROM [ivx].[queue_Skillset] WHERE queue_name = :queueName AND TenantId = :tenantId ";
    
    public static final String GET_CAMPIAGN_CONTACT_DET= "SELECT customer_mobile_number " +
            "FROM ivx.contact_det_new_1 " +
            "WHERE campaign_id = :campaignId AND campaign_stopstatus != 'NTC'";

    public static final String FETCH_SKILLSET_QUERY  =
            "SELECT name, inbound_location, inbound_dnid,tenantId " +
                    "FROM ivx.inboundroute " +
                    "WHERE inbound_dnid = :id";

    public static final String GET_SUPERVISOR_SKILLSETS_ALL_TENANTS =
            "SELECT u.TenantId, u.UserId, asm.SkillSet " +
                    "FROM ivx.usermanagement_det u " +
                    "JOIN ivx.agent_skillset_mapping asm ON u.PBXExtn = asm.PbxExt " +
                    "WHERE u.UserRole = 'Supervisor' " +
                    "ORDER BY u.TenantId, u.UserId, asm.SkillSet";
 
 
    public static final String GET_SUPERVISOR_SKILLSETS_BY_TENANT =
            "SELECT u.TenantId, u.UserId, asm.SkillSet " +
                    "FROM ivx.usermanagement_det u " +
                    "JOIN ivx.agent_skillset_mapping asm ON u.PBXExtn = asm.PbxExt " +
                    "WHERE u.UserRole = 'Supervisor' AND u.TenantId = :tenantId " +
                    "ORDER BY u.TenantId, u.UserId, asm.SkillSet";

    public static final String GET_ABANDONED_BY_ACTIONID="SELECT TOP 1 contact_id, actionId, channelId, customer_mobile_number, " +
            "subskill_set, call_start_time, call_status " +
            "FROM [ivx].[contact_det_new_1] " +
            "WHERE actionId = :actionId " +
            "ORDER BY rec_upt_date DESC";

    public static final String GET_TENANT_ID_BY_ACTIONID = "select Top 1 TenantId from  ivx.contact_det_new_1 where  actionId=:actionid";

    public static final String GET_CAMPAIGN_RT_ABANDONED_COUNT = "SELECT COUNT(*) FROM ivx.contact_det_new_1 WHERE campaign_name = :campaignname AND TenantId = :tenantId  AND call_status = :disposition AND isAbandonedinQueue=:isAbandonedinQueue AND campaign_stopstatus != 'NTC'";

}

