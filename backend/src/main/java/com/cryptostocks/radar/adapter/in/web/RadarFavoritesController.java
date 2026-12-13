package com.cryptostocks.radar.adapter.in.web;

import com.cryptostocks.radar.adapter.in.web.dto.RadarFavoritesDto.CryptoFavoritesResponse;
import com.cryptostocks.radar.adapter.in.web.dto.RadarFavoritesDto.FavoriteMutationResponse;
import com.cryptostocks.radar.application.port.in.ManageRadarFavoritesUseCase;
import com.cryptostocks.radar.application.port.in.ManageRadarFavoritesUseCase.FavoriteMutationResult;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/radar/favorites")
public class RadarFavoritesController {

    private final ManageRadarFavoritesUseCase favoritesUseCase;

    public RadarFavoritesController(ManageRadarFavoritesUseCase favoritesUseCase) {
        this.favoritesUseCase = favoritesUseCase;
    }

    @GetMapping
    public CryptoFavoritesResponse listFavorites() {
        List<String> symbols = favoritesUseCase.listCryptoFavorites();
        return new CryptoFavoritesResponse(symbols, symbols.size());
    }

    @PutMapping("/{symbol}")
    public FavoriteMutationResponse addFavorite(@PathVariable String symbol) {
        FavoriteMutationResult res = favoritesUseCase.addCryptoFavorite(symbol);
        return new FavoriteMutationResponse(res.symbol(), res.favorited(), res.totalFavorites());
    }

    @DeleteMapping("/{symbol}")
    public FavoriteMutationResponse removeFavorite(@PathVariable String symbol) {
        FavoriteMutationResult res = favoritesUseCase.removeCryptoFavorite(symbol);
        return new FavoriteMutationResponse(res.symbol(), res.favorited(), res.totalFavorites());
    }
}
