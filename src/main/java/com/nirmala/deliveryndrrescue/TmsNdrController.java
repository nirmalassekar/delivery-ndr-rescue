package com.nirmala.deliveryndrrescue;

import com.nirmala.deliveryndrrescue.service.NdrSyncService;
import com.nirmala.deliveryndrrescue.tms.TmsNdrClient;
import tools.jackson.databind.JsonNode;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/tms")
public class TmsNdrController {

    private final NdrSyncService ndrSyncService;
    private final TmsNdrClient tmsNdrClient;

    public TmsNdrController(
            NdrSyncService ndrSyncService,
            TmsNdrClient tmsNdrClient) {

        this.ndrSyncService = ndrSyncService;
        this.tmsNdrClient = tmsNdrClient;
    }

    @GetMapping("/ndr/sync")
    public String syncNdr() throws Exception {

        int savedRecords = ndrSyncService.syncOpenNdr();

        return "NDR Sync Completed! New records saved in MySQL: "
                + savedRecords;
    }

    @GetMapping("/shipments/{awb}")
    public JsonNode getShipment(@PathVariable String awb)
            throws Exception {

        return tmsNdrClient.getShipmentDetails(awb);
    }
}