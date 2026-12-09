package org.dashjoin.function;

import java.net.URL;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
public class Excel2dataTest {

  @Test
  public void testxlsx() throws Exception {
    Excel2data f = new Excel2data() {
      @Override
      public Object run(List arg) throws Exception {
        return null;
      }

      @Override
      public String getID() {
        return null;
      }
    };
    @SuppressWarnings("unchecked")
    Map<String, List<Map<String, Object>>> res = (Map<String, List<Map<String, Object>>>) f
        .parse(new URL("file:src/test/resources/data/import.xlsx").openStream());
    Assertions.assertEquals("mike", res.get("Tabelle1").get(1).get("name"));
  }

  @Test
  public void testLeadingEmptyRow() throws Exception {
    // header in B2, i.e. empty first row and empty first column
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb =
        new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
      org.apache.poi.ss.usermodel.Sheet sheet = wb.createSheet("s");
      sheet.createRow(0).createCell(0);
      org.apache.poi.ss.usermodel.Row header = sheet.createRow(1);
      header.createCell(0);
      header.createCell(1).setCellValue("id");
      header.createCell(2).setCellValue("name");
      org.apache.poi.ss.usermodel.Row data = sheet.createRow(2);
      data.createCell(1).setCellValue(1);
      data.createCell(2).setCellValue("joe");
      wb.write(out);
    }
    Excel2data f = new Excel2data() {
      @Override
      public Object run(List arg) throws Exception {
        return null;
      }

      @Override
      public String getID() {
        return null;
      }
    };
    @SuppressWarnings("unchecked")
    Map<String, List<Map<String, Object>>> res = (Map<String, List<Map<String, Object>>>) f
        .parse(new java.io.ByteArrayInputStream(out.toByteArray()));
    Assertions.assertEquals(List.of(Map.of("id", 1.0, "name", "joe")), res.get("s"));
  }

  @Test
  public void testTrimHeadings() throws Exception {
    // padded headings, a non-breaking space and a whitespace-only heading
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb =
        new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
      org.apache.poi.ss.usermodel.Sheet sheet = wb.createSheet("s");
      sheet.createRow(0).createCell(0).setCellValue("  ");
      org.apache.poi.ss.usermodel.Row header = sheet.createRow(1);
      header.createCell(0).setCellValue(" id ");
      header.createCell(1).setCellValue("name ");
      header.createCell(2).setCellValue(" ");
      org.apache.poi.ss.usermodel.Row data = sheet.createRow(2);
      data.createCell(0).setCellValue(1);
      data.createCell(1).setCellValue("joe");
      data.createCell(2).setCellValue("ignored");
      wb.write(out);
    }
    Excel2data f = new Excel2data() {
      @Override
      public Object run(List arg) throws Exception {
        return null;
      }

      @Override
      public String getID() {
        return null;
      }
    };
    @SuppressWarnings("unchecked")
    Map<String, List<Map<String, Object>>> res = (Map<String, List<Map<String, Object>>>) f
        .parse(new java.io.ByteArrayInputStream(out.toByteArray()));
    Assertions.assertEquals(List.of(Map.of("id", 1.0, "name", "joe")), res.get("s"));
  }
}
