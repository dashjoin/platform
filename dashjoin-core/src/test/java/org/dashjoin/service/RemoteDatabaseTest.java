package org.dashjoin.service;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.dashjoin.model.Table;
import org.dashjoin.service.Data.Choice;
import org.dashjoin.util.MapUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import com.sun.net.httpserver.HttpServer;

/**
 * tests the client against a server that answers like the SDK's DatabaseService
 */
public class RemoteDatabaseTest {

  HttpServer server;
  RemoteDatabase db;
  List<String> calls = new ArrayList<>();
  String authorization;
  boolean schema = true;
  boolean oldSdk;
  String query;

  @BeforeEach
  public void start() throws Exception {
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext("/database/", ex -> {
      ex.getRequestBody().readAllBytes();
      authorization = ex.getRequestHeaders().getFirst("Authorization");
      String method = ex.getRequestURI().getPath().split("/")[2];
      calls.add(method);
      int status = 200;
      String body = "";
      if (method.equals("setSchema"))
        schema = true;
      else if (!schema)
        status = 572;
      else if (method.equals("all"))
        body = "[{\"ID\": 1}]";
      else if (method.equals("keys") && oldSdk)
        status = 404;
      else if (method.equals("keys")) {
        query = ex.getRequestURI().getRawQuery();
        body = "[{\"value\": 1, \"name\": \"One\"}]";
      }
      else if (method.equals("update") || method.equals("delete"))
        body = "true";
      if (status == 200 && body.isEmpty())
        // void methods and null results
        ex.sendResponseHeaders(204, -1);
      else {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, b.length == 0 ? -1 : b.length);
        ex.getResponseBody().write(b);
      }
      ex.close();
    });
    server.start();
    db = new RemoteDatabase() {
      @Override
      public String password() {
        return "secret";
      }
    };
    db.ID = "dj/remote";
    db.name = "remote";
    db.url = "http://localhost:" + server.getAddress().getPort() + "/database";
  }

  @AfterEach
  public void stop() {
    server.stop(0);
  }

  @Test
  public void testMissingRecord() throws Exception {
    Assertions.assertNull(db.read(Table.ofName("T"), MapUtil.of("ID", 1)));
  }

  @Test
  public void testUpdateDelete() throws Exception {
    Assertions.assertTrue(db.update(Table.ofName("T"), MapUtil.of("ID", 1), MapUtil.of("x", 1)));
    Assertions.assertTrue(db.delete(Table.ofName("T"), MapUtil.of("ID", 1)));
  }

  @Test
  public void testSetSchemaAfterRestart() throws Exception {
    schema = false;
    db.tables = Map.of();
    Config config = Mockito.mock(Config.class);
    Mockito.when(config.getDatabase("dj/remote")).thenReturn(db);
    Services services = Mockito.mock(Services.class);
    Mockito.when(services.getConfig()).thenReturn(config);
    db.init(services);
    Assertions.assertEquals(1, db.all(Table.ofName("T"), 0, 10, null, false, null).size());
    Assertions.assertEquals(List.of("all", "setSchema", "all"), calls);
  }

  @Test
  public void testKeys() throws Exception {
    List<Choice> keys = db.keys(Table.ofName("T"), "a&b", 10, null);
    Assertions.assertEquals(1, keys.size());
    Assertions.assertEquals(1, keys.get(0).value);
    Assertions.assertEquals("One", keys.get(0).name);
    Assertions.assertEquals("limit=10&prefix=a%26b", query);
    Assertions.assertEquals(List.of("keys"), calls);
  }

  @Test
  public void testKeysOldSdk() throws Exception {
    oldSdk = true;
    List<Choice> keys = db.keys(Table.ofName("T"), "1", 10, null);
    Assertions.assertEquals(1, keys.get(0).value);
    Assertions.assertEquals(List.of("keys", "all"), calls);
  }

  @Test
  public void testPassword() throws Exception {
    db.username = "user";
    db.all(Table.ofName("T"), 0, 10, null, false, null);
    Assertions.assertEquals("Basic " + Base64.getEncoder().encodeToString("user:secret".getBytes()),
        authorization);
  }
}
