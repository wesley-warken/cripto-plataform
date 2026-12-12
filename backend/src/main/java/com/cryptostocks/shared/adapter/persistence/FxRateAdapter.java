package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.Money;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.FxRatePort;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * FX rate persistence & provider adapter using BigDecimal exclusively (zero double/float).
 * Primary source: AwesomeAPI; fallback source: Frankfurter (ECB) over SafeHttpClientPort.
 */
@Component
public class FxRateAdapter implements FxRatePort {

    private static final Logger log = LoggerFactory.getLogger(FxRateAdapter.class);
    private static final URI AWESOME_API_URI =
        URI.create("https://economia.awesomeapi.com.br/json/last/USD-BRL,EUR-BRL,EUR-USD");
    private static final URI FRANKFURTER_URI =
        URI.create("https://api.frankfurter.app/latest?from=USD&to=BRL,EUR");

    private final FxRateRepository fxRateRepository;
    private final FxRateHistoryRepository fxRateHistoryRepository;
    private final SafeHttpClientPort safeHttpClient;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public FxRateAdapter(
        FxRateRepository fxRateRepository,
        FxRateHistoryRepository fxRateHistoryRepository,
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        Clock clock
    ) {
        this.fxRateRepository = fxRateRepository;
        this.fxRateHistoryRepository = fxRateHistoryRepository;
        this.safeHttpClient = safeHttpClient;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "shared:fx-latest", key = "#baseCurrency.name() + '_' + #quoteCurrency.name()")
    public FxRateSnapshot getLatestRate(CurrencyCode baseCurrency, CurrencyCode quoteCurrency) {
        Objects.requireNonNull(baseCurrency, "baseCurrency must not be null");
        Objects.requireNonNull(quoteCurrency, "quoteCurrency must not be null");
        if (baseCurrency == quoteCurrency) {
            return new FxRateSnapshot(
                baseCurrency,
                quoteCurrency,
                BigDecimal.ONE.setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN),
                BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN),
                "IDENTITY",
                Instant.now(clock),
                false
            );
        }

        String directPair = baseCurrency.name() + "_" + quoteCurrency.name();
        Optional<FxRateEntity> direct = fxRateRepository.findByPairCode(directPair);
        if (direct.isPresent()) {
            FxRateEntity entity = direct.get();
            return new FxRateSnapshot(
                baseCurrency,
                quoteCurrency,
                entity.getRate(),
                entity.getDailyChangePct(),
                entity.getSourceProvider(),
                entity.getAsOf(),
                entity.isStale()
            );
        }

        String inversePair = quoteCurrency.name() + "_" + baseCurrency.name();
        Optional<FxRateEntity> inverse = fxRateRepository.findByPairCode(inversePair);
        if (inverse.isPresent()) {
            FxRateEntity entity = inverse.get();
            BigDecimal invertedRate = BigDecimal.ONE
                .divide(entity.getRate(), Money.FINANCIAL_CONTEXT)
                .setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN);
            BigDecimal invertedChange = entity.getDailyChangePct() != null
                ? entity.getDailyChangePct().negate().setScale(4, RoundingMode.HALF_EVEN)
                : null;
            return new FxRateSnapshot(
                baseCurrency,
                quoteCurrency,
                invertedRate,
                invertedChange,
                entity.getSourceProvider(),
                entity.getAsOf(),
                entity.isStale()
            );
        }

        throw new PlatformException(
            ErrorCode.RESOURCE_NOT_FOUND,
            404,
            "Taxa de Câmbio Indisponível",
            "Nenhuma taxa de câmbio encontrada para o par " + directPair + "."
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FxRateSnapshot> getHistoricalRate(
        CurrencyCode baseCurrency,
        CurrencyCode quoteCurrency,
        LocalDate referenceDate
    ) {
        Objects.requireNonNull(baseCurrency, "baseCurrency must not be null");
        Objects.requireNonNull(quoteCurrency, "quoteCurrency must not be null");
        Objects.requireNonNull(referenceDate, "referenceDate must not be null");

        if (baseCurrency == quoteCurrency) {
            Instant endOfDay = referenceDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).minusSeconds(1);
            return Optional.of(new FxRateSnapshot(
                baseCurrency,
                quoteCurrency,
                BigDecimal.ONE.setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN),
                null,
                "IDENTITY",
                endOfDay,
                false
            ));
        }

        Instant cutoff = referenceDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).minusNanos(1);
        String directPair = baseCurrency.name() + "_" + quoteCurrency.name();
        Optional<FxRateHistoryEntity> direct =
            fxRateHistoryRepository.findFirstByIdPairCodeAndIdRecordedAtLessThanEqualOrderByIdRecordedAtDesc(
                directPair, cutoff);
        if (direct.isPresent()) {
            FxRateHistoryEntity entity = direct.get();
            return Optional.of(new FxRateSnapshot(
                baseCurrency,
                quoteCurrency,
                entity.getRate(),
                null,
                "HISTORY",
                entity.getId().getRecordedAt(),
                false
            ));
        }

        String inversePair = quoteCurrency.name() + "_" + baseCurrency.name();
        return fxRateHistoryRepository
            .findFirstByIdPairCodeAndIdRecordedAtLessThanEqualOrderByIdRecordedAtDesc(inversePair, cutoff)
            .map(entity -> new FxRateSnapshot(
                baseCurrency,
                quoteCurrency,
                BigDecimal.ONE.divide(entity.getRate(), Money.FINANCIAL_CONTEXT)
                    .setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN),
                null,
                "HISTORY",
                entity.getId().getRecordedAt(),
                false
            ));
    }

    /**
     * Fetches latest FX quotes outside of any database transaction via AwesomeAPI + Frankfurter fallback.
     */
    public Map<String, ParsedFxQuote> fetchLiveQuotesFromProviders() {
        try {
            SafeHttpClientPort.HttpResponsePayload payload = safeHttpClient.get(
                "AWESOME_API_FX",
                AWESOME_API_URI,
                Map.of("Accept", "application/json"),
                Duration.ofSeconds(8),
                256 * 1024
            );
            if (payload.statusCode() == 200) {
                Map<String, ParsedFxQuote> parsed = parseAwesomeApi(payload.body());
                if (!parsed.isEmpty()) {
                    return parsed;
                }
            }
        } catch (RuntimeException ex) {
            log.warn("AwesomeAPI FX fetch failed, falling back to Frankfurter ECB: {}", ex.getMessage());
        }

        try {
            SafeHttpClientPort.HttpResponsePayload payload = safeHttpClient.get(
                "FRANKFURTER_FX",
                FRANKFURTER_URI,
                Map.of("Accept", "application/json"),
                Duration.ofSeconds(8),
                256 * 1024
            );
            if (payload.statusCode() == 200) {
                return parseFrankfurter(payload.body());
            }
        } catch (RuntimeException ex) {
            log.warn("Frankfurter FX fallback also failed, keeping stale FX rates: {}", ex.getMessage());
        }
        return Map.of();
    }

    @Transactional
    public void persistFetchedQuotes(Map<String, ParsedFxQuote> quotes) {
        if (quotes == null || quotes.isEmpty()) {
            return;
        }
        Instant now = Instant.now(clock);
        for (Map.Entry<String, ParsedFxQuote> entry : quotes.entrySet()) {
            String pairCode = entry.getKey();
            ParsedFxQuote quote = entry.getValue();
            FxRateEntity entity = fxRateRepository.findByPairCode(pairCode)
                .orElseGet(() -> new FxRateEntity(
                    pairCode,
                    quote.rate(),
                    quote.dailyChangePct(),
                    quote.provider(),
                    now,
                    false,
                    now
                ));
            entity.update(quote.rate(), quote.dailyChangePct(), quote.provider(), now, false, now);
            fxRateRepository.save(entity);
            fxRateHistoryRepository.save(new FxRateHistoryEntity(pairCode, now, quote.rate()));
        }
    }

    private Map<String, ParsedFxQuote> parseAwesomeApi(byte[] body) {
        Map<String, ParsedFxQuote> map = new LinkedHashMap<>();
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        extractAwesomePair(root, "USDBRL", "USD_BRL", map);
        extractAwesomePair(root, "EURBRL", "EUR_BRL", map);
        extractAwesomePair(root, "EURUSD", "EUR_USD", map);
        if (map.containsKey("EUR_USD")) {
            BigDecimal eurUsd = map.get("EUR_USD").rate();
            BigDecimal usdEur = BigDecimal.ONE.divide(eurUsd, Money.FINANCIAL_CONTEXT)
                .setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN);
            BigDecimal eurUsdChange = map.get("EUR_USD").dailyChangePct();
            map.put("USD_EUR", new ParsedFxQuote(
                usdEur,
                eurUsdChange != null ? eurUsdChange.negate() : null,
                "AWESOME_API"
            ));
        }
        return map;
    }

    private void extractAwesomePair(
        JsonNode root,
        String jsonKey,
        String pairCode,
        Map<String, ParsedFxQuote> target
    ) {
        JsonNode node = root.get(jsonKey);
        if (node == null || !node.has("bid")) {
            return;
        }
        BigDecimal bid = new BigDecimal(node.get("bid").asString()).setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN);
        if (bid.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        BigDecimal pctChange = node.has("pctChange") && !node.get("pctChange").asString().isBlank()
            ? new BigDecimal(node.get("pctChange").asString()).setScale(4, RoundingMode.HALF_EVEN)
            : null;
        target.put(pairCode, new ParsedFxQuote(bid, pctChange, "AWESOME_API"));
    }

    private Map<String, ParsedFxQuote> parseFrankfurter(byte[] body) {
        Map<String, ParsedFxQuote> map = new LinkedHashMap<>();
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        JsonNode rates = root.get("rates");
        if (rates == null) {
            return map;
        }
        BigDecimal usdBrl = rates.has("BRL")
            ? new BigDecimal(rates.get("BRL").asString()).setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN)
            : null;
        BigDecimal usdEur = rates.has("EUR")
            ? new BigDecimal(rates.get("EUR").asString()).setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN)
            : null;
        if (usdBrl != null && usdBrl.compareTo(BigDecimal.ZERO) > 0) {
            map.put("USD_BRL", new ParsedFxQuote(usdBrl, null, "FRANKFURTER_ECB"));
        }
        if (usdEur != null && usdEur.compareTo(BigDecimal.ZERO) > 0) {
            map.put("USD_EUR", new ParsedFxQuote(usdEur, null, "FRANKFURTER_ECB"));
            BigDecimal eurUsd = BigDecimal.ONE.divide(usdEur, Money.FINANCIAL_CONTEXT)
                .setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN);
            map.put("EUR_USD", new ParsedFxQuote(eurUsd, null, "FRANKFURTER_ECB"));
            if (usdBrl != null && usdBrl.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal eurBrl = usdBrl.divide(usdEur, Money.FINANCIAL_CONTEXT)
                    .setScale(Money.FINANCIAL_SCALE, RoundingMode.HALF_EVEN);
                map.put("EUR_BRL", new ParsedFxQuote(eurBrl, null, "FRANKFURTER_ECB"));
            }
        }
        return map;
    }

    public record ParsedFxQuote(BigDecimal rate, BigDecimal dailyChangePct, String provider) {}
}
