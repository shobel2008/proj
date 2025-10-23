package com.cognicx.ivx.model;

public class Agent {
	
	private String AgentId;
	private String AgentName;

	private String tenantId;

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}

	public Agent(String AgentId, String AgentName) {
		this.AgentId =  AgentId;
		this.AgentName = AgentName;
	}
	public String getAgentId() {
		return AgentId;
	}
	public void setAgentId(String agentId) {
		AgentId = agentId;
	}
	public String getAgentName() {
		return AgentName;
	}
	public void setAgentName(String agentName) {
		AgentName = agentName;
	}
}
