package org.dashjoin.function;

import java.util.Arrays;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Credentials.urls: which URLs a credential is sent to automatically
 */
public class CredentialsUrlTest {

  static Credentials c(String... urls) {
    Credentials c = new Credentials();
    c.urls = Arrays.asList(urls);
    return c;
  }

  static boolean matches(Credentials c, String url) {
    return c.match(url) >= 0;
  }

  @Test
  public void testHost() {
    Credentials c = c("https://api.example.com");
    Assertions.assertTrue(matches(c, "https://api.example.com"));
    Assertions.assertTrue(matches(c, "https://api.example.com/v1/x?y=1"));
    Assertions.assertTrue(matches(c, "https://API.Example.com/x"));
    Assertions.assertTrue(matches(c, "https://api.example.com:443/x"));
    Assertions.assertFalse(matches(c, "http://api.example.com/x"));
    Assertions.assertFalse(matches(c, "https://api.example.com:8443/x"));
    Assertions.assertFalse(matches(c, "https://api.example.com.evil.org/x"));
    Assertions.assertFalse(matches(c, "https://evilapi.example.com/x"));
    Assertions.assertFalse(matches(c, "https://other.example.com/x"));
  }

  @Test
  public void testPath() {
    Credentials c = c("https://api.example.com/v1/");
    Assertions.assertTrue(matches(c, "https://api.example.com/v1"));
    Assertions.assertTrue(matches(c, "https://api.example.com/v1/x"));
    Assertions.assertFalse(matches(c, "https://api.example.com/v12/x"));
    Assertions.assertFalse(matches(c, "https://api.example.com/v2/x"));
    Assertions.assertFalse(matches(c, "https://api.example.com/"));
  }

  @Test
  public void testWildcard() {
    Credentials c = c("https://*.sharepoint.com");
    Assertions.assertTrue(matches(c, "https://dashjoin.sharepoint.com/sites/x/a.xlsx"));
    Assertions.assertTrue(matches(c, "https://dashjoin-my.sharepoint.com/personal/a.docx"));
    Assertions.assertFalse(matches(c, "https://sharepoint.com/a"));
    Assertions.assertFalse(matches(c, "https://evilsharepoint.com/a"));
    Assertions.assertFalse(matches(c, "https://dashjoin.sharepoint.com.evil.org/a"));
  }

  @Test
  public void testNoMatch() {
    Assertions.assertFalse(matches(new Credentials(), "https://api.example.com"));
    Assertions.assertFalse(matches(c("https://api.example.com"), null));
    Assertions.assertFalse(matches(c("https://api.example.com"), "file:upload/a.json"));
    Assertions.assertFalse(matches(c("file:upload"), "file:upload/a.json"));
    Assertions.assertFalse(matches(c("not a url"), "https://api.example.com"));
    Assertions.assertFalse(matches(c((String) null), "https://api.example.com"));
  }

  @Test
  public void testSpecificity() {
    Credentials wildcard = c("https://*.example.com/v1");
    Credentials host = c("https://api.example.com");
    Credentials path = c("https://api.example.com/v1");
    String url = "https://api.example.com/v1/x";
    Assertions.assertTrue(host.match(url) > wildcard.match(url));
    Assertions.assertTrue(path.match(url) > host.match(url));
    Assertions.assertEquals(path.match(url), c("https://x.org", "https://api.example.com/v1").match(url));
  }
}
