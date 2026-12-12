package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase.DeepChartHistoryPage;
import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import java.util.List;

public record DeepChartHistoryPageResponse(
    List<DeepChartAnalysisResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    List<String> acceptedFormats,
    long maxFileSizeBytes
) {
    public static final List<String> ACCEPTED_FORMATS = List.of("image/png", "image/jpeg", "image/webp");

    public static DeepChartHistoryPageResponse from(DeepChartHistoryPage historyPage) {
        return new DeepChartHistoryPageResponse(
            historyPage.items().stream().map(DeepChartAnalysisResponse::from).toList(),
            historyPage.page(),
            historyPage.size(),
            historyPage.totalElements(),
            historyPage.totalPages(),
            ACCEPTED_FORMATS,
            DeepChartAnalysis.MAX_FILE_SIZE_BYTES
        );
    }
}
