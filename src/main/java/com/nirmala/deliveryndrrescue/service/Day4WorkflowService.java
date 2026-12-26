package com.nirmala.deliveryndrrescue.service;

import com.nirmala.deliveryndrrescue.tms.TmsNdrClient;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

@Service
public class Day4WorkflowService {

    private static final Set<String> TIME_SLOTS =
            Set.of("MORNING", "AFTERNOON", "EVENING");

    private final TmsNdrClient tmsNdrClient;

    public Day4WorkflowService(TmsNdrClient tmsNdrClient) {
        this.tmsNdrClient = tmsNdrClient;
    }

    public Map<String, Object> validateAddress(
            String houseNumber, String landmark, String pincode) {

        if (houseNumber == null || houseNumber.isBlank())
            return result(false, "House number is required.");

        if (landmark == null || landmark.isBlank())
            return result(false, "Landmark is required.");

        if (pincode == null || !pincode.matches("\\d{6}"))
            return result(false, "Enter a valid 6-digit pincode.");

        return result(true, "Address details are valid.");
    }

    public JsonNode checkPincodeServiceability(String pincode)
            throws Exception {
        if (pincode == null || !pincode.matches("\\d{6}"))
            throw new IllegalArgumentException("Invalid 6-digit pincode");

        return tmsNdrClient.checkPincode(pincode);
    }

    public JsonNode updateShipmentAddress(
            String awb, String line1, String landmark,
            String city, String pincode, String idempotencyKey)
            throws Exception {

        validateAddress(line1, landmark, pincode);

        if (city == null || city.isBlank())
            throw new IllegalArgumentException("City is required.");

        return tmsNdrClient.updateAddress(
                awb, line1, landmark, city, pincode, idempotencyKey);
    }

    public JsonNode updateShipmentAddress(
            String awb, String line1, String landmark,
            String city, String pincode, String idempotencyKey,
            String apiKey) throws Exception {

        validateAddress(line1, landmark, pincode);

        if (city == null || city.isBlank())
            throw new IllegalArgumentException("City is required.");

        return tmsNdrClient.updateAddress(
                awb, line1, landmark, city, pincode,
                idempotencyKey, apiKey);
    }

    public Map<String, Object> validateReschedule(
            LocalDate deliveryDate, String timeSlot) {

        if (deliveryDate == null)
            return result(false, "Delivery date is required.");

        LocalDate today = LocalDate.now();

        if (deliveryDate.isBefore(today)
                || deliveryDate.isAfter(today.plusDays(3)))
            return result(false, "Choose a date between today and the next 3 days.");

        if (deliveryDate.getDayOfWeek() == DayOfWeek.SUNDAY)
            return result(false, "Sunday delivery is not available.");

        if (timeSlot == null || !TIME_SLOTS.contains(timeSlot.toUpperCase()))
            return result(false, "Choose MORNING, AFTERNOON or EVENING.");

        return result(true, "Reschedule details are valid.");
    }

    public JsonNode rescheduleShipment(
            String awb, LocalDate deliveryDate, String timeSlot,
            String note, String idempotencyKey) throws Exception {

        validateReschedule(deliveryDate, timeSlot);

        return tmsNdrClient.reattempt(
                awb, deliveryDate.toString(), timeSlot.toLowerCase(),
                note, idempotencyKey);
    }

    public JsonNode rescheduleShipment(
            String awb, LocalDate deliveryDate, String timeSlot,
            String note, String idempotencyKey, String apiKey)
            throws Exception {

        Map<String, Object> validation =
                validateReschedule(deliveryDate, timeSlot);

        if (!Boolean.TRUE.equals(validation.get("success")))
            throw new IllegalArgumentException(validation.get("message").toString());

        return tmsNdrClient.reattempt(
                awb, deliveryDate.toString(), timeSlot.toLowerCase(),
                note, idempotencyKey, apiKey);
    }

    public Map<String, Object> validatePrepaidConversion(
            String paymentMode, double codAmount) {

        if (!"COD".equalsIgnoreCase(paymentMode))
            return result(false, "This shipment is not a COD order.");

        if (codAmount <= 0)
            return result(false, "Invalid COD amount.");

        return result(true, "Prepaid conversion is valid.");
    }

    public JsonNode convertShipmentToPrepaid(
            String awb, String paymentMode, double codAmount,
            String idempotencyKey) throws Exception {

        validatePrepaidConversion(paymentMode, codAmount);

        return tmsNdrClient.convertToPrepaid(awb, idempotencyKey);
    }

    public JsonNode convertShipmentToPrepaid(
            String awb, String paymentMode, double codAmount,
            String idempotencyKey, String apiKey) throws Exception {

        Map<String, Object> validation =
                validatePrepaidConversion(paymentMode, codAmount);

        if (!Boolean.TRUE.equals(validation.get("success")))
            throw new IllegalArgumentException(validation.get("message").toString());

        return tmsNdrClient.convertToPrepaid(
                awb, idempotencyKey, apiKey);
    }

    public Map<String, Object> confirmRto(boolean customerConfirmed) {
        if (!customerConfirmed)
            return result(false, "RTO requires customer confirmation.");

        return result(true, "Customer confirmed RTO.");
    }

    public JsonNode requestShipmentRto(
            String awb, String reason, boolean customerConfirmed,
            String idempotencyKey) throws Exception {

        if (!customerConfirmed)
            throw new IllegalArgumentException(
                    "RTO requires customer confirmation.");

        return tmsNdrClient.requestRto(awb, reason, idempotencyKey);
    }

    public JsonNode requestShipmentRto(
            String awb, String reason, boolean customerConfirmed,
            String idempotencyKey, String apiKey) throws Exception {

        if (!customerConfirmed)
            throw new IllegalArgumentException(
                    "RTO requires customer confirmation.");

        return tmsNdrClient.requestRto(
                awb, reason, idempotencyKey, apiKey);
    }

    public JsonNode optOutShipment(
            String awb, String idempotencyKey) throws Exception {

        return tmsNdrClient.optOut(awb, idempotencyKey);
    }

    public JsonNode optOutShipment(
            String awb, String idempotencyKey, String apiKey)
            throws Exception {

        return tmsNdrClient.optOut(awb, idempotencyKey, apiKey);
    }

    private Map<String, Object> result(boolean valid, String message) {
        return Map.of("success", valid, "message", message);
    }
}