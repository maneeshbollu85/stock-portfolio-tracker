package com.stocktracker.controller;

import com.stocktracker.service.AnalyticsService;
import java.math.BigDecimal;
import java.util.Map.Entry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping
    public String analytics(@RequestParam(name = "userId") Long userId, Model model) {
        Entry<String, BigDecimal> best = analyticsService.getBestStock(userId).orElse(null);
        Entry<String, BigDecimal> worst = analyticsService.getWorstStock(userId).orElse(null);
        BigDecimal realized = analyticsService.calculateRealizedProfit(userId);
        BigDecimal unrealized = analyticsService.calculateUnrealizedProfit(userId);
        double winRate = analyticsService.calculateWinRate(userId);

        model.addAttribute("bestSymbol", best == null ? "-" : best.getKey());
        model.addAttribute("bestPL", best == null ? 0 : best.getValue());
        model.addAttribute("worstSymbol", worst == null ? "-" : worst.getKey());
        model.addAttribute("worstPL", worst == null ? 0 : worst.getValue());
        model.addAttribute("realized", realized);
        model.addAttribute("unrealized", unrealized);
        model.addAttribute("winRate", String.format("%.2f", winRate));

        return "analytics";
    }
}
