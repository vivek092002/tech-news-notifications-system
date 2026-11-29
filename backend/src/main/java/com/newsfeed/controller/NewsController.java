package com.newsfeed.controller;

import com.newsfeed.model.Article;
import com.newsfeed.repository.ArticleRepository;
import com.newsfeed.service.TldrScraperService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class NewsController {

    private final ArticleRepository articleRepository;
    private final TldrScraperService scraperService;

    public NewsController(ArticleRepository articleRepository, TldrScraperService scraperService) {
        this.articleRepository = articleRepository;
        this.scraperService = scraperService;
    }

    @GetMapping("/news")
    public List<Article> getLatestNews() {
        return articleRepository.findTop30ByOrderByCreatedAtDesc();
    }

    @GetMapping("/news/{id}")
    public ResponseEntity<Article> getArticleById(@PathVariable String id) {
        return articleRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/scrape")
    public Map<String, Object> triggerScrape() {
        List<Article> added = scraperService.scrapeLatest();
        return Map.of(
                "addedCount", added.size(),
                "articles", added
        );
    }
}
