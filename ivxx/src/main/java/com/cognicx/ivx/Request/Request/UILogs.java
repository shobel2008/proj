package com.cognicx.ivx.Request.Request;

public class UILogs {
    private String ringTime;
    private String pbxExt;

    private String crmData;

    private String uniqueId;

    public String getRingTime() {
        return ringTime;
    }

    public void setRingTime(String ringTime) {
        this.ringTime = ringTime;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getCrmData() {
        return crmData;
    }

    public void setCrmData(String crmData) {
        this.crmData = crmData;
    }

    public String getUniqueId() {
        return uniqueId;
    }

    public void setUniqueId(String uniqueId) {
        this.uniqueId = uniqueId;
    }

    @Override
    public String toString() {
        return "UILogs{" +
                "ringTime='" + ringTime + '\'' +
                ", pbxExt='" + pbxExt + '\'' +
                ", crmData='" + crmData + '\'' +
                ", uniqueId='" + uniqueId + '\'' +
                '}';
    }
}
