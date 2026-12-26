package com.event.EventManage.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.event.EventManage.handler.NotificationWebSocketHandler;
import com.event.EventManage.model.Notification;
import com.event.EventManage.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationWebSocketHandler webSocketHandler;
    private final ObjectMapper objectMapper;

    public Notification sendNotification(String message, String type) {
        return createAndBroadcast(message, type, null, "ADMIN");
    }

    public Notification sendUserNotification(String recipientEmail, String message, String type) {
        return createAndBroadcast(message, type, recipientEmail, "USER");
    }

    private Notification createAndBroadcast(String message, String type, String recipientEmail, String targetRole) {
        log.info("Creating notification: {} (type: {}, targetRole: {}, recipient: {})", message, type, targetRole, recipientEmail);
        Notification notification = Notification.builder()
                .message(message)
                .type(type)
                .recipientEmail(recipientEmail)
                .targetRole(targetRole)
                .readStatus(false)
                .createdAt(LocalDateTime.now())
                .build();

        Notification saved = notificationRepository.save(notification);

        // Route notification strictly to intended recipients over WebSocket
        try {
            String jsonMessage = objectMapper.writeValueAsString(saved);
            if ("ADMIN".equalsIgnoreCase(targetRole)) {
                webSocketHandler.sendToAdmins(jsonMessage);
            } else if (recipientEmail != null && !recipientEmail.trim().isEmpty()) {
                webSocketHandler.sendToUser(recipientEmail, jsonMessage);
            } else {
                webSocketHandler.broadcast(jsonMessage);
            }
        } catch (Exception e) {
            log.error("Failed to serialize notification for WebSocket delivery", e);
        }

        return saved;
    }

    public void broadcastInventoryUpdate(String itemId, int availableQuantity) {
        log.info("Broadcasting inventory update: item={}, available={}", itemId, availableQuantity);
        try {
            java.util.Map<String, Object> payload = java.util.Map.of(
                "type", "INVENTORY_UPDATE",
                "itemId", itemId,
                "availableQuantity", availableQuantity
            );
            String jsonMessage = objectMapper.writeValueAsString(payload);
            webSocketHandler.broadcast(jsonMessage);
        } catch (Exception e) {
            log.error("Failed to broadcast inventory update", e);
        }
    }
}
