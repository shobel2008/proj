package com.cognicx.ivx.service;

public interface OtpService {
	public int generateOTP(String key);
	public int getOtp(String key);
	public void clearOTP(String key);
}
