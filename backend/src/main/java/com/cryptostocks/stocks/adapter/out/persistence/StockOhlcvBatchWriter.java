package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * High-throughput idempotent batch upsert writer for TimescaleDB hypertable st_stock_ohlcv_daily.
 */
@Component
public class StockOhlcvBatchWriter {

    private static final String UPSERT_SQL = """
        INSERT INTO st_stock_ohlcv_daily (
            ticker, bucket_time, trade_date, open_price, high_price, low_price, close_price, adjusted_close, volume
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT (ticker, bucket_time) DO UPDATE SET
            trade_date = EXCLUDED.trade_date,
            open_price = EXCLUDED.open_price,
            high_price = EXCLUDED.high_price,
            low_price = EXCLUDED.low_price,
            close_price = EXCLUDED.close_price,
            adjusted_close = EXCLUDED.adjusted_close,
            volume = EXCLUDED.volume
        """;

    private final JdbcTemplate jdbcTemplate;

    public StockOhlcvBatchWriter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public int upsertAll(List<StockOhlcvBar> bars) {
        if (bars == null || bars.isEmpty()) {
            return 0;
        }
        jdbcTemplate.batchUpdate(UPSERT_SQL, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                StockOhlcvBar bar = bars.get(i);
                ps.setString(1, bar.ticker());
                ps.setTimestamp(2, Timestamp.from(bar.bucketTime()));
                ps.setDate(3, Date.valueOf(bar.tradeDate()));
                ps.setBigDecimal(4, bar.openPrice());
                ps.setBigDecimal(5, bar.highPrice());
                ps.setBigDecimal(6, bar.lowPrice());
                ps.setBigDecimal(7, bar.closePrice());
                ps.setBigDecimal(8, bar.adjustedClose());
                ps.setBigDecimal(9, bar.volume());
            }

            @Override
            public int getBatchSize() {
                return bars.size();
            }
        });
        return bars.size();
    }
}
