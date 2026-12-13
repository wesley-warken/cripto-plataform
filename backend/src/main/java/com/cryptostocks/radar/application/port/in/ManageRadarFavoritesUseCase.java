package com.cryptostocks.radar.application.port.in;

import java.util.List;

public interface ManageRadarFavoritesUseCase {

    List<String> listCryptoFavorites();

    FavoriteMutationResult addCryptoFavorite(String symbol);

    FavoriteMutationResult removeCryptoFavorite(String symbol);

    record FavoriteMutationResult(
        String symbol,
        boolean favorited,
        int totalFavorites
    ) {}
}
