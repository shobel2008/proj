package com.cognicx.ivx.Request.Request;

public class CampaignRealTimeDashboard {

	private String campaignId;
	private String campaignName;
	private String campaignStatus;
	private String startDate;
	private String endDate;
	private String listLength;
	private Integer completed;
	private Integer pending;
	private Integer answered;
	private Integer linebusy;
	private Integer noanswer;
	private int oncall;
	private int totalline;
	private int error;
	private String ETC;
	private int DND;
	private Integer executedCount;
	private Integer executedDuration;

	private Integer notReachable;

	private Integer inprogress;

	private Integer voicemail;
	private Integer abandoned;

	private String tenantId;

	private Integer agentconnectedcalls;

	private Integer qdisconnectcalls;

	public Integer getAgentconnectedcalls() {
		return agentconnectedcalls;
	}

	public void setAgentconnectedcalls(Integer agentconnectedcalls) {
		this.agentconnectedcalls = agentconnectedcalls;
	}

	public Integer getQdisconnectcalls() {
		return qdisconnectcalls;
	}

	public void setQdisconnectcalls(Integer qdisconnectcalls) {
		this.qdisconnectcalls = qdisconnectcalls;
	}

	public Integer getVoicemail() {
		return voicemail;
	}

	public void setVoicemail(Integer voicemail) {
		this.voicemail = voicemail;
	}

	public Integer getAbandoned() {
		return abandoned;
	}

	public void setAbandoned(Integer abandoned) {
		this.abandoned = abandoned;
	}

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}


	public Integer getInprogress() {
		return inprogress;
	}

	public void setInprogress(Integer inprogress) {
		this.inprogress = inprogress;
	}

	public Integer getNotReachable() {
		return notReachable;
	}

	public void setNotReachable(Integer notReachable) {
		this.notReachable = notReachable;
	}

	public String getCampaignId() {
		return campaignId;
	}

	public void setCampaignId(String campaignId) {
		this.campaignId = campaignId;
	}

	public String getCampaignName() {
		return campaignName;
	}

	public void setCampaignName(String campaignName) {
		this.campaignName = campaignName;
	}

	public String getCampaignStatus() {
		return campaignStatus;
	}

	public void setCampaignStatus(String campaignActive) {
		this.campaignStatus = campaignActive;
	}

	public String getStartDate() {
		return startDate;
	}

	public void setStartDate(String startDate) {
		this.startDate = startDate;
	}

	public String getEndDate() {
		return endDate;
	}

	public void setEndDate(String endDate) {
		this.endDate = endDate;
	}

	public String getListLength() {
		return listLength;
	}

	public void setListLength(String listLength) {
		this.listLength = listLength;
	}

	public Integer getCompleted() {
		return completed;
	}

	public void setCompleted(Integer completed) {
		this.completed = completed;
	}

	public Integer getPending() {
		return pending;
	}

	public void setPending(Integer pending) {
		this.pending = pending;
	}

	public Integer getAnswered() {
		return answered;
	}

	public void setAnswered(Integer answered) {
		this.answered = answered;
	}

	public Integer getLinebusy() {
		return linebusy;
	}

	public void setLinebusy(Integer linebusy) {
		this.linebusy = linebusy;
	}

	public Integer getNoanswer() {
		return noanswer;
	}

	public void setNoanswer(Integer noanswer) {
		this.noanswer = noanswer;
	}

	public int getOncall() {
		return oncall;
	}

	public void setOncall(int oncall) {
		this.oncall = oncall;
	}

	public int getTotalline() {
		return totalline;
	}

	public void setTotalline(int totalline) {
		this.totalline = totalline;
	}

	public int getDND() {
		return DND;
	}

	public void setDND(int dND) {
		DND = dND;
	}

	public int getError() {
		return error;
	}

	public void setError(int error) {
		this.error = error;
	}

	public String getETC() {
		return ETC;
	}

	public void setETC(String eTC) {
		ETC = eTC;
	}

	public Integer getExecutedCount() {
		return executedCount;
	}

	public void setExecutedCount(Integer executedCount) {
		this.executedCount = executedCount;
	}

	public Integer getExecutedDuration() {
		return executedDuration;
	}

	public void setExecutedDuration(Integer executedDuration) {
		this.executedDuration = executedDuration;
	}



}
