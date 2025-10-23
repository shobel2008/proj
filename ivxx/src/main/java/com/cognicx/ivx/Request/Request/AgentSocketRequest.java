package com.cognicx.ivx.Request.Request;

import com.cognicx.ivx.Request.AgentCampaignDetRequest;

public class AgentSocketRequest {
    private String agentId;
    private String pbxExt;

    private String status;

    private String type;

    private String reason;

    private String currTimeStamp;

    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    private com.cognicx.ivx.Request.AgentCampaignDetRequest agentCampaignDetRequest;

    public String getCurrTimeStamp() {
        return currTimeStamp;
    }

    public void setCurrTimeStamp(String currTimeStamp) {
        this.currTimeStamp = currTimeStamp;
    }

    public com.cognicx.ivx.Request.AgentCampaignDetRequest getAgentCampaignDetRequest() {
        return agentCampaignDetRequest;
    }

    public void setAgentCampaignDetRequest(AgentCampaignDetRequest agentCampaignDetRequest) {
        this.agentCampaignDetRequest = agentCampaignDetRequest;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    @Override
    public String toString() {
        return "AgentSocketRequest{" +
                "agentId='" + agentId + '\'' +
                ", pbxExt='" + pbxExt + '\'' +
                ", status='" + status + '\'' +
                ", type='" + type + '\'' +
                ", reason='" + reason + '\'' +
                ", currTimeStamp='" + currTimeStamp + '\'' +
                ", agentCampaignDetRequest=" + agentCampaignDetRequest +
                '}';
    }
}
