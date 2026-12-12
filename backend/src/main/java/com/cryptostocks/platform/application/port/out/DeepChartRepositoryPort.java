package com.cryptostocks.platform.application.port.out;

import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import com.cryptostocks.shared.domain.OwnerId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeepChartRepositoryPort {

    DeepChartAnalysis save(DeepChartAnalysis analysis);

    Optional<DeepChartAnalysis> findByIdAndOwner(UUID id, OwnerId ownerId);

    PageSlice<DeepChartAnalysis> findAllByOwnerOrderByCreatedAtDesc(OwnerId ownerId, int page, int size);

    boolean deleteByIdAndOwner(UUID id, OwnerId ownerId);

    record PageSlice<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
    ) {
        public PageSlice {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }
}
