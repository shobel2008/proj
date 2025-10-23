package com.cognicx.ivx.Request.Request;

public class AgentQueueRequest {
    private String queue;
    private String agentName;

    private String agentExtension;
    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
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

    @Override
    public String toString() {
        return "AgentQueueRequest{" +
                "queue='" + queue + '\'' +
                ", agentName='" + agentName + '\'' +
                ", agentExtension='" + agentExtension + '\'' +
                '}';
    }
}
