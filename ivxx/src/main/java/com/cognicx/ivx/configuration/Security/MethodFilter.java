//    package com.cognicx.cbm.configuration.Security;
//
//    import com.fasterxml.jackson.databind.ObjectMapper;
//
//    import org.slf4j.Logger;
//    import org.slf4j.LoggerFactory;
//
//    import javax.servlet.*;
//    import javax.servlet.annotation.WebFilter;
//    import javax.servlet.http.HttpServletRequest;
//    import javax.servlet.http.HttpServletResponse;
//    import java.io.IOException;
//    import java.io.PrintWriter;
//    import java.time.Instant;
//    import java.util.HashMap;
//    import java.util.Map;
//
//    @WebFilter("/*")  // Apply to all requests
//    public class MethodFilter implements Filter {
//        private static final Logger logger = LogManager.getLogger(MethodFilter.class);
//        @Override
//        public void init(FilterConfig filterConfig) throws ServletException {
//            // Initialize filter if necessary
//        }
//
//        @Override
//        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
//                throws IOException, ServletException {
//
//            HttpServletRequest httpRequest = (HttpServletRequest) request;
//            HttpServletResponse httpResponse = (HttpServletResponse) response;
//
//            String method = httpRequest.getMethod();
//
//            // Check if method is OPTIONS or HEAD
//            if ("OPTIONS".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)) {
//
//                logger.info("Method : "+method);
//                int statusCode = HttpServletResponse.SC_METHOD_NOT_ALLOWED;
//                String errorMessage = "Method Not Allowed";
//                sendError(httpResponse, statusCode, errorMessage, httpRequest.getRequestURI());
//            } else {
//                // Continue with the request processing for other methods
//                chain.doFilter(request, response);
//            }
//        }
//
//        @Override
//        public void destroy() {
//            // Cleanup if necessary
//        }
//
//        // Custom sendError method
//        private void sendError(HttpServletResponse response, int statusCode, String message, String path) throws IOException {
//            response.setContentType("application/json");
//            response.setStatus(statusCode);
//
//            Map<String, Object> errorResponse = new HashMap<>();
//            errorResponse.put("timestamp", Instant.now().toString());
//            errorResponse.put("status", statusCode);
//            errorResponse.put("error", "Error on Method Request");
//            errorResponse.put("message", message);
//            errorResponse.put("path", path);
//
//            try (PrintWriter writer = response.getWriter()) {
//                writer.write(new ObjectMapper().writeValueAsString(errorResponse));
//                writer.flush();
//            }
//        }
//    }
