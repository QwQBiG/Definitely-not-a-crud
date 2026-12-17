package com.carsales.core.dto;

import java.util.List;

/** 导入前预览：文件里有多少行、哪些行能导入、哪些行有问题。 */
public class ImportPreview {
    // 上传文件的原始名称（去掉目录部分）。
    private String fileName;
    // 读取到的数据总行数。
    private int totalRows;
    // 通过格式和业务校验的行数。
    private int validRows;
    // 存在问题的行数，正式导入时这些行会被跳过。
    private int invalidRows;
    // 每一行的解析结果和校验说明，按 Excel 中的顺序排列。
    private List<ImportRow> rows;

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public int getTotalRows() { return totalRows; }
    public void setTotalRows(int totalRows) { this.totalRows = totalRows; }
    public int getValidRows() { return validRows; }
    public void setValidRows(int validRows) { this.validRows = validRows; }
    public int getInvalidRows() { return invalidRows; }
    public void setInvalidRows(int invalidRows) { this.invalidRows = invalidRows; }
    public List<ImportRow> getRows() { return rows; }
    public void setRows(List<ImportRow> rows) { this.rows = rows; }
}
