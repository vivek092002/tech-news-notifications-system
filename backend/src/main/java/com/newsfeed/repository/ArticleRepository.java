package com.newsfeed.repository;

import com.newsfeed.model.Article;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ArticleRepository extends JpaRepository<Article, String> {
    boolean existsByUrlHash(String urlHash);
    List<Article> findTop30ByOrderByCreatedAtDesc();
}
