package com.cognicx.ivx.interceptor;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import com.cognicx.ivx.Request.TenantContext;
@Component
public class TenantChannelInterceptor implements ChannelInterceptor{
	 @Override
	    public Message<?> preSend(Message<?> message, MessageChannel channel) {
	        SimpMessageHeaderAccessor accessor =
	            MessageHeaderAccessor.getAccessor(message, SimpMessageHeaderAccessor.class);

	        if (accessor != null && accessor.getSessionAttributes() != null) {
	            String tenantId = (String) accessor.getSessionAttributes().get("tenantId");
	            if (tenantId != null) {
	                TenantContext.setTenantId(tenantId); // ✅ Use your existing class
	            }
	        }

	        return message;
	    }
}
