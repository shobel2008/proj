package com.cognicx.ivx.Request;

import lombok.Data;
import lombok.ToString;

import java.util.Set;



public class ChannelGroup {
	private String customerChannel;
    private String agentChannel;
    private String agentTranferChannel;
    private String channelOne;
    private String channelTwo;
    private String channelThree;

    private String channelFour;

    private String channelFive;


    private String bargainChannelId;

    private Set<String> channels;
    private boolean confOrTransfer;
    private boolean isAnsweredorNot;

    private boolean isCustomerConf;

    private boolean isSurvey;

    public boolean isSurvey() {
        return isSurvey;
    }

    public void setSurvey(boolean survey) {
        isSurvey = survey;
    }

    public boolean isCustomerConf() {
        return isCustomerConf;
    }

    public void setCustomerConf(boolean customerConf) {
        isCustomerConf = customerConf;
    }

    public String getCustomerChannel() {
        return customerChannel;
    }

    public void setCustomerChannel(String customerChannel) {
        this.customerChannel = customerChannel;
    }

    public String getAgentChannel() {
        return agentChannel;
    }

    public void setAgentChannel(String agentChannel) {
        this.agentChannel = agentChannel;
    }

    public String getAgentTranferChannel() {
        return agentTranferChannel;
    }

    public void setAgentTranferChannel(String agentTranferChannel) {
        this.agentTranferChannel = agentTranferChannel;
    }

    public String getChannelOne() {
        return channelOne;
    }

    public void setChannelOne(String channelOne) {
        this.channelOne = channelOne;
    }

    public String getChannelTwo() {
        return channelTwo;
    }

    public void setChannelTwo(String channelTwo) {
        this.channelTwo = channelTwo;
    }

    public String getChannelThree() {
        return channelThree;
    }

    public void setChannelThree(String channelThree) {
        this.channelThree = channelThree;
    }

    public String getChannelFour() {
        return channelFour;
    }

    public void setChannelFour(String channelFour) {
        this.channelFour = channelFour;
    }

    public String getChannelFive() {
        return channelFive;
    }

    public void setChannelFive(String channelFive) {
        this.channelFive = channelFive;
    }

    public String getBargainChannelId() {
        return bargainChannelId;
    }

    public void setBargainChannelId(String bargainChannelId) {
        this.bargainChannelId = bargainChannelId;
    }

    public Set<String> getChannels() {
        return channels;
    }

    public void setChannels(Set<String> channels) {
        this.channels = channels;
    }

    public boolean isConfOrTransfer() {
        return confOrTransfer;
    }

    public void setConfOrTransfer(boolean confOrTransfer) {
        this.confOrTransfer = confOrTransfer;
    }

    public boolean isAnsweredorNot() {
        return isAnsweredorNot;
    }

    public void setAnsweredorNot(boolean answeredorNot) {
        isAnsweredorNot = answeredorNot;
    }

    @Override
    public String toString() {
        return "ChannelGroup{" +
                "customerChannel='" + customerChannel + '\'' +
                ", agentChannel='" + agentChannel + '\'' +
                ", agentTranferChannel='" + agentTranferChannel + '\'' +
                ", channelOne='" + channelOne + '\'' +
                ", channelTwo='" + channelTwo + '\'' +
                ", channelThree='" + channelThree + '\'' +
                ", channelFour='" + channelFour + '\'' +
                ", channelFive='" + channelFive + '\'' +
                ", bargainChannelId='" + bargainChannelId + '\'' +
                ", channels=" + channels +
                ", confOrTransfer=" + confOrTransfer +
                ", isAnsweredorNot=" + isAnsweredorNot +
                ", isCustomerConf=" + isCustomerConf +
                '}';
    }
}
