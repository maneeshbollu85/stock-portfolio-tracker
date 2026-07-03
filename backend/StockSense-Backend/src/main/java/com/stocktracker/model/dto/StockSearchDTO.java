package com.stocktracker.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A single search result from Alpha Vantage SYMBOL_SEARCH.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockSearchDTO {

    private String symbol;
    private String name;
    private String type;
    private String region;
    private String currency;
}

