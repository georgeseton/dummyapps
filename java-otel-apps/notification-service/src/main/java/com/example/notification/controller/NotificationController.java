package com.example.notification.controller;

import com.example.notification.model.Notification;
import com.example.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    public ResponseEntity<Notification> receiveNotification(@RequestBody Map<String, Object> payload) {
        log.info("POST /notifications type={}", payload.get("type"));
        Notification notification = notificationService.receive(payload);
        return ResponseEntity.ok(notification);
    }

    @GetMapping
    public List<Notification> listNotifications() {
        log.info("GET /notifications");
        return notificationService.getRecent();
    }
}
