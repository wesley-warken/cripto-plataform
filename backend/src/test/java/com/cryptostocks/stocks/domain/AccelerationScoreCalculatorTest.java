package com.cryptostocks.stocks.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.cryptostocks.stocks.domain.model.AccelerationScore;
import com.cryptostocks.stocks.domain.model.StocksEnums.AccelerationStage;
import com.cryptostocks.stocks.domain.model.StocksEnums.StageColor;
import com.cryptostocks.stocks.domain.service.AccelerationScoringService;
import com.cryptostocks.stocks.domain.service.AccelerationScoringService.AccelerationInput;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AccelerationScoreCalculatorTest {

    private final AccelerationScoringService scoringService = new AccelerationScoringService();

    @Test
    @DisplayName("Classifies BREAKOUT_ADVANCED (CYAN) on high score, constructive RSI < 70, near 52w high, and strong positive volume")
    void shouldClassifyBreakoutAdvancedDeterministically() {
        AccelerationInput input = new AccelerationInput(
            new BigDecimal("142.00"),
            new BigDecimal("3.80"),
            new BigDecimal("12.50"),
            new BigDecimal("55.00"),
            new BigDecimal("136.00"),
            new BigDecimal("125.00"),
            new BigDecimal("63.40"),
            new BigDecimal("-2.10"),
            new BigDecimal("95000000"),
            new BigDecimal("50000000"),
            new BigDecimal("8.50"),
            new BigDecimal("4.20"),
            new BigDecimal("32.00")
        );

        AccelerationScore score = scoringService.evaluate(input);
        assertThat(score.score()).isGreaterThanOrEqualTo(90);
        assertThat(score.stage()).isEqualTo(AccelerationStage.BREAKOUT_ADVANCED);
        assertThat(score.stageColor()).isEqualTo(StageColor.CYAN);
        assertThat(score.breakdown().total()).isEqualTo(score.score());
        assertThat(score.breakdown().relativeVolumePts()).isEqualTo(15);
    }

    @Test
    @DisplayName("Never awards high volume points on a negative price day (distribution guard)")
    void shouldNotRewardHighVolumeOnNegativeDay() {
        AccelerationInput negativeHighVol = new AccelerationInput(
            new BigDecimal("100.00"),
            new BigDecimal("-4.50"),
            new BigDecimal("4.00"),
            new BigDecimal("15.00"),
            new BigDecimal("98.00"),
            new BigDecimal("95.00"),
            new BigDecimal("55.00"),
            new BigDecimal("-10.00"),
            new BigDecimal("120000000"),
            new BigDecimal("40000000"),
            new BigDecimal("2.00"),
            new BigDecimal("-1.00"),
            new BigDecimal("12.00")
        );

        AccelerationScore score = scoringService.evaluate(negativeHighVol);
        assertThat(score.breakdown().relativeVolumePts()).isLessThanOrEqualTo(5);
    }

    @Test
    @DisplayName("Classifies HEATED_YELLOW when score >= 65 and RSI >= 70")
    void shouldClassifyHeatedYellowOnOverheatedRsi() {
        AccelerationInput overheated = new AccelerationInput(
            new BigDecimal("200.00"),
            new BigDecimal("2.10"),
            new BigDecimal("15.00"),
            new BigDecimal("48.00"),
            new BigDecimal("185.00"),
            new BigDecimal("170.00"),
            new BigDecimal("74.50"),
            new BigDecimal("-1.00"),
            new BigDecimal("40000000"),
            new BigDecimal("28000000"),
            new BigDecimal("5.00"),
            new BigDecimal("3.00"),
            new BigDecimal("18.00")
        );

        AccelerationScore score = scoringService.evaluate(overheated);
        assertThat(score.score()).isGreaterThanOrEqualTo(65);
        assertThat(score.stage()).isEqualTo(AccelerationStage.HEATED_YELLOW);
        assertThat(score.stageColor()).isEqualTo(StageColor.YELLOW);
    }
}
