package org.dashjoin.service.rdf4j;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.dashjoin.model.Property;
import org.dashjoin.model.Table;
import org.dashjoin.util.MapUtil;
import org.eclipse.rdf4j.query.GraphQuery;
import org.eclipse.rdf4j.query.Query;
import org.eclipse.rdf4j.query.TupleQuery;
import org.eclipse.rdf4j.query.resultio.sparqljson.SPARQLResultsJSONWriter;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.sail.SailRepository;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.eclipse.rdf4j.sail.memory.MemoryStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * mode "client" against a minimal SPARQL endpoint with data that contains blank nodes
 */
public class SparqlClientTest {

  SailRepository repo;

  HttpServer server;

  boolean failSampling;

  @BeforeEach
  public void start() throws Exception {
    repo = new SailRepository(new MemoryStore());
    try (RepositoryConnection con = repo.getConnection();
        InputStream in = getClass().getResourceAsStream("/data/bnodes.ttl")) {
      con.add(in, "", RDFFormat.TURTLE);
    }
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/sparql", this::handle);
    server.start();
  }

  @AfterEach
  public void stop() {
    server.stop(0);
    repo.shutDown();
  }

  void handle(HttpExchange x) {
    try (x; RepositoryConnection con = repo.getConnection()) {
      String params = x.getRequestURI().getRawQuery() + "&"
          + new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      String text = null;
      for (String p : params.split("&"))
        if (p.startsWith("query="))
          text = URLDecoder.decode(p.substring("query=".length()), StandardCharsets.UTF_8);
      if (failSampling && text.contains("limit " + RDF4J.SAMPLE_SIZE)) {
        x.sendResponseHeaders(500, -1);
        return;
      }
      Query query = con.prepareQuery(text);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      if (query instanceof TupleQuery) {
        x.getResponseHeaders().add("Content-Type", "application/sparql-results+json");
        ((TupleQuery) query).evaluate(new SPARQLResultsJSONWriter(out));
      } else {
        x.getResponseHeaders().add("Content-Type", "application/n-triples");
        ((GraphQuery) query).evaluate(Rio.createWriter(RDFFormat.NTRIPLES, out));
      }
      x.sendResponseHeaders(200, out.size());
      x.getResponseBody().write(out.toByteArray());
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  @Test
  public void testSamplingFails() throws Exception {
    failSampling = true;
    try (RepositoryConnection con = repo.getConnection();
        InputStream in = getClass().getResourceAsStream("/data/onto.ttl")) {
      con.add(in, "", RDFFormat.TURTLE);
    }
    RDF4J db = new RDF4J();
    db.ID = "dj/meta";
    db.mode = "client";
    db.endpoint = "http://localhost:" + server.getAddress().getPort() + "/sparql";
    try {
      // the ontology is used
      Map<String, Table> tables = tables(db);
      Map<String, Property> book = tables.get("http://ex.org/Book").properties;
      Assertions.assertEquals("array", book.get("http://ex.org/year").type);
      Assertions.assertEquals("string", book.get("http://ex.org/isbn").type);
      Assertions.assertNull(book.get("http://ex.org/name"));
      Assertions.assertNull(tables.get("http://ex.org/Book").djLabel);

      // the hints complete it
      db.hints = List.of("/data/complete.ttl");
      tables = tables(db);
      book = tables.get("http://ex.org/Book").properties;
      Assertions.assertEquals("integer", book.get("http://ex.org/year").type);
      Assertions.assertEquals("string", book.get("http://ex.org/name").type);
      Assertions.assertEquals("${http://ex.org/name}", tables.get("http://ex.org/Book").djLabel);
    } finally {
      db.close();
    }
  }

  Map<String, Table> tables(RDF4J db) throws Exception {
    return new ObjectMapper().convertValue(db.connectAndCollectMetadata(),
        new TypeReference<Map<String, Table>>() {});
  }

  @Test
  public void testBlankNodes() throws Exception {
    RDF4J db = new RDF4J() {
      @Override
      RepositoryConnection getConnection() throws RepositoryException {
        return _cp.getConnection();
      }
    };
    db.ID = "dj/meta";
    db.mode = "client";
    db.endpoint = "http://localhost:" + server.getAddress().getPort() + "/sparql";
    db.tables = new ObjectMapper().convertValue(db.connectAndCollectMetadata(),
        new TypeReference<Map<String, Table>>() {});
    try {
      // the only record is a blank node: the columns are detected
      Table address = db.tables.get("http://ex.org/Address");
      Assertions.assertEquals("string", address.properties.get("http://ex.org/city").type);
      List<Map<String, Object>> all = db.all(address, null, null, null, false, null);
      Assertions.assertEquals(List.of(MapUtil.of("http://ex.org/city", "Berlin")), all);

      // links to a blank node are omitted: the record they point to cannot be opened
      Table person = db.tables.get("http://ex.org/Person");
      Map<String, Object> joe = MapUtil.of("ID", "http://ex.org/1", "http://ex.org/name", "Joe",
          "http://ex.org/knows", List.of("http://ex.org/2"));
      Assertions.assertEquals(joe, db.read(person, MapUtil.of("ID", "http://ex.org/1")));
      Assertions.assertEquals(List.of(joe), db.all(person, null, null, null, false, null));

      // lookup: blank nodes have no key
      Assertions.assertEquals("http://ex.org/1", db.keys(person, "org/1", 10, null).get(0).value);
      Assertions.assertEquals(0, db.keys(address, null, 10, null).size());
    } finally {
      db.close();
    }
  }
}
