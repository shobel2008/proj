package com.cognicx.ivx.model;

import java.io.Serializable;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.Date;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;


/**
 * The persistent class for the user_report_map database table.
 * 
 */
@Entity
@Table(name = "token_details", schema = "ivx")
@NamedQuery(name="TokenDetails.findAll", query="SELECT td FROM TokenDetails td")
public class TokenDetails implements Serializable {
	
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy=GenerationType.IDENTITY)
	@Column(name="AUTOGEN_TOKEN_DETAILS_ID")
	private BigInteger autogenTokenDetailsId;	
	
	@Column(name="EMPLOYEE_ID")
	private String employeeId;
	
	@Column(name="TOKEN")
	private String token;
	
	@Column(name="REFRESH_TOKEN")
	private String refreshToken;
	
	@Column(name="EXPIRY_DATE")
	private Timestamp expiryDate;
	
	@Column(name="EXPIRY_SECONDS")
	private int expirySeconds;

	@CreationTimestamp
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "REC_ADD_DT", updatable = false, nullable = false)
	private Date recAddDt;
	@UpdateTimestamp
	@Temporal(TemporalType.TIMESTAMP)
	@Column(name = "REC_UPDATE_DT", nullable = false)
	private Date recUpdateDt;
	
	@Column(name="STATUS")
	private String status;
	
	@Column(name="CREATED_BY")
	private String createdBy;
	
	@Column(name="UPDATED_BY")
	private String updatedBy;
	
	public BigInteger getAutogenTokenDetailsId() {
		return autogenTokenDetailsId;
	}

	public void setAutogenTokenDetailsId(BigInteger autogenTokenDetailsId) {
		this.autogenTokenDetailsId = autogenTokenDetailsId;
	}

	public String getEmployeeId() {
		return employeeId;
	}

	public void setEmployeeId(String employeeId) {
		this.employeeId = employeeId;
	}

	public String getToken() {
		return token;
	}

	public void setToken(String token) {
		this.token = token;
	}

	public String getRefreshToken() {
		return refreshToken;
	}

	public void setRefreshToken(String refreshToken) {
		this.refreshToken = refreshToken;
	}

	public Timestamp getExpiryDate() {
		return expiryDate;
	}

	public void setExpiryDate(Timestamp expiryDate) {
		this.expiryDate = expiryDate;
	}

	public int getExpirySeconds() {
		return expirySeconds;
	}

	public void setExpirySeconds(int expirySeconds) {
		this.expirySeconds = expirySeconds;
	}

	public Date getRecAddDt() {
		return recAddDt;
	}

	public void setRecAddDt(Date recAddDt) {
		this.recAddDt = recAddDt;
	}

	public Date getRecUpdateDt() {
		return recUpdateDt;
	}

	public void setRecUpdateDt(Date recUpdateDt) {
		this.recUpdateDt = recUpdateDt;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(String createdBy) {
		this.createdBy = createdBy;
	}

	public String getUpdatedBy() {
		return updatedBy;
	}

	public void setUpdatedBy(String updatedBy) {
		this.updatedBy = updatedBy;
	}
	
}
