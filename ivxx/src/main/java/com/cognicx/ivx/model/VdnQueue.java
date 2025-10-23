package com.cognicx.ivx.model;

public class VdnQueue {
    private String skillName;

    private String vdnQueueId;

    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }


    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public String getVdnQueueId() {
        return vdnQueueId;
    }

    public void setVdnQueueId(String vdnQueueId) {
        this.vdnQueueId = vdnQueueId;
    }

    @Override
    public String toString() {
        return "VdnQueue{" +
                "skillName='" + skillName + '\'' +
                ", vdnQueueId='" + vdnQueueId + '\'' +
                '}';
    }
}
