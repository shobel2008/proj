package com.cognicx.ivx.constant;

public class UserManagementQueryConstant {
//    public static final String INSERT_USER_DET = "insert into ivx.usermanagement_det(userKey,FirstName,LastName,EmailId,MobNum,UserId,UserPassword,UserRole,PBXExtn,Agent,userGroup,status,rec_add_date) values (:userKey,:FirstName,:LastName,:EmailId,:MobNum,:UserId,:UserPassword,:UserRole,:PBXExtn,:Agent,:userGroup,:status,GETDATE())";
    public static final String INSERT_USER_DET = "insert into ivx.usermanagement_det(userKey,FirstName,LastName,EmailId,MobNum,UserId,UserPassword,UserRole,PBXExtn,Agent,userGroup,status,rec_add_date,TenantId) values (:userKey,:FirstName,:LastName,:EmailId,:MobNum,:UserId,:UserPassword,:UserRole,:PBXExtn,:Agent,:userGroup,:status,GETDATE(),:tenantId)";

    public static final String INSERT_AGENT_DET = "insert into ivx.[agent_sup_mapping](Agent,TenantId) values (:Agent,:tenantId)";
    public static final String UPDATE_AGENT_DET = "UPDATE ivx.[agent_sup_mapping] SET Supervisor=:Supervisor where TenantId=:tenantId and Agent=:Agent";


    public static final String GET_USER_ID = "select count(*) from ivx.usermanagement_det where TenantId=:tenantId";
    public static final String GET_NO_USER = "select count(*) from ivx.usermanagement_det where TenantId=:tenantId and UserRole <> 'Admin'";
//	public static final String GET_USER_DET = "SELECT userKey,FirstName,LastName,EmailId,MobNum,UserId,UserPassword,UserRole,PBXExtn,SkillSet,Agent,userGroup,status from ivx.usermanagement_det";

    public static final String GET_USER_DET = "SELECT userKey,FirstName,LastName,EmailId,MobNum,UserId,UserPassword,UserRole,PBXExtn,Agent,userGroup,status,TenantId from ivx.usermanagement_det where TenantId=:tenantId and UserRole != 'Admin' order by rec_add_date desc";
//    public static final String UPDATE_USER_DET = "UPDATE ivx.usermanagement_det SET FirstName = :FirstName,LastName = :LastName,EmailId = :EmailId,MobNum = :MobNum,UserRole = :UserRole,PBXExtn = :PBXExtn, Agent=:Agent, userGroup=:userGroup, status=:status WHERE UserId = :UserId";
    public static final String UPDATE_USER_DET = "UPDATE ivx.usermanagement_det SET FirstName = :FirstName,LastName = :LastName,EmailId = :EmailId,MobNum = :MobNum,UserRole = :UserRole,PBXExtn = :PBXExtn, Agent=:Agent, userGroup=:userGroup, status=:status WHERE UserId = :UserId and TenantId=:tenantId";

    public static final String GET_AVAIL_AGENT = "select Agent from ivx.agent_sup_mapping where TenantId=:tenantId and Supervisor is NULL";
    public static final String GET_ROLE_DET = "select RoleId, Role from ivx.user_role_det ";

//    public static final String GET_AVAIL_AGENT_DETAILS = "SELECT FirstName,LastName,UserId,Agent FROM ivx.usermanagement_det where UserId IN (select Agent from ivx.agent_sup_mapping where Supervisor is NULL)";

//    public static final String GET_AVAIL_AGENT_DETAILS = "SELECT um.FirstName, um.LastName, um.UserId, um.Agent FROM ivx.usermanagement_det um INNER JOIN ivx.agent_sup_mapping asm ON um.UserId = asm.Agent WHERE asm.Supervisor IS NULL";

    public static final String GET_AVAIL_AGENT_DETAILS = "SELECT FirstName, LastName, UserId, Agent FROM ivx.usermanagement_det where TenantId=:tenantId and UserRole='Agent'";

    public static final String GET_AGENT_DETAILS_BYID = "SELECT FirstName,LastName,UserId,TenantId from ivx.usermanagement_det where TenantId=:tenantId and UserId=:userId";

    public static final String GET_USER_DET_BYID = "SELECT userKey, UserId, UserPassword, UserRole, EmailId, FirstName, LastName, MobNum, userGroup, PBXExtn, Agent, status FROM ivx.usermanagement_det where UserId =:UserId and TenantId=:tenantId  COLLATE Latin1_General_CS_AS";
//	public static final String GET_USER_DET_BYID = "SELECT userKey, UserId, UserPassword, UserRole, EmailId, FirstName, LastName, MobNum, userGroup, PBXExtn, SkillSet, Agent,Disposition status FROM ivx.usermanagement_det WHERE UserId =:UserId COLLATE Latin1_General_CS_AS"	;
//	public static final String GET_USER_DET_BYID = "SELECT userKey,UserId,UserPassword,UserRole,EmailId,FirstName,LastName,MobNum,userGroup,PBXExtn,SkillSet,Agent,status from ivx.usermanagement_det where UserId=:UserId";
public static final String GET_USER_DET_USERGROUP = "SELECT userKey,FirstName,LastName,EmailId,MobNum,UserId,UserPassword,UserRole,PBXExtn,Agent,userGroup,status,Disposition,image,TenantId  FROM ivx.usermanagement_det where TenantId=:tenantId and userGroup=:groupName and UserRole != 'Admin' order by rec_add_date desc";

//    public static final String GET_USER_DET_USERGROUP = "SELECT userKey,FirstName,LastName,EmailId,MobNum,UserId,UserPassword,UserRole,PBXExtn,Agent,userGroup,status,Disposition,image  FROM ivx.usermanagement_det where userGroup=:groupName and UserRole != 'Admin' order by rec_add_date desc";
    public static final String UPDATE_AGENT_DET_REMOVE_SUP = "UPDATE ivx.agent_sup_mapping SET Supervisor = NULL where TenantId=:tenantId and Supervisor = :Supervisor";

    public static final String VALIDATE_USER_ID = "select count(1) from ivx.[usermanagement_det] where TenantId=:tenantId and UserId=:UserId";
    public static final String VALIDATE_USER_EXTN = "select count(1) from ivx.[usermanagement_det] where TenantId=:tenantId and PBXExtn=:PBXExtn";
    public static final String VALIDATE_USER_EMAIL = "select count(1) from ivx.[usermanagement_det] where TenantId=:tenantId and EmailId=:EmailId";
    public static final String VALIDATE_USER_PHONE = "select count(1) from ivx.[usermanagement_det] where TenantId=:tenantId and MobNum=:MobNum";
    public static final String GET_RT_AGENT_DET = "SELECT userId,State,Device,logstatus,rec_upt_date,rec_login_date,rec_logout_date from ivx.[agent_status_det] where TenantId=:tenantId";

    public static final String GET_AVAIL_AGENT_FORCAMPAIGN = "SELECT TOP 1 * FROM ivx.[agent_status_det] where TenantId=:tenantId and State='Reachable' ORDER BY [rec_upt_date]";


//    public static final String UPDATE_USER_DET_BY_PASSWORD = "UPDATE ivx.usermanagement_det SET FirstName = :FirstName,LastName = :LastName,EmailId = :EmailId,MobNum = :MobNum,UserRole = :UserRole,PBXExtn = :PBXExtn, Agent=:Agent, userGroup=:userGroup, status=:status, UserPassword=:UserPassword WHERE UserId = :UserId";
    public static final String UPDATE_USER_DET_BY_PASSWORD = "UPDATE ivx.usermanagement_det SET FirstName = :FirstName,LastName = :LastName,EmailId = :EmailId,MobNum = :MobNum,UserRole = :UserRole,PBXExtn = :PBXExtn, Agent=:Agent, userGroup=:userGroup, status=:status, UserPassword=:UserPassword where TenantId=:tenantId and UserId = :UserId";

    //	public static final String GET_AGENT_DET = "SELECT userKey,FirstName,LastName,UserId from ivx.usermanagement_det where UserRole= 'Agent'";
    public static final String GET_AGENT_DET = "SELECT userKey,FirstName,LastName,UserId,TenantId from ivx.usermanagement_det where TenantId=:tenantId and UserRole IN ('Agent','Supervisor')";

       
    //	public static final String GET_AGENT_MAP_SUP_DET = "WITH RankedAgents AS (SELECT [agentName], [loginId], [pbxExt], [type], [channel], [skillsetName], [status], [currentStatus], [queueId], [campaignId], ROW_NUMBER() OVER (PARTITION BY [loginId] ORDER BY [rec_add_date] DESC) AS rn FROM ivx.[agent_update_status] WHERE [loginId] IN (SELECT [Agent] FROM ivx.[agent_sup_mapping] WHERE Supervisor = :supervisor)) SELECT [agentName], [loginId], [pbxExt], [type], [channel], [skillsetName], [status], [currentStatus], [queueId], [campaignId] FROM RankedAgents WHERE rn = 1;";
    public static final String GET_AGENT_MAP_SUP_DET = "SELECT RankedAgents.[agentName], RankedAgents.[loginId], RankedAgents.[pbxExt], RankedAgents.[type], RankedAgents.[channel], RankedAgents.[skillsetName], RankedAgents.[status], RankedAgents.[currentStatus], RankedAgents.[queueId], RankedAgents.[campaignId],FORMAT(RankedAgents.[rec_add_date], 'yyyy-MM-dd''T''HH:mm:ss') FROM (SELECT aus.[agentName], aus.[loginId], aus.[pbxExt], aus.[type], aus.[channel], aus.[skillsetName], aus.[status], aus.[currentStatus], aus.[queueId], aus.[campaignId], aus.[rec_add_date], ROW_NUMBER() OVER (PARTITION BY aus.[loginId] ORDER BY aus.[rec_add_date] DESC) AS rn FROM ivx.[agent_update_status] aus INNER JOIN ivx.[agent_sup_mapping] asm ON aus.[loginId] = asm.[Agent] WHERE asm.[Supervisor] =:supervisor  AND aus.[tenantId] = :tenantId) AS RankedAgents WHERE RankedAgents.rn = 1";

    public static final String GET_ROLE_BY_ID = "select UserRole from ivx.[usermanagement_det] where TenantId=:tenantId and UserId = :agentId";

    public static final String GET_IDS_SUP = "SELECT [Agent] FROM ivx.[agent_sup_mapping] where TenantId=:tenantId and Supervisor =:agentId";
    public static final String GET_AGENT_STATUS = "SELECT agent_status,paused,incall FROM ivx.[queue_agent_status_det] where TenantId=:tenantId and agentID=:agentID";
    public static final String DELETE_USER_DET = "Delete from ivx.agent_skillset_mapping where TenantId=:tenantId and PbxExt=:PbxExt";
    public static final String GET_AVAIL_AGENT_FOR_SUPERVISOR = "select Agent from ivx.agent_sup_mapping where TenantId=:tenantId and Supervisor=:Supervisor";
}
