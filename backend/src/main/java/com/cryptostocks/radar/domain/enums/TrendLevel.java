package com.cryptostocks.radar.domain.enums;

public enum TrendLevel {
    ALTA_FORTE("Alta Forte", 2),
    ALTA("Alta", 1),
    NEUTRA("Neutra", 0),
    BAIXA("Baixa", -1),
    BAIXA_FORTE("Baixa Forte", -2);

    private final String labelPtBr;
    private final int rankOrder;

    TrendLevel(String labelPtBr, int rankOrder) {
        this.labelPtBr = labelPtBr;
        this.rankOrder = rankOrder;
    }

    public String labelPtBr() {
        return labelPtBr;
    }

    public int rankOrder() {
        return rankOrder;
    }

    public static TrendLevel fromScore(int score) {
        if (score >= 3) {
            return ALTA_FORTE;
        }
        if (score >= 1) {
            return ALTA;
        }
        if (score == 0) {
            return NEUTRA;
        }
        if (score >= -2) {
            return BAIXA;
        }
        return BAIXA_FORTE;
    }
}
