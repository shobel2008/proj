package com.cognicx.ivx.asterisk;

import org.asteriskjava.manager.action.ManagerAction;

public class AudioForkAction implements ManagerAction {

    private String channel;
    private String wsServer;
    private String options;
    private String command;

    public AudioForkAction() {}

    @Override
    public String getAction() {
        return "AudioFork";  // this must match your Asterisk module's AMI action name
    }

    @Override
    public String getActionId() {
        return null;
    }

    @Override
    public void setActionId(String actionId) {

    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getWsServer() {
        return wsServer;
    }

    public void setWsServer(String wsServer) {
        this.wsServer = wsServer;
    }

    public String getOptions() {
        return options;
    }

    public void setOptions(String options) {
        this.options = options;
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }
}

