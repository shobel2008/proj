package com.cognicx.ivx.Request.Request;


public class AiAgentTransferRequest {
    private Long id;
    private Boolean transferFlag;
    private String sipTrunk;
    private String trunkType;
    private String customerId;
    private String transferVdn;
    private String callUuid;
    private String audioSocketChannelId;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Boolean getTransferFlag() {
        return transferFlag;
    }

    public void setTransferFlag(Boolean transferFlag) {
        this.transferFlag = transferFlag;
    }

    public String getSipTrunk() {
        return sipTrunk;
    }

    public void setSipTrunk(String sipTrunk) {
        this.sipTrunk = sipTrunk;
    }

    public String getTrunkType() {
        return trunkType;
    }

    public void setTrunkType(String trunkType) {
        this.trunkType = trunkType;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getTransferVdn() {
        return transferVdn;
    }

    public void setTransferVdn(String transferVdn) {
        this.transferVdn = transferVdn;
    }

    public String getCallUuid() {
        return callUuid;
    }

    public void setCallUuid(String callUuid) {
        this.callUuid = callUuid;
    }

    public String getAudioSocketChannelId() {
        return audioSocketChannelId;
    }

    public void setAudioSocketChannelId(String audioSocketChannelId) {
        this.audioSocketChannelId = audioSocketChannelId;
    }

    @Override
    public String toString() {
        return "AiAgentTransferRequest{" +
                "id=" + id +
                ", transferFlag=" + transferFlag +
                ", sipTrunk='" + sipTrunk + '\'' +
                ", trunkType='" + trunkType + '\'' +
                ", customerId='" + customerId + '\'' +
                ", transferVdn='" + transferVdn + '\'' +
                ", callUuid='" + callUuid + '\'' +
                ", audioSocketChannelId='" + audioSocketChannelId + '\'' +
                '}';
    }
}