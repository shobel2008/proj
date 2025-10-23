package com.cognicx.ivx.Request.Request;

public class AgentDisposition {
    private String actionId;
    private String disconnectParty;
    private String acwsec;
    private String disposition;
    private String arrivalTime;
    private String connectedTime;
    private String disconnectedTime;
    private String queueId;
    private String calluniqueid;

    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getCalluniqueid() {
        return calluniqueid;
    }

    public void setCalluniqueid(String calluniqueid) {
        this.calluniqueid = calluniqueid;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getDisconnectParty() {
        return disconnectParty;
    }

    public void setDisconnectParty(String disconnectParty) {
        this.disconnectParty = disconnectParty;
    }

    public String getAcwsec() {
        return acwsec;
    }

    public void setAcwsec(String acwsec) {
        this.acwsec = acwsec;
    }

    public String getDisposition() {
        return disposition;
    }

    public void setDisposition(String disposition) {
        this.disposition = disposition;
    }

    public String getArrivalTime() {
        return arrivalTime;
    }

    public void setArrivalTime(String arrivalTime) {
        this.arrivalTime = arrivalTime;
    }

    public String getConnectedTime() {
        return connectedTime;
    }

    public void setConnectedTime(String connectedTime) {
        this.connectedTime = connectedTime;
    }

    public String getDisconnectedTime() {
        return disconnectedTime;
    }

    public void setDisconnectedTime(String disconnectedTime) {
        this.disconnectedTime = disconnectedTime;
    }

    public String getQueueId() {
        return queueId;
    }

    public void setQueueId(String queueId) {
        this.queueId = queueId;
    }

    @Override
    public String toString() {
        return "AgentDisposition{" +
                "actionId='" + actionId + '\'' +
                ", disconnectParty='" + disconnectParty + '\'' +
                ", acwsec='" + acwsec + '\'' +
                ", disposition='" + disposition + '\'' +
                ", arrivalTime='" + arrivalTime + '\'' +
                ", connectedTime='" + connectedTime + '\'' +
                ", disconnectedTime='" + disconnectedTime + '\'' +
                ", queueId='" + queueId + '\'' +
                ", calluniqueid='" + calluniqueid + '\'' +
                '}';
    }
}
