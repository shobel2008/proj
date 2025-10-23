package com.cognicx.ivx.asterisk.customEvent;

public class DirectInboundCall {
    private String customerNo;
    private String dnis;
    private String agentExtension;
    private String channelId;
    private String callStatus;
    private String callInSystem;

    public String getCallInSystem() {
        return callInSystem;
    }

    public void setCallInSystem(String callInSystem) {
        this.callInSystem = callInSystem;
    }

    public String getCustomerNo() {
        return customerNo;
    }

    public void setCustomerNo(String customerNo) {
        this.customerNo = customerNo;
    }

    public String getDnis() {
        return dnis;
    }

    public void setDnis(String dnis) {
        this.dnis = dnis;
    }

    public String getAgentExtension() {
        return agentExtension;
    }

    public void setAgentExtension(String agentExtension) {
        this.agentExtension = agentExtension;
    }

    public String getChannelId() {
        return channelId;
    }

    public void setChannelId(String channelId) {
        this.channelId = channelId;
    }

    public String getCallStatus() {
        return callStatus;
    }

    public void setCallStatus(String callStatus) {
        this.callStatus = callStatus;
    }

    @Override
    public String toString() {
        return "DirectInboundCall{" +
                "customerNo='" + customerNo + '\'' +
                ", dnis='" + dnis + '\'' +
                ", agentExtension='" + agentExtension + '\'' +
                ", channelId='" + channelId + '\'' +
                ", callStatus='" + callStatus + '\'' +
                '}';
    }
}
