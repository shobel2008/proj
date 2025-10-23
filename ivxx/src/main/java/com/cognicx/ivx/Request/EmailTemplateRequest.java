package com.cognicx.ivx.Request;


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
	
	

}
