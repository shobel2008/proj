package com.cognicx.ivx.ami;

import com.cognicx.ivx.service.impl.CampaignServiceImpl;
import jakarta.transaction.Transactional;
import org.asteriskjava.manager.AbstractManagerEventListener;
import org.asteriskjava.manager.event.ManagerEvent;
import org.asteriskjava.manager.event.NewChannelEvent;
import org.asteriskjava.manager.event.UserEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;


public class AsteriskEventListener extends AbstractManagerEventListener {
	private static final Logger logger = LogManager.getLogger(CampaignServiceImpl.class);


	@Transactional
	protected void handleEvent(ManagerEvent event)
	{
		if(event instanceof NewChannelEvent)
		{
			NewChannelEvent newChannelEvent=(NewChannelEvent) event;
			String calluniqueId=newChannelEvent.getUniqueId();
			String callerNum=newChannelEvent.getConnectedLineNum();
			logger.info("received asterisk New Channel event");
			logger.debug("received asterisk event:::"+ calluniqueId+ "callerNum::  "+callerNum);
			AsteriskEvent asteriskevent=new AsteriskEvent();
			asteriskevent.setCalluniqueId(calluniqueId);
			asteriskevent.setCallerNum(callerNum);
	
		}else if(event instanceof UserEvent) {
			UserEvent userEvent=(UserEvent) event;
			logger.info("received asterisk User event:::"+ event);
		}
		else
		{
			logger.info("received asterisk event");
			logger.info("received asterisk event:::"+ event);
			
		}
		
	}

}
