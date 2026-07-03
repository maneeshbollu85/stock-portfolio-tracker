package com.stocktracker.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Real-time quote data returned to the UI.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockPriceDTO {

    private String symbol;
    private Double currentPrice;
    private Double change;
    private Double changePercent;
    private Double previousClose;
    private String lastUpdated;
}

