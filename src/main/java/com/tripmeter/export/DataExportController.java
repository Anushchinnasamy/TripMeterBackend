package com.tripmeter.export;

import com.tripmeter.auth.CurrentRider;
import com.tripmeter.export.dto.DataExportResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/export")
@RequiredArgsConstructor
public class DataExportController {

    private final DataExportService dataExportService;

    @GetMapping
    public DataExportResponse export(@CurrentRider UUID riderId) {
        return dataExportService.exportForRider(riderId);
    }
}
