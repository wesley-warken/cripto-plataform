package com.cryptostocks.radar.adapter.in.web;

import com.cryptostocks.radar.adapter.in.web.dto.RadarMetadataResponse;
import com.cryptostocks.radar.adapter.in.web.dto.RadarMetadataResponse.FilterableColumnItem;
import com.cryptostocks.radar.adapter.in.web.dto.RadarMetadataResponse.ViewMetadataItem;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase.RadarMetadataSummary;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import com.cryptostocks.radar.domain.filter.RadarFilterField;
import com.cryptostocks.radar.domain.filter.RadarFilterFieldRegistry;
import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/radar/metadata")
public class RadarMetadataController {

    private final QueryRadarViewUseCase queryUseCase;

    public RadarMetadataController(QueryRadarViewUseCase queryUseCase) {
        this.queryUseCase = queryUseCase;
    }

    @GetMapping
    public RadarMetadataResponse getMetadata() {
        RadarMetadataSummary summary = queryUseCase.getMetadata();
        List<ViewMetadataItem> views = Arrays.stream(RadarViewKey.values())
            .map(this::toViewMetadata)
            .toList();

        return new RadarMetadataResponse(
            summary.universeSize(),
            summary.indicatorCadenceMinutes(),
            summary.macroCadenceMinutes(),
            summary.latestCycleAsOf(),
            summary.dataStatus(),
            summary.nonAdvisoryNotice(),
            views
        );
    }

    private ViewMetadataItem toViewMetadata(RadarViewKey viewKey) {
        List<FilterableColumnItem> columns = RadarFilterFieldRegistry.fieldsFor(viewKey).stream()
            .filter(RadarFilterField::filterable)
            .map(f -> new FilterableColumnItem(
                f.apiName(),
                f.labelPtBr(),
                f.valueType(),
                f.allowedOperators().stream().sorted().toList(),
                f.allowedEnumValues()
            ))
            .toList();
        return new ViewMetadataItem(
            viewKey.slug(),
            viewKey.label(),
            viewKey.endpoint(),
            viewKey.defaultOverlays(),
            columns
        );
    }
}
