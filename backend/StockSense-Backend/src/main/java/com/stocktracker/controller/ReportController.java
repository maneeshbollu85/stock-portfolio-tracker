package com.stocktracker.controller;

import com.lowagie.text.DocumentException;
import com.stocktracker.service.ReportService;
import java.net.URLEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Report endpoints for PDF and Excel exports.
 */
@Controller
@RequestMapping("/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@RequestParam(name = "userId") Long userId) {
        try {
            byte[] bytes = reportService.generatePdfReport(userId);
            String filename = "portfolio-report-" + userId + ".pdf";
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", URLEncoder.encode(filename, "UTF-8"));
            return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
        } catch (DocumentException de) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> excel(@RequestParam(name = "userId") Long userId) {
        try {
            byte[] bytes = reportService.generateExcelReport(userId);
            String filename = "transactions-" + userId + ".xlsx";
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDispositionFormData("attachment", URLEncoder.encode(filename, "UTF-8"));
            return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
