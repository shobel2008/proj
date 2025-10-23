package com.cognicx.ivx.Request.Request;


import jakarta.persistence.Column;

public class SentimentAnalysis {

    private String id;
    private String actionId;
    private String callUuid;
    private String interactionId;
    private String recAddDate;

    private String sentiment;

    @Column(columnDefinition = "TEXT")
    private String sentimentExplanation;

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

    public String getSentiment() {
        return sentiment;
    }

    public void setSentiment(String sentiment) {
        this.sentiment = sentiment;
    }

    public String getSentimentExplanation() {
        return sentimentExplanation;
    }

    public void setSentimentExplanation(String sentimentExplanation) {
        this.sentimentExplanation = sentimentExplanation;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }
}
