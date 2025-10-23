package com.cognicx.ivx.websocket;

public class NotificationEvent {
    private String uuid;

    private String loginId;

    private String message;

    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    private String time;
    public String getTime() {
        return time;
    }
    public void setTime(String time) {
        this.time = time;
    }

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public String getLoginId() {
        return loginId;
    }

    public void setLoginId(String loginId) {
        this.loginId = loginId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }


    @Override
    public String toString() {
        return "NotificationEvent{" +
                "id='" + uuid + '\'' +
                ", loginId='" + loginId + '\'' +
                ", message='" + message + '\'' +
                '}';
    }
}
