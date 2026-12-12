package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.adapter.persistence.UserFavoriteEntity.UserFavoriteId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserFavoriteRepository extends JpaRepository<UserFavoriteEntity, UserFavoriteId> {

    List<UserFavoriteEntity> findAllByIdOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    boolean existsByIdOwnerIdAndIdAssetId(UUID ownerId, UUID assetId);

    void deleteByIdOwnerIdAndIdAssetId(UUID ownerId, UUID assetId);
}
