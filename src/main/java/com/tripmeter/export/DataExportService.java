package com.tripmeter.export;

import com.tripmeter.export.dto.DataExportResponse;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DataExportService {

    private final List<RiderDataExporter> exporters;

    @Transactional(readOnly = true)
    public DataExportResponse exportForRider(UUID riderId) {
        Map<String, Object> sections = new LinkedHashMap<>();
        for (RiderDataExporter exporter : exporters) {
            sections.put(exporter.sectionName(), exporter.exportForRider(riderId));
        }
        return new DataExportResponse(riderId, Instant.now(), sections);
    }
}
