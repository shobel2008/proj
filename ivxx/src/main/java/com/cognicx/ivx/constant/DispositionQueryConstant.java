package com.cognicx.ivx.constant;

public class DispositionQueryConstant {
	public static final String GET_DISPOSITION_CODE_DET = "select dispCode,dispItem,dispCodeId  FROM ivx.disposition_code_det where TenantId=:tenantId and dispId=:dispId";
	public static final String GET_DISPOSITION_DET = "select dispId,dispositionName,description  FROM ivx.disposition_management where TenantId=:tenantId order by dispId desc";
	public static final String INSERT_DISPOSITION_DET = "insert into ivx.disposition_management (dispId,dispositionName,description,TenantId) values(:dispId,:dispositionName,:description,:tenantId)";
	public static final String INSERT_DISPOSITION_CODE_DET = "insert into ivx.disposition_code_det (dispId,dispCode,dispItem,dispCodeId,TenantId) values(:dispId,:dispCode,:dispItem,:dispCodeId,:tenantId)";
	public static final String UPDATE_DISPOSITION_DET = "update ivx.disposition_management SET description = :description WHERE  TenantId=:tenantId and dispId = :dispId";
//	public static final String UPDATE_DISPOSITION_DET = "update ivx.disposition_management SET dispositionName = :dispositionName,description = :description WHERE  TenantId=:tenantId and dispId = :dispId";
	public static final String UPDATE_DISPOSITION_CODE_DET = "update ivx.disposition_code_det SET  dispItem = :dispItem where TenantId=:tenantId and dispCode = :dispCode and dispId = :dispId and dispCodeId=:dispCodeId";
	public static final String GET_DISPOSITION_ID = """
		    WITH Numbers AS (
	        SELECT 1 AS n
	        UNION ALL
	        SELECT n + 1 FROM Numbers WHERE n < 99
	    )
	    SELECT TOP 1 'D_' + RIGHT('00' + CAST(n AS VARCHAR), 2)
	    FROM Numbers
	    WHERE NOT EXISTS (
	        SELECT 1 FROM ivx.disposition_management d
	        WHERE d.dispId = 'D_' + RIGHT('00' + CAST(n AS VARCHAR), 2)
	          AND d.TenantId = :tenantId
	    )
	    ORDER BY n
	    OPTION (MAXRECURSION 100)
	""";
	public static final String VALIDATE_DISPOSITION_ID = "select count(*) from [ivx].[disposition_code_det] where  dispId=:dispId where TenantId=:tenantId";
	public static final String GET_DISPOSITION_ALL = "select dispItem FROM ivx.disposition_code_det where TenantId=:tenantId";
	public static final String GET_DISP_CODE_ID = "select max(SUBSTRING(dispCodeId, 3, 100)) from ivx.disposition_code_det where TenantId=:tenantId";

    public static final String VALIDATE_DISPOSITION_NAME = "SELECT count(1) FROM [ivx].[disposition_management] where  dispositionName =:name where TenantId=:tenantId";
	public static final String GET_DISPOSITIONID_CODE_DET="SELECT dispCodeId FROM ivx.disposition_code_det WHERE dispId = :dispId AND tenantId = :tenantId";
	public static final String DELETE_DISPOSITIONID_CODE_DET="DELETE FROM ivx.disposition_code_det WHERE dispCodeId = :dispCodeId AND dispId = :dispId AND tenantId = :tenantId";
}
