package com.cognicx.ivx.Request.Request;

import com.cognicx.ivx.Request.AgentCallData;
import com.cognicx.ivx.Request.AgentDetail;
import com.cognicx.ivx.model.SkillSetDetail;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public class UserManagementDetRequest {

    private MultipartFile userProfile;

    private byte[] userPhoto;
    private String userKey;
    private String firstName;
    private String lastName;
    private String emailId;
    private String mobNum;
    private String userId;
    private String password;
    private String role;
    private String pbxExtn;

    private String agent;
    private String skillSet;
    private List<SkillSetDetail> skillSetDetails;

    private List<String> dispositionDetRequests;

    private List<com.cognicx.ivx.Request.AgentDetail> agentDetails;

    private String status;

    private boolean isAgentConnect;

    private boolean isSupervisor;

    private com.cognicx.ivx.Request.AgentCallData agentCallData;


    public com.cognicx.ivx.Request.AgentCallData getAgentCallData() {
        return agentCallData;
    }

    public void setAgentCallData(AgentCallData agentCallData) {
        this.agentCallData = agentCallData;
    }



    public boolean isAgentConnect() {
        return isAgentConnect;
    }

    public void setAgentConnect(boolean agentConnect) {
        isAgentConnect = agentConnect;
    }

    public boolean isSupervisor() {
        return isSupervisor;
    }

    public void setSupervisor(boolean supervisor) {
        isSupervisor = supervisor;
    }


    public MultipartFile getUserProfile() {
        return userProfile;
    }

    public void setUserProfile(MultipartFile userProfile) {
        this.userProfile = userProfile;
    }

    public List<String> getDispositionDetRequests() {
        return dispositionDetRequests;
    }

    public void setDispositionDetRequests(List<String> dispositionDetRequests) {
        this.dispositionDetRequests = dispositionDetRequests;
    }

    public List<SkillSetDetail> getSkillSetDetails() {
        return skillSetDetails;
    }

    public void setSkillSetDetails(List<SkillSetDetail> skillSetDetails) {
        this.skillSetDetails = skillSetDetails;
    }

    public List<com.cognicx.ivx.Request.AgentDetail> getAgentDetails() {
        return agentDetails;
    }

    public void setAgentDetails(List<AgentDetail> agentDetails) {
        this.agentDetails = agentDetails;
    }

    private String userGroup;
    private String userType;

    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    private String agentStatus;

    public String getDisposition() {
        return disposition;
    }

    public void setDisposition(String disposition) {
        this.disposition = disposition;
    }

    private String disposition;

    public String getUserType() {
        return userType;
    }

    public void setUserType(String userType) {
        this.userType = userType;
    }

    public String getUserKey() {
        return userKey;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setUserKey(String userKey) {
        this.userKey = userKey;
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

    public String getEmailId() {
        return emailId;
    }

    public void setEmailId(String emailId) {
        this.emailId = emailId;
    }

    public String getMobNum() {
        return mobNum;
    }

    public void setMobNum(String mobNum) {
        this.mobNum = mobNum;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getPbxExtn() {
        return pbxExtn;
    }

    public void setPbxExtn(String pbxExtn) {
        this.pbxExtn = pbxExtn;
    }

    public String getSkillSet() {

        return skillSet;
    }

    public byte[] getUserPhoto() {
        return userPhoto;
    }

    public void setUserPhoto(byte[] userPhoto) {
        this.userPhoto = userPhoto;
    }

    public void setSkillSet(String skillSet) {
        this.skillSet = skillSet;
    }

    public String getAgent() {
        return agent;
    }

    public void setAgent(String agent) {
        this.agent = agent;
    }

    public String getUserGroup() {
        return userGroup;
    }

    public void setUserGroup(String userGroup) {
        this.userGroup = userGroup;
    }

    public String getAgentStatus() {
        return agentStatus;
    }

    public void setAgentStatus(String agentStatus) {
        this.agentStatus = agentStatus;
    }
}
	
