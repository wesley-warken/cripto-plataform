package com.cryptostocks.platform.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocialSignalJpaRepository extends JpaRepository<SocialSignalJpaEntity, UUID> {

    Optional<SocialSignalJpaEntity> findByAssetSymbolIgnoreCase(String assetSymbol);

    List<SocialSignalJpaEntity> findAllByOrderByRankPositionAsc();

    @Query("""
        SELECT s FROM SocialSignalJpaEntity s
        WHERE LOWER(s.assetSymbol) LIKE LOWER(CONCAT('%', :query, '%'))
           OR LOWER(s.assetName) LIKE LOWER(CONCAT('%', :query, '%'))
        """)
    Page<SocialSignalJpaEntity> searchByQuery(@Param("query") String query, Pageable pageable);
}
