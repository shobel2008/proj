package com.cognicx.ivx.Dto;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.ToString;


public class FinalCallStatus {

    private String callStatus;
    private String callStartTime;


    public FinalCallStatus(String status, String time) {
        this.callStatus = status;
        this.callStartTime = time;
    }

    public String getCallStatus() {
        return callStatus;
    }

    public void setCallStatus(String callStatus) {
        this.callStatus = callStatus;
    }

    public String getCallStartTime() {
        return callStartTime;
    }

    public void setCallStartTime(String callStartTime) {
        this.callStartTime = callStartTime;
    }

    @Override
    public String toString() {
        return "FinalCallStatus{" +
                "callStatus='" + callStatus + '\'' +
                ", callStartTime='" + callStartTime + '\'' +
                '}';
    }
}
