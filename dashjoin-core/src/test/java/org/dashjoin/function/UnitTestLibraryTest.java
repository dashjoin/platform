package org.dashjoin.function;

import static org.dashjoin.util.MapUtil.of;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.dashjoin.expression.ExpressionService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.SecurityContext;

/**
 * the built-in unit-test library (model/dj-library/unit-test.json)
 */
@QuarkusTest
public class UnitTestLibraryTest {

  @Inject
  ExpressionService s;

  SecurityContext sc = Mockito.mock(SecurityContext.class);

  String library() throws Exception {
    try (InputStream in = getClass().getResourceAsStream("/model/dj-library/unit-test.json")) {
      return (String) new ObjectMapper().readValue(in, Map.class).get("expression");
    }
  }

  Map<String, Object> lib(String expression, Object... tests) {
    return of("ID", "add", "expression", expression, "tests", Arrays.asList(tests));
  }

  Map<String, Object> test(String description, List<Object> parameters, Object expected) {
    return expected == null ? of("description", description, "parameters", parameters)
        : of("description", description, "parameters", parameters, "expected", expected);
  }

  Object run(Map<String, Object> lib) throws Exception {
    return s.resolve(sc, "$eval(lib)(value)", of("lib", library(), "value", lib));
  }

  @Test
  public void testPass() throws Exception {
    Map<String, Object> lib = lib("function($a, $b){$a + $b}",
        test("basic", Arrays.asList(1, 2), 3), test("negative", Arrays.asList(-1, -2), -3));
    Assertions.assertEquals("[{id=add, test=basic, ok=true}, {id=add, test=negative, ok=true}]",
        "" + run(lib));
  }

  @SuppressWarnings("unchecked")
  @Test
  public void testFailures() throws Exception {
    Map<String, Object> lib = lib("function($a, $b){$b = 0 ? $error('div by zero') : $a / $b}",
        test("ok", Arrays.asList(6, 3), 2), test("wrong", Arrays.asList(6, 2), 2),
        test("error", Arrays.asList(1, 0), 1), test("undefined", Arrays.asList("undefined", 1), null));
    List<Map<String, Object>> res = (List<Map<String, Object>>) run(lib);
    Assertions.assertEquals(4, res.size());

    Assertions.assertEquals(true, res.get(0).get("ok"));

    Assertions.assertEquals(false, res.get(1).get("ok"));
    Assertions.assertEquals("wrong", res.get(1).get("test"));
    Assertions.assertEquals(3, ((Number) res.get(1).get("actual")).intValue());
    Assertions.assertEquals(2, ((Number) res.get(1).get("expected")).intValue());

    // a runtime error becomes a result, the remaining tests still run
    Assertions.assertEquals(false, res.get(2).get("ok"));
    Assertions.assertTrue(("" + res.get(2).get("error")).contains("div by zero"),
        "" + res.get(2));

    // undefined result and no expected value
    Assertions.assertEquals(true, res.get(3).get("ok"), "" + res.get(3));
  }

  @Test
  public void testNoTests() throws Exception {
    Assertions.assertEquals("[]", "" + run(of("ID", "x", "expression", "function(){1}")));
  }

  /**
   * "tests": [] is stored as null on create (MapUtil.clean), neither runs a test (#788)
   */
  @Test
  public void testEmptyAndNullTests() throws Exception {
    Assertions.assertEquals("[]", "" + run(lib("function($a){ {'x': 1} }")));
    Assertions.assertEquals("[]",
        "" + run(of("ID", "x", "expression", "function($a){ {'x': 1} }", "tests", null)));
  }

  /**
   * the failure messages DjLint reports, also used by the Run Test Suite buttons
   */
  @Test
  public void testFailureMessages() throws Exception {
    Map<String, Object> lib = lib("function($a, $b){$a + $b}",
        test("basic", Arrays.asList(1, 3), 3), test("ok", Arrays.asList(1, 2), 3),
        test("other", Arrays.asList(1, 1), 3));
    String expr = DjLint.UNIT_TEST_FAILURES.replace("$eval($use('unit-test'))($)",
        "$eval(lib)(value)");
    Assertions.assertEquals("[add.basic: was 4 expected 3, add.other: was 2 expected 3]",
        "" + s.resolve(sc, expr, of("lib", library(), "value", lib)));
  }
}
