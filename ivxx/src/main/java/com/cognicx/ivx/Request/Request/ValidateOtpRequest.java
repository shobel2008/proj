package com.cognicx.ivx.Request.Request;


import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public class ValidateOtpRequest {
	
	@NotNull
	@Min(6)
	@Min(6)
	private Integer otpNumber;
	@NotEmpty
	private String employeeId;

	private String tenantId;

	public String getTenantId() {
		return tenantId;
	}

	public void setTenantId(String tenantId) {
		this.tenantId = tenantId;
	}


	public Integer getOtpNumber() {
		return otpNumber;
	}
	public void setOtpNumber(Integer otpNumber) {
		this.otpNumber = otpNumber;
	}
	public String getEmployeeId() {
		return employeeId;
	}
	public void setEmployeeId(String employeeId) {
		this.employeeId = employeeId;
	}
	
}
