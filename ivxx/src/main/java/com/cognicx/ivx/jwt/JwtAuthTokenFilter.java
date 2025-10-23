package com.cognicx.ivx.jwt;

import com.cognicx.ivx.Dto.TokenDetailsDto;
import com.cognicx.ivx.service.UserService;
import com.cognicx.ivx.util.AES256Utils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;


import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;

/**
 * This filter does the token validation for all the API calls. Those APIs
 * skipped for security in WebSecurityConfig, token validation is done to
 * provide access if token is passed. Otherwise IP whitelisting is mandated
 * (atleast one IP to be whitelisted in the configuration) and the requestor IP
 * is validated against the whitelisted IPs to provide the access.
 *
 * @author Hinduja
 *
 */
public class JwtAuthTokenFilter extends OncePerRequestFilter {

    @Autowired
    private JwtProvider tokenProvider;

    @Autowired
    private UserService userService;

    // @Value("${origin.url}")
    private String originUrl;

    @Value("${app.whitelist.ip}")
    private String whiteListedIPs = "";


    @Value("${app.websocket.path}")
    private String webSocketURL = "";


    @Value("${app.auth.enabled}")
    private boolean authEnabled;

    private static final Logger logger = LogManager.getLogger(JwtAuthTokenFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            if (authEnabled) {
                String jwt = AES256Utils.decrypt(getJwt(request));

                if (null != jwt) {

                    String username = tokenProvider.getUserNameFromJwtToken(jwt);
//				String jwt = getJwt(request);
//                    if (tokenProvider.isexistingsession(username)) {
//                        HttpSession session = tokenProvider.getSession(username);

//                        if (session.getAttribute("clientIP").equals(request.getRemoteAddr()) && session.getAttribute("userAgent").equals(request.getHeader("User-Agent"))) {
//                            logger.info("Same IP and UserAgent");
//                            logger.info("IP : " + request.getRemoteAddr() + ", User Agent : " + request.getHeader("User-Agent"));
//                            logger.info("Exist one : " + session.getAttribute("clientIP") + " user agent : " + session.getAttribute("userAgent"));

                            if (!tokenProvider.isTokenInvalid(jwt)) {
                                Object[] tokenObj = tokenProvider.validateJwtTokenObj(jwt, response);
                                boolean tokenFlag = (boolean) tokenObj[0];
                                logger.info("Token Flag Status:" + tokenFlag);
                                if (tokenFlag) {
                                    TokenDetailsDto tokenDetailsDto = new TokenDetailsDto();
                                    tokenDetailsDto.setEmployeeId(username);
                                    tokenDetailsDto.setToken(jwt);
                                    boolean tokenExist = userService.checkExistingTokenDetails(tokenDetailsDto);
                                    if (tokenExist && username != null && !username.isEmpty()) {
                                        logger.info("Token Exist and User Name Available");
                                        UserDetails userDetails = tokenProvider.getUserDetailsFromJwtToken(jwt);
                                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                                userDetails, null, userDetails.getAuthorities());
                                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                                        SecurityContextHolder.getContext().setAuthentication(authentication);
                                    } else {
                                        logger.info("Token Not Exist");
                                    }
                                } else {
                                    response = (HttpServletResponse) tokenObj[1];
                                }
                                filterChain.doFilter(request, response);
                            } else {
                                logger.info("Invalid Token");
                                ((HttpServletResponse) response).sendError(HttpServletResponse.SC_FORBIDDEN,
                                        "Token Already Invalid - Due to Successful New Login");
                            }

//                        } else {
//                            logger.info("Invalid Session");
//                            ((HttpServletResponse) response).sendError(HttpServletResponse.SC_FORBIDDEN,
//                                    "Session is already active,suspicious activity trying with different system or changing ip ");
//                        }
//                    }
                } else {
                    List<String> whiteListedIPList = new ArrayList<String>();
                    if (!StringUtils.isEmpty(whiteListedIPs)) {
                        whiteListedIPList = Arrays.asList(whiteListedIPs.split(","));

                    }
                    logger.info("Reqeust Servelt Path:" + request.getServletPath());
                    List<String> allowedUrls = Arrays.asList(
                            "/api/token/authenticate", "/user/usersList", "/api/login", "/api/signout",
                            "/api/logout", "/api/forgetpassword/request", "/api/forgetpassword/reset",
                            "/api/forgetpassword/validateOTP", "/v2/api-docs", "/configuration", "/swagger",
                            "/v3/api-docs", "/swagger-ui", "/swagger-ui/", "/webjars", "/api/changepassword",
                            "/campaign/updateCallDetail", "/campaign/getCustomerDetail", "/api/refreshToken",
                            "/eventwebsocket-endpoint/info", "/agent/getAgentInteraction", "/agent/updateTranscript","/actuator","/actuator/**",
                            "/agent/all", "/campaign/dial", "/campaign/dialAgents", "/supervisor","/agent/play","/agent/play/**","/usermanagement/createDefault",
                            "/campaign/pushtoQueue","/campaign/pushtoQueueAgent","/agent/updateStatus","/api/memory",
                            "/campaign/status","/agent/ai-agent-transfer","/agent/getTransferFlag/**","/actuator/**",
                            "/agent/agentLiveAllStatus","/agent/agentLiveStaus","/agent/aiAgentTranfer","/campaign/tenants","/agent/agentinteractionAll","/agent/agentinteractionforAI","/usermanagement/featuresAll"
                    );


                    if (request.getServletPath().contains("swagger") || request.getServletPath().contains("actuator")) {
                        logger.info("Path URL : {}",request.getServletPath());
                        filterChain.doFilter(request, response);
                    } else {
                        logger.info("Reqeust Servelt Path:" + request.getServletPath());
                        if (allowedUrls.contains(request.getServletPath())) {
                            filterChain.doFilter(request, response);
                        } else if (request.getServletPath().contains(webSocketURL)) {
                            logger.info("Web Socket URL");
                            filterChain.doFilter(request, response);
                        } else if (whiteListedIPList.isEmpty()) {
                            logger.error("No IP whitelisted for access");
                            ((HttpServletResponse) response).sendError(HttpServletResponse.SC_FORBIDDEN,
                                    "No IP whitelisted for access");
                        } else if (!(StringUtils.isEmpty(request.getRemoteAddr()))
                                && !(whiteListedIPList.contains(request.getRemoteAddr()))) {
                            logger.error("Access blocked for IP : {}", request.getRemoteAddr());
                            ((HttpServletResponse) response).sendError(HttpServletResponse.SC_FORBIDDEN,
                                    "Host not allowed to access the resource");
                        } else {
                            logger.debug("IP {} permitted", request.getRemoteAddr());
                            filterChain.doFilter(request, response);
                        }
                    }
                }
            } else {
                filterChain.doFilter(request, response);
            }
            /*
             * else { ((HttpServletResponse)
             * response).sendError(HttpServletResponse.SC_PARTIAL_CONTENT,
             * "JWT token should not be empty."); }
             */
        } catch (Exception e) {
            logger.error("Can NOT set user authentication -> Message: {}", e);
            ((HttpServletResponse) response).sendError(HttpServletResponse.SC_UNAUTHORIZED, e.getMessage());
        }

    }

    private String getJwt(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        Enumeration<String> enumdata = request.getHeaderNames();
        while (enumdata.hasMoreElements()) {
            logger.info("header name :" + enumdata.nextElement());
        }
        logger.info("Retriveing Auth Token :" + authHeader);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.replace("Bearer ", "");
        }
        return null;
    }

    private final String URL = originUrl;

    private String setAccessControlAllowOrigin(HttpServletRequest request) {
        // if (URL.equals(request.getHeader("Origin"))) {
        return URL;
        // }
        // return "";
    }
}
