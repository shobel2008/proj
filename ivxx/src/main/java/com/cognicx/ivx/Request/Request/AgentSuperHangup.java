package com.cognicx.ivx.Request.Request;

public class AgentSuperHangup {
    private String pbxExt;
    private String crmuuid;

    private String asteriskResponse;

    public String getAsteriskResponse() {
        return asteriskResponse;
    }

    public void setAsteriskResponse(String asteriskResponse) {
        this.asteriskResponse = asteriskResponse;
    }

    public String getPbxExt() {
        return pbxExt;
    }

    public void setPbxExt(String pbxExt) {
        this.pbxExt = pbxExt;
    }

    public String getCrmuuid() {
        return crmuuid;
    }

    public void setCrmuuid(String crmuuid) {
        this.crmuuid = crmuuid;
    }

    @Override
    public String toString() {
        return "AgentSuperHangup{" +
                "pbxExt='" + pbxExt + '\'' +
                ", crmuuid='" + crmuuid + '\'' +
                ", asteriskResponse='" + asteriskResponse + '\'' +
                '}';
    }
}
