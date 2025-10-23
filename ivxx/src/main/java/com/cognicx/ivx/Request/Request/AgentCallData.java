package com.cognicx.ivx.Request.Request;

public class AgentCallData {
    private int active_call_count;
    private String last_call_start_time;
    private String last_call_end_time;
    private int total_ongoing;
    private int total_completed;
    private int queued_count;
    private boolean onCall;


    public int getActive_call_count() {
        return active_call_count;
    }

    public void setActive_call_count(int active_call_count) {
        this.active_call_count = active_call_count;
    }

    public String getLast_call_start_time() {
        return last_call_start_time;
    }

    public void setLast_call_start_time(String last_call_start_time) {
        this.last_call_start_time = last_call_start_time;
    }

    public String getLast_call_end_time() {
        return last_call_end_time;
    }

    public void setLast_call_end_time(String last_call_end_time) {
        this.last_call_end_time = last_call_end_time;
    }

    public int getTotal_ongoing() {
        return total_ongoing;
    }

    public void setTotal_ongoing(int total_ongoing) {
        this.total_ongoing = total_ongoing;
    }

    public int getTotal_completed() {
        return total_completed;
    }

    public void setTotal_completed(int total_completed) {
        this.total_completed = total_completed;
    }

    public int getQueued_count() {
        return queued_count;
    }

    public void setQueued_count(int queued_count) {
        this.queued_count = queued_count;
    }

    public boolean isOnCall() {
        return onCall;
    }

    public void setOnCall(boolean onCall) {
        this.onCall = onCall;
    }


    @Override
    public String toString() {
        return "AgentCallData{" +
                "active_call_count=" + active_call_count +
                ", last_call_start_time='" + last_call_start_time + '\'' +
                ", last_call_end_time='" + last_call_end_time + '\'' +
                ", total_ongoing=" + total_ongoing +
                ", total_completed=" + total_completed +
                ", queued_count=" + queued_count +
                ", onCall=" + onCall +
                '}';
    }
}
