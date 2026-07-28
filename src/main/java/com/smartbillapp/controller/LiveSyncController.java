package com.smartbillapp.controller;

import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

import java.util.Map;

@Controller
public class LiveSyncController {

    @MessageMapping("/group/{groupId}/notify")
    @SendTo("/topic/group/{groupId}")
    public Map<String, Object> broadcastGroupUpdate(@DestinationVariable Long groupId, Map<String, Object> payload) {
        // Echoes event payload (e.g., eventType: "EXPENSE_ADDED", "VOTE_CAST") to group channel
        return payload;
    }
}