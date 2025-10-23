package com.cognicx.ivx.configuration.asterisk;

import org.asteriskjava.fastagi.AgiChannel;
import org.asteriskjava.fastagi.AgiException;
import org.asteriskjava.fastagi.AgiRequest;
import org.asteriskjava.fastagi.BaseAgiScript;

import java.util.Map;

public class DialHandler extends BaseAgiScript {

    @Override
    public void service(AgiRequest agiRequest, AgiChannel channel) throws AgiException {

        Map<String, String> val = agiRequest.getRequest();
        System.out.println("Value : "+val.values());

    }
}