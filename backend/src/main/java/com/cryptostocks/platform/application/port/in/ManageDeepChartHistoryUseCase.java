package com.cryptostocks.platform.application.port.in;

import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import java.util.List;
import java.util.UUID;

public interface ManageDeepChartHistoryUseCase {

    DeepChartHistoryPage listHistory(int page, int size);

    DeepChartAnalysis getById(UUID analysisId);

    SanitizedImageContent loadSanitizedImage(UUID analysisId);

    void delete(UUID analysisId);

    record DeepChartHistoryPage(
        List<DeepChartAnalysis> items,
        int page,
        int size,
        long totalElements,
        int totalPages
    ) {
        public DeepChartHistoryPage {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    record SanitizedImageContent(byte[] bytes, String mimeType) {}
}
