package com.cognicx.ivx.Request;


import lombok.Data;
import lombok.ToString;


public class BlindTransfer {
    private String conferenceId;
    private String actionId;
    private String type;
    private String transferToExt;
    private String fromExt;
    private String customerNo;
    private String callID;

    private String tenantId;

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

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTransferToExt() {
        return transferToExt;
    }

    public void setTransferToExt(String transferToExt) {
        this.transferToExt = transferToExt;
    }

    public String getFromExt() {
        return fromExt;
    }

    public void setFromExt(String fromExt) {
        this.fromExt = fromExt;
    }

    public String getCustomerNo() {
        return customerNo;
    }

    public void setCustomerNo(String customerNo) {
        this.customerNo = customerNo;
    }

    public String getCallID() {
        return callID;
    }

    public void setCallID(String callID) {
        this.callID = callID;
    }

    @Override
    public String toString() {
        return "BlindTransfer{" +
                "conferenceId='" + conferenceId + '\'' +
                ", actionId='" + actionId + '\'' +
                ", type='" + type + '\'' +
                ", transferToExt='" + transferToExt + '\'' +
                ", fromExt='" + fromExt + '\'' +
                ", customerNo='" + customerNo + '\'' +
                ", callID='" + callID + '\'' +
                '}';
    }
}
