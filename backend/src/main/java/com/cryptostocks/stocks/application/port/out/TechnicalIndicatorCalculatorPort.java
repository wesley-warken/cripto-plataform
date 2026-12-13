package com.cryptostocks.stocks.application.port.out;

import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import java.math.BigDecimal;
import java.util.List;

/**
 * Outbound port isolating Ta4j 0.29.0 DecimalNum technical indicator calculations from pure domain.
 */
public interface TechnicalIndicatorCalculatorPort {

    TechnicalSnapshot calculate(List<StockOhlcvBar> chronologicalBars);

    record TechnicalSnapshot(
        BigDecimal rsi14,
        BigDecimal sma20Usd,
        BigDecimal sma50Usd
    ) {
        public static TechnicalSnapshot empty() {
            return new TechnicalSnapshot(null, null, null);
        }
    }
}
