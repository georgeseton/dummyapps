package com.example.notification.service;

import com.example.notification.model.Notification;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final Queue<Notification> recentNotifications = new ConcurrentLinkedQueue<>();
    private static final int MAX_RETAINED = 100;

    private final LongCounter notificationsReceivedCounter;
    private final LongCounter notificationsDeliveredCounter;

    public NotificationService() {
        Meter meter = GlobalOpenTelemetry.getMeter("abc1_notification-service-demo");
        this.notificationsReceivedCounter = meter.counterBuilder("notifications.received")
                .setDescription("Total notifications received")
                .setUnit("notifications")
                .build();
        this.notificationsDeliveredCounter = meter.counterBuilder("notifications.delivered")
                .setDescription("Total notifications delivered/processed")
                .setUnit("notifications")
                .build();
    }

    @WithSpan("notification.receive")
    public Notification receive(Map<String, Object> payload) {
        String type      = (String) payload.getOrDefault("type", "UNKNOWN");
        String productId = (String) payload.getOrDefault("productId", "");
        String message   = (String) payload.getOrDefault("message", "");
        String severity  = (String) payload.getOrDefault("severity", "INFO");

        Span span = Span.current();
        span.setAttribute("notification.type", type);
        span.setAttribute("notification.severity", severity);
        span.setAttribute("notification.product_id", productId);

        Notification notification = new Notification(type, productId, message, severity);
        log.info("Notification received: id={} type={} severity={} product={}",
                notification.getId(), type, severity, productId);

        notificationsReceivedCounter.add(1);
        deliver(notification);

        return notification;
    }

    @WithSpan("notification.deliver")
    private void deliver(Notification notification) {
        Span.current().setAttribute("notification.id", notification.getId());

        // Simulate delivery (logging, email, Slack, etc.)
        log.info("Delivering notification id={} message=\"{}\"", notification.getId(), notification.getMessage());
        notification.setStatus("DELIVERED");
        notificationsDeliveredCounter.add(1);

        recentNotifications.offer(notification);
        while (recentNotifications.size() > MAX_RETAINED) {
            recentNotifications.poll();
        }
    }

    public List<Notification> getRecent() {
        return new ArrayList<>(recentNotifications);
    }

    @WithSpan("notification.health-check")
    @Scheduled(fixedDelayString = "${app.scheduler.health-check-delay-ms:90000}")
    public void periodicHealthCheck() {
        int count = recentNotifications.size();
        Span.current().setAttribute("notifications.queue_depth", count);
        log.info("Notification service health check: queue_depth={}", count);
    }
}
