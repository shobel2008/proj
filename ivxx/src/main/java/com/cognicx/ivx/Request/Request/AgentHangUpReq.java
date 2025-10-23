package com.cognicx.ivx.Request.Request;

public class AgentHangUpReq {
    private String actionId;
    private String pbxExt;
    private String reason;
    private String channelId;
    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getChannelId() {
        return channelId;
    }

    public void setChannelId(String channelId) {
        this.channelId = channelId;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    @Override
    public String toString() {
        return "AgentHangUpReq{" +
                "actionId='" + actionId + '\'' +
                ", pbxExt='" + pbxExt + '\'' +
                ", reason='" + reason + '\'' +
                ", channelId='" + channelId + '\'' +
                ", tenantId='" + tenantId + '\'' +
                '}';
    }
}
