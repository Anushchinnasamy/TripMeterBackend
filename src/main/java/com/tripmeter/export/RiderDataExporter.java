package com.tripmeter.export;

import java.util.UUID;

/**
 * One section of a rider's full data export. Each feature that holds data
 * the rider themselves provided implements this in its own package (so it
 * can use its own repository directly, no cross-package boundary crossed)
 * and {@code DataExportService} just autowires {@code List<RiderDataExporter>} -
 * Spring collects every bean implementing this interface, so adding a new
 * section later is a one-class change here, nothing to touch in `export` itself.
 *
 * <p>Scope is deliberately "what the rider gave the system," matching data
 * portability's usual meaning (GDPR Article 20 / India's DPDP Act) - purely
 * derived caches ({@code daily_summary}, {@code city_benchmark}) aren't
 * sectioned here since they're recomputed from the raw data that already is.
 */
public interface RiderDataExporter {

    /** Key this section appears under in the export payload, e.g. {@code "vehicles"}. */
    String sectionName();

    /** This rider's data for this section - typically a {@code List<SomeResponseRecord>}. */
    Object exportForRider(UUID riderId);
}
