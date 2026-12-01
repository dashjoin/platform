package org.dashjoin.service;

import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import org.postgresql.jdbc.PgResultSetMetaData;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.Function;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.SelectExpressionItem;
import net.sf.jsqlparser.statement.select.SelectItem;

/**
 * oracle and sql server do not provide resultSet.getTableName(). This class provides the default
 * implementation for other database which simple delegates to resultSet.getTableName()
 * 
 * we also parse out a limit parameter - if no limit is set, we restrict the result size to 1000
 */
public class TableName {

  /**
   * create the right instance for computing the table name
   */
  public static TableName create(String url, String query) throws SQLException {
    if (url.startsWith("jdbc:jtds:") || url.startsWith("jdbc:sqlserver")
        || url.startsWith("jdbc:oracle:"))
      return new JTDSTableName(query);
    if (url.startsWith("jdbc:postgresql"))
      return new PostgresTableName(query);
    if (url.startsWith("jdbc:db2:"))
      return new DB2TableName(query);
    return new AbstractTableName(query);
  }

  /**
   * simply delegate to meta.getTableName()
   */
  public String getTableName(ResultSetMetaData meta, int column) throws SQLException {
    return meta.getTableName(column);
  }

  /**
   * simply delegate to meta.getColumnLabel()
   */
  public String getColumnLabel(ResultSetMetaData meta, int column) throws SQLException {
    return meta.getColumnLabel(column);
  }

  /**
   * simply delegate to meta.getColumnName()
   */
  public String getColumnName(ResultSetMetaData meta, int column) throws SQLException {
    return meta.getColumnName(column);
  }

  /**
   * optional limit
   */
  public Integer getLimit() {
    return null;
  }

  /**
   * base implementation which handles query parsing in the constructor
   */
  public static class AbstractTableName extends TableName {

    /**
     * parsed query
     */
    PlainSelect body;

    Integer limit;

    @Override
    public Integer getLimit() {
      return limit;
    }

    /**
     * construct the instance and parse the query so we can lookup the table info
     */
    public AbstractTableName(String query) throws SQLException {
      try {
        Statement parsed = CCJSqlParserUtil.parse(query);
        if (!(parsed instanceof Select))
          return;
        Select select = (Select) parsed;
        if (!(select.getSelectBody() instanceof PlainSelect))
          return;
        body = (PlainSelect) select.getSelectBody();
        try {
          if (body.getLimit() != null)
            limit = Integer.parseInt(body.getLimit().getRowCount() + "");
        } catch (Exception ignore) {
        }
      } catch (JSQLParserException e) {
        // ignore exception since SQL might work on the DB (parser does not cover all dialects)
        return;
      }
    }
  }

  /**
   * table name implementation for DB2
   */
  public static class DB2TableName extends AbstractTableName {

    public DB2TableName(String query) throws SQLException {
      super(query);
    }

    @Override
    public String getColumnLabel(ResultSetMetaData meta, int i) throws SQLException {
      String label = meta.getColumnLabel(i);
      if (label != null && label.matches("\\d+") && body != null
          && i - 1 < body.getSelectItems().size()) {
        SelectItem selex = body.getSelectItems().get(i - 1);
        if (selex instanceof SelectExpressionItem
            && ((SelectExpressionItem) selex).getAlias() == null)
          // DB2 numbers unnamed expression columns (label "1" for count(x))
          return ((SelectExpressionItem) selex).getExpression().toString();
      }
      return label;
    }
  }

  /**
   * table name implementation for jtds and oracle
   */
  public static class PostgresTableName extends AbstractTableName {

    public PostgresTableName(String query) throws SQLException {
      super(query);
    }

    @Override
    public String getColumnLabel(ResultSetMetaData meta, int i) throws SQLException {
      String label = meta.getColumnLabel(i);
      if (body != null && i - 1 < body.getSelectItems().size()) {
        SelectItem selex = body.getSelectItems().get(i - 1);
        if (selex instanceof SelectExpressionItem)
          if (((SelectExpressionItem) selex).getExpression() instanceof Function) {
            Function f = (Function) ((SelectExpressionItem) selex).getExpression();
            if (f.getName().toLowerCase().equals(label))
              // postgres returns label "min" for min(x)
              return f.toString();
          }
      }
      return label;
    }

    @Override
    public String getColumnName(ResultSetMetaData meta, int column) throws SQLException {
      if (meta instanceof PgResultSetMetaData)
        return ((PgResultSetMetaData) meta).getBaseColumnName(column);
      else
        return super.getColumnName(meta, column);
    }
  }

  /**
   * table name implementation for jtds and oracle
   */
  public static class JTDSTableName extends AbstractTableName {

    public JTDSTableName(String query) throws SQLException {
      super(query);
    }

    /**
     * lookup the table name in the parsed query. note that this requires all selects to be written
     * as table.column, also no select * is allowed
     */
    @Override
    public String getTableName(ResultSetMetaData meta, int i) throws SQLException {
      String tablename = meta.getTableName(i);
      if ("".equals(tablename))
        if (body != null && i - 1 < body.getSelectItems().size()) {
          SelectItem selex = body.getSelectItems().get(i - 1);
          if (selex instanceof SelectExpressionItem)
            if (((SelectExpressionItem) selex).getExpression() instanceof Function)
              return tablename;
          String sel = "" + selex;
          if (sel.split("\\.").length == 2)
            tablename = SQLDatabase.s(sel.split("\\.")[0]);
          else
            tablename = SQLDatabase.s(((Table) body.getFromItem()).getName());
        }
      return tablename;
    }

    @Override
    public String getColumnName(ResultSetMetaData meta, int column) throws SQLException {
      if (body != null && column - 1 < body.getSelectItems().size()) {
        SelectItem i = body.getSelectItems().get(column - 1);
        if (i instanceof SelectExpressionItem) {
          if (((SelectExpressionItem) i).getAlias() != null) {
            Expression e = ((SelectExpressionItem) i).getExpression();
            if (e instanceof Column) {
              return SQLDatabase.s(((Column) e).getColumnName());
            }
          }
        }
      }
      return super.getColumnName(meta, column);
    }

    @Override
    public String getColumnLabel(ResultSetMetaData meta, int column) throws SQLException {
      String res = super.getColumnLabel(meta, column);
      if (res == null || res.isEmpty())
        if (body != null && column - 1 < body.getSelectItems().size()) {
          SelectItem i = body.getSelectItems().get(column - 1);
          if (i instanceof SelectExpressionItem)
            return i.toString();
        }
      return res;
    }
  }
}
