package com.cognicx.ivx.Request.Request;

public class AgentRedis {
    private String agentName;
    private String pbxExt;

    private String agentStatus;

    private String isAvailable;

    private String lastLoggedIn;

    private String lastLoggedOut;
    private String lastUpdated;

    private String tenantId;
    private String totalCallfromLogin;

    private String totalCalltoday;

    private String updatedTime;

    public String getUpdatedTime() {
        return updatedTime;
    }

    public void setUpdatedTime(String updatedTime) {
        this.updatedTime = updatedTime;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getAgentStatus() {
        return agentStatus;
    }

    public void setAgentStatus(String agentStatus) {
        this.agentStatus = agentStatus;
    }

    public String getIsAvailable() {
        return isAvailable;
    }

    public void setIsAvailable(String isAvailable) {
        this.isAvailable = isAvailable;
    }

    public String getLastLoggedIn() {
        return lastLoggedIn;
    }

    public void setLastLoggedIn(String lastLoggedIn) {
        this.lastLoggedIn = lastLoggedIn;
    }

    public String getLastLoggedOut() {
        return lastLoggedOut;
    }

    public void setLastLoggedOut(String lastLoggedOut) {
        this.lastLoggedOut = lastLoggedOut;
    }

    public String getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(String lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getTotalCallfromLogin() {
        return totalCallfromLogin;
    }

    public void setTotalCallfromLogin(String totalCallfromLogin) {
        this.totalCallfromLogin = totalCallfromLogin;
    }

    public String getTotalCalltoday() {
        return totalCalltoday;
    }

    public void setTotalCalltoday(String totalCalltoday) {
        this.totalCalltoday = totalCalltoday;
    }
}
