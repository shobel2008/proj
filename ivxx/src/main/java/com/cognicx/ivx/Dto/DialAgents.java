package com.cognicx.ivx.Dto;

import java.util.List;

public class DialAgents {
    private String channelId;
    private List<String> pbxExt;
    private String customerNo;

    private String actionId;

    private String tenantId;

    private String conferenceId;

    private String callUniqueId;

    private String skillSet;

    private String strategy;

    private String callEnteredTime;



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

    public String getCallEnteredTime() {
        return callEnteredTime;
    }

    public void setCallEnteredTime(String callEnteredTime) {
        this.callEnteredTime = callEnteredTime;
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

    public List<String> getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(List<String> pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getCustomerNo() {
        return customerNo;
    }

    public void setCustomerNo(String customerNo) {
        this.customerNo = customerNo;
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

    public void setConferenceId(String conferenceId) {
        this.conferenceId = conferenceId;
    }


    @Override
    public String toString() {
        return "DialAgents{" +
                "channelId='" + channelId + '\'' +
                ", pbxExt=" + pbxExt +
                ", customerNo='" + customerNo + '\'' +
                ", actionId='" + actionId + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", conferenceId='" + conferenceId + '\'' +
                ", callUniqueId='" + callUniqueId + '\'' +
                ", skillSet='" + skillSet + '\'' +
                ", strategy='" + strategy + '\'' +
                ", callEnteredTime='" + callEnteredTime + '\'' +
                '}';
    }
}
