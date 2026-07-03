package com.stocktracker.controller;

import com.stocktracker.model.entity.User;
import com.stocktracker.model.entity.WatchList;
import com.stocktracker.repository.UserRepository;
import com.stocktracker.service.WatchListService;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Watchlist pages + actions (Phase 7).
 */
@Controller
@RequestMapping("/watchlist")
@RequiredArgsConstructor
public class WatchListController {

    private final WatchListService watchListService;
    private final UserRepository userRepository;

    @GetMapping
    public String watchlist(Model model) {
        User user = getCurrentUser();
        List<WatchList> rows = watchListService.getUserWatchlist(user.getId());
        model.addAttribute("watchlist", rows);
        return "watchlist";
    }

    @PostMapping("/add")
    public String add(
            @RequestParam("symbol") String symbol,
            @RequestParam("targetPrice") BigDecimal targetPrice,
            @RequestParam(value = "redirect", required = false) String redirect,
            RedirectAttributes ra
    ) {
        User user = getCurrentUser();
        System.out.println("Selected Symbol: " + symbol);
        try {
            watchListService.addToWatchlist(user.getId(), symbol, targetPrice);
            ra.addFlashAttribute("success", "Added " + symbol.toUpperCase() + " to watchlist.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + (redirect != null && !redirect.isBlank() ? redirect : "/watchlist");
    }

    @PostMapping("/remove")
    public String remove(@RequestParam("id") Long id, RedirectAttributes ra) {
        User user = getCurrentUser();
        try {
            watchListService.removeFromWatchlist(user.getId(), id);
            ra.addFlashAttribute("success", "Removed from watchlist.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/watchlist";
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

