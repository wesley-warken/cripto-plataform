package com.cryptostocks.shared.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "sh_user_favorites")
public class UserFavoriteEntity {

    @EmbeddedId
    private UserFavoriteId id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserFavoriteEntity() {
    }

    public UserFavoriteEntity(UUID ownerId, UUID assetId, Instant createdAt) {
        this.id = new UserFavoriteId(ownerId, assetId);
        this.createdAt = createdAt;
    }

    public UserFavoriteId getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }

    @Embeddable
    public static class UserFavoriteId implements Serializable {

        @Column(name = "owner_id", nullable = false)
        private UUID ownerId;

        @Column(name = "asset_id", nullable = false)
        private UUID assetId;

        protected UserFavoriteId() {
        }

        public UserFavoriteId(UUID ownerId, UUID assetId) {
            this.ownerId = ownerId;
            this.assetId = assetId;
        }

        public UUID getOwnerId() { return ownerId; }
        public UUID getAssetId() { return assetId; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof UserFavoriteId that)) return false;
            return Objects.equals(ownerId, that.ownerId) && Objects.equals(assetId, that.assetId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(ownerId, assetId);
        }
    }
}
