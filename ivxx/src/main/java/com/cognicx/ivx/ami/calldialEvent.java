package com.cognicx.ivx.ami;

import org.asteriskjava.manager.event.UserEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class calldialEvent extends UserEvent{


	private static final Logger logger = LogManager.getLogger(calldialEvent.class);
	private String calluid;
	private String productid;
	private String phone;
	private String appdata;
	private String campaingnname;

	public String getProductid() {
		logger.info("Getting Product ID "+productid);
		return productid;
	}

	public void setProductid(String productid) {
		logger.info("setting Product ID "+productid);
		this.productid = productid;
	}

	public String getPhone() {
		logger.debug("Getting Phone number "+phone);
		return phone;
	}

	public void setPhone(String phone) {
		logger.debug("setting Phone Number "+phone);
		this.phone = phone;
	}

	public calldialEvent(Object source) {
		super(source);
	}

	public String getCalluid() {
		logger.debug("Getting Call ID"+calluid);
		return calluid;
	}

	public void setCalluid(String calluid) {
		logger.info("Setting Call ID");
		this.calluid = calluid;
	}

	public String getAppdata() {
		logger.debug("getting App Data "+appdata);
		return appdata;
	}

	public void setAppdata(String appdata) {
		logger.debug("Setting App Data "+appdata);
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



}
