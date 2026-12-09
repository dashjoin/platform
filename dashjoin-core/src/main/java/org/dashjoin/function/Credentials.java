package org.dashjoin.function;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * allows storing credentials for OpenJson etc.
 */
public class Credentials extends AbstractConfigurableFunction<Void, Void> {

  /**
   * optional HTTP basic authentication user name
   */
  public String username;

  /**
   * optional HTTP basic authentication password
   */
  public String password;

  public Boolean apiKey;

  /**
   * optional URL prefixes this credential is sent to automatically when the $open... and
   * $stream... functions load a URL, e.g. https://api.example.com/v1 or https://*.sharepoint.com.
   * A prefix matches http(s) URLs with the same scheme, host (*. matches any subdomain) and port
   * whose path starts with the prefix's path at a / boundary.
   */
  public List<String> urls;

  /**
   * how specifically urls match the URL: -1 if none does; otherwise larger for more specific
   * matches (an exact host beats a wildcard host, then a longer path wins)
   */
  public int match(String url) {
    if (urls == null || url == null)
      return -1;
    URL u;
    try {
      u = new URL(url);
    } catch (MalformedURLException e) {
      return -1;
    }
    int best = -1;
    for (String prefix : urls)
      if (prefix != null)
        best = Math.max(best, match(prefix.trim(), u));
    return best;
  }

  static int match(String prefix, URL u) {
    URL p;
    try {
      p = new URL(prefix);
    } catch (MalformedURLException e) {
      return -1;
    }
    String scheme = p.getProtocol().toLowerCase();
    if (!(scheme.equals("http") || scheme.equals("https"))
        || !scheme.equalsIgnoreCase(u.getProtocol()))
      return -1;

    String ph = p.getHost().toLowerCase();
    String uh = u.getHost().toLowerCase();
    boolean exact;
    if (ph.startsWith("*.")) {
      if (!uh.endsWith(ph.substring(1)))
        return -1;
      exact = false;
    } else if (ph.equals(uh))
      exact = true;
    else
      return -1;

    if (port(p) != port(u))
      return -1;

    String pp = p.getPath();
    if (pp.endsWith("/"))
      pp = pp.substring(0, pp.length() - 1);
    String up = u.getPath();
    if (!pp.isEmpty() && !up.equals(pp) && !up.startsWith(pp + "/"))
      return -1;

    return (exact ? 1_000_000 : 0) + pp.length();
  }

  static int port(URL u) {
    return u.getPort() == -1 ? u.getDefaultPort() : u.getPort();
  }

  /**
   * the value this credential contributes to an HTTP request: the API key if apiKey is set,
   * otherwise the value of the Authorization header. Requires init to have been called.
   */
  public String authorization() throws Exception {
    if (apiKey != null && apiKey)
      return password();
    return "Basic " + Base64.getEncoder()
        .encodeToString((username + ":" + password()).getBytes(StandardCharsets.UTF_8));
  }

  /**
   * the HTTP headers this credential contributes to a request. Requires init to have been called.
   */
  public Map<String, String> httpHeaders() throws Exception {
    if (apiKey != null && apiKey)
      return Map.of(username, password());
    return Map.of("Authorization", authorization());
  }

  @Override
  public Void run(Void arg) throws Exception {
    return null;
  }

  @Override
  public Class<Void> getArgumentClass() {
    return Void.class;
  }
}
