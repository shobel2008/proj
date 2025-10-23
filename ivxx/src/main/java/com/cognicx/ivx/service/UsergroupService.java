package com.cognicx.ivx.service;

import org.springframework.http.ResponseEntity;

import com.cognicx.ivx.Request.UsergroupDetRequest;
import com.cognicx.ivx.response.GenericResponse;

public interface UsergroupService {
	ResponseEntity<GenericResponse> getUsergroupDetail();
	ResponseEntity<GenericResponse> updateUsergroup(UsergroupDetRequest usergroupDetRequest);

	ResponseEntity<GenericResponse> createUsergroup(UsergroupDetRequest usergroupDetRequest);

    ResponseEntity<GenericResponse> getUserGroupbyType(String type);

    ResponseEntity<GenericResponse> validateUserGroup(UsergroupDetRequest usergroupDetRequest);
}
