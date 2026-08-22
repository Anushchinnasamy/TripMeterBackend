package com.tripmeter.expense;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/** Same Criteria-API pattern as {@code shift.ShiftSpecifications} - see its Javadoc for why. */
final class ExpenseSpecifications {

    private ExpenseSpecifications() {
    }

    static Specification<Expense> filter(
            UUID riderId, UUID vehicleId, ExpenseCategory category, Instant from, Instant to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("riderId"), riderId));

            if (vehicleId != null) {
                predicates.add(cb.equal(root.get("vehicleId"), vehicleId));
            }
            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("incurredAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("incurredAt"), to));
            }

            query.orderBy(cb.desc(root.get("incurredAt")), cb.desc(root.get("id")));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
