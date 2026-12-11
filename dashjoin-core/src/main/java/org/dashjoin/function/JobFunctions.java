package org.dashjoin.function;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * JSONata functions for jobs (see Jobs): $startJob, $cancelJob, $jobs, $jobProgress
 */
public class JobFunctions {

  /**
   * $startJob(function, argument?): runs the catalog function as a job and returns immediately
   */
  @SuppressWarnings("rawtypes")
  public static class StartJob extends AbstractVarArgFunction<Map<String, Object>> {

    @Override
    public Map<String, Object> run(List arg) throws Exception {
      if (arg.isEmpty() || !(arg.get(0) instanceof String))
        throw new IllegalArgumentException(getHelp());
      return Jobs.start(sc, services, (String) arg.get(0), arg.size() > 1 ? arg.get(1) : null);
    }

    @Override
    public List<Class> getArgumentClassList() {
      return Arrays.asList(String.class, Object.class);
    }

    @Override
    public String getID() {
      return "startJob";
    }

    @Override
    public String getType() {
      return "write";
    }

    @Override
    public String getHelp() {
      return "Arguments required: $startJob(function, argument?)";
    }
  }

  /**
   * $cancelJob(function): cancels the running job at its next check point; false if it is not
   * running
   */
  @SuppressWarnings("rawtypes")
  public static class CancelJob extends AbstractVarArgFunction<Boolean> {

    @Override
    public Boolean run(List arg) throws Exception {
      if (arg.isEmpty() || !(arg.get(0) instanceof String))
        throw new IllegalArgumentException(getHelp());
      return Jobs.cancel(sc, (String) arg.get(0));
    }

    @Override
    public List<Class> getArgumentClassList() {
      return Arrays.asList(String.class);
    }

    @Override
    public String getID() {
      return "cancelJob";
    }

    @Override
    public String getType() {
      return "write";
    }

    @Override
    public String getHelp() {
      return "Arguments required: $cancelJob(function)";
    }
  }

  /**
   * $jobs(): the queued and running jobs (non-admins see their own)
   */
  @SuppressWarnings("rawtypes")
  public static class ListJobs extends AbstractVarArgFunction<List<Map<String, Object>>> {

    @Override
    public List<Map<String, Object>> run(List arg) throws Exception {
      return Jobs.list(sc);
    }

    @Override
    public String getID() {
      return "jobs";
    }

    @Override
    public String getType() {
      return "read";
    }
  }

  /**
   * $jobProgress(status?): writes the optional progress status of the current job; also a
   * cancellation point: throws if the job was cancelled. Does nothing outside a job.
   */
  @SuppressWarnings("rawtypes")
  public static class JobProgress extends AbstractVarArgFunction<Void> {

    @Override
    public Void run(List arg) throws Exception {
      Jobs.checkCancel();
      if (!arg.isEmpty() && arg.get(0) != null)
        Jobs.status("" + arg.get(0));
      return null;
    }

    @Override
    public List<Class> getArgumentClassList() {
      return Arrays.asList(Object.class);
    }

    @Override
    public String getID() {
      return "jobProgress";
    }

    @Override
    public String getType() {
      return "read";
    }

    @Override
    public String getHelp() {
      return "Arguments: $jobProgress(status?)";
    }
  }
}
