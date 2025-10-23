package com.cognicx.ivx.constant;

public class SkillsetQueryConstant {

//	public static final String INSERT_SKILLSET_DET = "INSERT INTO ivx.skillset_det_new(skillsetId,skillName,Language,TimeZone,ChannelType,ServiceLevelThreshold,ServiceLevelGoal,FirstCallResolution,AbandonedRateThreshold,ShortCallThreshold,ShortAbandonedThreshold,CountAbandonedSLA,Disposition,[ForceACW],[ForceACWSec],[AutoAnswer] ,[AutoAnswerValue],[VDNQueueId] ,[RoutingStrategy],[NoAnswer]) "
//			+ "VALUES (:skillsetId,:skillName,:Language,:TimeZone,:ChannelType,:ServiceLevelThreshold,:ServiceLevelGoal,:FirstCallResolution,:AbandonedRateThreshold,:ShortCallThreshold,:ShortAbandonedThreshold,:CountAbandonedSLA,:Disposition,:ForceACW,:ForceACWSec,:AutoAnswer,:AutoAnswerValue,:VDNQueueId,:RoutingStrategy,:NoAnswer)";
//	public static final String INSERT_SKILLSET_DET = "INSERT INTO ivx.skillset_det_new(skillsetId,skillName,Language,TimeZone,ChannelType,ServiceLevelThreshold,ServiceLevelGoal,FirstCallResolution,AbandonedRateThreshold,ShortCallThreshold,ShortAbandonedThreshold,CountAbandonedSLA,Disposition,VDNQueueId) "
//			+ "VALUES (:skillsetId,:skillName,:Language,:TimeZone,:ChannelType,:ServiceLevelThreshold,:ServiceLevelGoal,:FirstCallResolution,:AbandonedRateThreshold,:ShortCallThreshold,:ShortAbandonedThreshold,:CountAbandonedSLA,:Disposition,:VDNQueueId)";

	public static final String INSERT_SKILLSET_DET = "INSERT INTO ivx.skillset_det_new(skillsetId,skillName,Language,TimeZone,ChannelType,ServiceLevelThreshold,ServiceLevelGoal,FirstCallResolution,AbandonedRateThreshold,ShortCallThreshold,ShortAbandonedThreshold,CountAbandonedSLA,Disposition,[ForceACW],[ForceACWSec],[AutoAnswer] ,[AutoAnswerValue],[VDNQueueId] ,[RoutingStrategy],[NoAnswer],TenantId) "
			+ "VALUES (:skillsetId,:skillName,:Language,:TimeZone,:ChannelType,:ServiceLevelThreshold,:ServiceLevelGoal,:FirstCallResolution,:AbandonedRateThreshold,:ShortCallThreshold,:ShortAbandonedThreshold,:CountAbandonedSLA,:Disposition,:ForceACW,:ForceACWSec,:AutoAnswer,:AutoAnswerValue,:VDNQueueId,:RoutingStrategy,:NoAnswer,:tenantId)";


	public static final String GET_SKILLSET_ID = "select max(SUBSTRING(skillsetId, 3, 100)) from ivx.skillset_det_new where TenantId=:tenantId";
	public static final String GET_SKILLSET_DET = "SELECT skillsetId,skillName,Language,TimeZone,ChannelType,ServiceLevelThreshold,ServiceLevelGoal,FirstCallResolution,AbandonedRateThreshold,ShortCallThreshold,ShortAbandonedThreshold,CountAbandonedSLA,Disposition,[ForceACW],[ForceACWSec],[AutoAnswer] ,[AutoAnswerValue],[VDNQueueId] ,[RoutingStrategy],[NoAnswer],TenantId FROM ivx.skillset_det_new where TenantId=:tenantId order by skillsetId desc";

//	public static final String GET_SKILLSET_DET = "SELECT skillsetId,skillName,Language,TimeZone,ChannelType,ServiceLevelThreshold,ServiceLevelGoal,FirstCallResolution,AbandonedRateThreshold,ShortCallThreshold,ShortAbandonedThreshold,CountAbandonedSLA,Disposition,[ForceACW],[ForceACWSec],[AutoAnswer] ,[AutoAnswerValue],[VDNQueueId] ,[RoutingStrategy],[NoAnswer] FROM ivx.skillset_det_new order by skillsetId desc";

//	public static final String UPDATE_SKILLSET_DET = "UPDATE ivx.skillset_det_new SET skillName=:skillName,Language=:Language,TimeZone=:TimeZone,ChannelType=:ChannelType,ServiceLevelThreshold=:ServiceLevelThreshold,ServiceLevelGoal=:ServiceLevelGoal,FirstCallResolution=:FirstCallResolution,AbandonedRateThreshold=:AbandonedRateThreshold,ShortCallThreshold=:ShortCallThreshold,ShortAbandonedThreshold=:ShortAbandonedThreshold,CountAbandonedSLA=:CountAbandonedSLA,Disposition=:Disposition,VDNQueueId=:VDNQueueId  WHERE skillsetId=:skillsetId";

//	public static final String UPDATE_SKILLSET_DET = "UPDATE ivx.skillset_det_new SET skillName=:skillName,Language=:Language,TimeZone=:TimeZone,ChannelType=:ChannelType,ServiceLevelThreshold=:ServiceLevelThreshold,ServiceLevelGoal=:ServiceLevelGoal,FirstCallResolution=:FirstCallResolution,AbandonedRateThreshold=:AbandonedRateThreshold,ShortCallThreshold=:ShortCallThreshold,ShortAbandonedThreshold=:ShortAbandonedThreshold,CountAbandonedSLA=:CountAbandonedSLA,Disposition=:Disposition,ForceACW=:ForceACW,ForceACWSec=:ForceACWSec,AutoAnswer=:AutoAnswer,AutoAnswerValue=:AutoAnswerValue,VDNQueueId=:VDNQueueId,RoutingStrategy=:RoutingStrategy,NoAnswer=:NoAnswer WHERE skillsetId=:skillsetId";

	public static final String UPDATE_SKILLSET_DET = "UPDATE ivx.skillset_det_new SET skillName=:skillName,Language=:Language,TimeZone=:TimeZone,ChannelType=:ChannelType,ServiceLevelThreshold=:ServiceLevelThreshold,ServiceLevelGoal=:ServiceLevelGoal,FirstCallResolution=:FirstCallResolution,AbandonedRateThreshold=:AbandonedRateThreshold,ShortCallThreshold=:ShortCallThreshold,ShortAbandonedThreshold=:ShortAbandonedThreshold,CountAbandonedSLA=:CountAbandonedSLA,Disposition=:Disposition,ForceACW=:ForceACW,ForceACWSec=:ForceACWSec,AutoAnswer=:AutoAnswer,AutoAnswerValue=:AutoAnswerValue,VDNQueueId=:VDNQueueId,RoutingStrategy=:RoutingStrategy,NoAnswer=:NoAnswer where TenantId=:tenantId and skillsetId=:skillsetId";

	public static final String VALIDATE_SKILLSET_NAME = "select count(1) from [ivx].[skillset_det] where TenantId=:tenantId and skillName=:skillName";

	public static final String GET_SKILLSET_DET_NAME = "SELECT skillsetId,skillName,Disposition FROM ivx.skillset_det_new where TenantId=:tenantId and ChannelType <> 'InBound' order by skillsetId desc";

}
