package com.cognicx.ivx.response;

import java.time.LocalDateTime;


public class QueueEvent {
    private String skillset; //SKILLSET NAME
    private LocalDateTime queueEnterTime; //Date and time as heder as Queue Enter Time
    private LocalDateTime callDisconnect; // Customer disconnect Time
    private String durationSeconds; // Duration in queue
    private String customerPhone; // Customer No

    private String tenantId;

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

    public LocalDateTime getQueueEnterTime() {
        return queueEnterTime;
    }

    public void setQueueEnterTime(LocalDateTime queueEnterTime) {
        this.queueEnterTime = queueEnterTime;
    }

    public LocalDateTime getCallDisconnect() {
        return callDisconnect;
    }

    public void setCallDisconnect(LocalDateTime callDisconnect) {
        this.callDisconnect = callDisconnect;
    }

    public String getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(String durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    @Override
    public String toString() {
        return "QueueEvent{" +
                "skillset='" + skillset + '\'' +
                ", queueEnterTime=" + queueEnterTime +
                ", callDisconnect=" + callDisconnect +
                ", durationSeconds='" + durationSeconds + '\'' +
                ", customerPhone='" + customerPhone + '\'' +
                '}';
    }
}
