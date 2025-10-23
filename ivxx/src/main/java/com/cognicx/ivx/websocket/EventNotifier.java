package com.cognicx.ivx.websocket;

public class EventNotifier {
	String message;
	String code;
	String tenantId;
    public String getTenantId() {
        return tenantId;
    }
    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }
	public String getMessage() {
		return message;
	}
	public void setMessage(String message) {
		this.message = message;
	}
	public String getCode() {
		return code;
	}
	public void setCode(String code) {
		this.code = code;
	}

	@Override
	public String toString() {
		return "EventNotifier{" +
				"message='" + message + '\'' +
				", code='" + code + '\'' +
				", tenantId='" + tenantId + '\'' +
				'}';
	}
}
