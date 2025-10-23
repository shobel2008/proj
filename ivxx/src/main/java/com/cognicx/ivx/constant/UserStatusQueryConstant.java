package com.cognicx.ivx.constant;

public class UserStatusQueryConstant {
    public static final String GET_USER_ID = "select count(*) from ivx.agent_update_status where TenantId=:tenantId";

    public static final String  INSERT_USER_STATUS = "insert into ivx.user_status(userStatusId,status_name,status_desc,enabled,status_code) values (:userStatusId,:status_name,:status_desc,:enabled,:status_code)";

    public static final String GET_AGENT_DET = "SELECT status_id, status_name,TenantId FROM ivx.agent_status_list where TenantId=:tenantId and not_ready_code_id IS NULL ORDER BY status_id;";

    public static final String GET_NOT_READY ="SELECT  not_ready_code_id, not_ready_code_description,TenantId FROM ivx.agent_status_list where status_name = 'Not Ready' AND not_ready_code_id IS NOT NULL ORDER BY not_ready_code_id";

    public static  final String INSERT_AGENT_UPDATE_STATUS = "insert into ivx.agent_update_status(id,agentName,status,reason,pbxExt,rec_add_date,actionId,queueId,prevStatus,currentStatus,statusTime,asteriskStatus,loginId,type,channel,skillsetName,campaignId,prevreason,TenantId) values(:id,:agentName,:status,:reason,:pbxExt,GETDATE(),:actionId,:queueId,:prevStatus,:currentStatus,:statusTime,:asteriskStatus,:loginId,:type,:channel,:skillsetName,:campaignId,:prevreason,:tenantId)";
}
