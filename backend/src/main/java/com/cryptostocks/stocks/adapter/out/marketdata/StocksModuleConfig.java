package com.cryptostocks.stocks.adapter.out.marketdata;

import com.cryptostocks.stocks.domain.service.AccelerationScoringService;
import com.cryptostocks.stocks.domain.service.FundamentalMetricEvaluator;
import com.cryptostocks.stocks.domain.service.LiquidityClassifier;
import com.cryptostocks.stocks.domain.service.PostEarningsReactionCalculator;
import com.cryptostocks.stocks.domain.service.SectorPerformanceAggregator;
import com.cryptostocks.stocks.domain.service.UsMarketCalendar;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires pure Java domain services and configuration properties for the stocks module.
 */
@Configuration
@EnableConfigurationProperties(StocksProvidersProperties.class)
public class StocksModuleConfig {

    @Bean
    public UsMarketCalendar usMarketCalendar() {
        return new UsMarketCalendar();
    }

    @Bean
    public LiquidityClassifier liquidityClassifier() {
        return new LiquidityClassifier();
    }

    @Bean
    public FundamentalMetricEvaluator fundamentalMetricEvaluator() {
        return new FundamentalMetricEvaluator();
    }

    @Bean
    public SectorPerformanceAggregator sectorPerformanceAggregator() {
        return new SectorPerformanceAggregator();
    }

    @Bean
    public AccelerationScoringService accelerationScoringService() {
        return new AccelerationScoringService();
    }

    @Bean
    public PostEarningsReactionCalculator postEarningsReactionCalculator() {
        return new PostEarningsReactionCalculator();
    }
}
