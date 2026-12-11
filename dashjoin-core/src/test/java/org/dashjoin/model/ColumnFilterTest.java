package org.dashjoin.model;

import java.math.BigDecimal;
import java.util.List;
import org.dashjoin.model.ColumnFilter.Op;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class ColumnFilterTest {

  static boolean m(Op op, Object filter, Object value) {
    return new ColumnFilter("c", op, filter).matches(value);
  }

  @Test
  public void testLike() {
    Assertions.assertTrue(m(Op.LIKE, "ber*", "Berlin"));
    Assertions.assertTrue(m(Op.LIKE, "*RLI*", "Berlin"));
    Assertions.assertTrue(m(Op.LIKE, "B?rlin", "Berlin"));
    Assertions.assertFalse(m(Op.LIKE, "erl", "Berlin"));
    Assertions.assertFalse(m(Op.LIKE, "B.rlin", "Berlin"));
    Assertions.assertTrue(m(Op.LIKE, "*(x)*", "a (x) b"));
    Assertions.assertTrue(m(Op.LIKE, "19*", 1996));
    Assertions.assertTrue(m(Op.LIKE, "adm*", List.of("sales", "admin")));
    Assertions.assertFalse(m(Op.LIKE, "*", null));
  }

  @Test
  public void testSqlPattern() {
    Assertions.assertEquals("Ber%", ColumnFilter.sqlPattern("Ber*"));
    Assertions.assertEquals("!%_!_!!", ColumnFilter.sqlPattern("%?_!"));
  }

  @Test
  public void testCompare() {
    Assertions.assertTrue(m(Op.GREATER, 5, new BigDecimal("10.5")));
    Assertions.assertTrue(m(Op.GREATER, "5", 10));
    Assertions.assertFalse(m(Op.GREATER, 10, 10));
    Assertions.assertTrue(m(Op.GREATER_EQUAL, 10, 10L));
    Assertions.assertTrue(m(Op.SMALLER, "1998-05-01", "1997-12-31"));
    Assertions.assertTrue(m(Op.SMALLER_EQUAL, "b", "b"));
    Assertions.assertTrue(m(Op.NOT_EQUALS, "USA", "Germany"));
    Assertions.assertFalse(m(Op.NOT_EQUALS, "USA", null));
  }
}
