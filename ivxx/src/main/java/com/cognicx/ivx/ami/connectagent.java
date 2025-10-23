package com.cognicx.ivx.ami;

import org.asteriskjava.manager.event.UserEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class connectagent extends UserEvent{

	public connectagent(Object source) {
		super(source);
		// TODO Auto-generated constructor stub
	}

	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private static final Logger logger = LogManager.getLogger(connectagent.class);
	private String actionid;
	private String customer;
   private String calluniqueid;
    private String campaignid;
    private String queue;
    private String callmode;
    private String callconnect;
    private String connectedagent;

	private String skillset;
	private String tenantId;

	public String getSkillset() {
		return skillset;
	}

	public void setSkillset(String skillset) {
		this.skillset = skillset;
	}

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}

	public String getActionid() {
		return actionid;
	}
	public void setActionid(String actionid) {
		this.actionid = actionid;
	}
	public String getCustomer() {
		return customer;
	}
	public void setCustomer(String customer) {
		this.customer = customer;
	}
	public String getCalluniqueid() {
		return calluniqueid;
	}
	public void setCalluniqueid(String calluniqueid) {
		this.calluniqueid = calluniqueid;
	}
	public String getCampaignid() {
		return campaignid;
	}
	public void setCampaignid(String campaignid) {
		this.campaignid = campaignid;
	}
	public String getQueue() {
		return queue;
	}
	public void setQueue(String queue) {
		this.queue = queue;
	}
	public String getCallmode() {
		return callmode;
	}
	public void setCallmode(String callmode) {
		this.callmode = callmode;
	}
	public String getCallconnect() {
		return callconnect;
	}
	public void setCallconnect(String callconnect) {
		this.callconnect = callconnect;
	}
	public String getConnectedagent() {
		return connectedagent;
	}
	public void setConnectedagent(String connectedagent) {
		this.connectedagent = connectedagent;
	}
    

}


