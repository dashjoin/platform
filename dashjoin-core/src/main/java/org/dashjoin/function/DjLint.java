package org.dashjoin.function;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import org.dashjoin.function.lint.Linter;
import org.dashjoin.function.lint.Rules;
import org.dashjoin.model.AbstractDatabase;
import org.dashjoin.model.Table;
import org.dashjoin.service.PojoDatabase;
import org.dashjoin.util.Home;

/**
 * $djLint(): lints the App. The checks are rules (org.dashjoin.function.lint.Rules) run by the
 * walker org.dashjoin.function.lint.Linter; widget and form properties come from widgets.json
 * (/assets/schema/widgets.json), the same declarations the new UI and VS Code use.
 *
 * Arguments (optional): {"format": "json"} returns the findings as a list of {file, path, rule,
 * severity, message} instead of text; {"ignore": ["rule-id", ...]} switches rules off;
 * {"severity": {"rule-id": "error" | "warning" | "hint"}} changes their severity.
 *
 * The app-wide settings are the dj-config record "lint" (type json, the value has the same ignore
 * and severity keys). The arguments override it.
 */
public class DjLint extends AbstractFunction<Map<String, Object>, Object> {

  public static List<String> CLIENT_FUNCTIONS =
      Arrays.asList("confirm", "setVariable", "getVariable", "prompt", "alert", "notify", "refresh",
          "reload", "log", "navigate", "clearCache", "log", "translate", "stopSpeech", "speak",
          "sleep", "dialog", "progress", "setActiveStep", "stepForward", "stepBack", "sse");

  /**
   * client functions only the new UI has (dashjoin-newui src/sdk/expression.ts clientActions)
   */
  public static List<String> NEWUI_CLIENT_FUNCTIONS = Arrays.asList("rest", "login", "loginWith",
      "register", "resetPassword", "acceptLegal", "download");

  /**
   * the client functions of both UIs
   */
  public static List<String> allClientFunctions() {
    List<String> res = new ArrayList<>(CLIENT_FUNCTIONS);
    res.addAll(NEWUI_CLIENT_FUNCTIONS);
    return res;
  }

  public static List<String> INPUTS = Rules.INPUTS;

  public static List<String> OPTION_INPUTS = Rules.OPTION_INPUTS;

  public static List<String> FILE_INPUTS = Rules.FILE_INPUTS;

  /**
   * the folders that define what the App references (dj-role) or are linted, in this order
   */
  /** the dj-config record holding the app's lint settings */
  public static final String SETTING = "lint";

  /** runs a dj-library record's tests, returning a message per failed test */
  static final String UNIT_TEST_FAILURES = "$eval($use('unit-test'))($)[ok = false]"
      + ".(id & '.' & test & ': ' & ($exists(error) ? error"
      + " : 'was ' & $string(actual) & ' expected ' & $string(expected)))";

  static final List<String> FOLDERS = Arrays.asList("dj-role", "Dashjoin", "dj-query-catalog",
      "widget", "page", "dj-database", "dj-function", "dj-config", "dj-library");

  @Override
  public Object run(Map<String, Object> arg) throws Exception {
    if (!sc.isUserInRole("admin"))
      throw new Exception("must be admin to lint the App");

    Linter lint = new Linter();
    lint.modelDir = Home.get().getFile("model");
    lint.unitTests = test -> {
      try {
        Object failed = expressionService.resolve(sc, UNIT_TEST_FAILURES, test);
        if (failed == null)
          return null;
        return failed instanceof List<?> l
            ? String.join("; ", l.stream().map(Object::toString).toList())
            : failed.toString();
      } catch (Exception e) {
        return e.getMessage();
      }
    };

    Map<String, List<Map<String, Object>>> records = new LinkedHashMap<>();
    for (String folder : FOLDERS)
      records.put(folder, new ArrayList<>(
          expressionService.getData().all(sc, "config", folder, null, null, null, false, null)));
    // reading dj-database drops the tables the database does not have (e.g. not created yet in
    // this instance), and with them their layouts: lint the records as configured
    if (services.getConfig() instanceof PojoDatabase config)
      records.put("dj-database", new ArrayList<>(config.databasesAsConfigured()));

    for (Map<String, Object> setting : records.get("dj-config"))
      if (SETTING.equals(setting.get("ID")) && setting.get("json") instanceof Map<?, ?> value)
        lint.settings(value);
    lint.settings(arg);

    lint.defineAll();
    lint.tables = new HashMap<>();
    lint.columns = new HashMap<>();
    for (AbstractDatabase db : services.getConfig().getDatabases())
      // no metadata (yet), e.g. the database is offline: its tables are not checked
      if (db.ID != null && db.tables != null && !db.tables.isEmpty()) {
        String name = Rules.stripDj(db.ID);
        lint.tables.put(name, new HashSet<>(db.tables.keySet()));
        Map<String, Set<String>> columns = new HashMap<>();
        for (Entry<String, Table> t : db.tables.entrySet())
          // no columns (yet): the table's columns are not checked
          if (t.getValue() != null && t.getValue().properties != null
              && !t.getValue().properties.isEmpty())
            columns.put(t.getKey(), new HashSet<>(t.getValue().properties.keySet()));
        lint.columns.put(name, columns);
      }
    for (Entry<String, List<Map<String, Object>>> e : records.entrySet())
      for (Map<String, Object> item : e.getValue())
        lint.define(e.getKey(), item);

    for (Entry<String, List<Map<String, Object>>> e : records.entrySet())
      if (!e.getKey().equals("dj-role"))
        for (Map<String, Object> item : e.getValue())
          lint.record(e.getKey(), item);

    lint.finish();

    if (arg != null && "json".equals(arg.get("format")))
      return lint.json();
    return lint.text();
  }

  @SuppressWarnings("unchecked")
  @Override
  public Class<Map<String, Object>> getArgumentClass() {
    return (Class<Map<String, Object>>) (Class<?>) Map.class;
  }
}
