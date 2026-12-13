package com.cryptostocks.radar.adapter.in.web;

import com.cryptostocks.radar.adapter.in.web.dto.MacroHeaderResponse;
import com.cryptostocks.radar.adapter.in.web.dto.MacroHeaderResponse.MacroIndicatorItem;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.application.port.in.GetMacroHeaderUseCase;
import com.cryptostocks.radar.application.port.in.GetMacroHeaderUseCase.MacroHeaderResult;
import com.cryptostocks.radar.domain.model.MacroIndicator;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/radar/macro")
public class RadarMacroController {

    private final GetMacroHeaderUseCase macroHeaderUseCase;

    public RadarMacroController(GetMacroHeaderUseCase macroHeaderUseCase) {
        this.macroHeaderUseCase = macroHeaderUseCase;
    }

    @GetMapping
    public MacroHeaderResponse getMacroHeader() {
        MacroHeaderResult result = macroHeaderUseCase.getMacroHeader();
        List<MacroIndicatorItem> items = result.indicators().stream()
            .map(this::toItem)
            .toList();
        return new MacroHeaderResponse(
            items,
            result.refreshCadenceMinutes(),
            result.asOf(),
            result.nonAdvisoryNotice()
        );
    }

    private MacroIndicatorItem toItem(MacroIndicator ind) {
        String unavailableMsg = ind.status() == RadarFreshnessStatus.UNAVAILABLE
            ? "Leitura temporariamente indisponível na fonte pública."
            : (ind.status() == RadarFreshnessStatus.STALE
                ? "Exibindo última leitura válida conhecida; fonte temporariamente degradada."
                : null);
        return new MacroIndicatorItem(
            ind.indicatorKey(),
            ind.displayLabel(),
            ind.numericValue() != null ? ind.numericValue().toPlainString() : null,
            ind.unit(),
            ind.classification(),
            ind.changePct24h() != null ? ind.changePct24h().toPlainString() : null,
            ind.status(),
            ind.isStale(),
            ind.sourceProvider(),
            ind.sourceAsOf(),
            unavailableMsg
        );
    }
}
