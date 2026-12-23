package org.dashjoin.sdk;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import java.util.logging.Logger;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import io.quarkus.runtime.StartupEvent;

/**
 * optional HTTP basic authentication for the database and function services. The platform sends the
 * username and password that are configured for RemoteDatabase and RestJson
 */
@Provider
@ApplicationScoped
public class BasicAuthFilter implements ContainerRequestFilter {

  private static final Logger log = Logger.getLogger(BasicAuthFilter.class.getName());

  /**
   * not called dashjoin.database.username, since these are the credentials the driver uses to log
   * into its database
   */
  @ConfigProperty(name = "dashjoin.sdk.username")
  Optional<String> username = Optional.empty();

  @ConfigProperty(name = "dashjoin.sdk.password")
  Optional<String> password = Optional.empty();

  void onStart(@Observes StartupEvent event) {
    checkConfig();
  }

  /**
   * refuse to start if only one of the settings is present, since the service would be unprotected
   */
  void checkConfig() {
    if (username.isPresent() != password.isPresent())
      throw new IllegalStateException(
          "dashjoin.sdk.username and dashjoin.sdk.password must be set together");
    if (username.isEmpty())
      log.warning("This service can be used without a password. "
          + "Set dashjoin.sdk.username and dashjoin.sdk.password to protect it");
  }

  @Override
  public void filter(ContainerRequestContext request) {
    if (!allowed(request.getHeaderString(HttpHeaders.AUTHORIZATION)))
      request.abortWith(Response.status(Response.Status.UNAUTHORIZED)
          .header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"Dashjoin\", charset=\"UTF-8\"")
          .build());
  }

  /**
   * checks the value of the authorization header
   */
  boolean allowed(String header) {
    if (username.isEmpty() && password.isEmpty())
      return true;
    if (username.isEmpty() || password.isEmpty())
      return false;
    if (header == null || !header.regionMatches(true, 0, "Basic ", 0, 6))
      return false;
    try {
      byte[] actual = Base64.getDecoder().decode(header.substring(6).trim());
      byte[] expected = (username.get() + ":" + password.get()).getBytes(StandardCharsets.UTF_8);
      // constant time comparison
      return MessageDigest.isEqual(expected, actual);
    } catch (IllegalArgumentException invalidBase64) {
      return false;
    }
  }
}
