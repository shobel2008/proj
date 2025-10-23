package com.cognicx.ivx.Request.Request;

public class DayActivityRequest {
    private String dateTime;
    private  String notReady;
    private String agentStaff;

    private String busy;

    public String getDateTime() {
        return dateTime;
    }

    public void setDateTime(String dateTime) {
        this.dateTime = dateTime;
    }

    public String getNotReady() {
        return notReady;
    }

    public void setNotReady(String notReady) {
        this.notReady = notReady;
    }

    public String getAgentStaff() {
        return agentStaff;
    }

    public void setAgentStaff(String agentStaff) {
        this.agentStaff = agentStaff;
    }

    public String getBusy() {
        return busy;
    }

    public void setBusy(String busy) {
        this.busy = busy;
    }
}
