package com.cryptostocks.radar.adapter.in.web.dto;

import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.shared.domain.CurrencyCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record BaseRadarQueryRequest(
    @Valid
    @Size(max = 20, message = "No máximo 20 condições encadeadas são permitidas.")
    List<BaseFilterConditionDto> conditions,

    Boolean favoritesOnly,

    @Size(max = 40, message = "O termo de busca deve ter no máximo 40 caracteres.")
    @Pattern(regexp = "^[\\p{L}\\p{N}\\s._-]*$", message = "O termo de busca contém caracteres não permitidos.")
    String search,

    CurrencyCode currency,

    String sort,

    @Min(value = 0, message = "O parâmetro page deve ser >= 0.")
    Integer page,

    @Min(value = 1, message = "O parâmetro size deve estar entre 1 e 250.")
    @Max(value = 250, message = "O parâmetro size deve estar entre 1 e 250.")
    Integer size
) {
    public record AttentionVolumeQueryRequest(
        @Valid
        @Size(max = 20, message = "No máximo 20 condições encadeadas são permitidas.")
        List<BaseFilterConditionDto> conditions,

        Boolean favoritesOnly,

        @Size(max = 40, message = "O termo de busca deve ter no máximo 40 caracteres.")
        @Pattern(regexp = "^[\\p{L}\\p{N}\\s._-]*$", message = "O termo de busca contém caracteres não permitidos.")
        String search,

        CurrencyCode currency,

        String sort,

        @Min(value = 0, message = "O parâmetro page deve ser >= 0.")
        Integer page,

        @Min(value = 1, message = "O parâmetro size deve estar entre 1 e 250.")
        @Max(value = 250, message = "O parâmetro size deve estar entre 1 e 250.")
        Integer size,

        Boolean onlyTriggered
    ) {}

    public record MovingAveragesQueryRequest(
        @Valid
        @Size(max = 20, message = "No máximo 20 condições encadeadas são permitidas.")
        List<BaseFilterConditionDto> conditions,

        Boolean favoritesOnly,

        @Size(max = 40, message = "O termo de busca deve ter no máximo 40 caracteres.")
        @Pattern(regexp = "^[\\p{L}\\p{N}\\s._-]*$", message = "O termo de busca contém caracteres não permitidos.")
        String search,

        CurrencyCode currency,

        String sort,

        @Min(value = 0, message = "O parâmetro page deve ser >= 0.")
        Integer page,

        @Min(value = 1, message = "O parâmetro size deve estar entre 1 e 250.")
        @Max(value = 250, message = "O parâmetro size deve estar entre 1 e 250.")
        Integer size,

        MovingAverageType maType
    ) {}
}
