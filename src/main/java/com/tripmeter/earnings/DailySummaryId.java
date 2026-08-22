package com.tripmeter.earnings;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class DailySummaryId implements Serializable {

    private UUID riderId;
    private LocalDate summaryDate;
    private UUID vehicleId;

    public DailySummaryId(UUID riderId, LocalDate summaryDate, UUID vehicleId) {
        this.riderId = riderId;
        this.summaryDate = summaryDate;
        this.vehicleId = vehicleId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DailySummaryId that)) {
            return false;
        }
        return Objects.equals(riderId, that.riderId)
                && Objects.equals(summaryDate, that.summaryDate)
                && Objects.equals(vehicleId, that.vehicleId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(riderId, summaryDate, vehicleId);
    }
}
