package com.stocktracker.exception;

import com.stocktracker.model.dto.TradeResultDTO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InsufficientBalanceException.class)
    public ResponseEntity<TradeResultDTO> handleInsufficientBalance(InsufficientBalanceException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(TradeResultDTO.builder()
                .success(false)
                .message(ex.getMessage())
                .build());
    }

    @ExceptionHandler(InsufficientSharesException.class)
    public ResponseEntity<TradeResultDTO> handleInsufficientShares(InsufficientSharesException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(TradeResultDTO.builder()
                .success(false)
                .message(ex.getMessage())
                .build());
    }

    @ExceptionHandler(StockNotFoundException.class)
    public ResponseEntity<TradeResultDTO> handleStockNotFound(StockNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(TradeResultDTO.builder()
                .success(false)
                .message(ex.getMessage())
                .build());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<TradeResultDTO> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(TradeResultDTO.builder()
                .success(false)
                .message(ex.getMessage())
                .build());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<TradeResultDTO> handleGeneric(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(TradeResultDTO.builder()
                .success(false)
                .message("Something went wrong. Please try again.")
                .build());
    }
}

