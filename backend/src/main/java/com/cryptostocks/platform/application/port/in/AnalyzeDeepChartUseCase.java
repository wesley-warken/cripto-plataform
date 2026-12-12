package com.cryptostocks.platform.application.port.in;

import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import com.cryptostocks.platform.domain.deepchart.DeepChartMarketHint;
import java.util.UUID;

public interface AnalyzeDeepChartUseCase {

    DeepChartAnalysis analyze(AnalyzeChartCommand command);

    DeepChartAnalysis retry(UUID analysisId);

    record AnalyzeChartCommand(
        byte[] rawBytes,
        String originalFilename,
        String declaredContentType,
        DeepChartMarketHint marketHint
    ) {}
}
