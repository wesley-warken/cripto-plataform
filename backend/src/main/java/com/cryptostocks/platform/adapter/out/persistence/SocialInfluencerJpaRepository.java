package com.cryptostocks.platform.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialInfluencerJpaRepository extends JpaRepository<SocialInfluencerJpaEntity, UUID> {

    List<SocialInfluencerJpaEntity> findAllByAssetSymbolIgnoreCaseOrderByRelevanceScoreDesc(String assetSymbol);

    void deleteAllBySignalId(UUID signalId);
}
