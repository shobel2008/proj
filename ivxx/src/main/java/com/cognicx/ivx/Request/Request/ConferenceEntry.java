package com.cognicx.ivx.Request.Request;

public class ConferenceEntry {
    private  String conferenceId;
    private  long timestamp;
    private String channel;

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getConferenceId() {
        return conferenceId;
    }

    public long getTimestamp() {
        return timestamp;
    }


    public void setConferenceId(String conferenceId) {
        this.conferenceId = conferenceId;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}