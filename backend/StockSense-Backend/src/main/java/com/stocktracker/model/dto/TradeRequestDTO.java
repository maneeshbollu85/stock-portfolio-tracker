package com.stocktracker.model.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TradeRequestDTO {
    private String symbol;
    private Integer quantity;
}

