package com.cognicx.ivx.response;

import java.util.List;

public class LeadDelinquentResponse {
    private List<String> key;
    private List<LeadResponse> value;

    public List<String> getKey() {
        return key;
    }

    public void setKey(List<String> key) {
        this.key = key;
    }

    public List<LeadResponse> getValue() {
        return value;
    }

    public void setValue(List<LeadResponse> value) {
        this.value = value;
    }
}
