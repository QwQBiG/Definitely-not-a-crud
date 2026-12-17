package com.carsales.boot.controller;

import com.carsales.boot.security.RequireRole;
import com.carsales.core.dto.BrandView;
import com.carsales.core.dto.SaveBrandRequest;
import com.carsales.core.enums.UserRole;
import com.carsales.core.service.BrandService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** 品牌价格接口：登录用户都能查看，只有管理员能新增、修改、删除。 */
@RestController
@RequestMapping("/api/brands")
public class BrandController {
    private final BrandService brandService;

    public BrandController(BrandService brandService) {
        this.brandService = brandService;
    }

    @GetMapping
    /** 两种角色都可以查看全部品牌及对应质保、提成规则。 */
    public List<BrandView> list() {
        return brandService.listBrands();
    }

    @GetMapping("/{id}")
    /** 按主键查看单个品牌。 */
    public BrandView get(@PathVariable Long id) {
        return brandService.getBrand(id);
    }

    @PostMapping
    @RequireRole(UserRole.ADMIN)
    /** 管理员新增品牌，请求数据由 SaveBrandRequest 接收。 */
    public BrandView create(@RequestBody SaveBrandRequest request) {
        return brandService.createBrand(request);
    }

    @PutMapping("/{id}")
    @RequireRole(UserRole.ADMIN)
    /** 管理员修改品牌当前价格或车型类别。 */
    public BrandView update(@PathVariable Long id, @RequestBody SaveBrandRequest request) {
        return brandService.updateBrand(id, request);
    }

    @DeleteMapping("/{id}")
    @RequireRole(UserRole.ADMIN)
    /** 管理员删除未被任何销售记录引用的品牌。 */
    public Map<String, String> delete(@PathVariable Long id) {
        brandService.deleteBrand(id);
        return Collections.singletonMap("message", "品牌已删除");
    }
}
