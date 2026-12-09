package com.example.secure_order_assistant.ai.controller;

import com.example.secure_order_assistant.ai.dto.ConversationMessageResponse;
import com.example.secure_order_assistant.ai.dto.ConversationResponse;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.springframework.ai.chat.messages.AssistantMessage;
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

    private CurrentUserProvider currentUserProvider;
    private SessionService sessionService;

    public ConversationController(CurrentUserProvider currentUserProvider, SessionService sessionService) {
        this.currentUserProvider = currentUserProvider;
        this.sessionService = sessionService;
    }

    @GetMapping()
    public List<ConversationResponse> getConversations() {
        List<Session> conversationList = sessionService.findByMetadata(
                SessionAttributes.PRINCIPAL_NAME,
                String.valueOf(currentUserProvider.getCurrentUserId())
        );

        List<ConversationResponse> list = new ArrayList<>();
        for (Session session : conversationList) {
            System.out.println("Session ID: " + session.id());
            System.out.println("Created At: " + session.createdAt());
            System.out.println("Expires At: " + session.expiresAt());
            list.add(new ConversationResponse(session.id(), (String) session.metadata().get("title"), session.createdAt(), session.expiresAt()));
        }


//        List<SessionEvent> events = sessionService.getEvents(conversationList.get(0).id());
//
//        for (SessionEvent event : events) {
//
//            System.out.println("---------Event----------- : ");
//
//            System.out.println("event.getId() - " + event.getId());
//            System.out.println("event.getType() - " + event.getType());
//            System.out.println("event.hasMessage() - " + event.hasMessage());
//            System.out.println("event.getPayload() - " + event.getPayload());
//            System.out.println("event.getMetadata() - " + event.getMetadata());
//
//            if (event.hasMessage()) {
//                System.out.println("event.getMessageType() - " + event.getMessageType());
//                System.out.println("event.getMessage() - " + event.getMessage());
//            }
//
//            System.out.println("event.hasToolCalls() - " + event.hasToolCalls());
//            System.out.println("event.isSynthetic() - " + event.isSynthetic());
//
//        }

        return list;
    }

    @GetMapping("/{conversationId}/messages")
    public List<ConversationMessageResponse> getConversationMessages(
            @PathVariable String conversationId) {

        Long userId = currentUserProvider.getCurrentUserId();

        // 1. Find the session
        Session session = sessionService.findById(conversationId);

        // 2. Verify ownership
        if (session == null ||
                !String.valueOf(userId).equals(
                        session.metadata().get(SessionAttributes.PRINCIPAL_NAME))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        // 3. Retrieve the complete event log
        List<SessionEvent> events = sessionService.getEvents(session.id());

        // 4. Transform events into our API response
        List<ConversationMessageResponse> messages = new ArrayList<>();

        for (SessionEvent event : events) {

            Message message = event.getMessage();

            System.out.println("Message class: " + message.getClass());
            System.out.println("Message text: " + message.getText());

            if (message instanceof AssistantMessage assistantMessage) {
                System.out.println("Assistant content: " + assistantMessage.getText());
                System.out.println("Assistant metadata: " + assistantMessage.getMetadata());
                System.out.println("Tool calls: " + assistantMessage.getToolCalls());
            }

            if (!event.hasMessage() || event.isSynthetic()) {
                continue;
            }

            MessageType messageType = event.getMessageType();

            if (messageType != MessageType.USER &&
                    messageType != MessageType.ASSISTANT) {
                continue;
            }

            String content = event.getMessage().getText();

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
        Long userId = currentUserProvider.getCurrentUserId();

        Session session = sessionService.findById(conversationId);

        if (session == null ||
                !String.valueOf(userId).equals(
                        session.metadata().get(SessionAttributes.PRINCIPAL_NAME))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        sessionService.delete(conversationId);

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/expired/{before}")
    public String deleteExpiredConversations(@PathVariable Instant before) {
        int deleted = sessionService.deleteExpiredSessions(before);

        return deleted + deleted <= 1 ? "is " : "are " + "deleted";
    }
}
