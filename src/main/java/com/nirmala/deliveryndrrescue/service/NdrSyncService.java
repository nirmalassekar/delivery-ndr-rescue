package com.nirmala.deliveryndrrescue.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.nirmala.deliveryndrrescue.NdrEvent;
import com.nirmala.deliveryndrrescue.repository.NdrEventRepository;
import com.nirmala.deliveryndrrescue.tms.TmsNdrClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;

@Service
public class NdrSyncService {

    private final TmsNdrClient tmsNdrClient;
    private final NdrEventRepository ndrEventRepository;

    public NdrSyncService(TmsNdrClient tmsNdrClient,
                          NdrEventRepository ndrEventRepository) {
        this.tmsNdrClient = tmsNdrClient;
        this.ndrEventRepository = ndrEventRepository;
    }

    public int syncOpenNdr() throws Exception {

        ArrayNode records = tmsNdrClient.fetchAllOpenNdr();

        List<String> ndrIds = new ArrayList<>();

        for (JsonNode record : records) {
            String id = record.path("ndr_id").asText("");
            if (!id.isBlank()) {
                ndrIds.add(id);
            }
        }

        Set<String> existingIds = new HashSet<>();

        ndrEventRepository.findAllById(ndrIds)
                .forEach(event -> existingIds.add(event.getNdrId()));

        List<NdrEvent> newEvents = new ArrayList<>();

        for (JsonNode record : records) {

            String id = record.path("ndr_id").asText("");

            if (id.isBlank() || existingIds.contains(id)) {
                continue;
            }

            NdrEvent event = new NdrEvent();

            event.setNdrId(id);
            event.setAwb(record.path("awb").asText(null));
            event.setBrand(record.path("brand").asText(null));
            event.setReasonCode(record.path("reason_code").asText(null));
            event.setCourierRemark(record.path("courier_remark").asText(null));
            event.setAttemptNo(record.path("attempt_no").asInt());
            event.setAttemptedAt(record.path("attempted_at").asText(null));
            event.setPaymentMode(record.path("payment_mode").asText(null));
            event.setCodAmount(record.path("cod_amount").asDouble());

            newEvents.add(event);
            existingIds.add(id);
        }

        ndrEventRepository.saveAll(newEvents);

        return newEvents.size();
    }
}