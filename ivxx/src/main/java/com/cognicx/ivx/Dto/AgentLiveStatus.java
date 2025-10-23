package com.cognicx.ivx.Dto;

public class AgentLiveStatus {
    private String agentStatus;
    private String pauseStatus;
    private String inCall;

    public String getInCall() {
        return inCall;
    }

    public void setInCall(String inCall) {
        this.inCall = inCall;
    }

    public String getAgentStatus() {
        return agentStatus;
    }

    public void setAgentStatus(String agentStatus) {
        this.agentStatus = agentStatus;
    }

    public String getPauseStatus() {
        return pauseStatus;
    }

    public void setPauseStatus(String pauseStatus) {
        this.pauseStatus = pauseStatus;
    }
}
