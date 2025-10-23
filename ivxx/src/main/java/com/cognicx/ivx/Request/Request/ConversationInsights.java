package com.cognicx.ivx.Request.Request;


import jakarta.persistence.Column;

public class ConversationInsights {

    private String id;
    private String actionId;
    private String callUuid;
    private String interactionId;
    private String recAddDate;

    @Column(columnDefinition = "TEXT")
    private String insightScore;

    @Column(columnDefinition = "TEXT")
    private String conversionProbability;

    @Column(columnDefinition = "TEXT")
    private String estimatedDealSize;

    @Column(columnDefinition = "TEXT")
    private String completeContent;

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

    public String getInsightScore() {
        return insightScore;
    }

    public void setInsightScore(String insightScore) {
        this.insightScore = insightScore;
    }

    public String getConversionProbability() {
        return conversionProbability;
    }

    public void setConversionProbability(String conversionProbability) {
        this.conversionProbability = conversionProbability;
    }

    public String getEstimatedDealSize() {
        return estimatedDealSize;
    }

    public void setEstimatedDealSize(String estimatedDealSize) {
        this.estimatedDealSize = estimatedDealSize;
    }

    public String getCompleteContent() {
        return completeContent;
    }

    public void setCompleteContent(String completeContent) {
        this.completeContent = completeContent;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }
}
