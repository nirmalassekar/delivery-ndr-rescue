
package com.nirmala.deliveryndrrescue.service;

import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

@Service
public class Day4WorkflowService {

    private static final Set<String> TIME_SLOTS =
            Set.of("MORNING", "AFTERNOON", "EVENING");

    public Map<String, Object> validateAddress(
            String houseNumber,
            String landmark,
            String pincode) {

        if (houseNumber == null || houseNumber.isBlank()) {
            return result(false, "House number is required.");
        }

        if (landmark == null || landmark.isBlank()) {
            return result(false, "Landmark is required.");
        }

        if (pincode == null || !pincode.matches("\\d{6}")) {
            return result(false, "Enter a valid 6-digit pincode.");
        }

        return result(true, "Address details are valid.");
    }

    public Map<String, Object> validateReschedule(
            LocalDate deliveryDate,
            String timeSlot) {

        if (deliveryDate == null) {
            return result(false, "Delivery date is required.");
        }

        LocalDate today = LocalDate.now();

        if (deliveryDate.isBefore(today)
                || deliveryDate.isAfter(today.plusDays(3))) {
            return result(false,
                    "Choose a date between today and the next 3 days.");
        }

        if (deliveryDate.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return result(false, "Sunday delivery is not available.");
        }

        if (timeSlot == null
                || !TIME_SLOTS.contains(timeSlot.toUpperCase())) {
            return result(false,
                    "Choose MORNING, AFTERNOON or EVENING.");
        }

        return result(true, "Reschedule details are valid.");
    }

    public Map<String, Object> validatePrepaidConversion(
            String paymentMode,
            double codAmount) {

        if (!"COD".equalsIgnoreCase(paymentMode)) {
            return result(false, "This shipment is not a COD order.");
        }

        if (codAmount <= 0) {
            return result(false, "Invalid COD amount.");
        }

        return result(true,
                "Prepaid conversion can be requested for amount: " + codAmount);
    }

    public Map<String, Object> confirmRto(boolean customerConfirmed) {
        if (!customerConfirmed) {
            return result(false,
                    "RTO cannot proceed without customer confirmation.");
        }

        return result(true, "Customer confirmed. RTO request is ready.");
    }

    private Map<String, Object> result(
            boolean valid,
            String message) {

        return Map.of(
                "success", valid,
                "message", message
        );
    }
}
