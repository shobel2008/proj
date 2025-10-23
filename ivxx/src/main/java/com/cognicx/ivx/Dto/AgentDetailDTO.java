package com.cognicx.ivx.Dto;

import com.cognicx.ivx.Request.AgentCallData;
import com.cognicx.ivx.Request.AgentDetail;
import com.cognicx.ivx.Request.AgentRequest;
import com.cognicx.ivx.model.SkillSetDetail;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;

public class AgentDetailDTO {
    private String userKey;
    private String firstName;
    private String lastName;
    private String pbxExtn;
    private String userId;
    private String emailId;
    private String mobNum;
    private String password;
    private String role;
    private String agent;
    private String skillSet;
    private List<SkillSetDetail> skillSetDetails;
    private List<String> dispositionDetRequests;
    private List<AgentDetail> agentDetails;
    private String status;
    private boolean isAvailable;
    private boolean isSupervisor;
    private AgentCallData agentCallData;

    private Set<String> campaignLoginIn;

    private  Set<String>  campaignLoginOut;

    private String campaignLogin;

    private String agentQueueLogin;
    private String agentQueueLogout;
    private String tenantId;

    private AgentRequest agentRequest;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getAgentQueueLogin() {
        return agentQueueLogin;
    }

    public void setAgentQueueLogin(String agentQueueLogin) {
        this.agentQueueLogin = agentQueueLogin;
    }

    public String getAgentQueueLogout() {
        return agentQueueLogout;
    }

    public void setAgentQueueLogout(String agentQueueLogout) {
        this.agentQueueLogout = agentQueueLogout;
    }

    public String getCampaignLogin() {
        return campaignLogin;
    }

    public void setCampaignLogin(String campaignLogin) {
        this.campaignLogin = campaignLogin;
    }

    public AgentRequest getAgentRequest() {
        return agentRequest;
    }

    public void setAgentRequest(AgentRequest agentRequest) {
        this.agentRequest = agentRequest;
    }

    public Set<String> getCampaignLoginIn() {
        return campaignLoginIn;
    }

    public void setCampaignLoginIn(Set<String> campaignLoginIn) {
        this.campaignLoginIn = campaignLoginIn;
    }

    public Set<String> getCampaignLoginOut() {
        return campaignLoginOut;
    }

    public void setCampaignLoginOut(Set<String> campaignLoginOut) {
        this.campaignLoginOut = campaignLoginOut;
    }

    public AgentCallData getAgentCallData() {
        return agentCallData;
    }

    public void setAgentCallData(AgentCallData agentCallData) {
        this.agentCallData = agentCallData;
    }

    public String getUserKey() {
        return userKey;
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

    public String getPbxExtn() {
        return pbxExtn;
    }

    public void setPbxExtn(String pbxExtn) {
        this.pbxExtn = pbxExtn;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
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

    public String getAgent() {
        return agent;
    }

    public void setAgent(String agent) {
        this.agent = agent;
    }

    public String getSkillSet() {
        return skillSet;
    }

    public void setSkillSet(String skillSet) {
        this.skillSet = skillSet;
    }

    public List<SkillSetDetail> getSkillSetDetails() {
        return skillSetDetails;
    }

    public void setSkillSetDetails(List<SkillSetDetail> skillSetDetails) {
        this.skillSetDetails = skillSetDetails;
    }

    public List<String> getDispositionDetRequests() {
        return dispositionDetRequests;
    }

    public void setDispositionDetRequests(List<String> dispositionDetRequests) {
        this.dispositionDetRequests = dispositionDetRequests;
    }

    public List<AgentDetail> getAgentDetails() {
        return agentDetails;
    }

    public void setAgentDetails(List<AgentDetail> agentDetails) {
        this.agentDetails = agentDetails;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isAvailable() {
        return isAvailable;
    }

    public void setAvailable(boolean available) {
        isAvailable = available;
    }

    public boolean isSupervisor() {
        return isSupervisor;
    }

    public void setSupervisor(boolean supervisor) {
        isSupervisor = supervisor;
    }


    @Override
    public String toString() {
        return "AgentDetailDTO{" +
                "userKey='" + userKey + '\'' +
                ", firstName='" + firstName + '\'' +
                ", lastName='" + lastName + '\'' +
                ", pbxExtn='" + pbxExtn + '\'' +
                ", userId='" + userId + '\'' +
                ", emailId='" + emailId + '\'' +
                ", mobNum='" + mobNum + '\'' +
                ", password='" + password + '\'' +
                ", role='" + role + '\'' +
                ", agent='" + agent + '\'' +
                ", skillSet='" + skillSet + '\'' +
                ", skillSetDetails=" + skillSetDetails +
                ", dispositionDetRequests=" + dispositionDetRequests +
                ", agentDetails=" + agentDetails +
                ", status='" + status + '\'' +
                ", isAvailable=" + isAvailable +
                ", isSupervisor=" + isSupervisor +
                ", agentCallData=" + agentCallData +
                ", campaignLoginIn=" + campaignLoginIn +
                ", campaignLoginOut=" + campaignLoginOut +
                ", campaignLogin='" + campaignLogin + '\'' +
                ", agentQueueLogin='" + agentQueueLogin + '\'' +
                ", agentQueueLogout='" + agentQueueLogout + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", agentRequest=" + agentRequest +
                '}';
    }

    public String toJson() {
        try {
            ObjectMapper objectMapper = new ObjectMapper();
            return objectMapper.writeValueAsString(this);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }


}
