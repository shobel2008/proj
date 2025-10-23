package com.cognicx.ivx.Request.Request;


import jakarta.validation.constraints.NotEmpty;

public class GetEmployeeIdsRequest {
	
	@NotEmpty
	private String rolesName;
	private String tenantId;

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}

	public String getRolesName() {
		return rolesName;
	}

	public void setRolesName(String rolesName) {
		this.rolesName = rolesName;
	}

	
}
