package com.cognicx.ivx.Request.Request;

import com.cognicx.ivx.Request.UserClientRequest;

import java.math.BigInteger;
import java.util.List;

public class UserCenterRequest {
	
	private BigInteger inventoryCenterId;
	private String inventoryCenterName;
	private List<com.cognicx.ivx.Request.UserClientRequest> userClients;
	public BigInteger getInventoryCenterId() {
		return inventoryCenterId;
	}
	public void setInventoryCenterId(BigInteger inventoryCenterId) {
		this.inventoryCenterId = inventoryCenterId;
	}
	public String getInventoryCenterName() {
		return inventoryCenterName;
	}
	public void setInventoryCenterName(String inventoryCenterName) {
		this.inventoryCenterName = inventoryCenterName;
	}
	public List<com.cognicx.ivx.Request.UserClientRequest> getUserClients() {
		return userClients;
	}
	public void setUserClients(List<UserClientRequest> userClients) {
		this.userClients = userClients;
	}
	
}