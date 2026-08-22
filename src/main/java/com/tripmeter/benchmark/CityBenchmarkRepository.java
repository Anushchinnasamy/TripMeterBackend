package com.tripmeter.benchmark;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CityBenchmarkRepository extends JpaRepository<CityBenchmark, UUID> {

    Optional<CityBenchmark> findByCityAndPlatformIdAndPeriodStartAndPeriodEndAndGranularity(
            String city, UUID platformId, LocalDate periodStart, LocalDate periodEnd, String granularity);
}
