package com.cryptostocks.platform.adapter.out.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NewsItemJpaRepository extends JpaRepository<NewsItemJpaEntity, UUID> {

    @Query("""
        SELECT n
        FROM NewsItemJpaEntity n
        LEFT JOIN FETCH n.assetMentions
        WHERE n.id = :id
        """)
    Optional<NewsItemJpaEntity> findByIdWithMentions(@Param("id") UUID id);

    @Query("""
        SELECT DISTINCT n
        FROM NewsItemJpaEntity n
        LEFT JOIN FETCH n.assetMentions
        WHERE n.id IN :ids
        """)
    List<NewsItemJpaEntity> findAllWithMentionsByIdIn(@Param("ids") Collection<UUID> ids);

    @Query("""
        SELECT n.urlHash
        FROM NewsItemJpaEntity n
        WHERE n.urlHash IN :hashes
        """)
    Set<String> findExistingUrlHashes(@Param("hashes") Collection<String> hashes);

    @Query("SELECT MAX(n.fetchedAt) FROM NewsItemJpaEntity n")
    Optional<Instant> findLatestFetchedAt();

    @Query(
        value = """
            SELECT n.*
            FROM pl_news_item n
            WHERE (:category = '' OR n.categories @> ARRAY[CAST(:category AS text)])
              AND (:symbol = '' OR EXISTS (
                    SELECT 1
                    FROM pl_news_asset_mention m
                    WHERE m.news_id = n.id
                      AND UPPER(m.asset_symbol) = :symbol
                  ))
              AND (:query = '' OR (
                    STRPOS(LOWER(n.title), LOWER(:query)) > 0
                    OR STRPOS(LOWER(n.summary), LOWER(:query)) > 0
                    OR STRPOS(LOWER(n.source_name), LOWER(:query)) > 0
                    OR EXISTS (
                        SELECT 1
                        FROM pl_news_asset_mention mq
                        WHERE mq.news_id = n.id
                          AND (
                              STRPOS(LOWER(mq.asset_symbol), LOWER(:query)) > 0
                              OR STRPOS(LOWER(mq.display_label), LOWER(:query)) > 0
                          )
                    )
                  ))
            ORDER BY n.published_at DESC, n.id DESC
            """,
        countQuery = """
            SELECT COUNT(*)
            FROM pl_news_item n
            WHERE (:category = '' OR n.categories @> ARRAY[CAST(:category AS text)])
              AND (:symbol = '' OR EXISTS (
                    SELECT 1
                    FROM pl_news_asset_mention m
                    WHERE m.news_id = n.id
                      AND UPPER(m.asset_symbol) = :symbol
                  ))
              AND (:query = '' OR (
                    STRPOS(LOWER(n.title), LOWER(:query)) > 0
                    OR STRPOS(LOWER(n.summary), LOWER(:query)) > 0
                    OR STRPOS(LOWER(n.source_name), LOWER(:query)) > 0
                    OR EXISTS (
                        SELECT 1
                        FROM pl_news_asset_mention mq
                        WHERE mq.news_id = n.id
                          AND (
                              STRPOS(LOWER(mq.asset_symbol), LOWER(:query)) > 0
                              OR STRPOS(LOWER(mq.display_label), LOWER(:query)) > 0
                          )
                    )
                  ))
            """,
        nativeQuery = true
    )
    Page<NewsItemJpaEntity> findFilteredPage(
        @Param("query") String query,
        @Param("symbol") String symbol,
        @Param("category") String category,
        Pageable pageable
    );
}
