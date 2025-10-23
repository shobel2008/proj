package com.cognicx.ivx.service;

import java.util.List;

import org.springframework.http.ResponseEntity;

import com.cognicx.ivx.Request.SkillsetRequest;
import com.cognicx.ivx.response.GenericResponse;

public interface SkillSetService {
	ResponseEntity<GenericResponse> createSkillset(SkillsetRequest skillSetRequest);

	ResponseEntity<GenericResponse> getSkillsetDetail();

	ResponseEntity<GenericResponse> updateSkillset(SkillsetRequest skillSetRequest);
	List<SkillsetRequest> getSkillsetDetList();

	ResponseEntity<GenericResponse> validateVDNQueueId(SkillsetRequest skillsetRequest);

    ResponseEntity<GenericResponse> getSkillsetName();

	ResponseEntity<GenericResponse> validateSkillsetName(SkillsetRequest skillsetRequest);
}
