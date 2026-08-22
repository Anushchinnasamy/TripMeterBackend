package com.tripmeter.shift;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Built with the Criteria API rather than a hand-written JPQL {@code @Query}
 * so that an omitted filter produces no bind parameter at all, instead of a
 * {@code :param IS NULL} check - the latter is what triggered the "could not
 * determine data type of parameter" bug in {@code ShiftRepository}'s
 * overlap query once Postgres server-side-prepared it. A Specification
 * sidesteps the whole class of bug: there's nothing to mis-infer when the
 * predicate for a null filter is simply never added.
 */
final class ShiftSpecifications {

    private ShiftSpecifications() {
    }

    static Specification<Shift> page(
            UUID riderId, UUID vehicleId, UUID platformId, Instant from, Instant to, Instant cursorStartedAt, UUID cursorId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("riderId"), riderId));
            predicates.add(cb.isNull(root.get("deletedAt")));
            predicates.add(cb.isNull(root.get("supersededBy")));

            if (vehicleId != null) {
                predicates.add(cb.equal(root.get("vehicleId"), vehicleId));
            }
            if (platformId != null) {
                predicates.add(cb.equal(root.get("platformId"), platformId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("startedAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("startedAt"), to));
            }
            if (cursorStartedAt != null) {
                Predicate earlier = cb.lessThan(root.get("startedAt"), cursorStartedAt);
                Predicate tieBreak = cb.and(
                        cb.equal(root.get("startedAt"), cursorStartedAt),
                        cb.lessThan(root.get("id"), cursorId));
                predicates.add(cb.or(earlier, tieBreak));
            }

            query.orderBy(cb.desc(root.get("startedAt")), cb.desc(root.get("id")));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
