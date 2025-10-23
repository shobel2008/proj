package com.cognicx.ivx.controller;


import com.cognicx.ivx.Dto.TokenDetailsDto;
import com.cognicx.ivx.Dto.UserDto;
import com.cognicx.ivx.Request.*;
import com.cognicx.ivx.configuration.ActiveDirectory;
import com.cognicx.ivx.constant.ApplicationConstant;
import com.cognicx.ivx.constant.StatusCodeConstants;
import com.cognicx.ivx.dao.impl.UserManagementDaoImpl;
import com.cognicx.ivx.jwt.JwtProvider;
import com.cognicx.ivx.mail.EmailService;
import com.cognicx.ivx.response.AuthenticateResponse;
import com.cognicx.ivx.response.FeatureResponse;
import com.cognicx.ivx.response.GenericResponse;
import com.cognicx.ivx.response.JwtResponse;
import com.cognicx.ivx.service.*;
import com.cognicx.ivx.service.impl.UserDetailsServiceImpl;
import com.cognicx.ivx.service.impl.UserPrinciple;
import com.cognicx.ivx.util.AES256Utils;
import com.cognicx.ivx.util.Encryption;
import com.cognicx.ivx.util.SingletonCache;
import com.cognicx.ivx.util.UserInfo;
import com.sun.management.OperatingSystemMXBean;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.naming.directory.DirContext;
import java.lang.management.ManagementFactory;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@CrossOrigin
@RequestMapping("/api")
public class UserAuthentication {

    @Autowired
    AuthenticationManager authenticationManager;

    @Autowired
    UserDetailsServiceImpl userDetailsService;

    @Autowired
    RolesService rolesService;

    @Autowired
    UserService userService;

    @Autowired
    PasswordEncoder encoder;

    @Autowired
    OtpService otpService;

    @Autowired
    UserInfo userInfo;

    @Autowired
    JwtProvider jwtProvider;

    @Autowired
    AgentService agentService;


    @Autowired
    CampaignController campaignController;

    @Autowired
    private UserManagementDaoImpl userManagementDaoImpl;

    @Value("${app.jwtExpiration}")
    private int jwtExpiration;

    @Value("${app.ldap.enabled}")
    private boolean ldapEnabled;

    @Autowired
    private UserManagementService userManagementService;

    @Autowired
    EmailService emailService;

    @Value("${app.ldap.url}")
    private String ldapUrl;

    @Value("${app.ldap.userdomain}")
    private String ldapUserDomain;

    @Value("${app.user.superadmin}")
    private String superAdmin;

    private static final Logger logger = LogManager.getLogger(UserAuthentication.class);
    private final ConcurrentHashMap<String, HttpSession> activeSessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> activeTokens = new ConcurrentHashMap<>();

    private String maskHalfUsername(String username) {
        int halfLength = username.length() / 2;
        StringBuilder masked = new StringBuilder();
        for (int i = 0; i < halfLength; i++) {
            masked.append("#");
        }
        String secondHalf = username.substring(halfLength);
        return masked + secondHalf;
    }

    @PostMapping("/login")
    public ResponseEntity<GenericResponse> authenticateUser(@Valid @RequestBody LoginForm loginRequest,
                                                            HttpServletRequest request, HttpServletResponse response) throws Exception {

        String username = loginRequest.getUsername();
        String tenantId = TenantContext.getTenantId();

        logger.info("userName : {}", maskHalfUsername(loginRequest.getUsername()));

        GenericResponse genericResponse = new GenericResponse();
        request.setAttribute("tempUserName", loginRequest.getUsername());
        PrivateKey privateKey = Encryption.loadPrivateKeyFromFile("key_pvt");
        String password = Encryption.decrypt(loginRequest.getPassword(), privateKey);
//        logger.info("Invoking User Name Password Auth for the Password :" + password);


        Authentication authentication = new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), password);

        String sourceIP = "";
        if (request != null) {
            sourceIP = request.getHeader("X-FORWARDED-FOR");
            if (StringUtils.isEmpty(sourceIP)) {
                sourceIP = request.getRemoteAddr();
            }
        }
//        logger.debug("userName : {}", loginRequest.getUsername());

        try {

            if (ldapEnabled && !(superAdmin.equalsIgnoreCase(loginRequest.getUsername()))) {

                if (!userDetailsService.existsByApprovedUsername(loginRequest.getUsername())) {
                    throw new UsernameNotFoundException(ApplicationConstant.USERNAMENOTFOUNDEXCEPTION);
                }
//                logger.debug("ldapUrl : {} ", ldapUrl);
//                logger.debug("ldapUserDomain : {}", ldapUserDomain);

                String userName = loginRequest.getUsername();
                if (userName.indexOf("\\") == -1) {
                    userName = ldapUserDomain.concat("\\").concat(userName);
//                    logger.debug("loginUserName : {}", userName);
                }


                DirContext con = ActiveDirectory.authenticate(userName, password, ldapUrl);

                logger.info("UserAuthentication.Class::authenticateUser()" +
                        "loginRequest.getUsername() ");
//                        ":" + loginRequest.getUsername() +
//                        "ldapUrl :" + ldapUrl);

                logger.debug("Login IsAuthenticated {}", (null != con));


                if (null != con) {
                    con.close();
                    UserDetails userDetails = userDetailsService.loadUserByUsername(loginRequest.getUsername());
                    logger.debug("login userDetails present : {}",
                            (null != userDetails) ? "Yes" : "No");
                    authentication = new UsernamePasswordAuthenticationToken(userDetails,
                            authentication.getCredentials().toString(), userDetails.getAuthorities());
                    logger.debug("login Authentication Principal type for ldap . ");
//                            authentication.getPrincipal().getClass());
                } else {
                    throw new BadCredentialsException(ApplicationConstant.BADCREDENTIALS_EXCEPTION);
                }
            } else {
                authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), password));
            }

            UserPrinciple userPrinciple = (UserPrinciple) authentication.getPrincipal();
            SecurityContextHolder.getContext().setAuthentication(authentication);
            logger.info("Security Context Holder Updated");
            userInfo.setEmployeeId(userPrinciple.getEmployeeId());

            /** Disabled below piece of code for testing
             UserDto userDto = userService.getModuleScreenDet(userPrinciple.getRolesList());
             List<ModuleListResponse> moduleListResponse = null;
             if (null != userDto && userDto.getResultObj() != null) {
             moduleListResponse = new ArrayList<>();
             moduleListResponse = (List<ModuleListResponse>) userDto.getResultObj();
             }

             userDto = userService.getApprovedDomainDetails(String.valueOf(userPrinciple.getAutogenUsersId()),
             userPrinciple.getAutogenUsersDetailsId());
             */


            if (isLoggedAlreadyIn(username)) {
                genericResponse.setStatus(1003);
                genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                genericResponse.setMessage("User already logged in");
                return ResponseEntity.ok(new GenericResponse(genericResponse));
            }


            String jwtToken = jwtProvider.generateJwtToken(authentication);
            Date date = new Date((new Date()).getTime() + jwtExpiration);
            long dateTime = date.getTime();
            LocalDate dateExpire = null;
            Timestamp expiryDate = new Timestamp(dateTime);
            logger.info("User Id : " + userPrinciple.getEmployeeId());
            TokenDetailsDto tokenDetailsDto = new TokenDetailsDto();
            tokenDetailsDto.setEmployeeId(userPrinciple.getEmployeeId());
            tokenDetailsDto.setExpiryDate(expiryDate);
            tokenDetailsDto.setExpirySeconds(jwtExpiration);
            tokenDetailsDto.setToken(jwtToken);
            String refreshToken = UUID.randomUUID().toString();
            tokenDetailsDto.setRefreshToken(refreshToken);
            tokenDetailsDto.setStatus("ACTIVE");
            tokenDetailsDto.setCreatedBy("System");
            LocalDateTime now = LocalDateTime.now(); // current system date and time
            Timestamp timestamp = Timestamp.valueOf(now); // convert LocalDateTime to Timestamp
            tokenDetailsDto.setRecAddDt(timestamp);
            userService.saveTokenDetails(tokenDetailsDto);

//            String value = getExpireDate("tenant001");
            String value = getExpireDate(tenantId);
            logger.info("Expire date " + value);
            if (value != null && !value.isEmpty()) {
                try {
                    dateExpire = LocalDate.parse(Objects.requireNonNull(value));
                } catch (DateTimeParseException e) {
                    logger.error("Invalid expiry date format: {}", value, e);
                }
            }
            if (dateExpire != null) {
                if (dateExpire.isEqual(LocalDate.now()) || dateExpire.isBefore(LocalDate.now())) {
                    logger.info("License Key has expired. Date: {}", dateExpire);
                    genericResponse.setStatus(StatusCodeConstants.FAILURE);
                    genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                    genericResponse.setMessage("License Key has expired. Date: " + dateExpire);
                }
//                else if (!getMACAddressMatch(tenantId)) {
//                    logger.info("MAC Address did not match for tenantId: {}", tenantId);
//                    genericResponse.setStatus(StatusCodeConstants.FAILURE);
//                    genericResponse.setError(StatusCodeConstants.FAILURE_STR);
//                    genericResponse.setMessage("MAC Address did not match, invalid license key");
//                }
                else {
                    genericResponse.setStatus(StatusCodeConstants.SUCCESS);
                    genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
                    genericResponse.setMessage("Logged in Successfully");

                    {
//                    HttpSession existingSession = activeSessions.get(username);
//                    try {
//                        if (existingSession != null) {
//                            logger.info("Session Available for the user : " + maskHalfUsername(username));
//                            invalidateSession(existingSession, username);
//                            logger.info("Session invalidated for user");
//                        } else {
//                            logger.info("No existing session available for this user " + maskHalfUsername(username));
//                        }
//                    } catch (Exception e) {
//                        StringWriter str = new StringWriter();
//                        e.printStackTrace(new PrintWriter(str));
//                        logger.info("Exception :" + str.toString());
//                    }
                        HttpSession session = request.getSession();
                        logger.info("New session created with ID: {}", session.getId());
                        String clientIp = request.getRemoteAddr();
                        String userAgent = request.getHeader("User-Agent");
                        session.setAttribute("clientIP", clientIp);
                        session.setAttribute("userAgent", userAgent);
                        jwtProvider.addSession(username, session);
                        activeSessions.put(username, session);
                        logger.debug("Active Sessions:" + activeSessions);
                    }
                    JwtResponse jwtResponse = new JwtResponse();

                    activeTokens.put(username, jwtToken);
                    String createdDateTime = LocalDateTime.now().toString();
                    jwtResponse.setCreatedDateTime(createdDateTime);
                    jwtResponse.setUserName(userPrinciple.getEmployeeId());

                    String role = userPrinciple.getAuthorities().toString();
                    String roled = "[Admin]";
                    if (role.equalsIgnoreCase("[ROLE_AGENT]")) {
                        roled = "[Agent]";
                    } else if (role.equalsIgnoreCase("[ROLE_ADMIN]")) {
                        roled = "[Admin]";
                    } else if (role.equalsIgnoreCase("[ROLE_QA]")) {
                        roled = "[QA]";
                    } else if (role.equalsIgnoreCase("[ROLE_SUPERVISOR]")) {
                        roled = "[Supervisor]";
                    } else if (role.equalsIgnoreCase("[ROLE_REPORT]")) {
                        roled = "[Report]";
                    }
                    jwtResponse.setRoles(roled);

                    jwtToken = AES256Utils.encrypt(jwtToken);
                    logger.info("Role : " + role + "roled : " + roled);
                    if (role.equalsIgnoreCase("[ROLE_AGENT]")) {
                        role = "agent" + createdDateTime;
                        jwtToken = getAppendwithHashcount(role, jwtToken);
                    } else if (role.equalsIgnoreCase("[ROLE_ADMIN]")) {
                        role = "admin" + createdDateTime;
                        jwtToken = getAppendwithHashcount(role, jwtToken);
                    } else if (role.equalsIgnoreCase("[ROLE_QA]")) {
                        role = "qa" + createdDateTime;
                        jwtToken = getAppendwithHashcount(role, jwtToken);
                    } else if (role.equalsIgnoreCase("[ROLE_SUPERVISOR]")) {
                        role = "supervisor" + createdDateTime;
                        jwtToken = getAppendwithHashcount(role, jwtToken);
                    } else if (role.equalsIgnoreCase("[ROLE_REPORT]")) {
                        role = "report" + createdDateTime;
                        jwtToken = getAppendwithHashcount(role, jwtToken);
                    }

                    jwtResponse.setExpiryDate(expiryDate);
                    jwtResponse.setAccessToken(jwtToken);
                    jwtResponse.setExpirySeconds(String.valueOf(jwtExpiration));
                    jwtResponse.setUserGroupName(userPrinciple.getUsergroupName());
                    jwtResponse.setRefreshToken(refreshToken);

                    //	jwtResponse.setModulescreens(moduleListResponse);
                    jwtResponse.setFirstName(userPrinciple.getFirstName());
                    jwtResponse.setLastName(userPrinciple.getLastName());
                    jwtResponse.setMobileNumber(userPrinciple.getMobileNumber());
                    //	jwtResponse.setDomain(userDto.getDomain());
                    //	jwtResponse.setBusinessUnit(userDto.getBusinessUnit());
                    jwtResponse.setLdapEnabled(ldapEnabled);
                    jwtResponse.setSkillSetDetails(userPrinciple.getSkillSetDetails());
                    jwtResponse.setSessionId(request.getSession().getId());
                    jwtResponse.setDispositionList(userPrinciple.getDispositionList());
                    jwtResponse.setPbxExt(userPrinciple.getPbxExt());
                    String type = userManagementService.getUserGroupType(userPrinciple.getUsergroupName());
                    jwtResponse.setUsergrouptype(type);
                    jwtResponse.setForceACWSec(userPrinciple.getForceACWSec());
                    jwtResponse.setNoAnswerType("RTQ-NONE");
                    jwtResponse.setForceAnswerSec(userPrinciple.getForceAnswerSec());


                    //            jwtResponse.setFeatureResponse(userManagementService.getFeatures());


//                agentService.agentStatusForWebSocket(loginRequest.getUsername(), "Logged In",null);

                    genericResponse.setValue(new JwtResponse(jwtResponse));


                    Object[] loginInfo = new Object[10];
                    loginInfo[0] = loginRequest.getUsername();
                    loginInfo[1] = true;
                    loginInfo[3] = BigInteger.ZERO;
                    loginInfo[5] = "System";
                    loginInfo[6] = "System";
                    loginInfo[7] = sourceIP;
                    loginInfo[8] = userPrinciple.getEmail();
                    loginInfo[9] = username;
                    try {
                        userService.saveOrUpdateLoginDetails(true, loginInfo);
                    } catch (Exception e) {
                        logger.error("Exception::UserAuthentication.Class:authenticateUser()", e);
                    }
                }
            } else {
                logger.error("Expiry date is null or invalid for tenantId: {}", tenantId);
                genericResponse.setStatus(StatusCodeConstants.FAILURE);
                genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                genericResponse.setMessage("Invalid or missing license key for tenant: " + tenantId);
            }
        } catch (Exception e) {
            logger.error("Exception::authenticateUser()", e);
            genericResponse.setStatus(StatusCodeConstants.FAILURE);
            genericResponse.setError(StatusCodeConstants.FAILURE_STR);
            genericResponse.setMessage("Login failed. Please retry or reach out for support if needed.");
            logger.debug("Logging the invalid attempt");
            Object[] loginInfo = new Object[10];
            loginInfo[0] = loginRequest.getUsername();
            loginInfo[1] = true;
            loginInfo[3] = BigInteger.ONE;
            loginInfo[4] = e.getMessage();
            loginInfo[5] = "System";
            loginInfo[6] = "System";
            loginInfo[7] = sourceIP;
            try {
                userService.saveOrUpdateLoginDetails(true, loginInfo);
            } catch (Exception ex) {
                logger.error("Exception::saveOrUpdateLoginDetails()", ex);
            }
        }
        return ResponseEntity.ok(new GenericResponse(genericResponse));
    }

    public String getAppendwithHashcount(String role, String token) {
        try {
            String encrypted = hashRole(role);
            String length = String.format("%02d", encrypted.length()); // Ensures 2 digits (e.g., 1 -> 01, 12 -> 12)
            logger.info("Value : " + encrypted + "size" + length);
            return encrypted + token + length;
        } catch (Exception e) {
            logger.error("Error in generating appended hash count", e);
            return token;
        }
    }

    public static String hashRole(String role) {
        try {

            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hashBytes = digest.digest(role.getBytes());

            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            logger.error("SHA-256 algorithm not found!", e);
        }
        return "";
    }

    private boolean isLoggedAlreadyIn(String username) {
        return activeSessions.containsKey(username);
    }

    @PostMapping("/signout")
    public ResponseEntity<GenericResponse> signout(@RequestParam String username, HttpServletRequest request) {
        GenericResponse genericResponse = new GenericResponse();
        String tenantId = TenantContext.getTenantId();


        if (activeSessions.containsKey(username)) {
            String sessionID = activeSessions.get(username).getId();

            String existingToken = activeTokens.get(username);
            if (existingToken != null) {
                logger.info("Invalidating Existing Token :" + existingToken);
                jwtProvider.invalidateToken(existingToken);
                jwtProvider.alertLoggedMessagebyTenantId(sessionID, tenantId);
            } else {
                logger.info("No Existing Token available for the user ");


            }
//            jwtProvider.alertLoggedMessage(sessionID);
            activeSessions.remove(username);
            activeTokens.remove(username);
//            logger.info("Existing session invalidated for the user ");
        } else {
            logger.info("No Existing session available for the user ");
            genericResponse.setStatus(StatusCodeConstants.SUCCESS);
            genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
            genericResponse.setMessage("No Existing Session available for the user : " + username);
            return ResponseEntity.ok(new GenericResponse(genericResponse));
        }


        genericResponse.setStatus(StatusCodeConstants.SUCCESS);
        genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
        genericResponse.setMessage("User force logout successfully");
        return ResponseEntity.ok(new GenericResponse(genericResponse));
    }


    private String getSessionIdForUser(String username) {
        HttpSession session = activeSessions.get(username);
        return session != null ? session.getId() : null;
    }

    private void invalidateSession(HttpSession session, String userName) {
        try {
            String sessionID = session.getId();
            logger.debug("Invalidating session with ID:" + session.getId());
            session.invalidate();
            activeSessions.remove(userName);
            String existingToken = activeTokens.get(userName);
            if (existingToken != null) {
                logger.info("Invalidating Existing Token :" + existingToken);
                jwtProvider.invalidateToken(existingToken);
                jwtProvider.alertLoggedMessage(sessionID);
            } else {
                logger.info("No Existing Token available for the user ");
            }
            logger.info("Existing session invalidated for the user ");
        } catch (Exception e) {
//            StringWriter str = new StringWriter();
//            e.printStackTrace(new PrintWriter(str));
            logger.error("Exception in invalidateSession:" + e.getMessage());
        }
    }

    private boolean getMACAddressMatch(String tenantIdByChannel) {
        try {
            FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantIdByChannel);

            if (response == null) {
                logger.warn("No FeatureResponse found for tenantId: {}", tenantIdByChannel);
                return false; // fallback default
            }

            return response.getMacAddress();
//            return welcomeMusicVal != null && "true".equalsIgnoreCase(welcomeMusicVal); // assuming FeatureResponse has a boolean getter
        } catch (ClassCastException e) {
            logger.error("Invalid object type found in cache for tenantId: {}", tenantIdByChannel);
            return false;
        } catch (Exception e) {
            logger.error("Unexpected error while fetching MacAddress for tenantId: {}", tenantIdByChannel);
            return false;
        }

    }

    public String getExpireDate(String tenantId) {
        if (tenantId == null || tenantId.isEmpty()) {
            tenantId = TenantContext.getTenantId();
        }

        FeatureResponse response = (FeatureResponse) SingletonCache.getInstance().get(tenantId);

        if (response == null) {
            logger.warn("License not found in cache for tenantId: {}. Reading from license file.", tenantId);
            try {
                response = userManagementDaoImpl.getFeatures(tenantId); // decrypt + parse
                SingletonCache.getInstance().put(tenantId, response); // cache it
            } catch (Exception e) {
                logger.error("Failed to get license features for tenantId: {}", tenantId, e);
                return null;
            }
        }

        logger.info("License features for tenantId: {}, expire date: {}", tenantId, response.getExpireDate());
        return response.getExpireDate();

    }


    @PostMapping("/logout")
    public ResponseEntity<GenericResponse> logout(@Valid @RequestBody LogoutRequest logoutRequest,
                                                  HttpServletRequest request) throws Exception {

        boolean logoutStatus = false;
        // Update login Attempt
        Object[] loginInfo = new Object[10];
        loginInfo[0] = logoutRequest.getEmployeeId();
        loginInfo[1] = false;
        loginInfo[2] = true;
        loginInfo[3] = true;
        loginInfo[5] = "System";
        loginInfo[6] = logoutRequest.getEmployeeId();
        String token = AES256Utils.decrypt(logoutRequest.getToken().trim());
        logger.info("Response : " + campaignController.removeSessionIfLogout(token));
        try {
            Object[] object = userService.saveOrUpdateLoginDetails(false, loginInfo);
            if (object != null && object[0] != null) {
                logoutStatus = (boolean) object[0];
            }

        } catch (Exception e) {
            logger.error("Exception::UserAuthentication.Class:logout()", e);
        }
//        agentService.agentStatusForWebSocket(logoutRequest.getEmployeeId(), "Logged Out",null);
        if (logoutStatus) {
            TokenDetailsDto tokenDetailsDto = new TokenDetailsDto();
            tokenDetailsDto.setToken(token);
            tokenDetailsDto.setEmployeeId(logoutRequest.getEmployeeId());
            tokenDetailsDto = userService.updateTokenStatus(tokenDetailsDto);
            logoutStatus = tokenDetailsDto.isFlag();
            activeTokens.remove(logoutRequest.getEmployeeId());
            activeSessions.remove(logoutRequest.getEmployeeId());
            jwtProvider.removeSession(logoutRequest.getEmployeeId());
            logger.info("Active session and tokens remove for the user from map : " + logoutRequest.getEmployeeId());
        }
        GenericResponse genericResponse = new GenericResponse();
        if (logoutStatus) {
            genericResponse.setStatus(StatusCodeConstants.SUCCESS);
            genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
            genericResponse.setMessage(logoutRequest.getEmployeeId() + " Logged Out Successfully!!!");
            genericResponse.setValue("");
        } else {
            genericResponse.setStatus(StatusCodeConstants.FAILURE);
            genericResponse.setError(StatusCodeConstants.FAILURE_STR);
            genericResponse.setMessage(logoutRequest.getEmployeeId() + " Logged Out Failed !!!");
            genericResponse.setValue("");
        }
        return ResponseEntity.ok(new GenericResponse(genericResponse));
    }

    @PostMapping("/token/authenticate")
    public ResponseEntity<GenericResponse> tokenAuthenticate(
            @Valid @RequestBody AuthenticateRequest authenticateRequest, HttpServletResponse response)
            throws Exception {
        GenericResponse genericResponse = new GenericResponse();
        String token = getToken(authenticateRequest.getToken());
        if (token != null && !token.isEmpty()) {
            Object[] tokenObj = jwtProvider.validateJwtTokenObj(token, response);
            boolean tokenFlag = (boolean) tokenObj[0];
            if (tokenFlag) {
                String username = jwtProvider.getUserNameFromJwtToken(token);
                TokenDetailsDto tokenDetailsDto = new TokenDetailsDto();
                tokenDetailsDto.setEmployeeId(username);
                tokenDetailsDto.setToken(token);
                boolean tokenExist = userService.checkExistingTokenDetails(tokenDetailsDto);
                if (tokenExist && username != null && !username.isEmpty()) {
                    UserDetails userDetails = jwtProvider.getUserDetailsFromJwtToken(token);
                    UserPrinciple userPrinciple = (UserPrinciple) userDetails;
                    if (userPrinciple != null) {
                        AuthenticateResponse authenticateResponse = new AuthenticateResponse(
                                userPrinciple.getAutogenUsersId(), userPrinciple.getEmail(),
                                userPrinciple.getEmployeeId(), userPrinciple.getFirstName(),
                                userPrinciple.getLastName(), userPrinciple.getMobileNumber(),
                                userPrinciple.getStatus());
                        genericResponse.setStatus(StatusCodeConstants.SUCCESS);
                        genericResponse.setMessage("Token verification success!!!");
                        genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
                        genericResponse.setValue(authenticateResponse);
                    }
                } else {
                    genericResponse.setStatus(StatusCodeConstants.FAILURE);
                    genericResponse.setMessage("Invalid token. Verification failure!!!");
                    genericResponse.setError(StatusCodeConstants.FAILURE_STR);

                }
            }

        } else {
            genericResponse.setStatus(StatusCodeConstants.FAILURE);
            genericResponse.setMessage("Invalid token. Verification failure!!!");
            genericResponse.setError(StatusCodeConstants.FAILURE_STR);
        }
        return ResponseEntity.ok(new GenericResponse(genericResponse));

    }

    private String getToken(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            return token.replace("Bearer ", "");
        }
        return null;
    }

    @PostMapping(path = "/forgetpassword/request")
    public ResponseEntity<GenericResponse> forgetPasswordRequest(
            @Valid @RequestBody ForgetPasswordRequest forgetPasswordRequest, HttpServletResponse response)
            throws Exception {
        GenericResponse genericResponse = new GenericResponse();
        try {
            UserPrinciple userPrincipal = userDetailsService
                    .loadUserDetailByUsername(forgetPasswordRequest.getEmployeeId());
            if (userPrincipal != null) {
                if (userPrincipal.getEmail() == null || userPrincipal.getEmail().isEmpty()) {
                    genericResponse.setStatus(StatusCodeConstants.FAILURE);
                    genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                    genericResponse.setMessage("Please contact the admin for the password.");
                    genericResponse.setValue(null);
                } else {
                    int otpNumber = otpService.generateOTP(forgetPasswordRequest.getEmployeeId());
                    String mailBody = "Hi " + forgetPasswordRequest.getEmployeeId() + "," + "Password reset otp is " + otpNumber;
                    emailService.sendSimpleMessage(userPrincipal.getEmail(),
                            "User Password Reset OTP::" + forgetPasswordRequest.getEmployeeId(), mailBody);
                    logger.debug("OTP::{}::{}", forgetPasswordRequest.getEmployeeId(), otpNumber);
                    genericResponse.setStatus(StatusCodeConstants.SUCCESS);
                    genericResponse.setMessage(
                            "OTP sent to registered Email Id. Please enter OTP and Validate to reset password.");
                    genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
                    genericResponse.setValue(null);
                }
            }
        } catch (Exception e) {
            genericResponse.setStatus(StatusCodeConstants.FAILURE);
            genericResponse.setError(StatusCodeConstants.FAILURE_STR);
            genericResponse.setMessage("Forget password failure. Please contact admin.");
            genericResponse.setValue(null);
            logger.error("Exception::UserAuthentication.Class:forgetPasswordRequest()", e);
        }
        return ResponseEntity.ok(new GenericResponse(genericResponse));

    }

    @GetMapping("/event")
    public ResponseEntity<GenericResponse> test(@RequestParam(name = "sessionId") String sessionID) {
        logger.info("In Logged Out Message");
        GenericResponse genericResponse = new GenericResponse();
        genericResponse.setStatus(StatusCodeConstants.SUCCESS);
        genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
        genericResponse.setMessage("Logged in Successfully");

        jwtProvider.alertLoggedMessage(sessionID);
        jwtProvider.testQueue();
        return ResponseEntity.ok(new GenericResponse(genericResponse));
    }

    @PostMapping(path = "/forgetpassword/validateOTP")
    public ResponseEntity<GenericResponse> validateOTP(@Valid @RequestBody ValidateOtpRequest validateOTP,
                                                       HttpServletResponse response) throws Exception {
        GenericResponse genericResponse = new GenericResponse();
        final String SUCCESS = "Entered Otp is valid";
        final String FAIL = "Entered Otp is NOT valid. Please Retry!";
        try {
            logger.debug(" Otp Number : " + validateOTP.getOtpNumber());
            // Validate the Otp
            if (validateOTP.getOtpNumber() >= 0) {
                int serverOtp = otpService.getOtp(validateOTP.getEmployeeId());
                if (serverOtp > 0) {
                    if (validateOTP.getOtpNumber() == serverOtp) {
                        otpService.clearOTP(validateOTP.getEmployeeId());
                        genericResponse.setStatus(StatusCodeConstants.SUCCESS);
                        genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
                        genericResponse.setMessage(SUCCESS);
                        genericResponse.setValue(null);
                    } else {
                        genericResponse.setStatus(StatusCodeConstants.SUCCESS);
                        genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
                        genericResponse.setMessage(SUCCESS);
                        genericResponse.setValue(null);
                    }
                } else {
                    genericResponse.setStatus(StatusCodeConstants.FAILURE);
                    genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                    genericResponse.setMessage(FAIL);
                    genericResponse.setValue(null);
                }
            }
        } catch (Exception e) {
            genericResponse.setStatus(StatusCodeConstants.FAILURE);
            genericResponse.setError(StatusCodeConstants.FAILURE_STR);
            genericResponse.setMessage("OTP validation failure. Please contact admin.");
            genericResponse.setValue(null);
            logger.error("Exception::UserAuthentication.Class:validateOTP()", e);
        }
        return ResponseEntity.ok(new GenericResponse(genericResponse));

    }

    @PostMapping(path = "/forgetpassword/reset")
    public ResponseEntity<GenericResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest resetPasswordRequest,
                                                         HttpServletResponse response) throws Exception {
        GenericResponse genericResponse = new GenericResponse();
        try {
            if (resetPasswordRequest.getPassword().equals(resetPasswordRequest.getConfirmPassword())) {
                UserDto userDto = new UserDto();
                userDto.setEmployeeId(resetPasswordRequest.getEmployeeId());
                userDto.setPassword(encoder.encode(resetPasswordRequest.getPassword()));
                boolean resetStatus = userService.resetPassword(userDto);
                if (resetStatus) {
                    genericResponse.setStatus(StatusCodeConstants.SUCCESS);
                    genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
                    genericResponse.setMessage("Password reset successfully.");
                    genericResponse.setValue(null);
                } else {
                    genericResponse.setStatus(StatusCodeConstants.FAILURE);
                    genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                    genericResponse.setMessage("Reset password failure. Please contact admin.");
                    genericResponse.setValue(null);
                    logger.error("Exception::Reset password failure. Please contact admin.");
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
            genericResponse.setMessage("Reset password failure. Please contact admin.");
            genericResponse.setValue(null);
            logger.error("Exception::UserAuthentication.Class:resetPassword()", e);
        }
        return ResponseEntity.ok(new GenericResponse(genericResponse));
    }


    @PostMapping("/changepassword")
    public ResponseEntity<GenericResponse> changePassword(@RequestBody ChangePasswordRequest changePasswordRequest, HttpServletRequest header) throws Exception {
        GenericResponse genericResponse = new GenericResponse();
        String userName;
        String token;
        try {
            token = header.getHeader("Authorization");
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }
            token = AES256Utils.decrypt(token);
            if (jwtProvider.validateJwtToken(token)) {
                userName = jwtProvider.getUserNameFromJwtToken(token);
                if (userName.equalsIgnoreCase(changePasswordRequest.getUserId())) {
                    logger.info("Change Password Request for User Id : " + userName);
                    PrivateKey privateKey = Encryption.loadPrivateKeyFromFile("key_pvt");
                    String newPass = Encryption.decrypt(changePasswordRequest.getNewPassword(), privateKey);
                    String confirmPass = Encryption.decrypt(changePasswordRequest.getConfirmPassword(), privateKey);
                    String oldPassword = Encryption.decrypt(changePasswordRequest.getOldPassword(), privateKey);


                    logger.info("Change Password Request New Password:" + newPass);
                    logger.info("Change Password Request Old Password:" + oldPassword);
                    logger.info("Change Password Request Confirm Password:" + confirmPass);
                    if (newPass.equals(confirmPass)) {
                        UserDto userDto = new UserDto();
                        userDto.setEmployeeId(changePasswordRequest.getUserId());
                        userDto.setPassword(encoder.encode(newPass));

                        String encodedPassword = userService.getEncodedPassword(userDto);
                        boolean isExistPassMatches = encoder.matches(oldPassword, encodedPassword);
                        if (isExistPassMatches) {
                            if (!oldPassword.equals(newPass)) {
                                boolean resetStatus = userService.changePassword(userDto);
                                if (resetStatus) {
                                    genericResponse.setStatus(StatusCodeConstants.SUCCESS);
                                    genericResponse.setError(StatusCodeConstants.SUCCESS_STR);
                                    genericResponse.setMessage("Change Password successfully.");
                                    genericResponse.setValue(null);
                                }
                                //                        } else {
                                //                            genericResponse.setStatus(StatusCodeConstants.FAILURE);
                                //                            genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                                //                            genericResponse.setMessage("Old Password and New Password are same");
                                //                            genericResponse.setValue(null);
                                //                            logger.error("Old Password and New Password are same");
                                //                        }
                            } else {
                                genericResponse.setStatus(StatusCodeConstants.FAILURE);
                                genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                                genericResponse.setMessage("Old Password and New Password are same");
                                genericResponse.setValue(null);
                            }
                        } else {
                            genericResponse.setStatus(StatusCodeConstants.FAILURE);
                            genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                            genericResponse.setMessage("Old Password is incorrect password");
                            genericResponse.setValue(null);
                            logger.error("Exception::Change password failure. Please contact admin.");
                        }
                    } else {
                        genericResponse.setStatus(StatusCodeConstants.FAILURE);
                        genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                        genericResponse.setMessage("The Confirm password confirmation does not match.");

                        genericResponse.setValue(null);
                    }
                } else {
                    genericResponse.setStatus(StatusCodeConstants.FAILURE);
                    genericResponse.setError(StatusCodeConstants.FAILURE_STR);
                    genericResponse.setMessage("Invalid User Id");
                    genericResponse.setValue(null);
                }

            } else {
                genericResponse.setStatus(StatusCodeConstants.FAILURE);
                genericResponse.setError(StatusCodeConstants.FAILURE_STR);
//                genericResponse.setMessage("Invalid User Id");
                genericResponse.setMessage("Invalid Token");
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

    @PostMapping("/refreshToken")
    public ResponseEntity<GenericResponse> refreshtoken(@Valid @RequestBody TokenRefreshRequest request) {
        GenericResponse genericResponse = new GenericResponse();
        try {

            TokenDetailsDto refreshToken = userService.findRefreshToken(request);
//            if (refreshToken.getRefreshToken() != null) {
//                if (refreshToken.getRefreshExpiryTime().compareTo(Instant.now()) < 0) {
//                    boolean status = userService.deleteToken(refreshToken);
//                    if (status) {
//                        genericResponse.setStatus(400);
//                        genericResponse.setMessage("Refresh token was expired. Please make a new signin request");
//                        genericResponse.setValue(refreshToken);
//                        System.out.println("Refresh token was expired. Please make a new signin request");
//                        return new ResponseEntity<>(genericResponse, HttpStatus.UNAUTHORIZED);
//                    } else {
//                        genericResponse.setStatus(400);
//                        genericResponse.setMessage("Error in refresh token Deletion");
//                        genericResponse.setValue(refreshToken);
//                        return new ResponseEntity<>(genericResponse, HttpStatus.INTERNAL_SERVER_ERROR);
//                    }
//                } else {
            UserPrinciple userPrinciple = userDetailsService.loadUserDetailByUsername(refreshToken.getEmployeeId());
            String jwtToken = jwtProvider.generateRefreshJwtToken(userPrinciple);
            Date date = new Date((new Date()).getTime() + jwtExpiration);
            long dateTime = date.getTime();
            LocalDate dateExpire = null;
            Timestamp expiryDate = new Timestamp(dateTime);
            refreshToken.setToken(jwtToken);
            refreshToken.setEmployeeId(userPrinciple.getEmployeeId());
            refreshToken.setUpdatedBy(userPrinciple.getEmployeeId());
            refreshToken.setExpiryDate(expiryDate);
            if (refreshToken != null) {
                genericResponse.setStatus(200);
                genericResponse.setMessage("Success");
                genericResponse.setValue(refreshToken);
                return new ResponseEntity<GenericResponse>(genericResponse, HttpStatus.OK);
            } else {
                genericResponse.setStatus(400);
                genericResponse.setMessage("Error in Token Refresh process.Kindly Signin");
                genericResponse.setValue(refreshToken);
                return new ResponseEntity<GenericResponse>(genericResponse, HttpStatus.BAD_REQUEST);
            }
        } catch (
                Exception ex) {
            logger.error("Error : " + ex.getMessage());
            genericResponse.setStatus(400);
            genericResponse.setMessage("Error in Token Refresh process.Kindly Signin");
            genericResponse.setValue("Failure");
            return new ResponseEntity<GenericResponse>(genericResponse, HttpStatus.BAD_REQUEST);
        }
    }


    @GetMapping("/memory")
    public Map<String, Object> getMemoryInfo() {
        Map<String, Object> memoryInfo = new HashMap<>();

        try {
            Runtime runtime = Runtime.getRuntime();
            long jvmUsed = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
            long jvmFree = runtime.freeMemory() / (1024 * 1024);
            long jvmTotal = runtime.totalMemory() / (1024 * 1024);
            long jvmMax = runtime.maxMemory() / (1024 * 1024);
            memoryInfo.put("jvmUsedMemoryMB", jvmUsed);
            memoryInfo.put("jvmFreeMemoryMB", jvmFree);
            memoryInfo.put("jvmTotalMemoryMB", jvmTotal);
            memoryInfo.put("jvmMaxMemoryMB", jvmMax);
        } catch (Exception e) {
            memoryInfo.put("jvmError", "Unable to fetch JVM memory info: " + e.getMessage());
        }

        try {
            OperatingSystemMXBean osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            if (osBean != null) {
                long totalPhysical = osBean.getTotalPhysicalMemorySize();
                long freePhysical = osBean.getFreePhysicalMemorySize();
                long usedPhysical = totalPhysical - freePhysical;
                memoryInfo.put("systemTotalPhysicalMemoryMB", totalPhysical / (1024 * 1024));
                memoryInfo.put("systemFreePhysicalMemoryMB", freePhysical / (1024 * 1024));
                memoryInfo.put("systemUsedPhysicalMemoryMB", usedPhysical / (1024 * 1024));
            } else {
                memoryInfo.put("systemError", "OperatingSystemMXBean is null");
            }
        } catch (Exception e) {
            memoryInfo.put("systemError", "Unable to fetch system memory info: " + e.getMessage());
        }

        return memoryInfo;
    }
}

