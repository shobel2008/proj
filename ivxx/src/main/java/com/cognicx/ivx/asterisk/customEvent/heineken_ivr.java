package com.cognicx.ivx.asterisk.customEvent;

import org.asteriskjava.manager.event.UserEvent;

public class heineken_ivr extends UserEvent{
	 private String status;
	    private String customer;

	    private String inboundcallerchannelid;

	    private String inbound_dnid;

	    private String callmode;

	    private String enter_in_system;

	    public heineken_ivr(Object source) {
	        super(source);
	    }

	    public String getStatus() {
	        return status;
	    }

	    public void setStatus(String status) {
	        this.status = status;
	    }

	    public String getCustomer() {
	        return customer;
	    }

	    public void setCustomer(String customer) {
	        this.customer = customer;
	    }

	    public String getInboundcallerchannelid() {
	        return inboundcallerchannelid;
	    }

	    public void setInboundcallerchannelid(String inboundcallerchannelid) {
	        this.inboundcallerchannelid = inboundcallerchannelid;
	    }

	    public String getInbound_dnid() {
	        return inbound_dnid;
	    }

	    public void setInbound_dnid(String inbound_dnid) {
	        this.inbound_dnid = inbound_dnid;
	    }

	    public String getCallmode() {
	        return callmode;
	    }

	    public void setCallmode(String callmode) {
	        this.callmode = callmode;
	    }

	    public String getEnter_in_system() {
	        return enter_in_system;
	    }

	    public void setEnter_in_system(String enter_in_system) {
	        this.enter_in_system = enter_in_system;
	    }

	    @Override
	    public String toString() {
	        return "heineken_ivr{" +
	                "status='" + status + '\'' +
	                ", customer='" + customer + '\'' +
	                ", inboundcallerchannelid='" + inboundcallerchannelid + '\'' +
	                ", inbound_dnid='" + inbound_dnid + '\'' +
	                ", callmode='" + callmode + '\'' +
	                ", enter_in_system='" + enter_in_system + '\'' +
	                ", connectedLineNum='" + connectedLineNum + '\'' +
	                ", connectedLineName='" + connectedLineName + '\'' +
	                ", priority=" + priority +
	                ", channelState=" + channelState +
	                ", channelStateDesc='" + channelStateDesc + '\'' +
	                ", exten='" + exten + '\'' +
	                ", callerIdNum='" + callerIdNum + '\'' +
	                ", callerIdName='" + callerIdName + '\'' +
	                ", context='" + context + '\'' +
	                ", source=" + source +
	                '}';
	    }
}
