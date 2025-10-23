package com.cognicx.ivx.websocket;

import com.cognicx.ivx.Request.AgentCampaignDetRequest;

public class UserEventNotifier {
    private String agentName;
    private String loginId;
    private String pbxExt;
    private String agentStatus;
    private String channel;
    private String type;

    private String currTimeStamp;

    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    private AgentCampaignDetRequest agentCampaignDetRequest;

    public String getCurrTimeStamp() {
        return currTimeStamp;
    }

    public void setCurrTimeStamp(String currTimeStamp) {
        this.currTimeStamp = currTimeStamp;
    }

    public AgentCampaignDetRequest getAgentCampaignDetRequest() {
        return agentCampaignDetRequest;
    }

    public void setAgentCampaignDetRequest(AgentCampaignDetRequest agentCampaignDetRequest) {
        this.agentCampaignDetRequest = agentCampaignDetRequest;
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

    @Override
    public String toString() {
        return "UserEventNotifier{" +
                "agentName='" + agentName + '\'' +
                ", loginId='" + loginId + '\'' +
                ", pbxExt='" + pbxExt + '\'' +
                ", agentStatus='" + agentStatus + '\'' +
                ", channel='" + channel + '\'' +
                ", type='" + type + '\'' +
                ", currTimeStamp='" + currTimeStamp + '\'' +
                ", agentCampaignDetRequest=" + agentCampaignDetRequest +
                '}';
    }
}
