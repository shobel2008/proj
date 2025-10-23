package com.cognicx.ivx.dao;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.cognicx.ivx.Dto.AgentLiveStatus;
import com.cognicx.ivx.Dto.UserDto;
import com.cognicx.ivx.Request.AgentStateRequest;
import com.cognicx.ivx.Request.TenantRequest;
import com.cognicx.ivx.Request.UserManagementDetRequest;
import com.cognicx.ivx.response.FeatureResponse;
import org.springframework.web.multipart.MultipartFile;


public interface UserManagementDao {


	String createUser(UserManagementDetRequest userDetRequest) throws Exception;
	List<Object[]> getUserDetail();
	List<Object[]> getUserDetail(String userGroup);
	boolean updateUser(UserManagementDetRequest userDetRequest) throws Exception;
	 List<Object[]> getAvailAgent();
	 List<Object[]> getRoleDetail();
	 List<Object[]> getRTAgentDetail();
	 /* Added on 16th March 2024 */
	 Optional<UserDto> findByUsername(String username) throws Exception;
	 
	 List<Object[]> getAgentDetail(String userID);
	 boolean validateUserId(UserManagementDetRequest userDetRequest) throws Exception;
	 boolean validateUserExtn(UserManagementDetRequest userDetRequest) throws Exception;
	 boolean validateUserEmail(UserManagementDetRequest userDetRequest) throws Exception;
	 boolean validateUserPhone(UserManagementDetRequest userDetRequest) throws Exception;

	boolean updateUserByPassword(UserManagementDetRequest userDetRequest);

    FeatureResponse getFeatures(String tenantId);
    List<Object[]> getAgentDetail();

	String getUserGroupType(String usergroupName);

	List<Object[]> getSkillsetList(String pbxExt);

    List<Object[]> getAgentDetailsMapSup(String supervisor);

	Optional<AgentLiveStatus> getAgentLiveStatus(String pbxExt);

    boolean updateAgentDetails(AgentStateRequest request);

	FeatureResponse getFeature();

	String getDisposition(String skillSetName);

    AgentStateRequest getAgentStatus(String loginId);

    String getUserGroupName(String pbxExt);

	Object getCampaignAgentState(String queueId);

    List<String> getAgentForSupervisor(String supervisor);

	Object[] getTopAgentRecord(String id);

	boolean userProfile(MultipartFile profile, String userId);

	byte[] getUserProfileImage(String userId);

	int getNoOfUser();

	List<Object[]> getSkillsetListUserPage(String pbxExt);

    void createTenantInfo(TenantRequest request);

	List<Map<String, Object>> getAllFeatures();
}
