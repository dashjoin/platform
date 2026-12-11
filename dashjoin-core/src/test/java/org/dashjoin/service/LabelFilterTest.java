package org.dashjoin.service;

import java.util.List;
import java.util.Map;
import org.dashjoin.model.ColumnFilter;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.SecurityContext;

/**
 * table filters on what a key column shows (ColumnFilter.label): NODE has the dj-label "Node
 * ${ID}" (test model) and a foreign key REF to itself; PRJ has no dj-label
 */
@QuarkusTest
public class LabelFilterTest {

  @Inject
  Data db;

  SecurityContext sc() {
    SecurityContext sc = Mockito.mock(SecurityContext.class);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.anyString())).thenReturn(true);
    return sc;
  }

  List<Object> ids(String table, String column, String value) throws Exception {
    ColumnFilter f = new ColumnFilter(column, ColumnFilter.Op.LIKE, value);
    f.label = true;
    return db.all(sc(), "junit", table, null, null, "ID", false, null, List.of(f)).stream()
        .map(r -> (Object) ((Number) r.get("ID")).intValue()).toList();
  }

  @Test
  public void testOwnLabel() throws Exception {
    Assertions.assertEquals(List.of(3), ids("NODE", "ID", "node 3"));
    Assertions.assertEquals(List.of(1, 2, 3, 4), ids("NODE", "ID", "NODE*"));
    // the key itself does not match: the column shows the label
    Assertions.assertEquals(List.of(), ids("NODE", "ID", "3"));
  }

  @Test
  public void testForeignKeyLabel() throws Exception {
    Assertions.assertEquals(List.of(2, 3), ids("NODE", "REF", "Node 1"));
    Assertions.assertEquals(List.of(4), ids("NODE", "REF", "*3"));
    Assertions.assertEquals(List.of(), ids("NODE", "REF", "Node 2"));
  }

  @Test
  public void testWithoutLabel() throws Exception {
    // PRJ has no dj-label: a LIKE on the key
    Assertions.assertEquals(List.of(1, 2), ids("EMP", "WORKSON", "100?"));
  }

  List<Object> ids(String table, String column, String value, String labelColumn)
      throws Exception {
    ColumnFilter f = new ColumnFilter(column, ColumnFilter.Op.LIKE, value);
    f.label = true;
    f.labelColumn = labelColumn;
    return db.all(sc(), "junit", table, null, null, "ID", false, null, List.of(f)).stream()
        .map(r -> (Object) ((Number) r.get("ID")).intValue()).toList();
  }

  @Test
  public void testLabelColumn() throws Exception {
    // PRJ has no dj-label: the UI labels it by NAME (label-columns setting)
    Assertions.assertEquals(List.of(1, 2), ids("EMP", "WORKSON", "dev*", "NAME"));
    // only a column of the table counts
    Assertions.assertEquals(List.of(), ids("EMP", "WORKSON", "dev*", "NAME' or 1=1 --"));
    // a dj-label wins over the column
    Assertions.assertEquals(List.of(3), ids("NODE", "ID", "node 3", "REF"));
  }

  @Test
  public void testRest() throws Exception {
    List<Map<String, Object>> x = db.getall(sc(), "junit", "NODE", null, null, null, false, null,
        "[{\"column\": \"REF\", \"op\": \"LIKE\", \"value\": \"*1\", \"label\": true}]");
    Assertions.assertEquals(2, x.size());
  }
}
