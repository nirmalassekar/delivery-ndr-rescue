package com.nirmala.deliveryndrrescue;

import org.springframework.web.bind.annotation.*;
import com.nirmala.deliveryndrrescue.service.EvaluationService;
import com.nirmala.deliveryndrrescue.repository.NdrEventRepository;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final EvaluationService service;
    private final NdrEventRepository events;

    public ChatController(EvaluationService service, NdrEventRepository events) {
        this.service = service;
        this.events = events;
    }

    @PostMapping("/{ndrId}/start")
    public EvaluationService.StartResponse start(@PathVariable String ndrId) throws Exception {
        var event = events.findByNdrId(ndrId)
                .orElseThrow(() -> new IllegalArgumentException("NDR not found"));
        return service.start(event.getAwb(), System.getenv("TMS_API_KEY"));
    }
}
