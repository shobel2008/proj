package com.cognicx.ivx.Request;

public class SurveyRequest {

    private String lang;
    private String channel;
    private String uniqueId;
    private String originator;
    private String surveycdn;
    private String surveyTransfer;
    private String agentName;
    private String agentId;
    private String conferenceId;

    private String direction;

    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }

    public String getUniqueId() {
        return uniqueId;
    }

    public void setUniqueId(String uniqueId) {
        this.uniqueId = uniqueId;
    }

    public String getOriginator() {
        return originator;
    }

    public void setOriginator(String originator) {
        this.originator = originator;
    }

    public String getSurveycdn() {
        return surveycdn;
    }

    public void setSurveycdn(String surveycdn) {
        this.surveycdn = surveycdn;
    }

    public String getSurveyTransfer() {
        return surveyTransfer;
    }

    public void setSurveyTransfer(String surveyTransfer) {
        this.surveyTransfer = surveyTransfer;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getConferenceId() {
        return conferenceId;
    }

    public void setConferenceId(String conferenceId) {
        this.conferenceId = conferenceId;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }



    public String getLang() {
        return lang;
    }

    public void setLang(String lang) {
        this.lang = lang;
    }

    @Override
    public String toString() {
        return "SurveyRequest{" +
                "lang='" + lang + '\'' +
                ", channel='" + channel + '\'' +
                ", uniqueId='" + uniqueId + '\'' +
                ", originator='" + originator + '\'' +
                ", surveycdn='" + surveycdn + '\'' +
                ", surveyTransfer='" + surveyTransfer + '\'' +
                ", agentName='" + agentName + '\'' +
                ", agentId='" + agentId + '\'' +
                ", conferenceId='" + conferenceId + '\'' +
                ", direction='" + direction + '\'' +
                '}';
    }
}
