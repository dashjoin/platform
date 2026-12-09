package org.dashjoin.service;

import static org.mockito.Mockito.when;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.dashjoin.model.Property;
import org.dashjoin.model.QueryMeta;
import org.dashjoin.model.Table;
import org.dashjoin.service.Data.Aggregation;
import org.dashjoin.service.Data.ColInfo;
import org.dashjoin.service.Data.Filter;
import org.dashjoin.service.Database.QueryAndParams;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.SecurityContext;

/**
 * some basic tests for SQL Database
 */
@QuarkusTest
@TestInstance(Lifecycle.PER_CLASS)
public class SQLDatabaseTest extends AbstractDatabaseTest {

  @Inject
  Data data;

  @Inject
  Services services;

  @Override
  String getQuery() {
    return "select * from \"EMP\"";
  }

  @Override
  String getQuery2() {
    return "select * from \"EMP\" where \"ID\"=1";
  }

  @Override
  Database db() throws Exception {
    services.getConfig().metadataCollection();
    return services.getConfig().getDatabase("dj/junit");
  }

  ColInfo alias(String alias, String name, Filter filter, Object arg1, Aggregation aggregation) {
    ColInfo c = col(name, filter, arg1, aggregation);
    c.alias = alias;
    return c;
  }

  ColInfo col(String name, Filter filter, Object arg1, Aggregation aggregation) {
    ColInfo col = new ColInfo();
    col.name = name;
    col.project = true;
    col.filter = filter;
    col.arg1 = arg1;
    col.aggregation = aggregation;
    return col;
  }

  @Test
  public void testAnalyticsDate() throws Exception {
    Assertions.assertEquals(
        "select \"HIRE_DATE\" from \"EMP\" where \"HIRE_DATE\" = ${_dj_0} limit 1000",
        db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("HIRE_DATE", Filter.EQUALS, new Date(0), null))).query);
  }

  List<Map<String, Object>> go(QueryAndParams qp) throws Exception {
    return db().query(QueryMeta.ofQuery(qp.query), qp.params);
  }

  @Test
  public void testAnalytics() throws Exception {
    // project
    Assertions.assertEquals("[{EMP.ID=1}, {EMP.ID=2}]", "" + go(
        db().analytics(null, Table.ofName("EMP"), Arrays.asList(col("ID", null, null, null)))));
    // filter
    ColInfo col = col("ID", Filter.BETWEEN, 1, null);
    col.arg2 = 2;
    Assertions.assertEquals("[{EMP.ID=1}, {EMP.ID=2}]",
        "" + go(db().analytics(null, Table.ofName("EMP"), Arrays.asList(col))));
    Assertions.assertEquals("[{EMP.ID=1}, {EMP.ID=2}]", "" + go(db().analytics(null,
        Table.ofName("EMP"), Arrays.asList(col("ID", Filter.IN, Arrays.asList(1, 2, 3), null)))));
    Assertions.assertEquals("[{EMP.ID=1}]", "" + go(db().analytics(null, Table.ofName("EMP"),
        Arrays.asList(col("ID", Filter.EQUALS, 1, null)))));
    Assertions
        .assertEquals("[{EMP.ID=2}]",
            "" + go(db().analytics(null, Table.ofName("EMP"),
                Arrays.asList(col("ID", Filter.GREATER_EQUAL, 2, null),
                    col("ID", Filter.GREATER_EQUAL, 1, null)))));
    Assertions.assertEquals("[{EMP.ID=1}, {EMP.ID=2}]", "" + go(db().analytics(null,
        Table.ofName("EMP"), Arrays.asList(col("ID", Filter.GREATER_EQUAL, 1, null)))));
    Assertions.assertEquals("[{EMP.ID=1}]", "" + go(db().analytics(null, Table.ofName("EMP"),
        Arrays.asList(col("ID", Filter.SMALLER_EQUAL, 1, null)))));
    Assertions.assertEquals("[{EMP.ID=2}]", "" + go(db().analytics(null, Table.ofName("EMP"),
        Arrays.asList(col("ID", Filter.NOT_EQUALS, 1, null)))));
    Assertions.assertEquals("[{EMP.NAME=mike}]", "" + go(db().analytics(null, Table.ofName("EMP"),
        Arrays.asList(col("NAME", Filter.LIKE, "%IK%", null)))));
    Assertions.assertEquals("[{EMP.ID=1}]", "" + go(
        db().analytics(null, Table.ofName("EMP"), Arrays.asList(col("ID", Filter.LIKE, 1, null)))));
    Assertions.assertEquals("[{EMP.ID=1}, {EMP.ID=2}]", "" + go(db().analytics(null,
        Table.ofName("EMP"), Arrays.asList(col("ID", Filter.IS_NOT_NULL, 1, null)))));
    Assertions.assertEquals("[]", "" + go(db().analytics(null, Table.ofName("EMP"),
        Arrays.asList(col("ID", Filter.IS_NULL, 1, null)))));
    // aggregation
    Assertions.assertEquals("[{COUNT(ID)=2, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("ID", null, null, Aggregation.COUNT),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    Assertions.assertEquals("[{AVG(ID)=1.5, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("ID", null, null, Aggregation.AVG),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    Assertions.assertEquals("[{SUM(ID)=3, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("ID", null, null, Aggregation.SUM),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    Assertions.assertEquals("[{MIN(ID)=1, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("ID", null, null, Aggregation.MIN),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    Assertions.assertEquals("[{MAX(ID)=2, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("ID", null, null, Aggregation.MAX),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    Assertions.assertEquals("[{COUNT(DISTINCT ID)=2, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("ID", null, null, Aggregation.COUNT_DISTINCT),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    Assertions.assertEquals("[{X=1,2, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(alias("X", "ID", null, null, Aggregation.GROUP_CONCAT_DISTINCT),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    Assertions.assertEquals("[{STDDEV_SAMP(ID)=0.7071067811865476, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("ID", null, null, Aggregation.STDDEV),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    Assertions.assertEquals("[{Y=1,2, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(alias("Y", "ID", null, null, Aggregation.GROUP_CONCAT),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
    // filter and aggregation
    Assertions.assertEquals("[{COUNT(ID)=1, EMP.WORKSON=1000}]",
        "" + go(db().analytics(null, Table.ofName("EMP"),
            Arrays.asList(col("ID", Filter.EQUALS, 1, Aggregation.COUNT),
                col("WORKSON", null, null, Aggregation.GROUP_BY)))));
  }

  @Test
  public void testAnalyticsWhereNull() throws Exception {
    for (Filter f : Filter.values()) {
      if (!f.toString().contains("NULL"))
        Assertions.assertFalse(
            db().analytics(null, Table.ofName("EMP"), Arrays.asList(col("ID", f, null, null))).query
                .contains("where"));
    }
  }

  @Test
  public void testInject() throws Exception {
    Assertions.assertThrows(IllegalArgumentException.class, () -> db().analytics(null,
        Table.ofName("EMP"), Arrays.asList(col("te//st", null, null, null))));
    Assertions.assertThrows(IllegalArgumentException.class, () -> db().analytics(null,
        Table.ofName("EMP"), Arrays.asList(col("te()st", null, null, null))));
    Assertions.assertThrows(IllegalArgumentException.class, () -> db().analytics(null,
        Table.ofName("EMP"), Arrays.asList(col("äää", null, null, null))));
    db().analytics(null, Table.ofName("EMP"), Arrays.asList(col("_a A 1", null, null, null)));
  }

  @Test
  public void testFkArr() throws Exception {
    SecurityContext sc = Mockito.mock(SecurityContext.class);
    when(sc.isUserInRole(ArgumentMatchers.anyString())).thenReturn(true);

    // incoming: 2 <-kids- 1
    Assertions.assertEquals(1,
        data.incoming(sc, "junit", "ARR", "2", null, null).get(0).id.pk.get(0));

    // traverse: 1 -kids-> 2
    Assertions.assertEquals("[{ID=2, KIDS=null}]",
        data.traverse(sc, "junit", "ARR", "1", "KIDS").toString());

    // traverse: 2 -dj(junit/arr/kids-> 1
    Assertions.assertEquals("[{ID=1, KIDS=2}]",
        data.traverse(sc, "junit", "ARR", "2", "dj/junit/ARR/KIDS").toString());
  }

  @Test
  public void mergeBatch() throws Exception {
    SQLDatabase db = (SQLDatabase) db();
    Table s = new Table();
    s.name = "EMP";
    s.properties = new LinkedHashMap<>();
    for (String col : Arrays.asList("ID", "NAME", "WORKSON")) {
      Property p = new Property();
      p.name = col;
      s.properties.put(col, p);
    }
    s.properties.get("ID").pkpos = 0;
    try {
      // record 1 exists (batch insert fails), record 50 is new
      db.merge(s, Arrays.asList(new HashMap<>(Map.of("ID", 1, "NAME", "michael")),
          new HashMap<>(Map.of("ID", 50, "NAME", "new"))));
      Map<String, Object> mike = db.read(s, Map.of("ID", 1));
      Assertions.assertEquals("michael", mike.get("NAME"));
      // omitted column keeps its value
      Assertions.assertEquals(1000, mike.get("WORKSON"));
      Assertions.assertEquals("new", db.read(s, Map.of("ID", 50)).get("NAME"));
    } finally {
      db.update(s, Map.of("ID", 1), Map.of("NAME", "mike"));
      db.delete(s, Map.of("ID", 50));
    }
  }

  @Test
  public void deleteBatch() throws Exception {
    SQLDatabase db = (SQLDatabase) db();
    Table s = new Table();
    s.name = "EMP";
    s.properties = new LinkedHashMap<>();
    for (String col : Arrays.asList("ID", "NAME")) {
      Property p = new Property();
      p.name = col;
      s.properties.put(col, p);
    }
    s.properties.get("ID").pkpos = 0;
    try {
      db.create(s, Arrays.asList(Map.of("ID", 60, "NAME", "a"), Map.of("ID", 61, "NAME", "b"),
          Map.of("ID", 62, "NAME", "c")));
      db.delete(s, Arrays.asList(Map.of("ID", 60), Map.of("ID", 61)));
      Assertions.assertNull(db.read(s, Map.of("ID", 60)));
      Assertions.assertNull(db.read(s, Map.of("ID", 61)));
      Assertions.assertNotNull(db.read(s, Map.of("ID", 62)));
      Assertions.assertNotNull(db.read(s, Map.of("ID", 1)));
    } finally {
      db.delete(s, Map.of("ID", 62));
    }
  }

  @Test
  public void deleteAll() throws Exception {
    SQLDatabase db = (SQLDatabase) db();
    Table s = new Table();
    s.name = "NOKEY";
    s.properties = new LinkedHashMap<>();
    for (String col : Arrays.asList("ID", "NAME")) {
      Property p = new Property();
      p.name = col;
      s.properties.put(col, p);
    }
    db.create(s, Arrays.asList(Map.of("ID", 1, "NAME", "a"), Map.of("ID", 2, "NAME", "b")));
    Assertions.assertEquals(2, db.all(s, null, null, null, false, null).size());
    db.delete(s);
    Assertions.assertEquals(0, db.all(s, null, null, null, false, null).size());
  }
}
