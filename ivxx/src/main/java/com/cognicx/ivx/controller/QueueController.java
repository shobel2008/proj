package com.cognicx.ivx.controller;

import java.io.IOException;
import java.text.ParseException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.AsteriskService;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;

@RestController
@CrossOrigin
@RequestMapping("/queue")
public class QueueController {
	
	 private static final Logger logger = LogManager.getLogger(QueueController.class);
	
	@Autowired
	AsteriskService asteriskService;
	
	 @GetMapping("/getQueueSLA")
	    public ResponseEntity<GenericResponse> getQueueSLA(@RequestParam String queueID)
	            throws ParseException, JsonParseException, JsonMappingException, IOException {
	        return asteriskService.getQueueSLA(queueID);
	    }

	@GetMapping("/getSupervisorRTSocktData")
	public  ResponseEntity<GenericResponse> getRTSocketData()
			throws ParseException, JsonParseException, JsonMappingException, IOException
	{
		return asteriskService.getSupervisorRTData();
	}
}
