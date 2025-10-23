package com.cognicx.ivx.Request.Request;


import jakarta.validation.constraints.NotEmpty;

public class AuthenticateRequest {
	
	@NotEmpty
	private String token;

	public String getToken() {
		return token;
	}

	public void setToken(String token) {
		this.token = token;
	}
	
	
}
