package com.cognicx.ivx.dao;

import java.util.List;

import com.cognicx.ivx.Request.UsergroupDetRequest;


public interface UsergroupDao {
	List<Object[]> getUsergroupDet();
	boolean updateUsergroup(UsergroupDetRequest usergroupDetRequest) throws Exception;
	String createUsergroup(UsergroupDetRequest usergroupDetRequest) throws Exception;

	List<Object[]> getUsergroupDetbyType(String type);

    boolean validateUserGroup(UsergroupDetRequest usergroupDetRequest);
}
