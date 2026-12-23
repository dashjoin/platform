package org.dashjoin.service.rdf4j;

import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.dashjoin.model.Property;
import org.dashjoin.model.QueryMeta;
import org.dashjoin.model.Table;
import org.dashjoin.util.MapUtil;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.repository.Repository;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.sail.SailRepository;
import org.eclipse.rdf4j.repository.sparql.SPARQLRepository;
import org.eclipse.rdf4j.sail.memory.MemoryStore;
import org.eclipse.rdf4j.sail.nativerdf.NativeStore;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.sun.net.httpserver.HttpServer;

/**
 * special queries that write into a named graph (context)
 */
public class ContextTest {

  static final String EX = "http://ex.org/";

  @TempDir
  Path dir;

  @Test
  public void testMemory() throws Exception {
    Repository repo = new SailRepository(new MemoryStore());
    test(repo, repo);
  }

  @Test
  public void testNative() throws Exception {
    Repository repo = new SailRepository(new NativeStore(new File(dir.toFile(), "db")));
    test(repo, repo);
  }

  /**
   * SPARQL endpoint: the transaction must arrive as a single update
   */
  @Test
  public void testSparql() throws Exception {
    SailRepository repo = new SailRepository(new MemoryStore());
    int[] updates = new int[1];
    HttpServer server =
        HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/sparql", x -> {
      try (x; RepositoryConnection con = repo.getConnection()) {
        String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        for (String p : body.split("&"))
          if (p.startsWith("update=")) {
            updates[0]++;
            con.prepareUpdate(URLDecoder.decode(p.substring(7), StandardCharsets.UTF_8)).execute();
          }
        x.sendResponseHeaders(204, -1);
      }
    });
    server.start();
    try {
      test(new SPARQLRepository(
          "http://localhost:" + server.getAddress().getPort() + "/sparql"), repo);
      // one per successful call, none for the errors
      Assertions.assertEquals(6, updates[0]);
    } finally {
      server.stop(0);
    }
  }

  /**
   * @param repo used by the driver
   * @param store used to check the contents
   */
  void test(Repository repo, Repository store) throws Exception {
    store.init();
    repo.init();
    RDF4J db = new RDF4J() {
      @Override
      RepositoryConnection getConnection() throws RepositoryException {
        return repo.getConnection();
      }
    };
    db.tables = Map.of(EX + "Person", person());
    try {
      try (RepositoryConnection con = store.getConnection()) {
        con.add(db.iri(EX + "anna"), db.iri(EX + "salary"), db.vf.createLiteral(1));
      }
      Assertions.assertEquals(2,
          run(db, "replaceContext", "urn:a", row("anna", 5000), row("bob", 1)));
      Assertions.assertEquals(1, run(db, "replaceContext", "urn:b", row("anna", 7)));

      // anna changes, bob is gone, the statements in the other contexts are kept
      Assertions.assertEquals(1, run(db, "replaceContext", "urn:a", row("anna", 5500)));
      Assertions.assertEquals(Set.of("null anna 1", "urn:a anna 5500", "urn:b anna 7"),
          salaries(store));

      // next chunk
      Assertions.assertEquals(1, run(db, "addToContext", "urn:a", row("carl", 3)));
      Set<String> expected =
          Set.of("null anna 1", "urn:a anna 5500", "urn:a carl 3", "urn:b anna 7");
      Assertions.assertEquals(expected, salaries(store));

      // nothing is changed in case of an error
      for (String query : new String[] {"replaceContext", "addToContext"}) {
        for (Object bad : new Object[] {row("anna", "x"), MapUtil.of(), "x"})
          Assertions.assertThrows(IllegalArgumentException.class,
              () -> run(db, query, "urn:a", row("dora", 1), bad));
        Assertions.assertThrows(IllegalArgumentException.class, () -> run(db, query, null));
        Assertions.assertThrows(IllegalArgumentException.class,
            () -> db.query(QueryMeta.ofQuery(query), MapUtil.of("context", "urn:a")));
        Assertions.assertThrows(IllegalArgumentException.class, () -> db.query(
            QueryMeta.ofQuery(query),
            MapUtil.of("context", "urn:a", "data", MapUtil.of("x", List.of()))));
        Assertions.assertEquals(expected, salaries(store));
      }

      // no data: the context is empty. A single record is not a list in JSONata
      Assertions.assertEquals(0, ((Map<?, ?>) db.query(QueryMeta.ofQuery("replaceContext"),
          MapUtil.of("context", "urn:a", "data", MapUtil.of())).get(0)).get("records"));
      Assertions.assertEquals(Set.of("null anna 1", "urn:b anna 7"), salaries(store));
      db.query(QueryMeta.ofQuery("addToContext"), MapUtil.of("context", "urn:b", "data",
          MapUtil.of(EX + "Person", row("bob", 2))));
      Assertions.assertEquals(Set.of("null anna 1", "urn:b anna 7", "urn:b bob 2"),
          salaries(store));
    } finally {
      repo.shutDown();
      store.shutDown();
    }
  }

  static Table person() {
    Table t = Table.ofName(EX + "Person");
    Property id = new Property();
    id.name = "ID";
    id.pkpos = 0;
    id.type = "string";
    Property salary = new Property();
    salary.name = EX + "salary";
    salary.type = "integer";
    salary.dbType = "integer";
    t.properties = MapUtil.of("ID", id, salary.name, salary);
    return t;
  }

  static Map<String, Object> row(String id, Object salary) {
    return MapUtil.of("ID", EX + id, EX + "salary", salary);
  }

  static Object run(RDF4J db, String query, String context, Object... rows) throws Exception {
    return db.query(QueryMeta.ofQuery(query), MapUtil.of("context", context, "data",
        MapUtil.of(EX + "Person", Arrays.asList(rows)))).get(0).get("records");
  }

  static Set<String> salaries(Repository store) {
    Set<String> res = new TreeSet<>();
    try (RepositoryConnection con = store.getConnection()) {
      for (Statement s : con.getStatements(null, con.getValueFactory().createIRI(EX + "salary"),
          null))
        res.add(s.getContext() + " " + s.getSubject().stringValue().substring(EX.length()) + " "
            + s.getObject().stringValue());
    }
    return res;
  }
}
