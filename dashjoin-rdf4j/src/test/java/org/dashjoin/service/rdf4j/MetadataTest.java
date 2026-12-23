package org.dashjoin.service.rdf4j;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.dashjoin.model.Table;
import org.dashjoin.service.Data.Choice;
import org.dashjoin.util.MapUtil;
import org.dashjoin.model.Property;
import org.dashjoin.model.QueryMeta;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

public class MetadataTest {

  private static final ObjectMapper om = new ObjectMapper();

  RDF4J db(List<String> datasets) throws Exception {
    return db(datasets, null);
  }

  RDF4J db(List<String> datasets, String language) throws Exception {
    return db(datasets, language, null);
  }

  RDF4J db(List<String> datasets, String language, List<String> namespaces) throws Exception {
    RDF4J db = new RDF4J() {
      @Override
      RepositoryConnection getConnection() throws RepositoryException {
        return _cp.getConnection();
      }
    };
    db.ID = "dj/meta";
    db.datasets = datasets;
    db.mode = "memory";
    db.language = language;
    db.namespaces = namespaces;
    db.tables =
        om.convertValue(db.connectAndCollectMetadata(), new TypeReference<Map<String, Table>>() {});
    return db;
  }

  @Test
  public void subclass() throws Exception {
    RDF4J db = db(Arrays.asList("/data/meta.n3"));

    // infer a subclass to be a type also
    Assertions.assertTrue(db.tables.containsKey("http://ex.org/EMP"));

    // infer a subclass to also inherit properties
    Assertions.assertTrue(
        db.tables.get("http://ex.org/INTERN").properties.containsKey("http://ex.org/NAME"));
    Assertions.assertTrue(
        db.tables.get("http://ex.org/EMP").properties.containsKey("http://ex.org/NAME"));
    name(db.tables);
  }

  void name(Map<String, Table> meta) {
    Assertions.assertEquals("http://ex.org/NAME",
        meta.get("http://ex.org/EMP").properties.get("http://ex.org/NAME").name);
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FEMP/http:%2F%2Fex.org%2FNAME",
        meta.get("http://ex.org/EMP").properties.get("http://ex.org/NAME").ID);
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FEMP",
        meta.get("http://ex.org/EMP").properties.get("http://ex.org/NAME").parent);
    Assertions.assertEquals("string",
        meta.get("http://ex.org/EMP").properties.get("http://ex.org/NAME").type);
    Assertions.assertEquals("NAME",
        meta.get("http://ex.org/EMP").properties.get("http://ex.org/NAME").title);

    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FPRJ/ID",
        meta.get("http://ex.org/EMP").properties.get("http://ex.org/WORKSON").ref);

    Assertions.assertEquals("array",
        meta.get("http://ex.org/EMP").properties.get("http://ex.org/EMAIL").type);
    Assertions.assertEquals("string",
        meta.get("http://ex.org/EMP").properties.get("http://ex.org/EMAIL").items.type);

    // the subject URI is the key and must not be changed after creation
    Assertions.assertEquals(0, meta.get("http://ex.org/EMP").properties.get("ID").pkpos);
    Assertions.assertEquals(true, meta.get("http://ex.org/EMP").properties.get("ID").createOnly);
  }

  @Test
  public void detectProps() throws Exception {
    RDF4J db = db(Arrays.asList("/data/props.n3"));
    name(db.tables);
  }

  @Test
  public void listProp() throws Exception {
    RDF4J db = db(Arrays.asList("/data/props.n3"));

    // read
    Assertions.assertEquals("mike",
        db.read(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"))
            .get("http://ex.org/NAME"));
    Assertions.assertEquals("[joe@corp, joe@internal]", getEmail(db));

    // all
    Assertions.assertEquals("[joe@corp, joe@internal]",
        db.all(db.tables.get("http://ex.org/EMP"), null, null, null, false, null).get(0)
            .get("http://ex.org/EMAIL").toString());

    // update single value
    db.update(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"),
        MapUtil.of("http://ex.org/NAME", "hans"));
    db.update(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"),
        MapUtil.of("http://ex.org/NAME", "franz"));
    Assertions.assertEquals("franz",
        db.read(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"))
            .get("http://ex.org/NAME"));
    int count = 0;
    try (RepositoryConnection con = db._cp.getConnection()) {
      try (RepositoryResult<Statement> iter = con.getStatements(db.vf.createIRI("http://ex.org/1"),
          db.vf.createIRI("http://ex.org/NAME"), null)) {
        while (iter.hasNext()) {
          iter.next();
          count++;
        }
      }
      Assertions.assertEquals(1, count);
    }

    // update multi value
    db.update(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"),
        MapUtil.of("http://ex.org/EMAIL", Arrays.asList("joe@other")));
    Assertions.assertEquals("[joe@other]", getEmail(db));

    // set prop to null
    db.update(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"),
        MapUtil.of("http://ex.org/EMAIL", null));
    db.update(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"),
        MapUtil.of("http://ex.org/NAME", null));
    Map<String, Object> nullProps =
        db.read(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"));
    Assertions.assertNull(nullProps.get("http://ex.org/NAME"));
    Assertions.assertNull(nullProps.get("http://ex.org/EMAIL"));

    // delete
    db.delete(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"));
    Assertions.assertNull(
        db.read(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1")));

    // create
    db.create(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1",
        "http://ex.org/EMAIL", Arrays.asList("joe@new"), "http://ex.org/NAME", "new"));
    nullProps = db.read(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"));
    Assertions.assertEquals(3, nullProps.keySet().size());
    Assertions.assertEquals("http://ex.org/1", nullProps.get("ID"));
    Assertions.assertEquals("new", nullProps.get("http://ex.org/NAME"));
    Assertions.assertEquals("[joe@new]", nullProps.get("http://ex.org/EMAIL").toString());
  }

  String getEmail(RDF4J db) throws Exception {
    return db.read(db.tables.get("http://ex.org/EMP"), MapUtil.of("ID", "http://ex.org/1"))
        .get("http://ex.org/EMAIL") + "";
  }

  static final String LABEL = "http://www.w3.org/2000/01/rdf-schema#label";

  Object label(RDF4J db, String cls, String id) throws Exception {
    return db.read(db.tables.get("http://ex.org/" + cls), MapUtil.of("ID", "http://ex.org/" + id))
        .get(LABEL);
  }

  @Test
  public void testLabels() throws Exception {
    Map<String, Table> t = db(Arrays.asList("/data/labels.ttl")).tables;
    Assertions.assertEquals("${" + LABEL + "}", t.get("http://ex.org/Plain").djLabel);
    Assertions.assertEquals("${" + LABEL + "}", t.get("http://ex.org/Multi").djLabel);
    Assertions.assertEquals("${http://www.w3.org/2004/02/skos/core#prefLabel}",
        t.get("http://ex.org/Concept").djLabel);
    Assertions.assertEquals("${http://ex.org/title}", t.get("http://ex.org/Book").djLabel);
    // several values in the same language: a list, no label
    Assertions.assertEquals("array", t.get("http://ex.org/Tags").properties.get(LABEL).type);
    Assertions.assertNull(t.get("http://ex.org/Tags").djLabel);

    // text, not a reference
    Assertions.assertEquals("string", t.get("http://ex.org/Multi").properties.get(LABEL).type);
    Assertions.assertNull(t.get("http://ex.org/Multi").properties.get(LABEL).ref);
  }

  String title(RDF4J db, String cls) {
    return db.tables.get(cls).title;
  }

  String column(RDF4J db, String property) {
    return db.tables.get("http://ex.org/Labelled").properties.get(property).title;
  }

  @Test
  public void testTitles() throws Exception {
    List<String> data = Arrays.asList("/data/titles.ttl");
    RDF4J db = db(data);
    // rdfs:label of the class
    Assertions.assertEquals("A Label", title(db, "http://ex.org/Labelled"));
    Assertions.assertEquals("A Column", column(db, "http://ex.org/labelledProp"));
    Assertions.assertEquals("plainProp", column(db, "http://ex.org/plainProp"));
    // namespace declared in the data, namespace.json
    Assertions.assertEquals("e:Plain", title(db, "http://ex.org/Plain"));
    Assertions.assertEquals("foaf:Person", title(db, "http://xmlns.com/foaf/0.1/Person"));
    // unknown and default namespace: the URI
    Assertions.assertNull(title(db, "http://unknown.org/ns#Thing"));
    Assertions.assertNull(title(db, "http://default.org/Thing"));
    // ex.org is known, ex.org/sub is not
    Assertions.assertNull(title(db, "http://ex.org/sub/Thing"));

    db = db(data, "de", Arrays.asList("u=http://unknown.org/ns#", "ex=http://ex.org/"));
    Assertions.assertEquals("Ein Label", title(db, "http://ex.org/Labelled"));
    Assertions.assertEquals("Eine Spalte", column(db, "http://ex.org/labelledProp"));
    Assertions.assertEquals("u:Thing", title(db, "http://unknown.org/ns#Thing"));
    Assertions.assertEquals("ex:Plain", title(db, "http://ex.org/Plain"));
  }

  @Test
  public void testLanguage() throws Exception {
    for (String[] i : new String[][] {{"en", "House"}, {"de", "Haus"}}) {
      RDF4J db = db(Arrays.asList("/data/labels.ttl"), i[0]);
      Assertions.assertEquals(i[1], label(db, "Multi", "m1"));
      // fall back to other languages, no language
      Assertions.assertEquals("Auto", label(db, "Multi", "m3"));
      Assertions.assertEquals("Plain", label(db, "Plain", "p1"));
      Map<String, Object> plain =
          db.read(db.tables.get("http://ex.org/Plain"), MapUtil.of("ID", "http://ex.org/p1"));
      Assertions.assertEquals(5, plain.get("http://ex.org/size"));
    }
  }

  @Test
  public void testUpdateKeepsTranslations() throws Exception {
    RDF4J db = db(Arrays.asList("/data/labels.ttl"), "en");
    Table multi = db.tables.get("http://ex.org/Multi");
    for (String value : new String[] {"House", "Building"}) {
      db.update(multi, MapUtil.of("ID", "http://ex.org/m1"), MapUtil.of(LABEL, value));
      Assertions.assertEquals(value, label(db, "Multi", "m1"));
      db.language = "de";
      Assertions.assertEquals("Haus", label(db, "Multi", "m1"));
      db.language = "en";
    }
    db.update(multi, MapUtil.of("ID", "http://ex.org/m1"), MapUtil.of(LABEL, null));
    Assertions.assertNull(label(db, "Multi", "m1"));
  }

  @Test
  public void testSortTranslations() throws Exception {
    // records with several translations count once
    for (String language : new String[] {null, "en"}) {
      RDF4J db = db(Arrays.asList("/data/labels.ttl"), language);
      Table multi = db.tables.get("http://ex.org/Multi");
      for (boolean desc : new boolean[] {true, false}) {
        Assertions.assertEquals(3, db.all(multi, 0, 3, LABEL, desc, null).size());
        Assertions.assertEquals(2, db.all(multi, 0, 2, LABEL, desc, null).size());
        Assertions.assertEquals(1, db.all(multi, 2, 2, LABEL, desc, null).size());
      }
    }
  }

  @Test
  public void testKeysWithoutLabel() throws Exception {
    RDF4J db = db(Arrays.asList("/data/labels.ttl"));
    Table plain = db.tables.get("http://ex.org/Plain");
    Assertions.assertEquals("Plain", db.keys(plain, "pla", 10, null).get(0).name);
    Assertions.assertEquals("http://ex.org/p2", db.keys(plain, "p2", 10, null).get(0).name);
    Assertions.assertEquals(0, db.keys(plain, "null", 10, null).size());
  }

  @Test
  public void testKeys() throws Exception {
    RDF4J db = db(Arrays.asList("/data/labels.ttl"), "en");
    Table multi = db.tables.get("http://ex.org/Multi");
    Assertions.assertEquals("[House]", names(db.keys(multi, "HOU", 10, null)));
    // only the label that is shown counts
    Assertions.assertEquals("[]", names(db.keys(multi, "haus", 10, null)));
    Assertions.assertEquals("[Auto]", names(db.keys(multi, "auto", 10, null)));
    Assertions.assertEquals("[Auto, House, Tree]", names(db.keys(multi, null, 10, null)));
    Assertions.assertEquals("[Auto, House, Tree]", names(db.keys(multi, "", 10, null)));
    Assertions.assertEquals(2, db.keys(multi, "", 2, null).size());
    Assertions.assertEquals("[House]",
        names(db.keys(multi, null, 10, MapUtil.of("ID", "http://ex.org/m1"))));

    // labels with text and several columns, special characters
    Table plain = db.tables.get("http://ex.org/Plain");
    plain.djLabel = "\"${" + LABEL + "}\" (${http://ex.org/size}) \\ ${ID}";
    Assertions.assertEquals("[\"Plain\" (5) \\ http://ex.org/p1]",
        names(db.keys(plain, "plain\" (5) \\ h", 10, null)));
    Assertions.assertEquals(2, db.keys(plain, "ex.org", 10, null).size());
    plain.djLabel = null;
    Assertions.assertEquals("[http://ex.org/p1]", names(db.keys(plain, "p1", 10, null)));
  }

  String names(List<Choice> keys) {
    return "" + keys.stream().map(k -> k.name).sorted().toList();
  }

  /**
   * queries are not limited to what the query editor supports
   */
  @Test
  public void testAnyQuery() throws Exception {
    RDF4J db = new RDF4J() {
      @Override
      RepositoryConnection getConnection() {
        return _cp.getConnection();
      }
    };
    db.ID = "dj/meta";
    db.name = "meta";
    db.mode = "memory";
    db.connectAndCollectMetadata();
    try (RepositoryConnection con = db._cp.getConnection()) {
      con.add(db.iri("http://ex.org/1"), RDF.TYPE, db.iri("http://ex.org/T"));
      con.add(db.iri("http://ex.org/1"), RDFS.LABEL, db.literal("One"));
      con.add(db.iri("http://ex.org/2"), RDF.TYPE, db.iri("http://ex.org/T"));
    }
    QueryMeta q = QueryMeta.ofQuery("prefix ex: <http://ex.org/> "
        + "prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> "
        + "select (str(?s) as ?uri) ?s ?label where { bind(iri(${type}) as ?t) "
        + "{ ?s a ?t } union { ?s a ex:Other } optional { ?s rdfs:label ?label } } order by ?s");
    Map<String, Object> args = Map.of("type", "http://ex.org/T");
    Assertions.assertEquals(
        "[{uri=http://ex.org/1, s=http://ex.org/1, label=One}, "
            + "{uri=http://ex.org/2, s=http://ex.org/2, label=null}]",
        db.query(q, args).toString());
    Map<String, Property> meta = db.queryMeta(q, args);
    Assertions.assertEquals("[uri, s, label]", meta.keySet().toString());
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FT", meta.get("s").parent);
    Assertions.assertNull(meta.get("uri").pkpos);
    // the class is not a table
    Assertions.assertNull(meta.get("s").ID);

    // the first resource is the key, others are references
    Table t = new Table();
    t.name = "http://ex.org/T";
    db.tables = Map.of(t.name, t);
    meta = db.queryMeta(QueryMeta.ofQuery("select ?a ?b where "
        + "{ ?a a <http://ex.org/T> . ?b a <http://ex.org/T> }"), null);
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FT/ID", meta.get("a").ID);
    Assertions.assertEquals(0, meta.get("a").pkpos);
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FT/ID", meta.get("b").ref);
    Assertions.assertNull(meta.get("b").pkpos);

    // no result
    args = Map.of("type", "http://ex.org/None");
    Assertions.assertEquals("[]", db.query(q, args).toString());
    Assertions.assertEquals("[uri, s, label]", db.queryMeta(q, args).keySet().toString());
  }

  @Test
  public void testReconnectLocal(@TempDir File folder) throws Exception {
    RDF4J db = new RDF4J();
    db.ID = "dj/meta";
    db.mode = "local";
    db.folder = folder.getPath();
    db.connectAndCollectMetadata();
    try (RepositoryConnection con = db._cp.getConnection()) {
      con.add(db.iri("http://ex.org/T"), RDF.TYPE, RDFS.CLASS);
    }
    // the platform was restarted
    Assertions.assertEquals(Set.of("http://ex.org/T"), db.connectAndCollectMetadata().keySet());
    db.close();
    Assertions.assertEquals(Set.of("http://ex.org/T"), db.connectAndCollectMetadata().keySet());
    db.close();
  }

  @Test
  public void testSenseSingleCardinality() throws Exception {
    // ontology does not define the cardinality - sensed data suggests 1 and adds this to onto
    RDF4J db = db(Arrays.asList("/data/cardinality.n3"));

    Assertions.assertEquals("string",
        db.tables.get("http://ex.org/EMP").properties.get("http://ex.org/SINGLE").type);
    Assertions.assertNull(
        db.tables.get("http://ex.org/EMP").properties.get("http://ex.org/SINGLE").items);
  }

  RDF4J onto(List<String> ontologies, List<String> hints) throws Exception {
    RDF4J db = new RDF4J() {
      @Override
      RepositoryConnection getConnection() throws RepositoryException {
        return _cp.getConnection();
      }
    };
    db.ID = "dj/meta";
    db.datasets = Arrays.asList("/data/onto.ttl");
    db.mode = "memory";
    db.ontologies = ontologies;
    db.hints = hints;
    db.tables =
        om.convertValue(db.connectAndCollectMetadata(), new TypeReference<Map<String, Table>>() {});
    return db;
  }

  Property prop(RDF4J db, String cls, String prop) {
    return db.tables.get("http://ex.org/" + cls).properties.get("http://ex.org/" + prop);
  }

  @Test
  public void testOntologyFromDatabase() throws Exception {
    RDF4J db = onto(null, null);
    Assertions.assertEquals(4, db.tables.size());
    // inherited, even though the root class is not declared
    Assertions.assertEquals("array", prop(db, "Agent", "nick").type);
    Assertions.assertEquals("array", prop(db, "Person", "nick").type);
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FPerson/http:%2F%2Fex.org%2Fnick",
        prop(db, "Person", "nick").ID);
    Assertions.assertNull(prop(db, "Entity", "nick"));
    // foaf:Document is no table
    Property homepage = prop(db, "Person", "homepage");
    Assertions.assertEquals("string", homepage.type);
    Assertions.assertEquals("uri", homepage.format);
    Assertions.assertNull(homepage.ref);
    Assertions.assertNull(homepage.displayWith);
    // one of the two books has several authors
    Assertions.assertEquals("array", prop(db, "Book", "author").type);
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FAgent/ID",
        prop(db, "Book", "author").items.ref);
    Assertions.assertEquals("integer", prop(db, "Book", "year").type);
    // no data, owl:FunctionalProperty
    Assertions.assertEquals("string", prop(db, "Book", "isbn").type);
    // not in the ontology: the most specific type of the linked record
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FPerson/ID",
        prop(db, "Book", "editor").ref);
    Assertions.assertNull(db.tables.get("http://ex.org/Person").djLabel);
  }

  @Test
  public void testHints() throws Exception {
    RDF4J db = onto(null, Arrays.asList("/data/hints.ttl"));
    Assertions.assertEquals(4, db.tables.size());
    Assertions.assertEquals("People", db.tables.get("http://ex.org/Person").title);
    Assertions.assertEquals("Authors", prop(db, "Book", "author").title);
    Assertions.assertEquals("string", prop(db, "Book", "author").type);
    Assertions.assertEquals("dj/meta/http:%2F%2Fex.org%2FPerson/ID",
        prop(db, "Book", "author").ref);
    Assertions.assertEquals("array", prop(db, "Book", "year").type);
    Assertions.assertEquals("${http://ex.org/name}",
        db.tables.get("http://ex.org/Person").djLabel);
    // the hints are not written to the database
    try (RepositoryConnection con = db.getConnection()) {
      Assertions.assertFalse(
          con.hasStatement(db.iri("http://ex.org/name"), RDFS.SUBPROPERTYOF, null, false));
    }
  }

  @Test
  public void testOntologyReplacesDatabase() throws Exception {
    RDF4J db = onto(Arrays.asList("/data/meta.n3"), null);
    Assertions.assertEquals(Set.of("http://ex.org/PERSON", "http://ex.org/EMP",
        "http://ex.org/INTERN", "http://ex.org/PRJ"), db.tables.keySet());
    // the data is available
    Assertions.assertEquals(2,
        db.query(QueryMeta.ofQuery("select ?s where { ?s a <http://ex.org/Person> }"), null)
            .size());
  }

  @Test
  public void testWriteLinks() throws Exception {
    RDF4J db = onto(null, null);
    db.create(db.tables.get("http://ex.org/Book"),
        MapUtil.of("ID", "http://ex.org/b3", "http://ex.org/author",
            Arrays.asList("http://ex.org/p1", "http://ex.org/p2"), "http://ex.org/homepage",
            Arrays.asList("http://b3.org/")));
    try (RepositoryConnection con = db.getConnection()) {
      for (String[] i : new String[][] {{"author", "http://ex.org/p1"},
          {"author", "http://ex.org/p2"}, {"homepage", "http://b3.org/"}})
        Assertions.assertTrue(con.hasStatement(db.iri("http://ex.org/b3"),
            db.iri("http://ex.org/" + i[0]), db.iri(i[1]), false), i[1]);
    }
  }

  Set<Object> types(RDF4J db, String uri) {
    Set<Object> res = new HashSet<>();
    try (RepositoryConnection con = db.getConnection();
        RepositoryResult<Statement> i = con.getStatements(db.iri(uri), RDF.TYPE, null)) {
      while (i.hasNext())
        res.add(i.next().getObject());
    }
    return res;
  }

  /**
   * a record can have other types than the table: read lists them, writing the record back keeps them
   */
  @Test
  public void testWriteTypes() throws Exception {
    RDF4J db = onto(null, null);
    String type = RDF.TYPE.stringValue();
    String b4 = "http://ex.org/b4";
    Table book = db.tables.get("http://ex.org/Book");
    Map<String, Object> key = MapUtil.of("ID", b4);
    db.create(book, MapUtil.of("ID", b4, type, Arrays.asList("http://ex.org/A", "http://ex.org/B")));
    Set<Object> all =
        Set.of(db.iri(book), db.iri("http://ex.org/A"), db.iri("http://ex.org/B"));
    Assertions.assertEquals(all, types(db, b4));

    // write back the entire record
    Map<String, Object> record = db.read(book, key);
    Assertions.assertEquals(Set.of("http://ex.org/A", "http://ex.org/B"),
        new HashSet<>((List<?>) record.get(type)));
    Assertions.assertTrue(db.update(book, key, record));
    Assertions.assertEquals(all, types(db, b4));

    // other columns do not change the types
    db.update(book, key, MapUtil.of("http://ex.org/year", Arrays.asList(2000)));
    Assertions.assertEquals(all, types(db, b4));

    // the other types can be changed, an invalid one changes nothing
    Assertions.assertThrows(IllegalArgumentException.class,
        () -> db.update(book, key, MapUtil.of(type, Arrays.asList("no uri"))));
    Assertions.assertEquals(all, types(db, b4));
    db.update(book, key, MapUtil.of(type, "http://ex.org/C"));
    Assertions.assertEquals(Set.of(db.iri(book), db.iri("http://ex.org/C")), types(db, b4));

    // the record stays in the table
    db.update(book, key, MapUtil.of(type, null));
    Assertions.assertEquals(Set.of(db.iri(book)), types(db, b4));
  }

  static final String EX = "http://ex.org/";

  Set<String> values(RDF4J db, String subject, String column) {
    Set<String> res = new HashSet<>();
    try (RepositoryConnection con = db.getConnection();
        RepositoryResult<Statement> i =
            con.getStatements(db.iri(EX + subject), db.iri(EX + column), null)) {
      while (i.hasNext())
        res.add(i.next().getObject().toString().replace("http://www.w3.org/2001/XMLSchema#", ""));
    }
    return res;
  }

  @Test
  public void testReadDatatypes() throws Exception {
    RDF4J db = db(Arrays.asList("/data/types.ttl"));
    Map<String, Object> a = db.read(db.tables.get(EX + "T"), MapUtil.of("ID", EX + "a"));
    // independent of the time zone of the server
    Assertions.assertEquals("1990-01-02", a.get(EX + "born"));
    Assertions.assertEquals("1990-01-02", a.get(EX + "zone"));
    Assertions.assertEquals("1990-01-02T10:11:12", a.get(EX + "dateTime"));
    Assertions.assertEquals(7, a.get(EX + "integer"));
    Assertions.assertEquals(12345678901L, a.get(EX + "big"));
    Assertions.assertEquals(3, a.get(EX + "nonNegative"));
    Assertions.assertEquals(4, a.get(EX + "short"));
    Assertions.assertEquals(2.5, a.get(EX + "float"));
    Assertions.assertEquals(2001, a.get(EX + "year"));
    Assertions.assertEquals("integer", prop(db, "T", "short").type);
    Assertions.assertEquals("date", prop(db, "T", "born").dbType);
    Assertions.assertEquals("date", prop(db, "T", "days").items.dbType);
  }

  /**
   * writing back a record that went through JSON does not change it
   */
  @Test
  public void testWriteBackDatatypes() throws Exception {
    for (String language : new String[] {null, "en"}) {
      RDF4J db = db(Arrays.asList("/data/types.ttl"), language);
      Table t = db.tables.get(EX + "T");
      Map<String, Object> key = MapUtil.of("ID", EX + "a");
      Map<String, Set<String>> before = new HashMap<>();
      for (String c : t.properties.keySet())
        if (!c.equals("ID") && !c.equals(EX + "zone") && !(language != null && c.equals(EX + "text")))
          before.put(c, values(db, "a", c.substring(EX.length())));
      Map<String, Object> json = om.readValue(om.writeValueAsString(db.read(t, key)),
          new TypeReference<Map<String, Object>>() {});
      Assertions.assertTrue(db.update(t, key, json));
      for (String c : before.keySet())
        Assertions.assertEquals(before.get(c), values(db, "a", c.substring(EX.length())), c);
    }
  }

  @Test
  public void testWriteDatatypes() throws Exception {
    RDF4J db = db(Arrays.asList("/data/types.ttl"), "en");
    Table t = db.tables.get(EX + "T");
    Map<String, Object> key = MapUtil.of("ID", EX + "b");
    db.create(t, MapUtil.of("ID", EX + "b", EX + "born", "2000-02-03", EX + "days",
        Arrays.asList("2000-02-03", "2000-02-04")));
    Assertions.assertEquals(Set.of("\"2000-02-03\"^^<date>"), values(db, "b", "born"));
    Assertions.assertEquals(Set.of("\"2000-02-03\"^^<date>", "\"2000-02-04\"^^<date>"),
        values(db, "b", "days"));

    for (Object[] i : new Object[][] {{"decimal", 2, "\"2\"^^<decimal>"},
        {"decimal", 0.1, "\"0.1\"^^<decimal>"}, {"integer", 7.0, "\"7\"^^<integer>"},
        {"integer", new java.math.BigInteger("123456789012345678901"),
            "\"123456789012345678901\"^^<integer>"},
        {"double", 2, "\"2\"^^<double>"}, {"year", 2002, "\"2002\"^^<gYear>"},
        {"dateTime", "2000-02-03T10:11", "\"2000-02-03T10:11:00\"^^<dateTime>"},
        {"born", "2000-02-03T00:00:00.000Z", "\"2000-02-03\"^^<date>"},
        {"boolean", false, "\"false\"^^<boolean>"},
        // text gets the language of the database, a column that is not known keeps the JSON type
        {"text", "x", "\"x\"@en"}, {"new", 5, "\"5\"^^<int>"}}) {
      db.update(t, key, MapUtil.of(EX + i[0], i[1]));
      Assertions.assertEquals(Set.of(i[2]), values(db, "b", "" + i[0]));
    }

    // an invalid value changes nothing
    for (Object[] i : new Object[][] {{"born", "yesterday"}, {"integer", 1.5},
        {"decimal", "many"}}) {
      Set<String> before = values(db, "b", "" + i[0]);
      Assertions.assertThrows(IllegalArgumentException.class, () -> db.update(t, key,
          new java.util.TreeMap<>(MapUtil.of(EX + "boolean", true, EX + i[0], i[1]))));
      Assertions.assertEquals(before, values(db, "b", "" + i[0]));
      Assertions.assertEquals(Set.of("\"false\"^^<boolean>"), values(db, "b", "boolean"));
    }
    Assertions.assertThrows(IllegalArgumentException.class,
        () -> db.create(t, MapUtil.of("ID", EX + "c", EX + "born", "yesterday")));
    Assertions.assertNull(db.read(t, MapUtil.of("ID", EX + "c")));
  }

  @Test
  public void testFilterDatatypes() throws Exception {
    RDF4J db = db(Arrays.asList("/data/types.ttl"));
    Table t = db.tables.get(EX + "T");
    // written by an earlier version
    try (RepositoryConnection con = db.getConnection()) {
      con.add(db.iri(EX + "old"), RDF.TYPE, db.iri(t));
      con.add(db.iri(EX + "old"), db.iri(EX + "integer"), db.literal(7));
      con.add(db.iri(EX + "old"), db.iri(EX + "born"), db.literal("1990-01-02"));
    }
    for (Object[] i : new Object[][] {{"integer", 7, 2}, {"born", "1990-01-02", 2},
        {"days", "1991-01-02", 1}, {"decimal", 1.5, 1}, {"year", 2001, 1}, {"boolean", true, 1},
        {"text", "text", 1}, {"text", "a \"quote\"", 0}, {"born", "yesterday", 0}})
      Assertions.assertEquals(i[2],
          db.all(t, null, 10, null, false, MapUtil.of(EX + i[0], i[1])).size(), "" + i[0]);
  }

  @Test
  public void testInheritanceCycle() throws Exception {
    Map<String, Set<String>> sup =
        Map.of("a", Set.of("b"), "b", Set.of("c"), "c", Set.of("a", "d"));
    Assertions.assertEquals(Set.of("b", "c", "d"), RDF4J.ancestors("a", sup));
  }
}
