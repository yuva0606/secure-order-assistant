package com.example.secure_order_assistant.ai.dto;

import java.time.Instant;

public record ConversationMessageResponse(
        String eventId,
        String role,
        String content,
        Instant timestamp
) {}
