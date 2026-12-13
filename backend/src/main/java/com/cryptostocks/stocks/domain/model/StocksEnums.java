package com.cryptostocks.stocks.domain.model;

/**
 * Canonical domain enumerations for Stocks Intelligence (004).
 * Pure Java — zero framework imports.
 */
public final class StocksEnums {

    private StocksEnums() {
    }

    public enum SectorCode {
        INFORMATION_TECHNOLOGY("Tecnologia da Informação"),
        HEALTH_CARE("Saúde"),
        FINANCIALS("Financeiro"),
        CONSUMER_DISCRETIONARY("Consumo Discricionário"),
        COMMUNICATION_SERVICES("Serviços de Comunicação"),
        INDUSTRIALS("Indústria"),
        CONSUMER_STAPLES("Consumo Básico"),
        ENERGY("Energia"),
        UTILITIES("Utilidade Pública"),
        REAL_ESTATE("Imobiliário"),
        MATERIALS("Materiais Básicos"),
        LIFE_SCIENCES("Ciências da Vida");

        private final String displayNamePt;

        SectorCode(String displayNamePt) {
            this.displayNamePt = displayNamePt;
        }

        public String displayNamePt() {
            return displayNamePt;
        }
    }

    public enum SectorPeriod {
        DAY, WEEK, MONTH, YEAR
    }

    public enum HighlightCategory {
        GAINERS, LOSERS, MOST_ACTIVE
    }

    public enum ChartRange {
        ONE_MONTH(30),
        SIX_MONTHS(182),
        ONE_YEAR(365),
        FIVE_YEARS(1826);

        private final int calendarDays;

        ChartRange(int calendarDays) {
            this.calendarDays = calendarDays;
        }

        public int calendarDays() {
            return calendarDays;
        }
    }

    public enum EarningsHorizon {
        TODAY, NEXT_7_DAYS, NEXT_30_DAYS, ALL
    }

    public enum GenerationSource {
        AI_GEMINI, AI_OLLAMA, DETERMINISTIC_FALLBACK
    }

    public enum MarketSessionState {
        OPEN, PRE_MARKET, AFTER_HOURS, CLOSED
    }

    public enum PriceDirection {
        UP, DOWN, FLAT
    }

    public enum LiquidityTier {
        MEGA, LARGE, MID, SMALL
    }

    public enum CadenceTier {
        INTRADAY_15M, DAILY, QUARTERLY_13F, WEEKDAY_TWICE
    }

    public enum FreshnessStatus {
        FRESH, STALE, DEGRADED
    }

    public enum HolidayClosureType {
        FULL_CLOSE, EARLY_CLOSE_1300
    }

    public enum ReleaseSession {
        BMO, AMC, DMT, TBD
    }

    public enum EarningsStatus {
        SCHEDULED, REPORTED
    }

    public enum ReactionReferenceType {
        PENDING, INTRADAY_LATEST, CLOSE_TO_CLOSE
    }

    public enum AccelerationStage {
        EARLY_GREEN(StageColor.GREEN, "Estágio Inicial"),
        HEATED_YELLOW(StageColor.YELLOW, "Aquecido / Estendido"),
        BREAKOUT_ADVANCED(StageColor.CYAN, "Rompimento / Aceleração Avançada");

        private final StageColor color;
        private final String labelPt;

        AccelerationStage(StageColor color, String labelPt) {
            this.color = color;
            this.labelPt = labelPt;
        }

        public StageColor color() {
            return color;
        }

        public String labelPt() {
            return labelPt;
        }
    }

    public enum StageColor {
        GREEN, YELLOW, CYAN
    }

    public enum ReportEditionType {
        PRE_MARKET("Pré-Mercado"),
        MARKET_CLOSE("Fechamento");

        private final String labelPt;

        ReportEditionType(String labelPt) {
            this.labelPt = labelPt;
        }

        public String labelPt() {
            return labelPt;
        }
    }

    public enum InsiderTransactionType {
        BUY, SELL
    }

    public enum HoldingChangeType {
        NEW, INCREASED, REDUCED, UNCHANGED, EXITED
    }

    public enum EtfCategory {
        BROAD_INDEX, THEMATIC, SECTOR
    }

    public enum DividendFrequency {
        MONTHLY, QUARTERLY, SEMI_ANNUAL, ANNUAL, SPECIAL
    }

    public enum EconomicEventStatus {
        SCHEDULED, RELEASED
    }

    public enum IpoStatus {
        UPCOMING, PRICED, WITHDRAWN
    }

    public enum MacroIndexCode {
        IBOVESPA, SP500, NASDAQ, USDBRL
    }
}
