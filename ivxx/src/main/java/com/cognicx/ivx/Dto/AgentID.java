package com.cognicx.ivx.Dto;

public class AgentID {
    private String queueId;

    private String actionId;

    private String skillsetName;

    private String type;

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSkillsetName() {
        return skillsetName;
    }

    public void setSkillsetName(String skillsetName) {
        this.skillsetName = skillsetName;
    }

    public AgentID() {
    }

    public AgentID(String queueId, String actionId) {
    }

    public String getQueueId() {
        return queueId;
    }

    public void setQueueId(String queueId) {
        this.queueId = queueId;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }


    @Override
    public String toString() {
        return "AgentID{" +
                "queueId='" + queueId + '\'' +
                ", actionId='" + actionId + '\'' +
                ", skillsetName='" + skillsetName + '\'' +
                ", type='" + type + '\'' +
                '}';
    }
}
