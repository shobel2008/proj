package com.cognicx.ivx.Dto;

public class QueueMetricDTO {
    private String queueName;
    private int agentOnabonded;
    private int offeredCall;
    private int waitingCall;

    private String fromStatus;

    public String getQueueName() {
        return queueName;
    }

    public void setQueueName(String queueName) {
        this.queueName = queueName;
    }

    public int getAgentOnabonded() {
        return agentOnabonded;
    }

    public void setAgentOnabonded(int agentOnabonded) {
        this.agentOnabonded = agentOnabonded;
    }

    public int getOfferedCall() {
        return offeredCall;
    }

    public void setOfferedCall(int offeredCall) {
        this.offeredCall = offeredCall;
    }

    public int getWaitingCall() {
        return waitingCall;
    }

    public void setWaitingCall(int waitingCall) {
        this.waitingCall = waitingCall;
    }

    public String getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(String fromStatus) {
        this.fromStatus = fromStatus;
    }

    @Override
    public String toString() {
        return "QueueMetricDTO{" +
                "queueName='" + queueName + '\'' +
                ", agentOnabonded=" + agentOnabonded +
                ", offeredCall=" + offeredCall +
                ", waitingCall=" + waitingCall +
                ", fromStatus='" + fromStatus + '\'' +
                '}';
    }
}
