package com.tripmeter.benchmark;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CityBenchmarkRepository extends JpaRepository<CityBenchmark, UUID> {
}
