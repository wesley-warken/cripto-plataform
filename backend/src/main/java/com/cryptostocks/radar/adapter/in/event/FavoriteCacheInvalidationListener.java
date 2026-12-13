package com.cryptostocks.radar.adapter.in.event;

import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.event.FavoriteToggledEvent;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Listens for unified FavoriteToggledEvent (MarketType.CRYPTO) from shared/portfolio
 * and immediately invalidates radar:query L1 cache so favorites reflect instantly across all 11 views (SC-004).
 */
@Component
public class FavoriteCacheInvalidationListener {

    private final CacheManager cacheManager;

    public FavoriteCacheInvalidationListener(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    @ApplicationModuleListener
    public void onFavoriteToggled(FavoriteToggledEvent event) {
        if (event == null || event.marketType() != MarketType.CRYPTO) {
            return;
        }
        Cache cache = cacheManager.getCache("radar:query");
        if (cache != null) {
            cache.clear();
        }
    }
}
