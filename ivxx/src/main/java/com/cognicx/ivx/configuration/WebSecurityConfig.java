package com.cognicx.ivx.configuration;

import com.cognicx.ivx.jwt.JwtAuthEntryPoint;
import com.cognicx.ivx.jwt.JwtAuthTokenFilter;
import com.cognicx.ivx.service.impl.UserDetailsServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.header.writers.XContentTypeOptionsHeaderWriter;
import org.springframework.security.web.header.writers.frameoptions.XFrameOptionsHeaderWriter;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class WebSecurityConfig {

    @Autowired
    private UserDetailsServiceImpl userDetailsService;

    @Autowired
    private JwtAuthEntryPoint unauthorizedHandler;

    @Value("${app.auth.enabled}")
    private boolean authEnabled;

    @Bean
    public static PropertySourcesPlaceholderConfigurer propertyPlaceholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    public JwtAuthTokenFilter authenticationJwtTokenFilter() {
        return new JwtAuthTokenFilter();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setHideUserNotFoundExceptions(false);
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        if (authEnabled) {
            http
                    .cors().and()
                    .csrf(csrf -> csrf.disable())
                    .exceptionHandling(ex -> ex.authenticationEntryPoint(unauthorizedHandler))
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers(
                                    "/api/token/authenticate", "/user/usersList", "/api/login", "/api/logout", "/api/signout","/usermanagement/getAvailAgents",
                                    "/api/forgetpassword/request", "/api/forgetpassword/reset", "/api/forgetpassword/validateOTP",
                                    "/v2/api-docs", "/configuration/**", "/swagger/**", "/v3/api-docs", "/swagger-ui/**","/actuator","/actuator/**",
                                    "/webjars/**", "/user/getRoles", "/user/addUser", "/user/updateUser", "/user/findLoginDetails",
                                    "/userRule/api/login", "/api/changepassword", "/campaign/updateCallDetail", "/api/refreshToken",
                                    "/campaign/getCustomerDetail", "/eventwebsocket-endpoint/**", "/agent/getAgentInteraction","/usermanagement/createDefault",
                                    "/agent/updateTranscript", "/agent/all", "/campaign/dial", "/campaign/dialAgents","/supervisor/**","/swagger-ui/**","/campaign/status",
                                    "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs/swagger-config","/agent/play","/agent/play/**","/agent/ai-agent-transfer","/agent/getTransferFlag/**",
                                    "/campaign/pushtoQueue","/campaign/pushtoQueueAgent","/agent/updateStatus","/api/memory",
                                    "/swagger-ui.html", "/swagger-ui/**", "/webjars/**", "/agent/agentLiveAllStatus","/agent/agentLiveStaus","/agent/aiAgentTranfer","/campaign/tenants","/agent/agentinteractionAll","/agent/agentinteractionforAI",
                                    "/usermanagement/featuresAll"
                            ).permitAll()
                            .requestMatchers(
                                    "/campaign/getRetryReport", "/campaign/getCallVolumeReport", "/campaign/getLeadWiseSummary",
                                    "/campaign/getCampaignDetailAll", "/campaign/getdnsValue", "/disposition/getDispositionDetail",
                                     "/campaign/summaryReport", "/campaign/detailReport",
                                    "/campaign/downloadDetailReport", "/campaign/getRealTimeDashboard", "/campaign/getRealTimeDashboardAll",
                                    "/campaign/tamweelReport", "/campaign/downloadTamweelReport", "/campaign/downloadsmsReport",
                                    "/campaign/smsReport","/agent/getAgentIdsForSupervisor", "/campaign/downloadSummaryReport"
                            ).hasAnyRole("ADMIN", "SUPERVISOR", "QA", "REPORT")
                            .requestMatchers("/campaign/getCampaignDetail").hasAnyRole("AGENT","ADMIN", "SUPERVISOR", "QA", "REPORT")
                            .requestMatchers("/campaign/assignContactsToAgent").hasAnyRole("AGENT", "SUPERVISOR", "ADMIN")
                            .requestMatchers(
                                    "/campaign/getPreviewAgentBasedContactDetail", "/agent/**", "/campaign/getLeadDelinquentDetail",
                                    "/campaign/updateLeadDelinquentDetail", "/usermanagement/getProfilePhoto", "/usermanagement/features",
                                    "/campaign/getRealTimeDashboardCount"
                            ).authenticated()
                            .requestMatchers(
                                    "/campaign/**", "/skillset/**", "/usermanagement/**", "/usergroup/**", "/disposition/**"
                            ).hasAnyRole("ADMIN", "SUPERVISOR")
                            .requestMatchers("/queue/**").hasRole("SUPERVISOR")
                            .requestMatchers("/agent/**","/supervisor/**").hasAnyRole("AGENT", "SUPERVISOR")
                            .requestMatchers("/actuator/**").permitAll()
                            .anyRequest().authenticated()
                    )
                    .addFilterBefore(authenticationJwtTokenFilter(), UsernamePasswordAuthenticationFilter.class)
                    .headers(headers -> headers
                            .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self'; frame-ancestors 'none';"))
                            .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000))
                            .frameOptions(frame -> frame.deny())
                            .addHeaderWriter(new XContentTypeOptionsHeaderWriter())
                            .addHeaderWriter(new XFrameOptionsHeaderWriter())
                            .xssProtection(xss -> xss.disable())
                            .contentTypeOptions(withDefaults())
                            .addHeaderWriter(new StaticHeadersWriter("X-XSS-Protection", "1; mode=block"))
                            .addHeaderWriter(new StaticHeadersWriter("X-Requested-With", "XMLHttpRequest"))
                            .addHeaderWriter(new StaticHeadersWriter("Set-Cookie", "SameSite=Strict; Secure; HttpOnly"))
                    );
        } else {
            http
                    .cors().and()
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        }

        return http.build();
    }
}
