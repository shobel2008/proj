package com.cognicx.ivx.model;

public class SkillSetDetail {

    private String id;

    private String skillsetId;

    private String skillSetName;

    private String proficiency;

    private String queueId;

    private String forceACWSec;
    private String tenantId;
    private String forceAnswerSec;
    private String noAnswer;


    private String rabbitQueueName;

    private String campaignId;

    private String strategy;
    private String weight;

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public String getWeight() {
        return weight;
    }

    public void setWeight(String weight) {
        this.weight = weight;
    }

    public String getRabbitQueueName() {
        return rabbitQueueName;
    }

    public void setRabbitQueueName(String rabbitQueueName) {
        this.rabbitQueueName = rabbitQueueName;
    }

    public String getSkillsetId() {
        return skillsetId;
    }

    public void setSkillsetId(String skillsetId) {
        this.skillsetId = skillsetId;
    }

    public String getCampaignId() {
        return campaignId;
    }

    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }

    public String getForceAnswerSec() {
        return forceAnswerSec;
    }

    public void setForceAnswerSec(String forceAnswerSec) {
        this.forceAnswerSec = forceAnswerSec;
    }

    public String getNoAnswer() {
        return noAnswer;
    }

    public void setNoAnswer(String noAnswer) {
        this.noAnswer = noAnswer;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }


    public String getForceACWSec() {
        return forceACWSec;
    }

    public void setForceACWSec(String forceACWSec) {
        this.forceACWSec = forceACWSec;
    }

    public String getQueueId() {
        return queueId;
    }

    public void setQueueId(String queueId) {
        this.queueId = queueId;
    }

    public String getSkillSetName() {
        return skillSetName;
    }

    public void setSkillSetName(String skillSetName) {
        this.skillSetName = skillSetName;
    }

    public String getProficiency() {
        return proficiency;
    }

    public void setProficiency(String proficiency) {
        this.proficiency = proficiency;
    }


    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }


    @Override
    public String toString() {
        return "SkillSetDetail{" +
                "id='" + id + '\'' +
                ", skillsetId='" + skillsetId + '\'' +
                ", skillSetName='" + skillSetName + '\'' +
                ", proficiency='" + proficiency + '\'' +
                ", queueId='" + queueId + '\'' +
                ", forceACWSec='" + forceACWSec + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", forceAnswerSec='" + forceAnswerSec + '\'' +
                ", noAnswer='" + noAnswer + '\'' +
                ", rabbitQueueName='" + rabbitQueueName + '\'' +
                ", campaignId='" + campaignId + '\'' +
                ", strategy='" + strategy + '\'' +
                ", weight='" + weight + '\'' +
                '}';
    }
}
