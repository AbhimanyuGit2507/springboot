package edu.sst.homerepairservicehub.controller;

import edu.sst.homerepairservicehub.dto.workflow.JobRequestCreateRequest;
import edu.sst.homerepairservicehub.dto.workflow.JobRequestResponse;
import edu.sst.homerepairservicehub.security.AuthenticatedUser;
import edu.sst.homerepairservicehub.service.JobRequestService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class JobRequestController {

    private final JobRequestService jobRequestService;

    public JobRequestController(JobRequestService jobRequestService) {
        this.jobRequestService = jobRequestService;
    }

    @PostMapping
    public ResponseEntity<JobRequestResponse> create(
            @Valid @RequestBody JobRequestCreateRequest request,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(jobRequestService.create(request, user));
    }

    @GetMapping
    public ResponseEntity<List<JobRequestResponse>> browseOpen(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String area,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(jobRequestService.browseOpen(category, area, user));
    }

    @GetMapping("/mine")
    public ResponseEntity<List<JobRequestResponse>> findMine(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(jobRequestService.findMine(user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobRequestResponse> findById(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(jobRequestService.findById(id, user));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<JobRequestResponse> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(jobRequestService.cancel(id, user));
    }

    @PostMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JobRequestResponse> uploadPhoto(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(jobRequestService.uploadPhoto(id, file, user));
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<Resource> downloadPhoto(@PathVariable Long id) {
        JobRequestService.PhotoPayload payload = jobRequestService.getPhoto(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.filename() + "\"")
                .body(payload.resource());
    }
}

