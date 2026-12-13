package com.cryptostocks.stocks.domain.model;

import java.math.MathContext;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.util.regex.Pattern;

public final class StocksConstants {

    public static final ZoneId NY_ZONE = ZoneId.of("America/New_York");
    public static final ZoneId BRT_ZONE = ZoneId.of("America/Sao_Paulo");
    public static final String DISPLAY_TIMEZONE = "America/Sao_Paulo";
    public static final MathContext DECIMAL_MC = new MathContext(20, RoundingMode.HALF_EVEN);
    public static final Pattern TICKER_PATTERN = Pattern.compile("^[A-Z0-9.\\-]{1,12}$");

    public static final String MARKET_FOCUS_LABEL_PT = "Ações Americanas (EUA — Top 200)";

    public static final String VOLUME_DIRECTION_HINT_PT =
        "Alto volume representa soma de compras e vendas e ocorre tanto em altas quanto em quedas.";

    public static final String NON_ADVISORY_DISCLAIMER_PT =
        "Conteúdo estritamente informativo baseado em dados públicos de mercado dos EUA. "
        + "Não constitui recomendação de compra, venda ou alocação de ativos.";

    public static final String FORM_13F_LAG_DISCLOSURE_PT =
        "Dados públicos do Formulário 13F (SEC EDGAR) refletem posições ao final do trimestre declarado "
        + "com defasagem regulatória de até 45 dias e podem não representar a carteira atual do gestor.";

    private StocksConstants() {
    }
}
