package org.dashjoin.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.logging.Level;
import org.apache.commons.lang3.NotImplementedException;
import org.dashjoin.model.Property;
import org.dashjoin.model.QueryMeta;
import org.dashjoin.model.Table;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.PrettyPrinter;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.Instantiatable;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.util.logging.Logger;

/**
 * Part of the config database. This class treats JSON files on the filesystem or the classpath like
 * a (config) database. The database is located in the folder model. The tables are subfolders in
 * models. The instances are files with name ID.json with the file contents being the object's data.
 */
public abstract class JSONDatabase implements Database {
  private static final Logger log = Logger.getLogger(JSONDatabase.class.getName());

  /**
   * helper when converting JSON to map(string, object)
   */
  public static TypeReference<Map<String, Object>> tr = new TypeReference<Map<String, Object>>() {};

  /**
   * helper when converting JSON to map(string, map)
   */
  public static TypeReference<Map<String, Map<String, Object>>> trr =
      new TypeReference<Map<String, Map<String, Object>>>() {};

  /**
   * helper when converting JSON to list(object)
   */
  public static TypeReference<List<Map<String, Object>>> trTable =
      new TypeReference<List<Map<String, Object>>>() {};

  /**
   * singleton mapper
   */
  protected static final ObjectMapper objectMapper =
      new ObjectMapper().configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false)
          .configure(JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS.mappedFeature(), true)
          .configure(JsonReadFeature.ALLOW_SINGLE_QUOTES.mappedFeature(), true)
          .configure(JsonReadFeature.ALLOW_JAVA_COMMENTS.mappedFeature(), true)
          .enable(SerializationFeature.INDENT_OUTPUT)
          .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)

          .setDefaultPrettyPrinter(new JSONPrettyPrinter());

  /**
   * Pretty printer with 4 space indentation and LF line breaks. It keeps the current indent level
   * in a field, so it implements Instantiatable: Jackson then creates a fresh copy for every write
   * instead of sharing one instance (and one indent counter) between all threads.
   */
  static class JSONPrettyPrinter implements PrettyPrinter, Instantiatable<JSONPrettyPrinter> {

    int indent = 0;

    @Override
    public JSONPrettyPrinter createInstance() {
      return new JSONPrettyPrinter();
    }

    void indent(JsonGenerator gen) throws IOException {
      for (int i = 0; i < indent; i++)
        gen.writeRaw("    ");
    }

    void newline(JsonGenerator gen) throws IOException {
      gen.writeRaw(DefaultIndenter.SYS_LF);
    }

    @Override
    public void writeStartObject(JsonGenerator gen) throws IOException {
      gen.writeRaw('{');
      newline(gen);
      indent++;
    }

    @Override
    public void writeStartArray(JsonGenerator gen) throws IOException {
      gen.writeRaw('[');
      newline(gen);
      indent++;
    }

    @Override
    public void writeRootValueSeparator(JsonGenerator gen) throws IOException {

    }

    @Override
    public void writeObjectFieldValueSeparator(JsonGenerator gen) throws IOException {
      gen.writeRaw(": ");
    }

    @Override
    public void writeObjectEntrySeparator(JsonGenerator gen) throws IOException {
      gen.writeRaw(',');
      newline(gen);
      indent(gen);
    }

    @Override
    public void writeEndObject(JsonGenerator gen, int nrOfEntries) throws IOException {
      indent--;
      newline(gen);
      indent(gen);
      gen.writeRaw('}');
    }

    @Override
    public void writeEndArray(JsonGenerator gen, int nrOfValues) throws IOException {
      indent--;
      newline(gen);
      indent(gen);
      gen.writeRaw(']');
    }

    @Override
    public void writeArrayValueSeparator(JsonGenerator gen) throws IOException {
      gen.writeRaw(',');
      newline(gen);
      indent(gen);
    }

    @Override
    public void beforeObjectEntries(JsonGenerator gen) throws IOException {
      indent(gen);
    }

    @Override
    public void beforeArrayValues(JsonGenerator gen) throws IOException {
      indent(gen);
    }
  }

  /**
   * like query, but for the "get all instances of table" queries, returns a map where the object ID
   * is the key and the object i the value. Called from the union database.
   */
  public abstract Map<String, Map<String, Object>> queryMap(QueryMeta info,
      Map<String, Object> arguments) throws Exception;

  /**
   * delegate to queryMap
   */
  @Override
  public List<Map<String, Object>> query(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    return new ArrayList<>(queryMap(info, arguments).values());
  }

  /**
   * update file on filesystem, read only for classloader
   */
  @Override
  public boolean update(Table s, Map<String, Object> search, Map<String, Object> object)
      throws Exception {

    // read, merge and write back as one step, so concurrent updates are not lost
    return locked(s, search.get("ID"), () -> {
      Map<String, Object> r = read(s, search);
      if (r == null)
        return false;

      // pointers the client sent, these must not be handed to another field
      Set<Object> used = new HashSet<>();
      collectPointers(object, used);
      for (Entry<String, Object> e : object.entrySet()) {
        if (e.getValue() == null)
          r.remove(e.getKey());
        else {
          // when nested objects are overwritten and the old value contains a pointer,
          // make sure to re-use the pointer
          copyPointers(r.get(e.getKey()), e.getValue(), used);
          r.put(e.getKey(), e.getValue());
        }
      }
      return update(s, r);
    });
  }

  /**
   * Runs body while holding the write lock of record (table, id), so a read-modify-write sequence
   * on that record cannot interleave with other writes to it. The lock is reentrant. The default
   * does not lock; JSONFileDatabase overrides this.
   */
  public <T> T locked(Table s, Object id, Callable<T> body) throws Exception {
    return body.call();
  }

  /**
   * Update object operation. This is basically a create whether the object exists or not.
   * 
   * @param s
   * @param object
   * @return
   * @throws Exception
   */
  public boolean update(Table s, Map<String, Object> object) throws Exception {
    create(s, object);

    return true;
  }

  @Override
  public void create(Table s, Map<String, Object> object) throws Exception {
    throw new IOException("This DB is read only");
  }

  @Override
  public boolean delete(Table s, Map<String, Object> search) throws Exception {
    throw new IOException("This DB is read only");
  }

  /**
   * the config "query" is either "table" to get all or "table/id" to get one. return the first part
   * of the query to get the table
   */
  @Override
  public List<String> getTablesInQuery(String query) throws Exception {
    String[] parts = query.split("/");
    return Arrays.asList(parts[0]);
  }

  /**
   * noop
   */
  @Override
  public void close() throws Exception {}

  /**
   * not a top level DB, hence no editor
   */
  @Override
  public QueryEditorInternal getQueryEditor() {
    throw new NotImplementedException("not implemented");
  }

  /**
   * all delegates to query
   */
  @Override
  public List<Map<String, Object>> all(Table s, Integer offset, Integer limit, String sort,
      boolean descending, Map<String, Object> arguments) throws Exception {
    QueryMeta info = new QueryMeta();
    info.query = s.name;
    return query(info, arguments);
  }

  @Override
  public Map<String, Property> queryMeta(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    throw new NotImplementedException("not implemented");
  }

  @Override
  public Map<String, Object> connectAndCollectMetadata() throws Exception {
    return null;
  }

  /**
   * Utility method that converts a POJO to its Map representation.
   * 
   * @param <T>
   * @param u
   * @return
   * @throws JsonProcessingException
   */
  public static <T> Map<String, Object> toMap(T u) throws JsonProcessingException {
    String json;
    try {
      json = objectMapper.writeValueAsString(u);
      Map<String, Object> o = objectMapper.readValue(json, JSONDatabase.tr);
      return o;
    } catch (JsonProcessingException e) {
      log.log(Level.WARNING, "Error converting object", e);
      throw e;
    }
  }

  /**
   * Utility method that converts a Map to its POJO representation.
   * 
   * @param <T>
   * @param info
   * @param clz
   * @return
   * @throws JsonProcessingException
   */
  public static <T> T fromMap(Map<String, Object> info, Class<T> clz)
      throws JsonProcessingException {
    String s;
    try {
      s = objectMapper.writeValueAsString(info);
      return objectMapper.readValue(s, clz);
    } catch (JsonProcessingException e) {
      log.log(Level.WARNING, "Error converting object", e);
      throw e;
    }
  }

  /**
   * Convert object map to JSON representation.
   * 
   * @param obj
   * @return JSON string
   * @throws JsonProcessingException
   */
  public static String toJsonString(Map<String, Object> obj) throws JsonProcessingException {
    return objectMapper.writeValueAsString(obj);
  }

  /**
   * Convert JSON to map representation.
   * 
   * @param json
   * @return
   * @throws JsonProcessingException
   */
  public static Map<String, Object> fromJsonString(String json) throws JsonProcessingException {
    return objectMapper.readValue(json, JSONDatabase.tr);
  }

  /**
   * copy -pointer fields from source to dest
   */
  static void copyPointers(Object _from, Object _to) {
    Set<Object> used = new HashSet<>();
    collectPointers(_to, used);
    copyPointers(_from, _to, used);
  }

  /**
   * copy -pointer fields from source to dest. Lists are matched by position (e.g. the children of
   * a layout). A pointer in used is not copied, so two fields never share a file (e.g. a widget
   * inserted before one that kept its pointer). Copied pointers are added to used
   */
  @SuppressWarnings("unchecked")
  static void copyPointers(Object _from, Object _to, Set<Object> used) {
    if (_from instanceof Map && _to instanceof Map) {
      Map<String, Object> from = (Map<String, Object>) _from;
      Map<String, Object> to = (Map<String, Object>) _to;
      for (Entry<String, Object> e : from.entrySet()) {
        Object toValue = to.get(e.getKey());
        if (e.getKey().endsWith("-pointer")) {
          String key = e.getKey().substring(0, e.getKey().length() - "-pointer".length());
          if (from.containsKey(key))
            if (to.containsKey(key))
              if (toValue == null)
                // from and to contain externalized value
                // only from contains pointer
                // re-use the from pointer unless another field already uses it
                if (used.add(e.getValue()))
                  to.put(e.getKey(), e.getValue());
        }
        copyPointers(e.getValue(), toValue, used);
      }
    }
    if (_from instanceof List && _to instanceof List) {
      List<Object> from = (List<Object>) _from;
      List<Object> to = (List<Object>) _to;
      for (int i = 0; i < Math.min(from.size(), to.size()); i++)
        copyPointers(from.get(i), to.get(i), used);
    }
  }

  /**
   * add the values of all -pointer fields in the JSON tree to res
   */
  @SuppressWarnings("unchecked")
  static void collectPointers(Object o, Set<Object> res) {
    if (o instanceof Map)
      for (Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) {
        if (e.getKey().endsWith("-pointer") && e.getValue() != null)
          res.add(e.getValue());
        collectPointers(e.getValue(), res);
      }
    if (o instanceof List)
      for (Object i : (List<Object>) o)
        collectPointers(i, res);
  }
}
