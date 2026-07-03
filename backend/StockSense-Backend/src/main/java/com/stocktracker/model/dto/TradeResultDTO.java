package com.stocktracker.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * JSON response for buy/sell operations.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TradeResultDTO {
    private boolean success;
    private String message;
    private Double newBalance;
    private Double profitLoss; // for sells
    private String stockSymbol;
    private Integer quantity;
    private Double price;
    private Double totalAmount;
}

