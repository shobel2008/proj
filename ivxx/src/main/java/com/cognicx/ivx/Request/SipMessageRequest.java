package com.cognicx.ivx.Request;

import lombok.Data;
import lombok.ToString;

@ToString
@Data
public class SipMessageRequest {

    private String type;     // "MESSAGE" or "NOTIFY"
    private String to;       // SIP endpoint or user (e.g., 1001)
    private String content;

    // message body


    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTo() {
        return to;
    }

    public void setTo(String to) {
        this.to = to;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
