package com.example.secure_order_assistant.ai.controller;

import com.example.secure_order_assistant.ai.dto.ConversationMessageResponse;
import com.example.secure_order_assistant.ai.dto.ConversationResponse;
import com.example.secure_order_assistant.security.CurrentUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConversationControllerTest {

    private CurrentUserProvider currentUserProvider;
    private SessionService sessionService;
    private ConversationController controller;

    @BeforeEach
    void setUp() {
        currentUserProvider = mock(CurrentUserProvider.class);
        sessionService = mock(SessionService.class);
        controller = new ConversationController(currentUserProvider, sessionService);

        when(currentUserProvider.getCurrentUserId()).thenReturn(101L);
    }

    @Test
    void getConversationsShouldReturnOnlyCurrentUsersConversations() {
        Instant createdAt = Instant.parse("2026-12-20T10:00:00Z");
        Instant expiresAt = Instant.parse("2027-01-20T10:00:00Z");

        Session session = mock(Session.class);
        when(session.id()).thenReturn("conversation-1");
        when(session.metadata()).thenReturn(Map.of(
                SessionAttributes.PRINCIPAL_NAME, "101",
                "title", "My conversation"
        ));
        when(session.createdAt()).thenReturn(createdAt);
        when(session.expiresAt()).thenReturn(expiresAt);
        when(sessionService.findByMetadata(
                SessionAttributes.PRINCIPAL_NAME, "101"))
                .thenReturn(List.of(session));

        List<ConversationResponse> result = controller.getConversations();

        assertEquals(1, result.size());
        assertEquals("conversation-1", result.get(0).conversationId());
        assertEquals("My conversation", result.get(0).title());
        verify(sessionService).findByMetadata(SessionAttributes.PRINCIPAL_NAME, "101");
    }

    @Test
    void getConversationMessagesShouldReturnMessagesForOwner() {
        Session session = mock(Session.class);
        when(session.id()).thenReturn("conversation-1");
        when(session.metadata()).thenReturn(Map.of(
                SessionAttributes.PRINCIPAL_NAME, "101"));
        when(sessionService.findById("conversation-1")).thenReturn(session);

        Message message = mock(Message.class);
        when(message.getText()).thenReturn("Where is my order?");

        Instant timestamp = Instant.parse("2026-12-20T10:05:00Z");
        SessionEvent event = mock(SessionEvent.class);
        when(event.getMessage()).thenReturn(message);
        when(event.hasMessage()).thenReturn(true);
        when(event.isSynthetic()).thenReturn(false);
        when(event.getMessageType()).thenReturn(MessageType.USER);
        when(event.getId()).thenReturn("event-1");
        when(event.getTimestamp()).thenReturn(timestamp);
        when(sessionService.getEvents("conversation-1")).thenReturn(List.of(event));

        List<ConversationMessageResponse> result =
                controller.getConversationMessages("conversation-1");

        assertEquals(1, result.size());
        assertEquals("event-1", result.get(0).eventId());
        assertEquals("USER", result.get(0).role());
        assertEquals("Where is my order?", result.get(0).content());
        assertEquals(timestamp, result.get(0).timestamp());
    }

    @Test
    void getConversationMessagesShouldReturnNotFoundWhenConversationBelongsToAnotherUser() {
        Session session = mock(Session.class);
        when(session.metadata()).thenReturn(Map.of(
                SessionAttributes.PRINCIPAL_NAME, "202"));
        when(sessionService.findById("another-users-conversation")).thenReturn(session);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getConversationMessages("another-users-conversation"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(sessionService, never()).getEvents(anyString());
    }

    @Test
    void deleteConversationShouldDeleteConversationWhenCurrentUserOwnsIt() {
        Session session = mock(Session.class);
        when(session.metadata()).thenReturn(Map.of(
                SessionAttributes.PRINCIPAL_NAME, "101"));
        when(sessionService.findById("conversation-1")).thenReturn(session);

        ResponseEntity<Void> response = controller.deleteConversation("conversation-1");

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(sessionService).delete("conversation-1");
    }

    @Test
    void deleteConversationShouldReturnNotFoundWhenConversationBelongsToAnotherUser() {
        Session session = mock(Session.class);
        when(session.metadata()).thenReturn(Map.of(
                SessionAttributes.PRINCIPAL_NAME, "202"));
        when(sessionService.findById("another-users-conversation")).thenReturn(session);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.deleteConversation("another-users-conversation"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(sessionService, never()).delete(anyString());
    }

    @Test
    void getConversationMessagesShouldReturnNotFoundWhenConversationDoesNotExist() {
        when(sessionService.findById("missing-conversation")).thenReturn(null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getConversationMessages("missing-conversation"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(sessionService, never()).getEvents(anyString());
    }
}
