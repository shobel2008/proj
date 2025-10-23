package com.cognicx.ivx.response;

import com.cognicx.ivx.model.SkillSetDetail;
import org.springframework.web.multipart.MultipartFile;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
public class JwtResponse {

	private MultipartFile userProfile;
	private String userName;
	private String token;
	private String createdDateTime;
	private String type = "Bearer";
	private String roles;
	private String expirySeconds;
	private Timestamp expiryDate;
	private List<ModuleListResponse> modulescreens;
	private String firstName;
	private String lastName;
	private String mobileNumber;
	private String userGroupName;
	private List<Map<String, String>> domain;
	private List<Map<String, String>> businessUnit;
	private boolean ldapEnabled;
	private FeatureResponse featureResponse;
	private String pbxExt;
	private String usergrouptype;
		private String forceACWSec;

	private List<SkillSetDetail> skillSetDetails;

	private List<String> dispositionList;
	private String forceAnswerSec;
	private String noAnswerType;

	public MultipartFile getUserProfile() {
		return userProfile;
	}

	public void setUserProfile(MultipartFile userProfile) {
		this.userProfile = userProfile;
	}

	public String getForceAnswerSec() {
	    return forceAnswerSec;
	}

	public void setForceAnswerSec(String forceAnswerSec) {
	    this.forceAnswerSec = forceAnswerSec;
	}

	public String getNoAnswerType() {
	    return noAnswerType;
	}

	public void setNoAnswerType(String noAnswerType) {
	    this.noAnswerType = noAnswerType;
	}
	
	
	public String getForceACWSec() {
		return forceACWSec;
	}

	public void setForceACWSec(String forceACWSec) {
		this.forceACWSec = forceACWSec;
	}

	private String tenantId;

	private String refreshToken;

	public String getRefreshToken() {
		return refreshToken;
	}

	public void setRefreshToken(String refreshToken) {
		this.refreshToken = refreshToken;
	}

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}

	private String sessionId;



	public String getSessionId() {
		return sessionId;
	}

	public void setSessionId(String sessionId) {
		this.sessionId = sessionId;
	}

	public JwtResponse() {}

	public JwtResponse(JwtResponse jwtResponse) {
		this.userName = jwtResponse.getUserName();
		this.token = jwtResponse.getAccessToken();
		this.createdDateTime = jwtResponse.getCreatedDateTime();
		this.roles = jwtResponse.getRoles();
		this.expirySeconds = jwtResponse.getExpirySeconds();
		this.expiryDate = jwtResponse.getExpiryDate();
		this.modulescreens = jwtResponse.getModulescreens();
		this.firstName = jwtResponse.getFirstName();
		this.lastName = jwtResponse.getLastName();
		this.mobileNumber = jwtResponse.getMobileNumber();
		this.domain = jwtResponse.getDomain();
		this.businessUnit = jwtResponse.getBusinessUnit();
		this.userGroupName=jwtResponse.getUserGroupName();
		this.ldapEnabled = jwtResponse.isLdapEnabled();
		this.featureResponse = jwtResponse.getFeatureResponse();
		this.pbxExt=jwtResponse.getPbxExt();
		this.usergrouptype = jwtResponse.getUsergrouptype();
		this.forceACWSec = jwtResponse.getForceACWSec();
		this.refreshToken = jwtResponse.getRefreshToken();
		this.noAnswerType= jwtResponse.getNoAnswerType();
		this.forceAnswerSec= jwtResponse.getForceAnswerSec();
		this.skillSetDetails = jwtResponse.getSkillSetDetails();
		this.dispositionList = jwtResponse.getDispositionList();
		this.tenantId = jwtResponse.getTenantId();
		this.sessionId=jwtResponse.getSessionId();
		this.userProfile = jwtResponse.getUserProfile();
//		this.token = jwtResponse.getToken();
	}

	public List<SkillSetDetail> getSkillSetDetails() {
		return skillSetDetails;
	}

	public void setSkillSetDetails(List<SkillSetDetail> skillSetDetails) {
		this.skillSetDetails = skillSetDetails;
	}

	public List<String> getDispositionList() {
		return dispositionList;
	}

	public void setDispositionList(List<String> dispositionList) {
		this.dispositionList = dispositionList;
	}

	public String getPbxExt() {
		return pbxExt;
	}

	public void setPbxExt(String pbxExt) {
		this.pbxExt = pbxExt;
	}




	public String getUsergrouptype() {
		return usergrouptype;
	}

	public void setUsergrouptype(String usergrouptype) {
		this.usergrouptype = usergrouptype;
	}

	public FeatureResponse getFeatureResponse() {
		return featureResponse;
	}

	public void setFeatureResponse(FeatureResponse featureResponse) {
		this.featureResponse = featureResponse;
	}

	public String getAccessToken() {
		return token;
	}

	public void setAccessToken(String accessToken) {
		this.token = accessToken;
	}

	public String getTokenType() {
		return type;
	}

	public void setTokenType(String tokenType) {
		this.type = tokenType;
	}

	public String getRoles() {
		return roles;
	}

	public void setRoles(String roles) {
		this.roles = roles;
	}

	public String getExpirySeconds() {
		return expirySeconds;
	}

	public void setExpirySeconds(String expirySeconds) {
		this.expirySeconds = expirySeconds;
	}

	public Timestamp getExpiryDate() {
		return expiryDate;
	}

	public void setExpiryDate(Timestamp expiryDate) {
		this.expiryDate = expiryDate;
	}

	public String getUserName() {
		return userName;
	}

	public void setUserName(String userName) {
		this.userName = userName;
	}

	public List<ModuleListResponse> getModulescreens() {
		return modulescreens;
	}

	public void setModulescreens(List<ModuleListResponse> modulescreens) {
		this.modulescreens = modulescreens;
	}

	public String getFirstName() {
		return firstName;
	}

	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}

	public String getLastName() {
		return lastName;
	}

	public void setLastName(String lastName) {
		this.lastName = lastName;
	}

	public String getMobileNumber() {
		return mobileNumber;
	}

	public void setMobileNumber(String mobileNumber) {
		this.mobileNumber = mobileNumber;
	}

	public List<Map<String, String>> getDomain() {
		return domain;
	}

	public void setDomain(List<Map<String, String>> domain) {
		this.domain = domain;
	}

	public List<Map<String, String>> getBusinessUnit() {
		return businessUnit;
	}

	public void setBusinessUnit(List<Map<String, String>> business) {
		this.businessUnit = business;
	}

	public boolean isLdapEnabled() {
		return ldapEnabled;
	}

	public void setLdapEnabled(boolean ldapEnabled) {
		this.ldapEnabled = ldapEnabled;
	}

	public String getUserGroupName() {
		return userGroupName;
	}

	public void setUserGroupName(String userGroupName) {
		this.userGroupName = userGroupName;
	}

	public String getCreatedDateTime() {
		return createdDateTime;
	}

	public void setCreatedDateTime(String createdDateTime) {
		this.createdDateTime = createdDateTime;
	}
}