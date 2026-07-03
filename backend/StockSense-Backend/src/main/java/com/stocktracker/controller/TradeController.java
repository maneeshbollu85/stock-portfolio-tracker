package com.stocktracker.controller;

import com.stocktracker.model.dto.TradeRequestDTO;
import com.stocktracker.model.dto.TradeResultDTO;
import com.stocktracker.model.dto.TransactionDTO;
import com.stocktracker.model.entity.StockTransaction;
import com.stocktracker.model.entity.User;
import com.stocktracker.repository.UserRepository;
import com.stocktracker.service.TradeService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/trade")
@RequiredArgsConstructor
public class TradeController {

    private final TradeService tradeService;
    private final UserRepository userRepository;

    @PostMapping("/buy")
    public TradeResultDTO buy(@RequestBody TradeRequestDTO request) {
        User user = getCurrentUser();
        System.out.println("Selected Symbol: " + (request == null ? null : request.getSymbol()));
        return tradeService.buyStock(user.getId(), request.getSymbol(), request.getQuantity());
    }

    @PostMapping("/sell")
    public TradeResultDTO sell(@RequestBody TradeRequestDTO request) {
        User user = getCurrentUser();
        System.out.println("Selected Symbol: " + (request == null ? null : request.getSymbol()));
        return tradeService.sellStock(user.getId(), request.getSymbol(), request.getQuantity());
    }

    @GetMapping("/history")
    public List<TransactionDTO> history() {
        User user = getCurrentUser();
        List<StockTransaction> txs = tradeService.getTransactionHistory(user.getId());
        return txs.stream().map(tx -> TransactionDTO.builder()
                .id(tx.getId())
                .symbol(tx.getStock() != null ? tx.getStock().getSymbol() : "")
                .companyName(tx.getStock() != null ? tx.getStock().getCompanyName() : "")
                .type(tx.getType())
                .quantity(tx.getQuantity())
                .priceAtTransaction(tx.getPriceAtTransaction() != null ? tx.getPriceAtTransaction().doubleValue() : null)
                .totalAmount(tx.getTotalAmount() != null ? tx.getTotalAmount().doubleValue() : null)
                .transactionDate(tx.getTransactionDate())
                .build()).toList();
    }

    /**
     * Support traditional form POSTs (application/x-www-form-urlencoded) from non-AJAX flows.
     * Logs the received symbol and delegates to the trade service.
     */
    @PostMapping(value = "/buy", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public String buyStockForm(@RequestParam String symbol, @RequestParam(required = false) Integer quantity) {
        System.out.println("Received symbol: " + symbol);
        User user = getCurrentUser();
        int qty = quantity == null ? 1 : quantity;
        tradeService.buyStock(user.getId(), symbol, qty);
        return "OK";
    }

    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null || auth.getName().isBlank()) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}

