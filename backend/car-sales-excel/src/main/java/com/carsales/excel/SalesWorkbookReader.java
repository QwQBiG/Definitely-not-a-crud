package com.carsales.excel;

import com.carsales.core.dto.ImportRow;
import com.carsales.core.exception.BusinessException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 使用 Apache POI 读取汽车销量 Excel。
 * 约定工作簿有两个工作表：“汽车销售情况表”存明细，“销售单价”存各品牌单价。
 * 这里只负责把单元格读出来并做格式检查；品牌是否存在等业务校验由核心层的 ImportService 完成。
 */
public class SalesWorkbookReader {
    private static final String SALES_SHEET = "汽车销售情况表";
    private static final String PRICE_SHEET = "销售单价";

    /** 读取工作簿并返回所有非空数据行。文件损坏或格式不符合约定时抛出 BusinessException。 */
    public List<ImportRow> readRows(InputStream inputStream) {
        if (inputStream == null) {
            throw new BusinessException("请选择要导入的 Excel 文件");
        }
        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet salesSheet = workbook.getSheet(SALES_SHEET);
            Sheet priceSheet = workbook.getSheet(PRICE_SHEET);
            if (salesSheet == null) {
                throw new BusinessException("Excel 缺少工作表：" + SALES_SHEET);
            }
            if (priceSheet == null) {
                throw new BusinessException("Excel 缺少工作表：" + PRICE_SHEET);
            }
            DataFormatter formatter = new DataFormatter(Locale.CHINA);
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            checkSalesHeader(salesSheet, formatter, evaluator);
            Map<String, BigDecimal> priceMap = readPrices(priceSheet, formatter, evaluator);
            List<ImportRow> rows = new ArrayList<>();
            int lastRow = salesSheet.getLastRowNum();
            for (int r = 1; r <= lastRow; r++) {
                Row excelRow = salesSheet.getRow(r);
                if (excelRow == null || isBlankRow(excelRow, formatter, evaluator)) {
                    continue;
                }
                rows.add(readOneRow(excelRow, r + 1, priceMap, formatter, evaluator));
            }
            if (rows.isEmpty()) {
                throw new BusinessException("工作表中没有可读取的销售记录");
            }
            return rows;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("无法读取 Excel 文件，请确认上传的是有效的 .xlsx 文件");
        }
    }

    /** 表头必须与模板一致，防止用户上传成其它业务的表格。 */
    private void checkSalesHeader(Sheet sheet, DataFormatter formatter, FormulaEvaluator evaluator) {
        Row header = sheet.getRow(0);
        String[] expected = {"编号", "地区", "季度", "品牌名称", "销售量"};
        if (header == null) {
            throw new BusinessException("工作表缺少表头行");
        }
        for (int c = 0; c < expected.length; c++) {
            String actual = readText(header.getCell(c), formatter, evaluator);
            if (!expected[c].equals(actual)) {
                throw new BusinessException("表头第 " + (c + 1) + " 列应为“" + expected[c] + "”，实际是“" + actual + "”");
            }
        }
    }

    /** 从“销售单价”表读取品牌到单价的对应关系。 */
    private Map<String, BigDecimal> readPrices(Sheet sheet, DataFormatter formatter, FormulaEvaluator evaluator) {
        Map<String, BigDecimal> prices = new LinkedHashMap<>();
        for (int r = 2; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            String brand = readText(row.getCell(1), formatter, evaluator);
            if (brand.isEmpty()) {
                continue;
            }
            BigDecimal price = readDecimal(row.getCell(2), formatter, evaluator);
            if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("“销售单价”表第 " + (r + 1) + " 行单价无效：" + brand);
            }
            prices.put(brand, price.setScale(2, RoundingMode.HALF_UP));
        }
        if (prices.isEmpty()) {
            throw new BusinessException("“销售单价”表里没有任何品牌价格");
        }
        return prices;
    }

    /** 把一行 Excel 拆成 ImportRow，并记录发现的格式问题。 */
    private ImportRow readOneRow(Row row, int rowNumber, Map<String, BigDecimal> prices,
                                 DataFormatter formatter, FormulaEvaluator evaluator) {
        List<String> problems = new ArrayList<>();
        ImportRow item = new ImportRow();
        item.setRowNumber(rowNumber);

        String recordNo = readText(row.getCell(0), formatter, evaluator);
        item.setRecordNo(recordNo);
        if (recordNo.isEmpty()) {
            problems.add("编号为空");
        }

        String region = readText(row.getCell(1), formatter, evaluator);
        item.setRegion(region);
        if (region.isEmpty()) {
            problems.add("地区为空");
        }

        String quarterText = readText(row.getCell(2), formatter, evaluator).replace(" ", "");
        Integer quarter = parseQuarter(quarterText);
        item.setQuarter(quarter);
        if (quarter == null) {
            problems.add("季度应为 1季度～4季度");
        }

        String brandName = readText(row.getCell(3), formatter, evaluator);
        item.setBrandName(brandName);
        BigDecimal price = prices.get(brandName);
        if (brandName.isEmpty()) {
            problems.add("品牌名称为空");
        } else if (price == null) {
            problems.add("销售单价表中没有品牌“" + brandName + "”");
        } else {
            item.setUnitPrice(price);
        }

        Integer quantity = readInteger(row.getCell(4), formatter, evaluator);
        item.setSalesQuantity(quantity);
        if (quantity == null) {
            problems.add("销售量必须填写整数");
        } else if (quantity <= 0) {
            problems.add("销售量必须大于 0");
        }

        if (problems.isEmpty()) {
            item.setSalesAmount(price.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP));
            item.setValid(true);
            item.setMessage("格式正确");
        } else {
            item.setValid(false);
            item.setMessage(String.join("；", problems));
        }
        return item;
    }

    /** 接受“1季度”“1”以及数字格式的 1，统一转成季度数字。 */
    private Integer parseQuarter(String text) {
        if (text.matches("[1-4]季度")) {
            return Integer.parseInt(text.substring(0, 1));
        }
        if (text.matches("[1-4]")) {
            return Integer.parseInt(text);
        }
        return null;
    }

    private boolean isBlankRow(Row row, DataFormatter formatter, FormulaEvaluator evaluator) {
        for (int c = 0; c <= 4; c++) {
            if (!readText(row.getCell(c), formatter, evaluator).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** 读取文本：字符串直接取，公式取计算结果，数字按 Excel 显示格式转文本。 */
    private String readText(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (cell == null) {
            return "";
        }
        return formatter.formatCellValue(cell, evaluator).trim();
    }

    /** 读取整数，允许单元格里存的是数字 1310 或文本 "1310"；小数、空值、乱码返回 null。 */
    private Integer readInteger(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (cell == null) {
            return null;
        }
        try {
            CellType type = cell.getCellType();
            if (type == CellType.FORMULA) {
                type = evaluator.evaluateFormulaCell(cell);
            }
            if (type == CellType.NUMERIC) {
                double value = cell.getNumericCellValue();
                if (value != Math.rint(value) || value > Integer.MAX_VALUE || value < Integer.MIN_VALUE) {
                    return null;
                }
                return (int) value;
            }
            String text = readText(cell, formatter, evaluator);
            if (text.matches("[+-]?\\d+")) {
                return Integer.valueOf(text);
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /** 读取金额/单价数字，保留原始小数精度；不是数字时返回 null。 */
    private BigDecimal readDecimal(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        if (cell == null) {
            return null;
        }
        try {
            CellType type = cell.getCellType();
            if (type == CellType.FORMULA) {
                type = evaluator.evaluateFormulaCell(cell);
            }
            if (type == CellType.NUMERIC) {
                return BigDecimal.valueOf(cell.getNumericCellValue());
            }
            String text = readText(cell, formatter, evaluator).replace(",", "");
            return new BigDecimal(text);
        } catch (Exception e) {
            return null;
        }
    }
}

