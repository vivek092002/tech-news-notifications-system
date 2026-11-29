package com.newsfeed.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.newsfeed.model.Article;
import com.newsfeed.model.PushSubscriptionEntity;
import com.newsfeed.repository.PushSubscriptionRepository;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class PushNotificationService {

    private static final Logger log = LoggerFactory.getLogger(PushNotificationService.class);

    private final PushService pushService;
    private final PushSubscriptionRepository subscriptionRepository;
    private final ObjectMapper objectMapper;
    private final String publicKey;

    public PushNotificationService(
            PushService pushService,
            PushSubscriptionRepository subscriptionRepository,
            ObjectMapper objectMapper,
            @Value("${app.vapid.public-key:}") String publicKey) {
        this.pushService = pushService;
        this.subscriptionRepository = subscriptionRepository;
        this.objectMapper = objectMapper;
        this.publicKey = publicKey;
    }

    public void sendArticleAlert(Article article) {
        if (publicKey == null || publicKey.isBlank()) {
            log.debug("Skipping push for '{}' because VAPID keys are not configured", article.getTitle());
            return;
        }

        List<PushSubscriptionEntity> subscriptions = subscriptionRepository.findAll();
        if (subscriptions.isEmpty()) {
            return;
        }

        String payload;
        try {
            payload = objectMapper.writeValueAsString(Map.of(
                    "title", Objects.toString(article.getTitle(), "News Update"),
                    "body", Objects.toString(article.getSummary50w(), ""),
                    "url", "/news/" + article.getId()
            ));
        } catch (Exception e) {
            log.error("Failed to serialize push payload", e);
            return;
        }

        byte[] payloadBytes = payload.getBytes(StandardCharsets.UTF_8);

        for (PushSubscriptionEntity sub : subscriptions) {
            try {
                Notification notification = new Notification(
                        sub.getEndpoint(),
                        sub.getP256dh(),
                        sub.getAuth(),
                        payloadBytes
                );
                var response = pushService.send(notification);
                if (response == null) continue;
                int status = response.getStatusLine().getStatusCode();
                if (status == 404 || status == 410) {
                    log.info("Removing expired push subscription id={}", sub.getId());
                    subscriptionRepository.delete(sub);
                } else if (status >= 400) {
                    log.warn("Push gateway returned HTTP {} for subscription id={}", status, sub.getId());
                }
            } catch (Exception e) {
                log.warn("Failed to send push to subscription id={}: {}", sub.getId(), e.getMessage());
            }
        }
    }
}
