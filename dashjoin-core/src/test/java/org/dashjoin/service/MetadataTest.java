package org.dashjoin.service;

import static org.dashjoin.service.QueryEditor.Col.col;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import jakarta.inject.Inject;
import org.dashjoin.model.Table;
import org.dashjoin.service.Metadata.Key;
import org.dashjoin.service.Metadata.MdTable;
import org.dashjoin.service.QueryEditor.Col;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.quarkus.test.junit.QuarkusTest;

/**
 * tests SQL / JDBC metadata
 */
@QuarkusTest
@TestInstance(Lifecycle.PER_CLASS)
public class MetadataTest {

  @Inject
  Services services;

  @BeforeAll
  @SuppressFBWarnings(value = {"ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD"},
      justification = "unit test only")
  public void before() throws Exception {
    // services.persistantDB = new JSONFileDatabase();
    // services.readonlyDB = new JSONClassloaderDatabase();
    services.getConfig().metadataCollection();
    db = (SQLDatabase) services.getConfig().getDatabase("dj/junit");
  }

  static SQLDatabase db;

  @Test
  public void testConvertMultiWordTypes() {
    Assertions.assertEquals("number", Metadata.convert("DOUBLE PRECISION"));
    Assertions.assertEquals("number", Metadata.convert("double precision"));
    Assertions.assertEquals("number", Metadata.convert("DECFLOAT"));
    Assertions.assertEquals("string", Metadata.convert("CHARACTER"));
    Assertions.assertEquals("string", Metadata.convert("CHARACTER LARGE OBJECT"));
    Assertions.assertEquals("string", Metadata.convert("BINARY LARGE OBJECT"));
    Assertions.assertEquals("string", Metadata.convert("TIME WITH TIME ZONE"));
    Assertions.assertEquals("datetime", Metadata.convert("TIMESTAMP WITH TIME ZONE"));
    Assertions.assertEquals("datetime", Metadata.convert("timestamp without time zone"));
    Assertions.assertEquals("string", Metadata.convert("interval"));
    Assertions.assertEquals("string", Metadata.convert("_interval"));
    Assertions.assertEquals("string", Metadata.convert("INTERVAL DAY TO SECOND"));
    Assertions.assertEquals("string", Metadata.convert("INTERVAL YEAR(2) TO MONTH"));
  }

  @Test
  public void testComposite() throws Exception {
    String url = "jdbc:h2:mem:comp";
    try (Connection con = DriverManager.getConnection(url)) {
      try (Statement s = con.createStatement()) {
        s.execute("create table t(a int, b int, primary key (a,b))");
        s.execute(
            "create table s(i int primary key, x int, y int, foreign key (x,y) references t(a,b))");
        Assertions.assertEquals("{S=Table S {pk=[I], fk={T=[X, Y]}}, T=Table T {pk=[A, B], fk={}}}",
            new Metadata(con, url, null).toString());
      }
    }
  }

  @Test
  public void testMultipleFksToSameTable() {
    MdTable t = new MdTable("t");
    t.pk = new Key();
    t.pk.col.add("id");
    Key fk1 = new Key();
    fk1.col.add("fk1");
    Key fk2 = new Key();
    fk2.col.add("fk2");
    t.fks.put("s", fk1);
    t.fks.put("s", fk2);
    Assertions.assertEquals(2, t.fks.list.size());
  }

  @Test
  public void testGetFkRef() throws Exception {
    Col c = col("EMP", "WORKSON");
    Col res = db.getFkRef(c);
    Assertions.assertEquals("PRJ.ID", res.toString());

    c = col("EMP", "ID");
    res = db.getFkRef(c);
    Assertions.assertEquals(null, res);

    c = col("NOKEY", "NAME");
    res = db.getFkRef(c);
    Assertions.assertEquals(null, res);
  }

  @Test
  public void testGetPk() throws Exception {
    Col res = db.getPk("PRJ");
    Assertions.assertEquals("PRJ.ID", res.toString());

    res = db.getPk("NOKEY");
    Assertions.assertEquals(null, res);
  }

  @Test
  public void testGetFk() throws Exception {
    Assertions.assertEquals("EMP.WORKSON", db.getFk("PRJ", "EMP").toString());
    Assertions.assertEquals(null, db.getFk("EMP", "PRJ"));
    Assertions.assertEquals(null, db.getFk("EMP", "NOKEY"));
    Assertions.assertEquals(null, db.getFk("NOKEY", "EMP"));
  }

  @Test
  public void testGetTables() throws Exception {
    Table emp = db.tables.get("EMP");
    Assertions.assertEquals("EMP", emp.name);
    Assertions.assertEquals(0, (int) emp.properties.get("ID").pkpos);
    Assertions.assertEquals("dj/junit/PRJ/ID", emp.properties.get("WORKSON").ref);
  }
}
