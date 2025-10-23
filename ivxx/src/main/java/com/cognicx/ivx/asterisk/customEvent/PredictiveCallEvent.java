package com.cognicx.ivx.asterisk.customEvent;

import org.asteriskjava.manager.event.UserEvent;


public class PredictiveCallEvent extends UserEvent {
    private String language;
    private String privilege;
    private String source;
    private String enterInSystem;
    private String actionId;
    private String customerNo;
    private String uniqueId;

    private String channelId;

    private String callerId;
    public PredictiveCallEvent(Object source) {
        super(source);
    }

    public PredictiveCallEvent() {
        super("");
    }

    // Getters and setters for all attributes
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getPrivilege() { return privilege; }
    public void setPrivilege(String privilege) { this.privilege = privilege; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getEnterInSystem() { return enterInSystem; }
    public void setEnterInSystem(String enterInSystem) { this.enterInSystem = enterInSystem; }

    public String getActionId() { return actionId; }
    public void setActionId(String actionId) { this.actionId = actionId; }

    public String getCustomerNo() { return customerNo; }
    public void setCustomerNo(String customerNo) { this.customerNo = customerNo; }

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

    public String getUniqueId() { return uniqueId; }
    public void setUniqueId(String uniqueId) { this.uniqueId = uniqueId; }

    @Override
    public String toString() {
        return "PredictiveCallEvent{" +
                "language='" + language + '\'' +
                ", privilege='" + privilege + '\'' +
                ", source='" + source + '\'' +
                ", enterInSystem='" + enterInSystem + '\'' +
                ", actionId='" + actionId + '\'' +
                ", customerNo='" + customerNo + '\'' +
                ", uniqueId='" + uniqueId + '\'' +
                ", channelId='" + channelId + '\'' +
                ", callerId='" + callerId + '\'' +
                '}';
    }
}
