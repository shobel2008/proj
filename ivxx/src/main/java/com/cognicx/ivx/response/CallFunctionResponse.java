package com.cognicx.ivx.response;

public class CallFunctionResponse {
    private String hangUpactionId;
    private String spyStatus;

    public String getHangUpactionId() {
        return hangUpactionId;
    }

    public void setHangUpactionId(String hangUpactionId) {
        this.hangUpactionId = hangUpactionId;
    }

    public String getSpyStatus() {
        return spyStatus;
    }

    public void setSpyStatus(String spyStatus) {
        this.spyStatus = spyStatus;
    }

    @Override
    public String toString() {
        return "CallFunctionResponse{" +
                "hangUpactionId='" + hangUpactionId + '\'' +
                ", spyStatus='" + spyStatus + '\'' +
                '}';
    }
}
