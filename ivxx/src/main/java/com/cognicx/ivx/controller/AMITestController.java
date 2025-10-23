package com.cognicx.ivx.controller;


import com.cognicx.ivx.Request.ChannelRequest;
import com.cognicx.ivx.Request.SipMessageRequest;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import org.asteriskjava.manager.ManagerConnection;
import org.asteriskjava.manager.action.AgiAction;
import org.asteriskjava.manager.action.CommandAction;
import org.asteriskjava.manager.action.MessageSendAction;
import org.asteriskjava.manager.action.PJSIPNotifyAction;
import org.asteriskjava.manager.response.ManagerResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@CrossOrigin
@RequestMapping("/ami")
public class AMITestController {
    @Autowired
    private ManagerConnection managerConnection;

    @PostMapping("/playPrompt")
    public ResponseEntity<String> playPrompt(@RequestBody ChannelRequest req) {
        try {
            AgiAction agiAction = new AgiAction();
            agiAction.setChannel(req.getChannel());
            agiAction.setCommand("Playback acd_holdmusic");
            agiAction.setCommandId("Play_" + UUID.randomUUID());
            agiAction.setActionId(UUID.randomUUID().toString());

            ManagerResponse response = managerConnection.sendAction(agiAction, 5000);
            return ResponseEntity.ok("Response: " + response.toString() + " | Msg: " + response.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    @PostMapping("/stopMusic")
    public ResponseEntity<String> stopMusic(@RequestBody ChannelRequest req) {
        try {
            AgiAction agi = new AgiAction();
            agi.setChannel(req.getChannel());
            agi.setCommand("StopMusicOnHold"); // no 'EXEC'
            agi.setCommandId("StopMOH_" + UUID.randomUUID());
            agi.setActionId(UUID.randomUUID().toString());


            ManagerResponse response = managerConnection.sendAction(agi, 3000);
            return ResponseEntity.ok("Response: " + response.toString() + " | Msg: " + response.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }


}
