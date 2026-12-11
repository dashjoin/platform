package org.dashjoin.model;

import java.util.Collection;
import java.util.Map;
import java.util.regex.Pattern;
import org.dashjoin.util.Template;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * a condition on a column other than equality (equality is expressed by the "arguments" of
 * Database.all): the table filters of the UI, e.g. "Ber*" (LIKE), "> 5" (GREATER).
 *
 * LIKE ignores case; its value uses * (any characters) and ? (one character) as wildcards, all
 * other characters match themselves. IN: the value is a list. A filter never matches null.
 *
 * label: a LIKE on a key column matches what the column shows - the record's dj-label (the first
 * key column of a table with a dj-label), or the referenced record's dj-label (a foreign key).
 * Data.all resolves it: labelTemplate (own label), refTable / refColumn (a foreign key whose
 * table the database can join), or an IN with the matching keys; without a dj-label it is a plain
 * LIKE on the key.
 */
public class ColumnFilter {

  public enum Op {
    LIKE, NOT_EQUALS, GREATER, GREATER_EQUAL, SMALLER, SMALLER_EQUAL, IN
  }

  public String column;
  public Op op;
  public Object value;

  /** LIKE: match the label the column shows (see above) */
  public boolean label;

  /**
   * the label is this column of the labelled table, when that table has no dj-label (the UI's
   * "label-columns" setting); ignored unless it is a column of that table
   */
  public String labelColumn;

  /** resolved label: the table's dj-label, filled from the row */
  @JsonIgnore
  public String labelTemplate;

  /** resolved label of a foreign key: the referenced table (same database) */
  @JsonIgnore
  public Table refTable;

  /** resolved label of a foreign key: the referenced column */
  @JsonIgnore
  public String refColumn;

  public ColumnFilter() {}

  public ColumnFilter(String column, Op op, Object value) {
    this.column = column;
    this.op = op;
    this.value = value;
  }

  private transient Pattern pattern;

  static final ObjectMapper om = new ObjectMapper();

  /**
   * the LIKE value as an SQL pattern with escape character '!' (use with ESCAPE '!')
   */
  public static String sqlPattern(String wildcard) {
    StringBuilder b = new StringBuilder();
    for (char c : wildcard.toCharArray())
      switch (c) {
        case '!':
        case '%':
        case '_':
          b.append('!').append(c);
          break;
        case '*':
          b.append('%');
          break;
        case '?':
          b.append('_');
          break;
        default:
          b.append(c);
      }
    return b.toString();
  }

  /**
   * the LIKE value as a (case-insensitive) regular expression matching the whole text
   */
  public static Pattern regex(String wildcard) {
    StringBuilder b = new StringBuilder();
    StringBuilder lit = new StringBuilder();
    for (char c : wildcard.toCharArray())
      if (c == '*' || c == '?') {
        if (lit.length() > 0)
          b.append(Pattern.quote(lit.toString()));
        lit.setLength(0);
        b.append(c == '*' ? ".*" : ".");
      } else
        lit.append(c);
    if (lit.length() > 0)
      b.append(Pattern.quote(lit.toString()));
    return Pattern.compile(b.toString(),
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL);
  }

  static String text(Object o) {
    if (o instanceof Map || o instanceof Collection)
      try {
        return om.writeValueAsString(o);
      } catch (Exception e) {
        return o.toString();
      }
    return o.toString();
  }

  /**
   * numbers compare as numbers, values of the same comparable type by their order, everything else
   * as text
   */
  @SuppressWarnings({"unchecked", "rawtypes"})
  static int compare(Object a, Object b) {
    if (a instanceof Number && b instanceof Number)
      return Double.compare(((Number) a).doubleValue(), ((Number) b).doubleValue());
    if (a instanceof Number && b instanceof String)
      try {
        return Double.compare(((Number) a).doubleValue(), Double.parseDouble((String) b));
      } catch (NumberFormatException e) {
        // compare as text
      }
    if (a instanceof Comparable && b != null && a.getClass().isInstance(b))
      return ((Comparable) a).compareTo(b);
    return text(a).compareTo(text(b));
  }

  /**
   * does a row match (used by databases that cannot filter themselves); a label filter needs
   * labelTemplate here (Data.all turns foreign key labels into IN)
   */
  public boolean matchesRow(Map<String, Object> row) {
    if (label && labelTemplate != null) {
      if (row.get(column) == null)
        return false;
      return matches(Template.replace(labelTemplate, row));
    }
    return matches(row.get(column));
  }

  /**
   * does a value match
   */
  public boolean matches(Object v) {
    if (v == null || value == null)
      return false;
    switch (op) {
      case IN:
        if (value instanceof Collection) {
          for (Object i : (Collection<?>) value)
            if (i != null && compare(v, i) == 0)
              return true;
          return false;
        }
        return compare(v, value) == 0;
      case LIKE:
        if (pattern == null)
          pattern = regex(value.toString());
        if (v instanceof Collection) {
          for (Object i : (Collection<?>) v)
            if (i != null && pattern.matcher(text(i)).matches())
              return true;
          return false;
        }
        return pattern.matcher(text(v)).matches();
      case NOT_EQUALS:
        return compare(v, value) != 0;
      case GREATER:
        return compare(v, value) > 0;
      case GREATER_EQUAL:
        return compare(v, value) >= 0;
      case SMALLER:
        return compare(v, value) < 0;
      case SMALLER_EQUAL:
        return compare(v, value) <= 0;
      default:
        return false;
    }
  }

  @Override
  public String toString() {
    return column + " " + op + " " + value;
  }
}
