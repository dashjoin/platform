package org.dashjoin.service.rdf4j;

import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.dashjoin.model.AbstractDatabase;
import org.dashjoin.model.Property;
import org.dashjoin.model.QueryMeta;
import org.dashjoin.model.Table;
import org.dashjoin.service.Data.Choice;
import org.dashjoin.service.Data.Origin;
import org.dashjoin.service.QueryEditorInternal;
import org.dashjoin.service.ddl.SchemaChange;
import org.dashjoin.util.Escape;
import org.dashjoin.util.Loader;
import org.dashjoin.util.MapUtil;
import org.dashjoin.util.Template;
import org.eclipse.rdf4j.common.exception.RDF4JException;
import org.eclipse.rdf4j.model.BNode;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Namespace;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.datatypes.XMLDatatypeUtil;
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
import org.eclipse.rdf4j.rio.helpers.NTriplesUtil;
import org.eclipse.rdf4j.sail.memory.MemoryStore;
import org.eclipse.rdf4j.sail.nativerdf.NativeStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * RDF4J implementation
 */
public class RDF4J extends AbstractDatabase {
  private static final Logger log = Logger.getLogger(RDF4J.class.getName());

  public List<String> datasets;

  /**
   * defines the ontology completely, the one in the database and its data are not inspected
   */
  public List<String> ontologies;

  /**
   * statements that are added to the ontology in the database. A label, range, or cardinality
   * defined here replaces the one in the database
   */
  public List<String> hints;

  /**
   * number of records per class that are inspected to detect columns and lists
   */
  static final int SAMPLE_SIZE = 100;

  /**
   * timeout per class in seconds
   */
  static final int SAMPLE_TIMEOUT = 30;

  /**
   * seconds to wait for a key lookup, unless autocomplete-timeout-ms is set
   */
  static final int KEYS_TIMEOUT = 30;

  /**
   * special queries that write into a named graph (context), see writeContext
   */
  static final String REPLACE_CONTEXT = "replaceContext";

  static final String ADD_TO_CONTEXT = "addToContext";

  static final Pattern TIMEZONE = Pattern.compile("(Z|[+-]\\d\\d:\\d\\d)$");

  /**
   * a column in dj-label, see Template
   */
  static final Pattern LABEL_VARIABLE = Pattern.compile("\\$\\{(.+?)\\}");

  /**
   * stop inspecting records if this many classes fail in a row, so that connecting does not take
   * forever
   */
  static final int MAX_SAMPLE_FAILURES = 3;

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
  ValueFactory vf = SimpleValueFactory.getInstance();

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
      IRI type = literal.getDatatype();
      String s = literal.stringValue();
      try {
        if (XMLDatatypeUtil.isIntegerDatatype(type))
          return number(literal.integerValue());
        if (XSD.DECIMAL.equals(type))
          return literal.decimalValue();
        if (XMLDatatypeUtil.isFloatingPointDatatype(type))
          return literal.doubleValue();
        if (XSD.BOOLEAN.equals(type))
          return literal.booleanValue();
        if (XSD.GYEAR.equals(type))
          // the column's type is integer, see addProp
          return literal.calendarValue().getYear();
      } catch (IllegalArgumentException e) {
        // not a valid value of this type
        return s;
      }
      // dates are strings: a point in time would depend on the time zone of the server
      return XSD.DATE.equals(type) ? TIMEZONE.matcher(s).replaceFirst("") : s;
    } else
      return string((Resource) object);
  }

  /**
   * the smallest type that holds the number
   */
  static Number number(BigInteger i) {
    return i.bitLength() < 32 ? (Number) i.intValue() : i.bitLength() < 64 ? i.longValue() : i;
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
    if (o instanceof BigInteger)
      return vf.createLiteral((BigInteger) o);
    if (o instanceof BigDecimal)
      return vf.createLiteral((BigDecimal) o);
    throw new RuntimeException("Not implemented");
  }

  /**
   * the datatype of the column (see addProp), null if it is not known or a text
   */
  static IRI datatype(Property p) {
    if (p == null || p.dbType == null)
      return null;
    IRI type = SimpleValueFactory.getInstance().createIRI(XSD.NAMESPACE, p.dbType);
    return XSD.STRING.equals(type) || !XMLDatatypeUtil.isBuiltInDatatype(type) ? null : type;
  }

  /**
   * JSON has no dates and only one type of number: use the datatype of the column
   */
  Literal literal(Property p, Object o) {
    IRI type = datatype(p);
    if (type == null || o == null || o instanceof List || o instanceof Map || o instanceof Date)
      return literal(o);
    String s = ("" + o).trim();
    try {
      if (XMLDatatypeUtil.isIntegerDatatype(type))
        s = new BigDecimal(s).toBigIntegerExact().toString();
      else if (XSD.DECIMAL.equals(type))
        s = new BigDecimal(s).toPlainString();
      else if (XSD.GYEAR.equals(type) && o instanceof Number)
        s = String.format("%04d", ((Number) o).intValue());
      else if (XSD.DATE.equals(type))
        // the time is not part of the value
        s = s.replaceFirst("^(-?\\d{4,}-\\d\\d-\\d\\d)T.*$", "$1");
      else if (XSD.DATETIME.equals(type))
        // the seconds are required
        s = s.replaceFirst("^(-?\\d{4,}-\\d\\d-\\d\\d)$", "$1T00:00")
            .replaceFirst("(T\\d\\d:\\d\\d)(Z|[+-]\\d\\d:\\d\\d)?$", "$1:00$2");
    } catch (ArithmeticException | NumberFormatException e) {
      throw new IllegalArgumentException(invalid(p, o), e);
    }
    if (!XMLDatatypeUtil.isValidValue(s, type))
      throw new IllegalArgumentException(invalid(p, o));
    return vf.createLiteral(s, type);
  }

  static String invalid(Property p, Object o) {
    return "Not a valid " + p.dbType + ": " + o + (p.name == null ? "" : ", column: " + p.name);
  }

  @Override
  public List<Map<String, Object>> query(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    String query = info.query == null ? null : info.query.trim();
    if (REPLACE_CONTEXT.equals(query) || ADD_TO_CONTEXT.equals(query))
      return List.of(MapUtil.of("records",
          writeContext(arguments, REPLACE_CONTEXT.equals(query))));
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
      Map<String, List<Value>> values = values(m, object);
      con.add(subject, RDF.TYPE, iri(m));
      for (Entry<String, List<Value>> entry : values.entrySet())
        for (Value v : entry.getValue())
          con.add(subject, iri(entry.getKey()), v);
    }
  }

  /**
   * writes records into a context. This is a single transaction: nothing is changed if one of the
   * records is not valid
   * 
   * @param arguments context: URI of the context, data: map of table names to records
   * @param replace whether to delete the previous contents of the context
   * @return the number of records
   */
  int writeContext(Map<String, Object> arguments, boolean replace) throws Exception {
    Object name = arguments == null ? null : arguments.get("context");
    if (!(name instanceof String) || ((String) name).isBlank())
      throw new IllegalArgumentException("Please provide the argument context");
    if (!(arguments.get("data") instanceof Map))
      throw new IllegalArgumentException(
          "Please provide the argument data: {table: [records]}");

    int count = 0;
    IRI context = iri(name);
    try (RepositoryConnection con = getConnection()) {
      con.begin();
      try {
        if (replace)
          con.clear(context);
        for (Entry<?, ?> e : ((Map<?, ?>) arguments.get("data")).entrySet()) {
          Table m = tables.get(e.getKey());
          if (m == null || m.name == null)
            throw new IllegalArgumentException("Table not found: " + e.getKey());
          // JSONata turns a list with one record into the record
          for (Object row : e.getValue() instanceof List ? (List<?>) e.getValue()
              : Collections.singletonList(e.getValue())) {
            if (row == null)
              continue;
            if (!(row instanceof Map))
              throw new IllegalArgumentException("Not a record: " + row);
            @SuppressWarnings("unchecked")
            Map<String, Object> object = new LinkedHashMap<>((Map<String, Object>) row);
            if (object.get("ID") == null)
              throw new IllegalArgumentException("URI must be specified via the ID property");
            try {
              cast(m, object);
              IRI subject = iri(object.get("ID"));
              con.add(subject, RDF.TYPE, iri(m), context);
              for (Entry<String, List<Value>> entry : values(m, object).entrySet())
                for (Value v : entry.getValue())
                  con.add(subject, iri(entry.getKey()), v, context);
            } catch (IllegalArgumentException ex) {
              throw new IllegalArgumentException(object.get("ID") + ": " + ex.getMessage(), ex);
            }
            count++;
          }
        }
        con.commit();
      } finally {
        if (con.isActive())
          con.rollback();
      }
    }
    return count;
  }

  Value value(Table m, String key, Object o) {
    if (RDF.TYPE.stringValue().equals(key))
      return iri(o);
    Property p = m.properties.get(key);
    if (p != null && p.items != null)
      p = p.items;
    if (p != null && (p.ref != null || "uri".equals(p.format)))
      return iri(o);
    else
      return literal(p, o);
  }

  /**
   * the values of a column, empty for null
   */
  List<Value> values(Table m, String key, Object o) {
    List<Value> res = new ArrayList<>();
    if (o instanceof List) {
      for (Object i : (List<?>) o)
        res.add(value(m, key, i));
    } else if (o != null)
      res.add(value(m, key, o));
    return res;
  }

  /**
   * the values of all columns, computed before anything is written: an invalid value must not leave a
   * partly written record
   */
  Map<String, List<Value>> values(Table m, Map<String, Object> object) {
    Map<String, List<Value>> res = new LinkedHashMap<>();
    for (Entry<String, Object> e : object.entrySet())
      if (!e.getKey().equals("ID"))
        res.put(e.getKey(), values(m, e.getKey(), e.getValue()));
    return res;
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
          for (Entry<String, List<Value>> entry : values(schema, object).entrySet()) {
            if (RDF.TYPE.stringValue().equals(entry.getKey())) {
              updateTypes(con, schema, subject, entry.getValue());
              continue;
            }
            if (updateTranslation(con, schema, subject, entry.getKey(),
                object.get(entry.getKey())))
              continue;
            con.remove(subject, iri(entry.getKey()), null);
            for (Value v : entry.getValue())
              con.add(subject, iri(entry.getKey()), v);
          }
          return true;
        }
      }
    }
    return false;
  }

  /**
   * replaces the other types of the record. They are the ones read shows: the type of the table is
   * kept, since the record would disappear from it, as well as blank nodes
   */
  void updateTypes(RepositoryConnection con, Table schema, IRI subject, List<Value> value) {
    Set<Value> types = new LinkedHashSet<>(value);
    List<Statement> old = new ArrayList<>();
    try (RepositoryResult<Statement> i = con.getStatements(subject, RDF.TYPE, null)) {
      while (i.hasNext())
        old.add(i.next());
    }
    for (Statement s : old)
      if (!(s.getObject() instanceof BNode) && !s.getObject().equals(iri(schema))
          && !types.remove(s.getObject()))
        con.remove(subject, RDF.TYPE, s.getObject());
    for (Value type : types)
      con.add(subject, RDF.TYPE, type);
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
    if (!(value instanceof String) || p == null || p.ref != null || "uri".equals(p.format)
        || "array".equals(p.type) || datatype(p) != null)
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
    String select = group ? "?s (" + (descending ? "max" : "min") + "(?v) as ?sort)" : "distinct ?s";
    String w = where(s, arguments);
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

  /**
   * SPARQL patterns that restrict ?s to the records with these column values
   */
  String where(Table s, Map<String, Object> arguments) {
    String w = "";
    int n = 0;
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
        if (ref == null) {
          // earlier versions did not use the datatype of the column: find these values, too
          Set<String> values = new LinkedHashSet<>();
          try {
            values.add(NTriplesUtil
                .toNTriplesString(literal(prop.items == null ? prop : prop.items, a.getValue())));
          } catch (IllegalArgumentException e) {
            // there is no such value
          }
          values.add(NTriplesUtil.toNTriplesString(literal(a.getValue())));
          String v = "?f" + n++;
          w = w + (values.size() == 1
              ? " . ?s <" + iri(a.getKey()) + "> " + values.iterator().next()
              : " . values " + v + " { " + String.join(" ", values) + " } ?s <" + iri(a.getKey())
                  + "> " + v);
        }
        else
          w = w + " . ?s <" + iri(a.getKey()) + "> <" + iri(a.getValue()) + ">";
      }
    return w;
  }

  /**
   * the records whose label (without a label: the key) contains the prefix. The database filters,
   * since a table can have millions of records
   */
  @Override
  public List<Choice> keys(Table s, String prefix, Integer limit, Map<String, Object> arguments)
      throws Exception {
    if (limit == null)
      return super.keys(s, prefix, limit, arguments);

    // the label as a SPARQL expression, see Template.replace
    Set<String> columns = new LinkedHashSet<>();
    String optional = "";
    List<String> parts = new ArrayList<>();
    if (s.djLabel != null) {
      Matcher m = LABEL_VARIABLE.matcher(s.djLabel);
      int pos = 0;
      while (m.find()) {
        parts.add(quote(s.djLabel.substring(pos, m.start())));
        pos = m.end();
        String column = m.group(1);
        if ("ID".equals(column))
          parts.add("str(?s)");
        else if (s.properties.containsKey(column)) {
          String v = "?v" + columns.size();
          if (columns.add(column))
            optional = optional + " optional { ?s <" + iri(column) + "> " + v + " }";
          else
            v = "?v" + new ArrayList<>(columns).indexOf(column);
          // a label that is just an empty column shows the key
          parts.add("coalesce(str(" + v + "), "
              + (m.group().equals(s.djLabel) ? "str(?s)" : quote(m.group())) + ")");
        } else
          parts.add(m.group().equals(s.djLabel) ? "str(?s)" : quote(m.group()));
      }
      parts.add(quote(s.djLabel.substring(pos)));
    }
    String label = parts.isEmpty() ? "str(?s)" : "concat(" + String.join(", ", parts) + ")";
    boolean filter = prefix != null && !prefix.isEmpty();

    // blank nodes have no key. Some more than needed: a label can match in a language that is not
    // shown
    String query = "select distinct ?s where { ?s a <" + iri(s) + "> " + where(s, arguments)
        + (filter ? " ." + optional : "") + " filter(isIRI(?s)"
        + (filter ? " && contains(lcase(" + label + "), " + quote(prefix.toLowerCase()) + ")" : "")
        + ") } limit " + (filter ? 2 * limit : limit);

    List<Choice> res = new ArrayList<>();
    try (RepositoryConnection con = getConnection()) {
      Map<String, Map<String, Object>> table = new LinkedHashMap<>();
      TupleQuery tq = con.prepareTupleQuery(query);
      Integer timeout =
          services == null ? null : services.getConfig().getAutocompleteTimeoutMs();
      tq.setMaxExecutionTime(timeout == null ? KEYS_TIMEOUT : Math.max(1, timeout / 1000));
      try (TupleQueryResult i = tq.evaluate()) {
        while (i.hasNext()) {
          Resource subject = (Resource) i.next().getValue("s");
          getRow(table, string(subject), subject);
        }
      }

      if (!table.isEmpty() && !columns.isEmpty()) {
        tq = con.prepareTupleQuery("select ?s ?p ?o where { values ?s { " + iris(table.keySet())
            + " } values ?p { " + iris(columns) + " } ?s ?p ?o }");
        List<BindingSet> rows = new ArrayList<>();
        try (TupleQueryResult i = tq.evaluate()) {
          while (i.hasNext())
            rows.add(i.next());
        }
        // preferred language first, see add
        rows.sort(Comparator.comparingInt(x -> rank(x.getValue("o"))));
        for (BindingSet x : rows)
          add(s, table.get(x.getValue("s").stringValue()), (IRI) x.getValue("p"), x.getValue("o"),
              false);
      }

      for (Map<String, Object> row : table.values()) {
        Object name = s.djLabel == null ? null : Template.replace(s.djLabel, row);
        Choice choice = new Choice();
        choice.value = row.get("ID");
        choice.name = "" + (name == null ? choice.value : name);
        if (res.size() < limit
            && (!filter || choice.name.toLowerCase().contains(prefix.toLowerCase())))
          res.add(choice);
      }
    }
    return res;
  }

  /**
   * SPARQL string literal
   */
  static String quote(String s) {
    return '"' + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        .replace("\r", "\\r") + '"';
  }

  String iris(Set<String> uris) {
    return uris.stream().map(u -> "<" + iri(u) + ">").collect(Collectors.joining(" "));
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
   * kept: callers add them in the order of rank. Links to blank nodes are omitted: their IDs are only
   * valid within one query result, so the record cannot be opened and has no label
   */
  void add(Table table, Map<String, Object> res, IRI predicate, Value value, boolean addType) {

    if (value instanceof BNode)
      return;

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
        load(con, datasets);

      Repository ontology = new SailRepository(new MemoryStore());
      try (RepositoryConnection onto = ontology.getConnection()) {
        if (ontologies != null) {
          log.info("loading ontologies from " + ontologies);
          load(onto, ontologies);
        } else {
          log.info("loading ontologies from database");
          copyOntology(con, onto);
        }
        if (hints != null) {
          log.info("loading hints from " + hints);
          addHints(onto);
        }
        collectMetadata(onto, ontologies != null ? onto : con, meta);
      } finally {
        ontology.shutDown();
      }
    }
    return meta;
  }

  void load(RepositoryConnection con, List<String> resources) throws Exception {
    for (String s : resources) {
      log.info("loading " + s);
      try (InputStream in = Loader.open(s)) {
        con.add(in, "", Rio.getParserFormatForFileName(s).orElse(RDFFormat.RDFXML));
      }
    }
  }

  /**
   * copies the ontology to memory, since the database can be a remote endpoint where every lookup is
   * a request
   */
  void copyOntology(RepositoryConnection con, RepositoryConnection onto) {
    for (IRI[] i : new IRI[][] {{RDFS.DOMAIN, null}, {RDFS.RANGE, null}, {RDFS.SUBCLASSOF, null},
        {RDFS.SUBPROPERTYOF, null}, {OWL.MAXCARDINALITY, null}, {RDF.TYPE, OWL.CLASS},
        {RDF.TYPE, RDFS.CLASS}, {RDF.TYPE, OWL.FUNCTIONALPROPERTY}})
      try (RepositoryResult<Statement> r = con.getStatements(null, i[0], i[1])) {
        onto.add(r);
      }
    try (RepositoryResult<Namespace> i = con.getNamespaces()) {
      while (i.hasNext()) {
        Namespace ns = i.next();
        onto.setNamespace(ns.getPrefix(), ns.getName());
      }
    }
  }

  /**
   * a hint about the label, range, or cardinality replaces what the database says
   */
  void addHints(RepositoryConnection onto) throws Exception {
    Repository repo = new SailRepository(new MemoryStore());
    try (RepositoryConnection con = repo.getConnection()) {
      load(con, hints);
      try (RepositoryResult<Statement> i = con.getStatements(null, null, null)) {
        while (i.hasNext()) {
          Statement s = i.next();
          if (s.getPredicate().equals(RDFS.RANGE) || s.getPredicate().equals(RDFS.LABEL))
            onto.remove(s.getSubject(), s.getPredicate(), null);
          if (s.getPredicate().equals(OWL.MAXCARDINALITY)
              || s.getObject().equals(OWL.FUNCTIONALPROPERTY)) {
            onto.remove(s.getSubject(), OWL.MAXCARDINALITY, null);
            onto.remove(s.getSubject(), RDF.TYPE, OWL.FUNCTIONALPROPERTY);
          }
        }
      }
      try (RepositoryResult<Statement> i = con.getStatements(null, null, null)) {
        onto.add(i);
      }
      try (RepositoryResult<Namespace> i = con.getNamespaces()) {
        while (i.hasNext()) {
          Namespace ns = i.next();
          onto.setNamespace(ns.getPrefix(), ns.getName());
        }
      }
    } finally {
      repo.shutDown();
    }
  }

  /**
   * @param con the ontology
   * @param data the records to sample
   */
  @SuppressWarnings("unchecked")
  void collectMetadata(RepositoryConnection con, RepositoryConnection data,
      Map<String, Object> meta) throws Exception {

    // scan the ontology for property (domain and range info)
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

    Map<String, Set<String>> superclasses = new HashMap<>();

    // scan the ontology for classes
    for (IRI[] i : new IRI[][] {new IRI[] {RDF.TYPE, OWL.CLASS}, new IRI[] {RDF.TYPE, RDFS.CLASS},
        new IRI[] {RDFS.SUBCLASSOF, null}})
      try (RepositoryResult<Statement> types = con.getStatements(null, i[0], i[1])) {
        while (types.hasNext()) {
          Statement stmt = types.next();
          Resource s = stmt.getSubject();
          if (s instanceof IRI) {

            if (stmt.getObject() instanceof IRI)
              if (stmt.getPredicate().equals(RDFS.SUBCLASSOF))
                superclasses.computeIfAbsent(s.stringValue(), k -> new LinkedHashSet<>())
                    .add(stmt.getObject().stringValue());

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
                    Integer maxcard = getMaxCardinality(con, prop);
                    addProp("" + table.get("ID"), prop, properties, ranges.iterator().next(),
                        maxcard == null || maxcard > 1);
                  }
              }
          }
        }
      }

    for (String cls : meta.keySet())
      inheritProps(cls, superclasses, meta);

    log.info("detected " + meta.size() + " classes");

    log.info("scanning data...");
    int failures = 0;
    for (Entry<String, Object> cls : meta.entrySet())
      try {
        sample(con, data, (Map<String, Object>) cls.getValue(), superclasses, meta);
        failures = 0;
      } catch (RDF4JException e) {
        // e.g. a timeout: use what the ontology and the hints define
        log.log(Level.WARNING, "cannot inspect the records of " + cls.getKey(), e);
        if (++failures == MAX_SAMPLE_FAILURES) {
          log.warning("giving up inspecting records, the ontology might be incomplete");
          break;
        }
      }

    removeUnknownRefs(meta);
    if (ontologies == null)
      copyLabels(data, con, meta);
    setLabels(con, meta);
    setTitles(con, meta);

    log.info("done");
  }

  /**
   * adds the properties of all superclasses, the closest ones first. Superclasses that are not in the
   * ontology themselves are followed, too
   */
  @SuppressWarnings("unchecked")
  void inheritProps(String cls, Map<String, Set<String>> superclasses, Map<String, Object> meta) {
    Map<String, Object> table = (Map<String, Object>) meta.get(cls);
    Map<String, Object> properties = (Map<String, Object>) table.get("properties");
    for (String sup : ancestors(cls, superclasses)) {
      Map<String, Object> suptable = (Map<String, Object>) meta.get(sup);
      if (suptable != null)
        for (Entry<String, Object> e : ((Map<String, Object>) suptable.get("properties"))
            .entrySet())
          if (!properties.containsKey(e.getKey())) {
            Map<String, Object> p = new LinkedHashMap<>((Map<String, Object>) e.getValue());
            // sampling can change the type of the items per class
            if (p.get("items") != null)
              p.put("items", new HashMap<>((Map<String, Object>) p.get("items")));
            p.put("parent", table.get("ID"));
            p.put("ID", table.get("ID") + "/" + Escape.encodeTableOrColumnName(e.getKey()));
            properties.put(e.getKey(), p);
          }
    }
  }

  /**
   * direct and indirect superclasses, the closest ones first
   */
  static Set<String> ancestors(String cls, Map<String, Set<String>> superclasses) {
    Set<String> res = new LinkedHashSet<>();
    List<String> todo = new ArrayList<>(superclasses.getOrDefault(cls, Set.of()));
    for (int i = 0; i < todo.size(); i++)
      if (!todo.get(i).equals(cls) && res.add(todo.get(i)))
        todo.addAll(superclasses.getOrDefault(todo.get(i), Set.of()));
    return res;
  }

  /**
   * inspects some records of the class: adds the columns that are not in the ontology and detects
   * whether a column is a list, unless the ontology defines it
   */
  @SuppressWarnings("unchecked")
  void sample(RepositoryConnection onto, RepositoryConnection data, Map<String, Object> table,
      Map<String, Set<String>> superclasses, Map<String, Object> meta) {

    // one query, since a record can be a blank node which SPARQL endpoints cannot look up
    TupleQuery query = data.prepareTupleQuery("select distinct ?s ?p ?o where { ?s ?p ?o . "
        + "{ select distinct ?s where { ?s a <" + iri(table.get("name")) + "> } limit "
        + SAMPLE_SIZE + " } }");
    query.setMaxExecutionTime(SAMPLE_TIMEOUT);
    Set<Value> records = new HashSet<>();
    Map<IRI, ColType> cols = new LinkedHashMap<>();
    try (TupleQueryResult i = query.evaluate()) {
      while (i.hasNext()) {
        BindingSet row = i.next();
        records.add(row.getValue("s"));
        IRI predicate = (IRI) row.getValue("p");
        Value object = row.getValue("o");
        if (predicate.equals(RDF.TYPE))
          continue;
        ColType col = cols.computeIfAbsent(predicate, k -> new ColType());
        // prefer a value whose type can be determined
        if (col.sample == null || col.sample instanceof BNode)
          col.sample = object;
        // predicate appears again => must be array unless it is a translation
        String lang = object instanceof Literal ? ((Literal) object).getLanguage().orElse("") : "";
        if (!col.languages.computeIfAbsent(row.getValue("s"), k -> new HashSet<>()).add(lang))
          col.array = true;
      }
    }

    Map<String, Object> properties = (Map<String, Object>) table.get("properties");
    Map<Value, IRI> types = types(data, cols, properties, superclasses, meta);
    for (Entry<IRI, ColType> e : cols.entrySet()) {
      ColType col = e.getValue();
      Integer maxcard = getMaxCardinality(onto, e.getKey());

      // a single value needs some evidence: a wrong list is inconvenient, a wrong single value hides
      // data
      boolean single =
          !col.array && (col.languages.size() > 1 || records.size() < SAMPLE_SIZE);

      Map<String, Object> property =
          (Map<String, Object>) properties.get(e.getKey().stringValue());
      if (property == null) {
        IRI type = null;
        if (onto.hasStatement(e.getKey(), RDFS.RANGE, null, false))
          try (RepositoryResult<Statement> r =
              onto.getStatements(e.getKey(), RDFS.RANGE, null)) {
            Value range = r.next().getObject();
            // several ranges: use the data
            if (range instanceof IRI && !r.hasNext())
              type = (IRI) range;
          }
        if (type == null)
          type = col.sample instanceof Literal ? ((Literal) col.sample).getDatatype()
              : types.get(col.sample);
        if (type != null)
          addProp((String) table.get("ID"), e.getKey(), properties, type,
              maxcard == null ? !single : maxcard > 1);
      } else if (maxcard == null && single && "array".equals(property.get("type"))) {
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

  /**
   * looks up the types of the sampled links in one query. If there are several, the most specific one
   * in the ontology is used
   */
  Map<Value, IRI> types(RepositoryConnection data, Map<IRI, ColType> cols,
      Map<String, Object> properties, Map<String, Set<String>> superclasses,
      Map<String, Object> meta) {
    Map<Value, IRI> res = new HashMap<>();
    String iris = cols.entrySet().stream()
        .filter(e -> !properties.containsKey(e.getKey().stringValue()))
        .map(e -> e.getValue().sample).filter(v -> v instanceof IRI)
        .map(v -> "<" + v.stringValue() + ">").distinct().collect(Collectors.joining(" "));
    if (!iris.isEmpty())
      try (TupleQueryResult i = data.prepareTupleQuery(
          "select ?o ?t where { values ?o { " + iris + " } ?o a ?t }").evaluate()) {
        while (i.hasNext()) {
          BindingSet row = i.next();
          if (row.getValue("t") instanceof IRI) {
            IRI type = (IRI) row.getValue("t");
            IRI old = res.get(row.getValue("o"));
            if (old == null || meta.containsKey(type.stringValue())
                && (!meta.containsKey(old.stringValue()) || ancestors(type.stringValue(),
                    superclasses).contains(old.stringValue())))
              res.put(row.getValue("o"), type);
          }
        }
      }
    // blank nodes: not supported by SPARQL endpoints
    for (ColType col : cols.values())
      if (col.sample instanceof BNode) {
        IRI type = "client".equals(mode) ? null : getType(data, (BNode) col.sample);
        if (type != null)
          res.put(col.sample, type);
      }
    return res;
  }

  /**
   * links to a class that is not a table (e.g. foaf:Document) are shown as a plain URI
   */
  @SuppressWarnings("unchecked")
  void removeUnknownRefs(Map<String, Object> meta) {
    Set<Object> ids = new HashSet<>();
    for (Object t : meta.values())
      ids.add(((Map<String, Object>) t).get("ID") + "/ID");
    for (Object t : meta.values())
      for (Object o : ((Map<String, Object>) ((Map<String, Object>) t).get("properties"))
          .values()) {
        Map<String, Object> p = (Map<String, Object>) o;
        Map<String, Object> items =
            p.get("items") == null ? p : (Map<String, Object>) p.get("items");
        if (items.get("ref") != null && !ids.contains(items.get("ref"))) {
          items.remove("ref");
          p.remove("displayWith");
          p.remove("layout");
        }
      }
  }

  /**
   * copies the labels of all classes and properties that have none in the ontology yet
   */
  @SuppressWarnings("unchecked")
  void copyLabels(RepositoryConnection data, RepositoryConnection onto,
      Map<String, Object> meta) {
    Set<String> uris = new LinkedHashSet<>(meta.keySet());
    for (Object t : meta.values())
      uris.addAll(((Map<String, Object>) ((Map<String, Object>) t).get("properties")).keySet());
    uris.remove("ID");
    uris.removeIf(u -> onto.hasStatement(iri(u), RDFS.LABEL, null, false));
    List<String> list = new ArrayList<>(uris);
    for (int from = 0; from < list.size(); from += 500) {
      String values = list.subList(from, Math.min(from + 500, list.size())).stream()
          .map(u -> "<" + iri(u) + ">").collect(Collectors.joining(" "));
      try (TupleQueryResult i = data.prepareTupleQuery("select ?s ?l where { values ?s { "
          + values + " } ?s <" + RDFS.LABEL + "> ?l }").evaluate()) {
        while (i.hasNext()) {
          BindingSet b = i.next();
          onto.add((Resource) b.getValue("s"), RDFS.LABEL, b.getValue("l"));
        }
      }
    }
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
      // used when writing, see literal
      ap.put("dbType", datatype.getLocalName());
      if (XMLDatatypeUtil.isIntegerDatatype(datatype) || XSD.GYEAR.equals(datatype))
        ap.put("type", "integer");
      else if (XSD.DECIMAL.equals(datatype) || XMLDatatypeUtil.isFloatingPointDatatype(datatype))
        ap.put("type", "number");
      else if (XSD.BOOLEAN.equals(datatype))
        ap.put("type", "boolean");
      else {
        ap.put("type", "string");
        if (XSD.DATE.equals(datatype))
          ap.put("widget", "date");
        else if (!XMLDatatypeUtil.isBuiltInDatatype(datatype)
            && !type.equals(XSD.NAMESPACE + "Literal"))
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
    /**
     * the languages of the values per record
     */
    public Map<Value, Set<String>> languages = new HashMap<>();
    public boolean array;
    public Value sample;
  }

  public IRI getType(Resource iri) {

    // BNode references not supported by SPARQL end-points
    if ("client".equals(mode) && iri instanceof BNode)
      return null;

    try (RepositoryConnection con = getConnection()) {
      return getType(con, iri);
    }
  }

  IRI getType(RepositoryConnection con, Resource iri) {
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

  /**
   * the maximum number of values defined in the ontology, null if there is none
   */
  Integer getMaxCardinality(RepositoryConnection onto, Resource iri) {
    try (RepositoryResult<Statement> out = onto.getStatements(iri, OWL.MAXCARDINALITY, null)) {
      while (out.hasNext()) {
        Value s = out.next().getObject();
        if (s instanceof Literal)
          return ((Literal) s).intValue();
      }
    }
    return onto.hasStatement(iri, RDF.TYPE, OWL.FUNCTIONALPROPERTY, false) ? 1 : null;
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
