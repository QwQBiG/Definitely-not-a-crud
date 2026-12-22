package com.carsales.core.service.impl;

import com.carsales.core.domain.Vehicle;
import com.carsales.core.domain.VehicleFactory;
import com.carsales.core.dto.BrandView;
import com.carsales.core.dto.SaveBrandRequest;
import com.carsales.core.exception.BusinessException;
import com.carsales.core.model.BrandPrice;
import com.carsales.core.repository.BrandRepository;
import com.carsales.core.repository.SalesRecordRepository;
import com.carsales.core.service.BrandService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 品牌价格业务实现。
 * 品牌的类别决定它对应哪个 Vehicle 子类，质保年限和提成比例由子类给出。
 */
public class BrandServiceImpl implements BrandService {
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999.99");

    private final BrandRepository brandRepository;
    private final SalesRecordRepository salesRecordRepository;

    public BrandServiceImpl(BrandRepository brandRepository, SalesRecordRepository salesRecordRepository) {
        this.brandRepository = brandRepository;
        this.salesRecordRepository = salesRecordRepository;
    }

    @Override
    /** 查询全部品牌并把每个数据库对象补充车型名称、质保年限、提成百分比后返回给页面。 */
    public List<BrandView> listBrands() {
        List<BrandView> result = new ArrayList<>();
        for (BrandPrice brand : brandRepository.findAll()) {
            result.add(toView(brand));
        }
        return result;
    }

    @Override
    public BrandView getBrand(Long id) {
        return toView(requireBrand(id));
    }

    @Override
    /** 新增品牌：校验名称非空、价格大于 0、类别受支持，再检查重名，最后插入并返回视图。 */
    public BrandView createBrand(SaveBrandRequest request) {
        if (request == null) {
            throw new BusinessException("请填写品牌信息");
        }
        String name = checkName(request.getBrandName());
        BigDecimal price = checkPrice(request.getUnitPrice());
        String category = checkCategory(request.getCategoryCode());
        if (brandRepository.findByName(name) != null) {
            throw new BusinessException("品牌名称已存在");
        }
        BrandPrice brand = new BrandPrice();
        brand.setBrandName(name);
        brand.setUnitPrice(price);
        brand.setCategoryCode(category);
        brandRepository.insert(brand);
        return toView(brand);
    }

    @Override
    /** 修改品牌：确认品牌存在并校验新数据，重名检查排除自己，更新当前价格和类别；历史成交快照不受影响。 */
    public BrandView updateBrand(Long id, SaveBrandRequest request) {
        BrandPrice existing = requireBrand(id);
        if (request == null) {
            throw new BusinessException("请填写品牌信息");
        }
        String name = checkName(request.getBrandName());
        BigDecimal price = checkPrice(request.getUnitPrice());
        String category = checkCategory(request.getCategoryCode());
        BrandPrice sameName = brandRepository.findByName(name);
        if (sameName != null && !sameName.getId().equals(id)) {
            throw new BusinessException("品牌名称已存在");
        }
        existing.setBrandName(name);
        existing.setUnitPrice(price);
        existing.setCategoryCode(category);
        brandRepository.update(existing);
        // 这里只改品牌当前价格；历史销售记录保存着自己的成交价快照，不会被一起改掉。
        return toView(requireBrand(id));
    }

    @Override
    /** 删除品牌：先确认存在；只要 sales_record 还有该品牌引用就拒绝删除，否则按主键删除。 */
    public void deleteBrand(Long id) {
        requireBrand(id);
        if (salesRecordRepository.countByBrandId(id) > 0) {
            throw new BusinessException("该品牌已有销售记录，不能删除");
        }
        brandRepository.deleteById(id);
    }

    /** 按主键取品牌，id 为空或数据库查不到时抛出“品牌不存在”的业务异常。 */
    private BrandPrice requireBrand(Long id) {
        BrandPrice brand = id == null ? null : brandRepository.findById(id);
        if (brand == null) {
            throw new BusinessException("品牌不存在");
        }
        return brand;
    }

    /** 把数据库品牌对象和车型子类提供的信息合成页面需要的 BrandView。 */
    private BrandView toView(BrandPrice brand) {
        Vehicle vehicle = VehicleFactory.create(brand.getCategoryCode(), brand.getBrandName(), brand.getUnitPrice());
        BrandView view = new BrandView();
        view.setId(brand.getId());
        view.setBrandName(brand.getBrandName());
        view.setUnitPrice(brand.getUnitPrice());
        view.setCategoryCode(vehicle.getCategoryCode());
        view.setCategoryName(vehicle.getCategoryName());
        view.setWarrantyYears(vehicle.getWarrantyYears());
        // 0.0200 转成页面容易理解的 2.00（百分比数值）。
        view.setCommissionRatePercent(vehicle.getCommissionRate().multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP));
        return view;
    }

    /** 去掉名称首尾空格，要求非空且不超过 50 个字，返回整理后的名称。 */
    private String checkName(String value) {
        String name = value == null ? "" : value.trim();
        if (name.isEmpty() || name.length() > 50) {
            throw new BusinessException("品牌名称不能为空，且不能超过 50 个字");
        }
        return name;
    }

    /** 校验品牌价格非空且大于 0，四舍五入保留两位小数，并检查不超过数据库 DECIMAL 上限。 */
    private BigDecimal checkPrice(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("品牌单价必须大于 0");
        }
        BigDecimal price = value.setScale(2, RoundingMode.HALF_UP);
        if (price.compareTo(MAX_PRICE) > 0) {
            throw new BusinessException("品牌单价超出允许范围");
        }
        return price;
    }

    /** 把类别代码转大写后检查是否属于 LUXURY、FAMILY、ECONOMY，非法值提示重新选择。 */
    private String checkCategory(String value) {
        String category = value == null ? "" : value.trim().toUpperCase();
        if (!VehicleFactory.supportedCategoryCodes().contains(category)) {
            throw new BusinessException("请选择正确的车型类别");
        }
        return category;
    }
}
