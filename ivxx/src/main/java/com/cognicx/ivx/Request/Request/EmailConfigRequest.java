package com.cognicx.ivx.Request.Request;


import com.cognicx.ivx.model.AuditFields;
import lombok.EqualsAndHashCode;

import java.util.Set;


@EqualsAndHashCode(callSuper = false)
public class EmailConfigRequest extends AuditFields {

	private String emailConfigId;

	private String emailid;

	private String skill;

	private Boolean isDefault;

	private Set<String> emailConfigIds;

	private String callBackUrl;

	public String getEmailConfigId() {
		return emailConfigId;
	}

	public void setEmailConfigId(String emailConfigId) {
		this.emailConfigId = emailConfigId;
	}

	public String getEmailid() {
		return emailid;
	}

	public void setEmailid(String emailid) {
		this.emailid = emailid;
	}

	public String getSkill() {
		return skill;
	}

	public void setSkill(String skill) {
		this.skill = skill;
	}

	public Boolean getDefault() {
		return isDefault;
	}

	public void setDefault(Boolean aDefault) {
		isDefault = aDefault;
	}

	public Set<String> getEmailConfigIds() {
		return emailConfigIds;
	}

	public void setEmailConfigIds(Set<String> emailConfigIds) {
		this.emailConfigIds = emailConfigIds;
	}

	public String getCallBackUrl() {
		return callBackUrl;
	}

	public void setCallBackUrl(String callBackUrl) {
		this.callBackUrl = callBackUrl;
	}
}
