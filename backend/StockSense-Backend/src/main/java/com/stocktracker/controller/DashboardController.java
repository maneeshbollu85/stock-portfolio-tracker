package com.stocktracker.controller;

import com.stocktracker.model.dto.DashboardSummaryDTO;
import com.stocktracker.model.entity.Portfolio;
import com.stocktracker.model.entity.Stock;
import com.stocktracker.model.entity.StockTransaction;
import com.stocktracker.model.entity.User;
import com.stocktracker.repository.UserRepository;
import com.stocktracker.service.DashboardService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.ui.Model;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Portfolio dashboard page (Phase 6).
 */
@Controller
@RequiredArgsConstructor
@Slf4j
public class DashboardController {

    private final DashboardService dashboardService;
    private final UserRepository userRepository;

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        User user = getCurrentUser();

        DashboardSummaryDTO summary = dashboardService.getSummary(user.getId());
        List<Portfolio> portfolio = dashboardService.getPortfolio(user.getId());
        List<StockTransaction> recentTx = dashboardService.getRecentTransactions(user.getId(), 10);

        // Charts
        Map<String, BigDecimal> allocation = dashboardService.getAllocationBySymbol(user.getId());
        Map<String, BigDecimal> profitLossBySymbol = dashboardService.getProfitLossBySymbol(user.getId());

        List<String> lineLabels = dashboardService.buildLast30DayLabels();
        List<BigDecimal> lineData = dashboardService.buildMock30DayPortfolioValues(user.getId());

        model.addAttribute("summary", summary);
        model.addAttribute("portfolio", portfolio);
        model.addAttribute("recentTransactions", recentTx);

        model.addAttribute("pieLabels", allocation.keySet().stream().toList());
        model.addAttribute("pieData", allocation.values().stream().map(v -> v.setScale(2, RoundingMode.HALF_UP)).toList());

        model.addAttribute("barLabels", profitLossBySymbol.keySet().stream().toList());
        model.addAttribute("barData", profitLossBySymbol.values().stream().map(v -> v.setScale(2, RoundingMode.HALF_UP)).toList());

        model.addAttribute("lineLabels", lineLabels);
        model.addAttribute("lineData", lineData);

        // Table helper values (computed in the controller to keep templates simpler)
        model.addAttribute("moneyScale", 2);
        model.addAttribute("userId", user.getId());

        return "dashboard";
    }

    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null || auth.getName().isBlank()) {
            throw new IllegalArgumentException("Not authenticated");
        }
        // JwtAuthFilter sets authentication name to the email (see TradeController usage pattern).
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}

