package com.carsales.core.service.impl;

import com.carsales.core.dto.ImportPreview;
import com.carsales.core.dto.ImportResult;
import com.carsales.core.dto.ImportRow;
import com.carsales.core.exception.BusinessException;
import com.carsales.core.model.BrandPrice;
import com.carsales.core.model.ImportBatchLog;
import com.carsales.core.model.SalesRecord;
import com.carsales.core.repository.BrandRepository;
import com.carsales.core.repository.ImportLogRepository;
import com.carsales.core.repository.SalesRecordRepository;
import com.carsales.core.service.ImportService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Excel 导入业务实现。
 * 预览只校验不写库；正式导入时按记录编号新增或更新，并把操作结果记入导入日志。
 */
public class ImportServiceImpl implements ImportService {
    private final SalesRecordRepository salesRecordRepository;
    private final BrandRepository brandRepository;
    private final ImportLogRepository importLogRepository;

    public ImportServiceImpl(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository,
                             ImportLogRepository importLogRepository) {
        this.salesRecordRepository = salesRecordRepository;
        this.brandRepository = brandRepository;
        this.importLogRepository = importLogRepository;
    }

    @Override
    /** 预览：调用 validateRows 做业务校验并统计总行数、有效行数、无效行数，封装成 ImportPreview，不写数据库。 */
    public ImportPreview preview(String fileName, List<ImportRow> parsedRows) {
        List<ImportRow> rows = validateRows(parsedRows);
        int validRows = 0;
        for (ImportRow row : rows) {
            if (row.isValid()) {
                validRows++;
            }
        }
        ImportPreview preview = new ImportPreview();
        preview.setFileName(normalizeFileName(fileName));
        preview.setTotalRows(rows.size());
        preview.setValidRows(validRows);
        preview.setInvalidRows(rows.size() - validRows);
        preview.setRows(rows);
        return preview;
    }

    @Override
    /** 正式导入：逐行跳过无效行，有效行按记录编号决定 update 或 insert，累计新增/更新/失败数并写入导入日志。 */
    public ImportResult importRows(String fileName, List<ImportRow> parsedRows, Long operatorId, String operatorName) {
        List<ImportRow> rows = validateRows(parsedRows);
        int inserted = 0;
        int updated = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        for (ImportRow row : rows) {
            if (!row.isValid()) {
                failed++;
                errors.add("第 " + row.getRowNumber() + " 行：" + row.getMessage());
                continue;
            }
            BrandPrice brand = brandRepository.findByName(row.getBrandName());
            if (brand == null) {
                failed++;
                errors.add("第 " + row.getRowNumber() + " 行：品牌不存在 " + row.getBrandName());
                continue;
            }
            SalesRecord record = new SalesRecord();
            record.setRecordNo(row.getRecordNo());
            record.setRegion(row.getRegion());
            record.setQuarter(row.getQuarter());
            record.setBrandId(brand.getId());
            record.setSalesQuantity(row.getSalesQuantity());
            // 导入数据保留文件里的成交单价快照，不强制改成数据库里品牌当前的价格。
            record.setUnitPrice(row.getUnitPrice());
            record.setSalesAmount(row.getSalesAmount());

            SalesRecord existing = salesRecordRepository.findByRecordNo(row.getRecordNo());
            if (existing != null) {
                record.setId(existing.getId());
                if (salesRecordRepository.countByBusinessKey(record) > 0) {
                    failed++;
                    errors.add("第 " + row.getRowNumber() + " 行：与已有记录的地区、季度、品牌组合重复");
                    continue;
                }
                salesRecordRepository.update(record);
                updated++;
            } else {
                if (salesRecordRepository.countByBusinessKey(record) > 0) {
                    failed++;
                    errors.add("第 " + row.getRowNumber() + " 行：与已有记录的地区、季度、品牌组合重复");
                    continue;
                }
                salesRecordRepository.insert(record);
                inserted++;
            }
        }

        ImportBatchLog log = new ImportBatchLog();
        log.setFileName(normalizeFileName(fileName));
        log.setTotalRows(rows.size());
        log.setInsertedRows(inserted);
        log.setUpdatedRows(updated);
        log.setFailedRows(failed);
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        importLogRepository.insert(log);

        ImportResult result = new ImportResult();
        result.setFileName(log.getFileName());
        result.setTotalRows(rows.size());
        result.setInsertedRows(inserted);
        result.setUpdatedRows(updated);
        result.setFailedRows(failed);
        result.setBatchId(log.getId() == null ? 0L : log.getId());
        result.setErrors(errors);
        return result;
    }

    /**
     * 在 Excel 解析结果的基础上继续检查业务规则：品牌是否已存在、数值范围是否合理等。
     * 校验通过的销售额会在这里重新按“数量 × 单价”计算一遍，保证金额准确。
     */
    private List<ImportRow> validateRows(List<ImportRow> parsedRows) {
        if (parsedRows == null || parsedRows.isEmpty()) {
            throw new BusinessException("文件里没有可导入的销售数据");
        }
        List<ImportRow> rows = new ArrayList<>();
        for (ImportRow source : parsedRows) {
            // 复制一份，避免正式导入时把调用方手里的预览对象改掉。
            ImportRow row = copy(source);
            List<String> issues = new ArrayList<>();
            if (!source.isValid()) {
                issues.add(source.getMessage() == null || source.getMessage().trim().isEmpty()
                        ? "行内容格式不正确" : source.getMessage());
            }
            String recordNo = trim(row.getRecordNo());
            if (!recordNo.matches("[A-Za-z0-9_-]{1,20}")) {
                issues.add("记录编号必须是 1～20 位字母、数字、下划线或短横线");
            }
            row.setRecordNo(recordNo);
            String region = trim(row.getRegion());
            if (region.isEmpty() || region.length() > 30) {
                issues.add("销售地区不能为空且不能超过 30 个字");
            }
            row.setRegion(region);
            if (row.getQuarter() == null || row.getQuarter() < 1 || row.getQuarter() > 4) {
                issues.add("季度只能是 1～4");
            }
            if (row.getSalesQuantity() == null || row.getSalesQuantity() <= 0) {
                issues.add("销售量必须是大于 0 的整数");
            }
            String brandName = trim(row.getBrandName());
            row.setBrandName(brandName);
            if (brandName.isEmpty()) {
                issues.add("品牌名称不能为空");
            } else if (brandRepository.findByName(brandName) == null) {
                issues.add("品牌尚未维护：" + brandName);
            }
            if (row.getUnitPrice() == null || row.getUnitPrice().compareTo(BigDecimal.ZERO) <= 0) {
                issues.add("成交单价必须大于 0");
            }
            if (issues.isEmpty()) {
                BigDecimal amount = row.getUnitPrice().multiply(BigDecimal.valueOf(row.getSalesQuantity()))
                        .setScale(2, RoundingMode.HALF_UP);
                row.setSalesAmount(amount);
                row.setValid(true);
                row.setMessage("校验通过");
            } else {
                row.setValid(false);
                row.setSalesAmount(null);
                row.setMessage(joinMessages(issues));
            }
            rows.add(row);
        }
        return rows;
    }

    /** 复制一行 DTO，后续校验只改副本，避免把调用者手里的预览数据改掉。 */
    private ImportRow copy(ImportRow source) {
        ImportRow row = new ImportRow();
        row.setRowNumber(source.getRowNumber());
        row.setRecordNo(source.getRecordNo());
        row.setRegion(source.getRegion());
        row.setQuarter(source.getQuarter());
        row.setBrandName(source.getBrandName());
        row.setSalesQuantity(source.getSalesQuantity());
        row.setUnitPrice(source.getUnitPrice());
        row.setSalesAmount(source.getSalesAmount());
        row.setValid(source.isValid());
        row.setMessage(source.getMessage());
        return row;
    }

    /** 把多个错误原因用分号连成一句话，页面一行就能显示完整。 */
    private String joinMessages(List<String> messages) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < messages.size(); i++) {
            if (i > 0) {
                builder.append("；");
            }
            builder.append(messages.get(i));
        }
        return builder.toString();
    }

    /** 去掉文件名里的目录部分，空白时用 sales.xlsx，过长截断到数据库列允许的 255 字符。 */
    private String normalizeFileName(String fileName) {
        String name = trim(fileName).replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (name.isEmpty()) {
            name = "sales.xlsx";
        }
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    /** 空引用当作空串处理，其余去掉首尾空格。 */
    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
