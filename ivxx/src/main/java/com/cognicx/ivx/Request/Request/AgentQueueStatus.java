package com.cognicx.ivx.Request.Request;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AgentQueueStatus {
    @JsonProperty("ActionID")
    private String actionId;

    @JsonProperty("Queue")
    private String queue;

    @JsonProperty("Agent Name")
    private String agentName;

    @JsonProperty("Agent extension")
    private String agentExtension;

    @JsonProperty("InCall")
    private String inCall;

    @JsonProperty("LoginTime")
    private String loginTime;

    @JsonProperty("Paused")
    private String paused;

    @JsonProperty("LastPause")
    private String lastPause;

    @JsonProperty("Status")
    private String status;

    @JsonProperty("PausedReason")
    private String pausedReason;

    @JsonProperty("Calls")
    private String calls;

    @JsonProperty("Completed")
    private String completed;

    @JsonProperty("Abandoned")
    private String abandoned;

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getQueue() {
        return queue;
    }

    public void setQueue(String queue) {
        this.queue = queue;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getAgentExtension() {
        return agentExtension;
    }

    public void setAgentExtension(String agentExtension) {
        this.agentExtension = agentExtension;
    }

    public String getInCall() {
        return inCall;
    }

    public void setInCall(String inCall) {
        this.inCall = inCall;
    }

    public String getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(String loginTime) {
        this.loginTime = loginTime;
    }

    public String getPaused() {
        return paused;
    }

    public void setPaused(String paused) {
        this.paused = paused;
    }

    public String getLastPause() {
        return lastPause;
    }

    public void setLastPause(String lastPause) {
        this.lastPause = lastPause;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPausedReason() {
        return pausedReason;
    }

    public void setPausedReason(String pausedReason) {
        this.pausedReason = pausedReason;
    }

    public String getCalls() {
        return calls;
    }

    public void setCalls(String calls) {
        this.calls = calls;
    }

    public String getCompleted() {
        return completed;
    }

    public void setCompleted(String completed) {
        this.completed = completed;
    }

    public String getAbandoned() {
        return abandoned;
    }

    public void setAbandoned(String abandoned) {
        this.abandoned = abandoned;
    }

    @Override
    public String toString() {
        return "AgentQueueStatus{" +
                "actionId='" + actionId + '\'' +
                ", queue='" + queue + '\'' +
                ", agentName='" + agentName + '\'' +
                ", agentExtension='" + agentExtension + '\'' +
                ", inCall='" + inCall + '\'' +
                ", loginTime='" + loginTime + '\'' +
                ", paused='" + paused + '\'' +
                ", lastPause='" + lastPause + '\'' +
                ", status='" + status + '\'' +
                ", pausedReason='" + pausedReason + '\'' +
                ", calls='" + calls + '\'' +
                ", completed='" + completed + '\'' +
                ", abandoned='" + abandoned + '\'' +
                '}';
    }
}
