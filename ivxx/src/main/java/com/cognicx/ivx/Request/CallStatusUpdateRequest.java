package com.cognicx.ivx.Request;

import lombok.Data;


public class CallStatusUpdateRequest {
    private String destinationChannel;
    private String dialStatus;
    private String actionId;

    public String getDestinationChannel() {
        return destinationChannel;
    }

    public void setDestinationChannel(String destinationChannel) {
        this.destinationChannel = destinationChannel;
    }

    public String getDialStatus() {
        return dialStatus;
    }

    public void setDialStatus(String dialStatus) {
        this.dialStatus = dialStatus;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    @Override
    public String toString() {
        return "CallStatusUpdateRequest{" +
                "destinationChannel='" + destinationChannel + '\'' +
                ", dialStatus='" + dialStatus + '\'' +
                ", actionId='" + actionId + '\'' +
                '}';
    }
}
