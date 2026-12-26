package com.skillconnect.controller;

import com.skillconnect.common.ApiResponse;
import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.dto.AccountDtos.NearbyWorkersRequest;
import com.skillconnect.service.CatalogService;
import com.skillconnect.service.CatalogService.CategoryView;
import com.skillconnect.service.CatalogService.WorkerCard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Catalog & Discovery", description = "Trade categories, worker directory, geospatial nearby search, and customer favorites")
public class CatalogController {
    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/categories")
    @Operation(summary = "List all 21 skilled trade categories")
    public ApiResponse<List<CategoryView>> categories() {
        return ApiResponse.of(catalogService.listCategories());
    }

    @GetMapping("/workers")
    @Operation(summary = "Search and paginate verified active workers")
    public ApiResponse<PageResponse<WorkerCard>> workers(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String city,
        @RequestParam(required = false) UUID categoryId,
        @RequestParam(required = false) @Pattern(regexp = "available|busy") String availability,
        @RequestParam(required = false, defaultValue = "rating") @Pattern(regexp = "rating|price_asc|price_desc|jobs") String sort,
        @RequestParam(required = false, defaultValue = "1") @Min(1) int page,
        @RequestParam(required = false, defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.of(catalogService.directory(q, city, categoryId, availability, sort, null, page, limit, null, null, null));
    }

    @PostMapping("/workers/nearby")
    @Operation(summary = "Find verified workers within a radius (1-100 km) sorted nearest first")
    public ApiResponse<PageResponse<WorkerCard>> nearbyWorkers(@Valid @RequestBody NearbyWorkersRequest req) {
        int page = req.page() != null ? req.page() : 1;
        int limit = req.limit() != null ? req.limit() : 20;
        return ApiResponse.of(catalogService.directory(
            req.q(), req.city(), req.categoryId(), req.availability(), req.sort(), null,
            page, limit, req.latitude(), req.longitude(), req.radius()
        ));
    }

    @GetMapping("/workers/{id}")
    @Operation(summary = "Get public worker profile with portfolio and reviews")
    public ApiResponse<Map<String, Object>> workerDetail(@PathVariable UUID id) {
        return ApiResponse.of(catalogService.workerDetails(id));
    }

    @GetMapping("/favorites")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "List saved favorite workers for the current customer")
    public ApiResponse<PageResponse<WorkerCard>> favorites(
        @AuthenticationPrincipal AuthenticatedUser user,
        @RequestParam(required = false, defaultValue = "1") @Min(1) int page,
        @RequestParam(required = false, defaultValue = "20") @Min(1) @Max(100) int limit
    ) {
        return ApiResponse.of(catalogService.directory(null, null, null, null, "rating", user.id(), page, limit, null, null, null));
    }

    @GetMapping("/favorites/ids")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Get saved favorite worker IDs")
    public ApiResponse<List<UUID>> favoriteIds(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.of(catalogService.favoriteIds(user.id()));
    }

    @PutMapping("/favorites/{id}")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Save a worker to customer favorites")
    public ResponseEntity<Void> addFavorite(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        catalogService.addFavorite(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/favorites/{id}")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Remove a worker from customer favorites")
    public ResponseEntity<Void> removeFavorite(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        catalogService.removeFavorite(user.id(), id);
        return ResponseEntity.noContent().build();
    }
}
