package com.carsales.boot.service;

import com.carsales.core.dto.ImportPreview;
import com.carsales.core.dto.ImportResult;
import com.carsales.core.dto.ImportRow;
import com.carsales.core.dto.UserView;
import com.carsales.core.exception.BusinessException;
import com.carsales.core.service.ImportService;
import com.carsales.excel.SalesWorkbookReader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * Excel 导入的 Spring 外壳：接收上传文件、调用 POI 读取器、交给核心业务处理。
 * @Transactional 保证一次导入中的多条写入要么一起成功，要么出现意外时一起回滚。
 */
@Service
public class SalesImportFacade {
    private final SalesWorkbookReader reader;
    private final ImportService importService;

    public SalesImportFacade(SalesWorkbookReader reader, ImportService importService) {
        this.reader = reader;
        this.importService = importService;
    }

    /** 预览上传文件：检查非空、交给 POI 读取器解析成行，再交给核心导入业务校验，全程不写数据库。 */
    public ImportPreview preview(MultipartFile file) {
        // 预览阶段只读取、解析、校验，不写任何数据库表。
        String fileName = fileName(file);
        List<ImportRow> rows = read(file);
        return importService.preview(fileName, rows);
    }

    @Transactional(rollbackFor = Exception.class)
    /** 正式导入：重新解析文件后交给核心业务写入销售记录和导入日志，异常时整个事务回滚。 */
    public ImportResult commit(MultipartFile file, UserView operator) {
        // 正式导入放在一个事务里：任何未捕获的异常都会让本次新增、更新和日志一起回滚。
        String fileName = fileName(file);
        List<ImportRow> rows = read(file);
        return importService.importRows(fileName, rows, operator.getId(), operator.getDisplayName());
    }

    /** 检查上传文件不为空并取得输入流，调用 POI 读取器返回工作簿中的数据行。 */
    private List<ImportRow> read(MultipartFile file) {
        // 先排除没有选择文件或空文件的情况，再交给 POI 读取器解析。
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要导入的 Excel 文件");
        }
        try {
            return reader.readRows(file.getInputStream());
        } catch (IOException e) {
            throw new BusinessException("读取上传文件失败，请重试");
        }
    }

    /** 取得浏览器上传时的原始文件名；为空时使用默认名 sales.xlsx。 */
    private String fileName(MultipartFile file) {
        // 浏览器上传的原始文件名可能为 null，这里给一个安全的默认名称。
        if (file == null || file.isEmpty()) {
            return "";
        }
        String original = file.getOriginalFilename();
        return original == null ? "sales.xlsx" : original;
    }
}
