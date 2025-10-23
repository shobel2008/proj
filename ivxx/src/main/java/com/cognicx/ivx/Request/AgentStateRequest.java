package com.cognicx.ivx.Request;

import com.cognicx.ivx.model.SkillSetDetail;

import java.util.List;

public class AgentStateRequest {
    private String supervisorName;
    private String agentName;
    private String loginId;
    private String pbxExt;
    private String agentStatus;
    private String channel;
    private String type;
    private String userGroup;
    private List<SkillSetDetail> skillSetDetailList;
    private String skillset;
    private String queueId;
    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    private AgentCampaignDetRequest campaignAgentState;

    private String currTimeStamp;

    private String prevReason;
    public String getCurrTimeStamp() {
        return currTimeStamp;
    }

    public void setCurrTimeStamp(String currTimeStamp) {
        this.currTimeStamp = currTimeStamp;
    }

    private List<AgentCampaignDetRequest> agentQueueCampaign;

    public String getPrevReason() {
        return prevReason;
    }

    public void setPrevReason(String prevReason) {
        this.prevReason = prevReason;
    }

    public List<AgentCampaignDetRequest> getAgentQueueCampaign() {
        return agentQueueCampaign;
    }

    public void setAgentQueueCampaign(List<AgentCampaignDetRequest> agentQueueCampaign) {
        this.agentQueueCampaign = agentQueueCampaign;
    }

    public AgentCampaignDetRequest getCampaignAgentState() {
        return campaignAgentState;
    }
    public void setCampaignAgentState(AgentCampaignDetRequest campaignAgentState) {
        this.campaignAgentState = campaignAgentState;
    }
    public String getQueueId() {
        return queueId;
    }

    public void setQueueId(String queueId) {
        this.queueId = queueId;
    }

    public String getSupervisorName() {
        return supervisorName;
    }

    public void setSupervisorName(String supervisorName) {
        this.supervisorName = supervisorName;
    }

    public String getUserGroup() {
        return userGroup;
    }

    public void setUserGroup(String userGroup) {
        this.userGroup = userGroup;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getLoginId() {
        return loginId;
    }

    public void setLoginId(String loginId) {
        this.loginId = loginId;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getAgentStatus() {
        return agentStatus;
    }

    public void setAgentStatus(String agentStatus) {
        this.agentStatus = agentStatus;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public List<SkillSetDetail> getSkillSetDetailList() {
        return skillSetDetailList;
    }

    public void setSkillSetDetailList(List<SkillSetDetail> skillSetDetailList) {
        this.skillSetDetailList = skillSetDetailList;
    }

    public String getSkillset() {
        return skillset;
    }

    public void setSkillset(String skillset) {
        this.skillset = skillset;
    }

    @Override
    public String toString() {
        return "AgentStateRequest{" +
                "supervisorName='" + supervisorName + '\'' +
                ", agentName='" + agentName + '\'' +
                ", loginId='" + loginId + '\'' +
                ", pbxExt='" + pbxExt + '\'' +
                ", agentStatus='" + agentStatus + '\'' +
                ", channel='" + channel + '\'' +
                ", type='" + type + '\'' +
                ", userGroup='" + userGroup + '\'' +
                ", skillSetDetailList=" + skillSetDetailList +
                ", skillset='" + skillset + '\'' +
                ", queueId='" + queueId + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", campaignAgentState=" + campaignAgentState +
                ", currTimeStamp='" + currTimeStamp + '\'' +
                ", prevReason='" + prevReason + '\'' +
                ", agentQueueCampaign=" + agentQueueCampaign +
                '}';
    }
}
