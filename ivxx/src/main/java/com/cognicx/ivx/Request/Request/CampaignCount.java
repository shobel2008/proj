package com.cognicx.ivx.Request.Request;

import java.util.ArrayList;
import java.util.List;

public class CampaignCount {

    private String campaignId;

    private String tenantId;


    private String agentId;
    private int contactCount;
    private List<String> contactList = new ArrayList<>();

    public List<String> getContactList() {
        return contactList;
    }

    public void setContactList(List<String> contactList) {
        this.contactList = contactList;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public int getContactCount() {
        return contactCount;
    }

    public void addContact(String contact) {
        this.contactList.add(contact);
        this.contactCount++;
    }

    public void removeContact(String contact) {
        if (this.contactList.remove(contact)) {
            this.contactCount--;
        }
    }

    public boolean isContactCountZero() {
        return this.contactCount == 0;
    }



    public String getCampaignId() {
        return campaignId;
    }

    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public void setContactCount(int contactCount) {
        this.contactCount = contactCount;
    }
}
