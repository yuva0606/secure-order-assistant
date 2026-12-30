package com.example.secure_order_assistant.ai.controller;

import com.example.secure_order_assistant.ai.dto.ConversationMessageResponse;
import com.example.secure_order_assistant.ai.dto.ConversationResponse;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final CurrentUserProvider currentUserProvider;
    private final SessionService sessionService;

    public ConversationController(CurrentUserProvider currentUserProvider, SessionService sessionService) {
        this.currentUserProvider = currentUserProvider;
        this.sessionService = sessionService;
    }

    @GetMapping
    public List<ConversationResponse> getConversations() {
        String userId = String.valueOf(currentUserProvider.getCurrentUserId());
        String sessionPrefix = userId + ":";

        List<Session> sessions = sessionService.findByMetadata(
                SessionAttributes.PRINCIPAL_NAME,
                userId
        );

        List<ConversationResponse> conversations = new ArrayList<>();
        for (Session session : sessions) {
            if (!session.id().startsWith(sessionPrefix)) {
                continue;
            }

            String conversationId = session.id().substring(sessionPrefix.length());
            conversations.add(new ConversationResponse(
                    conversationId,
                    (String) session.metadata().get("title"),
                    session.createdAt(),
                    session.expiresAt()
            ));
        }

        return conversations;
    }

    @GetMapping("/{conversationId}/messages")
    public List<ConversationMessageResponse> getConversationMessages(
            @PathVariable String conversationId) {

        Session session = findOwnedSession(conversationId);
        List<SessionEvent> events = sessionService.getEvents(session.id());
        List<ConversationMessageResponse> messages = new ArrayList<>();

        for (SessionEvent event : events) {
            if (!event.hasMessage() || event.isSynthetic()) {
                continue;
            }

            MessageType messageType = event.getMessageType();
            if (messageType != MessageType.USER && messageType != MessageType.ASSISTANT) {
                continue;
            }

            Message message = event.getMessage();
            String content = message.getText();

            if (content == null || content.isBlank()) {
                continue;
            }

            messages.add(new ConversationMessageResponse(
                    event.getId(),
                    messageType.name(),
                    content,
                    event.getTimestamp()
            ));
        }

        return messages;
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Void> deleteConversation(@PathVariable String conversationId) {
        Session session = findOwnedSession(conversationId);
        sessionService.delete(session.id());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/expired/{before}")
    public String deleteExpiredConversations(@PathVariable Instant before) {
        int deleted = sessionService.deleteExpiredSessions(before);
        return deleted + (deleted == 1 ? " conversation is deleted" : " conversations are deleted");
    }

    private Session findOwnedSession(String conversationId) {
        String userId = String.valueOf(currentUserProvider.getCurrentUserId());
        String sessionId = userId + ":" + conversationId;
        Session session = sessionService.findById(sessionId);

        if (session == null ||
                !userId.equals(session.metadata().get(SessionAttributes.PRINCIPAL_NAME))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return session;
    }
}
