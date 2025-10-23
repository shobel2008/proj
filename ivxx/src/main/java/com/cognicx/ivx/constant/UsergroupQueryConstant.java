package com.cognicx.ivx.constant;

public class UsergroupQueryConstant {
	public static final String GET_USERGROUP_DET = "SELECT groupId,usergroupName,usergroupDesc,usergroupType FROM ivx.usergroup_det where TenantId=:tenantId order by groupId desc";
	public static final String UPDATE_USERGROUP_DET = "UPDATE ivx.usergroup_det SET usergroupName = :usergroupName,usergroupDesc = :usergroupDesc,usergroupType = :usergroupType  where TenantId=:tenantId and groupId = :groupId";
	public static final String INSERT_USERGROUP_DET = "insert into ivx.usergroup_det(groupId,usergroupName,usergroupDesc,usergroupType,TenantId) "
			+ "values (:groupId,:usergroupName,:usergroupDesc,:usergroupType,:tenantId)";
	public static final String GET_USERGROUP_ID = "select max(SUBSTRING(groupId, 3, 100)) from ivx.usergroup_det";


    public static final String GET_USERGROUP_DET_BY_TYPE = "SELECT groupId,usergroupName,usergroupDesc,usergroupType FROM ivx.usergroup_det  where TenantId=:tenantId and usergroupType=:usergroupType order by groupId desc";
    public static final String VALIDATE_GROUP_NAME = "SELECT count(1) FROM [ivx].[usergroup_det]  where TenantId=:tenantId and usergroupName =:name";
}
