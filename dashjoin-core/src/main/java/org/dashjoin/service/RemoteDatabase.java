package org.dashjoin.service;

import static org.dashjoin.util.Escape.e;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.dashjoin.function.RestJson;
import org.dashjoin.model.AbstractDatabase;
import org.dashjoin.model.Property;
import org.dashjoin.model.QueryMeta;
import org.dashjoin.model.Table;
import org.dashjoin.service.Data.Choice;
import org.dashjoin.service.QueryEditor.AddColumnRequest;
import org.dashjoin.service.QueryEditor.DistinctRequest;
import org.dashjoin.service.QueryEditor.InitialQueryRequest;
import org.dashjoin.service.QueryEditor.MoveColumnRequest;
import org.dashjoin.service.QueryEditor.QueryDatabase;
import org.dashjoin.service.QueryEditor.QueryResponse;
import org.dashjoin.service.QueryEditor.RemoveColumnRequest;
import org.dashjoin.service.QueryEditor.RenameRequest;
import org.dashjoin.service.QueryEditor.SetWhereRequest;
import org.dashjoin.service.QueryEditor.SortRequest;
import org.dashjoin.service.ddl.SchemaChange;
import org.dashjoin.util.MapUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.WebApplicationException;

/**
 * Client for remote databases
 */
@SuppressWarnings("unchecked")
public class RemoteDatabase extends AbstractDatabase {

  private static final ObjectMapper objectMapper = new ObjectMapper();

  /**
   * service URL
   */
  public String url;

  /**
   * optional HTTP basic authentication user name
   */
  public String username;

  /**
   * optional HTTP basic authentication password
   */
  public String password;

  @Override
  public String displayUrl() {
    return url;
  }

  /**
   * uses RestJson to communicate with the server. In case a "Schema not set" error is detected,
   * setSchema is called and the call is repeated
   */
  Object call(String method, Object arguments) throws Exception {
    RestJson client = new RestJson() {
      @Override
      public String password() throws Exception {
        return RemoteDatabase.this.password();
      }
    };
    client.url = url + "/" + method;
    client.username = username;
    client.method = "POST";
    client.contentType = "application/json";
    client.headers = MapUtil.of("Accept", "application/json");
    try {
      return client.run(arguments);
    } catch (WebApplicationException e) {
      if (e.getResponse().getStatus() == 572) {
        call("setSchema/" + e(ID), services.getConfig().getDatabase(ID).tables);
        return client.run(arguments);
      } else
        throw e;
    }
  }

  @Override
  public List<Map<String, Object>> query(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    return (List<Map<String, Object>>) call("query",
        MapUtil.of("query", info.query, "arguments", arguments));
  }

  @Override
  public List<Map<String, Object>> queryGraph(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    return (List<Map<String, Object>>) call("queryGraph",
        MapUtil.of("query", info.query, "arguments", arguments));
  }

  @Override
  public Map<String, Property> queryMeta(QueryMeta info, Map<String, Object> arguments)
      throws Exception {
    Map<String, Map<String, Object>> res = (Map<String, Map<String, Object>>) call("queryMeta",
        MapUtil.of("query", info.query, "arguments", arguments));
    if (res == null)
      return null;
    Map<String, Property> props = new LinkedHashMap<>();
    for (Entry<String, Map<String, Object>> e : res.entrySet())
      props.put(e.getKey(), objectMapper.convertValue(e.getValue(), Property.class));
    return props;
  }

  @Override
  public List<Map<String, Object>> all(Table s, Integer offset, Integer limit, String sort,
      boolean descending, Map<String, Object> arguments) throws Exception {
    String u = "all/" + e(s.name) + "?";
    if (offset != null)
      u = u + "offset=" + offset + "&";
    if (limit != null)
      u = u + "limit=" + limit + "&";
    if (sort != null)
      u = u + "sort=" + URLEncoder.encode(sort, StandardCharsets.UTF_8) + "&";
    u = u + "descending=" + descending;
    return (List<Map<String, Object>>) call(u, arguments);
  }

  /**
   * lets the remote database do the lookup rather than transferring the entire table
   */
  @Override
  public List<Choice> keys(Table s, String prefix, Integer limit, Map<String, Object> arguments)
      throws Exception {
    String u = "keys/" + e(s.name) + "?";
    if (limit != null)
      u = u + "limit=" + limit + "&";
    if (prefix != null)
      u = u + "prefix=" + URLEncoder.encode(prefix, StandardCharsets.UTF_8);
    try {
      List<Choice> res = new ArrayList<>();
      for (Object choice : (List<Object>) call(u, arguments))
        res.add(objectMapper.convertValue(choice, Choice.class));
      return res;
    } catch (WebApplicationException e) {
      // built with an SDK that does not have this method yet
      if (e.getResponse().getStatus() == 404)
        return super.keys(s, prefix, limit, arguments);
      throw e;
    }
  }

  @Override
  public void create(Table m, Map<String, Object> object) throws Exception {
    object.putAll((Map<String, Object>) call("create/" + e(m.name), object));
  }

  @Override
  public Map<String, Object> read(Table s, Map<String, Object> search) throws Exception {
    Object res = call("read/" + e(s.name), search);
    if (res instanceof Map)
      return (Map<String, Object>) res;
    else
      return null;
  }

  @Override
  public boolean update(Table s, Map<String, Object> search, Map<String, Object> object)
      throws Exception {
    return Boolean.TRUE
        .equals(call("update/" + e(s.name), MapUtil.of("search", search, "object", object)));
  }

  @Override
  public boolean delete(Table s, Map<String, Object> search) throws Exception {
    return Boolean.TRUE.equals(call("delete/" + e(s.name), search));
  }

  @Override
  public List<String> getTablesInQuery(String query) throws Exception {
    throw new UnsupportedOperationException();
  }

  @Override
  public Map<String, Object> connectAndCollectMetadata() throws Exception {
    return (Map<String, Object>) call("connectAndCollectMetadata/" + e(ID), null);
  }

  @Override
  public void close() throws Exception {
    call("close", null);
  }

  @Override
  public QueryEditorInternal getQueryEditor() {
    return new RemoteDatabaseEditor();
  }

  @Override
  public SchemaChange getSchemaChange() {
    return new RemoteSchemaChange();
  }

  public class RemoteDatabaseEditor implements QueryEditorInternal {

    @Override
    public QueryResponse rename(RenameRequest ac) throws Exception {
      return qr(call("rename", ac));
    }

    @Override
    public QueryResponse distinct(DistinctRequest ac) throws Exception {
      return qr(call("distinct", ac));
    }

    @Override
    public QueryResponse sort(SortRequest ac) throws Exception {
      return qr(call("sort", ac));
    }

    @Override
    public QueryResponse addColumn(AddColumnRequest ac) throws Exception {
      return qr(call("addColumn", ac));
    }

    @Override
    public QueryResponse removeColumn(RemoveColumnRequest ac) throws Exception {
      return qr(call("removeColumn", ac));
    }

    @Override
    public QueryResponse setWhere(SetWhereRequest ac) throws Exception {
      return qr(call("setWhere", ac));
    }

    @Override
    public QueryResponse setGroupBy(SetWhereRequest ac) throws Exception {
      return qr(call("setGroupBy", ac));
    }

    @Override
    public QueryResponse moveColumn(MoveColumnRequest ac) throws Exception {
      return qr(call("moveColumn", ac));
    }

    @Override
    public QueryResponse noop(QueryDatabase query) throws Exception {
      return qr(call("noop", query));
    }

    @Override
    public QueryResponse getInitialQuery(InitialQueryRequest ac) throws Exception {
      return qr(call("getInitialQuery", ac));
    }

    QueryResponse qr(Object object) {
      Map<String, Object> map = (Map<String, Object>) object;
      return objectMapper.convertValue(map, QueryResponse.class);
    }
  }

  public class RemoteSchemaChange implements SchemaChange {

    @Override
    public void createTable(String table, String keyName, String keyType) throws Exception {
      if (keyName == null)
        call("createTable/" + e(table), null);
      else
        call("createTable/" + e(table) + "/" + e(keyName) + "/" + e(keyType), null);
    }

    @Override
    public void dropTable(String table) throws Exception {
      call("dropTable/" + e(table), null);
    }

    @Override
    public void renameTable(String table, String newName) throws Exception {
      call("renameTable/" + e(table) + "/" + e(newName), null);
    }

    @Override
    public void createColumn(String table, String columnName, String columnType) throws Exception {
      call("createColumn/" + e(table) + "/" + e(columnName) + "/" + e(columnType), null);
    }

    @Override
    public void renameColumn(String table, String column, String newName) throws Exception {
      call("renameColumn/" + e(table) + "/" + e(column) + "/" + e(newName), null);
    }

    @Override
    public void alterColumn(String table, String column, String newType) throws Exception {
      call("alterColumn/" + e(table) + "/" + e(column) + "/" + e(newType), null);
    }

    @Override
    public void dropColumn(String table, String column) throws Exception {
      call("dropColumn/" + e(table) + "/" + e(column), null);
    }
  }
}
