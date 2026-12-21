package org.dashjoin.function;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.dashjoin.function.lint.Finding;
import org.dashjoin.function.lint.Linter;
import org.dashjoin.function.lint.Rules;
import org.dashjoin.function.lint.Severity;
import org.dashjoin.function.lint.WidgetCatalog;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class DjLintTest {

  static final ObjectMapper om = new ObjectMapper();

  static final String PAGE = "model/page/test.json";

  static JsonNode json(String s) throws Exception {
    return om.readTree(s);
  }

  @SuppressWarnings("unchecked")
  static Map<String, Object> map(String s) throws Exception {
    return om.readValue(s, Map.class);
  }

  static void layout(Linter lint, String s) throws Exception {
    lint.layout(PAGE, "/layout", json(s));
  }

  static void expressions(Linter lint, String s, boolean backendOnly) throws Exception {
    lint.expressions(PAGE, "", json(s), backendOnly);
  }

  static String all(Linter lint) {
    return "" + lint.findings;
  }

  @Test
  public void emptyForeach() throws Exception {
    Linter lint = new Linter();
    expressions(lint, "{\"type\": \"ETL\", \"expression\": \"1\", \"foreach\": \"\"}", true);
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertEquals("empty-expression", lint.findings.get(0).rule());
    Assertions.assertTrue(all(lint).contains("Empty expression foreach"), all(lint));
  }

  @Test
  public void validForeach() throws Exception {
    Linter lint = new Linter();
    expressions(lint, "{\"type\": \"ETL\", \"expression\": \"1\", \"foreach\": \"[1..3]\"}", true);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
  }

  @Test
  public void layoutQuery() throws Exception {
    Linter lint = new Linter();
    lint.queries = new HashSet<>(Arrays.asList("list", "insert"));
    lint.queryTypes.put("list", "read");
    lint.queryTypes.put("insert", "write");

    layout(lint, "{\"widget\": \"table\", \"query\": \"list\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    layout(lint, "{\"widget\": \"table\", \"query\": \"nope\"}");
    layout(lint, "{\"widget\": \"table\", \"query\": \"insert\"}");
    Assertions.assertEquals(2, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("unknown query in widget table: nope"), all(lint));
    Assertions.assertTrue(all(lint).contains("write query must not be used in widget table"),
        all(lint));
  }

  @Test
  public void queryArguments() throws Exception {
    Linter lint = new Linter();
    lint.queryTypes.put("list", "read");
    lint.queryTypes.put("all", "read");
    lint.queriesWithArguments.add("list");

    layout(lint, "{\"widget\": \"table\", \"query\": \"list\", \"arguments\": \"{'limit': 5}\"}");
    layout(lint, "{\"widget\": \"table\", \"query\": \"all\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    layout(lint, "{\"widget\": \"table\", \"query\": \"list\"}");
    layout(lint, "{\"widget\": \"table\", \"query\": \"list\", \"arguments\": \"\"}");
    // the empty arguments expression is reported too
    String all = all(lint);
    Assertions.assertEquals(2,
        lint.findings.stream().filter(f -> f.rule().equals("missing-query-arguments")).count(),
        all);
    Assertions.assertTrue(all.contains("no arguments set for query: list"), all);
  }

  @Test
  public void selectWithoutOptions() throws Exception {
    Linter lint = new Linter();
    lint.form(PAGE, "", json("{\"widget\": \"select\", \"options\": \"['a', 'b']\"}"), false);
    lint.form(PAGE, "", json("{\"widget\": \"string\"}"), false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    lint.form(PAGE, "", json("{\"widget\": \"multi select\"}"), false);
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("no options set for input: multi select"), all(lint));
  }

  @Test
  public void queryAndExpression() throws Exception {
    Linter lint = new Linter();
    lint.queryTypes.put("list", "read");

    layout(lint, "{\"widget\": \"table\", \"query\": \"list\"}");
    layout(lint, "{\"widget\": \"table\", \"expression\": \"1\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    layout(lint, "{\"widget\": \"table\", \"query\": \"list\", \"expression\": \"1\"}");
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("query is ignored because expression"), all(lint));
  }

  @Test
  public void layoutDatabase() throws Exception {
    Linter lint = new Linter();
    lint.databases = new HashSet<>(Arrays.asList("config", "northwind"));

    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\"}");
    layout(lint, "{\"widget\": \"table\", \"database\": \"dj/northwind\"}");
    layout(lint, "{\"widget\": \"analytics\", \"database\": \"config\"}");
    layout(lint, "{\"widget\": \"table\", \"database\": \"${db}\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    layout(lint, "{\"widget\": \"analytics\", \"database\": \"nope\"}");
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("unknown database in widget analytics: nope"),
        all(lint));
  }

  Linter referenceLint() {
    Linter lint = new Linter();
    lint.queries = new HashSet<>(Arrays.asList("list"));
    lint.databases = new HashSet<>(Arrays.asList("config", "northwind"));
    lint.functions = new HashSet<>(Arrays.asList("sendMail"));
    lint.libraries = new HashSet<>(Arrays.asList("unit-test"));
    return lint;
  }

  @Test
  public void validReferences() throws Exception {
    Linter lint = referenceLint();
    expressions(lint, "{\"expression\": "
        + "\"x ? $call('sendMail') : [$query('northwind', 'list'), $all('dj/northwind', 'T'), "
        + "$eval($use('unit-test')), $call(fn), function(){$read('config', 'page', 'p')}]\"}",
        false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
  }

  @Test
  public void builtInQueries() throws Exception {
    Linter lint = referenceLint();
    layout(lint, "{\"widget\": \"table\", \"database\": \"config\", \"query\": \"dj-navigation\"}");
    expressions(lint,
        "{\"expression\": \"[$query('config', 'dj-functions'), $query('config', 'dj-query-performance')]\"}",
        false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
    // built-in queries are not hinted as unused
    lint.finish();
    for (String q : Rules.BUILT_IN_QUERIES)
      Assertions.assertFalse(all(lint).contains("/" + q + ".json"), all(lint));
  }

  @Test
  public void missingCopilot() throws Exception {
    Linter lint = referenceLint();
    // dj-copilot is optional and called from built-in pages
    expressions(lint, "{\"expression\": \"$call('dj-copilot', {})\"}", false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
  }

  @Test
  public void danglingReferences() throws Exception {
    Linter lint = referenceLint();
    // unknown references in branches and lambdas that are never evaluated
    expressions(lint, "{\"expression\": "
        + "\"x ? $call('nope') : [$query('northwind', 'nope'), $all('nope', 'T'), "
        + "function(){$use('nope')}]\"}", false);
    String all = all(lint);
    Assertions.assertEquals(4, lint.findings.size(), all);
    Assertions.assertTrue(all.contains("unknown function in $call: nope"), all);
    Assertions.assertTrue(all.contains("unknown query in $query: nope"), all);
    Assertions.assertTrue(all.contains("unknown database in $all: nope"), all);
    Assertions.assertTrue(all.contains("unknown library in $use: nope"), all);
  }

  @Test
  public void unused() throws Exception {
    Linter lint = referenceLint();
    lint.queries = new HashSet<>(Arrays.asList("list", "orphanQuery"));
    lint.queryTypes.put("list", "read");
    lint.functions = new HashSet<>(Arrays.asList("sendMail", "orphanFunction", "etl"));
    // etl is not a $call type and must not be reported
    lint.calledFunctions.addAll(Arrays.asList("sendMail", "orphanFunction"));
    lint.libraries = new HashSet<>(Arrays.asList("unit-test", "lib", "orphanLibrary"));

    layout(lint, "{\"widget\": \"table\", \"query\": \"list\"}");
    expressions(lint, "{\"expression\": \"x ? $call('sendMail') : $eval($use('lib'))\"}", false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    lint.finish();
    String all = all(lint);
    Assertions.assertEquals(3, lint.findings.size(), all);
    Assertions.assertTrue(all.contains("dj-query-catalog/orphanQuery.json: hint: query"), all);
    Assertions.assertTrue(all.contains("dj-function/orphanFunction.json: hint: function"), all);
    Assertions.assertTrue(all.contains("dj-library/orphanLibrary.json: hint: library"), all);
    Assertions.assertTrue(lint.findings.stream().allMatch(f -> f.severity() == Severity.HINT));
  }

  @Test
  public void tableActions() throws Exception {
    Linter lint = referenceLint();
    lint.queries = new HashSet<>(Arrays.asList("reorder", "restock", "orphanQuery"));
    lint.queryTypes.put("reorder", "write");
    lint.queryTypes.put("restock", "write");

    // a table's actions (and their legacy name properties) are expressions
    expressions(lint, "{\"widget\": \"table\", \"actions\": "
        + "{\"Order\": \"selected.$query('northwind', 'reorder', {'product': ID})\"}}", false);
    expressions(lint, "{\"widget\": \"table\", \"properties\": "
        + "{\"Restock\": \"selected.$query('northwind', 'restock')\"}}", false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    lint.finish();
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("orphanQuery"), all(lint));
  }

  @Test
  public void roles() throws Exception {
    Linter lint = new Linter();
    lint.roles = new HashSet<>(Arrays.asList("admin", "authenticated"));
    // icons.roles is a string, not a role list, and must be ignored
    lint.record("dj-database", map("{\"ID\": \"dj/northwind\", \"roles\": [\"admin\"], \"icons\": "
        + "{\"roles\": \"person_search\"}, \"tables\": {\"T\": {\"ID\": \"dj/northwind/T\", "
        + "\"name\": \"T\", \"parent\": \"dj/northwind\", \"readRoles\": [\"admni\"], "
        + "\"writeRoles\": [\"authenticated\"]}}}"));
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("unknown role in readRoles: admni"), all(lint));
    Assertions.assertEquals("/tables/T/readRoles", lint.findings.get(0).path());
  }

  @Test
  public void encodedColumnId() throws Exception {
    Linter lint = new Linter();
    // "/" and "%" in a column name are encoded in the ID
    lint.record("dj-database",
        map("{\"ID\": \"dj/db\", \"tables\": {\"T\": {\"ID\": \"dj/db/T\", \"name\": \"T\", "
            + "\"parent\": \"dj/db\", \"properties\": {\"a/b%c\": {\"ID\": \"dj/db/T/a%2Fb%25c\", "
            + "\"parent\": \"dj/db/T\", \"name\": \"a/b%c\", \"type\": \"string\"}, \"plain\": "
            + "{\"ID\": \"dj/db/T/plain\", \"parent\": \"dj/db/T\", \"name\": \"plain\", "
            + "\"type\": \"string\"}}}}}"));
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    lint.record("dj-database",
        map("{\"ID\": \"dj/db\", \"tables\": {\"T\": {\"ID\": \"dj/db/T\", \"name\": \"T\", "
            + "\"parent\": \"dj/db\", \"properties\": {\"a/b\": {\"ID\": \"dj/db/T/a/b\", "
            + "\"parent\": \"dj/db/T\", \"name\": \"a/b\", \"type\": \"string\"}}}}}"));
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("ID must be parent + name"), all(lint));
    Assertions.assertEquals("/tables/T/properties/a~1b", lint.findings.get(0).path());
  }

  @Test
  public void editSchema() throws Exception {
    Linter lint = new Linter();
    // editRedirect is a Studio setting ("studio": true in widgets.json): still allowed
    // edit / create schemas are table schemas and carry the column metadata
    layout(lint, "{\"widget\": \"page\", \"children\": [{\"title\": \"Edit Record\","
        + "\"widget\": \"edit\", \"editRedirect\": \"record\", \"schema\": {\"type\": \"object\","
        + "\"properties\": {\"ID\": {\"ID\": \"dj/result/Ergebnis/ID\", \"parent\": "
        + "\"dj/result/Ergebnis\", \"name\": \"ID\", \"readOnly\": true, \"dbType\": \"serial\","
        + "\"type\": \"number\", \"pkpos\": 0, \"createOnly\": true}}}}]}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    // button schemas are written by hand and must not contain column metadata
    layout(lint, "{\"widget\": \"button\", \"schema\": {\"type\": \"object\","
        + "\"properties\": {\"x\": {\"type\": \"string\", \"dbType\": \"serial\"}}}}");
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("unknown form property: dbType"), all(lint));
    Assertions.assertEquals("/layout/schema/properties/x", lint.findings.get(0).path());
  }

  @Test
  public void deprecatedFormProperty() throws Exception {
    Linter lint = new Linter();
    // required: a list on the form (JSON schema) is fine, a flag on a field is deprecated
    layout(lint, "{\"widget\": \"button\", \"schema\": {\"type\": \"object\", \"required\": [\"x\"],"
        + "\"properties\": {\"x\": {\"type\": \"string\", \"required\": true}}}}");
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertEquals("deprecated-form-property", lint.findings.get(0).rule());
    Assertions.assertEquals("/layout/schema/properties/x", lint.findings.get(0).path());
    Assertions.assertTrue(all(lint).contains("form property required is deprecated: Classic UI"), all(lint));
  }

  @Test
  public void newUiClientFunctions() throws Exception {
    Linter lint = new Linter();
    expressions(lint, "{\"options\": \"$rest('/rest/ai/ais')\"}", false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
    // client functions are not available in the backend
    expressions(lint, "{\"expression\": \"$rest('/rest/ai/ais')\"}", true);
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
  }

  @Test
  public void inputs() throws Exception {
    // from widgets.json: the default input of each type plus the form's "widget" values
    Assertions.assertTrue(Rules.INPUTS.containsAll(List.of("string", "number", "boolean", "select",
        "json", "voice", "qrcode", "binary file with metadata")), "" + Rules.INPUTS);
    Linter lint = new Linter();
    lint.form(PAGE, "", json("{\"widget\": \"json\"}"), false);
    lint.form(PAGE, "", json("{\"widget\": \"jsn\"}"), false);
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("unknown widget type: jsn"), all(lint));
  }

  @Test
  public void testTry() throws Exception {
    Linter lint = new Linter();
    expressions(lint, "{\"expression\": \"$try(function(){$echo('test')})\"}", false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
  }

  @Test
  public void orphanedFiles(@TempDir Path model) throws Exception {
    Path q = Files.createDirectories(model.resolve("dj-query-catalog"));
    Path p = Files.createDirectories(model.resolve("page"));
    Files.writeString(q.resolve("list.json"), "{\"ID\": \"list\", \"query-pointer\": \"0.sql\"}");
    Files.writeString(q.resolve("list.0.sql"), "select 1");
    // pointer was removed / renamed
    Files.writeString(q.resolve("list.1.sql"), "select 2");
    // JSON was deleted
    Files.writeString(q.resolve("gone.0.sql"), "select 3");
    // nested pointer and encoded ID
    Files.writeString(p.resolve("a%2Fb.json"), "{\"ID\": \"a/b\", \"layout\": {\"widget\": "
        + "\"text\", \"markdown-pointer\": \"0.md\"}}");
    Files.writeString(p.resolve("a%2Fb.0.md"), "# hi");
    Files.writeString(p.resolve(".DS_Store"), "");

    Linter lint = new Linter();
    lint.modelDir = model.toFile();
    lint.finish();
    String all = all(lint);
    Assertions.assertEquals(2, lint.findings.size(), all);
    Assertions.assertTrue(all.contains("model/dj-query-catalog/gone.0.sql: warning: externalized"),
        all);
    Assertions.assertTrue(all.contains("model/dj-query-catalog/list.1.sql: warning: externalized"),
        all);

    // missing model folder
    lint = new Linter();
    lint.modelDir = new File(model.toFile(), "nope");
    lint.finish();
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
  }

  // rules from widgets.json

  @Test
  public void unknownWidgetAndProperty() throws Exception {
    Linter lint = new Linter();
    layout(lint, "{\"widget\": \"page\", \"children\": [{\"widget\": \"tabel\"}, "
        + "{\"widget\": \"text\", \"titel\": \"x\"}]}");
    Assertions.assertEquals(2, lint.findings.size(), all(lint));
    Finding widget = lint.findings.get(0);
    Assertions.assertEquals("unknown-widget", widget.rule());
    Assertions.assertEquals("/layout/children/0", widget.path());
    Finding prop = lint.findings.get(1);
    Assertions.assertEquals("unknown-property", prop.rule());
    Assertions.assertEquals(Severity.WARNING, prop.severity());
    Assertions.assertEquals(
        "model/page/test.json: warning: unknown property for widget text: titel (at /layout/children/1) [unknown-property]",
        prop.text());
  }

  @Test
  public void newUiWidgets() throws Exception {
    Linter lint = new Linter();
    // widgets and properties of the new UI (unknown to the classic UI's property lists)
    layout(lint, "{\"widget\": \"page\", \"frame\": {\"toolbar\": false}, \"children\": ["
        + "{\"widget\": \"heading\", \"text\": \"Hi\"}, {\"widget\": \"container\", \"class\": "
        + "\"md:col-span-6\", \"foreach\": \"[1, 2]\", \"children\": [{\"widget\": \"text\"}]}, "
        + "{\"widget\": \"button\", \"icon\": \"add\", \"onClick\": \"1\"}]}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
  }

  @Test
  public void deprecatedProperty() throws Exception {
    Linter lint = new Linter();
    layout(lint, "{\"widget\": \"button\", \"navigate\": \"'/page/x'\", \"createSchema\": {}}");
    layout(lint, "{\"widget\": \"aichat\", \"url\": \"x\"}");
    // deprecated without a message: reported with the description, common properties included
    layout(lint, "{\"widget\": \"text\", \"size\": 6}");
    layout(lint, "{\"widget\": \"table\", \"onchange\": \"1\"}");
    String all = all(lint);
    Assertions.assertEquals(5, lint.findings.size(), all);
    Assertions.assertTrue(all.contains("property size is deprecated for widget text: Legacy: width"), all);
    Assertions.assertTrue(all.contains("property onchange is deprecated for widget table: Legacy name of onChange"), all);
    Assertions.assertTrue(all.contains("property navigate is deprecated for widget button: use $navigate"), all);
    Assertions.assertTrue(all.contains("property createSchema is deprecated for widget button: use schema"), all);
    Assertions.assertTrue(all.contains("property url is deprecated for widget aichat: only supported by the legacy chat"), all);
  }

  @Test
  public void deprecatedWidget() throws Exception {
    Linter lint = new Linter();
    layout(lint, "{\"widget\": \"card\", \"text\": \"x\"}");
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertEquals("deprecated-widget", lint.findings.get(0).rule());
    Assertions.assertTrue(all(lint).contains("widget card is deprecated: Legacy: read as a container"), all(lint));
  }

  @Test
  public void appWidgets() throws Exception {
    Linter lint = new Linter();
    lint.define("widget", Map.of("ID", "my-kpi"));
    layout(lint, "{\"widget\": \"my-kpi\", \"metric\": \"sales\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
  }

  @Test
  public void ignoreRules() throws Exception {
    Linter lint = new Linter().ignore(List.of("unknown-property"));
    layout(lint, "{\"widget\": \"text\", \"titel\": \"x\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
  }

  @Test
  public void settingIgnore() throws Exception {
    Linter lint = new Linter().settings(map("{\"ignore\": [\"unknown-property\"]}"));
    layout(lint, "{\"widget\": \"text\", \"titel\": \"x\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));
    // other rules still run
    layout(lint, "{\"widget\": \"tabel\"}");
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
  }

  @Test
  public void settingSeverity() throws Exception {
    Linter lint = new Linter()
        .settings(map("{\"severity\": {\"unknown-property\": \"error\", \"unknown-widget\": \"Hint\"}}"));
    layout(lint, "{\"widget\": \"text\", \"titel\": \"x\"}");
    layout(lint, "{\"widget\": \"tabel\"}");
    Assertions.assertEquals(2, lint.findings.size(), all(lint));
    Assertions.assertEquals(Severity.ERROR, lint.findings.get(0).severity());
    Assertions.assertEquals(Severity.HINT, lint.findings.get(1).severity());
    // errors carry no severity in the text output
    Assertions.assertTrue(lint.text().startsWith(PAGE + ": unknown property"), lint.text());
    Assertions.assertTrue(lint.text().contains(PAGE + ": hint: unknown widget"), lint.text());
  }

  @Test
  public void settingUnknownSeverity() throws Exception {
    Exception e = Assertions.assertThrows(IllegalArgumentException.class,
        () -> new Linter().settings(map("{\"severity\": {\"unused\": \"fatal\"}}")));
    Assertions.assertTrue(e.getMessage().contains("unknown lint severity: fatal"), e.getMessage());
  }

  @Test
  public void argumentsOverrideSetting() throws Exception {
    // the app setting ignores unknown-property and makes unknown-widget a hint; the call's
    // arguments (applied after it) run unknown-property again as a hint and ignore unknown-widget
    Linter lint = new Linter()
        .settings(map("{\"ignore\": [\"unknown-property\"], "
            + "\"severity\": {\"unknown-widget\": \"hint\"}}"))
        .settings(map("{\"ignore\": [\"unknown-widget\"], "
            + "\"severity\": {\"unknown-property\": \"hint\"}}"));
    layout(lint, "{\"widget\": \"text\", \"titel\": \"x\"}");
    layout(lint, "{\"widget\": \"tabel\"}");
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertEquals("unknown-property", lint.findings.get(0).rule());
    Assertions.assertEquals(Severity.HINT, lint.findings.get(0).severity());
  }

  @Test
  public void danglingPointer() throws Exception {
    Linter lint = new Linter();
    lint.record("page", map("{\"ID\": \"p\", \"layout\": {\"widget\": \"text\", "
        + "\"markdown-pointer\": \"0.md\"}}"));
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("There must be a file called p.0.md"), all(lint));
    Assertions.assertEquals("/layout/markdown-pointer", lint.findings.get(0).path());
  }

  static List<String> rules(Linter lint) {
    return lint.findings.stream().map(Finding::rule).toList();
  }

  @Test
  public void evalData() throws Exception {
    // running '1 + ' & null with stubs fails, which is not what this test is about
    Linter lint = new Linter().ignore(List.of("expression-run"));
    expressions(lint, "{\"print\": \"$eval('1 + 2')\"}", false);
    expressions(lint, "{\"print\": \"$eval('$x' & '+ 1', {'x': value.x})\"}", false);
    expressions(lint, "{\"print\": \"$eval(('1'))\"}", false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    expressions(lint, "{\"print\": \"$eval(value.x)\"}", false);
    expressions(lint, "{\"print\": \"$eval('1 + ' & form.y)\"}", false);
    // in a branch that is not executed and in a function
    expressions(lint, "{\"expression\": \"false ? $eval($x) : 1\"}", true);
    expressions(lint, "{\"foreach\": \"function($v){$eval($v)}\"}", true);
    Assertions.assertEquals(List.of("eval-data", "eval-data", "eval-data", "eval-data"),
        rules(lint), all(lint));
    Assertions.assertEquals(Severity.WARNING, lint.findings.get(0).severity());
    Assertions.assertEquals("/print", lint.findings.get(0).path());
  }

  @Test
  public void indexedArrayPath() throws Exception {
    Linter lint = new Linter().ignore(List.of("expression-run"));
    expressions(lint, "{\"print\": \"[$l[a = 1]][-1].b\"}", false);
    expressions(lint, "{\"print\": \"($p := $all('x', 'T'); [$p[a > 0]][0].b)\"}", false);
    // fine: a variable, parentheses, no further step, no index
    expressions(lint, "{\"print\": \"($x := [$l[a = 1]]; $x[-1].b)\"}", false);
    expressions(lint, "{\"print\": \"($l[a = 1])[-1].b\"}", false);
    expressions(lint, "{\"print\": \"[$l[a = 1]][-1]\"}", false);
    expressions(lint, "{\"print\": \"[$l[a = 1]].b\"}", false);
    expressions(lint, "{\"print\": \"$l[a = 1][0].b\"}", false);
    Assertions.assertEquals(List.of("indexed-array-path", "indexed-array-path"),
        rules(lint).stream().filter(r -> r.equals("indexed-array-path")).toList(), all(lint));
  }

  @Test
  public void adHocQueryConcat() throws Exception {
    Linter lint = new Linter();
    lint.databases = new HashSet<>(Arrays.asList("config", "northwind"));
    expressions(lint, "{\"print\": \"$adHocQuery('northwind', 'select * from T')\"}", false);
    expressions(lint,
        "{\"print\": \"$adHocQueryGraph('northwind', 'select * from T where id=${id}', {'id': value.id})\"}",
        false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    expressions(lint,
        "{\"print\": \"$adHocQuery('northwind', 'select * from T where id=' & value.id)\"}",
        false);
    expressions(lint, "{\"print\": \"$adHocQueryGraph('northwind', $q)\"}", false);
    Assertions.assertEquals(List.of("adhoc-query-concat", "adhoc-query-concat"), rules(lint),
        all(lint));
    Assertions.assertTrue(all(lint).contains("$adHocQuery runs a computed query"), all(lint));
  }

  static String html(String script) throws Exception {
    return om.writeValueAsString(Map.of("widget", "html", "script", script));
  }

  @Test
  public void htmlSink() throws Exception {
    Linter lint = new Linter();
    layout(lint, html("el.innerHTML = ''\nel.innerHTML = '<b>fixed</b>';\n"
        + "el.innerHTML = sdk.escapeHtml(value.name)\nel.textContent = value.name\n"
        + "x = el.innerHTML\nif (el.innerHTML == '') {}\n"
        + "el.insertAdjacentHTML('beforeend', sanitize(html))"));
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    layout(lint, html("var a = 1\nel.innerHTML = '<b>' + value.name + '</b>'"));
    layout(lint, html("el.outerHTML += x"));
    layout(lint, html("el.insertAdjacentHTML('beforeend', value.html)"));
    layout(lint, html("document.write(value.html)"));
    Assertions.assertEquals(4, lint.findings.size(), all(lint));
    Assertions.assertTrue(lint.findings.stream().allMatch(f -> f.rule().equals("html-sink")),
        all(lint));
    Assertions.assertEquals("/layout/script", lint.findings.get(0).path());
    Assertions.assertTrue(lint.findings.get(0).message().startsWith("line 2: innerHTML"),
        all(lint));
    Assertions.assertTrue(all(lint).contains("document.write puts"), all(lint));
  }

  @Test
  public void htmlSinkReact() throws Exception {
    Linter lint = new Linter();
    layout(lint, om.writeValueAsString(Map.of("widget", "react-component", "source",
        "export default ({value}) => <div dangerouslySetInnerHTML={{__html: sdk.sanitize(value.html)}} />")));
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    layout(lint, om.writeValueAsString(Map.of("widget", "react-component", "source",
        "export default ({value}) => <div dangerouslySetInnerHTML={{__html: value.html}} />")));
    Assertions.assertEquals(List.of("html-sink"), rules(lint), all(lint));
    Assertions.assertEquals("/layout/source", lint.findings.get(0).path());
    Assertions.assertTrue(lint.findings.get(0).message().startsWith("line 1: dangerouslySetInnerHTML"),
        all(lint));
  }

  @Test
  public void builtInErDiagram() throws Exception {
    Linter lint = new Linter();
    lint.record("page", map(new String(
        getClass().getResourceAsStream("/model/page/ERDiagram.json").readAllBytes())));
    Assertions.assertFalse(rules(lint).contains("html-sink"), all(lint));
  }

  @Test
  public void widgetExpressions() throws Exception {
    // from widgets.json: properties typed $defs/expression (or contentMediaType
    // application/jsonata), per widget
    WidgetCatalog catalog = WidgetCatalog.get();
    Assertions.assertTrue(catalog.expressions("aichat").contains("onChat"));
    Assertions.assertTrue(
        catalog.expressions("button").containsAll(List.of("schemaExpression", "onScan", "if")));
    Assertions.assertTrue(catalog.expressions("datagrid").contains("columns"));
    Assertions.assertFalse(catalog.expressions("table").contains("columns"));
    Assertions.assertEquals(Set.of(), catalog.expressions("nope"));

    Linter lint = new Linter();
    expressions(lint, "{\"widget\": \"aichat\", \"onChat\": \"1 +\"}", false);
    expressions(lint, "{\"widget\": \"datagrid\", \"columns\": \"(\"}", false);
    Assertions.assertEquals(List.of("/onChat", "/columns"),
        lint.findings.stream().map(Finding::path).toList(), all(lint));
    Assertions.assertTrue(
        lint.findings.stream().allMatch(f -> f.rule().equals("expression-syntax")), all(lint));

    // not an expression in this widget, not a string, unknown widget
    lint = new Linter();
    expressions(lint, "{\"widget\": \"table\", \"columns\": [\"(\"]}", false);
    expressions(lint, "{\"widget\": \"datagrid\", \"columns\": {\"a\": 1}}", false);
    expressions(lint, "{\"widget\": \"nope\", \"onChat\": \"1 +\"}", false);
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    // in EXPRESSION_FIELDS as well: reported once
    lint = new Linter();
    expressions(lint, "{\"widget\": \"button\", \"if\": \"1 +\"}", false);
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
  }

  @Test
  public void unknownTable() throws Exception {
    Linter lint = new Linter();
    // not checked without metadata
    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"NOPE\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    lint.tables = Map.of("northwind", Set.of("EMPLOYEES", "ORDERS"));
    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"EMPLOYEES\"}");
    layout(lint, "{\"widget\": \"search\", \"database\": \"dj/northwind\", \"table\": \"ORDERS\"}");
    // computed, no database, a database without metadata
    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"${t}\"}");
    layout(lint, "{\"widget\": \"table\", \"database\": \"${db}\", \"table\": \"NOPE\"}");
    layout(lint, "{\"widget\": \"analytics\", \"table\": \"NOPE\"}");
    layout(lint, "{\"widget\": \"table\", \"database\": \"other\", \"table\": \"NOPE\"}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"EMPLOYEE\"}");
    layout(lint, "{\"widget\": \"analytics\", \"database\": \"northwind\", \"table\": \"nope\"}");
    Assertions.assertEquals(2, lint.findings.size(), all(lint));
    Assertions.assertTrue(lint.findings.stream().allMatch(f -> f.rule().equals("unknown-table")
        && f.severity() == Severity.WARNING), all(lint));
    Assertions.assertTrue(
        all(lint).contains("unknown table in widget table: EMPLOYEE (database northwind)"),
        all(lint));

    // in a database record's layouts, the database is the record's
    lint = new Linter();
    lint.tables = Map.of("northwind", Set.of("EMPLOYEES"));
    lint.record("dj-database", map("{\"ID\": \"dj/northwind\", \"tables\": {\"EMPLOYEES\": "
        + "{\"tableLayout\": {\"widget\": \"page\", \"children\": ["
        + "{\"widget\": \"table\", \"table\": \"EMPLOYEES\"},"
        + "{\"widget\": \"analytics\", \"table\": \"EMPLOYEE\"}]}}}}"));
    List<Finding> tables =
        lint.findings.stream().filter(f -> f.rule().equals("unknown-table")).toList();
    Assertions.assertEquals(1, tables.size(), all(lint));
    Assertions.assertEquals("/tables/EMPLOYEES/tableLayout/children/1", tables.get(0).path());

    // outside a database record, the database is not known
    layout(lint, "{\"widget\": \"analytics\", \"table\": \"EMPLOYEE\"}");
    Assertions.assertEquals(1,
        lint.findings.stream().filter(f -> f.rule().equals("unknown-table")).count(), all(lint));
  }

  static List<Finding> findings(Linter lint, String rule) {
    return lint.findings.stream().filter(f -> f.rule().equals(rule)).toList();
  }

  @Test
  public void unknownColumn() throws Exception {
    Linter lint = new Linter();
    // not checked without metadata
    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"EMPLOYEES\", "
        + "\"columns\": [\"NOPE\"]}");
    Assertions.assertEquals(0, lint.findings.size(), all(lint));

    lint.columns = Map.of("northwind", Map.of("EMPLOYEES", Set.of("EMPLOYEE_ID", "LAST_NAME"),
        "ORDER/DETAILS", Set.of("ORDER_ID", "QUANTITY")));
    layout(lint, "{\"widget\": \"table\", \"database\": \"dj/northwind\", "
        + "\"table\": \"EMPLOYEES\", \"columns\": [\"LAST_NAME\", \"EMPLOYEE_ID\"]}");
    layout(lint, "{\"widget\": \"editRelated\", "
        + "\"prop\": \"dj/northwind/ORDER%2FDETAILS/ORDER_ID\", \"columns\": [\"QUANTITY\"]}");
    // query / expression rows, computed names, unknown table, table or database not known
    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"EMPLOYEES\", "
        + "\"query\": \"list\", \"columns\": [\"NOPE\"]}");
    layout(lint, "{\"widget\": \"table\", \"expression\": \"[]\", \"columns\": [\"NOPE\"]}");
    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"${t}\", "
        + "\"columns\": [\"NOPE\"]}");
    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"OTHER\", "
        + "\"columns\": [\"NOPE\"]}");
    layout(lint, "{\"widget\": \"edit\", \"columns\": [\"NOPE\"]}");
    layout(lint, "{\"widget\": \"actionTable\", \"columns\": [\"NOPE\"]}");
    Assertions.assertEquals(0, findings(lint, "unknown-column").size(), all(lint));

    layout(lint, "{\"widget\": \"table\", \"database\": \"northwind\", \"table\": \"EMPLOYEES\", "
        + "\"columns\": [\"LAST_NAME\", \"LASTNAME\"]}");
    layout(lint, "{\"widget\": \"editRelated\", "
        + "\"prop\": \"dj/northwind/ORDER%2FDETAILS/ORDER_ID\", \"columns\": [\"QTY\"]}");
    Assertions.assertEquals(2, findings(lint, "unknown-column").size(), all(lint));
    Assertions.assertTrue(all(lint).contains(
        "unknown column in widget table: LASTNAME (table northwind/EMPLOYEES)"), all(lint));
    Assertions.assertTrue(all(lint).contains(
        "unknown column in widget editRelated: QTY (table northwind/ORDER/DETAILS)"), all(lint));
    Assertions.assertEquals(Severity.WARNING, findings(lint, "unknown-column").get(0).severity());

    // in a table's layouts, edit / create / table use that table
    lint = new Linter();
    lint.columns = Map.of("northwind", Map.of("EMPLOYEES", Set.of("EMPLOYEE_ID", "LAST_NAME")));
    lint.record("dj-database", map("{\"ID\": \"dj/northwind\", \"tables\": {\"EMPLOYEES\": {"
        + "\"instanceLayout\": {\"widget\": \"page\", \"children\": ["
        + "{\"widget\": \"edit\", \"columns\": [\"LAST_NAME\", \"FIRST\"]}]},"
        + "\"tableLayout\": {\"widget\": \"page\", \"children\": ["
        + "{\"widget\": \"create\", \"columns\": [\"EMPLOYEE_ID\"]},"
        + "{\"widget\": \"table\", \"columns\": [\"ID\"]}]}}}}"));
    List<Finding> columns = findings(lint, "unknown-column");
    Assertions.assertEquals(2, columns.size(), all(lint));
    Assertions.assertEquals("/tables/EMPLOYEES/instanceLayout/children/0", columns.get(0).path());
    Assertions.assertTrue(columns.get(0).message().contains("FIRST"), all(lint));
    Assertions.assertEquals("/tables/EMPLOYEES/tableLayout/children/1", columns.get(1).path());
  }

  @Test
  public void wrongType() throws Exception {
    // from widgets.json, also via $ref ($defs/perPage: integer) and type lists (title)
    WidgetCatalog catalog = WidgetCatalog.get();
    Assertions.assertEquals(Set.of("boolean"), catalog.types("table", "card"));
    Assertions.assertEquals(Set.of("integer"), catalog.types("table", "perPage"));
    Assertions.assertEquals(Set.of("string", "null"), catalog.types("text", "title"));
    Assertions.assertNull(catalog.types("button", "properties"));

    Linter lint = new Linter();
    layout(lint, "{\"widget\": \"table\", \"card\": false, \"perPage\": 10, \"size\": 2.0, "
        + "\"title\": null, \"columns\": [\"A\"], \"style\": {}}");
    layout(lint, "{\"widget\": \"nope\", \"card\": \"false\"}");
    layout(lint, "{\"widget\": \"spreadsheet\", \"url\": 1}");
    Assertions.assertEquals(0, findings(lint, "wrong-type").size(), all(lint));

    layout(lint, "{\"widget\": \"table\", \"card\": \"false\", \"perPage\": \"10\", "
        + "\"size\": 1.5, \"columns\": \"A\", \"title\": 1}");
    List<Finding> wrong = findings(lint, "wrong-type");
    Assertions.assertEquals(5, wrong.size(), all(lint));
    Assertions.assertTrue(all(lint).contains(
        "property card of widget table must be boolean, not string: \"false\""), all(lint));
    Assertions.assertTrue(
        all(lint).contains("property title of widget table must be null or string, not integer"),
        all(lint));
    Assertions.assertEquals(Severity.WARNING, wrong.get(0).severity());
  }

  @Test
  public void invalidValue() throws Exception {
    Linter lint = new Linter();
    layout(lint, "{\"widget\": \"table\", \"perPage\": 10, \"mode\": \"auto\", \"size\": 12}");
    layout(lint, "{\"widget\": \"analytics\", \"perPage\": 25.0, \"chart\": \"none\", "
        + "\"columns\": [{\"name\": \"A\", \"aggregation\": \"SUM\"}], "
        + "\"filter\": [{\"operator\": \"IN\", \"input\": \"select\"}]}");
    // another type: wrong-type's; unknown widget
    layout(lint, "{\"widget\": \"chart\", \"chart\": [\"pie3d\"]}");
    // perPage: its enum lists suggestions
    layout(lint, "{\"widget\": \"table\", \"perPage\": 7}");
    layout(lint, "{\"widget\": \"nope\", \"chart\": \"pie3d\"}");
    Assertions.assertEquals(0, findings(lint, "invalid-value").size(), all(lint));

    layout(lint, "{\"widget\": \"chart\", \"chart\": \"pie3d\", \"size\": 13}");
    layout(lint, "{\"widget\": \"table\", \"mode\": \"tablet\", \"fxHide\": \"lt-xl\"}");
    layout(lint, "{\"widget\": \"analytics\", \"columns\": [{\"name\": \"A\"}, "
        + "{\"name\": \"B\", \"aggregation\": \"MEDIAN\"}]}");
    List<Finding> invalid = findings(lint, "invalid-value");
    Assertions.assertEquals(5, invalid.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("invalid value for chart of widget chart: \"pie3d\" "
        + "(allowed: \"bar\", \"line\", \"pie\", \"doughnut\", \"radar\", \"polarArea\")"),
        all(lint));
    Assertions.assertTrue(
        all(lint).contains("invalid value for size of widget chart: 13 (allowed: 1 to 12)"),
        all(lint));
    Assertions.assertTrue(all(lint).contains(
        "invalid value for mode of widget table: \"tablet\" "
            + "(allowed: \"mobile\", \"desktop\", \"auto\")"),
        all(lint));
    Finding nested = invalid.get(4);
    Assertions.assertEquals("/layout/columns/1/aggregation", nested.path());
    Assertions.assertTrue(nested.message().startsWith(
        "invalid value for columns[1].aggregation of widget analytics: \"MEDIAN\""), all(lint));
    Assertions.assertEquals(Severity.WARNING, nested.severity());
  }

  @Test
  public void invalidPattern() throws Exception {
    // from widgets.json: the form field keys with format regex
    Assertions.assertEquals(Set.of("pattern"), WidgetCatalog.get().formRegexKeys());

    Linter lint = new Linter();
    layout(lint, "{\"widget\": \"button\", \"schema\": {\"type\": \"object\", \"properties\": {"
        + "\"zip\": {\"type\": \"string\", \"pattern\": \"^[0-9]{5}$\"},"
        + "\"code\": {\"type\": \"string\", \"pattern\": \"[A-Z\"}}}}");
    List<Finding> invalid = findings(lint, "invalid-pattern");
    Assertions.assertEquals(1, invalid.size(), all(lint));
    Assertions.assertEquals("/layout/schema/properties/code/pattern", invalid.get(0).path());
    Assertions.assertTrue(
        invalid.get(0).message().startsWith("invalid regular expression in pattern: "),
        all(lint));
    Assertions.assertTrue(invalid.get(0).message().endsWith(" of [A-Z"), all(lint));
    Assertions.assertEquals(Severity.WARNING, invalid.get(0).severity());
  }

  @Test
  public void requiredNotAProperty() throws Exception {
    Linter lint = new Linter();
    layout(lint, "{\"widget\": \"button\", \"schema\": {\"type\": \"object\", "
        + "\"required\": [\"name\"], \"properties\": {\"name\": {\"type\": \"string\"}, "
        + "\"address\": {\"type\": \"object\", \"required\": [\"city\"], "
        + "\"properties\": {\"city\": {\"type\": \"string\"}}}}}}");
    // edit / create: the fields are the table's columns
    layout(lint, "{\"widget\": \"edit\", \"schema\": {\"required\": [\"LAST_NAME\"], "
        + "\"properties\": {\"FIRST_NAME\": {\"title\": \"First\"}}}}");
    Assertions.assertEquals(0, findings(lint, "required-not-a-property").size(), all(lint));

    layout(lint, "{\"widget\": \"button\", \"schema\": {\"type\": \"object\", "
        + "\"required\": [\"nam\"], \"properties\": {\"name\": {\"type\": \"string\"}, "
        + "\"address\": {\"type\": \"object\", \"required\": [\"zip\"], "
        + "\"properties\": {\"city\": {\"type\": \"string\"}}}}}}");
    layout(lint, "{\"widget\": \"variable\", \"schema\": {\"required\": [\"x\"]}}");
    List<Finding> required = findings(lint, "required-not-a-property");
    Assertions.assertEquals(3, required.size(), all(lint));
    Assertions.assertEquals("/layout/schema/required", required.get(0).path());
    Assertions.assertEquals("required field is not a property of the form: nam",
        required.get(0).message());
    Assertions.assertEquals("/layout/schema/properties/address/required", required.get(1).path());
    Assertions.assertEquals(Severity.WARNING, required.get(0).severity());
  }

  @Test
  public void json() throws Exception {
    Linter lint = new Linter();
    Assertions.assertEquals("no warnings", lint.text());
    layout(lint, "{\"widget\": \"tabel\"}");
    Assertions.assertEquals(List.of(Map.of("file", PAGE, "path", "/layout", "rule",
        "unknown-widget", "severity", "error", "message", "unknown widget: tabel")), lint.json());
  }

  @Test
  public void tableOnlyConfigured() throws Exception {
    // a table the database does not have (no ID from its metadata): its layout references count,
    // its metadata is not checked
    Linter lint = referenceLint();
    lint.queries = new HashSet<>(Arrays.asList("list", "victims"));
    lint.record("dj-database", map("{\"ID\": \"dj/northwind\", \"tables\": {\"EVENT\": "
        + "{\"properties\": {\"id\": {}}, \"instanceLayout\": {\"widget\": \"page\", "
        + "\"children\": [{\"widget\": \"table\", \"query\": \"victims\"}]}}}}"));
    lint.finish();
    Assertions.assertTrue(lint.isUsed("query", "victims"));
    Assertions.assertEquals(1, lint.findings.size(), all(lint));
    Assertions.assertTrue(all(lint).contains("dj-query-catalog/list.json"), all(lint));
  }

  @Test
  public void missingTable() throws Exception {
    Linter lint = new Linter();
    lint.tables = new java.util.HashMap<>(Map.of("northwind", Set.of("EMPLOYEES")));
    lint.record("dj-database", map("{\"ID\": \"dj/northwind\", \"tables\": "
        + "{\"EMPLOYEES\": {\"ID\": \"dj/northwind/EMPLOYEES\", \"name\": \"EMPLOYEES\", "
        + "\"parent\": \"dj/northwind\"}, \"EVENT/LOG\": {\"dj-label\": \"${id}\"}}}"));
    // no metadata for the database (e.g. offline): its tables are not checked
    lint.record("dj-database", map("{\"ID\": \"dj/offline\", \"tables\": {\"T\": {}}}"));
    Assertions.assertEquals(List.of(Map.of("file", "model/dj-database/dj/northwind.json", "path",
        "/tables/EVENT~1LOG", "rule", "missing-table", "severity", "warning", "message",
        "table EVENT/LOG is configured but database northwind does not have it")), lint.json());
  }
}
