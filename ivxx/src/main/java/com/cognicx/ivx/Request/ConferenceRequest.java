package com.cognicx.ivx.Request;


import lombok.Data;
import lombok.ToString;


public class ConferenceRequest {
    private String pbxExt;
    private String conferenceRoom;
    private String fromExt;
    private boolean isCustomer;
    private String callID;

    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getConferenceRoom() {
        return conferenceRoom;
    }

    public void setConferenceRoom(String conferenceRoom) {
        this.conferenceRoom = conferenceRoom;
    }

    public String getFromExt() {
        return fromExt;
    }

    public void setFromExt(String fromExt) {
        this.fromExt = fromExt;
    }

    public boolean isCustomer() {
        return isCustomer;
    }

    public void setCustomer(boolean customer) {
        isCustomer = customer;
    }

    public String getCallID() {
        return callID;
    }

    public void setCallID(String callID) {
        this.callID = callID;
    }

    @Override
    public String toString() {
        return "ConferenceRequest{" +
                "pbxExt='" + pbxExt + '\'' +
                ", conferenceRoom='" + conferenceRoom + '\'' +
                ", fromExt='" + fromExt + '\'' +
                ", isCustomer=" + isCustomer +
                ", callID='" + callID + '\'' +
                '}';
    }
}
