package com.cognicx.ivx.Request;

public class QueueDetails {

    private String skillName;
    private String forceACW;
    private String forceACWSec;

    private String forceAnswerSec;

    private String noAnswer;

    public String getForceAnswerSec() {
        return forceAnswerSec;
    }

    public void setForceAnswerSec(String forceAnswerSec) {
        this.forceAnswerSec = forceAnswerSec;
    }

    public String getNoAnswer() {
        return noAnswer;
    }

    public void setNoAnswer(String noAnswer) {
        this.noAnswer = noAnswer;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public String getForceACW() {
        return forceACW;
    }

    public void setForceACW(String forceACW) {
        this.forceACW = forceACW;
    }

    public String getForceACWSec() {
        return forceACWSec;
    }

    public void setForceACWSec(String forceACWSec) {
        this.forceACWSec = forceACWSec;
    }
}
