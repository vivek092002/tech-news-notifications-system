package com.newsfeed.controller;

import com.newsfeed.model.PushSubscriptionEntity;
import com.newsfeed.repository.PushSubscriptionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/push")
public class PushController {

    private final PushSubscriptionRepository subscriptionRepository;
    private final String publicKey;

    public PushController(
            PushSubscriptionRepository subscriptionRepository,
            @Value("${app.vapid.public-key:}") String publicKey) {
        this.subscriptionRepository = subscriptionRepository;
        this.publicKey = publicKey;
    }

    @GetMapping("/public-key")
    public Map<String, String> getPublicKey() {
        return Map.of("publicKey", publicKey);
    }

    @PostMapping("/subscribe")
    public ResponseEntity<Map<String, String>> subscribe(@RequestBody SubscriptionRequest req) {
        if (req.endpoint() == null || req.keys() == null
                || req.keys().p256dh() == null || req.keys().auth() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid push subscription payload"));
        }

        PushSubscriptionEntity entity = subscriptionRepository.findByEndpoint(req.endpoint())
                .orElseGet(PushSubscriptionEntity::new);

        entity.setEndpoint(req.endpoint());
        entity.setP256dh(req.keys().p256dh());
        entity.setAuth(req.keys().auth());
        subscriptionRepository.save(entity);

        return ResponseEntity.ok(Map.of("status", "subscribed"));
    }

    public record SubscriptionRequest(String endpoint, Keys keys) {}
    public record Keys(String p256dh, String auth) {}
}
