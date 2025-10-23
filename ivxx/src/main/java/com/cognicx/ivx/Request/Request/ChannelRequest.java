package com.cognicx.ivx.Request.Request;

// ChannelRequest.java
public class ChannelRequest {
    private String channel;     // e.g., PJSIP/4070
    private String promptFile;  // For playPrompt only, e.g., "welcome"

    // Getters & Setters
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getPromptFile() { return promptFile; }
    public void setPromptFile(String promptFile) { this.promptFile = promptFile; }
}
