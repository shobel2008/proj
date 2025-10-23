package com.cognicx.ivx.Dto;

public class Dial {
    private String channelId;
    private String pbxExt;
    private String customerNo;
    private String actionId;

    private String tenantId;

    private String conferenceId;

    private String callUniqueId;

    private String callEnteredTime;

    private String skillSet;

    private String strategy;

    public String getCallEnteredTime() {
        return callEnteredTime;
    }

    public void setCallEnteredTime(String callEnteredTime) {
        this.callEnteredTime = callEnteredTime;
    }

    public String getSkillSet() {
        return skillSet;
    }

    public void setSkillSet(String skillSet) {
        this.skillSet = skillSet;
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public String getCallUniqueId() {
        return callUniqueId;
    }

    public void setCallUniqueId(String callUniqueId) {
        this.callUniqueId = callUniqueId;
    }

    public String getChannelId() {
        return channelId;
    }

    public void setChannelId(String channelId) {
        this.channelId = channelId;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getConferenceId() {
        return conferenceId;
    }

    public String getCustomerNo() {
        return customerNo;
    }

    public void setCustomerNo(String customerNo) {
        this.customerNo = customerNo;
    }

    public void setConferenceId(String conferenceId) {
        this.conferenceId = conferenceId;
    }

    @Override
    public String toString() {
        return "Dial{" +
                "channelId='" + channelId + '\'' +
                ", pbxExt='" + pbxExt + '\'' +
                ", customerNo='" + customerNo + '\'' +
                ", actionId='" + actionId + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", conferenceId='" + conferenceId + '\'' +
                ", callUniqueId='" + callUniqueId + '\'' +
                ", callEnteredTime='" + callEnteredTime + '\'' +
                ", skillSet='" + skillSet + '\'' +
                ", strategy='" + strategy + '\'' +
                '}';
    }
}
