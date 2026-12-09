package org.dashjoin.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.dashjoin.model.Property;
import org.dashjoin.model.Table;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import com.google.common.collect.ImmutableMap;

/**
 * native upsert used by SQLDatabase.merge(Table, List)
 */
public class SQLUpsertTest {

  Table table() {
    Table t = new Table();
    t.name = "EMP";
    t.properties = new LinkedHashMap<>();
    for (String col : Arrays.asList("_dj_source", "ID", "NAME", "AGE")) {
      Property p = new Property();
      p.name = col;
      t.properties.put(col, p);
    }
    t.properties.get("ID").pkpos = 0;
    return t;
  }

  SQLDatabase db(String url) {
    SQLDatabase db = new SQLDatabase();
    db.url = url;
    return db;
  }

  @Test
  public void supportsUpsert() {
    Table t = table();
    Assertions.assertTrue(db("jdbc:postgresql:x").supportsUpsert(t));
    Assertions.assertTrue(db("jdbc:sqlite:").supportsUpsert(t));
    Assertions.assertFalse(db("jdbc:h2:mem:x").supportsUpsert(t));
    Assertions.assertFalse(db("jdbc:mariadb:x").supportsUpsert(t));

    // autoincrement PK is not part of the insert
    t.properties.get("ID").readOnly = true;
    Assertions.assertFalse(db("jdbc:postgresql:x").supportsUpsert(t));

    // no PK
    t.properties.get("ID").pkpos = null;
    t.properties.get("ID").readOnly = null;
    Assertions.assertFalse(db("jdbc:postgresql:x").supportsUpsert(t));
  }

  @Test
  public void upsertSQL() {
    SQLDatabase db = db("jdbc:postgresql:x");
    Table t = table();
    List<String> cols =
        db.getUpsertUpdateColumns(t, ImmutableMap.of("_dj_source", "s", "ID", 1, "NAME", "n"));
    Assertions.assertEquals(Arrays.asList("NAME"), cols);
    Assertions.assertEquals(
        "insert into \"EMP\" (\"_dj_source\",\"ID\",\"NAME\",\"AGE\") values (?,?,?,?)"
            + " on conflict (\"ID\") do update set \"NAME\"=excluded.\"NAME\"",
        db.getUpsertSQL(t, cols));
    Assertions.assertEquals(
        "insert into \"EMP\" (\"_dj_source\",\"ID\",\"NAME\",\"AGE\") values (?,?,?,?)"
            + " on conflict (\"ID\") do nothing",
        db.getUpsertSQL(t, Arrays.asList()));
  }

  @Test
  public void upsertSqlite() throws Exception {
    SQLDatabase db = db("jdbc:sqlite:");
    Table t = table();
    try (Connection con = new org.sqlite.JDBC().connect("jdbc:sqlite::memory:", new java.util.Properties())) {
      try (Statement s = con.createStatement()) {
        s.execute("create table \"EMP\"(\"_dj_source\" varchar(255), \"ID\" int primary key,"
            + " \"NAME\" varchar(255), \"AGE\" int)");
        s.execute("insert into \"EMP\" values('first', 1, 'mike', 30)");
      }

      // existing record: NAME changes, AGE (omitted) and _dj_source stay
      run(db, con, t, ImmutableMap.of("_dj_source", "second", "ID", 1, "NAME", "michael"));
      // new record
      run(db, con, t, ImmutableMap.of("_dj_source", "second", "ID", 2, "NAME", "joe"));
      // only the PK: noop on the existing record
      run(db, con, t, ImmutableMap.of("ID", 1));

      try (Statement s = con.createStatement();
          ResultSet rs = s.executeQuery("select * from \"EMP\" order by \"ID\"")) {
        Assertions.assertTrue(rs.next());
        Assertions.assertEquals("first", rs.getString("_dj_source"));
        Assertions.assertEquals("michael", rs.getString("NAME"));
        Assertions.assertEquals(30, rs.getInt("AGE"));
        Assertions.assertTrue(rs.next());
        Assertions.assertEquals("second", rs.getString("_dj_source"));
        Assertions.assertEquals("joe", rs.getString("NAME"));
        Assertions.assertFalse(rs.next());
      }
    }
  }

  void run(SQLDatabase db, Connection con, Table t, Map<String, Object> row) throws Exception {
    try (PreparedStatement stmt =
        con.prepareStatement(db.getUpsertSQL(t, db.getUpsertUpdateColumns(t, row)))) {
      int i = 1;
      for (Object o : db.getArgs(t, row))
        stmt.setObject(i++, o);
      stmt.addBatch();
      stmt.executeBatch();
    }
  }
}
