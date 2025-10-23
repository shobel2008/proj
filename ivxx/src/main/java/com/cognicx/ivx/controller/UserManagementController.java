package com.cognicx.ivx.controller;

import java.io.IOException;

import java.text.ParseException;

import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.service.AgentService;
import com.cognicx.ivx.websocket.MyEventListener;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import com.cognicx.ivx.Dto.UserDto;
import com.cognicx.ivx.constant.StatusCodeConstants;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.service.UserManagementService;
import com.cognicx.ivx.service.UserService;
import com.cognicx.ivx.service.impl.UserManagementServiceImpl;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import org.springframework.web.multipart.MultipartFile;


@RestController
@CrossOrigin
@RequestMapping("/usermanagement")
public class UserManagementController {
    @Autowired
    UserManagementService userManagementService;
    private static final Logger logger = LogManager.getLogger(UserManagementServiceImpl.class);

    @Autowired
	PasswordEncoder encoder;

	@Autowired
	UserService userService;

    @Autowired
    AgentService agentService;

    @Autowired
    MyEventListener myEventListener;

    @PostMapping("/createUser")
    public ResponseEntity<GenericResponse> createUser(@RequestBody UserManagementDetRequest userDetRequest)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking Create user Method:" + userDetRequest.getUserKey());
        return userManagementService.createUser(userDetRequest);
    }

    @PostMapping("/userProfile")
    public ResponseEntity<GenericResponse> userProfile(@RequestParam MultipartFile profile,@RequestParam String userId)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return userManagementService.userProfile(profile,userId);
    }

    @GetMapping("/getProfilePhoto")
    public ResponseEntity<byte[]> getProfilePhoto(@RequestParam String userId) {
        byte[] image = userManagementService.getUserProfileImage(userId);
        if (image != null) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.IMAGE_JPEG);
            return ResponseEntity.ok().headers(headers).body(image);
        } else {
            return ResponseEntity.status(HttpStatus.OK).body(null);
        }
    }

    @GetMapping("/getUserDetail")
    public ResponseEntity<GenericResponse> getUserDetail(@RequestParam String userGroup)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking Get user Detail for the User Group ID :" + userGroup);
        return userManagementService.getUserDetail(userGroup);
    }
    @GetMapping("/getUserDetailAll")
    public ResponseEntity<GenericResponse> getUserDetail()
            throws ParseException, JsonParseException, JsonMappingException, IOException {
//            logger.info("Invoking Get user Detail for the User Group ID :" + userGroup);
        logger.info("Invoking Get user Detail");
        return userManagementService.getUserDetail();
    }
    @PostMapping("/updateUser")
    public ResponseEntity<GenericResponse> updateUser(@RequestBody UserManagementDetRequest userDetRequest)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking Update user Method:" + userDetRequest.getUserKey());
        String tenantId = TenantContext.getTenantId(); 

        String pbxExt = userService.getUserIdPbxExt(userDetRequest.getUserId());
        if (pbxExt == null || pbxExt.isEmpty()) {
            logger.debug("Failed to retrieve PBX extension for UserId: " + userDetRequest.getUserId());
        }
        AgentRequest agentRequest = new AgentRequest();
        agentRequest.setPbxExt(pbxExt);
        agentRequest.setQueueId(null);
        agentRequest.setAgentName(userDetRequest.getUserId());
        agentRequest.setAction("logout");
        agentRequest.setTenantId(tenantId);

        String status = agentService.agentAsteriskMultiLoginforlogout(agentRequest);
        logger.debug("UserId: " + userDetRequest.getUserId() + ", PBX Ext: " + pbxExt + ", Logout Status: " + status);

        return userManagementService.updateUser(userDetRequest);
    }

    @GetMapping("/getAvailAgents")
    public ResponseEntity<GenericResponse> getAvailAgents()
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking Avail Agent Detail");
        return userManagementService.getAvailAgents();
    }
    
    @GetMapping("/getAgentsDetail")
    public ResponseEntity<GenericResponse> getAgentsDetail()
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking  Agent Detail");
        return userManagementService.getAgentDetail();
    }
    
    
    
    @GetMapping("/getRoleDetail")
    public ResponseEntity<GenericResponse> getRoleDetail()
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking Avail role Detail");
        return userManagementService.getRoleDetail();
    }


    

	public ResponseEntity<GenericResponse> changePassword(@RequestBody ChangePasswordRequest changePasswordRequest) throws Exception {
		GenericResponse genericResponse = new GenericResponse();
		try {
			logger.info("Change Password Request New Password:"+changePasswordRequest.getNewPassword());
			if (changePasswordRequest.getNewPassword().equals(changePasswordRequest.getConfirmPassword())) {
				UserDto userDto = new UserDto();
				userDto.setEmployeeId(changePasswordRequest.getUserId());
				userDto.setPassword(encoder.encode(changePasswordRequest.getNewPassword()));
				boolean resetStatus = userService.changePassword(userDto);
				if (resetStatus) {
					genericResponse.setStatus(StatusCodeConstants.SUCCESS);
					genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
					genericResponse.setMessage("Change Password successfully.");
					genericResponse.setValue(null);
				} else {
					genericResponse.setStatus(StatusCodeConstants.FAILURE);
					genericResponse.setError(StatusCodeConstants.FAILURE_STR);
					genericResponse.setMessage("Change password failure. Please contact admin.");
					genericResponse.setValue(null);
					logger.error("Exception::Change password failure. Please contact admin.");
				}
			} else {
				genericResponse.setStatus(StatusCodeConstants.FAILURE);
				genericResponse.setError(StatusCodeConstants.FAILURE_STR);
				genericResponse.setMessage("The Confirm password confirmation does not match.");
				genericResponse.setValue(null);
			}
		} catch (Exception e) {
			genericResponse.setStatus(StatusCodeConstants.FAILURE);
			genericResponse.setError(StatusCodeConstants.FAILURE_STR);
			genericResponse.setMessage("Change password failure. Please contact admin.");
			genericResponse.setValue(null);
			logger.error("Exception::UserAuthentication.Class:changePassword()", e);
		}
		return ResponseEntity.ok(new GenericResponse(genericResponse));
	}
    @PostMapping("/validateUserId")
    public ResponseEntity<GenericResponse> validateUserId(@RequestBody UserManagementDetRequest userDetRequest)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return userManagementService.validateUserId(userDetRequest);
    }
    
    @PostMapping("/validateUserExtn")
    public ResponseEntity<GenericResponse> validateUserExtn(@RequestBody UserManagementDetRequest userDetRequest)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return userManagementService.validateUserExtn(userDetRequest);
    }
    @PostMapping("/validateUserEmail")
    public ResponseEntity<GenericResponse> validateUserEmail(@RequestBody UserManagementDetRequest userDetRequest)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return userManagementService.validateUserEmail(userDetRequest);
    }
    @PostMapping("/validateUserPhone")
    public ResponseEntity<GenericResponse> validateUserPhone(@RequestBody UserManagementDetRequest userDetRequest)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return userManagementService.validateUserPhone(userDetRequest);
    }
    
    @GetMapping("/getAgentRealTimeDashboard")
    public ResponseEntity<GenericResponse> getAgentRealTimeDashboard()
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        return userManagementService.getAgentRealTimeDashboard();
    }
    @GetMapping("/features")
    public ResponseEntity<GenericResponse> getFeatures(){
        GenericResponse genericResponse = new GenericResponse();
        try {
            genericResponse.setValue(userManagementService.getFeatures());
            genericResponse.setStatus(200);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::getFeatures " + e);
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @GetMapping("/featuresAll")
    public ResponseEntity<GenericResponse> getFeaturesAll(){
        GenericResponse genericResponse = new GenericResponse();
        try {
            genericResponse.setValue(userManagementService.getFeaturesAll());
            genericResponse.setStatus(200);
            genericResponse.setMessage("Success");
        } catch (Exception e) {
            logger.error("Error in UserManagementServiceImpl::getFeaturesAll " + e.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setValue("Failure");
            genericResponse.setMessage("No data Found");
        }
        return new ResponseEntity<GenericResponse>(new GenericResponse(genericResponse), HttpStatus.OK);
    }

    @GetMapping("/getAgentsMapSupDetail")
    public ResponseEntity<GenericResponse> getAgentsMapSupDetail(@RequestParam String supervisor)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking  Agent Detail");
        return userManagementService.getAgentMapSupDetail(supervisor);
    }
    
   
    @PostMapping("/updateAgentDetails")
    public ResponseEntity<GenericResponse> updateAgentDetails(@RequestBody AgentStateRequest request)
            throws ParseException, JsonParseException, JsonMappingException, IOException {
        logger.info("Invoking Update Agent Details ");
        request.setTenantId(TenantContext.getTenantId());
        return userManagementService.updateAgentDetails(request);
    }

    @PostMapping("/createDefault")
    public ResponseEntity<GenericResponse> createTenant(@RequestBody TenantRequest request) {

        return  userManagementService.insertTenantInfo(request);

    }
}
