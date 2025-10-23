package com.cognicx.ivx.asterisk.customEvent;

import org.asteriskjava.manager.event.UserEvent;


public class usereventpredictivecall extends UserEvent {
    private String language;
    private String privilege;
    private String enterInSystem;
    private String actionId;
    private String event;
    private String userEvent;
    private String customerNo;
    private String uniqueId;

    private String channelId;

    private String callerId;

    public String getChannelId() {
        return channelId;
    }

    public void setChannelId(String channelId) {
        this.channelId = channelId;
    }

    public String getCallerId() {
        return callerId;
    }

    public void setCallerId(String callerId) {
        this.callerId = callerId;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    @Override
    public String getPrivilege() {
        return privilege;
    }

    @Override
    public void setPrivilege(String privilege) {
        this.privilege = privilege;
    }

    public String getEnterInSystem() {
        return enterInSystem;
    }

    public void setEnterInSystem(String enterInSystem) {
        this.enterInSystem = enterInSystem;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getEvent() {
        return event;
    }

    public void setEvent(String event) {
        this.event = event;
    }

    public String getUserEvent() {
        return userEvent;
    }

    public void setUserEvent(String userEvent) {
        this.userEvent = userEvent;
    }

    public String getCustomerNo() {
        return customerNo;
    }

    public void setCustomerNo(String customerNo) {
        this.customerNo = customerNo;
    }

    @Override
    public String getUniqueId() {
        return uniqueId;
    }

    @Override
    public void setUniqueId(String uniqueId) {
        this.uniqueId = uniqueId;
    }

    public usereventpredictivecall(Object source) {
        super(source);
    }

    @Override
    public String toString() {
        return "usereventpredictivecall{" +
                "language='" + language + '\'' +
                ", privilege='" + privilege + '\'' +
                ", enterInSystem='" + enterInSystem + '\'' +
                ", actionId='" + actionId + '\'' +
                ", event='" + event + '\'' +
                ", userEvent='" + userEvent + '\'' +
                ", customerNo='" + customerNo + '\'' +
                ", uniqueId='" + uniqueId + '\'' +
                '}';
    }
}
