package com.carsales.excel;

import com.carsales.core.model.SalesRecord;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * 使用 Apache POI 把销售记录写成可以下载的 Excel 文件。
 */
public class SalesWorkbookWriter {
    private static final String[] HEADERS = {
            "编号", "地区", "季度", "品牌名称", "车型类别", "销售量", "单价", "销售额"
    };

    /** 生成 .xlsx 文件的全部字节。 */
    public byte[] write(List<SalesRecord> records) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("销售记录");
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle moneyStyle = workbook.createCellStyle();
            moneyStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            CellStyle integerStyle = workbook.createCellStyle();
            integerStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0"));

            Row header = sheet.createRow(0);
            for (int c = 0; c < HEADERS.length; c++) {
                Cell cell = header.createCell(c);
                cell.setCellValue(HEADERS[c]);
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 1;
            for (SalesRecord record : records) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(record.getRecordNo());
                row.createCell(1).setCellValue(record.getRegion());
                row.createCell(2).setCellValue(record.getQuarterLabel());
                row.createCell(3).setCellValue(record.getBrandName());
                row.createCell(4).setCellValue(categoryName(record.getCategoryCode()));
                Cell quantity = row.createCell(5);
                quantity.setCellValue(record.getSalesQuantity());
                quantity.setCellStyle(integerStyle);
                Cell price = row.createCell(6);
                price.setCellValue(record.getUnitPrice().doubleValue());
                price.setCellStyle(moneyStyle);
                Cell amount = row.createCell(7);
                amount.setCellValue(record.getSalesAmount().doubleValue());
                amount.setCellStyle(moneyStyle);
            }
            for (int c = 0; c < HEADERS.length; c++) {
                sheet.autoSizeColumn(c);
                sheet.setColumnWidth(c, Math.min(6000, sheet.getColumnWidth(c) + 1200));
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("生成 Excel 文件失败", e);
        }
    }

    /** 创建表头样式：白色加粗字体、深蓝纯色背景、水平居中、底部细边框。 */
    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    /** 把数据库里的类别代码转成导出表格要显示的中文类别名称。 */
    private String categoryName(String code) {
        if ("LUXURY".equals(code)) {
            return "豪华型";
        }
        if ("FAMILY".equals(code)) {
            return "家用型";
        }
        if ("ECONOMY".equals(code)) {
            return "经济型";
        }
        return code == null ? "" : code;
    }
}
