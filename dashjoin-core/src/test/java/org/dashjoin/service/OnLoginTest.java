package org.dashjoin.service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import com.dashjoin.jsonata.Functions;
import com.dashjoin.jsonata.Jsonata;
import com.dashjoin.jsonata.Jsonata.JFunction;
import com.dashjoin.jsonata.Jsonata.JFunctionCallable;

/**
 * the default on-login expression must only set firstlogin once (admins bypass the user table
 * trigger that strips it)
 */
public class OnLoginTest {

  @SuppressWarnings({"unchecked", "rawtypes"})
  List<Map<String, Object>> login(String email, String user, Map<String, Object> existing)
      throws Exception {
    Map<String, Object> cfg;
    try (InputStream in = getClass().getResourceAsStream("/model/dj-config/on-login.json")) {
      cfg = JSONDatabase.objectMapper.readValue(in, JSONDatabase.tr);
    }
    Jsonata expr = Jsonata.jsonata((String) cfg.get("string"));
    List<Map<String, Object>> upserts = new ArrayList<>();
    List<Object> reads = new ArrayList<>();
    expr.registerFunction("read", new JFunction(new JFunctionCallable() {
      @Override
      public Object call(Object input, List args) throws Throwable {
        reads.add(args.get(2));
        if (existing == null)
          throw new Exception("not found");
        return existing;
      }
    }, null));
    expr.registerFunction("upsert", new JFunction(new JFunctionCallable() {
      @Override
      public Object call(Object input, List args) throws Throwable {
        upserts.add((Map<String, Object>) args.get(2));
        return null;
      }
    }, null));
    expr.registerFunction("try", new JFunction(new JFunctionCallable() {
      @Override
      public Object call(Object input, List args) throws Throwable {
        try {
          return Functions.funcApply(args.get(0), Arrays.asList());
        } catch (Throwable ex) {
          return null;
        }
      }
    }, "<ff?>"));
    Map<String, Object> context = new HashMap<>();
    context.put("email", email);
    context.put("user", user);
    expr.evaluate(context);
    Assertions.assertEquals(1, reads.size());
    Assertions.assertEquals(upserts.get(0).get("ID"), reads.get(0));
    return upserts;
  }

  @Test
  public void firstLoginSetForNewUser() throws Exception {
    Map<String, Object> o = login("joe@example.org", "joe", null).get(0);
    Assertions.assertEquals("joe@example.org", o.get("ID"));
    Assertions.assertNotNull(o.get("firstlogin"));
    Assertions.assertNotNull(o.get("lastlogin"));
  }

  @Test
  public void firstLoginKeptForExistingUser() throws Exception {
    Map<String, Object> o =
        login("joe@example.org", "joe", Map.of("firstlogin", "2020-01-01")).get(0);
    Assertions.assertFalse(o.containsKey("firstlogin"));
    Assertions.assertNotNull(o.get("lastlogin"));
  }

  @Test
  public void adminKeepsFirstLogin() throws Exception {
    // admins bypass the user table's before-update trigger
    Map<String, Object> o =
        login("admin@localhost", "admin", Map.of("firstlogin", "2020-01-01")).get(0);
    Assertions.assertEquals("admin@localhost", o.get("ID"));
    Assertions.assertEquals("admin", o.get("name"));
    Assertions.assertFalse(o.containsKey("firstlogin"));
  }
}
