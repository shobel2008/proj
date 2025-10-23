package com.cognicx.ivx.controller;

import java.io.IOException;
import java.text.ParseException;
import java.util.Arrays;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.cognicx.ivx.Request.SkillsetRequest;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.SkillSetService;
import com.cognicx.ivx.service.impl.SkillSetServiceImpl;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;

@RestController
@CrossOrigin
@RequestMapping("/skillset")
public class SkillsetController {

	@Autowired
	SkillSetService skillsetService;
	
	private static final Logger logger = LogManager.getLogger(SkillSetServiceImpl.class);
	
	@PostMapping("/createSkillset")
	public ResponseEntity<GenericResponse> createSkillset(@RequestBody SkillsetRequest skillsetRequest)
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		return skillsetService.createSkillset(skillsetRequest);
	}

	@GetMapping("/getSkillsetName")
	public ResponseEntity<GenericResponse> getSkillsetName()
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		logger.info("Invoking Get skillset names");
		return skillsetService.getSkillsetName();
	}

	@PostMapping("/validateSkillsetName")
	public ResponseEntity<GenericResponse> validateSkillsetName(@RequestBody SkillsetRequest skillsetRequest)
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		return skillsetService.validateSkillsetName(skillsetRequest);
	}


	@GetMapping("/getSkillsetDetail")
	public ResponseEntity<GenericResponse> getSkillsetDetail()
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		logger.info("Invoking Get skillset Detail");
		return skillsetService.getSkillsetDetail();
	}

	@PostMapping("/updateSkillset")
	public ResponseEntity<GenericResponse> updateSkillset(@RequestBody SkillsetRequest skillsetRequest)
			throws ParseException, JsonParseException, JsonMappingException, IOException {
		logger.info("Updating Skillset Detail");
		return skillsetService.updateSkillset(skillsetRequest);
	}

	@PostMapping("/validateVDNQueueId")
	public ResponseEntity<GenericResponse> validateVDNQueueId(@RequestBody SkillsetRequest skillsetRequest) {
		logger.info("validate VDNQueueId API");
		return skillsetService.validateVDNQueueId(skillsetRequest);
	}


	@GetMapping("/get-strategies")
	public ResponseEntity<GenericResponse> getRingStrategies(HttpServletRequest request) {
		List<String> strategies = Arrays.asList(
				"ringall",
				"leastrecent",
				"fewestcalls",
				"random",
				"rrmemory",
				"linear",
				"wrandom",
				"rrordered"
		);

		GenericResponse response = new GenericResponse();
		response.setStatus(200);
		response.setValue(strategies);
		response.setMessage("Ring strategies fetched successfully.");
		response.setError(null);
		response.setPath(request.getRequestURI());

		return ResponseEntity.ok(response);
	}
}
