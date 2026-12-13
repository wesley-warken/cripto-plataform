package com.cryptostocks.radar.application.service;

import com.cryptostocks.radar.application.port.in.ManageRadarFavoritesUseCase;
import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort;
import com.cryptostocks.radar.domain.model.RadarAsset;
import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.AssetDirectoryPort;
import com.cryptostocks.shared.port.FavoritePort;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Delegates unified Crypto Favorites (FR-007) directly to shared FavoritePort (sh_user_favorites + RLS),
 * ensuring Top-250 crypto assets are registered in AssetDirectoryPort before favoriting.
 */
@Service
public class RadarFavoritesService implements ManageRadarFavoritesUseCase {

    private final FavoritePort favoritePort;
    private final AssetDirectoryPort assetDirectoryPort;
    private final RadarSnapshotRepositoryPort snapshotRepository;
    private final CacheManager cacheManager;

    public RadarFavoritesService(
        FavoritePort favoritePort,
        AssetDirectoryPort assetDirectoryPort,
        RadarSnapshotRepositoryPort snapshotRepository,
        CacheManager cacheManager
    ) {
        this.favoritePort = favoritePort;
        this.assetDirectoryPort = assetDirectoryPort;
        this.snapshotRepository = snapshotRepository;
        this.cacheManager = cacheManager;
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listCryptoFavorites() {
        return favoritePort.listFavoriteSymbols(MarketType.CRYPTO).stream()
            .map(AssetSymbol::value)
            .sorted()
            .toList();
    }

    @Override
    @Transactional
    public FavoriteMutationResult addCryptoFavorite(String rawSymbol) {
        String normalized = normalizeSymbol(rawSymbol);
        AssetSymbol assetSymbol = AssetSymbol.of(normalized);

        Optional<RadarAsset> radarAssetOpt = snapshotRepository.findAssetBySymbol(normalized);
        if (radarAssetOpt.isPresent()) {
            RadarAsset asset = radarAssetOpt.get();
            assetDirectoryPort.findOrRegisterAsset(
                MarketType.CRYPTO,
                asset.symbol(),
                asset.name(),
                asset.coingeckoId()
            );
        } else if (assetDirectoryPort.findBySymbolAndMarket(assetSymbol, MarketType.CRYPTO).isEmpty()) {
            throw new PlatformException(
                ErrorCode.RESOURCE_NOT_FOUND,
                404,
                "Ativo Cripto Não Encontrado",
                "O ativo " + normalized + " não foi encontrado no universo monitorado."
            );
        }

        favoritePort.addFavorite(MarketType.CRYPTO, assetSymbol);
        evictQueryCache();
        Set<AssetSymbol> current = favoritePort.listFavoriteSymbols(MarketType.CRYPTO);
        return new FavoriteMutationResult(normalized, true, current.size());
    }

    @Override
    @Transactional
    public FavoriteMutationResult removeCryptoFavorite(String rawSymbol) {
        String normalized = normalizeSymbol(rawSymbol);
        favoritePort.removeFavorite(MarketType.CRYPTO, AssetSymbol.of(normalized));
        evictQueryCache();
        Set<AssetSymbol> current = favoritePort.listFavoriteSymbols(MarketType.CRYPTO);
        return new FavoriteMutationResult(normalized, false, current.size());
    }

    private String normalizeSymbol(String raw) {
        if (raw == null || raw.isBlank() || !raw.trim().toUpperCase(Locale.ROOT).matches("^[A-Z0-9]{1,20}$")) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Símbolo Inválido",
                "O símbolo informado deve conter de 1 a 20 caracteres alfanuméricos maiúsculos."
            );
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private void evictQueryCache() {
        Cache cache = cacheManager.getCache("radar:query");
        if (cache != null) {
            cache.clear();
        }
    }
}
