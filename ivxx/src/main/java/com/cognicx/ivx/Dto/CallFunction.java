package com.cognicx.ivx.Dto;

public class CallFunction {
    private String agentExt;
    private String callType;

    private String supervisorExt;

    private String actionId;
    

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getAgentExt() {
        return agentExt;
    }

    public void setAgentExt(String agentExt) {
        this.agentExt = agentExt;
    }

    public String getCallType() {
        return callType;
    }

    public void setCallType(String callType) {
        this.callType = callType;
    }

    public String getSupervisorExt() {
        return supervisorExt;
    }

    public void setSupervisorExt(String supervisorExt) {
        this.supervisorExt = supervisorExt;
    }

    @Override
    public String toString() {
        return "CallFunction{" +
                "agentExt='" + agentExt + '\'' +
                ", callType='" + callType + '\'' +
                ", supervisorExt='" + supervisorExt + '\'' +
                '}';
    }
}
