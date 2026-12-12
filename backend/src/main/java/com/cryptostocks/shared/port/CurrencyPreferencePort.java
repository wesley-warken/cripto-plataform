package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.QuotePairResolution;
import java.time.ZoneId;

public interface CurrencyPreferencePort {

    CurrencyCode currentPreferredCurrency();

    ZoneId currentDisplayZoneId();

    void updatePreferredCurrency(CurrencyCode currency);

    /**
     * Garante 0% de redirecionamento acidental para pares BRL.
     * Se moeda configurada == USD -> sempre USD.
     * Se BRL/EUR e ativo possuir par líquido compatível -> usa a moeda solicitada.
     * Caso contrário -> aplica USD como referência com fallbackToUsdApplied=true e aviso explícito.
     */
    QuotePairResolution resolveQuotePair(AssetSymbol symbol, MarketType marketType);

    QuotePairResolution resolveQuotePair(
        AssetSymbol symbol,
        MarketType marketType,
        CurrencyCode requestedCurrency
    );
}
