package com.carsales.core.service.impl;

import com.carsales.core.dto.PageResult;
import com.carsales.core.dto.SaveSalesRequest;
import com.carsales.core.dto.SalesQuery;
import com.carsales.core.exception.BusinessException;
import com.carsales.core.model.BrandPrice;
import com.carsales.core.model.SalesRecord;
import com.carsales.core.repository.BrandRepository;
import com.carsales.core.repository.SalesRecordRepository;
import com.carsales.core.service.SalesService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 销售记录业务实现。
 * 单价、销售额和编号生成规则都在这里统一处理，页面只负责提交地区、季度、品牌和数量。
 */
public class SalesServiceImpl implements SalesService {
    private static final List<String> SORT_FIELDS = Arrays.asList(
            "recordNo", "salesQuantity", "unitPrice", "salesAmount", "quarter", "region", "brandName");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999999.99");

    private final SalesRecordRepository salesRecordRepository;
    private final BrandRepository brandRepository;

    public SalesServiceImpl(SalesRecordRepository salesRecordRepository, BrandRepository brandRepository) {
        this.salesRecordRepository = salesRecordRepository;
        this.brandRepository = brandRepository;
    }

    @Override
    /** 分页查询：规范化页码、每页条数、筛选条件与排序白名单，先 count 总数，再按需查询当前页数据。 */
    public PageResult<SalesRecord> searchRecords(SalesQuery query) {
        if (query == null) {
            query = new SalesQuery();
        }
        // 把分页、排序等参数整理成合法值，避免负数、超大页或陌生排序字段进入 SQL。
        if (query.getPage() < 1) {
            query.setPage(1);
        }
        if (query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) {
            query.setPageSize(100);
        }
        if (query.getRegion() != null) {
            String region = query.getRegion().trim();
            query.setRegion(region.isEmpty() ? null : region);
        }
        if (query.getQuarter() != null && (query.getQuarter() < 1 || query.getQuarter() > 4)) {
            throw new BusinessException("季度只能是 1、2、3、4");
        }
        if (query.getMinQuantity() != null && query.getMinQuantity() < 0) {
            throw new BusinessException("最小销售量不能小于 0");
        }
        if (query.getMaxQuantity() != null && query.getMaxQuantity() < 0) {
            throw new BusinessException("最大销售量不能小于 0");
        }
        if (query.getMinQuantity() != null && query.getMaxQuantity() != null
                && query.getMinQuantity() > query.getMaxQuantity()) {
            throw new BusinessException("最小销售量不能大于最大销售量");
        }
        String sortBy = query.getSortBy() == null ? "" : query.getSortBy().trim();
        if (!SORT_FIELDS.contains(sortBy)) {
            sortBy = "recordNo";
        }
        query.setSortBy(sortBy);
        query.setSortOrder("desc".equalsIgnoreCase(query.getSortOrder()) ? "desc" : "asc");

        long total = salesRecordRepository.count(query);
        List<SalesRecord> items = total == 0 ? new ArrayList<>() : salesRecordRepository.search(query);
        return new PageResult<>(items, total, query.getPage(), query.getPageSize());
    }

    @Override
    public SalesRecord getRecord(Long id) {
        SalesRecord record = id == null ? null : salesRecordRepository.findById(id);
        if (record == null) {
            throw new BusinessException("销售记录不存在");
        }
        return record;
    }

    @Override
    /** 新增记录：校验字段 → 查品牌当前价 → 生成或检查编号 → 创建价格快照并算金额 → 检查业务唯一键 → 插入 → 查回完整记录。 */
    public SalesRecord createRecord(SaveSalesRequest request) {
        checkRequest(request);
        BrandPrice brand = requireBrand(request.getBrandId());
        String recordNo = trim(request.getRecordNo());
        if (recordNo.isEmpty()) {
            recordNo = generateNextRecordNo();
        } else {
            checkRecordNo(recordNo);
            if (salesRecordRepository.findByRecordNo(recordNo) != null) {
                throw new BusinessException("记录编号已存在：" + recordNo);
            }
        }
        SalesRecord record = new SalesRecord();
        record.setRecordNo(recordNo);
        record.setRegion(request.getRegion().trim());
        record.setQuarter(request.getQuarter());
        record.setBrandId(brand.getId());
        record.setSalesQuantity(request.getSalesQuantity());
        // 新增记录时使用品牌当前指导价作为成交单价快照。
        record.setUnitPrice(brand.getUnitPrice());
        record.setSalesAmount(calculateAmount(request.getSalesQuantity(), brand.getUnitPrice()));
        checkBusinessKey(record);
        salesRecordRepository.insert(record);
        return getRecord(record.getId());
    }

    @Override
    /** 修改记录：先取旧记录，校验编号、地区等；同品牌保留原单价快照，换品牌才采用新价，重算金额并检查唯一键后更新。 */
    public SalesRecord updateRecord(Long id, SaveSalesRequest request) {
        SalesRecord existing = getRecord(id);
        checkRequest(request);
        BrandPrice brand = requireBrand(request.getBrandId());
        String recordNo = trim(request.getRecordNo());
        if (recordNo.isEmpty()) {
            recordNo = existing.getRecordNo();
        } else {
            checkRecordNo(recordNo);
        }
        SalesRecord sameNo = salesRecordRepository.findByRecordNo(recordNo);
        if (sameNo != null && !sameNo.getId().equals(id)) {
            throw new BusinessException("记录编号已存在：" + recordNo);
        }
        existing.setRecordNo(recordNo);
        existing.setRegion(request.getRegion().trim());
        existing.setQuarter(request.getQuarter());
        existing.setSalesQuantity(request.getSalesQuantity());
        // 只有更换品牌时才改用新品牌的当前价格；同一品牌继续保留原来的成交价快照。
        if (!brand.getId().equals(existing.getBrandId())) {
            existing.setBrandId(brand.getId());
            existing.setUnitPrice(brand.getUnitPrice());
        }
        existing.setSalesAmount(calculateAmount(existing.getSalesQuantity(), existing.getUnitPrice()));
        checkBusinessKey(existing);
        salesRecordRepository.update(existing);
        return getRecord(id);
    }

    @Override
    /** 删除记录：先通过 getRecord 确认存在，不存在会抛业务异常，存在才按主键删除。 */
    public void deleteRecord(Long id) {
        getRecord(id);
        salesRecordRepository.deleteById(id);
    }

    @Override
    /** 查询全部销售记录，供统计和 Excel 导出使用。 */
    public List<SalesRecord> listAllRecords() {
        return salesRecordRepository.findAll();
    }

    /** 检查页面提交的四个必填业务字段。 */
    private void checkRequest(SaveSalesRequest request) {
        if (request == null) {
            throw new BusinessException("请填写销售记录");
        }
        String region = trim(request.getRegion());
        if (region.isEmpty() || region.length() > 30) {
            throw new BusinessException("销售地区不能为空，且不能超过 30 个字");
        }
        if (request.getQuarter() == null || request.getQuarter() < 1 || request.getQuarter() > 4) {
            throw new BusinessException("季度只能是 1、2、3、4");
        }
        if (request.getBrandId() == null) {
            throw new BusinessException("请选择品牌");
        }
        if (request.getSalesQuantity() == null || request.getSalesQuantity() <= 0) {
            throw new BusinessException("销售量必须是大于 0 的整数");
        }
        if (request.getSalesQuantity() > 10000000) {
            throw new BusinessException("销售量超出允许范围");
        }
    }

    /** 记录编号只允许 1～20 位字母、数字、下划线或短横线，避免把空白或特殊符号存进业务编号。 */
    private void checkRecordNo(String recordNo) {
        if (!recordNo.matches("[A-Za-z0-9_-]{1,20}")) {
            throw new BusinessException("记录编号只能包含 1～20 位字母、数字、下划线或短横线");
        }
    }

    /** 按 id 查询品牌，查不到时抛出业务异常“所选品牌不存在”。 */
    private BrandPrice requireBrand(Long brandId) {
        BrandPrice brand = brandRepository.findById(brandId);
        if (brand == null) {
            throw new BusinessException("所选品牌不存在");
        }
        return brand;
    }

    /** 销售额 = 单价 × 数量；用 BigDecimal 相乘，不会出现小数精度误差。 */
    private BigDecimal calculateAmount(Integer quantity, BigDecimal unitPrice) {
        BigDecimal amount = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new BusinessException("计算出的销售额超出系统允许范围");
        }
        return amount;
    }

    /** 同地区、同季度、同品牌只能有一条汇总记录，新增和修改都要检查。 */
    private void checkBusinessKey(SalesRecord record) {
        if (salesRecordRepository.countByBusinessKey(record) > 0) {
            throw new BusinessException("该地区、季度和品牌已经存在销售记录");
        }
    }

    /** 查询当前最大数字编号并加 1，例如最大 080 时生成 081。 */
    private String generateNextRecordNo() {
        long next = salesRecordRepository.findMaxRecordNumber() + 1;
        return String.format("%03d", next);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
