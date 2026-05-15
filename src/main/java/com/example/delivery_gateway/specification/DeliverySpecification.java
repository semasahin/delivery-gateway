package com.example.delivery_gateway.specification;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.domain.Delivery;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;

public class DeliverySpecification {

    public static Specification<Delivery> belongsToCompany(Company company) {
        return (root, query, cb) ->
                company == null ? null : cb.equal(root.get("company"), company);
    }

    public static Specification<Delivery> hasCompanyName(String companyName) {
        return (root, query, cb) ->
                companyName == null ? null : cb.equal(root.get("company").get("name"), companyName);
    }

    public static Specification<Delivery> hasTrackingNumber(String trackingNumber) {
        return (root, query, cb) ->
                trackingNumber == null ? null : cb.equal(root.get("trackingNumber"), trackingNumber);
    }

    public static Specification<Delivery> hasDeliveryAddress(String address) {
        return (root, query, cb) ->
                address == null ? null : cb.like(cb.lower(root.get("deliveryAddress")), "%" + address.toLowerCase() + "%");
    }

    public static Specification<Delivery> createdBetween(LocalDateTime start, LocalDateTime end) {
        return (root, query, cb) -> {
            if (start == null && end == null) return null;
            if (start != null && end != null) return cb.between(root.get("createdAt"), start, end);
            if (start != null) return cb.greaterThanOrEqualTo(root.get("createdAt"), start);
            return cb.lessThanOrEqualTo(root.get("createdAt"), end);
        };
    }
}
