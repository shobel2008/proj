package com.cognicx.ivx.Dto;

import lombok.ToString;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@ToString
//@JsonIgnoreProperties(ignoreUnknown = true)
public class QueueMetrics {
    private String skillsetName;
    private String queueName;
    private int agentCount;
    private int agentOnSkillset;
    private int availableAgent;
    private Set<String> availableAgents;
    private Set<String> pausedAgents;
    private Set<String> onCallAgents;
    private Set<String> agentsOnQueue;
    private Set<String> agentlogoutNow;

    private int totalCallonQueue;
    private int agentOnCall;

    private int agentOnabonded;
    private int offeredCall;
    private int waitingCall;

    private int answeredCall;
    
    private String TenantId;


    public int getAnsweredCall() {
        return answeredCall;
    }

    public void setAnsweredCall(int answeredCall) {
        this.answeredCall = answeredCall;
    }

    public String getSkillsetName() {
        return skillsetName;
    }

    public void setSkillsetName(String skillsetName) {
        this.skillsetName = skillsetName;
    }

    public String getQueueName() {
        return queueName;
    }

    public void setQueueName(String queueName) {
        this.queueName = queueName;
    }

    public int getAgentCount() {
        return agentCount;
    }

    public void setAgentCount(int agentCount) {
        this.agentCount = agentCount;
    }

    public int getAgentOnSkillset() {
        return agentOnSkillset;
    }

    public void setAgentOnSkillset(int agentOnSkillset) {
        this.agentOnSkillset = agentOnSkillset;
    }

    public int getAvailableAgent() {
        return availableAgent;
    }

    public void setAvailableAgent(int availableAgent) {
        this.availableAgent = availableAgent;
    }

    public Set<String> getAvailableAgents() {
        return availableAgents;
    }

    public void setAvailableAgents(Set<String> availableAgents) {
        this.availableAgents = availableAgents;
    }

    public Set<String> getPausedAgents() {
        return pausedAgents;
    }

    public void setPausedAgents(Set<String> pausedAgents) {
        this.pausedAgents = pausedAgents;
    }

    public Set<String> getOnCallAgents() {
        return onCallAgents;
    }

    public void setOnCallAgents(Set<String> onCallAgents) {
        this.onCallAgents = onCallAgents;
    }

    public Set<String> getAgentsOnQueue() {
        return agentsOnQueue;
    }

    public void setAgentsOnQueue(Set<String> agentsOnQueue) {
        this.agentsOnQueue = agentsOnQueue;
    }

    public Set<String> getAgentlogoutNow() {
        return agentlogoutNow;
    }

    public void setAgentlogoutNow(Set<String> agentlogoutNow) {
        this.agentlogoutNow = agentlogoutNow;
    }

    public int getTotalCallonQueue() {
        return totalCallonQueue;
    }

    public void setTotalCallonQueue(int totalCallonQueue) {
        this.totalCallonQueue = totalCallonQueue;
    }

    public int getAgentOnCall() {
        return agentOnCall;
    }

    public void setAgentOnCall(int agentOnCall) {
        this.agentOnCall = agentOnCall;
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

	public String getTenantId() {
		return TenantId;
	}

	public void setTenantId(String tenantId) {
		TenantId = tenantId;
	}
}
