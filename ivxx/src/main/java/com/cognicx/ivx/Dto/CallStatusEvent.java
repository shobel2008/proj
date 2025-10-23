package com.cognicx.ivx.Dto;


import lombok.Data;
import lombok.ToString;


public class CallStatusEvent {

    private boolean isCustomer;
    private boolean isAgent;

    private String customerChannel;
    private String agentChannel;
    private String customerAnsweredAt;
    private String agentAnsweredAt;
    private String agentCallStatus;
    private String customerCallStatus;

    public boolean isCustomer() {
        return isCustomer;
    }

    public void setCustomer(boolean customer) {
        isCustomer = customer;
    }

    public boolean isAgent() {
        return isAgent;
    }

    public void setAgent(boolean agent) {
        isAgent = agent;
    }

    public String getCustomerChannel() {
        return customerChannel;
    }

    public void setCustomerChannel(String customerChannel) {
        this.customerChannel = customerChannel;
    }

    public String getAgentChannel() {
        return agentChannel;
    }

    public void setAgentChannel(String agentChannel) {
        this.agentChannel = agentChannel;
    }

    public String getCustomerAnsweredAt() {
        return customerAnsweredAt;
    }

    public void setCustomerAnsweredAt(String customerAnsweredAt) {
        this.customerAnsweredAt = customerAnsweredAt;
    }

    public String getAgentAnsweredAt() {
        return agentAnsweredAt;
    }

    public void setAgentAnsweredAt(String agentAnsweredAt) {
        this.agentAnsweredAt = agentAnsweredAt;
    }

    public String getAgentCallStatus() {
        return agentCallStatus;
    }

    public void setAgentCallStatus(String agentCallStatus) {
        this.agentCallStatus = agentCallStatus;
    }

    public String getCustomerCallStatus() {
        return customerCallStatus;
    }

    public void setCustomerCallStatus(String customerCallStatus) {
        this.customerCallStatus = customerCallStatus;
    }

    @Override
    public String toString() {
        return "CallStatusEvent{" +
                "isCustomer=" + isCustomer +
                ", isAgent=" + isAgent +
                ", customerChannel='" + customerChannel + '\'' +
                ", agentChannel='" + agentChannel + '\'' +
                ", customerAnsweredAt='" + customerAnsweredAt + '\'' +
                ", agentAnsweredAt='" + agentAnsweredAt + '\'' +
                ", agentCallStatus='" + agentCallStatus + '\'' +
                ", customerCallStatus='" + customerCallStatus + '\'' +
                '}';
    }
}
