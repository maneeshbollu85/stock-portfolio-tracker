package com.stocktracker.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.stocktracker.model.entity.Portfolio;
import com.stocktracker.model.entity.StockTransaction;
import com.stocktracker.repository.StockTransactionRepository;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

/**
 * Report generation service for PDF and Excel exports (Phase 8).
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private final DashboardService dashboardService;
    private final StockTransactionRepository stockTransactionRepository;

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    /**
     * Generates a PDF portfolio report for the given user.
     */
    public byte[] generatePdfReport(Long userId) throws DocumentException {
        var summary = dashboardService.getSummary(userId);
        List<Portfolio> holdings = dashboardService.getPortfolio(userId);

        Document doc = new Document(PageSize.A4.rotate(), 36, 36, 36, 36);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        Font h1 = new Font(Font.HELVETICA, 18, Font.BOLD);
        Font h2 = new Font(Font.HELVETICA, 12, Font.BOLD);
        Font normal = new Font(Font.HELVETICA, 10, Font.NORMAL);

        Paragraph title = new Paragraph("Stock Portfolio Report", h1);
        title.setAlignment(Element.ALIGN_CENTER);
        doc.add(title);

        Paragraph meta = new Paragraph("Generated: " + TS_FMT.format(Instant.now()), normal);
        meta.setAlignment(Element.ALIGN_CENTER);
        doc.add(meta);

        doc.add(new Paragraph(" "));

        // Summary table
        PdfPTable sumTable = new PdfPTable(2);
        sumTable.setWidthPercentage(50);
        sumTable.setHorizontalAlignment(Element.ALIGN_LEFT);
        sumTable.addCell(cell("Total Value", h2));
        sumTable.addCell(cell(summary.getTotalValue().toPlainString(), normal));
        sumTable.addCell(cell("Total Invested", h2));
        sumTable.addCell(cell(summary.getTotalInvested().toPlainString(), normal));
        sumTable.addCell(cell("Profit / Loss", h2));
        sumTable.addCell(cell(summary.getProfitLoss().toPlainString(), normal));
        doc.add(sumTable);

        doc.add(new Paragraph(" "));

        // Holdings table
        PdfPTable t = new PdfPTable(5);
        t.setWidthPercentage(100);
        t.addCell(cell("Stock", h2));
        t.addCell(cell("Qty", h2));
        t.addCell(cell("Avg Price", h2));
        t.addCell(cell("Current Price", h2));
        t.addCell(cell("P/L", h2));

        for (Portfolio p : holdings) {
            var s = p.getStock();
            t.addCell(cell(s != null ? s.getSymbol() : "", normal));
            t.addCell(cell(String.valueOf(p.getQuantity() == null ? 0 : p.getQuantity()), normal));
            t.addCell(cell(p.getAverageBuyPrice() == null ? "0.00" : p.getAverageBuyPrice().toPlainString(), normal));
            t.addCell(cell(s != null && s.getCurrentPrice() != null ? s.getCurrentPrice().toPlainString() : "0.00", normal));
            BigDecimal pl = (p.getCurrentValue() == null ? BigDecimal.ZERO : p.getCurrentValue()).subtract(p.getTotalInvested() == null ? BigDecimal.ZERO : p.getTotalInvested());
            t.addCell(cell(pl.toPlainString(), normal));
        }

        doc.add(t);
        doc.close();

        return baos.toByteArray();
    }

    private static PdfPCell cell(String text, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(text, f));
        c.setPadding(6);
        return c;
    }

    /**
     * Generates an Excel workbook (XLSX) containing transaction history for the user.
     */
    public byte[] generateExcelReport(Long userId) throws Exception {
        List<StockTransaction> txs = stockTransactionRepository.findHistoryWithStockByUserId(userId);

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            var sheet = wb.createSheet("Transactions");
            int rowIdx = 0;

            // Header style
            CellStyle headerStyle = wb.createCellStyle();
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            XSSFFont font = wb.createFont();
            font.setBold(true);
            headerStyle.setFont(font);

            Row header = sheet.createRow(rowIdx++);
            String[] cols = new String[]{"Symbol", "Type", "Quantity", "Price", "Total Amount", "Date"};
            for (int i = 0; i < cols.length; i++) {
                Cell c = header.createCell(i);
                c.setCellValue(cols[i]);
                c.setCellStyle(headerStyle);
            }

            for (StockTransaction tx : txs) {
                Row r = sheet.createRow(rowIdx++);
                r.createCell(0).setCellValue(tx.getStock() != null ? tx.getStock().getSymbol() : "");
                r.createCell(1).setCellValue(tx.getType() != null ? tx.getType().name() : "");
                r.createCell(2).setCellValue(tx.getQuantity() == null ? 0 : tx.getQuantity());
                r.createCell(3).setCellValue(tx.getPriceAtTransaction() != null ? tx.getPriceAtTransaction().doubleValue() : 0.0);
                r.createCell(4).setCellValue(tx.getTotalAmount() != null ? tx.getTotalAmount().doubleValue() : 0.0);
                r.createCell(5).setCellValue(tx.getTransactionDate() != null ? tx.getTransactionDate().toString() : "");
            }

            for (int i = 0; i < cols.length; i++) sheet.autoSizeColumn(i);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            wb.write(baos);
            return baos.toByteArray();
        }
    }
}
