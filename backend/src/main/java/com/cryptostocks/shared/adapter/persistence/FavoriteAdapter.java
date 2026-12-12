package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.event.FavoriteToggledEvent;
import com.cryptostocks.shared.port.FavoritePort;
import com.cryptostocks.shared.port.OwnerContextPort;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class FavoriteAdapter implements FavoritePort {

    private final UserFavoriteRepository favoriteRepository;
    private final SharedAssetRepository assetRepository;
    private final OwnerContextPort ownerContextPort;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public FavoriteAdapter(
        UserFavoriteRepository favoriteRepository,
        SharedAssetRepository assetRepository,
        OwnerContextPort ownerContextPort,
        ApplicationEventPublisher eventPublisher,
        Clock clock
    ) {
        this.favoriteRepository = favoriteRepository;
        this.assetRepository = assetRepository;
        this.ownerContextPort = ownerContextPort;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FavoriteEntry> listFavorites(MarketType marketType) {
        OwnerId ownerId = ownerContextPort.currentOwner();
        List<UserFavoriteEntity> favorites = favoriteRepository.findAllByIdOwnerIdOrderByCreatedAtDesc(ownerId.value());
        if (favorites.isEmpty()) {
            return List.of();
        }
        List<UUID> assetIds = favorites.stream().map(f -> f.getId().getAssetId()).toList();
        Map<UUID, SharedAssetEntity> assetMap = assetRepository.findAllByIdIn(assetIds).stream()
            .collect(Collectors.toMap(SharedAssetEntity::getId, Function.identity()));

        List<FavoriteEntry> entries = new ArrayList<>();
        for (UserFavoriteEntity fav : favorites) {
            SharedAssetEntity asset = assetMap.get(fav.getId().getAssetId());
            if (asset == null) {
                continue;
            }
            if (marketType != null && asset.getMarketType() != marketType) {
                continue;
            }
            entries.add(new FavoriteEntry(
                asset.getId(),
                asset.getMarketType(),
                AssetSymbol.of(asset.getSymbol()),
                asset.getDisplayName(),
                fav.getCreatedAt()
            ));
        }
        return List.copyOf(entries);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<AssetSymbol> listFavoriteSymbols(MarketType marketType) {
        return listFavorites(marketType).stream()
            .map(FavoriteEntry::symbol)
            .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isFavorite(MarketType marketType, AssetSymbol symbol) {
        Objects.requireNonNull(marketType, "marketType must not be null");
        Objects.requireNonNull(symbol, "symbol must not be null");
        OwnerId ownerId = ownerContextPort.currentOwner();
        return assetRepository.findBySymbolAndMarketType(symbol.value(), marketType)
            .map(asset -> favoriteRepository.existsByIdOwnerIdAndIdAssetId(ownerId.value(), asset.getId()))
            .orElse(false);
    }

    @Override
    @Transactional
    public FavoriteEntry addFavorite(MarketType marketType, AssetSymbol symbol) {
        Objects.requireNonNull(marketType, "marketType must not be null");
        Objects.requireNonNull(symbol, "symbol must not be null");
        SharedAssetEntity asset = assetRepository.findBySymbolAndMarketType(symbol.value(), marketType)
            .orElseThrow(() -> assetNotFound(symbol.value()));
        return saveFavoriteAndPublish(asset);
    }

    @Override
    @Transactional
    public FavoriteEntry addFavoriteByAssetId(MarketType marketType, UUID assetId) {
        Objects.requireNonNull(assetId, "assetId must not be null");
        SharedAssetEntity asset = assetRepository.findById(assetId)
            .orElseThrow(() -> assetNotFound(assetId.toString()));
        if (marketType != null && asset.getMarketType() != marketType) {
            throw assetNotFound(assetId.toString());
        }
        return saveFavoriteAndPublish(asset);
    }

    @Override
    @Transactional
    public void removeFavorite(MarketType marketType, AssetSymbol symbol) {
        Objects.requireNonNull(marketType, "marketType must not be null");
        Objects.requireNonNull(symbol, "symbol must not be null");
        assetRepository.findBySymbolAndMarketType(symbol.value(), marketType)
            .ifPresent(this::deleteFavoriteAndPublish);
    }

    @Override
    @Transactional
    public void removeFavoriteByAssetId(MarketType marketType, UUID assetId) {
        Objects.requireNonNull(assetId, "assetId must not be null");
        assetRepository.findById(assetId)
            .filter(asset -> marketType == null || asset.getMarketType() == marketType)
            .ifPresent(this::deleteFavoriteAndPublish);
    }

    private FavoriteEntry saveFavoriteAndPublish(SharedAssetEntity asset) {
        OwnerId ownerId = ownerContextPort.currentOwner();
        Instant now = Instant.now(clock);
        UserFavoriteEntity.UserFavoriteId pk = new UserFavoriteEntity.UserFavoriteId(ownerId.value(), asset.getId());
        UserFavoriteEntity entity = favoriteRepository.findById(pk)
            .orElseGet(() -> favoriteRepository.save(new UserFavoriteEntity(ownerId.value(), asset.getId(), now)));

        eventPublisher.publishEvent(new FavoriteToggledEvent(
            ownerId,
            asset.getId(),
            asset.getMarketType(),
            AssetSymbol.of(asset.getSymbol()),
            true,
            now
        ));

        return new FavoriteEntry(
            asset.getId(),
            asset.getMarketType(),
            AssetSymbol.of(asset.getSymbol()),
            asset.getDisplayName(),
            entity.getCreatedAt()
        );
    }

    private void deleteFavoriteAndPublish(SharedAssetEntity asset) {
        OwnerId ownerId = ownerContextPort.currentOwner();
        if (favoriteRepository.existsByIdOwnerIdAndIdAssetId(ownerId.value(), asset.getId())) {
            favoriteRepository.deleteByIdOwnerIdAndIdAssetId(ownerId.value(), asset.getId());
            eventPublisher.publishEvent(new FavoriteToggledEvent(
                ownerId,
                asset.getId(),
                asset.getMarketType(),
                AssetSymbol.of(asset.getSymbol()),
                false,
                Instant.now(clock)
            ));
        }
    }

    private PlatformException assetNotFound(String identifier) {
        return new PlatformException(
            ErrorCode.RESOURCE_NOT_FOUND,
            404,
            "Ativo Não Encontrado",
            "Ativo não encontrado no catálogo compartilhado: " + identifier
        );
    }
}
