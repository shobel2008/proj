package com.cognicx.ivx.queue;

import com.cognicx.ivx.Dto.CallQueue;
import com.cognicx.ivx.Request.MessageAgent;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;


public interface QueueService {
    String pushToQueue(CallQueue callQueue);

    String pushToQueueAgent(MessageAgent agent) ;

    String checkCallInQueueorToAgent(CallQueue callQueue);

    String removeChannelId(String channel, String queueName,String tenantId) ;
}
