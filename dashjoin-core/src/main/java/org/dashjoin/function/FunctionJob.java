package org.dashjoin.function;

import static org.dashjoin.util.MapUtil.of;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.dashjoin.mapping.AbstractSource;
import org.dashjoin.service.ExMapper;
import org.dashjoin.service.Services;
import org.quartz.InterruptableJob;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.arc.Arc;
import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.ws.rs.core.SecurityContext;

/**
 * The Quartz job that runs a catalog function (see Jobs). Runs with the user and roles copied by
 * Jobs.start. Writes start / end / status to the function's record; ETL functions (AbstractSource)
 * write their own.
 */
@RegisterForReflection
public class FunctionJob implements InterruptableJob {

  private static final Logger log = Logger.getLogger(FunctionJob.class.getName());

  private static final ObjectMapper om = new ObjectMapper();

  /**
   * set by tests: the services to use instead of the CDI beans
   */
  static Services services;
  static FunctionService functionService;

  volatile Jobs.Job job;

  @Override
  public void execute(JobExecutionContext ctx) {
    JobDataMap m = ctx.getMergedJobDataMap();
    String name = ctx.getJobDetail().getKey().getName();
    String function = m.getString(Jobs.FUNCTION);
    Services services = FunctionJob.services != null ? FunctionJob.services
        : Arc.container().instance(Services.class).get();
    FunctionService fs = functionService != null ? functionService
        : Arc.container().instance(FunctionService.class).get();

    Jobs.Job job = new Jobs.Job(name, services);
    job.cancel = "true".equals(m.getString(Jobs.CANCEL));
    this.job = job;
    Jobs.running.put(name, job);
    Jobs.setCurrent(job);
    boolean writesOwnStatus = false;
    try {
      writesOwnStatus =
          (Object) services.getConfig().getFunction(function) instanceof AbstractSource;
      if (!writesOwnStatus)
        Jobs.record(services, function, of("start", new Date(), "end", null, "status",
            ctx.isRecovering() ? "restarted after a server failure" : "running..."));
      SecurityContext sc = Jobs.securityContext(m);
      String arg = m.getString(Jobs.ARGUMENT);
      Object argument = arg == null ? null : om.readValue(arg, Object.class);
      fs.callInternal(sc, function, argument);
      if (!writesOwnStatus)
        Jobs.record(services, function, of("end", new Date(), "status", "success"));
    } catch (Throwable e) {
      boolean cancelled = Jobs.isCancelled(e);
      if (cancelled)
        log.info("job " + name + " cancelled");
      else
        log.log(Level.WARNING, "error in job " + name, e);
      if (!writesOwnStatus)
        try {
          Jobs.record(services, function, of("end", new Date(), "status",
              cancelled ? "cancelled by user" : "Error: " + ExMapper.getMessage(e)));
        } catch (Exception e2) {
          log.log(Level.WARNING, "cannot write the status of " + function, e2);
        }
    } finally {
      Jobs.setCurrent(null);
      Jobs.running.remove(name, job);
    }
  }

  /**
   * cancel on this node (scheduler.interrupt): only sets the flag, the job ends at its next check
   * point. The thread is not interrupted, since that can break file and database I/O.
   */
  @Override
  public void interrupt() {
    Jobs.Job job = this.job;
    if (job != null)
      job.cancel = true;
  }
}
