package com.cognicx.ivx.Request.Request;

public class AgentDetail {

	private String firstName;
	private String LastName;
	private String userId;

	private String pbxExt;
	private String tenantId;

	public String getPbxExt() {
		return pbxExt;
	}

	public void setPbxExt(String pbxExt) {
		this.pbxExt = pbxExt;
	}

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}


	public String getFirstName() {
		return firstName;
	}
	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}
	public String getLastName() {
		return LastName;
	}
	public void setLastName(String lastName) {
		LastName = lastName;
	}
	public String getUserId() {
		return userId;
	}
	public void setUserId(String userId) {
		this.userId = userId;
	}
	
	
}
