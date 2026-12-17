package com.carsales.boot.controller;

import com.carsales.core.model.SalesRecord;
import com.carsales.core.service.SalesService;
import com.carsales.excel.SalesWorkbookWriter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** 导出接口：把数据库里的全部销售记录生成 Excel 文件供浏览器下载。 */
@RestController
@RequestMapping("/api/export")
public class ExportController {
    private final SalesService salesService;
    private final SalesWorkbookWriter writer;

    public ExportController(SalesService salesService, SalesWorkbookWriter writer) {
        this.salesService = salesService;
        this.writer = writer;
    }

    @GetMapping("/sales")
    /** 查询全部记录并生成 xlsx 字节，通过响应头通知浏览器按附件下载。 */
    public ResponseEntity<byte[]> exportSales() {
        List<SalesRecord> records = salesService.listAllRecords();
        byte[] bytes = writer.write(records);
        String fileName = "sales-records.xlsx";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"" + fileName + "\"; filename*=UTF-8''" + java.net.URLEncoder.encode("销售记录.xlsx", StandardCharsets.UTF_8));
        headers.setContentLength(bytes.length);
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
