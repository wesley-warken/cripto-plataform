package com.cryptostocks.radar.adapter.in.web;

import com.cryptostocks.radar.adapter.in.web.dto.InlineChartResponse;
import com.cryptostocks.radar.adapter.in.web.dto.InlineChartResponse.InlineChartBollingerPointDto;
import com.cryptostocks.radar.adapter.in.web.dto.InlineChartResponse.InlineChartCandleDto;
import com.cryptostocks.radar.adapter.in.web.dto.InlineChartResponse.InlineChartRsiPointDto;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase.InlineChartResult;
import com.cryptostocks.radar.domain.enums.ChartOverlay;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.util.List;
import java.util.Locale;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/radar/assets")
public class RadarInlineChartController {

    private final GetInlineChartUseCase inlineChartUseCase;

    public RadarInlineChartController(GetInlineChartUseCase inlineChartUseCase) {
        this.inlineChartUseCase = inlineChartUseCase;
    }

    @GetMapping("/{symbol}/inline-chart")
    public InlineChartResponse getInlineChart(
        @PathVariable String symbol,
        @RequestParam(defaultValue = "4h") String timeframe,
        @RequestParam(required = false) List<ChartOverlay> overlays,
        @RequestParam(required = false) CurrencyCode currency,
        @RequestParam(defaultValue = "150") int limit
    ) {
        if (symbol == null || !symbol.trim().toUpperCase(Locale.ROOT).matches("^[A-Z0-9]{1,20}$")) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Símbolo Inválido",
                "O símbolo deve conter de 1 a 20 caracteres alfanuméricos."
            );
        }
        RadarTimeframe parsedTf;
        try {
            parsedTf = RadarTimeframe.fromCode(timeframe);
        } catch (IllegalArgumentException ex) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Timeframe Inválido",
                "Timeframe suportado: 30m, 1h, 4h, 1d ou 1w."
            );
        }
        if (overlays != null && overlays.size() > 6) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Excesso de Overlays",
                "No máximo 6 overlays podem ser solicitados simultaneamente."
            );
        }
        if (limit < 50 || limit > 300) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Limite de Candles Inválido",
                "O parâmetro limit deve estar entre 50 e 300."
            );
        }

        InlineChartResult res = inlineChartUseCase.getInlineChart(
            symbol.trim().toUpperCase(Locale.ROOT),
            parsedTf,
            overlays,
            currency,
            limit
        );

        List<InlineChartCandleDto> candles = res.candles().stream()
            .map(c -> new InlineChartCandleDto(
                c.openTime(),
                c.open().toPlainString(),
                c.high().toPlainString(),
                c.low().toPlainString(),
                c.close().toPlainString(),
                c.volume().toPlainString()
            ))
            .toList();

        List<InlineChartRsiPointDto> rsi = res.rsiSeries().stream()
            .map(p -> new InlineChartRsiPointDto(
                p.time(),
                p.rsi() != null ? p.rsi().toPlainString() : null,
                p.rsiMa() != null ? p.rsiMa().toPlainString() : null
            ))
            .toList();

        List<InlineChartBollingerPointDto> bollinger = res.bollingerOverlay() == null
            ? null
            : res.bollingerOverlay().stream()
                .map(b -> new InlineChartBollingerPointDto(
                    b.time(),
                    b.upper() != null ? b.upper().toPlainString() : null,
                    b.middle() != null ? b.middle().toPlainString() : null,
                    b.lower() != null ? b.lower().toPlainString() : null
                ))
                .toList();

        return new InlineChartResponse(
            res.symbol(),
            res.name(),
            res.rank(),
            res.timeframe().code(),
            res.currency(),
            res.priceDecimalPlaces(),
            candles,
            rsi,
            res.activeOverlays(),
            bollinger,
            res.asOf(),
            res.stale(),
            res.dataStatus(),
            res.nonAdvisoryNotice()
        );
    }
}
