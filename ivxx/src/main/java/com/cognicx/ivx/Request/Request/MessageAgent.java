package com.cognicx.ivx.Request.Request;

public class MessageAgent {
    private String skillset;
    private String campaignId;

    private String type;

    private String strategy;

    private String tenantId;

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getSkillset() {
        return skillset;
    }

    public void setSkillset(String skillset) {
        this.skillset = skillset;
    }

    public String getCampaignId() {
        return campaignId;
    }

    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }


    @Override
    public String toString() {
        return "MessageAgent{" +
                "skillset='" + skillset + '\'' +
                ", campaignId='" + campaignId + '\'' +
                ", type='" + type + '\'' +
                ", tenantId='" + tenantId + '\'' +
                '}';
    }
}
