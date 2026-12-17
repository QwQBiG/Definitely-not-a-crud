package com.carsales.core.dto;

import java.util.List;

/** 导入前预览：文件里有多少行、哪些行能导入、哪些行有问题。 */
public class ImportPreview {
    private String fileName;
    private int totalRows;
    private int validRows;
    private int invalidRows;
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

