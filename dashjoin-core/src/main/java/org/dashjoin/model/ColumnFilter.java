package org.dashjoin.model;

import java.util.Collection;
import java.util.Map;
import java.util.regex.Pattern;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * a condition on a column other than equality (equality is expressed by the "arguments" of
 * Database.all): the table filters of the UI, e.g. "Ber*" (LIKE), "> 5" (GREATER).
 *
 * LIKE ignores case; its value uses * (any characters) and ? (one character) as wildcards, all
 * other characters match themselves. A filter never matches null.
 */
public class ColumnFilter {

  public enum Op {
    LIKE, NOT_EQUALS, GREATER, GREATER_EQUAL, SMALLER, SMALLER_EQUAL
  }

  public String column;
  public Op op;
  public Object value;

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
   * does the value of a row match (used by databases that cannot filter themselves)
   */
  public boolean matches(Object v) {
    if (v == null || value == null)
      return false;
    switch (op) {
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
