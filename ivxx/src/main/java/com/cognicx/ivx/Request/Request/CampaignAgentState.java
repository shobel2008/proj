package com.cognicx.ivx.Request.Request;

public class CampaignAgentState {
    private String campaignId;
    private String campaignName;

    private String skillsetName;

    private String queueId;

    private String acwSec;

    public String getCampaignId() {
        return campaignId;
    }

    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }
}
