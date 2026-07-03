package com.stocktracker.model.dto;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Aggregated numbers shown at the top of the portfolio dashboard.
 *
 * <p>We use {@link BigDecimal} for money to avoid floating-point rounding errors.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardSummaryDTO {
    private BigDecimal totalValue;
    private BigDecimal totalInvested;
    private BigDecimal profitLoss;
    private BigDecimal profitLossPercent;
    private BigDecimal balance;
}

