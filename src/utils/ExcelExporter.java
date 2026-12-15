package utils;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

public class ExcelExporter {
    public static boolean exportTable(String title, List<String> headers,
                                      List<List<String>> rows, File outputFile) {
        if (headers == null || headers.isEmpty() || outputFile == null) {
            return false;
        }
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("BaoCao");
            int colCount = headers.size();

            Font titleFont = workbook.createFont();
            titleFont.setFontName("Times New Roman");
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);

            Row titleRow = sheet.createRow(0);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(title != null ? title : "BÁO CÁO BLUEMOON");
            titleCell.setCellStyle(titleStyle);
            if (colCount > 1) {
                sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, colCount - 1));
            }

            Font headerFont = workbook.createFont();
            headerFont.setFontName("Times New Roman");
            headerFont.setBold(true);
            headerFont.setFontHeightInPoints((short) 11);
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            setThinBorder(headerStyle);

            Row headerRow = sheet.createRow(2);
            for (int c = 0; c < colCount; c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(headers.get(c));
                cell.setCellStyle(headerStyle);
            }

            Font dataFont = workbook.createFont();
            dataFont.setFontName("Times New Roman");
            dataFont.setFontHeightInPoints((short) 11);
            CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setFont(dataFont);
            setThinBorder(dataStyle);

            if (rows != null) {
                for (int r = 0; r < rows.size(); r++) {
                    Row row = sheet.createRow(r + 3);
                    List<String> rowData = rows.get(r);
                    for (int c = 0; c < colCount; c++) {
                        Cell cell = row.createCell(c);
                        String val = (rowData != null && c < rowData.size() && rowData.get(c) != null)
                                     ? rowData.get(c) : "";
                        cell.setCellValue(val);
                        cell.setCellStyle(dataStyle);
                    }
                }
            }

            for (int c = 0; c < colCount; c++) {
                sheet.autoSizeColumn(c);
            }

            try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                workbook.write(fos);
            }
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    private static void setThinBorder(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}