package com.cognicx.ivx.Request;

public class AgentHangUpReq {
    private String actionId;
    private String pbxExt;
    private String reason;

    private String isSurvey;
    private String channelId;
    private String tenantId;
    private String lang;
    private String channel;
    private String uniqueId;
    private String originator;
    private String surveycdn;
    private String surveyTransfer;
    private String agentName;
    private String agentId;

    private String direction;

    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }

    public String getIsSurvey() {
        return isSurvey;
    }

    public void setIsSurvey(String isSurvey) {
        this.isSurvey = isSurvey;
    }

    public String getLang() {
        return lang;
    }

    public void setLang(String lang) {
        this.lang = lang;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getUniqueId() {
        return uniqueId;
    }

    public void setUniqueId(String uniqueId) {
        this.uniqueId = uniqueId;
    }

    public String getOriginator() {
        return originator;
    }

    public void setOriginator(String originator) {
        this.originator = originator;
    }

    public String getSurveycdn() {
        return surveycdn;
    }

    public void setSurveycdn(String surveycdn) {
        this.surveycdn = surveycdn;
    }

    public String getSurveyTransfer() {
        return surveyTransfer;
    }

    public void setSurveyTransfer(String surveyTransfer) {
        this.surveyTransfer = surveyTransfer;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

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
                ", isSurvey='" + isSurvey + '\'' +
                ", channelId='" + channelId + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", lang='" + lang + '\'' +
                ", channel='" + channel + '\'' +
                ", uniqueId='" + uniqueId + '\'' +
                ", originator='" + originator + '\'' +
                ", surveycdn='" + surveycdn + '\'' +
                ", surveyTransfer='" + surveyTransfer + '\'' +
                ", agentName='" + agentName + '\'' +
                ", agentId='" + agentId + '\'' +
                ", direction='" + direction + '\'' +
                '}';
    }
}
