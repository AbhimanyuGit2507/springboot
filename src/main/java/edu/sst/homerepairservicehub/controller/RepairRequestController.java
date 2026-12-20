package edu.sst.homerepairservicehub.controller;

import edu.sst.homerepairservicehub.dto.RepairRequestCreateRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestPatchRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestReplaceRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestResponse;
import edu.sst.homerepairservicehub.service.RepairRequestService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/listings")
public class RepairRequestController {

    private final RepairRequestService repairRequestService;

    public RepairRequestController(RepairRequestService repairRequestService) {
        this.repairRequestService = repairRequestService;
    }

    @PostMapping
    public ResponseEntity<RepairRequestResponse> create(@RequestBody RepairRequestCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(repairRequestService.create(request));
    }

    @GetMapping
    public ResponseEntity<List<RepairRequestResponse>> findAll() {
        return ResponseEntity.ok(repairRequestService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<RepairRequestResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(repairRequestService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RepairRequestResponse> replace(
            @PathVariable Long id,
            @RequestBody RepairRequestReplaceRequest request
    ) {
        return ResponseEntity.ok(repairRequestService.replace(id, request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<RepairRequestResponse> patch(
            @PathVariable Long id,
            @RequestBody RepairRequestPatchRequest request
    ) {
        return ResponseEntity.ok(repairRequestService.patch(id, request));
    }

    @GetMapping("/search")
    public ResponseEntity<List<RepairRequestResponse>> searchByTag(
            @RequestParam(required = false) String tag
    ) {
        return ResponseEntity.ok(repairRequestService.searchByTag(tag));
    }

    @GetMapping("/by-owner/{ownerId}")
    public ResponseEntity<List<RepairRequestResponse>> findByOwnerId(@PathVariable Long ownerId) {
        return ResponseEntity.ok(repairRequestService.findByOwnerId(ownerId));
    }
}

