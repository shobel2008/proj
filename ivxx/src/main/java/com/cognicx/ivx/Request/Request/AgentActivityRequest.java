package com.cognicx.ivx.Request.Request;


import java.sql.Timestamp;


public class AgentActivityRequest {
    private String id;
    private String actionId;
    private String agentId;
    private String dins;
    private String callStatus;
    private String activity;
    private String direction;
    private Timestamp date;
    private String startTime;
    private String endTime;
    private String pbxExt;

    private String tenantId;

    private String calluniqueid;

    public String getCalluniqueid() {
        return calluniqueid;
    }

    public void setCalluniqueid(String calluniqueid) {
        this.calluniqueid = calluniqueid;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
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

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getDins() {
        return dins;
    }

    public void setDins(String dins) {
        this.dins = dins;
    }

    public String getCallStatus() {
        return callStatus;
    }

    public void setCallStatus(String callStatus) {
        this.callStatus = callStatus;
    }

    public String getActivity() {
        return activity;
    }

    public void setActivity(String activity) {
        this.activity = activity;
    }

    public String getDirection() {
        return direction;
    }

    public void setDirection(String direction) {
        this.direction = direction;
    }

    public Timestamp getDate() {
        return date;
    }

    public void setDate(Timestamp date) {
        this.date = date;
    }
}
