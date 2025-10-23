package com.cognicx.ivx.ami;

public class QueueReportDetails {
	private String queueName;
	private int staffedCount;
	private int NotReady;
	private int abandonedCount;
	public QueueReportDetails() {
		super();
	}

	public QueueReportDetails(String queueName, int staffedCount, int notReady) {
		super();
		this.queueName = queueName;
		this.staffedCount = staffedCount;
		NotReady = notReady;
	}

	public String getQueueName() {
		return queueName;
	}
	public void setQueueName(String queueName) {
		this.queueName = queueName;
	}
	public int getStaffedCount() {
		return staffedCount;
	}
	public void setStaffedCount(int staffedCount) {
		this.staffedCount = staffedCount;
	}
	public int getNotReady() {
		return NotReady;
	}
	public void setNotReady(int notReady) {
		NotReady = notReady;
	}
	
}
