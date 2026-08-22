package com.tripmeter.config;

import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Backs the {@code @SchedulerLock} annotations in {@code jobs.JobRunner} with
 * the {@code shedlock} table Phase 0 already migrated - so a job triggered
 * both by the free-tier external pinger (`POST /api/v1/jobs/run`) and, on an
 * instance that happens to stay warm, its own {@code @Scheduled} cadence
 * can't run concurrently with itself.
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
public class SchedulingConfig {

    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(dataSource);
    }
}
