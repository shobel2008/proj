package com.cognicx.ivx.websocket;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import com.cognicx.ivx.interceptor.TenantChannelInterceptor;
import com.cognicx.ivx.interceptor.TenantHandshakeInterceptor;

@CrossOrigin
@Configuration
@EnableWebSocketMessageBroker
public class MyEventWebSocketConfig implements WebSocketMessageBrokerConfigurer {
	
	 @Autowired
	    private TenantChannelInterceptor tenantChannelInterceptor;

	private static final Logger logger = LogManager.getLogger(MyEventWebSocketConfig.class);

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		logger.info("WebSocket Endpoint Registered {} ",registry.toString());
		registry
		.addEndpoint("/eventwebsocket-endpoint")
		.addInterceptors(new TenantHandshakeInterceptor())
		.setAllowedOriginPatterns("*")
		.withSockJS();
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		logger.info("WebSocket Message Broker {} ", registry.toString());
		registry.enableSimpleBroker("/topic");
		registry.setApplicationDestinationPrefixes("/app");
	}
	
	 @Override
	    public void configureClientInboundChannel(ChannelRegistration registration) {
	        registration.interceptors(tenantChannelInterceptor); // ✅ Register tenant-aware message interceptor
	    }


	@EventListener
	public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
		StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
		String sessionId = headerAccessor.getSessionId();
		logger.info("WebSocket Disconnected: Session ID = " + sessionId + "Is Alive : " + headerAccessor.isHeartbeat());
	}

	@EventListener
	public void handleWebSocketConnectListener(SessionConnectEvent event) {
		StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
		String sessionId = headerAccessor.getSessionId();
		logger.info("WebSocket Connect: Session ID = " + sessionId + "Is Alive : " + headerAccessor.isHeartbeat());
	}

	public void handleWebSocketConnectedListener(SessionConnectedEvent event) {
		StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
		String sessionId = headerAccessor.getSessionId();
		logger.info("WebSocket Connected: Session ID = " + sessionId + "Is Alive : " + headerAccessor.isHeartbeat());
	}
}
