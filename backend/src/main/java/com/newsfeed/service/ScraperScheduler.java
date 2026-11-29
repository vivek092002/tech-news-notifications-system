package com.newsfeed.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ScraperScheduler {

    private final TldrScraperService scraperService;

    public ScraperScheduler(TldrScraperService scraperService) {
        this.scraperService = scraperService;
    }

    @Scheduled(fixedRateString = "${app.tldr.poll-interval-ms:120000}", initialDelay = 5000)
    public void pollTldrNews() {
        scraperService.scrapeLatest();
    }
}
