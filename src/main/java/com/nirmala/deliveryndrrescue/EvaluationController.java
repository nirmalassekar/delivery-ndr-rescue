
package com.nirmala.deliveryndrrescue;

import org.springframework.web.bind.annotation.*;

import com.nirmala.deliveryndrrescue.service.EvaluationService;

@RestController
@RequestMapping("/api/eval")
public class EvaluationController {

    private final EvaluationService evaluationService;

    public EvaluationController(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @PostMapping("/conversations")
    public EvaluationService.StartResponse start(
            @RequestBody StartRequest request) throws Exception {

        if (request.awb() == null || request.awb().isBlank()
                || request.tms_api_key() == null
                || request.tms_api_key().isBlank()) {
            throw new IllegalArgumentException(
                    "AWB and TMS API key are required");
        }

        return evaluationService.start(
                request.awb(), request.tms_api_key());
    }

    @PostMapping("/conversations/{id}/messages")
    public EvaluationService.MessageResponse message(
            @PathVariable Long id,
            @RequestBody MessageRequest request) throws Exception {

        if (request.text() == null || request.text().isBlank()) {
            throw new IllegalArgumentException("Message is required");
        }

        return evaluationService.message(id, request.text());
    }

    public record StartRequest(String awb, String tms_api_key) {}

    public record MessageRequest(String text) {}
}
