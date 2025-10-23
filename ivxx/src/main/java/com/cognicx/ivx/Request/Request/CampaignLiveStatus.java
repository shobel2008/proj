package com.cognicx.ivx.Request.Request;

import com.cognicx.ivx.Request.CampaignWeekDetRequest;

import java.util.List;

public class CampaignLiveStatus {

    private List<String> campaignList;
    private String campaignId;
    private String campaignName;

    private String campaignStatus;
    private String startDate;

    private String endDate;
    private String startTime;

    private String endTime;

    public List<String> getCampaignList() {
        return campaignList;
    }

    public void setCampaignList(List<String> campaignList) {
        this.campaignList = campaignList;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    private List<com.cognicx.ivx.Request.CampaignWeekDetRequest> weekDaysTime;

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

    public String getCampaignStatus() {
        return campaignStatus;
    }

    public void setCampaignStatus(String campaignStatus) {
        this.campaignStatus = campaignStatus;
    }

    public String getStartTime() {
        return startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }

    public List<com.cognicx.ivx.Request.CampaignWeekDetRequest> getWeekDaysTime() {
        return weekDaysTime;
    }

    public void setWeekDaysTime(List<CampaignWeekDetRequest> weekDaysTime) {
        this.weekDaysTime = weekDaysTime;
    }
}
