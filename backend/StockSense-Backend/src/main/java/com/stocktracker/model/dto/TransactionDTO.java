package com.stocktracker.model.dto;

import com.stocktracker.model.enums.TransactionType;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionDTO {
    private Long id;
    private String symbol;
    private String companyName;
    private TransactionType type;
    private Integer quantity;
    private Double priceAtTransaction;
    private Double totalAmount;
    private Instant transactionDate;
}

