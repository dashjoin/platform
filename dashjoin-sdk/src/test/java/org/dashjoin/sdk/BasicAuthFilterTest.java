package org.dashjoin.sdk;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class BasicAuthFilterTest {

  BasicAuthFilter filter(String username, String password) {
    BasicAuthFilter filter = new BasicAuthFilter();
    filter.username = Optional.ofNullable(username);
    filter.password = Optional.ofNullable(password);
    return filter;
  }

  String basic(String s) {
    return "Basic " + Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  public void testNotConfigured() {
    BasicAuthFilter filter = filter(null, null);
    filter.checkConfig();
    Assertions.assertTrue(filter.allowed(null));
    Assertions.assertTrue(filter.allowed(basic("any:thing")));
  }

  @Test
  public void testConfigured() {
    BasicAuthFilter filter = filter("user", "p\u00e4ss:word");
    filter.checkConfig();
    Assertions.assertTrue(filter.allowed(basic("user:p\u00e4ss:word")));
    Assertions.assertTrue(filter.allowed(basic("user:p\u00e4ss:word").replace("Basic", "basic")));
    for (String header : new String[] {null, "", "Basic", "Basic ", "Basic %%%", "Bearer abc",
        basic("user:wrong"), basic("other:p\u00e4ss:word"), basic("user"), basic(":")})
      Assertions.assertFalse(filter.allowed(header), header);
  }

  @Test
  public void testIncomplete() {
    for (BasicAuthFilter filter : new BasicAuthFilter[] {filter("user", null),
        filter(null, "password")}) {
      Assertions.assertThrows(IllegalStateException.class, () -> filter.checkConfig());
      Assertions.assertFalse(filter.allowed(null));
      Assertions.assertFalse(filter.allowed(basic("user:")));
    }
  }
}
