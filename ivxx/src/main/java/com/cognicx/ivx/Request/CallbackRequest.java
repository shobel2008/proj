package com.cognicx.ivx.Request;

public class CallbackRequest {
    private String ID;
    private String SequenceID;
    private String ContactId;
    private String Originator;
    private String SkillsetID;
    private String SkillSet;
    private String OriginatedStamp;
    private String CreatedDate;

    public String getID() {
        return ID;
    }

    public void setID(String ID) {
        this.ID = ID;
    }

    public String getSequenceID() {
        return SequenceID;
    }

    public void setSequenceID(String sequenceID) {
        SequenceID = sequenceID;
    }

    public String getContactId() {
        return ContactId;
    }

    public void setContactId(String contactId) {
        ContactId = contactId;
    }

    public String getOriginator() {
        return Originator;
    }

    public void setOriginator(String originator) {
        Originator = originator;
    }

    public String getSkillsetID() {
        return SkillsetID;
    }

    public void setSkillsetID(String skillsetID) {
        SkillsetID = skillsetID;
    }

    public String getSkillSet() {
        return SkillSet;
    }

    public void setSkillSet(String skillSet) {
        SkillSet = skillSet;
    }

    public String getOriginatedStamp() {
        return OriginatedStamp;
    }

    public void setOriginatedStamp(String originatedStamp) {
        OriginatedStamp = originatedStamp;
    }

    public String getCreatedDate() {
        return CreatedDate;
    }

    public void setCreatedDate(String createdDate) {
        CreatedDate = createdDate;
    }

    @Override
    public String toString() {
        return "CallbackRequest{" +
                "ID='" + ID + '\'' +
                ", SequenceID='" + SequenceID + '\'' +
                ", ContactId='" + ContactId + '\'' +
                ", Originator='" + Originator + '\'' +
                ", SkillsetID='" + SkillsetID + '\'' +
                ", SkillSet='" + SkillSet + '\'' +
                ", OriginatedStamp='" + OriginatedStamp + '\'' +
                ", CreatedDate='" + CreatedDate + '\'' +
                '}';
    }
}
