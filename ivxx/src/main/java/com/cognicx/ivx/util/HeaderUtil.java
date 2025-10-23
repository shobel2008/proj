package com.cognicx.ivx.util;


import com.cognicx.ivx.response.GenericResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;



public class HeaderUtil {

    private static final Logger logger = LogManager.getLogger(HeaderUtil.class);

    private static final String TENANT_ID_HEADER = "Tenantid";

    /**
     * Get the TenantId from the request header
     *
     * @return The TenantId value or null if not found
     */
    public static String getTenantId() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String tenantId = request.getHeader(TENANT_ID_HEADER);
                logger.debug("TenantId from header: {}", tenantId);
                return tenantId;
            }
        } catch (Exception e) {
            logger.error("Error getting TenantId from header: {}", e.getMessage(), e);
        }
        return null;
    }

    /**
     * Get any header value from the request
     *
     * @param headerName The name of the header to retrieve
     * @return The header value or null if not found
     */
    public static String getHeaderValue(String headerName) {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String headerValue = request.getHeader(headerName);
                logger.debug("Header value for {}: {}", headerName, headerValue);
                return headerValue;
            }
        } catch (Exception e) {
            logger.error("Error getting header value for {}: {}", headerName, e.getMessage(), e);
        }
        return null;
    }

    public static ResponseEntity<GenericResponse> validateTenantId() {
        String tenantId = getTenantId();

        if (tenantId == null || tenantId.isEmpty() || tenantId.equals("") || tenantId.equalsIgnoreCase("null")) {
            logger.error("Invalid TenantId: {}", tenantId);

            GenericResponse response = new GenericResponse();
            response.setValue("FAILURE");
            response.setPath(response.getPath());
            response.setTimestamp(response.getTimestamp());
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.setMessage("TenantId is required and cannot be null or empty");

            return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
        }

        return null;
    }

    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String tenantId = request.getHeader(TENANT_ID_HEADER);
        logger.debug("Request to {} with TenantId: {}", request.getRequestURI(), tenantId);

        if (tenantId == null || tenantId.isEmpty() || tenantId.equals("") || tenantId.equalsIgnoreCase("null")) {
            logger.error("Invalid TenantId: {}", tenantId);

            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.setContentType("application/json");

            GenericResponse errorResponse = new GenericResponse();
            errorResponse.setStatus(HttpStatus.BAD_REQUEST.value());
            errorResponse.setValue("Failure");
            errorResponse.setPath(request.getRequestURI());
            errorResponse.setMessage("TenantId is required and cannot be null or empty");

            ObjectMapper mapper = new ObjectMapper();
            response.getWriter().write(mapper.writeValueAsString(errorResponse));

            return false;
        }

        return true;
    }
}
