package com.carsales.boot.controller;

import com.carsales.boot.security.AuthInterceptor;
import com.carsales.boot.security.RequireRole;
import com.carsales.boot.service.SalesImportFacade;
import com.carsales.core.dto.ImportPreview;
import com.carsales.core.dto.ImportResult;
import com.carsales.core.dto.UserView;
import com.carsales.core.enums.UserRole;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Excel 导入接口：只有管理员可以上传，先预览再确认入库。 */
@RestController
@RequestMapping("/api/import/sales")
@RequireRole(UserRole.ADMIN)
public class ImportController {
    private final SalesImportFacade importFacade;

    public ImportController(SalesImportFacade importFacade) {
        this.importFacade = importFacade;
    }

    @PostMapping("/preview")
    /** 先读取并校验上传的工作簿，返回逐行预览结果，此时数据库不会发生变化。 */
    public ImportPreview preview(@RequestParam("file") MultipartFile file) {
        return importFacade.preview(file);
    }

    @PostMapping("/commit")
    /** 再次读取同一文件并把通过校验的数据正式写入数据库，同时记录管理员操作日志。 */
    public ImportResult commit(@RequestParam("file") MultipartFile file,
                               @RequestAttribute(AuthInterceptor.CURRENT_USER) UserView user) {
        return importFacade.commit(file, user);
    }
}
