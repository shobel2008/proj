package com.cognicx.ivx.Request.Request;

import java.sql.Timestamp;

public class AgentRequest {
    private String id;
    private String queueId;
    private String pbxExt;
    private String agentName;
    private String action;
    private String reason;
    private String actionId;
    private String asteriskStatus; //UI Status
    private Timestamp updatedTime;
    private String statusTime;
    private String currStatus;
    private String prevAgentStatus;
    private String prevReason;
    private String tenantId;
    private String skillSet;
    private String userId;
    private String type;
    private String channel;
    private String campaignId;
    private String agentQueueLogin;
    private String agentQueueLogout;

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

    public String getPrevReason() {
        return prevReason;
    }

    public void setPrevReason(String prevReason) {
        this.prevReason = prevReason;
    }

    public String getCampaignId() {
        return campaignId;
    }

    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }

    public String getSkillSet() {
        return skillSet;
    }

    public void setSkillSet(String skillSet) {
        this.skillSet = skillSet;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }


    public String getAsteriskStatus() {
        return asteriskStatus;
    }

    public void setAsteriskStatus(String asteriskStatus) {
        this.asteriskStatus = asteriskStatus;
    }

    public String getStatusTime() {
        return statusTime;
    }

    public void setStatusTime(String statusTime) {
        this.statusTime = statusTime;
    }

    public String getCurrStatus() {
        return currStatus;
    }

    public void setCurrStatus(String currStatus) {
        this.currStatus = currStatus;
    }

    public String getPrevAgentStatus() {
        return prevAgentStatus;
    }

    public void setPrevAgentStatus(String prevAgentStatus) {
        this.prevAgentStatus = prevAgentStatus;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getQueueId() {
        return queueId;
    }
    public void setQueueId(String queueId) {
        this.queueId = queueId;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }
    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public Timestamp getUpdatedTime() {
        return updatedTime;
    }

    public void setUpdatedTime(Timestamp updatedTime) {
        this.updatedTime = updatedTime;
    }

    @Override
    public String toString() {
        return "AgentRequest{" +
                "id='" + id + '\'' +
                ", queueId='" + queueId + '\'' +
                ", pbxExt='" + pbxExt + '\'' +
                ", agentName='" + agentName + '\'' +
                ", action='" + action + '\'' +
                ", reason='" + reason + '\'' +
                ", actionId='" + actionId + '\'' +
                ", asteriskStatus='" + asteriskStatus + '\'' +
                ", updatedTime=" + updatedTime +
                ", statusTime='" + statusTime + '\'' +
                ", currStatus='" + currStatus + '\'' +
                ", prevAgentStatus='" + prevAgentStatus + '\'' +
                ", prevReason='" + prevReason + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", skillSet='" + skillSet + '\'' +
                ", userId='" + userId + '\'' +
                ", type='" + type + '\'' +
                ", channel='" + channel + '\'' +
                ", campaignId='" + campaignId + '\'' +
//                ", agentQueueLogin='" + agentQueueLogin + '\'' +
//                ", agentQueueLogout='" + agentQueueLogout + '\'' +
                '}';
    }
}
