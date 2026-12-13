package com.cryptostocks.radar.api;

import java.math.BigDecimal;
import java.time.Instant;

public record OhlcvCandleView(
    Instant openTime,
    Instant closeTime,
    BigDecimal openUsd,
    BigDecimal highUsd,
    BigDecimal lowUsd,
    BigDecimal closeUsd,
    BigDecimal volumeBase,
    BigDecimal volumeQuoteUsd,
    boolean closed
) {}
