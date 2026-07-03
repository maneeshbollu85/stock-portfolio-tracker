package com.stocktracker.model.dto;

import java.util.List;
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
public class PortfolioSummaryDTO {
    private Double totalValue;
    private Double totalInvested;
    private Double totalProfitLoss;
    private Double totalProfitLossPercent;
    private Double availableBalance;
    private List<PortfolioItemDTO> holdings;
}

