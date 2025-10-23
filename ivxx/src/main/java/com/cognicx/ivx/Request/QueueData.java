package com.cognicx.ivx.Request;

public class QueueData {
	private String queueName;
	private Integer callOfferCount;
	private Integer callAnsweredCount;
	private Integer callAbandonedCount;
	private String recUpdatedDateTime;

	public QueueData(String queueName, Integer callOfferCount, Integer callAnsweredCount, Integer callAbandonedCount, String recUpdatedDateTime) {
		this.queueName = queueName;
		this.callOfferCount = callOfferCount;
		this.callAnsweredCount = callAnsweredCount;
		this.callAbandonedCount = callAbandonedCount;
		this.recUpdatedDateTime = recUpdatedDateTime;
	}

	// Getters and setters
	public String getQueueName() { return queueName; }
	public Integer getCallOfferCount() { return callOfferCount; }
	public Integer getCallAnsweredCount() { return callAnsweredCount; }
	public Integer getCallAbandonedCount() { return callAbandonedCount; }
	public String getRecUpdatedDateTime() { return recUpdatedDateTime; }

	// Setters
	public void setQueueName(String queueName) { this.queueName = queueName; }
	public void setCallOfferCount(Integer callOfferCount) { this.callOfferCount = callOfferCount; }
	public void setCallAnsweredCount(Integer callAnsweredCount) { this.callAnsweredCount = callAnsweredCount; }
	public void setCallAbandonedCount(Integer callAbandonedCount) { this.callAbandonedCount = callAbandonedCount; }
	public void setRecUpdatedDateTime(String recUpdatedDateTime) { this.recUpdatedDateTime = recUpdatedDateTime; }
	
	 @Override
	    public String toString() {
	        return "QueueData{" +
	                "queueName='" + queueName + '\'' +
	                ", callOfferCount=" + callOfferCount +
	                ", callAnsweredCount=" + callAnsweredCount +
	                ", callAbandonedCount=" + callAbandonedCount +
	                '}';
	    }
}
