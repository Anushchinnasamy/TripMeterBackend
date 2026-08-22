package com.tripmeter.jobs;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.jobs.dto.JobRunSummary;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/v1/jobs/**} is listed {@code permitAll} in {@code SecurityConfig} -
 * this endpoint is triggered by an external pinger (a scheduled GitHub
 * Action, cron-job.org, UptimeRobot, etc.), not a logged-in rider, so it
 * can't go through the normal JWT filter chain. It authenticates itself
 * instead with a shared secret ({@code tripmeter.jobs.token} /
 * {@code JOB_RUNNER_TOKEN}), compared in constant time to avoid a timing
 * side-channel on the token check.
 */
@Tag(name = "Jobs", description = "Free-tier background job trigger - the external pinger's entry point (see docs/DEPLOYMENT.md).")
@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class JobsController {

    private final JobRunner jobRunner;

    @Value("${tripmeter.jobs.token}")
    private String jobsToken;

    @Operation(summary = "Run pending background jobs", description = "Meant to be called by an external "
            + "scheduler (a GitHub Action, cron-job.org, etc.) every few minutes - Render's free tier has no "
            + "built-in cron and this both wakes a sleeping instance and drains its pending work in one request. "
            + "A null count in the internal result means another instance already held that job's lock, not that "
            + "it failed - reported here as 0.")
    @SecurityRequirement(name = "jobToken")
    @ApiResponse(responseCode = "200", content = @Content(examples = @ExampleObject(value = """
            {"documentRemindersSent":2,"emiInstallmentsMarkedLate":0,"outboxProcessed":5,"outboxDeadLettered":0}""")))
    @ApiResponse(responseCode = "401", description = "Missing or wrong X-Job-Token")
    @PostMapping("/run")
    public JobRunSummary run(@RequestHeader(value = "X-Job-Token", required = false) String providedToken) {
        requireValidToken(providedToken);

        // Each call below may return null instead of running if another instance
        // (or the in-process @Scheduled trigger) already holds that job's
        // ShedLock - treated as "nothing to report from this run", not an error.
        Integer remindersSent = jobRunner.runDocumentReminders();
        Integer emiMarkedLate = jobRunner.runEmiOverdueSweep();
        JobRunner.OutboxDrainResult outboxResult = jobRunner.runOutboxDrain();

        return new JobRunSummary(
                remindersSent == null ? 0 : remindersSent,
                emiMarkedLate == null ? 0 : emiMarkedLate,
                outboxResult == null ? 0 : outboxResult.processed(),
                outboxResult == null ? 0 : outboxResult.deadLettered());
    }

    private void requireValidToken(String providedToken) {
        if (jobsToken == null || jobsToken.isBlank() || providedToken == null
                || !MessageDigest.isEqual(
                        jobsToken.getBytes(StandardCharsets.UTF_8), providedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Invalid job runner token");
        }
    }
}
