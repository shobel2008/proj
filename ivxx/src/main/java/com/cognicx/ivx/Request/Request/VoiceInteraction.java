package com.cognicx.ivx.Request.Request;

public class VoiceInteraction {
    private String id;
    private String actionId;
    private String callUuid;
    private String interactionId;
    private String recAddDate;
    private String conversation;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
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

    public String getConversation() {
        return conversation;
    }

    public void setConversation(String conversation) {
        this.conversation = conversation;
    }

    @Override
    public String toString() {
        return "VoiceInteraction{" +
                "id='" + id + '\'' +
                ", actionId='" + actionId + '\'' +
                ", callUuid='" + callUuid + '\'' +
                ", interactionId='" + interactionId + '\'' +
                ", recAddDate='" + recAddDate + '\'' +
                ", conversation='" + conversation + '\'' +
                '}';
    }
}
