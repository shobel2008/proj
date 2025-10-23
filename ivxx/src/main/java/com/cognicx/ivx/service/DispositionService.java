package com.cognicx.ivx.service;

import org.springframework.http.ResponseEntity;

import com.cognicx.ivx.Request.DispositionDetRequest;
import com.cognicx.ivx.response.GenericResponse;

public interface DispositionService {
	ResponseEntity<GenericResponse> getDispositionDetail();
	
	
	ResponseEntity<GenericResponse> createDisposition(DispositionDetRequest dispostionDetRequest);
	ResponseEntity<GenericResponse> updateDisposition(DispositionDetRequest dispostionDetRequest);

	ResponseEntity<GenericResponse> validateDisposition(DispositionDetRequest dispositionDetRequest);
}
