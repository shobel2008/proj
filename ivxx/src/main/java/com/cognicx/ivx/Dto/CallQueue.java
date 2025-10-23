package com.cognicx.ivx.Dto;

public class CallQueue {

    private String callId;
    private String queueName;

    private String aniNo;

    private String dnisNo;

    private String enterIntoSystem;

    private String tenantId;

    private String type;

    private String actionId;

    private String campaignId;

    private String strategy;

    private String conferenceId;

    private String callUniqueId;

    public String getCallId() {
        return callId;
    }

    public void setCallId(String callId) {
        this.callId = callId;
    }

    public String getQueueName() {
        return queueName;
    }

    public void setQueueName(String queueName) {
        this.queueName = queueName;
    }

    public String getAniNo() {
        return aniNo;
    }

    public void setAniNo(String aniNo) {
        this.aniNo = aniNo;
    }

    public String getDnisNo() {
        return dnisNo;
    }

    public void setDnisNo(String dnisNo) {
        this.dnisNo = dnisNo;
    }

    public String getEnterIntoSystem() {
        return enterIntoSystem;
    }

    public void setEnterIntoSystem(String enterIntoSystem) {
        this.enterIntoSystem = enterIntoSystem;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getCampaignId() {
        return campaignId;
    }

    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public String getConferenceId() {
        return conferenceId;
    }

    public void setConferenceId(String conferenceId) {
        this.conferenceId = conferenceId;
    }

    public String getCallUniqueId() {
        return callUniqueId;
    }

    public void setCallUniqueId(String callUniqueId) {
        this.callUniqueId = callUniqueId;
    }

    @Override
    public String toString() {
        return "CallQueue{" +
                "callId='" + callId + '\'' +
                ", queueName='" + queueName + '\'' +
                ", aniNo='" + aniNo + '\'' +
                ", dnisNo='" + dnisNo + '\'' +
                ", enterIntoSystem='" + enterIntoSystem + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", type='" + type + '\'' +
                ", actionId='" + actionId + '\'' +
                ", campaignId='" + campaignId + '\'' +
                ", strategy='" + strategy + '\'' +
                ", conferenceId='" + conferenceId + '\'' +
                ", callUniqueId='" + callUniqueId + '\'' +
                '}';
    }
}
