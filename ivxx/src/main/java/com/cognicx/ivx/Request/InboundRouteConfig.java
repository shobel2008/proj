package com.cognicx.ivx.Request;


import lombok.Data;
import lombok.ToString;


public class InboundRouteConfig {
    private String id;
    private String name;
    private String description;
    private String inboundDnid;
    private String inboundLocation;
    private String inboundDst;
    private String customerCode;
    private String status;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getInboundDnid() {
        return inboundDnid;
    }

    public void setInboundDnid(String inboundDnid) {
        this.inboundDnid = inboundDnid;
    }

    public String getInboundLocation() {
        return inboundLocation;
    }

    public void setInboundLocation(String inboundLocation) {
        this.inboundLocation = inboundLocation;
    }

    public String getInboundDst() {
        return inboundDst;
    }

    public void setInboundDst(String inboundDst) {
        this.inboundDst = inboundDst;
    }

    public String getCustomerCode() {
        return customerCode;
    }

    public void setCustomerCode(String customerCode) {
        this.customerCode = customerCode;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return "InboundRouteConfig{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", description='" + description + '\'' +
                ", inboundDnid='" + inboundDnid + '\'' +
                ", inboundLocation='" + inboundLocation + '\'' +
                ", inboundDst='" + inboundDst + '\'' +
                ", customerCode='" + customerCode + '\'' +
                ", status='" + status + '\'' +
                '}';
    }
}
