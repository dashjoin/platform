package org.dashjoin.service;

import java.security.Principal;
import java.util.Arrays;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.UriInfo;
import org.dashjoin.function.AbstractConfigurableFunction;
import org.dashjoin.function.Email;
import org.dashjoin.model.QueryMeta;
import org.dashjoin.model.Table;
import org.dashjoin.service.ACLContainerRequestFilter.Operation;
import org.dashjoin.util.MapUtil;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import com.sun.security.auth.UnixPrincipal;
import io.quarkus.test.junit.QuarkusTest;

/**
 * test the global ACL filter
 */
@QuarkusTest
public class ACLContainerRequestFilterTest {

  @Test
  public void testFunction() {
    SecurityContext sc = Mockito.mock(SecurityContext.class);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.contains("authenticated"))).thenReturn(true);
    AbstractConfigurableFunction<?, ?> function = new Email();
    Assertions.assertThrows(ForbiddenException.class, () -> {
      ACLContainerRequestFilter.check(sc, function);
    });
    function.roles = Arrays.asList("authenticated");
    ACLContainerRequestFilter.check(sc, function);
  }

  @Test
  public void testQueryMeta() {
    SecurityContext sc = Mockito.mock(SecurityContext.class);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.contains("authenticated"))).thenReturn(true);
    QueryMeta query = new QueryMeta();
    Assertions.assertThrows(ForbiddenException.class, () -> {
      ACLContainerRequestFilter.check(sc, query);
    });
    query.roles = Arrays.asList("authenticated");
    ACLContainerRequestFilter.check(sc, query);
  }

  @Test
  public void testDatabase() {
    SecurityContext sc = Mockito.mock(SecurityContext.class);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.contains("authenticated"))).thenReturn(true);
    SQLDatabase db = new SQLDatabase();
    Table table = Table.ofName("table");

    Assertions.assertThrows(ForbiddenException.class, () -> {
      ACLContainerRequestFilter.check(sc, db, table);
    });

    db.readRoles = Arrays.asList("authenticated");
    ACLContainerRequestFilter.check(sc, db, table);
    Assertions.assertThrows(ForbiddenException.class, () -> {
      ACLContainerRequestFilter.check(sc, db, table, Operation.DELETE);
    });

    db.readRoles = Arrays.asList("authenticated");
    db.writeRoles = Arrays.asList("authenticated");
    ACLContainerRequestFilter.check(sc, db, table);
  }

  @Test
  public void testDatabaseAcl() {
    // sc only in role "authenticated"
    SecurityContext sc = Mockito.mock(SecurityContext.class);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.contains("authenticated"))).thenReturn(true);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.contains("admin"))).thenReturn(false);
    Principal user = Mockito.mock(Principal.class);
    Mockito.when(user.getName()).thenReturn("user");
    Mockito.when(sc.getUserPrincipal()).thenReturn(user);

    SQLDatabase db = new SQLDatabase();
    db.readRoles = Arrays.asList("authenticated");

    Table admin = Table.ofName("admin");
    admin.readRoles = Arrays.asList("admin");

    // this table inherits the DB roles
    Table authenticated = Table.ofName("authenticated");

    Table rowacl = Table.ofName("rowacl");
    rowacl.tenantColumn = "col";
    rowacl.roleMappings = MapUtil.of("other", "tenant");

    db.tables.put("admin", admin);
    db.tables.put("authenticated", authenticated);
    db.tables.put("rowacl", rowacl);

    ACLContainerRequestFilter.check(sc, db, authenticated);
    Assertions.assertThrows(ForbiddenException.class, () -> {
      ACLContainerRequestFilter.check(sc, db, admin);
    });

    Assertions.assertThrows(ForbiddenException.class, () -> {
      ACLContainerRequestFilter.check(sc, db);
    });

    Assertions.assertThrows(ForbiddenException.class, () -> {
      // authenticated has no access to table
      ACLContainerRequestFilter.check(sc, db, rowacl);
    });

    // user has a role mapping on table
    rowacl.roleMappings = MapUtil.of("authenticated", "tenant");
    ACLContainerRequestFilter.check(sc, db, rowacl);

    Assertions.assertThrows(ForbiddenException.class, () -> {
      // authenticated has no access to entire table
      rowacl.writeRoles = Arrays.asList("authenticated");
      ACLContainerRequestFilter.check(sc, db, rowacl, Operation.UPDATE);
    });
  }

  /**
   * request context for the given path and security context
   */
  ContainerRequestContext request(String path, SecurityContext sc) {
    UriInfo uriInfo = Mockito.mock(UriInfo.class);
    Mockito.when(uriInfo.getPath()).thenReturn(path);
    ContainerRequestContext ctx = Mockito.mock(ContainerRequestContext.class);
    Mockito.when(ctx.getUriInfo()).thenReturn(uriInfo);
    Mockito.when(ctx.getSecurityContext()).thenReturn(sc);
    return ctx;
  }

  /**
   * make sure GET throws 401 unauthorized
   */
  @Test
  public void testFilter() throws Exception {
    Assertions.assertThrows(NotAuthorizedException.class, () -> {
      ACLContainerRequestFilter f = new ACLContainerRequestFilter();
      f.filter(request("/", null));
    });
  }

  /**
   * authenticated requests pass the filter
   */
  @Test
  public void testQuery() throws Exception {
    SecurityContext sc = Mockito.mock(SecurityContext.class);
    Mockito.when(sc.getUserPrincipal()).thenReturn(new UnixPrincipal("root"));
    Mockito.when(sc.isUserInRole(ArgumentMatchers.anyString())).thenReturn(true);
    ACLContainerRequestFilter f = new ACLContainerRequestFilter();
    f.filter(request("/database/query/list", sc));
  }

}
