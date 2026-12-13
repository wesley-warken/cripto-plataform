package com.cryptostocks.radar.adapter.in.web.dto;

import java.util.List;

public final class RadarFavoritesDto {

    private RadarFavoritesDto() {}

    public record CryptoFavoritesResponse(
        List<String> symbols,
        int total
    ) {}

    public record FavoriteMutationResponse(
        String symbol,
        boolean favorited,
        int totalFavorites
    ) {}
}
