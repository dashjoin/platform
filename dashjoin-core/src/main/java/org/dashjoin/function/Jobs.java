package org.dashjoin.function;

import java.security.Principal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.dashjoin.model.Table;
import org.dashjoin.service.ACLContainerRequestFilter;
import org.dashjoin.service.PojoDatabase;
import org.dashjoin.service.Services;
import org.eclipse.microprofile.config.ConfigProvider;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.quartz.JobBuilder;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobExecutionContext;
import org.quartz.JobKey;
import org.quartz.ObjectAlreadyExistsException;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.impl.matchers.GroupMatcher;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.arc.Arc;
import io.quarkus.arc.InstanceHandle;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.core.SecurityContext;

/**
 * Jobs: catalog functions run by Quartz ($startJob, cron), see dashjoin-newui#94.
 *
 * A job may run on any node and any Quartz thread. Quartz holds the job state: one non-durable
 * job per running function (key = function ID, group "dj-job") with a single trigger. Quartz
 * deletes the job when its run ends, so a second start while the key exists fails. The job's data
 * map holds strings only (function, argument as JSON, user, roles, start time, cancel flag), so it
 * can move to a clustered JDBC store later.
 *
 * Cancelling is cooperative: $cancelJob writes cancel=true into the job's data map. The running
 * job reads it at most every POLL_MS and throws a CancelledException at the next check point
 * (checkCancel): every platform JSONata function call, $jobProgress and the ETL loops.
 *
 * The only node-local state is a cache of the jobs executing on this node (for an immediate cancel
 * and the progress status shown by $jobs); Quartz stays authoritative.
 */
public class Jobs {

  private static final Logger log = Logger.getLogger(Jobs.class.getName());

  private static final ObjectMapper om = new ObjectMapper();

  /**
   * Quartz group of the jobs, keeps them apart from the jobs Quarkus creates for cron
   */
  public static final String GROUP = "dj-job";

  /**
   * data map keys (all values are strings)
   */
  static final String FUNCTION = "function";
  static final String ARGUMENT = "argument";
  static final String USER = "user";
  static final String EMAIL = "email";
  static final String ROLES = "roles";
  static final String STARTED = "started";
  static final String CANCEL = "cancel";

  /**
   * how often a running job re-reads its cancel flag (and writes its progress status)
   */
  static long POLL_MS = 1000;

  /**
   * roles that are not necessarily listed in dj-role
   */
  static final List<String> BUILTIN_ROLES = Arrays.asList("admin", "authenticated", "scheduler");

  /**
   * thrown at a check point once the job was cancelled; unchecked so it passes through all layers
   */
  public static class CancelledException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public CancelledException(String name) {
      super("Job " + name + " was cancelled by the user");
    }
  }

  /**
   * a job executing on this node
   */
  public static class Job {
    public final String name;
    volatile boolean cancel;
    volatile long lastPoll = System.currentTimeMillis();
    volatile String status;
    final Services services;

    Job(String name, Services services) {
      this.name = name;
      this.services = services;
    }
  }

  /**
   * the job of the current thread (the job's Quartz thread and the worker threads it starts)
   */
  private static final ThreadLocal<Job> current = new ThreadLocal<>();

  /**
   * jobs executing on this node
   */
  static final Map<String, Job> running = new ConcurrentHashMap<>();

  /**
   * set by tests: a scheduler instead of the Quarkus one
   */
  static Scheduler override;

  public static void setScheduler(Scheduler scheduler) {
    override = scheduler;
  }

  /**
   * the Quartz scheduler; fails if it is not running
   */
  public static Scheduler scheduler() throws SchedulerException {
    Scheduler s = override;
    if (s == null)
      try {
        InstanceHandle<Scheduler> h = Arc.container().instance(Scheduler.class);
        if (h.isAvailable())
          s = h.get();
      } catch (RuntimeException e) {
        log.log(Level.FINE, "no Quartz scheduler", e);
      }
    if (s == null || !s.isStarted() || s.isShutdown())
      throw new SchedulerException(
          "The job scheduler is not running (set quarkus.scheduler.start-mode=forced)");
    return s;
  }

  public static Job current() {
    return current.get();
  }

  /**
   * makes a worker thread part of a job (null: no job)
   */
  public static void setCurrent(Job job) {
    if (job == null)
      current.remove();
    else
      current.set(job);
  }

  /**
   * is t (or one of its causes) a cancel
   */
  public static boolean isCancelled(Throwable t) {
    for (int i = 0; t != null && i < 20; i++, t = t.getCause())
      if (t instanceof CancelledException)
        return true;
    return false;
  }

  static JobKey key(String name) {
    return JobKey.jobKey(name, GROUP);
  }

  /**
   * schedules the catalog function as a job and returns immediately
   */
  public static Map<String, Object> start(SecurityContext sc, Services services, String function,
      Object argument) throws Exception {
    if (function == null || function.isBlank())
      throw new IllegalArgumentException("Syntax: $startJob(function, argument?)");

    // fail now (not later in the job) if the function does not exist or is not allowed
    ACLContainerRequestFilter.check(sc, services.getConfig().getFunction(function));

    JobDataMap m = new JobDataMap();
    m.put(FUNCTION, function);
    m.put(ARGUMENT, om.writeValueAsString(argument));
    Principal p = sc.getUserPrincipal();
    if (p != null) {
      m.put(USER, p.getName());
      if (p instanceof JsonWebToken)
        m.put(EMAIL, ACLContainerRequestFilter.getEmail(sc));
    }
    m.put(ROLES, String.join(",", roles(sc, services)));
    m.put(STARTED, Instant.now().toString());
    m.put(CANCEL, "false");

    JobDetail job = JobBuilder.newJob(FunctionJob.class).withIdentity(key(function))
        .storeDurably(false).requestRecovery(true).usingJobData(m).build();
    Trigger trigger = TriggerBuilder.newTrigger().withIdentity(function, GROUP).forJob(job)
        .startNow().build();
    try {
      scheduler().scheduleJob(job, trigger);
    } catch (ObjectAlreadyExistsException e) {
      throw new IllegalStateException("Function " + function + " is already running");
    }
    Map<String, Object> res = new LinkedHashMap<>();
    res.put("job", function);
    res.put("status", "started");
    return res;
  }

  /**
   * the roles of sc as a list (a job runs without the request, so they are copied)
   */
  static List<String> roles(SecurityContext sc, Services services) throws Exception {
    Set<String> candidates = new LinkedHashSet<>(BUILTIN_ROLES);
    for (Map<String, Object> role : ((PojoDatabase) services.getConfig())
        .all(Table.ofName("dj-role"), null, null, null, false, null))
      if (role.get("ID") instanceof String)
        candidates.add((String) role.get("ID"));
    List<String> res = new ArrayList<>();
    for (String role : candidates)
      if (sc.isUserInRole(role))
        res.add(role);
    return res;
  }

  /**
   * cancels the job (at its next check point); false if it is not running
   */
  public static boolean cancel(SecurityContext sc, String name) throws Exception {
    if (name == null || name.isBlank())
      throw new IllegalArgumentException("Syntax: $cancelJob(function)");
    Scheduler s = scheduler();
    JobKey key = key(name);
    JobDetail jd = s.getJobDetail(key);
    if (jd == null)
      return false;
    String user = jd.getJobDataMap().getString(USER);
    String me = sc.getUserPrincipal() == null ? null : sc.getUserPrincipal().getName();
    if (!sc.isUserInRole("admin") && (me == null || !Objects.equals(me, user)))
      throw new ForbiddenException("Only the user who started the job or an admin can cancel it");

    jd.getJobDataMap().put(CANCEL, "true");
    // a job with a trigger cannot be replaced with addJob(jd, true)
    s.addJob(jd, true, true);
    // the job may have ended between getJobDetail and addJob: do not leave a job without a trigger
    // behind, it would block the function forever
    if (s.getTriggersOfJob(key).isEmpty())
      s.deleteJob(key);

    // on this node: cancel right away
    Job local = running.get(name);
    if (local != null)
      local.cancel = true;
    return true;
  }

  /**
   * is a job for this function queued or running; false if the scheduler is not running
   */
  public static boolean exists(String name) {
    try {
      return scheduler().checkExists(key(name));
    } catch (SchedulerException e) {
      return false;
    }
  }

  /**
   * the jobs that are queued or running; non-admins only see their own
   */
  public static List<Map<String, Object>> list(SecurityContext sc) throws Exception {
    Scheduler s = scheduler();
    Set<JobKey> executing = new LinkedHashSet<>();
    for (JobExecutionContext c : s.getCurrentlyExecutingJobs())
      executing.add(c.getJobDetail().getKey());
    String me = sc.getUserPrincipal() == null ? null : sc.getUserPrincipal().getName();
    List<Map<String, Object>> res = new ArrayList<>();
    for (JobKey key : s.getJobKeys(GroupMatcher.jobGroupEquals(GROUP))) {
      JobDetail jd = s.getJobDetail(key);
      if (jd == null)
        continue;
      JobDataMap m = jd.getJobDataMap();
      if (!sc.isUserInRole("admin") && (me == null || !me.equals(m.getString(USER))))
        continue;
      Job local = running.get(key.getName());
      Map<String, Object> job = new LinkedHashMap<>();
      job.put("name", key.getName());
      job.put("function", m.getString(FUNCTION));
      job.put("user", m.getString(USER));
      job.put("started", m.getString(STARTED));
      job.put("state", executing.contains(key) ? "running" : "queued");
      job.put("cancelling", "true".equals(m.getString(CANCEL)));
      if (local != null && local.status != null)
        job.put("status", local.status);
      res.add(job);
    }
    return res;
  }

  /**
   * check point: throws a CancelledException if the current job was cancelled; does nothing
   * outside a job
   */
  public static void checkCancel() {
    Job job = current.get();
    if (job == null)
      return;
    if (!job.cancel) {
      long now = System.currentTimeMillis();
      if (now - job.lastPoll >= POLL_MS) {
        job.lastPoll = now;
        try {
          JobDetail jd = scheduler().getJobDetail(key(job.name));
          if (jd != null && "true".equals(jd.getJobDataMap().getString(CANCEL)))
            job.cancel = true;
        } catch (SchedulerException e) {
          log.log(Level.FINE, "cannot read the cancel flag of " + job.name, e);
        }
      }
    }
    if (job.cancel)
      throw new CancelledException(job.name);
  }

  /**
   * progress of the current job: shown by $jobs() and written to the function's record (at most
   * every POLL_MS); does nothing outside a job
   */
  public static void status(String status) throws Exception {
    Job job = current.get();
    if (job == null || status == null)
      return;
    record(job.services, job.name, Map.<String, Object>of("status", status));
  }

  /**
   * serializes writes of start / end / status to the function records (ConfigDB workaround)
   */
  public static final Object RECORD_LOCK = new Object();

  /**
   * minimum time between two status-only writes of a function's record (ms). The records are
   * files in the model folder, possibly on network storage, so progress is written sparingly
   */
  static long STATUS_INTERVAL_MS = ConfigProvider.getConfig()
      .getOptionalValue("dashjoin.function.status-interval", Long.class).orElse(10000L);

  /**
   * when the status of a function was last written
   */
  static final Map<String, Long> lastStatusWrite = new ConcurrentHashMap<>();

  /**
   * writes start / end / status to the function's record in dj-function. Updates with start or end
   * are written right away; status-only updates (progress) at most every STATUS_INTERVAL_MS per
   * function, the others are dropped (the status of a job stays current in memory for $jobs())
   */
  public static void record(Services services, String function, Map<String, Object> update)
      throws Exception {
    if (function == null)
      return;

    if (update.containsKey("status")) {
      Job job = running.get(function);
      if (job != null)
        job.status = "" + update.get("status");
    }

    long now = System.currentTimeMillis();
    if (update.containsKey("start") || update.containsKey("end"))
      lastStatusWrite.put(function, now);
    else {
      Long last = lastStatusWrite.get(function);
      if (last != null && now - last < STATUS_INTERVAL_MS)
        return;
      lastStatusWrite.put(function, now);
    }

    synchronized (RECORD_LOCK) {
      services.getConfig().getDatabase(services.getDashjoinID() + "/config")
          .update(Table.ofName("dj-function"), Map.<String, Object>of("ID", function), update);
    }
  }

  /**
   * the user and roles copied by start
   */
  static SecurityContext securityContext(JobDataMap m) {
    String user = m.getString(USER);
    String email = m.getString(EMAIL);
    String roles = m.getString(ROLES);
    List<String> list =
        roles == null || roles.isEmpty() ? List.of() : Arrays.asList(roles.split(","));
    Principal principal =
        user == null ? null : email == null ? () -> user : new JobToken(user, email);
    return new SecurityContext() {
      @Override
      public boolean isUserInRole(String role) {
        return list.contains(role);
      }

      @Override
      public boolean isSecure() {
        return true;
      }

      @Override
      public Principal getUserPrincipal() {
        return principal;
      }

      @Override
      public String getAuthenticationScheme() {
        return "job";
      }
    };
  }

  /**
   * a principal that keeps the email of an OpenID user (row level security uses it)
   */
  static class JobToken implements JsonWebToken {
    final String name;
    final String email;

    JobToken(String name, String email) {
      this.name = name;
      this.email = email;
    }

    @Override
    public String getName() {
      return name;
    }

    @Override
    public Set<String> getClaimNames() {
      return Set.of("email");
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getClaim(String claimName) {
      return "email".equals(claimName) ? (T) email : null;
    }
  }
}
