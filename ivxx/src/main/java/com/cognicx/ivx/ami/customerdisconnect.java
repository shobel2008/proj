package com.cognicx.ivx.ami;

import org.asteriskjava.manager.event.UserEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class customerdisconnect extends UserEvent{

	public customerdisconnect(Object source) {
		super(source);
		// TODO Auto-generated constructor stub
	}

	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private static final Logger logger = LogManager.getLogger(customerdisconnect.class);
	private String customer;
	private String actionid;
    private String calluniqueid;
    private String campaignid;
    private String queue;
    private String callmode;
    private String calldisconnect;
	private String skillset;
    private String abondoned;

	private String tenantId;

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}

	public String getCustomer() {
		return customer;
	}
	public void setCustomer(String customer) {
		this.customer = customer;
	}
	public String getActionid() {
		return actionid;
	}
	public void setActionid(String actionid) {
		this.actionid = actionid;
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
	public String getCalldisconnect() {
		return calldisconnect;
	}
	public void setCalldisconnect(String calldisconnect) {
		this.calldisconnect = calldisconnect;
	}
	public String getAbondoned() {
		return abondoned;
	}
	public void setAbondoned(String abondoned) {
		this.abondoned = abondoned;
	}

	public String getSkillset() {
		return skillset;
	}

	public void setSkillset(String skillset) {
		this.skillset = skillset;
	}

	@Override
	public String toString() {
		return "customerdisconnect{" +
				"customer='" + customer + '\'' +
				", actionid='" + actionid + '\'' +
				", calluniqueid='" + calluniqueid + '\'' +
				", campaignid='" + campaignid + '\'' +
				", queue='" + queue + '\'' +
				", callmode='" + callmode + '\'' +
				", calldisconnect='" + calldisconnect + '\'' +
				", skillset='" + skillset + '\'' +
				", abondoned='" + abondoned + '\'' +
				", tenantId='" + tenantId + '\'' +
				", connectedLineNum='" + connectedLineNum + '\'' +
				", connectedLineName='" + connectedLineName + '\'' +
				", priority=" + priority +
				", channelState=" + channelState +
				", channelStateDesc='" + channelStateDesc + '\'' +
				", exten='" + exten + '\'' +
				", callerIdNum='" + callerIdNum + '\'' +
				", callerIdName='" + callerIdName + '\'' +
				", context='" + context + '\'' +
				", source=" + source +
				'}';
	}
}
