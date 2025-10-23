package com.cognicx.ivx.Request.Request;

public class CustomerInteraction {
    private String id;
    private String date;
    private String aniNumber;
    private String agentName;
    private String callStatus;
    private String type;
    private String audioFile;
    private String isRecording;
    private String disposition;

    private String skillSet;

    private String calluniqueid;

private String isTranscript;

    public String getIsTranscript() {
        return isTranscript;
    }

    public void setIsTranscript(String isTranscript) {
        this.isTranscript = isTranscript;
    }

    public String getCalluniqueid() {
        return calluniqueid;
    }

    public void setCalluniqueid(String calluniqueid) {
        this.calluniqueid = calluniqueid;
    }
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getAniNumber() {
        return aniNumber;
    }

    public void setAniNumber(String aniNumber) {
        this.aniNumber = aniNumber;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getCallStatus() {
        return callStatus;
    }

    public void setCallStatus(String callStatus) {
        this.callStatus = callStatus;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getAudioFile() {
        return audioFile;
    }

    public void setAudioFile(String audioFile) {
        this.audioFile = audioFile;
    }

    public String getIsRecording() {
        return isRecording;
    }

    public void setIsRecording(String isRecording) {
        this.isRecording = isRecording;
    }

    public String getDisposition() {
        return disposition;
    }

    public void setDisposition(String disposition) {
        this.disposition = disposition;
    }

    public String getSkillSet() {
        return skillSet;
    }

    public void setSkillSet(String skillSet) {
        this.skillSet = skillSet;
    }
}
