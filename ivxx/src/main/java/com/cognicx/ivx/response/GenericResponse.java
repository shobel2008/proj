package com.cognicx.ivx.response;

import java.sql.Timestamp;
import java.util.Date;

public class GenericResponse {

	private String timestamp;
	private int status;
	private String error;
	private String message;
	private String path;
	private Object value;

	private String count;
	public GenericResponse() {
	}

	public GenericResponse(String message, String error) {
		this.message = message;
		this.error = error;
	}

	public GenericResponse(String message, String error,String path) {
		this.message = message;
		this.error = error;
		if (error.contains("fail") || error.contains("Fail")){
			this.status = 400;
		}
		if (error.contains("success") || error.equalsIgnoreCase("success")){
			this.status = 200;
		}
		Date date = new Date();
		long time = date.getTime();
		Timestamp ts = new Timestamp(time);
		this.timestamp = ts.toString();
		this.path=path;
		this.count = count;
	}

	public GenericResponse(GenericResponse genericResponse) {
		Date date = new Date();
		long time = date.getTime();
		Timestamp ts = new Timestamp(time);
		this.timestamp = ts.toString();
		this.status = genericResponse.status;
		this.error = genericResponse.error;
		this.message = genericResponse.message;
		this.path = genericResponse.path;
		this.value = genericResponse.value;
		this.count = genericResponse.count;
    }

    public String getCount() {
        return count;
    }

    public void setCount(String count) {
        this.count = count;
	}

	public String getTimestamp() {
		Date date = new Date();
		long time = date.getTime();
		Timestamp ts = new Timestamp(time);
		this.timestamp = ts.toString();
		return timestamp;
	}

	public void setTimestamp(String timestamp) {
		Date date = new Date();
		long time = date.getTime();
		Timestamp ts = new Timestamp(time);
		 if (timestamp.isEmpty() || timestamp.equalsIgnoreCase("null")) {
			 this.timestamp = ts.toString();
		 }
		 this.timestamp = timestamp;
	}

	public int getStatus() {
		return status;
	}

	public void setStatus(int status) {
		this.status = status;
	}

	public String getError() {
		return error;
	}

	public void setError(String error) {
		this.error = error;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	public String getPath() {
		return path;
	}

	public void setPath(String path) {
		this.path = path;
	}

	public Object getValue() {
		return value;
	}

	public void setValue(Object value) {
		this.value = value;
	}

}