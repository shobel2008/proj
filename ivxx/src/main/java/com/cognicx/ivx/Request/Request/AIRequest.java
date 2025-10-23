package com.cognicx.ivx.Request.Request;

public class AIRequest {

    private String id;
    private String actionId;
    private String callUuid;
    private String interactionId;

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

    @Override
    public String toString() {
        return "AIRequest{" +
                "id='" + id + '\'' +
                ", actionId='" + actionId + '\'' +
                ", callUuid='" + callUuid + '\'' +
                ", interactionId='" + interactionId + '\'' +
                '}';
    }
}
