package org.dashjoin.function;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URL;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
public class Excel2dataTest {

  static class TestExcel2data extends Excel2data {
    @Override
    public Object run(List arg) throws Exception {
      return null;
    }

    @Override
    public String getID() {
      return null;
    }
  }

  @SuppressWarnings("unchecked")
  static Map<String, List<Map<String, Object>>> parse(Excel2data f, XSSFWorkbook wb)
      throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    wb.write(out);
    wb.close();
    return (Map<String, List<Map<String, Object>>>) f
        .parse(new ByteArrayInputStream(out.toByteArray()));
  }

  @Test
  public void testxlsx() throws Exception {
    @SuppressWarnings("unchecked")
    Map<String, List<Map<String, Object>>> res = (Map<String, List<Map<String, Object>>>) new TestExcel2data()
        .parse(new URL("file:src/test/resources/data/import.xlsx").openStream());
    Assertions.assertEquals("mike", res.get("Tabelle1").get(1).get("name"));
  }

  @Test
  public void testLeadingEmptyRow() throws Exception {
    // header in B2, i.e. empty first row and empty first column
    XSSFWorkbook wb = new XSSFWorkbook();
    Sheet sheet = wb.createSheet("s");
    sheet.createRow(0).createCell(0);
    Row header = sheet.createRow(1);
    header.createCell(0);
    header.createCell(1).setCellValue("id");
    header.createCell(2).setCellValue("name");
    Row data = sheet.createRow(2);
    data.createCell(1).setCellValue(1);
    data.createCell(2).setCellValue("joe");

    Assertions.assertEquals(List.of(Map.of("id", 1.0, "name", "joe")),
        parse(new TestExcel2data(), wb).get("s"));
  }

  @Test
  public void testTrimHeadings() throws Exception {
    // padded headings, a non-breaking space and a whitespace-only heading
    XSSFWorkbook wb = new XSSFWorkbook();
    Sheet sheet = wb.createSheet("s");
    sheet.createRow(0).createCell(0).setCellValue("  ");
    Row header = sheet.createRow(1);
    header.createCell(0).setCellValue(" id ");
    header.createCell(1).setCellValue("name ");
    header.createCell(2).setCellValue(" ");
    Row data = sheet.createRow(2);
    data.createCell(0).setCellValue(1);
    data.createCell(1).setCellValue("joe");
    data.createCell(2).setCellValue("ignored");

    Assertions.assertEquals(List.of(Map.of("id", 1.0, "name", "joe")),
        parse(new TestExcel2data(), wb).get("s"));
  }

  @Test
  public void testSheet() throws Exception {
    XSSFWorkbook wb = new XSSFWorkbook();
    wb.createSheet("other").createRow(0).createCell(0).setCellValue("x");
    Sheet sheet = wb.createSheet("s");
    sheet.createRow(0).createCell(0).setCellValue("name");
    sheet.createRow(1).createCell(0).setCellValue("joe");

    Excel2data f = new TestExcel2data();
    f.sheet = "s";
    Assertions.assertEquals(Map.of("s", List.of(Map.of("name", "joe"))), parse(f, wb));
  }
}
