package com.carsales.boot.console;

import com.carsales.core.dto.BrandView;
import com.carsales.core.dto.CreateUserRequest;
import com.carsales.core.dto.DashboardStatistics;
import com.carsales.core.dto.ImportPreview;
import com.carsales.core.dto.ImportResult;
import com.carsales.core.dto.ImportRow;
import com.carsales.core.dto.LoginRequest;
import com.carsales.core.dto.LoginResult;
import com.carsales.core.dto.PageResult;
import com.carsales.core.dto.SaveBrandRequest;
import com.carsales.core.dto.SaveSalesRequest;
import com.carsales.core.dto.SalesQuery;
import com.carsales.core.dto.UpdateUserRequest;
import com.carsales.core.dto.UserView;
import com.carsales.core.enums.UserRole;
import com.carsales.core.exception.BusinessException;
import com.carsales.core.model.SalesRecord;
import com.carsales.core.service.AuthService;
import com.carsales.core.service.BrandService;
import com.carsales.core.service.ImportService;
import com.carsales.core.service.SalesService;
import com.carsales.core.service.StatisticsService;
import com.carsales.core.service.UserService;
import com.carsales.excel.SalesWorkbookReader;
import com.carsales.excel.SalesWorkbookWriter;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Console;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Arrays;
import java.util.Scanner;

/**
 * 终端版菜单入口。
 *
 * 它和 Vue 页面一样，只是整个系统的一种“界面”：
 * 终端负责输入数字、打印文字；真正的业务仍然调用 SalesService、BrandService 等纯 Java 服务，
 * 数据仍然读写同一个 MySQL。因此终端和网页看到的是同一份数据。
 */
@Component
public class ConsoleMenu {
    private final AuthService authService;
    private final SalesService salesService;
    private final BrandService brandService;
    private final StatisticsService statisticsService;
    private final ImportService importService;
    private final UserService userService;
    private final SalesWorkbookReader workbookReader;
    private final SalesWorkbookWriter workbookWriter;
    /** 真实命令行窗口对应的 Console；输入输出被重定向时为 null，改用 Scanner 读取测试输入。 */
    private final Console console = System.console();
    /** 重定向或自动化测试时 Console 方法不可用，用 Scanner 按 UTF-8 读取标准输入。 */
    private final Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);
    private final PrintStream out = System.out;
    private final ConsoleBasics basics = new ConsoleBasics();

    /** 当前登录用户；为 null 表示还没有登录。 */
    private UserView currentUser;
    /** 登录成功后拿到的令牌，退出时用它删除 Redis 中的登录记录。 */
    private String currentToken;

    public ConsoleMenu(AuthService authService, SalesService salesService, BrandService brandService,
                       StatisticsService statisticsService, ImportService importService,
                       UserService userService, SalesWorkbookReader workbookReader,
                       SalesWorkbookWriter workbookWriter) {
        this.authService = authService;
        this.salesService = salesService;
        this.brandService = brandService;
        this.statisticsService = statisticsService;
        this.importService = importService;
        this.userService = userService;
        this.workbookReader = workbookReader;
        this.workbookWriter = workbookWriter;
    }

    /** 程序进入终端模式后调用：先显示未登录菜单，登录成功再显示业务菜单。 */
    public void start() {
        printBanner();
        try {
            while (true) {
                boolean running = currentUser == null ? guestMenu() : businessMenu();
                if (!running) {
                    break;
                }
            }
        } finally {
            // 正常退出或按 Ctrl+C 时都尝试注销令牌；Redis 暂时不可用也不影响退出程序。
            logoutQuietly();
            scanner.close();
        }
    }

    /** 打印终端版欢迎横幅，说明它与网页版共用同一套业务和数据库。 */
    private void printBanner() {
        out.println();
        out.println("╔══════════════════════════════════════════════════════════════╗");
        out.println("║          以太汽车销售管理系统 · 终端版（共享 MySQL）         ║");
        out.println("║     与网页版共用同一套 Service / MyBatis / MySQL 数据        ║");
        out.println("╚══════════════════════════════════════════════════════════════╝");
    }

    /** 未登录时的菜单：登录、纯 Java 基础演示、退出。返回 false 表示程序结束。 */
    private boolean guestMenu() {
        clearPage();
        out.println();
        out.println("──────────── 主菜单（未登录）────────────");
        out.println("  1. 登录系统（管理员 / 销售员）");
        out.println("  2. Java 基础演示（不连接数据库，可直接运行）");
        out.println("  0. 退出程序");
        String choice = readLine("请选择：");
        if (choice == null || "0".equals(choice)) {
            return false;
        }
        if ("1".equals(choice)) {
            safely(this::login);
            if (currentUser == null) {
                // 登录失败时先停住让用户看到错误原因，按回车清屏后再试。
                pause("按回车返回主菜单……");
            }
        } else if ("2".equals(choice)) {
            basics.showMenu(this::readLine, this::clearPage);
        } else {
            out.println("没有这个选项，请输入 0、1 或 2。");
        }
        return true;
    }

    /** 登录成功后的业务菜单。返回 false 表示选择退出并结束程序。 */
    private boolean businessMenu() {
        clearPage();
        out.println();
        out.println("──────────── 业务菜单 ────────────");
        out.println("当前用户：" + currentUser.getDisplayName() + "（" + currentUser.getRoleLabel() + "）");
        out.println("  1. 查看销售数据概览（驾驶舱数据）");
        out.println("  2. 查询销售记录（多关键字 + 排序 + 分页）");
        out.println("  3. 新增销售记录");
        out.println("  4. 修改销售记录");
        out.println("  5. 删除销售记录" + (isAdmin() ? "" : "（仅管理员）"));
        out.println("  6. 查看品牌与价格 / 品牌维护（新增、修改、删除仅管理员）");
        out.println("  7. 从 Excel 导入销售数据（仅管理员）");
        out.println("  8. 导出销售记录到 Excel 文件（自己指定路径）");
        out.println("  9. 用户管理（仅管理员）");
        out.println(" 10. Java 基础演示（继承多态 / 封装金额 / 循环统计 / 异常）");
        out.println("  0. 退出登录并结束程序");
        String choice = readLine("请选择：");
        if (choice == null || "0".equals(choice)) {
            return false;
        }
        switch (choice) {
            case "1":
                runPage(this::showDashboard);
                break;
            case "2":
                runPage(this::querySales);
                break;
            case "3":
                runPage(this::createSales);
                break;
            case "4":
                runPage(this::updateSales);
                break;
            case "5":
                runPage(this::deleteSales);
                break;
            case "6":
                runPage(this::brandMenu);
                break;
            case "7":
                runPage(this::importExcel);
                break;
            case "8":
                runPage(this::exportExcel);
                break;
            case "9":
                runPage(this::userMenu);
                break;
            case "10":
                basics.showMenu(this::readLine, this::clearPage);
                break;
            default:
                out.println("没有这个选项，请输入 0～10。");
        }
        return true;
    }

    /** 统一捕获业务异常，把中文原因打印出来，而不让整个终端程序因一次输入错误退出。 */
    private void safely(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            out.println("[操作失败] " + e.getMessage());
        } catch (RuntimeException e) {
            out.println("[操作失败] " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
    }

    /** 业务页面的统一流程：执行功能 → 捕获异常给出提示 → 等用户按回车 → 回到菜单时自动清屏。 */
    private void runPage(Runnable action) {
        safely(action);
        pause("按回车返回主菜单……");
    }

    /** 清空整个命令行窗口并把光标移回左上角，避免长输出挤在窗口底部。 */
    private void clearPage() {
        out.print("\u001b[2J\u001b[H");
        out.flush();
    }

    /** 在页面底部等待回车，让用户先看完当前结果再返回菜单。 */
    private void pause(String message) {
        readLine(message);
    }

    private boolean isAdmin() {
        return currentUser != null && currentUser.getRole() == UserRole.ADMIN;
    }

    // ======================== 登录与退出 ========================

    private void login() {
        String username = readLine("用户名：");
        if (username == null) {
            return;
        }
        String password = readPasswordMasked("密码：");
        if (password == null) {
            return;
        }
        LoginRequest request = new LoginRequest();
        request.setUsername(username);
        request.setPassword(password);
        LoginResult result = authService.login(request);
        currentUser = result.getUser();
        currentToken = result.getToken();
        out.println("登录成功，欢迎 " + currentUser.getDisplayName() + "（" + currentUser.getRoleLabel() + "）。");
    }

    /** 退出程序或输入结束时注销令牌；即使 Redis 不可用也只忽略注销错误，保证程序能正常退出。 */
    private void logoutQuietly() {
        if (currentToken != null) {
            try {
                authService.logout(currentToken);
            } catch (RuntimeException ignored) {
                // Redis 不可达时只跳过令牌删除，不阻止程序退出。
            }
        }
        currentToken = null;
        currentUser = null;
    }

    // ======================== 统计与查询 ========================

    /** 调用与网页驾驶舱相同的统计服务，打印核心指标和各维度汇总。 */
    private void showDashboard() {
        DashboardStatistics data = statisticsService.getDashboard("salesAmount", "desc");
        DashboardStatistics.Overview overview = data.getOverview();
        out.println();
        out.println("════════════ 销售数据概览 ════════════");
        out.printf("  记录总数：%d 条%n", overview.getRecordCount());
        out.printf("  覆盖品牌：%d 个    覆盖地区：%d 个%n", overview.getBrandCount(), overview.getRegionCount());
        out.printf("  全年总销量：%d 辆%n", overview.getTotalQuantity());
        out.printf("  全年销售额：%s 元%n", overview.getTotalSalesAmount().toPlainString());
        out.printf("  预计销售提成：%s 元%n", overview.getEstimatedCommission().toPlainString());
        out.println("\n  品牌排行（按销售额从高到低）：");
        out.printf("  %-6s %-6s %10s %18s %9s %16s%n", "品牌", "类别", "销量(辆)", "销售额(元)", "占比(%)", "预计提成(元)");
        for (DashboardStatistics.BrandStat item : data.getBrands()) {
            out.printf("  %-6s %-6s %10d %18s %9s %16s%n", item.getBrandName(), item.getCategoryName(),
                    item.getSalesQuantity(), item.getSalesAmount().toPlainString(),
                    item.getSharePercent().toPlainString(), item.getEstimatedCommission().toPlainString());
        }
        out.println("\n  地区汇总：");
        out.printf("  %-6s %10s %18s %9s%n", "地区", "销量(辆)", "销售额(元)", "占比(%)");
        for (DashboardStatistics.RegionStat item : data.getRegions()) {
            out.printf("  %-6s %10d %18s %9s%n", item.getRegion(), item.getSalesQuantity(),
                    item.getSalesAmount().toPlainString(), item.getSharePercent().toPlainString());
        }
        out.println("\n  季度汇总：");
        out.printf("  %-6s %10s %18s %9s%n", "季度", "销量(辆)", "销售额(元)", "占比(%)");
        for (DashboardStatistics.QuarterStat item : data.getQuarters()) {
            out.printf("  %-6s %10d %18s %9s%n", item.getQuarterLabel(), item.getSalesQuantity(),
                    item.getSalesAmount().toPlainString(), item.getSharePercent().toPlainString());
        }
    }

    /** 多关键字查询：每个条件都可以直接回车表示不限，结果来自与网页版相同的分页查询。 */
    private void querySales() {
        SalesQuery query = new SalesQuery();
        String region = readLine("地区（回车不限）：");
        if (region == null) {
            return;
        }
        query.setRegion(region.isEmpty() ? null : region);
        printBrandOptions();
        Long brandId = readBrandId("品牌编号（回车不限）：", true);
        if (brandId == null && lastReadWasEof()) {
            return;
        }
        query.setBrandId(brandId);
        Integer quarter = readOptionalNumber("季度 1～4（回车不限）：");
        if (isEofMarker(quarter)) {
            return;
        }
        query.setQuarter(quarter);
        Integer minQuantity = readOptionalNumber("最小销售量（回车不限）：");
        if (isEofMarker(minQuantity)) {
            return;
        }
        query.setMinQuantity(minQuantity);
        Integer maxQuantity = readOptionalNumber("最大销售量（回车不限）：");
        if (isEofMarker(maxQuantity)) {
            return;
        }
        query.setMaxQuantity(maxQuantity);
        out.println("排序字段：1 编号  2 销售量  3 成交单价  4 销售额  5 季度  6 地区  7 品牌");
        String sort = readLine("排序字段编号（回车默认 1 编号）：");
        if (sort == null) {
            return;
        }
        switch (sort) {
            case "2": query.setSortBy("salesQuantity"); break;
            case "3": query.setSortBy("unitPrice"); break;
            case "4": query.setSortBy("salesAmount"); break;
            case "5": query.setSortBy("quarter"); break;
            case "6": query.setSortBy("region"); break;
            case "7": query.setSortBy("brandName"); break;
            default: query.setSortBy("recordNo");
        }
        String order = readLine("排序方向：1 升序  2 降序（回车默认 1 升序）：");
        if (order == null) {
            return;
        }
        query.setSortOrder("2".equals(order) ? "desc" : "asc");
        Integer page = readOptionalNumber("第几页（回车默认 1）：");
        if (isEofMarker(page)) {
            return;
        }
        query.setPage(page == null ? 1 : page);
        Integer pageSize = readOptionalNumber("每页条数（回车默认 10，最大 100）：");
        if (isEofMarker(pageSize)) {
            return;
        }
        query.setPageSize(pageSize == null ? 10 : pageSize);

        PageResult<SalesRecord> pageResult = salesService.searchRecords(query);
        out.printf("%n共 %d 条记录，第 %d / %d 页%n", pageResult.getTotal(), pageResult.getPage(),
                Math.max(1, pageResult.getTotalPages()));
        printSalesTable(pageResult.getItems());
    }

    /** 按固定列宽打印销售记录表格；没有数据时打印一行提示，便于用户判断查询结果。 */
    private void printSalesTable(List<SalesRecord> records) {
        out.printf("  %-4s %-5s %-6s %-5s %-6s %9s %13s %17s%n", "ID", "编号", "地区", "季度", "品牌", "销量(辆)", "成交单价(元)", "销售额(元)");
        if (records.isEmpty()) {
            out.println("  （没有符合条件的记录）");
            return;
        }
        for (SalesRecord r : records) {
            out.printf("  %-4d %-5s %-6s %-5s %-6s %9d %13s %17s%n", r.getId(), r.getRecordNo(), r.getRegion(),
                    r.getQuarterLabel(), r.getBrandName(), r.getSalesQuantity(),
                    r.getUnitPrice().toPlainString(), r.getSalesAmount().toPlainString());
        }
    }

    // ======================== 销售记录增删改 ========================

    private void printRecordDetail(SalesRecord r) {
        out.println("  ID：" + r.getId() + "  编号：" + r.getRecordNo() + "  地区：" + r.getRegion() + "  季度：" + r.getQuarterLabel()
                + "  品牌：" + r.getBrandName() + "(" + r.getBrandId() + ")");
        out.println("  销售量：" + r.getSalesQuantity() + " 辆  成交单价：" + r.getUnitPrice().toPlainString()
                + " 元  销售额：" + r.getSalesAmount().toPlainString() + " 元");
    }

    /** 新增流程：选品牌 → 填地区、季度、数量、可选编号 → 调用 SalesService 计算金额并存库。 */
    private void createSales() {
        out.println("\n──── 新增销售记录（成交单价自动取品牌当前价）────");
        printBrandOptions();
        Long brandId = readBrandId("请选择品牌编号：", false);
        if (brandId == null) {
            return;
        }
        String region = readLine("销售地区（例如 北京）：");
        if (region == null) {
            return;
        }
        Integer quarter = readRequiredInt("季度（1～4）：");
        if (quarter == null) {
            return;
        }
        Integer quantity = readRequiredInt("销售量（正整数，单位辆）：");
        if (quantity == null) {
            return;
        }
        String recordNo = readLine("记录编号（直接回车自动生成下一个编号）：");
        if (recordNo == null) {
            return;
        }
        SaveSalesRequest request = new SaveSalesRequest();
        request.setRecordNo(recordNo);
        request.setRegion(region);
        request.setQuarter(quarter);
        request.setBrandId(brandId);
        request.setSalesQuantity(quantity);
        SalesRecord created = salesService.createRecord(request);
        out.println("创建成功：");
        printRecordDetail(created);
    }

    /** 修改流程：先按 id 查旧记录并显示，再逐项输入新值；直接回车保持原字段值。 */
    private void updateSales() {
        out.println("\n──── 修改销售记录（输入新值；直接回车保持原值）────");
        String idText = readLine("请输入要修改的记录 id：");
        Long id = parseLong(idText);
        if (id == null) {
            if (idText != null) {
                out.println("id 必须是数字。");
            }
            return;
        }
        SalesRecord old = salesService.getRecord(id);
        out.println("修改前：");
        printRecordDetail(old);
        out.println("以下每项直接回车表示不修改：");
        String region = readLine("地区 [" + old.getRegion() + "]：");
        if (region == null) {
            return;
        }
        Integer quarter = readKeepInt("季度 [" + old.getQuarter() + "]：");
        if (isEofMarker(quarter)) {
            return;
        }
        printBrandOptions();
        Long brandId = readBrandId("品牌编号 [" + old.getBrandId() + "]：", true);
        if (brandId == null && lastReadWasEof()) {
            return;
        }
        Integer quantity = readKeepInt("销售量 [" + old.getSalesQuantity() + "]：");
        if (isEofMarker(quantity)) {
            return;
        }
        SaveSalesRequest request = new SaveSalesRequest();
        request.setRecordNo(old.getRecordNo());
        request.setRegion(region.isEmpty() ? old.getRegion() : region);
        if (quarter != null) {
            request.setQuarter(quarter);
        } else {
            request.setQuarter(old.getQuarter());
        }
        if (brandId != null) {
            request.setBrandId(brandId);
        } else {
            request.setBrandId(old.getBrandId());
        }
        if (quantity != null) {
            request.setSalesQuantity(quantity);
        } else {
            request.setSalesQuantity(old.getSalesQuantity());
        }
        SalesRecord updated = salesService.updateRecord(id, request);
        out.println("修改成功（同一品牌保留原成交价快照，换品牌才改用新品牌当前价）：");
        printRecordDetail(updated);
    }

    /** 删除流程：确认当前用户是管理员，按 id 显示记录，二次确认后调用业务层删除。 */
    private void deleteSales() {
        if (!isAdmin()) {
            out.println("当前角色是销售员，只有管理员可以删除销售记录。");
            return;
        }
        String idText = readLine("请输入要删除的记录 id：");
        Long id = parseLong(idText);
        if (id == null) {
            if (idText != null) {
                out.println("id 必须是数字。");
            }
            return;
        }
        SalesRecord record = salesService.getRecord(id);
        out.println("准备删除：");
        printRecordDetail(record);
        if (confirm("确认删除吗", false)) {
            salesService.deleteRecord(id);
            out.println("删除成功。");
        } else {
            out.println("已取消，没有删除。");
        }
    }

    // ======================== 品牌管理 ========================

    private void printBrandTable(List<BrandView> brands) {
        out.printf("  %-4s %-8s %-8s %14s %8s %10s%n", "编号", "品牌", "类别", "当前指导价(元)", "质保(年)", "提成比例(%)");
        for (BrandView b : brands) {
            out.printf("  %-4d %-8s %-8s %14s %8d %10s%n", b.getId(), b.getBrandName(), b.getCategoryName(),
                    b.getUnitPrice().toPlainString(), b.getWarrantyYears(), b.getCommissionRatePercent().toPlainString());
        }
    }

    /** 打印品牌编号、名称、类别、价格、质保和提成，供后续输入品牌编号时对照。 */
    private void printBrandOptions() {
        out.println("可选品牌：");
        printBrandTable(brandService.listBrands());
    }

    /** 品牌与价格入口：所有登录用户可看列表；管理员还可继续选择新增、修改、删除。 */
    private void brandMenu() {
        out.println("\n════════════ 品牌与价格 ════════════");
        printBrandOptions();
        if (!isAdmin()) {
            out.println("销售员只能查看品牌与当前价格；新增、修改、删除由管理员操作。");
            return;
        }
        String action = readLine("操作：A 新增  E 修改  D 删除  直接回车返回：");
        if (action == null || action.isEmpty()) {
            return;
        }
        switch (action.toUpperCase()) {
            case "A":
                createBrand();
                break;
            case "E":
                updateBrand();
                break;
            case "D":
                deleteBrand();
                break;
            default:
                out.println("未知操作，已返回业务菜单。");
        }
    }

    /** 管理员新增品牌：读取名称、当前指导价、车型类别，再调用 BrandService 校验并保存。 */
    private void createBrand() {
        String name = readLine("品牌名称：");
        if (name == null) {
            return;
        }
        String priceText = readLine("当前指导价（元）：");
        if (priceText == null) {
            return;
        }
        String category = readCategoryCode(null);
        if (category == null) {
            return;
        }
        SaveBrandRequest request = new SaveBrandRequest();
        request.setBrandName(name);
        request.setUnitPrice(new BigDecimal(priceText));
        request.setCategoryCode(category);
        BrandView created = brandService.createBrand(request);
        out.println("新增品牌成功：");
        printBrandTable(List.of(created));
    }

    /** 管理员修改品牌：先显示旧值，输入的每一项留空则保留旧值，类别可选 1/2/3 或回车保持。 */
    private void updateBrand() {
        String idText = readLine("要修改的品牌编号：");
        Long id = parseLong(idText);
        if (id == null) {
            if (idText != null) {
                out.println("编号必须是数字。");
            }
            return;
        }
        BrandView old = brandService.getBrand(id);
        out.println("修改前：");
        printBrandTable(List.of(old));
        String name = readLine("新品牌名称 [" + old.getBrandName() + "]：");
        if (name == null) {
            return;
        }
        String price = readLine("新指导价 [" + old.getUnitPrice().toPlainString() + "]：");
        if (price == null) {
            return;
        }
        String category = readCategoryCode(old.getCategoryCode());
        if (category == null) {
            return;
        }
        SaveBrandRequest request = new SaveBrandRequest();
        request.setBrandName(name.isEmpty() ? old.getBrandName() : name);
        request.setUnitPrice(new BigDecimal(price.isEmpty() ? old.getUnitPrice().toPlainString() : price));
        request.setCategoryCode(category);
        BrandView updated = brandService.updateBrand(id, request);
        out.println("修改品牌成功（只影响之后新增或换品牌的成交价，历史记录保存原快照）：");
        printBrandTable(List.of(updated));
    }

    /** 管理员删除品牌：确认后交给 BrandService；若已有销售记录引用，业务层会抛出异常并给出原因。 */
    private void deleteBrand() {
        String idText = readLine("要删除的品牌编号：");
        Long id = parseLong(idText);
        if (id == null) {
            if (idText != null) {
                out.println("编号必须是数字。");
            }
            return;
        }
        BrandView brand = brandService.getBrand(id);
        out.println("准备删除品牌：" + brand.getBrandName() + "，已有销售记录的品牌会被拒绝删除。");
        if (confirm("确认删除吗", false)) {
            brandService.deleteBrand(id);
            out.println("品牌删除成功。");
        }
    }

    /** 读取车型类别：1=LUXURY 2=FAMILY 3=ECONOMY；编辑时直接回车保持原类别。 */
    private String readCategoryCode(String keepCode) {
        out.println("车型类别：1 豪华型 LUXURY（质保5年，提成2%）  2 家用型 FAMILY（4年，1.5%）  3 经济型 ECONOMY（3年，1%）");
        String text = readLine(keepCode == null ? "请选择类别 1/2/3：" : "选择类别 1/2/3 [" + keepCode + "]：");
        if (text == null) {
            return null;
        }
        if (text.isEmpty() && keepCode != null) {
            return keepCode;
        }
        switch (text) {
            case "1": return "LUXURY";
            case "2": return "FAMILY";
            case "3": return "ECONOMY";
            default:
                throw new BusinessException("车型类别只能选择 1、2、3");
        }
    }

    // ======================== Excel 导入导出 ========================

    /** 终端直接从磁盘路径读取工作簿，预览后调用与网页版相同的导入业务。 */
    private void importExcel() {
        if (!isAdmin()) {
            out.println("当前角色是销售员，只有管理员可以导入 Excel。");
            return;
        }
        String pathText = readLine("请输入 .xlsx 路径（直接回车默认 exports/sales-records.xlsx；多个目录请用正斜杠 /）：");
        if (pathText == null) {
            return;
        }
        if (pathText.isEmpty()) {
            pathText = "exports/sales-records.xlsx";
        }
        // JDK 24 的 Console.readLine 会吞掉反斜杠：统一改用 Windows 同样接受的正斜杠 /。
        pathText = pathText.trim().replace('\\', '/');
        if (pathText.length() >= 2 && pathText.startsWith("\"") && pathText.endsWith("\"")) {
            pathText = pathText.substring(1, pathText.length() - 1);
        }
        if (pathText.matches("^[A-Za-z]:[^/].*")) {
            out.println("路径格式不正确：请输入带正斜杠的完整路径，例如 D:/Projects/OOPJavaWork/Others/env/exports/sales-records.xlsx");
            return;
        }
        Path path = Paths.get(pathText).toAbsolutePath().normalize();
        if (!Files.isRegularFile(path)) {
            out.println("找不到文件：" + path + "。请检查路径，多个目录用正斜杠 / 分隔；直接回车可导入默认 exports/sales-records.xlsx。");
            return;
        }
        List<ImportRow> rows;
        try (InputStream input = Files.newInputStream(path)) {
            rows = workbookReader.readRows(input);
        } catch (IOException e) {
            out.println("读取文件失败：" + e.getMessage());
            return;
        }
        String fileName = path.getFileName().toString();
        ImportPreview preview = importService.preview(fileName, rows);
        out.println("\n──── 导入预览（还没有写数据库）────");
        out.printf("文件：%s%n总行数：%d  有效：%d  需要修正：%d%n",
                preview.getFileName(), preview.getTotalRows(), preview.getValidRows(), preview.getInvalidRows());
        int shown = 0;
        for (ImportRow row : preview.getRows()) {
            if (!row.isValid() && shown < 5) {
                out.println("  第 " + row.getRowNumber() + " 行：" + row.getMessage());
                shown++;
            }
        }
        if (preview.getInvalidRows() > shown) {
            out.println("  ……其余无效行请在网页导入页查看。");
        }
        if (preview.getValidRows() == 0) {
            out.println("没有可导入的有效行。");
            return;
        }
        if (!confirm("确认导入 " + preview.getValidRows() + " 条有效数据吗", true)) {
            out.println("已取消导入。");
            return;
        }
        ImportResult result = importService.importRows(fileName, rows, currentUser.getId(), currentUser.getDisplayName());
        out.println("\n──── 导入完成 ────");
        out.printf("批次号：%d  总行数：%d  新增：%d  更新：%d  失败：%d%n", result.getBatchId(), result.getTotalRows(),
                result.getInsertedRows(), result.getUpdatedRows(), result.getFailedRows());
        for (String error : result.getErrors()) {
            out.println("  失败：" + error);
        }
    }

    /** 导出全部销售记录：询问保存路径，用与网页导出相同的 POI 写出器生成 xlsx 文件。 */
    private void exportExcel() {
        String pathText = readLine("导出到哪个文件（直接回车默认 exports/sales-records.xlsx；多个目录请用正斜杠 /）：");
        if (pathText == null) {
            return;
        }
        if (pathText.isEmpty()) {
            pathText = "exports/sales-records.xlsx";
        }
        pathText = pathText.trim().replace('\\', '/');
        if (pathText.length() >= 2 && pathText.startsWith("\"") && pathText.endsWith("\"")) {
            pathText = pathText.substring(1, pathText.length() - 1);
        }
        if (pathText.matches("^[A-Za-z]:[^/].*")) {
            out.println("路径格式不正确：请使用正斜杠 /，例如 D:/Projects/OOPJavaWork/Others/env/exports/sales-records.xlsx");
            return;
        }
        Path target = Paths.get(pathText).toAbsolutePath().normalize();
        try {
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            List<SalesRecord> records = salesService.listAllRecords();
            byte[] bytes = workbookWriter.write(records);
            Files.write(target, bytes);
            out.println("导出成功：共 " + records.size() + " 条销售记录，文件大小 " + bytes.length + " 字节。");
            out.println("文件位置：" + target);
        } catch (IOException e) {
            out.println("导出失败：" + e.getMessage());
        }
    }

    // ======================== 用户管理 ========================

    private void userMenu() {
        if (!isAdmin()) {
            out.println("当前角色是销售员，只有管理员可以管理用户。");
            return;
        }
        out.println("\n──── 用户管理 ────");
        printUsers();
        String action = readLine("操作：A 新增  E 修改/启停/重置密码  D 删除  直接回车返回：");
        if (action == null || action.isEmpty()) {
            return;
        }
        switch (action.toUpperCase()) {
            case "A":
                createUser();
                break;
            case "E":
                updateUser();
                break;
            case "D":
                deleteUser();
                break;
            default:
                out.println("未知操作。");
        }
    }

    /** 打印用户列表的 id、登录名、显示名、角色和启用状态，不显示密码密文。 */
    private void printUsers() {
        out.printf("  %-4s %-16s %-12s %-8s %s%n", "id", "用户名", "显示名称", "角色", "状态");
        for (UserView u : userService.listUsers()) {
            out.printf("  %-4d %-16s %-12s %-8s %s%n", u.getId(), u.getUsername(), u.getDisplayName(),
                    u.getRoleLabel(), u.isEnabled() ? "启用" : "停用");
        }
    }

    /** 管理员创建用户：输入登录名、初始密码、显示名称、角色编号，由 UserService 加密密码并保存。 */
    private void createUser() {
        String username = readLine("新用户登录名（3～20位字母数字下划线）：");
        if (username == null) {
            return;
        }
        String password = readPasswordMasked("初始密码（6～50位）：");
        if (password == null) {
            return;
        }
        String displayName = readLine("显示名称：");
        if (displayName == null) {
            return;
        }
        String roleText = readLine("角色 1 管理员 ADMIN / 2 销售员 SALES：");
        if (roleText == null) {
            return;
        }
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername(username);
        request.setPassword(password);
        request.setDisplayName(displayName);
        request.setRole("1".equals(roleText) ? UserRole.ADMIN : UserRole.SALES);
        UserView created = userService.createUser(request);
        out.println("创建用户成功：id=" + created.getId() + " 用户名=" + created.getUsername()
                + " 角色=" + created.getRoleLabel());
    }

    /** 管理员修改用户：显示旧值，回车保持原值；可改显示名、角色、启停并可选重置密码。 */
    private void updateUser() {
        Long id = parseLong(readLine("要修改的用户 id："));
        if (id == null) {
            out.println("id 必须是数字。");
            return;
        }
        List<UserView> users = userService.listUsers();
        UserView old = users.stream().filter(u -> u.getId().equals(id)).findFirst().orElse(null);
        if (old == null) {
            out.println("用户不存在。");
            return;
        }
        out.println("修改 " + old.getUsername() + "，直接回车保持原值：");
        String displayName = readLine("显示名称 [" + old.getDisplayName() + "]：");
        if (displayName == null) {
            return;
        }
        String roleText = readLine("角色 1 管理员 / 2 销售员 [" + old.getRoleLabel() + "]：");
        if (roleText == null) {
            return;
        }
        String enabledText = readLine("是否启用 1 启用 / 0 停用 [" + (old.isEnabled() ? "1" : "0") + "]：");
        if (enabledText == null) {
            return;
        }
        String password = readPasswordMasked("新密码（直接回车不修改）：");
        if (password == null) {
            return;
        }
        UpdateUserRequest request = new UpdateUserRequest();
        request.setDisplayName(displayName.isEmpty() ? old.getDisplayName() : displayName);
        request.setRole(roleText.isEmpty() ? old.getRole() : ("1".equals(roleText) ? UserRole.ADMIN : UserRole.SALES));
        request.setEnabled(enabledText.isEmpty() ? old.isEnabled() : "1".equals(enabledText));
        if (!password.isEmpty()) {
            request.setPassword(password);
        }
        UserView updated = userService.updateUser(id, request, currentUser.getId());
        if (updated.getId().equals(currentUser.getId())) {
            currentUser = updated;
        }
        out.println("用户修改成功：" + updated.getDisplayName() + "，角色=" + updated.getRoleLabel()
                + "，状态=" + (updated.isEnabled() ? "启用" : "停用"));
    }

    /** 管理员删除用户：确认后调用 UserService，当前登录账号和最后一个可用管理员由业务层保护。 */
    private void deleteUser() {
        Long id = parseLong(readLine("要删除的用户 id："));
        if (id == null) {
            out.println("id 必须是数字。");
            return;
        }
        if (!confirm("确认删除该用户吗", false)) {
            out.println("已取消。");
            return;
        }
        userService.deleteUser(id, currentUser.getId());
        out.println("用户删除成功。");
    }

    // ======================== 输入输出小工具 ========================

    private static final int EOF_INT = Integer.MIN_VALUE;
    private boolean lastEof = false;

    /** null 是合法的“回车保持不变/不限”，只有特殊值 EOF_INT 才代表输入流已经结束。 */
    private boolean isEofMarker(Integer value) {
        return value != null && value == EOF_INT;
    }

    private boolean lastReadWasEof() {
        return lastEof;
    }

    /** 输出提示并读取一行输入，去掉首尾空格；输入流已经结束时记录 lastEof 并返回 null。 */
    private String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        lastEof = false;
        if (console != null) {
            // 真实命令行窗口统一用 Console.readLine 读取整行，不能用 System.in 混读，否则会破坏终端的行编辑状态。
            String line = null;
            try {
                line = console.readLine();
            } catch (RuntimeException ignored) {
                // 极少数重定向环境会返回 Console 对象但读取失败，下面退回 Scanner。
            }
            if (line != null) {
                return line.trim();
            }
        }
        if (!scanner.hasNextLine()) {
            lastEof = true;
            out.println();
            return null;
        }
        return scanner.nextLine().trim();
    }

    /**
     * 读取密码时不把用户输入的真实字符显示在终端。
     * 真正在命令行窗口运行时使用 JDK 的 Console.readPassword() 关闭回显，按回车后只打印对应数量的星号；
     * 输入被重定向（例如自动化测试）或原生密码读取不可用时，退回普通按行读取并交给业务层校验。
     */
    private String readPasswordMasked(String prompt) {
        if (console == null) {
            return readLine(prompt);
        }
        out.print(prompt);
        out.flush();
        char[] secret = null;
        try {
            secret = console.readPassword();
        } catch (RuntimeException ignored) {
            // 重定向环境不能使用原生无回显读取时退回普通读取。
        }
        if (secret == null) {
            out.println();
            return readLineFromScanner();
        }
        String password = new String(secret);
        // 读完立即擦掉字符数组中的原始内容，终端只显示与长度相同的星号。
        Arrays.fill(secret, '\0');
        out.println("*".repeat(password.length()));
        return password;
    }

    /** 已经打印过提示时直接从 Scanner 读取一行；用于重定向环境或原生密码读取不可用时的安全回退。 */
    private String readLineFromScanner() {
        if (!scanner.hasNextLine()) {
            lastEof = true;
            return null;
        }
        return scanner.nextLine().trim();
    }

    /** 把文本转成 Long；空串或不是数字时返回 null，由调用者决定怎样提示。 */
    private Long parseLong(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 读取必填整数；格式不对或不是正数时提示重输，输入结束返回 null。 */
    private Integer readRequiredInt(String prompt) {
        while (true) {
            String text = readLine(prompt);
            if (text == null) {
                return null;
            }
            try {
                int value = Integer.parseInt(text);
                if (value > 0) {
                    return value;
                }
                out.println("请输入大于 0 的整数。");
            } catch (NumberFormatException e) {
                out.println("输入不是整数，请重新输入。");
            }
        }
    }

    /** 读取可空整数：回车返回 null；用于查询条件，输入结束返回特殊值 EOF_INT。 */
    private Integer readOptionalNumber(String prompt) {
        while (true) {
            String text = readLine(prompt);
            if (text == null) {
                return EOF_INT;
            }
            if (text.isEmpty()) {
                return null;
            }
            try {
                return Integer.valueOf(text);
            } catch (NumberFormatException e) {
                out.println("请输入整数，或直接回车留空。");
            }
        }
    }

    /** 修改记录时的整数输入：回车保持旧值返回 null；输入结束返回 EOF_INT。 */
    private Integer readKeepInt(String prompt) {
        while (true) {
            String text = readLine(prompt);
            if (text == null) {
                return EOF_INT;
            }
            if (text.isEmpty()) {
                return null;
            }
            try {
                return Integer.valueOf(text);
            } catch (NumberFormatException e) {
                out.println("请输入整数，或直接回车保持不变。");
            }
        }
    }

    /** 读取品牌编号：allowBlank 为 true 时回车返回 null 表示不限；输入结束也返回 null，通过 lastEof 区分。 */
    private Long readBrandId(String prompt, boolean allowBlank) {
        while (true) {
            String text = readLine(prompt);
            if (text == null) {
                return null;
            }
            if (text.isEmpty() && allowBlank) {
                return null;
            }
            Long id = parseLong(text);
            if (id != null) {
                return id;
            }
            out.println("请输入品牌列表中的数字编号。");
        }
    }

    /** 读取 y/n 确认；直接回车采用 defaultYes 指定默认值，输入流结束时按取消处理返回 false。 */
    private boolean confirm(String question, boolean defaultYes) {
        String hint = defaultYes ? "Y/n" : "y/N";
        String answer = readLine(question + "？[" + hint + "]：");
        if (answer == null) {
            return false;
        }
        if (answer.isEmpty()) {
            return defaultYes;
        }
        return "y".equalsIgnoreCase(answer) || "yes".equalsIgnoreCase(answer);
    }
}
