package com.newsfeed.service;

import com.newsfeed.model.Article;
import com.newsfeed.repository.ArticleRepository;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class TldrScraperService {

    private static final Logger log = LoggerFactory.getLogger(TldrScraperService.class);
    private static final String USER_AGENT = "Mozilla/5.0 (compatible; NewsFeedBot/1.0)";

    private final ArticleRepository articleRepository;
    private final SummarizerService summarizerService;
    private final PushNotificationService pushNotificationService;
    private final String tldrUrl;
    private final int maxNotificationsPerRun;

    public TldrScraperService(
            ArticleRepository articleRepository,
            SummarizerService summarizerService,
            PushNotificationService pushNotificationService,
            @Value("${app.tldr.url:https://tldr.tech/api/latest/tech}") String tldrUrl,
            @Value("${app.tldr.max-notifications-per-run:3}") int maxNotificationsPerRun) {
        this.articleRepository = articleRepository;
        this.summarizerService = summarizerService;
        this.pushNotificationService = pushNotificationService;
        this.tldrUrl = tldrUrl;
        this.maxNotificationsPerRun = maxNotificationsPerRun;
    }

    public List<Article> scrapeLatest() {
        List<Article> newlySaved = new ArrayList<>();
        try {
            Document doc = Jsoup.connect(tldrUrl)
                    .userAgent(USER_AGENT)
                    .timeout(10_000)
                    .get();

            Elements articleEls = doc.select("article.mt-3");
            int notificationsSent = 0;

            for (Element articleEl : articleEls) {
                Element linkEl = articleEl.selectFirst("a.font-bold");
                if (linkEl == null) continue;

                String rawUrl = linkEl.absUrl("href");
                if (rawUrl.isBlank()) {
                    rawUrl = linkEl.attr("href");
                }

                Element h3El = linkEl.selectFirst("h3");
                String title = h3El != null ? h3El.text().trim() : linkEl.text().trim();

                // Skip sponsored posts and empty links
                if (rawUrl.isBlank() || title.isBlank()
                        || title.contains("(Sponsor)")
                        || rawUrl.contains("advertise.tldr.tech")) {
                    continue;
                }

                String normalizedUrl = stripUtmParams(rawUrl);
                String urlHash = sha256(normalizedUrl);
                if (articleRepository.existsByUrlHash(urlHash)) {
                    continue;
                }

                Element blurbEl = articleEl.selectFirst("div.newsletter-html");
                String tldrBlurb = blurbEl != null ? blurbEl.text().trim() : "";

                String fullContent = fetchFullArticleText(normalizedUrl, tldrBlurb);
                String summary50w = summarizerService.summarizeIn50Words(title, fullContent);

                Article article = new Article();
                article.setUrlHash(urlHash);
                article.setSourceUrl(normalizedUrl);
                article.setTitle(title);
                article.setSummary50w(summary50w);
                article.setFullContent(fullContent);

                Article saved = articleRepository.save(article);
                newlySaved.add(saved);

                if (notificationsSent < maxNotificationsPerRun) {
                    pushNotificationService.sendArticleAlert(saved);
                    notificationsSent++;
                }
            }

            if (!newlySaved.isEmpty()) {
                log.info("Scraped and saved {} new articles from TLDR", newlySaved.size());
            }
        } catch (Exception e) {
            log.error("Failed to scrape TLDR ({}): {}", tldrUrl, e.getMessage());
        }
        return newlySaved;
    }

    private String fetchFullArticleText(String url, String fallbackBlurb) {
        try {
            Document articleDoc = Jsoup.connect(url)
                    .userAgent(USER_AGENT)
                    .timeout(6_000)
                    .get();

            Elements paragraphs = articleDoc.select("article p, main p, p");
            String body = paragraphs.stream()
                    .map(Element::text)
                    .map(String::trim)
                    .filter(p -> p.length() > 40)
                    .limit(25)
                    .collect(Collectors.joining("\n\n"));

            if (body.length() > 200) {
                return body;
            }
        } catch (Exception e) {
            log.debug("Could not fetch full article body for {}, using TLDR blurb: {}", url, e.getMessage());
        }
        return fallbackBlurb.isBlank() ? "Read the full story at the original source." : fallbackBlurb;
    }

    private String stripUtmParams(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl);
            String query = uri.getQuery();
            if (query == null || query.isBlank()) {
                return rawUrl;
            }
            String filtered = java.util.Arrays.stream(query.split("&"))
                    .filter(param -> !param.startsWith("utm_"))
                    .collect(Collectors.joining("&"));
            URI clean = new URI(
                    uri.getScheme(),
                    uri.getAuthority(),
                    uri.getPath(),
                    filtered.isBlank() ? null : filtered,
                    null
            );
            return clean.toString();
        } catch (Exception e) {
            return rawUrl;
        }
    }

    private String sha256(String input) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }
}
