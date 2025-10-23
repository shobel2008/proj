package com.cognicx.ivx.service;

public interface SMSAPIIntegration {

	public String sendSMS(String phoneNumber, String language,String actionId);
	
}
