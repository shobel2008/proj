package com.cognicx.ivx.Dto;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;

public class DynamicContactDetDto {
    private String contactId;
    private String campaignId;
    private String campaignName;
    private String actionId;
    private String customerMobileNumber;
    private String language;
    private String subskill_set;
    private String callRetryCount;
    private String updatedDate;
    private String callStatus;
    private String failureReason;
    private BigInteger historyId;
    private Map<String,String> mapDynamicFields;
    private List<String> dynamickeyList;
    private String agent_userid;
    private String tenantId;

    private String disposition;

    private String upload_history_id;
    private String outerCallerId;

    private String dueAmount;
    private String dueDate;

    private String last4digits;
    private String productId;

    private String callUniqueId;

    // No-argument constructor added here
    public DynamicContactDetDto() {
    }

    public DynamicContactDetDto(String actionId, String customerMobileNumber, String campaignId, String callStatus, String tenantId) {
        this.actionId = actionId;
        this.customerMobileNumber = customerMobileNumber;
        this.campaignId = campaignId;
        this.callStatus = callStatus;
        this.tenantId = tenantId;
    }

    public String getTenantId() {
        return tenantId;
    }
    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getCallUniqueId() {
        return callUniqueId;
    }
    public void setCallUniqueId(String callUniqueId) {
        this.callUniqueId = callUniqueId;
    }

    public String getDueAmount() {
        return dueAmount;
    }
    public void setDueAmount(String dueAmount) {
        this.dueAmount = dueAmount;
    }

    public String getDueDate() {
        return dueDate;
    }
    public void setDueDate(String dueDate) {
        this.dueDate = dueDate;
    }

    public String getLast4digits() {
        return last4digits;
    }
    public void setLast4digits(String last4digits) {
        this.last4digits = last4digits;
    }

    public String getProductId() {
        return productId;
    }
    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getOuterCallerId() {
        return outerCallerId;
    }
    public void setOuterCallerId(String outerCallerId) {
        this.outerCallerId = outerCallerId;
    }

    public String getUpload_history_id() {
        return upload_history_id;
    }
    public void setUpload_history_id(String upload_history_id) {
        this.upload_history_id = upload_history_id;
    }

    public String getDisposition() {
        return disposition;
    }
    public void setDisposition(String disposition) {
        this.disposition = disposition;
    }

    public List<String> getDynamickeyList() {
        return dynamickeyList;
    }
    public void setDynamickeyList(List<String> dynamickeyList) {
        this.dynamickeyList = dynamickeyList;
    }

    public String getAgent_userid() {
        return agent_userid;
    }
    public void setAgent_userid(String agent_userid) {
        this.agent_userid = agent_userid;
    }

    public Map<String, String> getMapDynamicFields() {
        return mapDynamicFields;
    }
    public void setMapDynamicFields(Map<String, String> mapDynamicFields) {
        this.mapDynamicFields = mapDynamicFields;
    }

    public String getContactId() {
        return contactId;
    }
    public void setContactId(String contactId) {
        this.contactId = contactId;
    }

    public String getCampaignId() {
        return campaignId;
    }
    public void setCampaignId(String campaignId) {
        this.campaignId = campaignId;
    }

    public String getCampaignName() {
        return campaignName;
    }
    public void setCampaignName(String campaignName) {
        this.campaignName = campaignName;
    }

    public String getActionId() {
        return actionId;
    }
    public void setActionId(String actionId) {
        this.actionId = actionId;
    }

    public String getCustomerMobileNumber() {
        return customerMobileNumber;
    }
    public void setCustomerMobileNumber(String customerMobileNumber) {
        this.customerMobileNumber = customerMobileNumber;
    }

    public String getLanguage() {
        return language;
    }
    public void setLanguage(String language) {
        this.language = language;
    }

    public String getSubskill_set() {
        return subskill_set;
    }
    public void setSubskill_set(String subskill_set) {
        this.subskill_set = subskill_set;
    }

    public String getCallRetryCount() {
        return callRetryCount;
    }
    public void setCallRetryCount(String callRetryCount) {
        this.callRetryCount = callRetryCount;
    }

    public String getUpdatedDate() {
        return updatedDate;
    }
    public void setUpdatedDate(String updatedDate) {
        this.updatedDate = updatedDate;
    }

    public String getCallStatus() {
        return callStatus;
    }
    public void setCallStatus(String callStatus) {
        this.callStatus = callStatus;
    }

    public String getFailureReason() {
        return failureReason;
    }
    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public BigInteger getHistoryId() {
        return historyId;
    }
    public void setHistoryId(BigInteger historyId) {
        this.historyId = historyId;
    }

    @Override
    public String toString() {
        return "DynamicContactDetDto [contactId=" + contactId + ", campaignId=" + campaignId + ", campaignName="
                + campaignName + ", actionId=" + actionId + ", customerMobileNumber=" + customerMobileNumber
                + ", language=" + language + ", subskill_set=" + subskill_set + ", callRetryCount=" + callRetryCount
                + ", updatedDate=" + updatedDate + ", callStatus=" + callStatus + ", failureReason=" + failureReason
                + ", historyId=" + historyId + ", mapDynamicFields=" + mapDynamicFields + ", dynamickeyList="
                + dynamickeyList + ", agent_userid=" + agent_userid + ", disposition=" + disposition
                + ", upload_history_id=" + upload_history_id + ", outerCallerId=" + outerCallerId + ", dueAmount="
                + dueAmount + ", dueDate=" + dueDate + ", last4digits=" + last4digits + ", productId=" + productId
                + ", callUniqueId=" + callUniqueId + "]";
    }
}
