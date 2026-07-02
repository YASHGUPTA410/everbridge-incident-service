package com.everbridge.incident.repository;

import com.everbridge.incident.domain.model.Incident;
import com.everbridge.incident.domain.model.IncidentStatus;
import com.everbridge.incident.domain.model.Severity;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;

public class IncidentSpecification {

    public static Specification<Incident> filterBy(Severity severity, IncidentStatus status, String reportedBy) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (severity != null) {
                predicates.add(criteriaBuilder.equal(root.get("severity"), severity));
            }

            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }

            if (StringUtils.hasText(reportedBy)) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("reportedBy")),
                        "%" + reportedBy.toLowerCase() + "%"
                ));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
