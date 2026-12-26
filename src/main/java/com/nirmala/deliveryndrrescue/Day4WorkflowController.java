
package com.nirmala.deliveryndrrescue;

import com.nirmala.deliveryndrrescue.service.Day4WorkflowService;
import tools.jackson.databind.JsonNode;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/workflow")
public class Day4WorkflowController {

    private final Day4WorkflowService workflowService;

    public Day4WorkflowController(Day4WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping("/address/validate")
    public Map<String, Object> validateAddress(
            @RequestBody AddressRequest request) {

        return workflowService.validateAddress(
                request.houseNumber(),
                request.landmark(),
                request.pincode()
        );
    }

    @GetMapping("/pincode/{pincode}/check")
    public JsonNode checkPincode(@PathVariable String pincode)
            throws Exception {

        return workflowService.checkPincodeServiceability(pincode);
    }

    @PostMapping("/address/update")
    public JsonNode updateAddress(
            @RequestBody AddressUpdateRequest request) throws Exception {

        return workflowService.updateShipmentAddress(
                request.awb(),
                request.line1(),
                request.landmark(),
                request.city(),
                request.pincode(),
                request.idempotencyKey()
        );
    }

    @PostMapping("/reschedule/validate")
    public Map<String, Object> validateReschedule(
            @RequestBody RescheduleRequest request) {

        return workflowService.validateReschedule(
                request.deliveryDate(),
                request.timeSlot()
        );
    }

    @PostMapping("/reschedule")
    public JsonNode reschedule(
            @RequestBody RescheduleRequest request) throws Exception {

        return workflowService.rescheduleShipment(
                request.awb(),
                request.deliveryDate(),
                request.timeSlot(),
                request.note(),
                request.idempotencyKey()
        );
    }

    @PostMapping("/payment/prepaid/validate")
    public Map<String, Object> validatePrepaid(
            @RequestBody PrepaidRequest request) {

        return workflowService.validatePrepaidConversion(
                request.paymentMode(),
                request.codAmount()
        );
    }

    @PostMapping("/payment/prepaid")
    public JsonNode convertToPrepaid(
            @RequestBody PrepaidRequest request) throws Exception {

        return workflowService.convertShipmentToPrepaid(
                request.awb(),
                request.paymentMode(),
                request.codAmount(),
                request.idempotencyKey()
        );
    }

    @PostMapping("/rto/confirm")
    public Map<String, Object> confirmRto(
            @RequestBody RtoRequest request) {

        return workflowService.confirmRto(
                request.customerConfirmed()
        );
    }

    @PostMapping("/rto")
    public JsonNode requestRto(
            @RequestBody RtoRequest request) throws Exception {

        return workflowService.requestShipmentRto(
                request.awb(),
                request.reason(),
                request.customerConfirmed(),
                request.idempotencyKey()
        );
    }

    @PostMapping("/opt-out")
    public JsonNode optOut(
            @RequestBody OptOutRequest request) throws Exception {

        return workflowService.optOutShipment(
                request.awb(),
                request.idempotencyKey()
        );
    }

    public record AddressRequest(
            String houseNumber,
            String landmark,
            String pincode) {}

    public record AddressUpdateRequest(
            String awb,
            String line1,
            String landmark,
            String city,
            String pincode,
            String idempotencyKey) {}

    public record RescheduleRequest(
            String awb,
            LocalDate deliveryDate,
            String timeSlot,
            String note,
            String idempotencyKey) {}

    public record PrepaidRequest(
            String awb,
            String paymentMode,
            double codAmount,
            String idempotencyKey) {}

    public record RtoRequest(
            String awb,
            String reason,
            boolean customerConfirmed,
            String idempotencyKey) {}

    public record OptOutRequest(
            String awb,
            String idempotencyKey) {}
}
