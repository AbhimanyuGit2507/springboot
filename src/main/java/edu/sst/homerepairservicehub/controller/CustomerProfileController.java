package edu.sst.homerepairservicehub.controller;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.service.CustomerProfileService;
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
@RequestMapping("/api/profiles")
public class CustomerProfileController {

    private final CustomerProfileService customerProfileService;

    public CustomerProfileController(CustomerProfileService customerProfileService) {
        this.customerProfileService = customerProfileService;
    }

    @PostMapping
    public ResponseEntity<CustomerProfileResponse> create(@RequestBody CustomerProfileCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerProfileService.create(request));
    }

    @GetMapping
    public ResponseEntity<List<CustomerProfileResponse>> findAll() {
        return ResponseEntity.ok(customerProfileService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomerProfileResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(customerProfileService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CustomerProfileResponse> replace(
            @PathVariable Long id,
            @RequestBody CustomerProfileReplaceRequest request
    ) {
        return ResponseEntity.ok(customerProfileService.replace(id, request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<CustomerProfileResponse> patch(
            @PathVariable Long id,
            @RequestBody CustomerProfilePatchRequest request
    ) {
        return ResponseEntity.ok(customerProfileService.patch(id, request));
    }

    @GetMapping("/search")
    public ResponseEntity<List<CustomerProfileResponse>> searchByTag(
            @RequestParam(required = false) String tag
    ) {
        return ResponseEntity.ok(customerProfileService.searchByTag(tag));
    }
}

