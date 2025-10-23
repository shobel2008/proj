package com.cognicx.ivx.Request.Request;

public class ConsultAgentRequest {
    private String confId;
    private String agentExt;
    private String fromExt;

    private String type;

    private String customerNo;

    private String actionId;

    public String getConfId() {
        return confId;
    }

    public void setConfId(String confId) {
        this.confId = confId;
    }

    public String getAgentExt() {
        return agentExt;
    }

    public void setAgentExt(String agentExt) {
        this.agentExt = agentExt;
    }

    public String getFromExt() {
        return fromExt;
    }

    public void setFromExt(String fromExt) {
        this.fromExt = fromExt;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getCustomerNo() {
        return customerNo;
    }

    public void setCustomerNo(String customerNo) {
        this.customerNo = customerNo;
    }

    public String getActionId() {
        return actionId;
    }

    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    @Override
    public String toString() {
        return "ConsultAgentRequest{" +
                "confId='" + confId + '\'' +
                ", agentExt='" + agentExt + '\'' +
                ", fromExt='" + fromExt + '\'' +
                ", type='" + type + '\'' +
                ", customerNo='" + customerNo + '\'' +
                ", actionId='" + actionId + '\'' +
                '}';
    }
}
