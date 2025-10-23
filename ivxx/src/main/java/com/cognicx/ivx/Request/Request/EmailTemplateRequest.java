package com.cognicx.ivx.Request.Request;


import com.cognicx.ivx.model.AuditFields;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * @author Nandhini
 *
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class EmailTemplateRequest extends AuditFields implements Serializable {

	private static final long serialVersionUID = 1L;

	private String emailTemplateId;

	private String emailTemplateName;

	private String emailTemplateValue;

	private Boolean enabled;

	public String getEmailTemplateId() {
		return emailTemplateId;
	}

	public void setEmailTemplateId(String emailTemplateId) {
		this.emailTemplateId = emailTemplateId;
	}

	public String getEmailTemplateName() {
		return emailTemplateName;
	}

	public void setEmailTemplateName(String emailTemplateName) {
		this.emailTemplateName = emailTemplateName;
	}

	public String getEmailTemplateValue() {
		return emailTemplateValue;
	}

	public void setEmailTemplateValue(String emailTemplateValue) {
		this.emailTemplateValue = emailTemplateValue;
	}

	public Boolean getEnabled() {
		return enabled;
	}

	public void setEnabled(Boolean enabled) {
		this.enabled = enabled;
	}
}
