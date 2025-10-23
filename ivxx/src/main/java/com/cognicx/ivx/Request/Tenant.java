package com.cognicx.ivx.Request;

public class Tenant {
    private String tenantId;
    private String timeZone;

    private String tenantName;

    private String progressiveDialplan;

    private String predictiveDialplan;

    private String sipTruck;

    private String truckType;

    private String queueMusicFileName;

    private String welcomeMusicFileName;

    private String welcomeMusic;

    private String outerCallerId;

    public Tenant(String tenantId, String timeZone,String tenantName) {
        this.tenantId = tenantId;
        this.timeZone = timeZone;
        this.tenantName = tenantName;
    }

    public Tenant(String tenantId, String timeZone, String tenantName, String progressiveDialplan, String predictiveDialplan, String sipTruck, String truckType, String queueMusicFileName, String welcomeMusicFileName, String welcomeMusic, String outerCallerId) {
        this.tenantId = tenantId;
        this.timeZone = timeZone;
        this.tenantName = tenantName;
        this.progressiveDialplan = progressiveDialplan;
        this.predictiveDialplan = predictiveDialplan;
        this.sipTruck = sipTruck;
        this.truckType = truckType;
        this.queueMusicFileName = queueMusicFileName;
        this.welcomeMusicFileName = welcomeMusicFileName;
        this.welcomeMusic = welcomeMusic;
        this.outerCallerId = outerCallerId;
    }

    public String getOuterCallerId() {
        return outerCallerId;
    }

    public void setOuterCallerId(String outerCallerId) {
        this.outerCallerId = outerCallerId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public String getTenantName() {
        return tenantName;
    }

    public void setTenantName(String tenantName) {
        this.tenantName = tenantName;
    }


    public String getProgressiveDialplan() {
        return progressiveDialplan;
    }

    public void setProgressiveDialplan(String progressiveDialplan) {
        this.progressiveDialplan = progressiveDialplan;
    }

    public String getPredictiveDialplan() {
        return predictiveDialplan;
    }

    public void setPredictiveDialplan(String predictiveDialplan) {
        this.predictiveDialplan = predictiveDialplan;
    }

    public String getSipTruck() {
        return sipTruck;
    }

    public void setSipTruck(String sipTruck) {
        this.sipTruck = sipTruck;
    }

    public String getTruckType() {
        return truckType;
    }

    public void setTruckType(String truckType) {
        this.truckType = truckType;
    }

    public String getQueueMusicFileName() {
        return queueMusicFileName;
    }

    public void setQueueMusicFileName(String queueMusicFileName) {
        this.queueMusicFileName = queueMusicFileName;
    }

    public String getWelcomeMusicFileName() {
        return welcomeMusicFileName;
    }

    public void setWelcomeMusicFileName(String welcomeMusicFileName) {
        this.welcomeMusicFileName = welcomeMusicFileName;
    }

    public String getWelcomeMusic() {
        return welcomeMusic;
    }

    public void setWelcomeMusic(String welcomeMusic) {
        this.welcomeMusic = welcomeMusic;
    }

    @Override
    public String toString() {
        return "Tenant{" +
                "tenantId='" + tenantId + '\'' +
                ", timeZone='" + timeZone + '\'' +
                ", tenantName='" + tenantName + '\'' +
                ", progressiveDialplan='" + progressiveDialplan + '\'' +
                ", predictiveDialplan='" + predictiveDialplan + '\'' +
                ", sipTruck='" + sipTruck + '\'' +
                ", truckType='" + truckType + '\'' +
                ", queueMusicFileName='" + queueMusicFileName + '\'' +
                ", welcomeMusicFileName='" + welcomeMusicFileName + '\'' +
                ", welcomeMusic='" + welcomeMusic + '\'' +
                ", outerCallerId='" + outerCallerId + '\'' +
                '}';
    }
}
