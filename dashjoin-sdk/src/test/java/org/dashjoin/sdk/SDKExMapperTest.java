package org.dashjoin.sdk;

import java.util.Arrays;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;

public class SDKExMapperTest {

  @Test
  public void testMessage() {
    Response res = new SDKExMapper().toResponse(new IllegalArgumentException("Not a number: x"));
    Assertions.assertEquals(500, res.getStatus());
    Assertions.assertEquals("Not a number: x", res.getEntity());
  }

  /**
   * the platform relies on this status to send the schema again
   */
  @Test
  public void testStatus() {
    Assertions.assertEquals(572, new SDKExMapper()
        .toResponse(new WebApplicationException("Schema not set", 572)).getStatus());
  }

  /**
   * Quarkus only registers the provider if the class itself declares the interface
   */
  @Test
  public void testDeclaresInterface() {
    Assertions.assertTrue(
        Arrays.asList(SDKExMapper.class.getInterfaces()).contains(ExceptionMapper.class));
  }
}
