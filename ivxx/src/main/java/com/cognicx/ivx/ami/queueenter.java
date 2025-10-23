package com.cognicx.ivx.ami;

import org.asteriskjava.manager.event.UserEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Date;

public class queueenter extends UserEvent{

	public queueenter(Object source) {
		super(source);
		// TODO Auto-generated constructor stub
	}
	/**
	 *
	 */
	private static final long serialVersionUID = 1L;

	private static final Logger logger = LogManager.getLogger(queueenter.class);
	private String customer;
	public String getCustomer() {
		return customer;
	}
	public void setCustomer(String customer) {
		this.customer = customer;
	}
	private String actionid;

	private String calluniqueid;
	private String campaignname;
	private String queue;
	private String callmode;
	private String queueentertime;
	private String skillset;

	private String tenantId;

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}

	public String getSkillset() {
		return skillset;
	}

	public void setSkillset(String skillset) {
		this.skillset = skillset;
	}

	public String getCalluniqueid() {
		return calluniqueid;
	}
	public void setCalluniqueid(String calluniqueid) {
		this.calluniqueid = calluniqueid;
	}
	public String getActionid() {
		return actionid;
	}
	public void setActionid(String actionid) {
		this.actionid = actionid;
	}

	public String getCampaignname() {
		return campaignname;
	}
	public void setCampaignname(String campaignname) {
		this.campaignname = campaignname;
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
	public String getQueueentertime() {
		return queueentertime;
	}
	public void setQueueentertime(String queueentertime) {
		this.queueentertime = queueentertime;
	}

	@Override
	public String getChannel() {
		return super.getChannel();
	}

	@Override
	public void setChannel(String channel) {
		super.setChannel(channel);
	}

	@Override
	public String getUniqueId() {
		return super.getUniqueId();
	}

	@Override
	public void setUniqueId(String uniqueId) {
		super.setUniqueId(uniqueId);
	}

	@Override
	public String getCallerIdName() {
		return super.getCallerIdName();
	}

	@Override
	public void setCallerIdName(String callerIdName) {
		super.setCallerIdName(callerIdName);
	}

	@Override
	public String getConnectedLineNum() {
		return super.getConnectedLineNum();
	}

	@Override
	public void setConnectedLineNum(String connectedLineNum) {
		super.setConnectedLineNum(connectedLineNum);
	}

	@Override
	public String getConnectedLineName() {
		return super.getConnectedLineName();
	}

	@Override
	public void setConnectedLineName(String connectedLineName) {
		super.setConnectedLineName(connectedLineName);
	}

	@Override
	public Integer getPriority() {
		return super.getPriority();
	}

	@Override
	public void setPriority(Integer priority) {
		super.setPriority(priority);
	}

	@Override
	public Integer getChannelState() {
		return super.getChannelState();
	}

	@Override
	public void setChannelState(Integer channelState) {
		super.setChannelState(channelState);
	}

	@Override
	public String getChannelStateDesc() {
		return super.getChannelStateDesc();
	}

	@Override
	public void setChannelStateDesc(String channelStateDesc) {
		super.setChannelStateDesc(channelStateDesc);
	}

	@Override
	public String getExten() {
		return super.getExten();
	}

	@Override
	public void setExten(String exten) {
		super.setExten(exten);
	}

	@Override
	public String getCallerIdNum() {
		return super.getCallerIdNum();
	}

	@Override
	public void setCallerIdNum(String callerIdNum) {
		super.setCallerIdNum(callerIdNum);
	}

	@Override
	public String getContext() {
		return super.getContext();
	}

	@Override
	public void setContext(String context) {
		super.setContext(context);
	}

	@Override
	public Date getDateReceived() {
		return super.getDateReceived();
	}

	@Override
	public void setDateReceived(Date dateReceived) {
		super.setDateReceived(dateReceived);
	}

	@Override
	public String getPrivilege() {
		return super.getPrivilege();
	}

	@Override
	public void setPrivilege(String privilege) {
		super.setPrivilege(privilege);
	}

	@Override
	public String getSystemName() {
		return super.getSystemName();
	}

	@Override
	public void setSystemName(String systemName) {
		super.setSystemName(systemName);
	}

	@Override
	public String getFile() {
		return super.getFile();
	}

	@Override
	public void setFile(String file) {
		super.setFile(file);
	}

	@Override
	public Integer getLine() {
		return super.getLine();
	}

	@Override
	public void setLine(Integer line) {
		super.setLine(line);
	}

	@Override
	public String getFunc() {
		return super.getFunc();
	}

	@Override
	public void setFunc(String func) {
		super.setFunc(func);
	}

	@Override
	public Integer getSequenceNumber() {
		return super.getSequenceNumber();
	}

	@Override
	public void setSequenceNumber(Integer sequenceNumber) {
		super.setSequenceNumber(sequenceNumber);
	}

	@Override
	public String toString() {
		return super.toString();
	}

	@Override
	protected void appendPropertyIfNotNull(StringBuilder sb, String property, Object value) {
		super.appendPropertyIfNotNull(sb, property, value);
	}

	@Override
	public Object getSource() {
		return super.getSource();
	}

	@Override
	public int hashCode() {
		return super.hashCode();
	}

	@Override
	public boolean equals(Object obj) {
		return super.equals(obj);
	}

	@Override
	protected Object clone() throws CloneNotSupportedException {
		return super.clone();
	}

	@Override
	protected void finalize() throws Throwable {
		super.finalize();
	}
}
