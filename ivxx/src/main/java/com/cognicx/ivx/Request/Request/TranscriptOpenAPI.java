package com.cognicx.ivx.Request.Request;


import jakarta.persistence.Column;

public class TranscriptOpenAPI {
    private String id;

    private String actionId;
    private String callUuid;
    private String interactionId;
    private String recAddDate;

    @Column(columnDefinition = "TEXT")
    private String transcription;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCallUuid() {
        return callUuid;
    }

    public void setCallUuid(String callUuid) {
        this.callUuid = callUuid;
    }

    public String getInteractionId() {
        return interactionId;
    }

    public void setInteractionId(String interactionId) {
        this.interactionId = interactionId;
    }

    public String getRecAddDate() {
        return recAddDate;
    }

    public void setRecAddDate(String recAddDate) {
        this.recAddDate = recAddDate;
    }

    public String getTranscription() {
        return transcription;
    }

    public void setTranscription(String transcription) {
        this.transcription = transcription;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }
}
