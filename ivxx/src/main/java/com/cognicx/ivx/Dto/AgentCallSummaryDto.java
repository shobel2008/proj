package com.cognicx.ivx.Dto;

import java.math.BigDecimal;

public class AgentCallSummaryDto {
	  private String aniNumber;
	    private String channel;
	    private String connectedDate;
	    private String totalDurationHhmmss;
	    private Integer missedCalls;
	    private Integer answeredCalls;
	    private Integer totalCalls;
	    private BigDecimal missedCallPercentage;
	    private BigDecimal  durationPercentage;

	    // Constructors
	    public AgentCallSummaryDto() {}

	    public AgentCallSummaryDto(
	            String aniNumber,
	            String channel,
	            String connectedDate,
	            String totalDurationHhmmss,
	            Integer missedCalls,
	            Integer answeredCalls,
	            Integer totalCalls,
				BigDecimal missedCallPercentage,
				BigDecimal durationPercentage) {
	        this.aniNumber = aniNumber;
	        this.channel = channel;
	        this.connectedDate = connectedDate;
	        this.totalDurationHhmmss = totalDurationHhmmss;
	        this.missedCalls = missedCalls;
	        this.answeredCalls = answeredCalls;
	        this.totalCalls = totalCalls;
	        this.missedCallPercentage = missedCallPercentage;
	        this.durationPercentage = durationPercentage;
	    }


		public String getAniNumber() {
			return aniNumber;
		}

		public void setAniNumber(String aniNumber) {
			this.aniNumber = aniNumber;
		}

		public String getChannel() {
			return channel;
		}

		public void setChannel(String channel) {
			this.channel = channel;
		}

		public String getConnectedDate() {
			return connectedDate;
		}

		public void setConnectedDate(String connectedDate) {
			this.connectedDate = connectedDate;
		}

		public String getTotalDurationHhmmss() {
			return totalDurationHhmmss;
		}

		public void setTotalDurationHhmmss(String totalDurationHhmmss) {
			this.totalDurationHhmmss = totalDurationHhmmss;
		}

		public Integer getMissedCalls() {
			return missedCalls;
		}

		public void setMissedCalls(Integer missedCalls) {
			this.missedCalls = missedCalls;
		}

		public Integer getAnsweredCalls() {
			return answeredCalls;
		}

		public void setAnsweredCalls(Integer answeredCalls) {
			this.answeredCalls = answeredCalls;
		}

		public Integer getTotalCalls() {
			return totalCalls;
		}

		public void setTotalCalls(Integer totalCalls) {
			this.totalCalls = totalCalls;
		}

	public BigDecimal getMissedCallPercentage() {
		return missedCallPercentage;
	}

	public void setMissedCallPercentage(BigDecimal missedCallPercentage) {
		this.missedCallPercentage = missedCallPercentage;
	}

	public BigDecimal getDurationPercentage() {
		return durationPercentage;
	}

	public void setDurationPercentage(BigDecimal durationPercentage) {
		this.durationPercentage = durationPercentage;
	}
}
