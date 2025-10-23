package com.cognicx.ivx.response;

public class FeatureResponse {
    private String tenantId;
    private String tenantName;
    private String expireDate;
    private int noOflines;
    private int noOfUsers;
    private int conCurrency;
    private boolean macAddress;
    private boolean crmIntegration;
    private boolean ctiIntegration;
    private boolean sipGateway;
    private boolean smsGateway;
    private boolean reports;
    private boolean voiceMail;
    private boolean callRecording;
    private boolean agentDesktop;
    private boolean agentPopup;
    private boolean emailGateway;
    private boolean ttsEngine;
    private boolean multiTimeZone;
    private boolean multiLevelIvr;
    private boolean dashboard;
    private boolean voice;
    private boolean sms;
    private boolean email;
    private boolean whatsapp;
    private boolean webchat;
    private boolean socialmedia;
    private boolean manual;
    private boolean preview;
    private boolean predictive;
    private boolean progressive;
    private boolean robo;
    private String timeZone;

    private String progressiveDialplan;

    private String predictiveDialplan;

    private String sipTruck;

    private String truckType;

    private String queueMusicFileName;

    private String welcomeMusicFileName;

    private String welcomeMusic;

    private String outerCallerId;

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

    public String getTimeZone() {
		return timeZone;
	}
	public void setTimeZone(String timeZone) {
		this.timeZone = timeZone;
	}
	public boolean getMacAddress() {
        return macAddress;
    }
    public void setMacAddress(boolean macAddress) {
        this.macAddress = macAddress;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getExpireDate() {
        return expireDate;
    }

    public void setExpireDate(String expireDate) {
        this.expireDate = expireDate;
    }

    public int getNoOflines() {
        return noOflines;
    }

    public void setNoOflines(int noOflines) {
        this.noOflines = noOflines;
    }

    public int getNoOfUsers() {
        return noOfUsers;
    }

    public void setNoOfUsers(int noOfUsers) {
        this.noOfUsers = noOfUsers;
    }

    public int getConCurrency() {
        return conCurrency;
    }

    public void setConCurrency(int conCurrency) {
        this.conCurrency = conCurrency;
    }

    public boolean isCrmIntegration() {
        return crmIntegration;
    }

    public void setCrmIntegration(boolean crmIntegration) {
        this.crmIntegration = crmIntegration;
    }

    public boolean isCtiIntegration() {
        return ctiIntegration;
    }

    public void setCtiIntegration(boolean ctiIntegration) {
        this.ctiIntegration = ctiIntegration;
    }

    public boolean isSipGateway() {
        return sipGateway;
    }

    public void setSipGateway(boolean sipGateway) {
        this.sipGateway = sipGateway;
    }

    public boolean isSmsGateway() {
        return smsGateway;
    }

    public void setSmsGateway(boolean smsGateway) {
        this.smsGateway = smsGateway;
    }

    public boolean isReports() {
        return reports;
    }

    public void setReports(boolean reports) {
        this.reports = reports;
    }

    public boolean isVoiceMail() {
        return voiceMail;
    }

    public void setVoiceMail(boolean voiceMail) {
        this.voiceMail = voiceMail;
    }

    public boolean isCallRecording() {
        return callRecording;
    }

    public void setCallRecording(boolean callRecording) {
        this.callRecording = callRecording;
    }

    public boolean isAgentDesktop() {
        return agentDesktop;
    }

    public void setAgentDesktop(boolean agentDesktop) {
        this.agentDesktop = agentDesktop;
    }

    public boolean isAgentPopup() {
        return agentPopup;
    }

    public void setAgentPopup(boolean agentPopup) {
        this.agentPopup = agentPopup;
    }

    public boolean isEmailGateway() {
        return emailGateway;
    }

    public void setEmailGateway(boolean emailGateway) {
        this.emailGateway = emailGateway;
    }

    public boolean isTtsEngine() {
        return ttsEngine;
    }

    public void setTtsEngine(boolean ttsEngine) {
        this.ttsEngine = ttsEngine;
    }

    public boolean isMultiTimeZone() {
        return multiTimeZone;
    }

    public void setMultiTimeZone(boolean multiTimeZone) {
        this.multiTimeZone = multiTimeZone;
    }

    public boolean isMultiLevelIvr() {
        return multiLevelIvr;
    }

    public void setMultiLevelIvr(boolean multiLevelIvr) {
        this.multiLevelIvr = multiLevelIvr;
    }

    public boolean isDashboard() {
        return dashboard;
    }

    public void setDashboard(boolean dashboard) {
        this.dashboard = dashboard;
    }

    public boolean isVoice() {
        return voice;
    }

    public void setVoice(boolean voice) {
        this.voice = voice;
    }

    public boolean isSms() {
        return sms;
    }

    public void setSms(boolean sms) {
        this.sms = sms;
    }

    public boolean isEmail() {
        return email;
    }

    public void setEmail(boolean email) {
        this.email = email;
    }

    public boolean isWhatsapp() {
        return whatsapp;
    }

    public void setWhatsapp(boolean whatsapp) {
        this.whatsapp = whatsapp;
    }

    public boolean isWebchat() {
        return webchat;
    }

    public void setWebchat(boolean webchat) {
        this.webchat = webchat;
    }

    public boolean isSocialmedia() {
        return socialmedia;
    }

    public void setSocialmedia(boolean socialmedia) {
        this.socialmedia = socialmedia;
    }

    public boolean isManual() {
        return manual;
    }

    public void setManual(boolean manual) {
        this.manual = manual;
    }

    public boolean isPreview() {
        return preview;
    }

    public void setPreview(boolean preview) {
        this.preview = preview;
    }

    public boolean isPredictive() {
        return predictive;
    }

    public void setPredictive(boolean predictive) {
        this.predictive = predictive;
    }

    public boolean isProgressive() {
        return progressive;
    }

    public void setProgressive(boolean progressive) {
        this.progressive = progressive;
    }

    public boolean isRobo() {
        return robo;
    }

    public void setRobo(boolean robo) {
        this.robo = robo;
    }

    public String getTenantName() {
        return tenantName;
    }

    public void setTenantName(String tenantName) {
        this.tenantName = tenantName;
    }

    public boolean isMacAddress() {
        return macAddress;
    }

    public String getOuterCallerId() {
        return outerCallerId;
    }

    public void setOuterCallerId(String outerCallerId) {
        this.outerCallerId = outerCallerId;
    }

    @Override
    public String toString() {
        return "FeatureResponse{" +
                "tenantId='" + tenantId + '\'' +
                ", tenantName='" + tenantName + '\'' +
                ", expireDate='" + expireDate + '\'' +
                ", noOflines=" + noOflines +
                ", noOfUsers=" + noOfUsers +
                ", conCurrency=" + conCurrency +
                ", macAddress=" + macAddress +
                ", crmIntegration=" + crmIntegration +
                ", ctiIntegration=" + ctiIntegration +
                ", sipGateway=" + sipGateway +
                ", smsGateway=" + smsGateway +
                ", reports=" + reports +
                ", voiceMail=" + voiceMail +
                ", callRecording=" + callRecording +
                ", agentDesktop=" + agentDesktop +
                ", agentPopup=" + agentPopup +
                ", emailGateway=" + emailGateway +
                ", ttsEngine=" + ttsEngine +
                ", multiTimeZone=" + multiTimeZone +
                ", multiLevelIvr=" + multiLevelIvr +
                ", dashboard=" + dashboard +
                ", voice=" + voice +
                ", sms=" + sms +
                ", email=" + email +
                ", whatsapp=" + whatsapp +
                ", webchat=" + webchat +
                ", socialmedia=" + socialmedia +
                ", manual=" + manual +
                ", preview=" + preview +
                ", predictive=" + predictive +
                ", progressive=" + progressive +
                ", robo=" + robo +
                ", timeZone='" + timeZone + '\'' +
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
