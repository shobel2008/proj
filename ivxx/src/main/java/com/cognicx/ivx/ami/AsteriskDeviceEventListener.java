package com.cognicx.ivx.ami;

import jakarta.transaction.Transactional;
import org.asteriskjava.manager.AbstractManagerEventListener;
import org.asteriskjava.manager.event.DeviceStateChangeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;


public class AsteriskDeviceEventListener extends AbstractManagerEventListener{
	private static final Logger logger = LogManager.getLogger(AsteriskDeviceEventListener.class);

	@Transactional
	public void handleEvent(DeviceStateChangeEvent event)
	{
		 if(event instanceof DeviceStateChangeEvent) {
			logger.info("received asterisk Device state change event:::"+ event);
		}
		else
		{
			logger.info("received asterisk event");
			logger.info("received asterisk event:::"+ event);
			
		}
		
	}
}
