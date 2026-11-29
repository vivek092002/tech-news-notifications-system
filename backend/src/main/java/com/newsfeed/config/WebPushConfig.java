package com.newsfeed.config;

import jakarta.annotation.PostConstruct;
import nl.martijndwars.webpush.PushService;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.security.GeneralSecurityException;
import java.security.Security;

@Configuration
public class WebPushConfig {

    private static final Logger log = LoggerFactory.getLogger(WebPushConfig.class);

    @Value("${app.vapid.public-key:}")
    private String publicKey;

    @Value("${app.vapid.private-key:}")
    private String privateKey;

    @Value("${app.vapid.subject:mailto:admin@newsfeed.local}")
    private String subject;

    @PostConstruct
    public void registerSecurityProvider() {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    @Bean
    public PushService pushService() throws GeneralSecurityException {
        if (publicKey.isBlank() || privateKey.isBlank()) {
            log.warn("VAPID keys are not configured. Web Push notifications will be skipped until VAPID_PUBLIC_KEY and VAPID_PRIVATE_KEY are set.");
            return new PushService();
        }
        return new PushService(publicKey, privateKey, subject);
    }
}
