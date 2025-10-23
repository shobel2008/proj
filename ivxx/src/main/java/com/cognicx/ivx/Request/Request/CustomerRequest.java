package com.cognicx.ivx.Request.Request;

import com.cognicx.ivx.model.AuditFields;


public class CustomerRequest extends AuditFields {
    private String customerId;
    private String firstName;
    private String sipId;
    private String lastName;
    private String whatsappNumber;
    private String mobileNumber;
    private String emailId;
    private String smId;
    private String altGuarantorNumber;
    private String city;
    private String customerAddress;
    private String segment;
    private double dueAmount;
    private String dueDate;
    private int aging;
    private String delinquentDebtAmount;
    private String customerCategory;
    private boolean stickyNotes;
    private String comments;
    private String dispositionReason;
    private String tenantId;

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getSipId() {
        return sipId;
    }

    public void setSipId(String sipId) {
        this.sipId = sipId;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getWhatsappNumber() {
        return whatsappNumber;
    }

    public void setWhatsappNumber(String whatsappNumber) {
        this.whatsappNumber = whatsappNumber;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public String getEmailId() {
        return emailId;
    }

    public void setEmailId(String emailId) {
        this.emailId = emailId;
    }

    public String getSmId() {
        return smId;
    }

    public void setSmId(String smId) {
        this.smId = smId;
    }

    public String getAltGuarantorNumber() {
        return altGuarantorNumber;
    }

    public void setAltGuarantorNumber(String altGuarantorNumber) {
        this.altGuarantorNumber = altGuarantorNumber;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getCustomerAddress() {
        return customerAddress;
    }

    public void setCustomerAddress(String customerAddress) {
        this.customerAddress = customerAddress;
    }

    public String getSegment() {
        return segment;
    }

    public void setSegment(String segment) {
        this.segment = segment;
    }

    public double getDueAmount() {
        return dueAmount;
    }

    public void setDueAmount(double dueAmount) {
        this.dueAmount = dueAmount;
    }

    public String getDueDate() {
        return dueDate;
    }

    public void setDueDate(String dueDate) {
        this.dueDate = dueDate;
    }

    public int getAging() {
        return aging;
    }

    public void setAging(int aging) {
        this.aging = aging;
    }

    public String getDelinquentDebtAmount() {
        return delinquentDebtAmount;
    }

    public void setDelinquentDebtAmount(String delinquentDebtAmount) {
        this.delinquentDebtAmount = delinquentDebtAmount;
    }

    public String getCustomerCategory() {
        return customerCategory;
    }

    public void setCustomerCategory(String customerCategory) {
        this.customerCategory = customerCategory;
    }

    public boolean isStickyNotes() {
        return stickyNotes;
    }

    public void setStickyNotes(boolean stickyNotes) {
        this.stickyNotes = stickyNotes;
    }

    public String getComments() {
        return comments;
    }

    public void setComments(String comments) {
        this.comments = comments;
    }

    public String getDispositionReason() {
        return dispositionReason;
    }

    public void setDispositionReason(String dispositionReason) {
        this.dispositionReason = dispositionReason;
    }
}
