package com.cognicx.ivx.asterisk.customEvent;




import org.asteriskjava.manager.event.UserEvent;


public class direct_inbound_call extends UserEvent {
    private String callmode;
    private String linkedid;
    private String calleridname;
    private String channel;
    private String enterInSystem;
    private String language;
    private String privilege;
    private String connectedlinename;
    private int priority;
    private int channelstate;
    private String exten;
    private String inboundcallerchannelid;
    private String calleridnum;
    private String context;
    private String inboundDnid;
    private String status;
    private String customer;
    private String TenantId;
    private String skillset;

    private String port;

    private String lang;
    private String calluuid;

    public String getPort() {
        return port;
    }

    public void setPort(String port) {
        this.port = port;
    }

    public String getLang() {
        return lang;
    }

    public void setLang(String lang) {
        this.lang = lang;
    }

    public String getCalluuid() {
        return calluuid;
    }

    public void setCalluuid(String calluuid) {
        this.calluuid = calluuid;
    }

    public String getSkillset() {
        return skillset;
    }

    public void setSkillset(String skillset) {
        this.skillset = skillset;
    }

    public String getTenantId() {
		return TenantId;
	}

	public void setTenantId(String tenantId) {
		TenantId = tenantId;
	}

	public direct_inbound_call() {
        super("default"); // Or pass null if required by UserEvent
    }
    
    public direct_inbound_call(Object source) {
        super(source);
    }


    public String getCallmode() {
        return callmode;
    }

    public void setCallmode(String callmode) {
        this.callmode = callmode;
    }

    public String getLinkedid() {
        return linkedid;
    }

    public void setLinkedid(String linkedid) {
        this.linkedid = linkedid;
    }

    public String getCalleridname() {
        return calleridname;
    }

    public void setCalleridname(String calleridname) {
        this.calleridname = calleridname;
    }

    @Override
    public String getChannel() {
        return channel;
    }

    @Override
    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getEnterInSystem() {
        return enterInSystem;
    }

    public void setEnterInSystem(String enterInSystem) {
        this.enterInSystem = enterInSystem;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    @Override
    public String getPrivilege() {
        return privilege;
    }

    @Override
    public void setPrivilege(String privilege) {
        this.privilege = privilege;
    }

    public String getConnectedlinename() {
        return connectedlinename;
    }

    public void setConnectedlinename(String connectedlinename) {
        this.connectedlinename = connectedlinename;
    }

    @Override
    public Integer getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public int getChannelstate() {
        return channelstate;
    }

    public void setChannelstate(int channelstate) {
        this.channelstate = channelstate;
    }

    @Override
    public String getExten() {
        return exten;
    }

    @Override
    public void setExten(String exten) {
        this.exten = exten;
    }

    public String getInboundcallerchannelid() {
        return inboundcallerchannelid;
    }

    public void setInboundcallerchannelid(String inboundcallerchannelid) {
        this.inboundcallerchannelid = inboundcallerchannelid;
    }

    public String getCalleridnum() {
        return calleridnum;
    }

    public void setCalleridnum(String calleridnum) {
        this.calleridnum = calleridnum;
    }

    @Override
    public String getContext() {
        return context;
    }

    @Override
    public void setContext(String context) {
        this.context = context;
    }

    public String getInboundDnid() {
        return inboundDnid;
    }

    public void setInboundDnid(String inboundDnid) {
        this.inboundDnid = inboundDnid;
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

    @Override
    public String toString() {
        return "direct_inbound_call{" +
                "callmode='" + callmode + '\'' +
                ", linkedid='" + linkedid + '\'' +
                ", calleridname='" + calleridname + '\'' +
                ", channel='" + channel + '\'' +
                ", enterInSystem='" + enterInSystem + '\'' +
                ", language='" + language + '\'' +
                ", privilege='" + privilege + '\'' +
                ", connectedlinename='" + connectedlinename + '\'' +
                ", priority=" + priority +
                ", channelstate=" + channelstate +
                ", exten='" + exten + '\'' +
                ", inboundcallerchannelid='" + inboundcallerchannelid + '\'' +
                ", calleridnum='" + calleridnum + '\'' +
                ", context='" + context + '\'' +
                ", inboundDnid='" + inboundDnid + '\'' +
                ", status='" + status + '\'' +
                ", customer='" + customer + '\'' +
                ", TenantId='" + TenantId + '\'' +
                ", skillset='" + skillset + '\'' +
                ", port='" + port + '\'' +
                ", lang='" + lang + '\'' +
                ", calluuid='" + calluuid + '\'' +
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

