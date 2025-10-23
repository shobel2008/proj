package com.cognicx.ivx.service;

import java.util.List;
import java.util.Map;

import com.cognicx.ivx.Request.AgentStateRequest;
import com.cognicx.ivx.Request.TenantRequest;
import com.cognicx.ivx.model.SkillSetDetail;
import com.cognicx.ivx.response.FeatureResponse;
import org.springframework.http.ResponseEntity;

import com.cognicx.ivx.Request.UserManagementDetRequest;
import com.cognicx.ivx.response.GenericResponse;
import org.springframework.web.multipart.MultipartFile;

public interface UserManagementService {
	ResponseEntity<GenericResponse> createUser(UserManagementDetRequest userDetRequest);
	ResponseEntity<GenericResponse> getUserDetail();

	ResponseEntity<GenericResponse> getUserDetail(String userGroup);

	ResponseEntity<GenericResponse> updateUser(UserManagementDetRequest userDetRequest);
	ResponseEntity<GenericResponse> getAvailAgents();
	List<UserManagementDetRequest> getUserDetList() throws Exception;
	ResponseEntity<GenericResponse> getRoleDetail();
	ResponseEntity<GenericResponse> validateUserId(UserManagementDetRequest userDetRequest);
	ResponseEntity<GenericResponse> validateUserExtn(UserManagementDetRequest userDetRequest);
	ResponseEntity<GenericResponse> validateUserEmail(UserManagementDetRequest userDetRequest);
	ResponseEntity<GenericResponse> validateUserPhone(UserManagementDetRequest userDetRequest);

	ResponseEntity<GenericResponse> getAgentRealTimeDashboard();

    FeatureResponse getFeatures();
    ResponseEntity<GenericResponse> getAgentDetail() ;
    
    List<UserManagementDetRequest> getAgentDetList() throws Exception;

    String getUserGroupType(String usergroupName);

    ResponseEntity<GenericResponse> getAgentMapSupDetail(String supervisor);
   
    

	List<AgentStateRequest> getAgentMapSupDetList(String supervisor) throws Exception;

	ResponseEntity<GenericResponse> updateAgentDetails(AgentStateRequest request);

    List<SkillSetDetail> getSkillsetList(String pbxExt);

	List<String> getDispositionlist(List<SkillSetDetail> skillSetDetails);

	ResponseEntity<GenericResponse> userProfile(MultipartFile profile, String userId);

	byte[] getUserProfileImage(String userId);

    ResponseEntity<GenericResponse> insertTenantInfo(TenantRequest  request);

	List<Map<String, Object>> getFeaturesAll();
}
