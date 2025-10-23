package com.cognicx.ivx.constant;

public class AgentQueryConstant {
    public static final String INSERT_CALL_BACK_SCHEDULE = "INSERT INTO ivx.callback_schedule (scheduled_date, scheduled_time, type, digital_notification, dialplan_or_queue, campaign, agent,actionId,NewActionId,TenantId) VALUES (:scheduledDate, :scheduledTime, :type, :digitalNotification, :dialplanOrQueue, :AssignCampaign, :Agent,:actionId,:NewActionId,:tenantId)";

    public static final String GET_CAMPAIGN_DET_BY_USERGROUP_FOR_AGENT = "SELECT cd.campaign_id, cd.name, cd.queueName, cd.dispositionID FROM ivx.campaign_det cd JOIN ivx.agent_skillset_mapping asm ON cd.skillname = asm.SkillSet WHERE cd.TenantId=:tenantId and cd.status = '1' AND cd.DailingMode <> 'Preview' AND cd.campaignType <> 'IVR based CBM' AND asm.PbxExt = :PbxExt";
    //    public static final String GET_CAMPAIGN_DET_BY_USERGROUP_FOR_AGENT = "SELECT campaign_id, name,queueName,dispositionID FROM ivx.campaign_det WHERE status='1' and DailingMode <> 'Preview' and campaignType <> 'IVR based CBM' and queueName in (select QueueId from ivx.agent_skillset_mapping where PbxExt=:PbxExt)";
//            "SELECT campaign_id, name,queueName,dispositionID FROM ivx.campaign_det WHERE status='1' and DailingMode <> 'Preview' and groupname=(select usergroupName from ivx.usergroup_det where usergroupType=:groupType and usergroupName=:groupName)";
    public static final String GET_DIALPLAN_LIST = "SELECT DISTINCT Queue FROM ivx.campaign_det WHERE TenantId=:tenantId and Queue IS NOT NULL";
    //    public static final String GET_CAMPAIGN_DET_BY_DIALPLAN = "SELECT name FROM ivx.campaign_det WHERE Queue = :Queue and DailingOption ='Agent Based' AND campaign_id IN (SELECT campaign_id FROM ivx.campaign_status WHERE campaign_frontendstatus = 'running')";
//    public static final String GET_CAMPAIGN_DET_BY_DIALPLAN = "SELECT cd.name FROM ivx.campaign_det cd JOIN ivx.campaign_status cs ON cd.campaign_id = cs.campaign_id WHERE cd.TenantId=:tenantId and cd.Queue = :Queue AND cd.DailingOption = 'Agent Based' AND cs.campaign_frontendstatus = 'running'";

    public static final String GET_CAMPAIGN_DET_BY_DIALPLAN =
            "SELECT cd.name FROM ivx.campaign_det cd " +
                    "JOIN ivx.campaign_status cs ON cd.campaign_id = cs.campaign_id " +
                    "WHERE cd.TenantId = :tenantId " +
                    "AND cd.Queue = :queue " +
                    "AND cd.DailingOption = 'Agent Based' " +
                    "AND cs.campaign_frontendstatus = 'running'";

    public static final String GET_CAMPAIGN_ACTIVE_QUEUE = "SELECT DISTINCT [queueName] FROM ivx.[campaign_det] WHERE TenantId=:tenantId and [status] = '1' AND [queueName] IS NOT NULL";

    //    public static final String GET_DISPOSITION_LIST = "SELECT dispItem FROM ivx.[disposition_code_det] WHERE dispId = (SELECT dispId FROM ivx.[disposition_management] WHERE dispositionName =:disposition)";
    public static final String GET_DISPOSITION_LIST =   "SELECT dcd.dispItem FROM [ivx].[disposition_code_det] dcd INNER JOIN ivx.[disposition_management] dm ON dcd.dispId = dm.dispId WHERE dm.dispositionName = :disposition AND dm.TenantId = :tenantId";

    public static final String AGENT_HANGUP = "INSERT INTO ivx.agent_hangup (PbxExt, ActionId, reason,TenantId) VALUES (:PbxExt, :ActionId, :reason,:tenantId)";
    public static final String AGENT_HANGUP_MOBILE_USER = "INSERT INTO ivx.agent_mobile_user_hangup (PbxExt, ActionId, channelId,response,rec_add_date,TenantId) VALUES (:PbxExt, :ActionId, :channelId,:response,GETDATE(),:tenantId)";
    public static final String UPDATE_IN_CONTACT_DET = "update ivx.contact_det_new_1 set campaign_name=:campaign_name,campaign_id=:campaign_id,call_status=:call_status,rec_upt_date=:rec_upt_date,agent_userid=:agent_userid where TenantId=:tenantId and actionId=:actionId";

    public static final String INSERT_IN_CONTACT_DET = "INSERT INTO ivx.contact_det_new_1 (actionId, campaign_name, campaign_id, call_status, rec_upt_date, agent_userid,customer_mobile_number,call_retry_count,TenantId) VALUES (:actionId, :campaign_name, :campaign_id, :call_status, :rec_upt_date, :agent_userid,:customer_mobile_number,:call_retry_count,:tenantId)";
    //    public static final String AGENT_DAY_ACTIVITY = "SELECT \n" +
//            "    DATEADD(HOUR, DATEDIFF(HOUR, 0, rec_add_date), 0) AS Hour,\n" +
//            "    COUNT(DISTINCT CASE WHEN status = 'login' AND prevStatus = '' THEN agentName END) AS LoginCount,\n" +
//            "    COUNT(DISTINCT CASE WHEN prevStatus = 'NotReady' THEN agentName END) AS NotReadyCount,\n" +
//            "    COUNT(DISTINCT CASE WHEN prevStatus = 'busy' THEN agentName END) AS BusyCount\n" +
//            "FROM  [cbmcx].ivx.[agent_update_status]\n" +
//            "WHERE queueId <> 'N/A'\n" +
//            "GROUP BY DATEADD(HOUR, DATEDIFF(HOUR, 0, rec_add_date), 0)\n" +
//            "ORDER BY Hour";
    public static final String GET_AGENT_STATE = "SELECT [agentName],[loginId] ,[pbxExt] ,[type] ,[channel] ,[skillsetName],status ,[currentStatus] FROM ivx.[agent_update_status] where TenantId=:tenantId and loginId =:loginId order by rec_add_date desc";


    public static final String AGENT_DAY_ACTIVITY = "SELECT \n" +
            "    DATEADD(HOUR, DATEDIFF(HOUR, 0, rec_add_date), 0) AS Hour,\n" +
            "    COUNT(DISTINCT CASE WHEN status = 'login' AND prevStatus = '' THEN agentName END) AS LoginCount,\n" +
            "    COUNT(DISTINCT CASE WHEN prevStatus = 'Not Ready' THEN agentName END) AS NotReadyCount,\n" +
            "    COUNT(DISTINCT CASE WHEN prevStatus = 'busy' THEN agentName END) AS BusyCount\n" +
            "FROM  \n" +
            "    ivx.[agent_update_status]\n" +
            "WHERE \n" +
            "    queueId <> 'N/A' \n" +
            "    AND agentName IN (SELECT Agent FROM ivx.[agent_sup_mapping] WHERE Supervisor=:supervisor AND TenantId = :tenantId)\n" +
            "    AND TenantId = :tenantId\n" +
            "GROUP BY \n" +
            "    DATEADD(HOUR, DATEDIFF(HOUR, 0, rec_add_date), 0)\n" +
            "ORDER BY \n" +
            "    Hour;\n";

    public static final String NOTIFICATION_CLEAR_ALL = "update ivx.user_notification_list SET [read] = 'Yes' where TenantId=:tenantId and userId=:userId";
    public static final String NOTIFICATION_CLEAR_BY_ID = "UPDATE ivx.user_notification_list SET [read] = 'Yes' where TenantId=:tenantId and uuid = :uuid";
    public static final String MISSED_CALL_CLEAR_ALL = "update ivx.user_missedcall_list SET [read] = 'Yes' where TenantId=:tenantId and userId=:userId";
    public static final String MISSED_CALL_CLEAR_BY_ID = "UPDATE ivx.user_missedcall_list SET [read] = 'Yes'  where TenantId=:tenantId and uuid=:uuid";


    public static final String INSERT_MISSED_CALL = "INSERT INTO ivx.user_missedcall_list (uuid, userId, customerNumber, actionId, type, message,TenantId) VALUES (:uuid, :userId, :customerNumber, :actionId, :type, :message,:tenantId)";
    public static final String INSERT_NOTIFICATION = "INSERT INTO ivx.user_notification_list (uuid, userId, message,TenantId) VALUES (:uuid, :userId, :message,:tenantId)";
    public static final String SELECT_ALL_NOTIFICATIONS =
            "SELECT uuid, userId, message,created_at FROM ivx.user_notification_list where TenantId=:tenantId and userId = :userId and ([read] != 'Yes' OR [read] IS NULL)";

    public static final String SELECT_ALL_MISSED_CALLS =
            "SELECT uuid, userId, customerNumber, actionId, type,message,created_at FROM ivx.user_missedcall_list where TenantId=:tenantId and userId = :userId and ([read] != 'Yes' OR [read] IS NULL)";


    public static final String UPDATE_AGENT_STATUS = "UPDATE ivx.[agent_update_status] SET [status] = :agentStatus,[type] = :type,campaignId=:campaignId where TenantId=:tenantId and [id] = :id";
    public static final String INSERT_UI_LOG = "INSERT INTO ivx.agent_ui_logs (ringTime, pbxExt, crmData,uniqueId,created_date,TenantId) VALUES (:ringTime,:pbxExt,:crmData,:uniqueId,GETDATE(),:tenantId)";


    public static final String INSERT_AI_AGENT_TRANSFER_FLAG =
            "INSERT INTO ivx.ai_agent_transfer_log " +
                    "(transfer_flag, sip_trunk, trunk_type, customer_id, transfer_vdn, call_uuid, audio_socket_channel_id,TenantId) " +
                    "VALUES (:transferFlag, :sipTrunk, :trunkType, :customerId, :transferVdn, :callUuid, :audioSocketChannelId,:tenantId)";


    public static final String GET_AI_AGENT_TRANSFER_FLAG = "SELECT id, transfer_flag, sip_trunk, trunk_type, customer_id, transfer_vdn, call_uuid, audio_socket_channel_id FROM ivx.ai_agent_transfer_log where TenantId=:tenantId and call_uuid = :calluuid ORDER BY created_at DESC";

    public static final String INSERT_AUDIO_SOCKET_LOG =
            "INSERT INTO ivx.Audio_Socket_Log (Aninum, Uuid, FileUrl, ApiResponse,tenantId) " +
                    "VALUES (:aninum, :uuid, :fileUrl, :apiResponse,:tenantId)";
}
