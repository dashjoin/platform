package org.dashjoin.service.rdf4j;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import org.dashjoin.model.AbstractDatabase;
import org.dashjoin.model.Property;
import org.dashjoin.model.QueryMeta;
import org.dashjoin.model.Table;
import org.dashjoin.service.Data.Origin;
import org.dashjoin.service.QueryEditorInternal;
import org.dashjoin.service.ddl.SchemaChange;
import org.dashjoin.util.Escape;
import org.dashjoin.util.Loader;
import org.dashjoin.util.MapUtil;
import org.dashjoin.util.Template;
import org.eclipse.rdf4j.model.BNode;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Namespace;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.OWL;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.eclipse.rdf4j.model.vocabulary.SKOS;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.eclipse.rdf4j.query.BindingSet;
import org.eclipse.rdf4j.query.TupleQuery;
import org.eclipse.rdf4j.query.TupleQueryResult;
import org.eclipse.rdf4j.repository.Repository;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.eclipse.rdf4j.repository.http.HTTPRepository;
import org.eclipse.rdf4j.repository.sail.SailRepository;
import org.eclipse.rdf4j.repository.sparql.SPARQLRepository;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.eclipse.rdf4j.sail.memory.MemoryStore;
import org.eclipse.rdf4j.sail.nativerdf.NativeStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * RDF4J implementation
 */
public class RDF4J extends AbstractDatabase {
  private static final Logger log = Logger.getLogger(RDF4J.class.getName());

  public List<String> datasets;

  public List<String> ontologies;

  public String endpoint;

  public String folder;

  /**
   * if a literal property is defined to have a single value, prefer this language
   */
  public String language;

  /**
   * additional namespaces (prefix=uri) that shorten the URIs of classes without an rdfs:label
   */
  public List<String> namespaces;

  public String username;

  public String password;

  /**
   * one of memory, local, client, sesame
   */
  public String mode;

  /**
   * shared connection pool
   */
  Repository _cp;

  /**
   * value factory tied to the repo
   */
  ValueFactory vf;

  RepositoryConnection getConnection() throws RepositoryException {
    try {
      RDF4J x = services.getConfig().getCachedForce(ID, getClass());
      if (x._cp == null)
        throw new Exception("Database not yet initialized: " + ID);
      vf = x.vf;
      return x._cp.getConnection();
    } catch (RepositoryException e) {
      throw e;
    } catch (Exception e) {
      throw new RepositoryException(e);
    }
  }

  @Override
  public void close() {
    if (_cp != null)
      _cp.shutDown();
    _cp = null;
  }

  Object object(Value object) {
    if (object instanceof Literal) {
      Literal literal = (Literal) object;
      if (XSD.INTEGER.equals(literal.getDatatype()))
        return literal.intValue();
      if (XSD.INT.equals(literal.getDatatype()))
        return literal.intValue();
      if (XSD.LONG.equals(literal.getDatatype()))
        return literal.longValue();
      if (XSD.STRING.equals(literal.getDatatype()))
        return literal.stringValue();
      if (RDF.LANGSTRING.equals(literal.getDatatype()))
        return literal.stringValue();
      if (XSD.BOOLEAN.equals(literal.getDatatype()))
        return literal.booleanValue();
      if (XSD.DOUBLE.equals(literal.getDatatype()))
        return literal.doubleValue();
      if (XSD.DECIMAL.equals(literal.getDatatype()))
        return literal.decimalValue();
      if (XSD.DATE.equals(literal.getDatatype()))
        return literal.calendarValue();
      if (XSD.GYEAR.equals(literal.getDatatype()))
        // the column's type is integer, see addProp
        return literal.calendarValue().getYear();
      if (XSD.DATETIME.equals(literal.getDatatype()))
        return literal.calendarValue();
      return literal.stringValue();
    } else
      return string((Resource) object);
  }

  IRI iri(Table t) {
    return iri(t.name);
  }

  IRI iri(Object o) {

    if (o == null)
      throw new IllegalArgumentException("URI cannot be null");

    if ("_dj_source".equals(o))
      o = "urn:_dj_source";

    String s = "" + o;
    if (vf == null)
      vf = SimpleValueFactory.getInstance();
    return vf.createIRI(s);
  }

  String string(Resource r) {
    return r.stringValue();
  }

  Literal literal(Object o) {
    if (o == null)
      throw new IllegalArgumentException("Literal cannot be null");
    if (o instanceof List)
      throw new IllegalArgumentException("Literal cannot be a list");
    if (o instanceof Map)
      throw new IllegalArgumentException("Literal cannot be a map");
    if (o instanceof String)
      if (language == null)
        return vf.createLiteral((String) o);
      else
        return vf.createLiteral((String) o, language);
    if (o instanceof Integer)
      return vf.createLiteral((Integer) o);
    if (o instanceof Long)
      return vf.createLiteral((Long) o);
    if (o instanceof Boolean)
      return vf.createLiteral((Boolean) o);
    if (o instanceof Date)
      return vf.createLiteral((Date) o);
    if (o instanceof Float)
      return vf.createLiteral((Float) o);
    if (o instanceof Double)
      return vf.createLiteral((Double) o);
    throw new RuntimeException("Not implemented");
  }

  @Override
  public List<Map<String, Object>> query(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    return queryInternal(info, arguments, false, null);
  }

  /**
   * @param limit stop reading after this many rows, null: no limit
   */
  List<Map<String, Object>> queryInternal(QueryMeta info, Map<String, Object> arguments,
      boolean wrapResource, Integer limit) throws Exception {
    String query = "" + Template.replace(info.query, Template.quoteStrings(arguments));
    try (RepositoryConnection con = getConnection()) {
      List<Map<String, Object>> res = new ArrayList<>();
      TupleQuery tq = con.prepareTupleQuery(query);
      try (TupleQueryResult i = tq.evaluate()) {
        while ((limit == null || res.size() < limit) && i.hasNext()) {
          BindingSet x = i.next();
          Map<String, Object> row = new LinkedHashMap<>();
          res.add(row);
          for (String name : i.getBindingNames()) {
            Value v = x.getValue(name);

            // e.g. optional
            if (v == null) {
              row.put(name, null);
              continue;
            }

            // the wrapResource flag indicates that queryInternal is called via the graph query API.
            // This implies that keys carry type meta information in a return structure. So rather
            // than simply adding a resource, we wrap them into this struct and add the Resource
            // object
            if (wrapResource && v instanceof Resource)
              row.put(name,
                  MapUtil.of("ID", object(v), "_dj_resource", org.dashjoin.service.Data.Resource
                      .of(this.name, string(getType((Resource) v)), object(v))));
            else
              row.put(name, object(v));
          }
        }
      }
      return res;
    }
  }

  @SuppressWarnings("unchecked")
  @Override
  public void create(Table m, Map<String, Object> object) throws Exception {

    if (object.get("ID") == null)
      throw new IllegalArgumentException("URI must be specified via the ID property");

    try (RepositoryConnection con = getConnection()) {
      IRI subject = iri(object.get("ID"));
      con.add(subject, RDF.TYPE, iri(m));
      for (Entry<String, Object> entry : object.entrySet()) {
        if (!entry.getKey().equals("ID")) {
          if (entry.getValue() instanceof List) {
            for (Object o : ((List<Object>) entry.getValue()))
              con.add(subject, iri(entry.getKey()), value(m, entry.getKey(), o));
          } else if (entry.getValue() != null)
            con.add(subject, iri(entry.getKey()), value(m, entry.getKey(), entry.getValue()));
        }
      }
    }
  }

  Value value(Table m, String key, Object o) {
    Property p = m.properties.get(key);
    if (p != null && p.ref != null)
      return iri(o);
    else
      return literal(o);
  }

  @Override
  public Map<String, Object> read(Table s, Map<String, Object> search) throws Exception {
    try (RepositoryConnection con = getConnection()) {
      try (RepositoryResult<Statement> i = con.getStatements(iri(search.get("ID")), null, null)) {
        Map<String, Object> res = new HashMap<>();
        List<Statement> statements = new ArrayList<>();
        while (i.hasNext())
          statements.add(i.next());
        // preferred language first, see add
        statements.sort(Comparator.comparingInt(x -> rank(x.getObject())));
        for (Statement x : statements)
          add(s, res, x.getPredicate(), x.getObject(), true);
        if (!statements.isEmpty()) {
          res.put("ID", search.get("ID"));
          return res;
        } else
          return null;
      }
    }
  }

  @SuppressWarnings("unchecked")
  @Override
  public boolean update(Table schema, Map<String, Object> search, Map<String, Object> object)
      throws Exception {

    if (search.get("ID") == null)
      throw new IllegalArgumentException("URI must be specified via the ID property");

    try (RepositoryConnection con = getConnection()) {
      IRI subject = iri(search.get("ID"));
      try (RepositoryResult<Statement> types = con.getStatements(subject, RDF.TYPE, iri(schema))) {
        if (types.hasNext()) {
          for (Entry<String, Object> entry : object.entrySet()) {
            if (!entry.getKey().equals("ID")) {
              if (updateTranslation(con, schema, subject, entry.getKey(), entry.getValue()))
                continue;
              con.remove(subject, iri(entry.getKey()), null);
              if (entry.getValue() instanceof List) {
                for (Object o : ((List<Object>) entry.getValue()))
                  con.add(subject, iri(entry.getKey()), value(schema, entry.getKey(), o));
              } else {
                if (entry.getValue() != null)
                  con.add(subject, iri(entry.getKey()),
                      value(schema, entry.getKey(), entry.getValue()));
              }
            }
          }
          return true;
        }
      }
    }
    return false;
  }

  /**
   * single value properties show one of several translations (see rank). Replaces only this one and
   * keeps the others as well as its language tag
   * 
   * @return false if the property has no language tagged values
   */
  boolean updateTranslation(RepositoryConnection con, Table schema, IRI subject, String key,
      Object value) {
    Property p = schema.properties.get(key);
    if (!(value instanceof String) || p == null || p.ref != null || "array".equals(p.type))
      return false;
    List<Literal> literals = new ArrayList<>();
    try (RepositoryResult<Statement> i = con.getStatements(subject, iri(key), null)) {
      while (i.hasNext()) {
        Value v = i.next().getObject();
        if (v instanceof Literal)
          literals.add((Literal) v);
      }
    }
    if (literals.stream().allMatch(l -> l.getLanguage().isEmpty()))
      return false;
    literals.sort(Comparator.comparingInt(this::rank));
    Literal shown = literals.get(0);
    if (value.equals(object(shown)))
      return true;
    for (Literal l : literals)
      if (l.getLanguage().equals(shown.getLanguage()))
        con.remove(subject, iri(key), l);
    con.add(subject, iri(key),
        shown.getLanguage().isPresent()
            ? vf.createLiteral((String) value, shown.getLanguage().get())
            : literal(value));
    return true;
  }

  /**
   * order of preference if a single value property has values in several languages: the database
   * language, no language, any other
   */
  int rank(Value value) {
    if (!(value instanceof Literal))
      return 0;
    String lang = ((Literal) value).getLanguage().orElse(null);
    if (lang == null)
      return language == null ? 0 : 1;
    return lang.equals(language) ? 0 : 2;
  }

  @Override
  public boolean delete(Table s, Map<String, Object> search) throws Exception {
    try (RepositoryConnection con = getConnection()) {
      IRI subject = iri(search.get("ID"));
      try (RepositoryResult<Statement> types = con.getStatements(subject, null, null)) {
        if (!types.hasNext())
          return false;
        while (types.hasNext()) {
          con.remove(types.next());
        }
        return true;
      }
    }
  }

  @Override
  public List<Origin> incoming(@Context SecurityContext sc, String database, String table,
      String objectId, Integer offset, Integer limit, long start, Integer timeout, String pk)
      throws Exception {
    List<Origin> res = new ArrayList<>();
    try (RepositoryConnection con = getConnection()) {
      try (RepositoryResult<Statement> i = con.getStatements(null, null, iri(objectId))) {
        while (i.hasNext()) {
          Statement s = i.next();
          if (s.getSubject() instanceof IRI) {
            IRI type = getType(s.getSubject());
            if (type != null) {
              Table t = tables.get(string(type));
              if (t != null) {
                Property p = t.properties.get(string(s.getPredicate()));
                if (p != null) {
                  Map<String, Object> match = MapUtil.of("ID", string(s.getSubject()));

                  Origin o = new Origin();
                  o.id = org.dashjoin.service.Data.Resource.of(this, t, match);
                  o.fk = p.ID;
                  o.pk = pk;
                  res.add(o);
                }
              }
            }
          }
        }
      }
    }
    return res;
  }

  @Override
  public List<String> getTablesInQuery(String query) throws Exception {
    throw new RuntimeException();
  }

  @Override
  public QueryEditorInternal getQueryEditor() {
    return new RDF4JEditor(services, this);
  }

  @Override
  public List<Map<String, Object>> all(Table s, Integer offset, Integer limit, String sort,
      boolean descending, Map<String, Object> arguments) throws Exception {
    String l = limit == null ? "" : " limit " + limit;
    String o = offset == null ? "" : " offset " + offset;
    // a record can have several values (languages): group so that it is counted once
    boolean group = sort != null && !sort.equals("ID");
    String lang = language == null ? ""
        : " filter (!isLiteral(?v) || lang(?v) in (\"\", \"" + language + "\"))";
    String srtc = group ? " optional { ?s <" + iri(sort) + "> ?v" + lang + " } " : "";
    String srt = sort == null ? ""
        : (group ? " group by ?s" : "") + " order by " + (descending ? "desc" : "asc") + "("
            + (group ? "?sort" : "?s") + ")";
    String select = group ? "?s (" + (descending ? "max" : "min") + "(?v) as ?sort)" : "?s";
    String w = "";
    if (arguments != null)
      for (Entry<String, Object> a : arguments.entrySet()) {
        if (a.getValue() instanceof List) {
          @SuppressWarnings("unchecked")
          List<Object> list = (List<Object>) a.getValue();
          if (list.isEmpty())
            continue;
          a.setValue(list.get(0));
        }
        Property prop = s.properties.get(a.getKey());
        String ref = prop.items == null ? prop.ref : prop.items.ref;
        if ("ID".equals(a.getKey())) {
          w = w + " . filter (?s = <" + iri(a.getValue() + ">)");
          continue;
        }
        if (ref == null)
          w = w + " . ?s <" + iri(a.getKey()) + "> " + literal(a.getValue());
        else
          w = w + " . ?s <" + iri(a.getKey()) + "> <" + iri(a.getValue()) + ">";
      }
    try (RepositoryConnection con = getConnection()) {
      Map<String, Map<String, Object>> table = new HashMap<>();

      String query = "select ?s ?p ?o where { ?s ?p ?o . { select " + select + " where { ?s a <" + iri(s) + "> "
          + w + srtc + " }" + srt + l + o + " } }";

      TupleQuery tq = con.prepareTupleQuery(query);
      List<BindingSet> rows = new ArrayList<>();
      try (TupleQueryResult i = tq.evaluate()) {
        while (i.hasNext())
          rows.add(i.next());
        // preferred language first, see add
        rows.sort(Comparator.comparingInt(x -> rank(x.getValue("o"))));
        for (BindingSet x : rows) {
          Resource subject = (Resource) x.getBinding("s").getValue();
          IRI predicate = (IRI) x.getBinding("p").getValue();
          Value object = x.getBinding("o").getValue();
          add(s, getRow(table, string(subject), subject), predicate, object, false);
        }
      }
      List<Map<String, Object>> res = new ArrayList<>(table.values());
      if (sort != null)
        Collections.sort(res, new Comparator<Map<String, Object>>() {
          @SuppressWarnings("unchecked")
          @Override
          public int compare(Map<String, Object> m1, Map<String, Object> m2) {
            Object o1 = (descending ? m2 : m1).get(sort);
            Object o2 = (descending ? m1 : m2).get(sort);
            if (o1 == null && o2 == null)
              return 0;
            if (o1 == null)
              return -1;
            if (o2 == null)
              return 1;
            if (o1 instanceof Number && o2 instanceof Number)
              return Double.compare(((Number) o1).doubleValue(), ((Number) o2).doubleValue());
            if (o1 instanceof Comparable)
              return ((Comparable<Object>) o1).compareTo(o2);
            return 0;
          }
        });
      return res;
    }
  }

  Map<String, Object> getRow(Map<String, Map<String, Object>> table, String subject,
      Resource resource) {
    Map<String, Object> res = table.get(subject);
    if (res == null) {
      res = new LinkedHashMap<>();
      if (resource instanceof BNode) {
        resource = getIRI((BNode) resource);
        if (resource != null)
          res.put("ID", string(resource));
      } else
        res.put("ID", subject);
      table.put(subject, res);
    }
    return res;
  }

  /**
   * adds the value to the record. If a single value property has several literals, the first one is
   * kept: callers add them in the order of rank
   */
  void add(Table table, Map<String, Object> res, IRI predicate, Value value, boolean addType) {

    if (!predicate.equals(RDF.TYPE)) {
      Property p = table.properties.get(predicate.stringValue());
      if (p != null && "array".equals(p.type)) {
        if (language != null && rank(value) == 2)
          // db language specified and value lang do not match
          return;
        @SuppressWarnings("unchecked")
        List<Object> list = (List<Object>) res.get(string(predicate));
        if (list == null) {
          list = new ArrayList<>();
          res.put(string(predicate), list);
        }
        list.add(object(value));
      } else {
        String s = string(predicate);
        Object o = object(value);

        if (value instanceof Literal && res.containsKey(s))
          return;
        res.put(s, o);
      }
    } else {
      if (addType && !value.stringValue().equals(table.name)) {
        @SuppressWarnings("unchecked")
        List<Object> list = (List<Object>) res.get(string(predicate));
        if (list == null) {
          list = new ArrayList<>();
          res.put(string(predicate), list);
        }
        list.add(object(value));
      }
    }
  }

  @Override
  public Map<String, Property> queryMeta(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    try (RepositoryConnection con = getConnection()) {
      Map<String, Property> res = new LinkedHashMap<>();
      TupleQuery tq = con
          .prepareTupleQuery("" + Template.replace(info.query, Template.quoteStrings(arguments)));
      try (TupleQueryResult i = tq.evaluate()) {
        // the first row might have empty columns or there might be no result
        for (String name : i.getBindingNames()) {
          Property prop = new Property();
          prop.name = name;
          res.put(name, prop);
        }
        if (i.hasNext()) {
          BindingSet x = i.next();
          boolean key = false;
          for (Property prop : res.values())
            if (x.getValue(prop.name) instanceof IRI) {
              IRI type = getType((IRI) x.getValue(prop.name));
              if (type != null)
                prop.parent = ID + "/" + Escape.encodeTableOrColumnName(type.stringValue());
              // the UI shows links to the records with their labels: the first one is the key of the
              // row, others are references
              boolean known =
                  type != null && tables != null && tables.containsKey(type.stringValue());
              if (key && known)
                prop.ref = prop.parent + "/ID";
              else {
                prop.pkpos = 0;
                if (known) {
                  prop.ID = prop.parent + "/ID";
                  key = true;
                }
              }
            }
        }
      }
      return res;
    }
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> queryGraph(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    return queryInternal(info, arguments, true, null);
  }

  @Override
  @SuppressWarnings("unchecked")
  public Map<String, Object> connectAndCollectMetadata() throws Exception {

    // the platform reconnects when it is restarted: release the store, a local one is locked
    close();

    if ("memory".equals(mode)) {
      _cp = new SailRepository(new MemoryStore());
    }
    if ("local".equals(mode)) {
      _cp = new SailRepository(new NativeStore(new File(folder)));
    }
    if ("sesame".equals(mode)) {
      _cp = new HTTPRepository(endpoint);
      ((HTTPRepository) _cp).setUsernameAndPassword(username, password);
    }
    if ("client".equals(mode)) {
      _cp = new SPARQLRepository(endpoint);
      ((SPARQLRepository) _cp).setUsernameAndPassword(username, password);
    }

    if (_cp == null)
      throw new Exception(
          "dashjoin.database.mode must be set to one of memory, local, sesame, client");

    _cp.init();
    vf = _cp.getValueFactory();

    Map<String, Object> meta = new HashMap<>();

    try (RepositoryConnection con = _cp.getConnection()) {

      if (datasets != null && "memory".equals(mode))
        for (String s : datasets) {
          log.info("loading dataset " + s);
          InputStream ddl = Loader.open(s);
          RDFFormat format = Rio.getParserFormatForFileName(s).orElse(RDFFormat.RDFXML);
          con.add(ddl, "", format);
        }

      if (ontologies != null) {
        log.info("loading ontologies from " + ontologies);
        RDF4J tmp = new RDF4J() {
          @Override
          RepositoryConnection getConnection() {
            return _cp.getConnection();
          }
        };
        tmp.ID = ID;
        tmp.mode = "memory";
        tmp.datasets = this.ontologies;
        tmp.language = language;
        tmp.namespaces = namespaces;
        return tmp.connectAndCollectMetadata();
      }

      // scan the ontology for property (domain and range info)
      log.info("loading ontologies from database");
      Map<IRI, Set<IRI>> type2props = new HashMap<>();
      Map<IRI, Set<IRI>> prop2types = new HashMap<>();
      for (IRI dr : new IRI[] {RDFS.DOMAIN, RDFS.RANGE}) {
        Map<IRI, Set<IRI>> drs = dr == RDFS.DOMAIN ? type2props : prop2types;
        try (RepositoryResult<Statement> d = con.getStatements(null, dr, null)) {
          while (d.hasNext()) {
            Statement i = d.next();
            if (i.getSubject() instanceof IRI && i.getObject() instanceof IRI) {
              IRI s = dr == RDFS.DOMAIN ? (IRI) i.getObject() : (IRI) i.getSubject();
              IRI o = dr == RDFS.DOMAIN ? (IRI) i.getSubject() : (IRI) i.getObject();
              Set<IRI> set = drs.get(s);
              if (set == null) {
                set = new HashSet<>();
                drs.put(s, set);
              }
              set.add(o);
            }
          }
        }
      }

      // remember subclass tree (no multiple inheritance)
      Map<IRI, Set<IRI>> subclasses = new LinkedHashMap<>();

      // scan the ontology for classes
      for (IRI[] i : new IRI[][] {new IRI[] {RDF.TYPE, OWL.CLASS}, new IRI[] {RDF.TYPE, RDFS.CLASS},
          new IRI[] {RDFS.SUBCLASSOF, null}})
        try (RepositoryResult<Statement> types = con.getStatements(null, i[0], i[1])) {
          while (types.hasNext()) {
            Statement stmt = types.next();
            Resource s = stmt.getSubject();
            if (s instanceof IRI) {

              if (stmt.getObject() instanceof IRI)
                if (stmt.getPredicate().equals(RDFS.SUBCLASSOF)) {
                  Set<IRI> set = subclasses.get(stmt.getObject());
                  if (set == null) {
                    set = new HashSet<>();
                    subclasses.put((IRI) stmt.getObject(), set);
                  }
                  set.add((IRI) s);
                }

              Map<String, Object> table = new HashMap<>();
              table.put("parent", ID);
              table.put("name", s.stringValue());
              table.put("ID", ID + "/" + Escape.encodeTableOrColumnName(s.stringValue()));
              table.put("type", "object");
              Map<String, Object> properties = new LinkedHashMap<>();
              Map<String, Object> id = new HashMap<>();
              id.put("pkpos", 0);
              id.put("createOnly", true);
              id.put("name", "ID");
              id.put("type", "string");
              id.put("format", "uri");
              id.put("errorMessage", "Please enter a valid URI");
              id.put("parent", table.get("ID"));
              id.put("ID", table.get("ID") + "/ID");
              properties.put("ID", id);
              table.put("properties", properties);
              table.put("required", Arrays.asList("ID"));
              meta.put(s.stringValue(), table);

              Set<IRI> props = type2props.get(s);
              if (props != null)
                for (IRI prop : props) {
                  Set<IRI> ranges = prop2types.get(prop);
                  if (ranges != null)
                    if (ranges.size() == 1) {
                      Integer maxcard = getMaxCardinality(prop);
                      addProp("" + table.get("ID"), prop, properties, ranges.iterator().next(),
                          maxcard == null || maxcard > 1);
                    }
                }
            }
          }
        }

      Set<IRI> roots = new HashSet<IRI>(subclasses.keySet());
      for (Set<IRI> sub : subclasses.values())
        roots.removeAll(sub);
      for (IRI root : roots)
        copyProps(root, subclasses, meta);

      log.info("detected " + meta.size() + " classes");

      // scan props using one sample
      log.info("scannning data...");
      for (Entry<String, Object> cls : meta.entrySet()) {
        Map<String, Object> table = (Map<String, Object>) cls.getValue();
        Map<String, Object> properties = (Map<String, Object>) table.get("properties");
        // one query, since the sample can be a blank node which SPARQL endpoints cannot look up
        TupleQuery sample = con.prepareTupleQuery("select ?p ?o where { ?s ?p ?o . "
            + "{ select ?s where { ?s a <" + iri(cls.getKey()) + "> } limit 1 } }");
        try (TupleQueryResult columns = sample.evaluate()) {

          // list of detected props that will be added to / enhances the ontology
          Map<IRI, ColType> cols = new LinkedHashMap<>();
          while (columns.hasNext()) {
            BindingSet column = columns.next();
            IRI predicate = (IRI) column.getValue("p");
            Value object = column.getValue("o");

            if (predicate.equals(RDF.TYPE))
              continue;

            ColType col = cols.get(predicate);
            String lang =
                object instanceof Literal ? ((Literal) object).getLanguage().orElse("") : "";
            if (col != null) {
              // predicate appears again => must be array unless it is a translation
              if (!col.languages.add(lang))
                col.array = true;
            } else {
              col = new ColType();
              col.languages.add(lang);
              col.sample = object;
              col.array = false;
              cols.put(predicate, col);
            }
          }

          for (Entry<IRI, ColType> e : cols.entrySet()) {
            Map<String, Object> property =
                (Map<String, Object>) properties.get(e.getKey().stringValue());
            if (property == null) {
              // prop is not yet in the ontology
              Value value = e.getValue().sample;
              if (value instanceof Literal)
                addProp((String) table.get("ID"), e.getKey(), properties,
                    ((Literal) value).getDatatype(), e.getValue().array);
              else if (value instanceof IRI) {
                IRI t = getType((IRI) value);
                if (t != null)
                  addProp((String) table.get("ID"), e.getKey(), properties, t,
                      e.getValue().array);
              }
            } else {
              // check cardinality
              if (property.get("type").equals("array"))
                if (!e.getValue().array) {
                  // data suggests single value - retract array type
                  Map<String, Object> items = (Map<String, Object>) property.remove("items");
                  property.putAll(items);

                  // change display props also - see addProp below
                  // https://github.com/dashjoin/platform/issues/94
                  property.remove("layout");
                  if (property.remove("displayWith") != null)
                    property.put("displayWith", "fkln");
                }
            }
          }
        }
      }

      setLabels(con, meta);
      setTitles(con, meta);

      log.info("done");
    }
    return meta;
  }

  /**
   * maps rdfs:label to dj-label. skos:prefLabel and other subproperties of rdfs:label defined in the
   * ontology are used if the class has no rdfs:label. Can be changed in the table metadata
   */
  @SuppressWarnings("unchecked")
  void setLabels(RepositoryConnection con, Map<String, Object> meta) {
    Set<String> labels = new LinkedHashSet<>();
    labels.add(RDFS.LABEL.stringValue());
    labels.add(SKOS.PREF_LABEL.stringValue());
    try (RepositoryResult<Statement> i =
        con.getStatements(null, RDFS.SUBPROPERTYOF, RDFS.LABEL)) {
      while (i.hasNext())
        labels.add(i.next().getSubject().stringValue());
    }
    for (Object t : meta.values()) {
      Map<String, Object> table = (Map<String, Object>) t;
      Map<String, Object> properties = (Map<String, Object>) table.get("properties");
      for (String label : labels) {
        Map<String, Object> p = (Map<String, Object>) properties.get(label);
        if (p != null && !"array".equals(p.get("type"))) {
          table.put("dj-label", "${" + label + "}");
          break;
        }
      }
    }
  }

  /**
   * sets the table titles: the rdfs:label of the class, else prefix:name. If the namespace is not
   * known, there is no title and the URI is shown. Columns use the rdfs:label of the property, else
   * the local name (see addProp). Can be changed in the table metadata
   */
  @SuppressWarnings("unchecked")
  void setTitles(RepositoryConnection con, Map<String, Object> meta) throws Exception {
    Map<String, String> prefixes = prefixes(con);
    for (Entry<String, Object> t : meta.entrySet()) {
      List<Value> labels = new ArrayList<>();
      try (RepositoryResult<Statement> i =
          con.getStatements(iri(t.getKey()), RDFS.LABEL, null)) {
        while (i.hasNext())
          labels.add(i.next().getObject());
      }
      labels.sort(Comparator.comparingInt(this::rank));
      String title =
          labels.isEmpty() ? shorten(prefixes, t.getKey()) : labels.get(0).stringValue();
      if (title != null)
        ((Map<String, Object>) t.getValue()).put("title", title);
    }

    List<Map<String, Object>> columns = new ArrayList<>();
    for (Object t : meta.values())
      for (Object p : ((Map<String, Object>) ((Map<String, Object>) t).get("properties")).values())
        if (!"ID".equals(((Map<String, Object>) p).get("name")))
          columns.add((Map<String, Object>) p);
    if (columns.isEmpty())
      return;

    // one query for all, since this can be a remote endpoint
    Map<String, List<Value>> labels = new HashMap<>();
    String uris = columns.stream().map(p -> "<" + iri(p.get("name")) + ">").distinct()
        .collect(Collectors.joining(" "));
    try (TupleQueryResult i = con.prepareTupleQuery("select ?p ?l where { values ?p { " + uris
        + " } ?p <" + RDFS.LABEL + "> ?l }").evaluate()) {
      while (i.hasNext()) {
        BindingSet b = i.next();
        labels.computeIfAbsent(b.getValue("p").stringValue(), k -> new ArrayList<>())
            .add(b.getValue("l"));
      }
    }
    for (Map<String, Object> p : columns) {
      List<Value> l = labels.get(p.get("name"));
      if (l != null) {
        l.sort(Comparator.comparingInt(this::rank));
        p.put("title", l.get(0).stringValue());
      }
    }
  }

  /**
   * known namespaces (uri to prefix), in increasing priority: namespace.json, the ones declared in
   * the data, the database setting
   */
  Map<String, String> prefixes(RepositoryConnection con) throws Exception {
    Map<String, String> res = new HashMap<>();
    try (InputStream in = Loader.open("/model/dj-config/namespace.json")) {
      new ObjectMapper().readTree(in).get("map").fields()
          .forEachRemaining(e -> res.put(e.getValue().asText(), e.getKey()));
    }
    try (RepositoryResult<Namespace> i = con.getNamespaces()) {
      while (i.hasNext()) {
        Namespace ns = i.next();
        // the default namespace has no name that could be shown
        if (!ns.getPrefix().isEmpty())
          res.put(ns.getName(), ns.getPrefix());
      }
    }
    if (namespaces != null)
      for (String ns : namespaces) {
        String[] parts = ns.trim().split("=", 2);
        if (parts.length != 2)
          throw new Exception("namespaces must be a list of prefix=uri: " + ns);
        res.put(parts[1], parts[0]);
      }
    return res;
  }

  /**
   * prefix:name or null if the namespace is not known
   */
  static String shorten(Map<String, String> prefixes, String uri) {
    int pos = Math.max(uri.lastIndexOf('#'), uri.lastIndexOf('/')) + 1;
    String prefix = prefixes.get(uri.substring(0, pos));
    return prefix == null || pos == uri.length() ? null : prefix + ":" + uri.substring(pos);
  }

  void addProp(String tableID, IRI prop, Map<String, Object> properties, IRI datatype,
      boolean array) {
    String name = prop.stringValue();
    Map<String, Object> p = new HashMap<>();
    p.put("name", name);

    Map<String, Object> ap;
    if (array) {
      ap = new HashMap<>();
      p.put("items", ap);
      p.put("type", "array");
    } else
      ap = p;

    String type = datatype.stringValue();
    if (type.startsWith("http://www.w3.org/2001/XMLSchema#")) {
      if ("http://www.w3.org/2001/XMLSchema#integer".equals(type))
        ap.put("type", "integer");
      else if ("http://www.w3.org/2001/XMLSchema#positiveInteger".equals(type))
        ap.put("type", "integer");
      else if ("http://www.w3.org/2001/XMLSchema#nonNegativeInteger".equals(type))
        ap.put("type", "integer");
      else if ("http://www.w3.org/2001/XMLSchema#gYear".equals(type))
        ap.put("type", "integer");
      else if ("http://www.w3.org/2001/XMLSchema#decimal".equals(type))
        ap.put("type", "number");
      else if ("http://www.w3.org/2001/XMLSchema#boolean".equals(type))
        ap.put("type", "boolean");
      else if ("http://www.w3.org/2001/XMLSchema#double".equals(type))
        ap.put("type", "number");
      else if ("http://www.w3.org/2001/XMLSchema#float".equals(type))
        ap.put("type", "number");
      else if ("http://www.w3.org/2001/XMLSchema#date".equals(type)) {
        ap.put("widget", "date");
        ap.put("type", "string");
      } else if ("http://www.w3.org/2001/XMLSchema#anyURI".equals(type))
        ap.put("type", "string");
      else if ("http://www.w3.org/2001/XMLSchema#string".equals(type))
        ap.put("type", "string");
      else if ("http://www.w3.org/2001/XMLSchema#dateTime".equals(type))
        ap.put("type", "string");
      else if ("http://www.w3.org/2001/XMLSchema#gYearMonth".equals(type))
        ap.put("type", "string");
      else if ("http://www.w3.org/2001/XMLSchema#gMonthDay".equals(type))
        ap.put("type", "string");
      else if ("http://www.w3.org/2001/XMLSchema#Literal".equals(type))
        ap.put("type", "string");
      else {
        ap.put("type", "string");
        log.warning("unknown type: " + type);
      }
    } else if (RDF.LANGSTRING.equals(datatype) || RDFS.LITERAL.equals(datatype))
      ap.put("type", "string");
    else {
      ap.put("type", "string");
      ap.put("ref", ID + "/" + Escape.encodeTableOrColumnName(type) + "/ID");
      if (array) {
        // in a first step, arrays of URIs are shown using "array-select"
        // this allows deleting array items and makes for a nice / space saving visualization
        // in a next step, we'll add proper array edit capability
        // https://github.com/dashjoin/platform/issues/94
        p.put("layout", "select");
        p.put("displayWith", "localName");
      } else
        // single keys are editable with the key lookup + localname
        ap.put("displayWith", "fkln");
      ap.put("format", "uri");
      ap.put("errorMessage", "Please enter a valid URI");
    }

    p.put("title", prop.getLocalName());
    p.put("parent", tableID);
    p.put("ID", tableID + "/" + Escape.encodeTableOrColumnName(name));
    properties.put(name, p);
  }

  static class ColType {
    public Set<String> languages = new HashSet<>();
    public boolean array;
    public Value sample;
  }

  @SuppressWarnings("unchecked")
  void copyProps(IRI cls, Map<IRI, Set<IRI>> subclasses, Map<String, Object> meta) {
    if (subclasses.containsKey(cls))
      for (IRI sub : subclasses.get(cls)) {
        Map<String, Object> table = (Map<String, Object>) meta.get(cls.stringValue());
        Map<String, Object> subtable = (Map<String, Object>) meta.get(sub.stringValue());
        if (table == null || subtable == null)
          continue;
        Map<String, Object> properties = (Map<String, Object>) table.get("properties");
        Map<String, Object> subproperties = (Map<String, Object>) subtable.get("properties");

        Set<String> p = new HashSet<>(properties.keySet());
        p.removeAll(subproperties.keySet());

        for (String add : p) {
          Map<String, Object> map = new LinkedHashMap<>((Map<String, Object>) properties.get(add));
          map.put("name", add);
          map.put("parent", ID + "/" + Escape.encodeTableOrColumnName(sub.stringValue()));
          map.put("ID", ID + "/" + Escape.encodeTableOrColumnName(sub.stringValue()) + "/"
              + Escape.encodeTableOrColumnName(add));
          subproperties.put(add, map);
        }

        copyProps(sub, subclasses, meta);
      }
  }

  public IRI getType(Resource iri) {

    // BNode references not supported by SPARQL end-points
    if ("client".equals(mode) && iri instanceof BNode)
      return null;

    try (RepositoryConnection con = getConnection()) {
      try (RepositoryResult<Statement> out = con.getStatements(iri, RDF.TYPE, null)) {
        IRI fallback = null;
        while (out.hasNext()) {
          Value s = out.next().getObject();
          if (s instanceof IRI) {
            if (fallback == null)
              fallback = (IRI) s;
            String table = string((IRI) s);
            if (tables != null && tables.containsKey(table))
              return (IRI) s;
          }
        }
        return fallback;
      }
    }
  }

  public Integer getMaxCardinality(Resource iri) {
    try (RepositoryConnection con = getConnection()) {
      try (RepositoryResult<Statement> out = con.getStatements(iri, OWL.MAXCARDINALITY, null)) {
        while (out.hasNext()) {
          Value s = out.next().getObject();
          if (s instanceof Literal)
            return ((Literal) s).intValue();
        }
      }
    }
    return null;
  }

  /**
   * we cannot link to blank nodes, use a valid IRI in the neighborhood
   */
  public IRI getIRI(BNode bnode) {

    // BNode references not supported by SPARQL end-points
    if ("client".equals(mode))
      return null;

    try (RepositoryConnection con = getConnection()) {
      try (RepositoryResult<Statement> out = con.getStatements(null, null, bnode)) {
        while (out.hasNext()) {
          Value s = out.next().getSubject();
          if (s instanceof IRI)
            return (IRI) s;
        }
      }
    }
    return null;
  }

  @Override
  public SchemaChange getSchemaChange() {
    return new RDF4JSchemaChange(this);
  }
}
