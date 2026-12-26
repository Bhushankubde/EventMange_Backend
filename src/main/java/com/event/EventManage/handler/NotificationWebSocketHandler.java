package com.event.EventManage.handler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Component
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private final List<WebSocketSession> sessions = new CopyOnWriteArrayList<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("WebSocket connection established: {}", session.getId());
        sessions.add(session);
        // Send a handshake confirmation message to the client
        try {
            session.sendMessage(new TextMessage("{\"type\":\"HANDSHAKE\",\"message\":\"Connected to notifications WebSocket\"}"));
        } catch (IOException e) {
            log.error("Failed to send handshake message to session {}", session.getId(), e);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        log.info("WebSocket connection closed: {} (status: {})", session.getId(), status);
        sessions.remove(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        log.error("WebSocket transport error for session: {}", session.getId(), exception);
        sessions.remove(session);
        if (session.isOpen()) {
            session.close();
        }
    }

    public void broadcast(String message) {
        log.info("Broadcasting public message to {} active sessions", sessions.size());
        List<WebSocketSession> deadSessions = new CopyOnWriteArrayList<>();
        for (WebSocketSession session : sessions) {
            if (!sendSafe(session, message)) {
                deadSessions.add(session);
            }
        }
        sessions.removeAll(deadSessions);
    }

    public void sendToUser(String email, String message) {
        if (email == null || email.trim().isEmpty()) return;
        log.info("Sending targeted WebSocket notification to user: {}", email);
        List<WebSocketSession> deadSessions = new CopyOnWriteArrayList<>();
        for (WebSocketSession session : sessions) {
            Object usernameAttr = session.getAttributes().get("username");
            if (usernameAttr != null && email.equalsIgnoreCase(usernameAttr.toString())) {
                if (!sendSafe(session, message)) {
                    deadSessions.add(session);
                }
            }
        }
        sessions.removeAll(deadSessions);
    }

    public void sendToAdmins(String message) {
        log.info("Sending targeted WebSocket notification to ADMIN/STAFF sessions");
        List<WebSocketSession> deadSessions = new CopyOnWriteArrayList<>();
        for (WebSocketSession session : sessions) {
            Object roleAttr = session.getAttributes().get("role");
            String role = roleAttr != null ? roleAttr.toString().toUpperCase() : "";
            if (role.contains("ADMIN") || role.contains("STAFF")) {
                if (!sendSafe(session, message)) {
                    deadSessions.add(session);
                }
            }
        }
        sessions.removeAll(deadSessions);
    }

    private boolean sendSafe(WebSocketSession session, String message) {
        if (session.isOpen()) {
            try {
                session.sendMessage(new TextMessage(message));
                return true;
            } catch (IOException e) {
                log.error("Error sending message to session {}", session.getId(), e);
                return false;
            }
        }
        return false;
    }
}
