package org.dashjoin.function;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.dashjoin.expression.ExpressionService;
import org.dashjoin.service.Services;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.quartz.Scheduler;
import org.quartz.impl.StdSchedulerFactory;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.core.SecurityContext;

/**
 * jobs ($startJob, $cancelJob, $jobs, $jobProgress) on an in-memory Quartz scheduler
 */
@QuarkusTest
public class JobsTest {

  /**
   * $testSleep(ms): a slow platform function
   */
  @SuppressWarnings("rawtypes")
  public static class Sleep extends AbstractVarArgFunction<Integer> {
    @Override
    public Integer run(List arg) throws Exception {
      int ms = ((Number) arg.get(0)).intValue();
      Thread.sleep(ms);
      return ms;
    }

    @Override
    public String getID() {
      return "testSleep";
    }
  }

  @Inject
  Services services;

  @Inject
  FunctionService functionService;

  @Inject
  ExpressionService expressionService;

  Scheduler scheduler;

  @BeforeEach
  public void before() throws Exception {
    Properties p = new Properties();
    p.put("org.quartz.scheduler.instanceName", "jobstest");
    p.put("org.quartz.threadPool.threadCount", "2");
    p.put("org.quartz.jobStore.class", "org.quartz.simpl.RAMJobStore");
    scheduler = new StdSchedulerFactory(p).getScheduler();
    scheduler.start();
    Jobs.setScheduler(scheduler);
    Jobs.POLL_MS = 50;
    FunctionJob.services = services;
    FunctionJob.functionService = functionService;
  }

  @AfterEach
  public void after() throws Exception {
    scheduler.shutdown(true);
    Jobs.setScheduler(null);
    Jobs.POLL_MS = 1000;
    FunctionJob.services = null;
    FunctionJob.functionService = null;
  }

  @AfterAll
  public static void cleanup() {
    // status records written by the jobs
    for (String id : new String[] {"jobloop", "jobquick"})
      new File("model/dj-function/" + id + ".json").delete();
  }

  SecurityContext user(String name, boolean admin) {
    SecurityContext sc = Mockito.mock(SecurityContext.class);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.anyString())).thenReturn(false);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.eq("authenticated"))).thenReturn(true);
    Mockito.when(sc.isUserInRole(ArgumentMatchers.eq("admin"))).thenReturn(admin);
    Mockito.when(sc.getUserPrincipal()).thenReturn(() -> name);
    return sc;
  }

  Object eval(SecurityContext sc, String expression) throws Exception {
    return expressionService.resolve(sc, expression, null);
  }

  void waitFor(java.util.function.BooleanSupplier condition, String what) throws Exception {
    long end = System.currentTimeMillis() + 10000;
    while (!condition.getAsBoolean()) {
      if (System.currentTimeMillis() > end)
        Assertions.fail("timeout waiting for " + what);
      Thread.sleep(20);
    }
  }

  @SuppressWarnings("unchecked")
  Map<String, Object> record(String id) throws Exception {
    return (Map<String, Object>) eval(user("admin", true), "$read('config', 'dj-function', '"
        + id + "')");
  }

  @Test
  public void testStartRunsOnceAndCancels() throws Exception {
    SecurityContext admin = user("admin", true);

    Assertions.assertEquals(Map.of("job", "jobloop", "status", "started"),
        eval(admin, "$startJob('jobloop')"));

    // only one at a time
    Exception e =
        Assertions.assertThrows(Exception.class, () -> eval(admin, "$startJob('jobloop')"));
    Assertions.assertTrue(e.getMessage().contains("already running"), e.getMessage());

    // running, with progress
    waitFor(() -> Jobs.running.get("jobloop") != null
        && Jobs.running.get("jobloop").status != null, "job progress");
    List<?> jobs = (List<?>) eval(admin, "$jobs()");
    Assertions.assertEquals(1, jobs.size());
    Map<?, ?> job = (Map<?, ?>) jobs.get(0);
    Assertions.assertEquals("jobloop", job.get("function"));
    Assertions.assertEquals("admin", job.get("user"));
    Assertions.assertEquals("running", job.get("state"));

    // another user may not cancel it
    Assertions.assertThrows(Exception.class,
        () -> eval(user("joe", false), "$cancelJob('jobloop')"));

    // cancel
    Assertions.assertEquals(true, eval(admin, "$cancelJob('jobloop')"));
    waitFor(() -> !Jobs.exists("jobloop"), "job to end");
    Assertions.assertEquals("cancelled by user", record("jobloop").get("status"));
    Assertions.assertNotNull(record("jobloop").get("end"));

    // not running anymore
    Assertions.assertEquals(false, eval(admin, "$cancelJob('jobloop')"));
    Assertions.assertEquals(List.of(), eval(admin, "$jobs()"));
  }

  @Test
  public void testSuccessStatus() throws Exception {
    SecurityContext admin = user("admin", true);
    eval(admin, "$startJob('jobquick')");
    waitFor(() -> !Jobs.exists("jobquick"), "job to end");
    Assertions.assertEquals("success", record("jobquick").get("status"));
    // can be started again
    eval(admin, "$startJob('jobquick')");
    waitFor(() -> !Jobs.exists("jobquick"), "job to end");
  }

  @Test
  public void testCancelNotAllowedForOthers() throws Exception {
    eval(user("joe", true), "$startJob('jobloop')");
    try {
      Assertions.assertThrows(ForbiddenException.class,
          () -> Jobs.cancel(user("jane", false), "jobloop"));
      // the user who started it
      Assertions.assertTrue(Jobs.cancel(user("joe", false), "jobloop"));
    } finally {
      Jobs.cancel(user("admin", true), "jobloop");
      waitFor(() -> !Jobs.exists("jobloop"), "job to end");
    }
  }

  @Test
  public void testStatusWritesThrottled() throws Exception {
    String id = "jobquick";
    Jobs.record(services, id,
        org.dashjoin.util.MapUtil.of("start", "s", "end", null, "status", "s0"));
    Assertions.assertEquals("s0", record(id).get("status"));

    // progress right after: not written
    Jobs.record(services, id, Map.of("status", "s1"));
    Assertions.assertEquals("s0", record(id).get("status"));

    // after the interval: written
    Jobs.lastStatusWrite.put(id, System.currentTimeMillis() - Jobs.STATUS_INTERVAL_MS - 1);
    Jobs.record(services, id, Map.of("status", "s2"));
    Assertions.assertEquals("s2", record(id).get("status"));

    // end: always written
    Jobs.record(services, id, Map.of("end", "e", "status", "done"));
    Assertions.assertEquals("done", record(id).get("status"));
  }

  @Test
  public void testOutsideJob() throws Exception {
    // $jobProgress does nothing outside a job
    Assertions.assertNull(eval(user("admin", true), "$jobProgress('x')"));
  }

  @Test
  public void testTryDoesNotSwallowCancel() throws Exception {
    Jobs.Job job = new Jobs.Job("x", services);
    job.cancel = true;
    Jobs.setCurrent(job);
    try {
      Exception e = Assertions.assertThrows(Exception.class,
          () -> eval(user("admin", true),
              "$try(function() { $testSleep(1) }, function($e) { 1 })"));
      Assertions.assertTrue(Jobs.isCancelled(e), e.toString());
    } finally {
      Jobs.setCurrent(null);
    }
  }

  @Test
  public void testSaveTableCancels() throws Exception {
    // $saveTable joins the job: cancelled before anything is written
    Jobs.Job job = new Jobs.Job("x", services);
    job.cancel = true;
    Jobs.setCurrent(job);
    try {
      Exception e = Assertions.assertThrows(Exception.class,
          () -> new SaveTableRunner().run());
      Assertions.assertTrue(Jobs.isCancelled(e), e.toString());
    } finally {
      Jobs.setCurrent(null);
    }
  }

  /**
   * calls SaveTable directly: in JSONata, the adapter's own check point would cancel it first
   */
  class SaveTableRunner {
    void run() throws Exception {
      SaveTable f = new SaveTable();
      f.init(user("admin", true), services, expressionService, false);
      f.run(List.of("Ignore", "junit", "jobstest", List.of(Map.of("ID", 1)), "ID"));
    }
  }

  @Test
  public void testUnknownFunction() throws Exception {
    Assertions.assertThrows(Exception.class, () -> eval(user("admin", true), "$startJob('nope')"));
  }

  @Test
  public void testSchedulerNotRunning() throws Exception {
    scheduler.shutdown(true);
    Exception e =
        Assertions.assertThrows(Exception.class,
            () -> eval(user("admin", true), "$startJob('jobquick')"));
    Assertions.assertTrue(e.getMessage().contains("scheduler is not running"), e.getMessage());
    Assertions.assertFalse(Jobs.exists("jobquick"));
  }
}
