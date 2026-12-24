
package com.nirmala.deliveryndrrescue;

import com.nirmala.deliveryndrrescue.service.Day4WorkflowService;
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

    @PostMapping("/reschedule/validate")
    public Map<String, Object> validateReschedule(
            @RequestBody RescheduleRequest request) {

        return workflowService.validateReschedule(
                request.deliveryDate(),
                request.timeSlot()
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

    @PostMapping("/rto/confirm")
    public Map<String, Object> confirmRto(
            @RequestBody RtoRequest request) {

        return workflowService.confirmRto(
                request.customerConfirmed()
        );
    }

    public record AddressRequest(
            String houseNumber,
            String landmark,
            String pincode) {}

    public record RescheduleRequest(
            LocalDate deliveryDate,
            String timeSlot) {}

    public record PrepaidRequest(
            String paymentMode,
            double codAmount) {}

    public record RtoRequest(
            boolean customerConfirmed) {}
}
