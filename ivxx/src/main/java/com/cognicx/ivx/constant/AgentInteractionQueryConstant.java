package com.cognicx.ivx.constant;

public class AgentInteractionQueryConstant {
    public static final String INSERT_AGENT_INTERACTION = "INSERT INTO ivx.agent_interaction (aniNumber, agentId, actionId, dins, date, arrivalTime,connectedTime, disconnectedTime, skillGroup, channel, callStatus, duration, direction, recording, download, disposition,rec_add_time,calluuid,isTranscript,TenantId) VALUES (:aniNumber, :agentId, :actionId, :dins, :date, :arrivalTime, :connectedTime, :disconnectedTime, :skillGroup, :channel, :callStatus, :duration, :direction, :recording, :download, :disposition,GETDATE(),:calluuid,'false',:tenantId)";
    public static final String GET_ID = "select count(id) from ivx.agent_interaction where TenantId=:tenantId";
//    public static final String GET_LIST = "SELECT *  FROM ivx.agent_interaction WHERE agentId=:agentId order by rec_add_time desc OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";
    //    public static final String GET_LIST_FOR_SUPERVISOR ="SELECT * FROM ivx.agent_interaction WHERE agentId IN (SELECT agentId FROM ivx.agent_sup_mapping WHERE Supervisor = :agentId) ORDER BY rec_add_time DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";


    public static final String GET_LIST = "SELECT * FROM (SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId and agentId = :agentId UNION ALL  SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId and agentId = :agentId) AS combined_results ORDER BY combined_results.rec_add_time DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY ";

//    public static final String GET_LIST_FOR_SUPERVISOR = "SELECT DISTINCT ai.* FROM dbo.AgentInteractionView ai INNER JOIN ivx.agent_sup_mapping asm ON ai.agentId = asm.agent or ai.agentId =:agentId WHERE asm.Supervisor = :agentId ORDER BY rec_add_time DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

    public static final String GET_LIST_FOR_SUPERVISOR = "SELECT DISTINCT ai.* FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId "
            + " UNION ALL "
            + "SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId "
            + ") ai "
            + "INNER JOIN ivx.agent_sup_mapping asm "
            + "ON ai.agentId = asm.agent OR ai.agentId = :agentId "
            + "WHERE asm.Supervisor = :agentId "
            +"  AND ai.TenantId = :tenantId " 
            + "ORDER BY ai.rec_add_time DESC "
            + "OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

//SELECT ai.* FROM ivx.agent_interaction ai INNER JOIN ivx.agent_sup_mapping asm ON ai.agentId = asm.agent WHERE asm.Supervisor = :agentId

    public static final String GET_LIST_ALL_FOR_AI = "SELECT DISTINCT ai.* FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView "
            + "UNION ALL "
            + "SELECT * FROM dbo.AgentInteractionHistoricalView  "
            + ") ai "
            + "WHERE ai.TenantId=:tenantId and ai.direction <> 'Outbound' AND ai.actionId <> '' "
            + "ORDER BY ai.rec_add_time DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY ";




    public static final String GET_LIST_ALL = "SELECT * FROM ( " +
            "        SELECT * FROM dbo.AgentInteractionView " +
            "        where TenantId=:tenantId and agentId = :agentId AND rec_add_time >= DATEADD(MONTH, -3, GETDATE()) " +
            "        UNION ALL " +
            "        SELECT * FROM dbo.AgentInteractionHistoricalView " +
            "        where TenantId=:tenantId and agentId = :agentId AND rec_add_time >= DATEADD(MONTH, -3, GETDATE()) " +
            "        ) combined_results ORDER BY rec_add_time DESC ";

    //            "SELECT *  FROM ivx.agent_interaction WHERE agentId=:agentId order by rec_add_time desc";
//    public static final String GET_LIST_FOR_SUPERVISOR_ALL = "SELECT DISTINCT ai.* FROM ivx.agent_interaction ai INNER JOIN ivx.agent_sup_mapping asm ON ai.agentId = asm.agent or ai.agentId =:agentId WHERE asm.Supervisor = :agentId ORDER BY rec_add_time DESC";

    public static final String GET_LIST_FOR_SUPERVISOR_ALL = "SELECT DISTINCT ai.* FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId  "
            + " UNION ALL "
            + " SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId  "
            + ") ai "
            + "INNER JOIN ivx.agent_sup_mapping asm "
            + "ON ai.agentId = asm.agent OR ai.agentId = :agentId "
            + "WHERE asm.Supervisor = :agentId "
            +"  AND ai.TenantId = :tenantId "
            + "ORDER BY ai.rec_add_time DESC";


    public static final String GET_LINK = "SELECT recording FROM ( " +
            " SELECT recording FROM  dbo.AgentInteractionView where TenantId=:tenantId and id = :id UNION ALL " +
            " SELECT recording FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId and id = :id ) combined_results ";

    //            "SELECT recording FROM ivx.agent_interaction WHERE id=:id";
//    public static final String GET_LIST_REPORT = "SELECT * FROM ivx.agent_interaction WHERE agentId = :agentId AND CAST(rec_add_time AS DATE) >= :startdate AND CAST(rec_add_time AS DATE) <= :enddate AND direction = :direction AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR disposition = :disposition) ORDER BY rec_add_time DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";
    //    		+ "OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

    public static final String GET_LIST_REPORT = "SELECT * FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId "
            + " UNION ALL "
            + "SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId "
            + ") ai "
            + "WHERE ai.agentId = :agentId "
            +"  AND ai.TenantId = :tenantId "
            + "AND CAST(ai.rec_add_time AS DATE) >= :startdate "
            + "AND CAST(ai.rec_add_time AS DATE) <= :enddate "
            + "AND ai.direction = :direction "
            + "AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition) "
            + "ORDER BY ai.rec_add_time DESC "
            + "OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

//    public static final String GET_LIST_REPORT_SUPERVISOR = "SELECT DISTINCT ai.* FROM ivx.agent_interaction ai INNER JOIN ivx.agent_sup_mapping asm ON ai.agentId = asm.agent or ai.agentId =:agentId WHERE asm.Supervisor = :agentId AND CAST(rec_add_time AS DATE) >= :startdate AND CAST(rec_add_time AS DATE) <= :enddate AND ai.direction = :direction AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition) ORDER BY rec_add_time DESC OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";
//            "SELECT * FROM ivx.agent_interaction WHERE agentId = :agentId AND rec_add_time BETWEEN :startdate AND :enddate AND direction = :direction AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR disposition = :disposition) ORDER BY rec_add_time DESC";

    //Ison Filter Fix
  /*  public static final String GET_LIST_REPORT_SUPERVISOR = "SELECT DISTINCT ai.* FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId "
            + " UNION ALL "
            + "SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId "
            + ") ai "
            + "INNER JOIN ivx.agent_sup_mapping asm "
            + "ON ai.agentId = asm.agent OR ai.agentId = :agentId "
            + "WHERE asm.Supervisor = :agentId "
            +"  AND ai.TenantId = :tenantId "
            + "AND CAST(ai.rec_add_time AS DATE) >= :startdate "
            + "AND CAST(ai.rec_add_time AS DATE) <= :enddate "
            + "AND ai.direction = :direction "
            + "AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition) "
            + "ORDER BY ai.rec_add_time DESC "
            + "OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";
*/
    public static final String GET_LIST_REPORT_SUPERVISOR =
    	    "SELECT DISTINCT ai.* FROM ( " +
    	    "SELECT * FROM dbo.AgentInteractionView WHERE TenantId = :tenantId " +
    	    "UNION ALL " +
    	    "SELECT * FROM dbo.AgentInteractionHistoricalView WHERE TenantId = :tenantId " +
    	    ") ai " +
    	    "INNER JOIN ivx.agent_sup_mapping asm " +
    	    "ON ai.agentId = asm.agent OR ai.agentId = :agentId " +
    	    "WHERE asm.Supervisor = :agentId " +
    	    "AND ai.TenantId = :tenantId " +
    	    "AND CAST(ai.rec_add_time AS DATE) >= :startdate " +
    	    "AND CAST(ai.rec_add_time AS DATE) <= :enddate " +
    	    "AND ai.direction = :direction " +
    	    "AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition) ";

    
    
//    public static final String GET_LIST_REPORT_ALL = "SELECT * FROM ivx.agent_interaction WHERE agentId = :agentId AND CAST(rec_add_time AS DATE) >= :startdate AND CAST(rec_add_time AS DATE) <= :enddate AND direction = :direction AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR disposition = :disposition) ORDER BY rec_add_time DESC";
    //    		+ "OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

    public static final String GET_LIST_REPORT_ALL = "SELECT * FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId "
            + " UNION ALL "
            + "SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId "
            + ") ai "
            + "WHERE ai.agentId = :agentId "
            +"  AND ai.TenantId = :tenantId "
            + "AND CAST(ai.rec_add_time AS DATE) >= :startdate "
            + "AND CAST(ai.rec_add_time AS DATE) <= :enddate "
            + "AND ai.direction = :direction "
            + "AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition) "
            + "ORDER BY ai.rec_add_time DESC";

//    public static final String GET_LIST_REPORT_SUPERVISOR_ALL = "SELECT DISTINCT ai.* FROM ivx.agent_interaction ai INNER JOIN ivx.agent_sup_mapping asm ON ai.agentId = asm.agent or ai.agentId =:agentId WHERE asm.Supervisor = :agentId AND CAST(rec_add_time AS DATE) >= :startdate AND CAST(rec_add_time AS DATE) <= :enddate AND ai.direction = :direction AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition) ORDER BY rec_add_time DESC";

    public static final String GET_LIST_REPORT_SUPERVISOR_ALL = "SELECT DISTINCT ai.* FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId "
            + " UNION ALL "
            + "SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId "
            + ") ai "
            + "INNER JOIN ivx.agent_sup_mapping asm "
            + "ON ai.agentId = asm.agent OR ai.agentId = :agentId "
            + "WHERE asm.Supervisor = :agentId "
            +"  AND ai.TenantId = :tenantId "
            + "AND CAST(ai.rec_add_time AS DATE) >= :startdate "
            + "AND CAST(ai.rec_add_time AS DATE) <= :enddate "
            + "AND ai.direction = :direction "
            + "AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition) "
            + "ORDER BY ai.rec_add_time DESC";


    //

//    public static final String GET_LIST_REPORT_COUNT = "SELECT count(Distinct id) FROM ivx.agent_interaction WHERE agentId = :agentId AND CAST(rec_add_time AS DATE) >= :startdate AND CAST(rec_add_time AS DATE) <= :enddate AND direction = :direction AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR disposition = :disposition)";
    //    OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";
//    public static final String GET_LIST_REPORT_SUPERVISOR_COUNT = "SELECT COUNT(DISTINCT ai.id)  FROM ivx.agent_interaction ai INNER JOIN ivx.agent_sup_mapping asm ON ai.agentId = asm.agent or ai.agentId =:agentId WHERE asm.Supervisor = :agentId AND CAST(rec_add_time AS DATE) >= :startdate AND CAST(rec_add_time AS DATE) <= :enddate AND ai.direction = :direction AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition)";

    public static final String GET_LIST_REPORT_COUNT = "SELECT COUNT(DISTINCT ai.id) FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId "
            + " UNION ALL "
            + " SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId "
            + ") ai "
            + "WHERE ai.agentId = :agentId "
            +"  AND ai.TenantId = :tenantId "
            + "AND CAST(ai.rec_add_time AS DATE) >= :startdate "
            + "AND CAST(ai.rec_add_time AS DATE) <= :enddate "
            + "AND ai.direction = :direction "
            + "AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition)";

    public static final String GET_LIST_REPORT_SUPERVISOR_COUNT = "SELECT COUNT(DISTINCT ai.id) FROM ( "
            + "SELECT * FROM dbo.AgentInteractionView where TenantId=:tenantId "
            + " UNION ALL "
            + " SELECT * FROM dbo.AgentInteractionHistoricalView where TenantId=:tenantId "
            + ") ai "
            + "INNER JOIN ivx.agent_sup_mapping asm "
            + "ON ai.agentId = asm.agent OR ai.agentId = :agentId "
            + "WHERE asm.Supervisor = :agentId "
            +"  AND ai.TenantId = :tenantId "
            + "AND CAST(ai.rec_add_time AS DATE) >= :startdate "
            + "AND CAST(ai.rec_add_time AS DATE) <= :enddate "
            + "AND ai.direction = :direction "
            + "AND (:disposition IS NULL OR :disposition = '' OR :disposition = 'null' OR ai.disposition = :disposition)";


    //    OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";

    public static final String GET_ALL_LIST = "SELECT *  FROM ivx.agent_interaction where TenantId = :tenantId";

    public static final String ID_FOR_UPDATE = "SELECT TOP 1 Id FROM ivx.[agent_interaction] where TenantId = :tenantId and actionId = :actionId order by rec_add_time desc";
    public static final String UPDATE_DISP = "UPDATE ivx.agent_interaction SET disposition = :disposition,acwsec=:acwsec,disconnectparty=:disconnectparty,VVDNqueueId=:VVDNqueueId where TenantId = :tenantId and actionId = :actionId and id=:id";

    //    public static final String UPDATE_DISP="UPDATE ivx.agent_interaction SET disposition = :disposition WHERE actionId = :actionId";
    public static final String GET_ACT_ID = "select count(id) from ivx.agent_activity where TenantId = :tenantId";
    public static final String INSERT_AGENT_ACTIVITY = "INSERT INTO ivx.agent_activity (sipId, agentId, dins, callStatus, activity, direction,created_date,startTime,endTime,pbxExt,calluniqueId,TenantId) VALUES (:sipId, :agentId, :dins, :callStatus, :activity, :direction, :created_date,:startTime,:endTime,:pbxExt,:calluniqueId,:tenantId)";
    //    public static final String UPDATE_CONTACT_NEW = "update ivx.[contact_det_new_1] set call_status=:call_status,call_duration=:call_duration,call_retry_count=:call_retry_count,rec_upt_date=:rec_upt_date,call_start_time=:call_start_time where actionId=:actionId";
    public static final String UPDATE_CONTACT_NEW = "update ivx.[contact_det_new_1] set call_status=:call_status, call_duration=:call_duration, call_retry_count=:call_retry_count, rec_upt_date=:rec_upt_date, call_start_time=:call_start_time where TenantId = :tenantId and actionId=:actionId";

    public static final String UPDATE_DISPOSITION = "update ivx.[contact_det_new_1] set disposition=:disposition where TenantId = :tenantId and actionId=:actionId";
    public static final String GET_INTERACTION_LIST_CUSTOMERNO = "SELECT id,aniNumber,agentId,skillGroup,callStatus,direction,recording ,download,disposition,rec_add_time,calluuid,isTranscript FROM ivx.agent_interaction where TenantId = :tenantId and aniNumber LIKE :customerNo AND rec_add_time >= DATEADD(MONTH, -2, GETDATE()) order by rec_add_time desc";

    public static final String GET_INTERACTION_LIST_CUSTOMERNO_SP = "WITH CombinedInteractions AS (" +
            "    SELECT id, aniNumber, agentId, skillGroup, callStatus, direction, recording, " +
            "           download, disposition, rec_add_time, calluuid, isTranscript,TenantId " +
            "    FROM dbo.AgentInteractionView  where TenantId=:tenantId " +
            "    UNION ALL" +
            "    SELECT id, aniNumber, agentId, skillGroup, callStatus, direction, recording, " +
            "           download, disposition, rec_add_time, calluuid, isTranscript,TenantId" +
            "    FROM dbo.AgentInteractionHistoricalView   where TenantId=:tenantId  " +
            ")" +
            "SELECT * " +
            "FROM CombinedInteractions " +
            "WHERE aniNumber LIKE :customerNo " +
            "  AND TenantId = :tenantId " +
            "AND rec_add_time >= DATEADD(MONTH, -2, GETDATE()) " +
            "ORDER BY rec_add_time DESC";

    public static final String GET_LINK_AMI="SELECT recording_filename " +
            "FROM ivx.call_recordings " +
            "WHERE action_unique_id IN (" +
            "    SELECT actionId + '_' + calluuid " +
            "    FROM ivx.agent_interaction " +
            "    WHERE TenantId = :tenantId and actionId IS NOT NULL AND calluuid IS NOT NULL AND id = :id" +
            ")";
    public static final String GET_LIST_FOR_QA =
            "SELECT * FROM ( " +
                    "    SELECT * FROM dbo.AgentInteractionView WHERE TenantId = :tenantId " +
                    "    UNION ALL " +
                    "    SELECT * FROM dbo.AgentInteractionHistoricalView WHERE TenantId = :tenantId " +
                    ") AS all_interactions " +
                    "ORDER BY all_interactions.rec_add_time DESC " +
                    "OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY";
}
