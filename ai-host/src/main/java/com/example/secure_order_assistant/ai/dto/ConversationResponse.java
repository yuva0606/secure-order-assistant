package com.example.secure_order_assistant.ai.dto;

import java.time.Instant;

public record ConversationResponse(String conversationId, String title, Instant createdAt, Instant expiresAt) {
}
