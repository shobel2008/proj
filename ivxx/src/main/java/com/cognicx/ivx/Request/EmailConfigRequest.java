package com.cognicx.ivx.Request;


import com.cognicx.ivx.model.AuditFields;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Set;

@Data
@EqualsAndHashCode(callSuper = false)
public class EmailConfigRequest extends AuditFields {

	private String emailConfigId;

	private String emailid;

	private String skill;

	private Boolean isDefault;

	private Set<String> emailConfigIds;

	private String callBackUrl;
}
