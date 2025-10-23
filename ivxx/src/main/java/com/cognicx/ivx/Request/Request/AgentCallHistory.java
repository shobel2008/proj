package com.cognicx.ivx.Request.Request;

public class AgentCallHistory {

    private String pbxExt;

    private String agentName;
    private String totalCalls;
    private String incomingCalls;

    private String todayCalls;

    private String monthlyCalls;

    private String weeklyCalls;

    private String monthlyTalkTime;

    private String dailyTalkTime;

    public String getMonthlyTalkTime() {
        return monthlyTalkTime;
    }

    public void setMonthlyTalkTime(String monthlyTalkTime) {
        this.monthlyTalkTime = monthlyTalkTime;
    }

    public String getDailyTalkTime() {
        return dailyTalkTime;
    }

    public void setDailyTalkTime(String dailyTalkTime) {
        this.dailyTalkTime = dailyTalkTime;
    }

    public String getTotalCalls() {
        return totalCalls;
    }

    public void setTotalCalls(String totalCalls) {
        this.totalCalls = totalCalls;
    }

    public String getIncomingCalls() {
        return incomingCalls;
    }

    public void setIncomingCalls(String incomingCalls) {
        this.incomingCalls = incomingCalls;
    }

    public String getTodayCalls() {
        return todayCalls;
    }

    public void setTodayCalls(String todayCalls) {
        this.todayCalls = todayCalls;
    }

    public String getMonthlyCalls() {
        return monthlyCalls;
    }

    public void setMonthlyCalls(String monthlyCalls) {
        this.monthlyCalls = monthlyCalls;
    }

    public String getWeeklyCalls() {
        return weeklyCalls;
    }

    public void setWeeklyCalls(String weeklyCalls) {
        this.weeklyCalls = weeklyCalls;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    @Override
    public String toString() {
        return "AgentCallHistory{" +
                "pbxExt='" + pbxExt + '\'' +
                ", agentName='" + agentName + '\'' +
                ", totalCalls='" + totalCalls + '\'' +
                ", incomingCalls='" + incomingCalls + '\'' +
                ", todayCalls='" + todayCalls + '\'' +
                ", monthlyCalls='" + monthlyCalls + '\'' +
                ", weeklyCalls='" + weeklyCalls + '\'' +
                '}';
    }
}
