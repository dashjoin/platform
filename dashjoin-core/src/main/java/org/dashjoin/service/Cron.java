package org.dashjoin.service;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import org.dashjoin.function.Jobs;
import org.dashjoin.model.Table;
import io.quarkus.runtime.Startup;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.scheduler.Scheduled;
import io.quarkus.scheduler.Scheduler;
import io.quarkus.scheduler.Trigger;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.SecurityContext;
import java.util.logging.Logger;

@Startup
@ApplicationScoped
public class Cron {
  private static final Logger log = Logger.getLogger(Cron.class.getName());

  @Inject
  Scheduler scheduler;

  /**
   * not used here: this injection point keeps the Quartz scheduler bean, which Jobs looks up with
   * Arc. Quarkus removes beans that are never injected.
   */
  @Inject
  Instance<org.quartz.Scheduler> quartz;

  @Inject
  Services services;

  /**
   * startup bean must not throw exceptions
   */
  public void onStart(@Observes StartupEvent ev) {
    try {
      resetSchedule();
    } catch (Exception e) {
      log.log(Level.SEVERE, "Error while starting scheduler", e);
    }
  }

  public Map<String, Object> resetSchedule() throws Exception {

    // map of job to error / next runtime
    Map<String, Object> res = new HashMap<>();

    if (!scheduler.isStarted())
      // we are in a unit test
      return res;

    // unschedule all jobs
    for (Trigger t : scheduler.getScheduledJobs())
      scheduler.unscheduleJob(t.getId());

    // jobs run as "scheduler"
    SecurityContext sc = new SecurityContext() {
      @Override
      public boolean isUserInRole(String role) {
        return role.equals("scheduler");
      }

      @Override
      public boolean isSecure() {
        return false;
      }

      @Override
      public Principal getUserPrincipal() {
        return null;
      }

      @Override
      public String getAuthenticationScheme() {
        return null;
      }
    };

    // schedule any function with "cron" or "every"
    for (Map<String, Object> f : services.getConfig().getConfigDatabase()
        .all(Table.ofName("dj-function"), null, null, null, false, null)) {
      String id = (String) f.get("ID");
      String cron = (String) f.get("cron");
      String every = (String) f.get("every");
      if (cron != null) {
        try {
          log.info("scheduling " + id + " " + cron);
          Trigger t = scheduler.newJob((String) id).setCron(cron).setTask(ctx -> {
            startJob(sc, id, "cron");
          }).setConcurrentExecution(Scheduled.ConcurrentExecution.SKIP).schedule();
          res.put(t.getId(), "" + t.getNextFireTime());
        } catch (Exception cronEx) {
          log.warning("cron syntax error: " + cronEx);
          res.put(id, cronEx.toString());
        }
      }
      if (every != null) {
        try {
          log.info("scheduling " + id + " " + every);
          Trigger t = scheduler.newJob((String) id).setInterval(every).setTask(ctx -> {
            startJob(sc, id, "interval");
          }).setConcurrentExecution(Scheduled.ConcurrentExecution.SKIP).schedule();
          res.put(t.getId(), "" + t.getNextFireTime());
        } catch (Exception cronEx) {
          log.warning("cron syntax error: " + cronEx);
          res.put(id, cronEx.toString());
        }
      }
    }
    return res;
  }

  /**
   * starts the scheduled function as a job (see Jobs): it runs on a Quartz thread, only once at a
   * time and can be cancelled; a run that finds the function still running is skipped
   */
  void startJob(SecurityContext sc, String id, String kind) {
    try {
      log.info("starting " + kind + " scheduled " + id);
      Jobs.start(sc, services, id, null);
    } catch (IllegalStateException e) {
      log.info("skipping " + kind + " scheduled " + id + ": " + e.getMessage());
    } catch (Exception e) {
      log.log(Level.SEVERE, "error starting scheduled job " + id, e);
    }
  }
}
