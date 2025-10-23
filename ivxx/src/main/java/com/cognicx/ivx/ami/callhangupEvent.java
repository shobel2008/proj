package com.cognicx.ivx.ami;

import org.asteriskjava.manager.event.UserEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class callhangupEvent extends UserEvent{


	private static final Logger logger = LogManager.getLogger(callhangupEvent.class);

	private String calluid;



	private String productid;
	private String phone;
	private String appdata;
	private String hangupcause;
	private String campaingnname;

	public String getHangupcause() {
		return hangupcause;
	}

	public void setHangupcause(String hangupcause) {
		this.hangupcause = hangupcause;
	}


	public String getPhone() {
		logger.debug("Getting Phone number in Call Hang UP "+phone);
		return phone;
	}

	public void setPhone(String phone) {
		logger.debug("setting Phone Number in Call Hang UP"+phone);
		this.phone = phone;
	}

	public callhangupEvent(Object source) {
		super(source);
	}

	public String getCalluid() {
		logger.debug("Getting Call ID"+calluid);
		return calluid;
	}

	public void setCalluid(String calluid) {
		logger.debug("Setting Call ID");
		this.calluid = calluid;
	}

	public String getAppdata() {
		logger.debug("getting App Data in Call Hang UP"+appdata);
		return appdata;
	}

	public void setAppdata(String appdata) {
		logger.debug("Setting App Data in Call Hang UP "+appdata);
		this.appdata = appdata;
	}


	public String getCampaingnname() {
		return campaingnname;
	}

	public void setCampaingnname(String campaingnname) {
		this.campaingnname = campaingnname;
	}


	/**
	 *
	 */
	private static final long serialVersionUID = 1L;

	public String getProductid() {
		return productid;
	}

	public void setProductid(String productid) {
		this.productid = productid;
	}


}
