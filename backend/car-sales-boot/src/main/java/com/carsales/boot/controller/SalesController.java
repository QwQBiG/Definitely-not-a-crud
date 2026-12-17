package com.carsales.boot.controller;

import com.carsales.boot.security.RequireRole;
import com.carsales.core.dto.PageResult;
import com.carsales.core.dto.SaveSalesRequest;
import com.carsales.core.dto.SalesQuery;
import com.carsales.core.enums.UserRole;
import com.carsales.core.model.SalesRecord;
import com.carsales.core.service.SalesService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.Map;

/**
 * 销售记录接口。
 * 查询对两种角色开放；新增、修改管理员和销售员都可以；删除只允许管理员。
 */
@RestController
@RequestMapping("/api/sales")
public class SalesController {
    private final SalesService salesService;

    public SalesController(SalesService salesService) {
        this.salesService = salesService;
    }

    /** 多关键字查询 + 排序 + 分页，查询参数会自动绑定到 SalesQuery 的字段。 */
    @GetMapping
    public PageResult<SalesRecord> search(@ModelAttribute SalesQuery query) {
        return salesService.searchRecords(query);
    }

    @GetMapping("/{id}")
    /** 按主键查询一条销售记录，用于编辑前回显等场景。 */
    public SalesRecord get(@PathVariable Long id) {
        return salesService.getRecord(id);
    }

    @PostMapping
    @RequireRole({UserRole.ADMIN, UserRole.SALES})
    /** 管理员或销售员新增销售记录，单价、销售额和自动编号由业务层计算。 */
    public SalesRecord create(@RequestBody SaveSalesRequest request) {
        return salesService.createRecord(request);
    }

    @PutMapping("/{id}")
    @RequireRole({UserRole.ADMIN, UserRole.SALES})
    /** 管理员或销售员修改指定记录，并返回修改后的完整记录。 */
    public SalesRecord update(@PathVariable Long id, @RequestBody SaveSalesRequest request) {
        return salesService.updateRecord(id, request);
    }

    @DeleteMapping("/{id}")
    @RequireRole(UserRole.ADMIN)
    /** 只有管理员可以删除记录，销售员调用会被角色校验拦截。 */
    public Map<String, String> delete(@PathVariable Long id) {
        salesService.deleteRecord(id);
        return Collections.singletonMap("message", "销售记录已删除");
    }
}
