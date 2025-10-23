package com.cognicx.ivx.asterisk.customEvent;

import lombok.Data;
import org.asteriskjava.manager.event.ManagerEvent;


public class UserEventConnectAgent extends ManagerEvent {
    private String callmode;
    private String linkedid;
    private String calleridname;
    private String campaignid;
    private String channel;
    private String language;
    private String exten;
    private String calleridnum;
    private String context;
    private String actionid;
    private String callconnect;
    private String connectedlinenum;
    private String uniqueid;
    private String channelstatedesc;
    private String calluniqueid;
    private String connectedlinename;
    private Integer priority;
    private String channelstate;
    private String connectedagent;
    private String accountcode;
    private String userevent;
    private String queue;
    private String customer;

    public UserEventConnectAgent(Object source) {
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

    public String getCampaignid() {
        return campaignid;
    }

    public void setCampaignid(String campaignid) {
        this.campaignid = campaignid;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    @Override
    public String getExten() {
        return exten;
    }

    @Override
    public void setExten(String exten) {
        this.exten = exten;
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

    public String getActionid() {
        return actionid;
    }

    public void setActionid(String actionid) {
        this.actionid = actionid;
    }

    public String getCallconnect() {
        return callconnect;
    }

    public void setCallconnect(String callconnect) {
        this.callconnect = callconnect;
    }

    public String getConnectedlinenum() {
        return connectedlinenum;
    }

    public void setConnectedlinenum(String connectedlinenum) {
        this.connectedlinenum = connectedlinenum;
    }

    public String getUniqueid() {
        return uniqueid;
    }

    public void setUniqueid(String uniqueid) {
        this.uniqueid = uniqueid;
    }

    public String getChannelstatedesc() {
        return channelstatedesc;
    }

    public void setChannelstatedesc(String channelstatedesc) {
        this.channelstatedesc = channelstatedesc;
    }

    public String getCalluniqueid() {
        return calluniqueid;
    }

    public void setCalluniqueid(String calluniqueid) {
        this.calluniqueid = calluniqueid;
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

    @Override
    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public String getChannelstate() {
        return channelstate;
    }

    public void setChannelstate(String channelstate) {
        this.channelstate = channelstate;
    }

    public String getConnectedagent() {
        return connectedagent;
    }

    public void setConnectedagent(String connectedagent) {
        this.connectedagent = connectedagent;
    }

    public String getAccountcode() {
        return accountcode;
    }

    public void setAccountcode(String accountcode) {
        this.accountcode = accountcode;
    }

    public String getUserevent() {
        return userevent;
    }

    public void setUserevent(String userevent) {
        this.userevent = userevent;
    }

    public String getQueue() {
        return queue;
    }

    public void setQueue(String queue) {
        this.queue = queue;
    }

    public String getCustomer() {
        return customer;
    }

    public void setCustomer(String customer) {
        this.customer = customer;
    }

    @Override
    public String toString() {
        return "UserEventConnectAgent{" +
                "callmode='" + callmode + '\'' +
                ", linkedid='" + linkedid + '\'' +
                ", calleridname='" + calleridname + '\'' +
                ", campaignid='" + campaignid + '\'' +
                ", channel='" + channel + '\'' +
                ", language='" + language + '\'' +
                ", exten='" + exten + '\'' +
                ", calleridnum='" + calleridnum + '\'' +
                ", context='" + context + '\'' +
                ", actionid='" + actionid + '\'' +
                ", callconnect='" + callconnect + '\'' +
                ", connectedlinenum='" + connectedlinenum + '\'' +
                ", uniqueid='" + uniqueid + '\'' +
                ", channelstatedesc='" + channelstatedesc + '\'' +
                ", calluniqueid='" + calluniqueid + '\'' +
                ", connectedlinename='" + connectedlinename + '\'' +
                ", priority=" + priority +
                ", channelstate='" + channelstate + '\'' +
                ", connectedagent='" + connectedagent + '\'' +
                ", accountcode='" + accountcode + '\'' +
                ", userevent='" + userevent + '\'' +
                ", queue='" + queue + '\'' +
                ", customer='" + customer + '\'' +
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
