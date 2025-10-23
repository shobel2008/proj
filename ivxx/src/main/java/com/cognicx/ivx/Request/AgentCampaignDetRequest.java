package com.cognicx.ivx.Request;

public class AgentCampaignDetRequest {
    private String campaignId;

    private String campaignName;

    private String vdnQueueId;

    private String ACWSec;

    private String disId;

    private String tenantId;

    private String queueName;

    private String forceAnswerSec;

    private String noAnswer;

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

    public String getQueueName() {
        return queueName;
    }

    public void setQueueName(String queueName) {
        this.queueName = queueName;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }


    public String getDisId() {
        return disId;
    }

    public void setDisId(String disId) {
        this.disId = disId;
    }


    public String getACWSec() {
        return ACWSec;
    }

    public void setACWSec(String ACWSec) {
        this.ACWSec = ACWSec;
    }

    public String getCampaignId() {
        return campaignId;
    }

    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }

    public String getCampaignName() {
        return campaignName;
    }

    public void setCampaignName(String campaignName) {
        this.campaignName = campaignName;
    }

    public String getVdnQueueId() {
        return vdnQueueId;
    }

    public void setVdnQueueId(String vdnQueueId) {
        this.vdnQueueId = vdnQueueId;
    }

    @Override
    public String toString() {
        return "AgentCampaignDetRequest{" +
                "campaignId='" + campaignId + '\'' +
                ", campaignName='" + campaignName + '\'' +
                ", vdnQueueId='" + vdnQueueId + '\'' +
                ", ACWSec='" + ACWSec + '\'' +
                ", disId='" + disId + '\'' +
                ", tenantId='" + tenantId + '\'' +
                ", queueName='" + queueName + '\'' +
                ", forceAnswerSec='" + forceAnswerSec + '\'' +
                ", noAnswer='" + noAnswer + '\'' +
                '}';
    }
}
