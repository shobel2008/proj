package com.cognicx.ivx.Request.Request;


public class NotReadyRequest {

    private String notReadyCodeId;
    private String notReadyCodeDescription;
    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getNotReadyCodeId() {
        return notReadyCodeId;
    }

    public void setNotReadyCodeId(String notReadyCodeId) {
        this.notReadyCodeId = notReadyCodeId;
    }

    public String getNotReadyCodeDescription() {
        return notReadyCodeDescription;
    }

    public void setNotReadyCodeDescription(String notReadyCodeDescription) {
        this.notReadyCodeDescription = notReadyCodeDescription;
    }
}
