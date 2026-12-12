package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.shared.domain.CurrencyCode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateGlobalPreferencesRequest(
    @NotNull(message = "A moeda preferencial é obrigatória (USD, BRL ou EUR).")
    CurrencyCode preferredCurrency,

    @Pattern(
        regexp = "^(PORTFOLIO|RADAR|STOCKS|BUBBLE|TECHNICAL_ANALYSIS|SOCIAL|DEEP_CHART|MONITOR_ALERTS|NEWS|MONEY_FLOW|TOPO_HUNTER)$",
        message = "Módulo ativo inválido."
    )
    String lastActiveModule,

    @Size(max = 64, message = "Fuso horário excede 64 caracteres.")
    @Pattern(
        regexp = "^[A-Za-z_]+/[A-Za-z0-9_+-]+(/[A-Za-z0-9_+-]+)?$|^UTC$",
        message = "Formato de fuso horário IANA inválido."
    )
    String displayTimezone
) {}
