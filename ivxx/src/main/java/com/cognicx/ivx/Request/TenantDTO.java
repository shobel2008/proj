package com.cognicx.ivx.Request;

public class TenantDTO {
    private String label;
    private String tenantId;

    public TenantDTO(String name, String tenantId) {

        this.label = name;
        this.tenantId = tenantId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    @Override
    public String toString() {
        return "TenantDTO{" +
                "label='" + label + '\'' +
                ", tenantId='" + tenantId + '\'' +
                '}';
    }
}
