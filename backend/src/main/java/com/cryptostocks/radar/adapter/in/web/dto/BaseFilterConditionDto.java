package com.cryptostocks.radar.adapter.in.web.dto;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record BaseFilterConditionDto(
    @NotBlank(message = "Campo de filtro obrigatório.")
    String field,

    @NotNull(message = "Operador de filtro obrigatório.")
    FilterOperator operator,

    @NotNull(message = "Valor de filtro obrigatório.")
    Object value
) {}
