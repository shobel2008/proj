package com.cognicx.ivx.interceptor;


import com.cognicx.ivx.Request.TenantContext;
import com.cognicx.ivx.response.GenericResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;



@Component
public class TenantInterceptor implements HandlerInterceptor {

    private static final Logger logger = LogManager.getLogger(TenantInterceptor.class);
//    private static final String TENANT_ID_HEADER = "Tenantid";
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String tenantId = request.getHeader("Tenantid");
        logger.debug("Request to {} with TenantId: {}", request.getRequestURI(), tenantId);

        try {
            String uri = request.getRequestURI();
            String servletPath = request.getServletPath();

            logger.info("Checking tenant skip condition for URI [{}] and servletPath [{}]", uri, servletPath);

            // --- Whitelisted agent endpoints ---
            if (uri.contains("/v1/agent/transfer")
                    || uri.contains("/agent/agentLiveStaus")
                    || uri.contains("/agent/agentLiveAllStatus")
                    || uri.contains("/agent/aiAgentTranfer")
                    || uri.contains("/campaign/updateCallDetail")
                    || uri.contains("/agent/agentinteractionforAI")
                    || uri.contains("/usermanagement/featuresAll")
                    || uri.contains("/campaign/tenants")) {
                logger.info("Tenant check skipped for agent endpoint: [{}]", uri);
                return true;
            }

            // --- Swagger + Actuator ---
            if (servletPath.contains("swagger")
                    || servletPath.contains("actuator")
                    || servletPath.contains("/v3/api-docs")) {
                logger.info("Tenant check skipped for swagger/actuator endpoint: [{}]", servletPath);
                return true;
            }

        } catch (Exception e) {
            logger.error("❌ Exception while checking tenant skip condition. Error={}", e.getMessage(), e);
        }



        if (tenantId != null && !tenantId.trim().isEmpty() && !"null".equalsIgnoreCase(tenantId.trim())) {
            TenantContext.setTenantId(tenantId);
        } else {
            // You can optionally reject requests without tenantId
//            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
//            response.getWriter().write("Missing Tenantid header");
        	 logger.error("Invalid TenantId: {}", tenantId);


             response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
             response.setContentType("application/json");

             // Manually construct JSON
             String json = String.format(
                 "{\"value\":\"FAILURE\",\"path\":\"%s\",\"status\":400,\"message\":\"TenantId is required and cannot be null or empty\"}",
                 request.getRequestURI()
             );

             response.getWriter().write(json);
             
        	 
            return false;
        }

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        TenantContext.clear(); // Clean up after request
    }

}
