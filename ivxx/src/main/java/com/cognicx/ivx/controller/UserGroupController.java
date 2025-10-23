package com.cognicx.ivx.controller;

import java.io.IOException;

import java.text.ParseException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.cognicx.ivx.Request.UsergroupDetRequest;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.UsergroupService;
import com.cognicx.ivx.service.impl.UsergroupServiceImpl;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;

@RestController
@CrossOrigin
@RequestMapping("/usergroup")
public class UserGroupController {
	@Autowired
	UsergroupService usergroupService;
	private static final Logger logger = LogManager.getLogger(UsergroupServiceImpl.class);

	@GetMapping("/getusergroupDetail")
	public ResponseEntity<GenericResponse> getUsergroupDetail()
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		logger.info("Invoking Get User Details");
		return usergroupService.getUsergroupDetail();
	}
	
	@PostMapping("/updateUsergroup")
	public ResponseEntity<GenericResponse> updateUsergroup(@RequestBody UsergroupDetRequest usergroupDetRequest)
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		logger.info("Updating usergroup Detail");
		return usergroupService.updateUsergroup(usergroupDetRequest);
	}
	
	@PostMapping("/createUsergroup")
	public ResponseEntity<GenericResponse> createUsergroup(@RequestBody UsergroupDetRequest usergroupDetRequest)
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		return usergroupService.createUsergroup(usergroupDetRequest);
	}

	@GetMapping("/getUserGroupbyType")
	public ResponseEntity<GenericResponse> getUserGroupbyType(@RequestParam String type)
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		return usergroupService.getUserGroupbyType(type);
	}

	@PostMapping("/validateUserGroup")
	public ResponseEntity<GenericResponse> validateUserGroup(@RequestBody UsergroupDetRequest usergroupDetRequest)
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		return usergroupService.validateUserGroup(usergroupDetRequest);
	}
}
