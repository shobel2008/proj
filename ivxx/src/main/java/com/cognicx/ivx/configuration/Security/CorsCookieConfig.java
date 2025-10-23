//package com.cognicx.cbm.configuration.Security;
//
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
//import org.springframework.boot.web.server.WebServerFactoryCustomizer;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.session.web.http.CookieHttpSessionIdResolver;
//import org.springframework.session.web.http.DefaultCookieSerializer;
//import org.springframework.web.cors.CorsConfiguration;
//import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
//import org.springframework.web.filter.CorsFilter;
//
//import javax.servlet.*;
//import javax.servlet.http.HttpServletResponse;
//import java.io.IOException;
//import java.util.Arrays;
//import java.util.List;
//
//@Configuration
//public class CorsCookieConfig {
//
//    @Value("${ui.urls}")
//    private String corsUrls;
//    private static final Logger logger = LogManager.getLogger(CorsCookieConfig.class);
//
//    @Bean
//    public CorsFilter corsFilter() {
//        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
//        CorsConfiguration config = new CorsConfiguration();
//
//        List<String> allowedOrigins = Arrays.asList(corsUrls.split(",")); // Convert string to list
//        config.setAllowedOrigins(allowedOrigins);
//        logger.info("UI corsUrls : " + corsUrls);
////        config.setAllowedOrigins(Arrays.asList("http://localhost:8080"));
//        config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE"));
//        config.setAllowedHeaders(Arrays.asList("*"));
////        config.addAllowedHeader("Cookie");
////        config.addAllowedHeader("Content-Type");
////        config.addAllowedHeader("Content-Length");
////        config.addAllowedHeader("Host");
////        config.addAllowedHeader("User-Agent");
////        config.addAllowedHeader("Accept");
////        config.addAllowedHeader("Accept-Encoding");
////        config.addAllowedHeader("Connection");
////        config.addAllowedHeader("Authorization");
////        config.addAllowedHeader("x-api-key");
//        config.setAllowCredentials(true);
//
//        source.registerCorsConfiguration("/**", config);
//        return new CorsFilter(source);
//    }
//
//    @Bean
//    public CookieHttpSessionIdResolver cookieHttpSessionIdResolver() {
//        CookieHttpSessionIdResolver resolver = new CookieHttpSessionIdResolver();
//        DefaultCookieSerializer cookieSerializer = new DefaultCookieSerializer();
//        cookieSerializer.setSameSite("Strict"); // Use "Lax" if needed
//        resolver.setCookieSerializer(cookieSerializer);
//        return resolver;
//    }
//    @Bean
//    public Filter sameSiteCookieFilter() {
//        return (request, response, chain) -> {
//            chain.doFilter(request, response);
//            if (response instanceof HttpServletResponse) {
//                HttpServletResponse httpServletResponse = (HttpServletResponse) response;
//
//
//                String header = httpServletResponse.getHeader("Set-Cookie");
//                if (header != null) {
//                    httpServletResponse.setHeader("Set-Cookie", header + "; SameSite=None; Secure");
//                }
//            }
//        };
//    }
//}
