package org.dashjoin.function.lint;

import static org.dashjoin.function.lint.Kind.APP;
import static org.dashjoin.function.lint.Kind.CALL;
import static org.dashjoin.function.lint.Kind.EXPRESSION;
import static org.dashjoin.function.lint.Kind.FORM;
import static org.dashjoin.function.lint.Kind.LAYOUT;
import static org.dashjoin.function.lint.Kind.METADATA;
import static org.dashjoin.function.lint.Kind.RECORD;
import static org.dashjoin.function.lint.Kind.REFERENCE;
import static org.dashjoin.function.lint.Severity.ERROR;
import static org.dashjoin.function.lint.Severity.HINT;
import static org.dashjoin.function.lint.Severity.WARNING;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;
import org.dashjoin.function.DjLint;
import org.dashjoin.function.Function;
import org.dashjoin.service.ConfigQuery;
import org.dashjoin.service.PojoDatabase;
import org.dashjoin.service.SafeServiceLoader;
import org.dashjoin.util.Escape;
import com.dashjoin.jsonata.JException;
import com.dashjoin.jsonata.Jsonata;
import com.dashjoin.jsonata.Jsonata.JFunction;
import com.dashjoin.jsonata.Jsonata.JFunctionCallable;
import com.dashjoin.jsonata.Parser;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * the lint rules. Widget and form properties come from widgets.json (WidgetCatalog); references
 * from the tables below (ROLE_FIELDS, FUNCTION_REFERENCES) and the query / database properties of
 * widgets.json
 */
public class Rules {

  /** the inputs of a form field ("widget"), from widgets.json (WidgetCatalog.inputs) */
  public static final List<String> INPUTS = WidgetCatalog.get().inputs();

  public static final List<String> OPTION_INPUTS =
      Arrays.asList("select", "multi select", "auto complete");

  public static final List<String> FILE_INPUTS = Arrays.asList("file", "binary file",
      "file with metadata", "binary file with metadata");

  /** form field settings for file inputs only */
  static final List<String> FILE_SETTINGS = Arrays.asList("multiple", "capture", "accept", "limit");

  /** widgets whose form is the table's schema, which carries the column metadata */
  static final List<String> TABLE_SCHEMA_WIDGETS = Arrays.asList("edit", "create");

  /**
   * column metadata (see org.dashjoin.model.Property) that is present in table schemas used by the
   * edit and create widgets
   */
  static final List<String> TABLE_SCHEMA_METADATA =
      Arrays.asList("ID", "parent", "name", "pkpos", "ref", "dbType", "comment", "displayWith");

  /** record fields that list roles (dj-role IDs) */
  static final List<String> ROLE_FIELDS = Arrays.asList("roles", "readRoles", "writeRoles");

  /** functions whose first argument is a database name */
  static final List<String> DATABASE_FUNCTIONS = Arrays.asList("all", "read", "create", "update",
      "delete", "upsert", "setIfAbsent", "traverse", "incoming", "query", "queryGraph",
      "adHocQuery", "adHocQueryGraph");

  /**
   * function arguments that reference something: function name to argument position to the kind
   * (database, query, function, library)
   */
  static final Map<String, Map<Integer, String>> FUNCTION_REFERENCES = new HashMap<>();
  static {
    for (String f : DATABASE_FUNCTIONS)
      FUNCTION_REFERENCES.put(f, new LinkedHashMap<>(Map.of(0, "database")));
    FUNCTION_REFERENCES.get("query").put(1, "query");
    FUNCTION_REFERENCES.get("queryGraph").put(1, "query");
    FUNCTION_REFERENCES.put("call", Map.of(0, "function"));
    FUNCTION_REFERENCES.put("startJob", Map.of(0, "function"));
    FUNCTION_REFERENCES.put("cancelJob", Map.of(0, "function"));
    FUNCTION_REFERENCES.put("use", Map.of(0, "library"));
  }

  /**
   * optional functions called from built-in pages the user cannot edit (e.g. DataCatalog). They are
   * not reported when missing
   */
  static final List<String> OPTIONAL_FUNCTIONS = Arrays.asList("dj-copilot");

  /**
   * built-in queries that do not need a query catalog entry: PojoDatabase methods marked with
   * ConfigQuery and dj-query-performance (see PojoDatabase.getQueryMeta and query)
   */
  public static final Set<String> BUILT_IN_QUERIES = new HashSet<>();
  static {
    BUILT_IN_QUERIES.add("dj-query-performance");
    for (Method m : PojoDatabase.class.getMethods()) {
      ConfigQuery cq = m.getAnnotation(ConfigQuery.class);
      if (cq != null)
        BUILT_IN_QUERIES.add(cq.query());
    }
  }

  public static String stripDj(String database) {
    return database.startsWith("dj/") ? database.substring("dj/".length()) : database;
  }

  // records

  static final LintRule DANGLING_POINTER = LintRule.of("dangling-pointer", ERROR, RECORD,
      (n, lint) -> danglingPointers(n, lint, n.value, ""));

  static void danglingPointers(Node n, Linter lint, JsonNode tree, String path) {
    for (Entry<String, JsonNode> e : tree.properties()) {
      String field = e.getKey();
      if (field.endsWith("-pointer")) {
        String org = field.substring(0, field.length() - "-pointer".length());
        if (tree.get(org) == null)
          lint.report(n.file, path + "/" + Linter.escape(field), "The field value for " + org
              + " cannot be found via the reference " + field + ". There must be a file called "
              + n.record.get("ID") + '.' + e.getValue().asText());
      }
    }
    if (tree.isArray())
      for (int i = 0; i < tree.size(); i++)
        danglingPointers(n, lint, tree.get(i), path + "/" + i);
    else
      for (Entry<String, JsonNode> e : tree.properties())
        danglingPointers(n, lint, e.getValue(), path + "/" + Linter.escape(e.getKey()));
  }

  static final LintRule UNIT_TEST = LintRule.of("unit-test", ERROR, RECORD, (n, lint) -> {
    if (n.folder.equals("dj-library") && lint.unitTests != null) {
      String error = lint.unitTests.apply(n.record);
      if (error != null)
        lint.report(n, error);
    }
  });

  /**
   * a table that is configured (layouts, labels, roles, ...) but the database does not have, e.g.
   * the tables are not created / loaded yet in this instance or the table was renamed. Its pages
   * fail, and queries used only in its layouts are still checked. Not checked without the
   * database's metadata (e.g. it is offline)
   */
  @SuppressWarnings("unchecked")
  static final LintRule MISSING_TABLE = LintRule.of("missing-table", WARNING, RECORD, (n, lint) -> {
    if (!n.folder.equals("dj-database") || lint.tables == null || n.record.get("ID") == null)
      return;
    String db = stripDj("" + n.record.get("ID"));
    Set<String> known = lint.tables.get(db);
    if (known == null)
      return;
    if (n.record.get("tables") instanceof Map<?, ?> tables)
      for (String table : new TreeSet<>((Set<String>) tables.keySet()))
        if (!known.contains(table))
          lint.report(n.file, "/tables/" + Linter.escape(table),
              "table " + table + " is configured but database " + db + " does not have it");
  });

  // database metadata

  static final LintRule NAME_MISMATCH = LintRule.of("name-mismatch", ERROR, METADATA, (n, lint) -> {
    if (n.key != null && !n.key.equals(n.map.get("name")))
      lint.report(n, "name property must match key, " + n.map.get("name") + " != " + n.key);
  });

  static final LintRule MISSING_TYPE = LintRule.of("missing-type", ERROR, METADATA, (n, lint) -> {
    String id = "" + n.map.get("ID");
    if (id.split("/").length > 2 && id.contains("dj-database") && n.map.get("type") == null)
      lint.report(n, "no type: " + n.map);
  });

  static final LintRule PARENT_MISMATCH =
      LintRule.of("parent-mismatch", ERROR, METADATA, (n, lint) -> {
        Object parent = n.map.get("parent");
        if (n.parentId != null && parent != null && !n.parentId.equals(parent))
          lint.report(n, "parent property must match parent ID, " + parent + " != " + n.parentId);
      });

  static final LintRule ID_NOT_PARENT_NAME =
      LintRule.of("id-not-parent-name", ERROR, METADATA, (n, lint) -> {
        Object parent = n.map.get("parent");
        if (parent == null)
          return;
        // the name is encoded in the ID (e.g. "/" becomes "%2F")
        String expected = parent + "/" + Escape.encodeTableOrColumnName((String) n.map.get("name"));
        if (!expected.equals(n.map.get("ID")))
          lint.report(n, "ID must be parent + name, " + n.map.get("ID") + " != " + expected);
      });

  static final LintRule ID_PREFIX = LintRule.of("id-prefix", ERROR, METADATA, (n, lint) -> {
    if (!("" + n.map.get("ID")).startsWith("dj/"))
      lint.report(n, "ID must start with dj/: " + n.map.get("ID"));
  });

  static final LintRule REF_NOT_PK = LintRule.of("ref-not-pk", ERROR, METADATA, (n, lint) -> {
    // check ref within the same DB
    if (n.map.get("ref") instanceof String ref && ref.startsWith("" + n.root.get("ID")))
      if (!pk(n, lint, n.root, ref))
        lint.report(n, "ref does not match: " + ref);
  });

  @SuppressWarnings("unchecked")
  static boolean pk(Node n, Linter lint, Map<String, Object> map, String ref) {
    if (ref.equals(map.get("ID"))) {
      if (!Integer.valueOf(0).equals(map.get("pkpos")))
        lint.report(n, ref + " must ref a primary key (pkpos=0), " + map.get("pkpos") + " != 0");
      return true;
    }
    for (Object e : map.values())
      if (e instanceof Map && pk(n, lint, (Map<String, Object>) e, ref))
        return true;
    return false;
  }

  // layouts

  static final LintRule MISSING_WIDGET = LintRule.of("missing-widget", ERROR, LAYOUT, (n, lint) -> {
    if (n.widget == null)
      lint.report(n, "Missing widget: " + n.value);
  });

  static final LintRule UNKNOWN_WIDGET = LintRule.of("unknown-widget", ERROR, LAYOUT, (n, lint) -> {
    if (n.widget != null && !lint.catalog.known(n.widget))
      lint.report(n, "unknown widget: " + n.widget);
  });

  static final LintRule UNKNOWN_PROPERTY =
      LintRule.of("unknown-property", WARNING, LAYOUT, (n, lint) -> {
        Set<String> props = n.widget == null ? null : lint.catalog.properties(n.widget);
        if (props == null)
          return;
        for (String field : (Iterable<String>) n.value::fieldNames)
          if (!field.endsWith("-pointer") && !props.contains(field))
            lint.report(n, "unknown property for widget " + n.widget + ": " + field);
      });

  static final LintRule DEPRECATED_WIDGET =
      LintRule.of("deprecated-widget", WARNING, LAYOUT, (n, lint) -> {
        String message = n.widget == null ? null : lint.catalog.deprecation(n.widget);
        if (message != null)
          lint.report(n, "widget " + n.widget + " is deprecated: " + message);
      });

  static final LintRule DEPRECATED_PROPERTY =
      LintRule.of("deprecated-property", WARNING, LAYOUT, (n, lint) -> {
        if (n.widget == null)
          return;
        for (String field : (Iterable<String>) n.value::fieldNames) {
          String message = lint.catalog.deprecation(n.widget, field);
          if (message != null)
            lint.report(n,
                "property " + field + " is deprecated for widget " + n.widget + ": " + message);
        }
      });

  static final LintRule QUERY_IGNORED = LintRule.of("query-ignored", WARNING, LAYOUT, (n, lint) -> {
    // the frontend (DJBaseComponent.getData) evaluates expression first and ignores query
    if (n.has("query") && n.has("expression"))
      lint.report(n, "query is ignored because expression is set in widget " + n.widget);
  });

  static final LintRule URL_NOT_STRING =
      LintRule.of("url-not-string", ERROR, LAYOUT, (n, lint) -> {
        if (n.has("url") && !n.value.get("url").isTextual())
          lint.report(n, "url property must be a string: " + n.value.get("url"));
      });

  /**
   * a table that the widget's database (its database property, else the database whose table /
   * record layout holds it) does not have - per the database's metadata (Linter.tables)
   */
  static final LintRule UNKNOWN_TABLE = LintRule.of("unknown-table", WARNING, LAYOUT, (n, lint) -> {
    if (n.widget == null || lint.tables == null)
      return;
    String db = n.has("database") ? n.text("database") : n.database;
    if (db == null || computed(db))
      return;
    Set<String> known = lint.tables.get(stripDj(db));
    if (known == null)
      return;
    for (Entry<String, JsonNode> e : n.value.properties())
      if ("table".equals(lint.catalog.reference(n.widget, e.getKey()))
          && e.getValue().isTextual() && !computed(e.getValue().asText())
          && !known.contains(e.getValue().asText()))
        lint.report(n, "unknown table in widget " + n.widget + ": " + e.getValue().asText()
            + " (database " + stripDj(db) + ")");
  });

  /** the JSON type of the value: string, integer, number, boolean, array, object or null */
  static String jsonType(JsonNode value) {
    if (value.isTextual())
      return "string";
    if (value.isIntegralNumber() || value.isNumber() && value.asDouble() % 1 == 0)
      return "integer";
    if (value.isNumber())
      return "number";
    if (value.isBoolean())
      return "boolean";
    if (value.isArray())
      return "array";
    if (value.isObject())
      return "object";
    return "null";
  }

  /**
   * a widget property whose value has a type widgets.json does not allow, e.g. "card": "false" or
   * "perPage": "10". url: see url-not-string
   */
  static final LintRule WRONG_TYPE = LintRule.of("wrong-type", WARNING, LAYOUT, (n, lint) -> {
    if (n.widget == null)
      return;
    for (Entry<String, JsonNode> e : n.value.properties()) {
      Set<String> types = lint.catalog.types(n.widget, e.getKey());
      if (types == null || e.getKey().equals("url"))
        continue;
      String type = jsonType(e.getValue());
      // an integer is a number as well
      if (types.contains(type) || type.equals("integer") && types.contains("number"))
        continue;
      lint.report(n, "property " + e.getKey() + " of widget " + n.widget + " must be "
          + String.join(" or ", new TreeSet<>(types)) + ", not " + type + ": " + e.getValue());
    }
  });

  /**
   * properties whose enum lists suggestions, not the only values allowed: e.g. perPage offers 5, 10,
   * 25, 50 in the editors, but any page size works
   */
  static final Set<String> SUGGESTED_VALUES = Set.of("perPage");

  /** the values are equal; numbers by value (10 and 10.0 are) */
  static boolean sameValue(JsonNode a, JsonNode b) {
    if (a.isNumber() && b.isNumber())
      return a.decimalValue().compareTo(b.decimalValue()) == 0;
    return a.equals(b);
  }

  /**
   * reports a value that its declaration's enum does not list or that is outside its minimum /
   * maximum; follows items (arrays) and properties (objects) of the declaration into the value.
   * Values of another type are wrong-type's
   */
  static void invalidValues(Linter lint, Node n, String path, String property, JsonNode value,
      JsonNode declaration, int depth) {
    WidgetCatalog c = lint.catalog;
    JsonNode allowed = c.keyword(declaration, "enum");
    if (allowed != null && allowed.isArray() && !value.isContainerNode()
        && !SUGGESTED_VALUES.contains(property)) {
      boolean listed = false;
      for (JsonNode a : allowed)
        listed |= sameValue(a, value);
      if (!listed) {
        List<String> values = new ArrayList<>();
        allowed.forEach(a -> values.add(a.toString()));
        lint.report(n.file, path, "invalid value for " + property + " of widget " + n.widget
            + ": " + value + " (allowed: " + String.join(", ", values) + ")");
      }
    }
    if (value.isNumber()) {
      JsonNode min = c.keyword(declaration, "minimum");
      JsonNode max = c.keyword(declaration, "maximum");
      if (min != null && min.isNumber() && value.decimalValue().compareTo(min.decimalValue()) < 0
          || max != null && max.isNumber()
              && value.decimalValue().compareTo(max.decimalValue()) > 0)
        lint.report(n.file, path, "invalid value for " + property + " of widget " + n.widget
            + ": " + value + " (allowed: " + (min == null ? "" : min + " ") + "to"
            + (max == null ? "" : " " + max) + ")");
    }
    // nested: e.g. analytics columns[].aggregation; $refs to widget / form are not in $defs
    if (depth > 5)
      return;
    JsonNode items = c.keyword(declaration, "items");
    if (value.isArray() && items != null && items.isObject())
      for (int i = 0; i < value.size(); i++)
        invalidValues(lint, n, path + "/" + i, property + "[" + i + "]", value.get(i), items,
            depth + 1);
    JsonNode properties = c.keyword(declaration, "properties");
    if (value.isObject() && properties != null && properties.isObject())
      for (Entry<String, JsonNode> e : value.properties())
        if (properties.get(e.getKey()) != null)
          invalidValues(lint, n, path + "/" + Linter.escape(e.getKey()),
              property + "." + e.getKey(), e.getValue(), properties.get(e.getKey()), depth + 1);
  }

  /**
   * a widget property whose value widgets.json does not allow: not in its enum (e.g. "chart":
   * "pie3d", "perPage": 7) or outside its minimum / maximum (e.g. "size": 13); also inside arrays
   * and objects (e.g. an analytics column's aggregation)
   */
  static final LintRule INVALID_VALUE =
      LintRule.of("invalid-value", WARNING, LAYOUT, (n, lint) -> {
        if (n.widget == null)
          return;
        for (Entry<String, JsonNode> e : n.value.properties()) {
          JsonNode declaration = lint.catalog.declaration(n.widget, e.getKey());
          if (declaration != null)
            invalidValues(lint, n, n.path + "/" + Linter.escape(e.getKey()), e.getKey(),
                e.getValue(), declaration, 0);
        }
      });

  /**
   * the database (without dj/) and table whose columns the widget's columns property lists, null
   * if not known: a table widget's table (not when it shows a query or expression), the current
   * table for edit / create, the table of editRelated's foreign key (prop)
   */
  static String[] columnsTable(Node n) {
    String db = n.has("database") ? n.text("database") : n.database;
    String table = n.has("table") ? n.text("table") : n.table;
    switch (n.widget) {
      case "table":
        if (n.has("query") || n.has("expression"))
          return null;
        break;
      case "edit":
      case "create":
        db = n.database;
        table = n.table;
        break;
      case "editRelated":
        // dj/<database>/<table>/<column>, the table URL-encoded
        String[] prop = n.has("prop") ? n.text("prop").split("/") : new String[0];
        if (prop.length != 4 || !prop[0].equals("dj"))
          return null;
        db = prop[1];
        table = prop[2].replace("%2F", "/").replace("%25", "%");
        break;
      default:
        return null;
    }
    if (db == null || table == null || computed(db) || computed(table))
      return null;
    return new String[] {stripDj(db), table};
  }

  /**
   * a column that the widget's table (see columnsTable) does not have - per the database's
   * metadata (Linter.columns)
   */
  static final LintRule UNKNOWN_COLUMN =
      LintRule.of("unknown-column", WARNING, LAYOUT, (n, lint) -> {
        if (n.widget == null || lint.columns == null)
          return;
        String[] dbTable = columnsTable(n);
        if (dbTable == null)
          return;
        Set<String> known = lint.columns.getOrDefault(dbTable[0], Map.of()).get(dbTable[1]);
        if (known == null)
          return;
        for (Entry<String, JsonNode> e : n.value.properties())
          if ("columns".equals(lint.catalog.reference(n.widget, e.getKey()))
              && e.getValue().isArray())
            for (JsonNode column : e.getValue())
              if (column.isTextual() && !computed(column.asText())
                  && !known.contains(column.asText()))
                lint.report(n, "unknown column in widget " + n.widget + ": " + column.asText()
                    + " (table " + dbTable[0] + "/" + dbTable[1] + ")");
      });

  /** a value computed at runtime (template or expression), not a name */
  static boolean computed(String value) {
    return value.contains("$") || value.contains("{");
  }

  // forms

  static final LintRule FORM_NOT_OBJECT =
      LintRule.of("form-not-object", ERROR, FORM, (n, lint) -> {
        if (!n.value.isObject())
          lint.report(n, "schema must be an object: " + n.value);
      });

  static String input(Node n) {
    return n.has("widget") ? n.text("widget") : "string";
  }

  static String type(Node n) {
    return n.has("type") ? n.text("type") : "string";
  }

  static final LintRule UNKNOWN_INPUT = LintRule.of("unknown-input", ERROR, FORM, (n, lint) -> {
    if (n.value.isObject() && !lint.catalog.inputs().contains(input(n)))
      lint.report(n, "unknown widget type: " + input(n));
  });

  static final LintRule MISSING_OPTIONS =
      LintRule.of("missing-options", WARNING, FORM, (n, lint) -> {
        // the frontend (useChoices) reads options, choices, enum or choicesUrl
        if (n.value.isObject() && OPTION_INPUTS.contains(input(n))
            && Stream.of("options", "choices", "enum", "choicesUrl").noneMatch(n::has))
          lint.report(n, "no options set for input: " + input(n));
      });

  static final LintRule OPTIONS_NOT_SELECT =
      LintRule.of("options-not-select", WARNING, FORM, (n, lint) -> {
        if (n.value.isObject() && n.has("options") && !OPTION_INPUTS.contains(input(n)))
          lint.report(n, "options only allowed for select inputs: " + input(n));
      });

  static final LintRule FILE_SETTING = LintRule.of("file-setting", WARNING, FORM, (n, lint) -> {
    if (n.value.isObject() && !FILE_INPUTS.contains(input(n)))
      for (String key : FILE_SETTINGS)
        if (n.has(key))
          lint.report(n, key + " only allowed for file inputs: " + input(n));
  });

  /**
   * a form field's regular expression (e.g. pattern) that does not compile. Checked with Java's
   * regular expressions; the browser's (JavaScript) differ in details, hence a warning
   */
  static final LintRule INVALID_PATTERN =
      LintRule.of("invalid-pattern", WARNING, FORM, (n, lint) -> {
        if (!n.value.isObject())
          return;
        for (String key : lint.catalog.formRegexKeys())
          if (n.has(key) && n.value.get(key).isTextual())
            try {
              Pattern.compile(n.text(key));
            } catch (PatternSyntaxException e) {
              lint.report(n.file, n.path + "/" + Linter.escape(key),
                  "invalid regular expression in " + key + ": " + e.getDescription()
                      + " near index " + e.getIndex() + " of " + n.text(key));
            }
      });

  /**
   * a name in a form's (or object field's) required list that is not one of its properties: the
   * field can never be filled in, so the form cannot be submitted, or the name has a typo. Not for
   * edit / create forms, whose fields are the table's columns (the schema only holds hints)
   */
  static final LintRule REQUIRED_NOT_A_PROPERTY =
      LintRule.of("required-not-a-property", WARNING, FORM, (n, lint) -> {
        if (n.tableSchema || !n.value.isObject() || !n.has("required")
            || !n.value.get("required").isArray())
          return;
        JsonNode properties = n.value.get("properties");
        for (JsonNode name : n.value.get("required"))
          if (name.isTextual()
              && (properties == null || !properties.isObject() || !properties.has(name.asText())))
            lint.report(n.file, n.path + "/required",
                "required field is not a property of the form: " + name.asText());
      });

  static final LintRule DEPRECATED_FORM_PROPERTY =
      LintRule.of("deprecated-form-property", WARNING, FORM, (n, lint) -> {
        if (!n.value.isObject())
          return;
        for (String key : (Iterable<String>) n.value::fieldNames) {
          String message = lint.catalog.formDeprecation(key);
          // required: a list on the form or an object field (JSON schema), a flag on a field
          if (message != null && !(key.equals("required") && n.value.get(key).isArray()))
            lint.report(n, "form property " + key + " is deprecated: " + message);
        }
      });

  static final LintRule UNKNOWN_FORM_PROPERTY =
      LintRule.of("unknown-form-property", WARNING, FORM, (n, lint) -> {
        if (!n.value.isObject())
          return;
        for (String key : (Iterable<String>) n.value::fieldNames) {
          boolean ok = lint.catalog.isFormKey(key);
          if (key.equals("properties"))
            ok = type(n).equals("object");
          if (key.equals("items") || key.equals("reorder"))
            ok = type(n).equals("array");
          if (n.tableSchema && TABLE_SCHEMA_METADATA.contains(key))
            ok = true;
          if (!ok)
            lint.report(n, "unknown form property: " + key);
        }
      });

  // expressions

  static final LintRule EMPTY_EXPRESSION =
      LintRule.of("empty-expression", ERROR, EXPRESSION, (n, lint) -> {
        if (n.expression.isBlank())
          lint.report(n, "Empty expression " + n.field);
      });

  static final LintRule EXPRESSION_SYNTAX =
      LintRule.of("expression-syntax", ERROR, EXPRESSION, (n, lint) -> {
        if (n.parseError != null)
          lint.report(n, "Error parsing expression\n" + insertError(n.expression, n.parseError));
      });

  /**
   * runs the expression with all functions stubbed: finds errors the parser does not (e.g. an
   * undefined function)
   */
  static final LintRule EXPRESSION_RUN =
      LintRule.of("expression-run", ERROR, EXPRESSION, (n, lint) -> {
        if (n.compiled == null)
          return;
        Jsonata jsonata = n.compiled;
        JFunction x = new JFunction(new JFunctionCallable() {
          @Override
          public Object call(Object input, @SuppressWarnings("rawtypes") List args) {
            return null;
          }
        }, null);
        jsonata.registerFunction("error", x);
        // $try is registered directly in ExpressionService
        jsonata.registerFunction("try", x);
        if (!n.backendOnly)
          for (String f : DjLint.allClientFunctions())
            jsonata.registerFunction(f, x);
        for (Function<?, ?> inst : SafeServiceLoader.load(Function.class))
          if (inst.getID() != null)
            if (inst.getID().equals("use"))
              jsonata.registerFunction(inst.getID(), new JFunction(new JFunctionCallable() {
                @Override
                public Object call(Object input, @SuppressWarnings("rawtypes") List args) {
                  return "function(){1}";
                }
              }, null));
            else
              jsonata.registerFunction(inst.getID(), x);
        try {
          jsonata.evaluate(null);
        } catch (JException e) {
          lint.report(n, "Error running expression\n" + insertError(n.expression, e));
        } catch (Exception e) {
          lint.report(n, "Error running expression\n" + n.expression + ": " + e.getMessage());
        }
      });

  static String insertError(String expr, JException e) {
    if (e.getLocation() >= 0 && e.getLocation() <= expr.length())
      return expr.substring(0, e.getLocation()) + "<mark>" + e.getMessage() + "</mark>"
          + expr.substring(e.getLocation());
    return expr;
  }

  // references

  static final LintRule UNKNOWN_REFERENCE =
      LintRule.of("unknown-reference", ERROR, REFERENCE, (n, lint) -> {
        Set<String> known = lint.defined(n.refKind);
        String id = n.id;
        switch (n.refKind) {
          case "database":
            // computed value
            if (id.contains("$") || id.contains("{"))
              return;
            id = stripDj(id);
            break;
          case "query":
            if (BUILT_IN_QUERIES.contains(id))
              return;
            break;
          case "function":
            if (OPTIONAL_FUNCTIONS.contains(id))
              return;
            break;
          default:
        }
        if (known != null && !known.contains(id))
          lint.report(n, "unknown " + n.refKind + " in " + n.where + ": " + n.id);
      });

  static final LintRule WRITE_QUERY_IN_WIDGET =
      LintRule.of("write-query-in-widget", ERROR, REFERENCE, (n, lint) -> {
        if ("query".equals(n.refKind) && n.widget != null
            && "write".equals(lint.queryTypes.get(n.id)))
          lint.report(n, "write query must not be used in widget " + n.widget + ": " + n.id);
      });

  static final LintRule MISSING_QUERY_ARGUMENTS =
      LintRule.of("missing-query-arguments", WARNING, REFERENCE, (n, lint) -> {
        if ("query".equals(n.refKind) && n.widget != null
            && lint.queriesWithArguments.contains(n.id)
            && (!n.has("arguments") || n.text("arguments").isBlank()))
          lint.report(n, "no arguments set for query: " + n.id);
      });

  // data that runs as code

  /**
   * [list[filter]][-1].field: an array constructor with an index, followed by a further step.
   * jsonata-java (up to 0.9.11) throws a ClassCastException (LinkedHashMap cannot be cast to List)
   * however many items match; jsonata-js returns nothing. Assigning the list to a variable or using
   * parentheses works in both
   */
  static final LintRule INDEXED_ARRAY_PATH =
      LintRule.of("indexed-array-path", WARNING, EXPRESSION, (n, lint) -> {
        if (n.compiled == null)
          return;
        Object ast;
        try {
          ast = new Parser().parse(n.expression);
        } catch (JException e) {
          return;
        }
        if (indexedArrayPath(ast, Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>())))
          lint.report(n, "[...][n] followed by a further step (e.g. [$l[a = 1]][-1].b) fails with"
              + " a ClassCastException. Assign the list to a variable first ($x := [$l[a = 1]];"
              + " $x[-1].b) or use parentheses (($l[a = 1])[-1].b)");
      });

  /** the JSONata AST contains [...][number].step (see INDEXED_ARRAY_PATH) */
  static boolean indexedArrayPath(Object node, Set<Object> visited) {
    if (node instanceof Collection<?> c) {
      for (Object i : c)
        if (indexedArrayPath(i, visited))
          return true;
      return false;
    }
    if (node instanceof Object[] a) {
      for (Object i : a)
        if (indexedArrayPath(i, visited))
          return true;
      return false;
    }
    if (!(node instanceof Parser.Symbol) || !visited.add(node))
      return false;
    if ("path".equals(Linter.field(node, "type"))
        && Linter.field(node, "steps") instanceof List<?> steps && steps.size() > 1
        && Boolean.TRUE.equals(Linter.field(steps.get(0), "consarray")))
      for (String key : List.of("predicate", "stages"))
        if (Linter.field(steps.get(0), key) instanceof List<?> filters)
          for (Object filter : filters)
            if ("filter".equals(Linter.field(filter, "type"))
                && "number".equals(Linter.field(Linter.field(filter, "expr"), "type")))
              return true;
    for (Field f : Linter.SYMBOL_FIELDS.values())
      try {
        if (indexedArrayPath(f.get(node), visited))
          return true;
      } catch (IllegalAccessException e) {
        // ignore
      }
    return false;
  }

  /**
   * $eval runs its argument as JSONata with the user's rights ($call, $read, write functions). If
   * the argument is not a constant, it may come from data a user entered
   */
  static final String UNIT_TEST_LIBRARY = "model/dj-library/unit-test.json";

  static final LintRule EVAL_DATA = LintRule.of("eval-data", WARNING, CALL, (n, lint) -> {
    // $eval($use('library')): the library's code, not data. The built-in unit-test library runs
    // the tests of the dj-library records, which are code as well
    if (n.function.equals("eval") && !n.file.equals(UNIT_TEST_LIBRARY) && !n.arguments.isEmpty()
        && !Linter.isLiteral(n.arguments.get(0)) && !Linter.isCall(n.arguments.get(0), "use"))
      lint.report(n, "$eval runs a computed value as an expression"
          + ": if it holds data a user entered, the user can run any expression. Pass data as data,"
          + " e.g. as the context ($eval('expr', data)) or as the arguments of a $use library function");
  });

  /** functions whose second argument is the text of a query */
  static final List<String> AD_HOC_QUERIES = Arrays.asList("adHocQuery", "adHocQueryGraph");

  /**
   * an ad hoc query built from values (e.g. "select ... where id = " &amp; form.id) allows SQL /
   * Cypher / SPARQL injection. Catalog queries and $adHocQueryGraph pass arguments as prepared
   * statement parameters
   */
  static final LintRule AD_HOC_QUERY_CONCAT =
      LintRule.of("adhoc-query-concat", WARNING, CALL, (n, lint) -> {
        if (AD_HOC_QUERIES.contains(n.function) && n.arguments.size() > 1
            && !Linter.isLiteral(n.arguments.get(1)))
          lint.report(n, "$" + n.function + " runs a computed query"
              + ": values joined into the query text allow query injection. Use a catalog query"
              + " with ${argument} or $adHocQueryGraph(database, query, arguments)");
      });

  /** JavaScript that puts a value into the page as HTML; group 2: the value, if on the line */
  static final Pattern HTML_SINK = Pattern.compile("(\\.(?:innerHTML|outerHTML)\\s*\\+?=(?!=)"
      + "|insertAdjacentHTML\\s*\\(\\s*[^,]*,|document\\.write(?:ln)?\\s*\\("
      + "|dangerouslySetInnerHTML\\s*=\\s*\\{\\{\\s*__html\\s*:|dangerouslySetInnerHTML)(.*)");

  /** a value that is safe as HTML: a constant string or escaped / sanitized */
  static final Pattern SAFE_HTML = Pattern.compile("\\s*(?:(['\"`])[^'\"`$\\\\]*\\1\\s*[;)}]*\\s*$"
      + "|(?:sdk\\.)?(?:escapeHtml|sanitize|renderMarkdown)\\s*\\().*");

  /** the html widget's script and the react-component widget's source */
  static final Map<String, String> WIDGET_CODE = Map.of("html", "script", "react-component", "source");

  /**
   * widget code (html widget scripts, runtime React widgets) that puts a
   * value into the page as HTML: a record value like &lt;img src=x onerror=...&gt; runs in every
   * viewer's browser. Constants and sdk.escapeHtml / sanitize / renderMarkdown on the same line
   * are fine; sanitizing earlier in the code cannot be detected
   */
  static final LintRule HTML_SINK_RULE =
      LintRule.of("html-sink", WARNING, LAYOUT, (n, lint) -> {
        String field = n.widget == null ? null : WIDGET_CODE.get(n.widget);
        if (field != null && n.has(field))
          htmlSinks(n, lint, n.path + "/" + field, n.text(field));
      });

  static void htmlSinks(Node n, Linter lint, String path, String code) {
    String[] lines = code.split("\\r?\\n", -1);
    for (int i = 0; i < lines.length; i++) {
      Matcher m = HTML_SINK.matcher(lines[i]);
      while (m.find()) {
        String value = m.group(2);
        if (!m.group(1).equals("dangerouslySetInnerHTML") && SAFE_HTML.matcher(value).matches())
          continue;
        lint.report(n.file, path, "line " + (i + 1) + ": " + sink(m.group(1))
            + " puts the value into the page as HTML: if it holds data, scripts in it run in the"
            + " viewer's browser. Show values as text (textContent) or use sdk.escapeHtml /"
            + " sdk.sanitize / sdk.renderMarkdown");
      }
    }
  }

  /** the name of the matched sink, e.g. innerHTML */
  static String sink(String match) {
    for (String s : List.of("innerHTML", "outerHTML", "insertAdjacentHTML", "document.writeln",
        "document.write", "dangerouslySetInnerHTML"))
      if (match.contains(s))
        return s;
    return match;
  }

  // the app

  /**
   * queries, functions and libraries that are not referenced by a layout or by a literal argument
   * in an expression. These are hints only: the item may be called via the REST API or from an
   * expression with a computed argument like $call(fn)
   */
  static final LintRule UNUSED = LintRule.of("unused", HINT, APP, (n, lint) -> {
    unused(lint, "dj-query-catalog", "query", lint.queries);
    unused(lint, "dj-function", "function", lint.calledFunctions);
    unused(lint, "dj-library", "library", lint.libraries);
  });

  static void unused(Linter lint, String folder, String kind, Set<String> all) {
    if (all == null)
      return;
    for (String id : new TreeSet<>(all))
      if (!lint.isUsed(kind, id))
        lint.report("model/" + folder + "/" + id + ".json", "",
            kind + " is not referenced in the App (it might still be used via the API)");
  }

  /**
   * files in model/<folder>/ that hold an externalized field (ID.ext) but are not referenced by any
   * X-pointer field. This happens if the pointer is removed from the JSON or the JSON is renamed or
   * deleted outside of the platform. The platform does not read these files
   */
  static final LintRule ORPHANED_FILE = LintRule.of("orphaned-file", WARNING, APP, (n, lint) -> {
    File[] folders = lint.modelDir == null ? null : lint.modelDir.listFiles(File::isDirectory);
    if (folders == null)
      return;
    Arrays.sort(folders);
    for (File folder : folders) {
      File[] files = folder.listFiles(File::isFile);
      if (files == null)
        continue;
      Arrays.sort(files);

      // names of the files referenced via X-pointer
      Set<String> referenced = new HashSet<>();
      for (File f : files)
        if (f.getName().endsWith(".json"))
          try {
            JsonNode tree = Linter.om.readTree(f);
            String id = tree.get("ID") != null ? tree.get("ID").asText() : null;
            String prefix = id != null ? Escape.filename(id)
                : f.getName().substring(0, f.getName().length() - ".json".length());
            collectPointers(prefix, tree, referenced);
          } catch (IOException e) {
            // invalid JSON is reported elsewhere
          }

      for (File f : files)
        if (!f.getName().endsWith(".json") && !f.getName().startsWith(".")
            && !referenced.contains(f.getName()))
          lint.report("model/" + folder.getName() + "/" + f.getName(), "",
              "externalized field is not referenced by a -pointer field in any JSON file");
    }
  });

  static void collectPointers(String prefix, JsonNode tree, Set<String> referenced) {
    for (Entry<String, JsonNode> e : tree.properties())
      if (e.getKey().endsWith("-pointer") && e.getValue().isTextual())
        referenced.add(prefix + "." + e.getValue().asText());
    for (JsonNode i : tree)
      collectPointers(prefix, i, referenced);
  }

  /**
   * the rules that check the shape of layouts and forms against widgets.json (as opposed to
   * references, expressions and metadata)
   */
  public static final List<String> SHAPE = List.of(
      "missing-widget", "unknown-widget", "deprecated-widget", "unknown-property",
      "deprecated-property", "url-not-string", "wrong-type", "invalid-value", "form-not-object",
      "unknown-input", "options-not-select", "file-setting", "invalid-pattern",
      "required-not-a-property", "unknown-form-property", "deprecated-form-property");

  /** all rules, in the order they run on a node */
  public static final List<LintRule> ALL = List.of(
      DANGLING_POINTER, UNIT_TEST, NAME_MISMATCH, MISSING_TYPE, PARENT_MISMATCH, ID_NOT_PARENT_NAME,
      ID_PREFIX, REF_NOT_PK, MISSING_TABLE, MISSING_WIDGET, UNKNOWN_WIDGET, DEPRECATED_WIDGET,
      UNKNOWN_PROPERTY, DEPRECATED_PROPERTY, QUERY_IGNORED, URL_NOT_STRING, WRONG_TYPE,
      INVALID_VALUE, UNKNOWN_TABLE, UNKNOWN_COLUMN, FORM_NOT_OBJECT, UNKNOWN_INPUT, MISSING_OPTIONS, OPTIONS_NOT_SELECT,
      FILE_SETTING, INVALID_PATTERN, REQUIRED_NOT_A_PROPERTY, UNKNOWN_FORM_PROPERTY,
      DEPRECATED_FORM_PROPERTY,
      EMPTY_EXPRESSION, EXPRESSION_SYNTAX, EXPRESSION_RUN, UNKNOWN_REFERENCE, WRITE_QUERY_IN_WIDGET,
      MISSING_QUERY_ARGUMENTS, INDEXED_ARRAY_PATH, EVAL_DATA, AD_HOC_QUERY_CONCAT, HTML_SINK_RULE, UNUSED, ORPHANED_FILE);
}
