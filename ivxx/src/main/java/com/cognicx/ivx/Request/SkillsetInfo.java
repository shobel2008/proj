package com.cognicx.ivx.Request;

import lombok.Data;
import lombok.ToString;


public class SkillsetInfo {
	 private String skillset;
	    private String strategy;

	    private String didNumber;
	    private String TenantId;

	public String getSkillset() {
		return skillset;
	}

	public void setSkillset(String skillset) {
		this.skillset = skillset;
	}

	public String getStrategy() {
		return strategy;
	}

	public void setStrategy(String strategy) {
		this.strategy = strategy;
	}

	public String getDidNumber() {
		return didNumber;
	}

	public void setDidNumber(String didNumber) {
		this.didNumber = didNumber;
	}

	public String getTenantId() {
		return TenantId;
	}

	public void setTenantId(String tenantId) {
		TenantId = tenantId;
	}

	@Override
	public String toString() {
		return "SkillsetInfo{" +
				"skillset='" + skillset + '\'' +
				", strategy='" + strategy + '\'' +
				", didNumber='" + didNumber + '\'' +
				", TenantId='" + TenantId + '\'' +
				'}';
	}
}
