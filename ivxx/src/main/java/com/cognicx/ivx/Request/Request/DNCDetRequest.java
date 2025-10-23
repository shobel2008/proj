package com.cognicx.ivx.Request.Request;

import java.util.List;

public class DNCDetRequest {
    private String DNCID;
    private String DncName;
    private String description;
    private String tenantId;
    private List<String> contactNumbers;

    public List<String> getContactNumbers() {
        return contactNumbers;
    }

    public void setContactNumbers(List<String> contactNumbers) {
        this.contactNumbers = contactNumbers;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getDncName() {
        return DncName;
    }

    public void setDncName(String dncName) {
        DncName = dncName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDNCID() {
        return DNCID;
    }

    public void setDNCID(String dNCID) {
        DNCID = dNCID;
    }

    @Override
    public String toString() {
        return "DNSDetRequest [DNCID=" + DNCID + ", DncName=" + DncName + ", description=" + description + "]";
    }


}