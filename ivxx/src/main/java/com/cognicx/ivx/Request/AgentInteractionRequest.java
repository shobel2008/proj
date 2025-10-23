package com.cognicx.ivx.Request;


public class AgentInteractionRequest {
    private String id;
    private String aniNumber;
    private String agentId;
    private String actionId;
    private String dins;
    private String date;
    private String arrivalTime;
    private String connectedTime;
    private String disconnectedTime;
    private String skillGroup;
    private String channel;
    private String callStatus;
    private String duration;
    private String direction;
    private String recording;
    private String download;
    private String disposition;

    private String recAddTime;

    private String tenantId;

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

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getRecAddTime() {
        return recAddTime;
    }

    public void setRecAddTime(String recAddTime) {
        this.recAddTime = recAddTime;
    }

    public String getDownload() {
        return download;
    }

    public void setDownload(String download) {
        this.download = download;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAniNumber() {
        return aniNumber;
    }

    public void setAniNumber(String aniNumber) {
        this.aniNumber = aniNumber;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getDins() {
        return dins;
    }

    public void setDins(String dins) {
        this.dins = dins;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getArrivalTime() {
        return arrivalTime;
    }

    public void setArrivalTime(String arrivalTime) {
        this.arrivalTime = arrivalTime;
    }

    public String getConnectedTime() {
        return connectedTime;
    }

    public void setConnectedTime(String connectedTime) {
        this.connectedTime = connectedTime;
    }

    public String getDisconnectedTime() {
        return disconnectedTime;
    }

    public void setDisconnectedTime(String disconnectedTime) {
        this.disconnectedTime = disconnectedTime;
    }

    public String getSkillGroup() {
        return skillGroup;
    }

    public void setSkillGroup(String skillGroup) {
        this.skillGroup = skillGroup;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getCallStatus() {
        return callStatus;
    }

    public void setCallStatus(String callStatus) {
        this.callStatus = callStatus;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }

    public String getRecording() {
        return recording;
    }

    public void setRecording(String recording) {
        this.recording = recording;
    }



    public String getDisposition() {
        return disposition;
    }

    public void setDisposition(String disposition) {
        this.disposition = disposition;
    }

    @Override
    public String toString() {
        return "AgentInteractionRequest{" +
                "id='" + id + '\'' +
                ", aniNumber='" + aniNumber + '\'' +
                ", agentId='" + agentId + '\'' +
                ", actionId='" + actionId + '\'' +
                ", dins='" + dins + '\'' +
                ", date='" + date + '\'' +
                ", arrivalTime='" + arrivalTime + '\'' +
                ", connectedTime='" + connectedTime + '\'' +
                ", disconnectedTime='" + disconnectedTime + '\'' +
                ", skillGroup='" + skillGroup + '\'' +
                ", channel='" + channel + '\'' +
                ", callStatus='" + callStatus + '\'' +
                ", duration='" + duration + '\'' +
                ", direction='" + direction + '\'' +
                ", recording='" + recording + '\'' +
                ", download='" + download + '\'' +
                ", disposition='" + disposition + '\'' +
                ", recAddTime='" + recAddTime + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", calluniqueid='" + calluniqueid + '\'' +
                ", isTranscript='" + isTranscript + '\'' +
                '}';
    }
}
