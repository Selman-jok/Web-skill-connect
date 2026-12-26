package com.skillconnect.soap;

import com.skillconnect.common.PageResponse;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.config.WebServiceConfig;
import com.skillconnect.dto.BookingDtos;
import com.skillconnect.entity.Account;
import com.skillconnect.repository.AccountRepository;
import com.skillconnect.service.BookingService;
import com.skillconnect.service.BookingService.BookingView;
import com.skillconnect.service.CatalogService;
import com.skillconnect.service.CatalogService.CategoryView;
import com.skillconnect.service.CatalogService.WorkerCard;
import com.skillconnect.service.WorkspaceService;
import com.skillconnect.soap.model.SoapPayloads.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Endpoint
public class SkillConnectSoapEndpoint {

    private final CatalogService catalogService;
    private final BookingService bookingService;
    private final WorkspaceService workspaceService;
    private final AccountRepository accountRepository;
    private final JdbcTemplate jdbc;

    public SkillConnectSoapEndpoint(
        CatalogService catalogService,
        BookingService bookingService,
        WorkspaceService workspaceService,
        AccountRepository accountRepository,
        JdbcTemplate jdbc
    ) {
        this.catalogService = catalogService;
        this.bookingService = bookingService;
        this.workspaceService = workspaceService;
        this.accountRepository = accountRepository;
        this.jdbc = jdbc;
    }

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "GetCategoriesRequest")
    @ResponsePayload
    public GetCategoriesResponse getCategories(@RequestPayload GetCategoriesRequest request) {
        GetCategoriesResponse response = new GetCategoriesResponse();
        for (CategoryView c : catalogService.listCategories()) {
            CategorySoap item = new CategorySoap();
            item.setId(c.id().toString());
            item.setName(c.name());
            response.getCategories().add(item);
        }
        return response;
    }

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "SearchWorkersRequest")
    @ResponsePayload
    public SearchWorkersResponse searchWorkers(@RequestPayload SearchWorkersRequest request) {
        UUID categoryId = null;
        if (request.getCategory() != null && !request.getCategory().isBlank()) {
            List<UUID> cats = jdbc.query(
                "SELECT id FROM categories WHERE lower(name) = lower(?)",
                (rs, rn) -> UUID.fromString(rs.getString("id")),
                request.getCategory().trim()
            );
            if (!cats.isEmpty()) categoryId = cats.getFirst();
        }
        int limit = request.getLimit() != null && request.getLimit() > 0 && request.getLimit() <= 100
            ? request.getLimit() : 20;

        PageResponse<WorkerCard> page = catalogService.directory(
            request.getQuery(), request.getCity(), categoryId, request.getAvailability(),
            "rating", null, 1, limit, null, null, null
        );

        SearchWorkersResponse response = new SearchWorkersResponse();
        response.setTotal((int) page.total());
        for (WorkerCard w : page.items()) {
            response.getWorkers().add(toWorkerSoap(w));
        }
        return response;
    }

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "GetWorkerDetailsRequest")
    @ResponsePayload
    public GetWorkerDetailsResponse getWorkerDetails(@RequestPayload GetWorkerDetailsRequest request) {
        UUID workerId = UUID.fromString(request.getWorkerId().trim());
        Map<String, Object> details = catalogService.workerDetails(workerId);
        WorkerCard w = (WorkerCard) details.get("worker");
        GetWorkerDetailsResponse response = new GetWorkerDetailsResponse();
        response.setWorker(toWorkerSoap(w));
        return response;
    }

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "GetBookingStatusRequest")
    @ResponsePayload
    public GetBookingStatusResponse getBookingStatus(@RequestPayload GetBookingStatusRequest request) {
        UUID bookingId = UUID.fromString(request.getBookingId().trim());
        AuthenticatedUser systemAdmin = new AuthenticatedUser(
            UUID.randomUUID(), "SOAP System", "soap@skillconnect.local", "", "", "", "admin", null, true, "");
        BookingView booking = bookingService.bookingById(bookingId, systemAdmin, false);
        GetBookingStatusResponse response = new GetBookingStatusResponse();
        response.setBooking(toBookingSoap(booking));
        return response;
    }

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "CreateBookingRequest")
    @ResponsePayload
    public CreateBookingResponse createBooking(@RequestPayload CreateBookingRequest request) {
        String email = request.getCustomerEmail().trim().toLowerCase(Locale.ROOT);
        Account customer = accountRepository.findByEmailAndActiveTrue(email)
            .filter(a -> "customer".equals(a.getRole()))
            .orElseThrow(() -> new IllegalArgumentException("Active customer account not found: " + email));

        AuthenticatedUser authCustomer = new AuthenticatedUser(
            customer.getId(), customer.getFullName(), customer.getEmail(), customer.getPhone(),
            customer.getCity(), customer.getAddress(), customer.getRole(), customer.getAvatar(), true, ""
        );
        BookingDtos.CreateBookingRequest dto = new BookingDtos.CreateBookingRequest(
            UUID.fromString(request.getWorkerId().trim()),
            request.getTitle(),
            request.getDescription(),
            request.getLocation(),
            request.getPreferredAt(),
            request.getBudget(),
            List.of()
        );
        BookingView created = bookingService.create(authCustomer, dto);
        CreateBookingResponse response = new CreateBookingResponse();
        response.setBooking(toBookingSoap(created));
        return response;
    }

    @PayloadRoot(namespace = WebServiceConfig.NAMESPACE_URI, localPart = "GetPlatformStatsRequest")
    @ResponsePayload
    public GetPlatformStatsResponse getPlatformStats(@RequestPayload GetPlatformStatsRequest request) {
        Map<String, Object> adminStats = workspaceService.adminDashboard();
        @SuppressWarnings("unchecked")
        Map<String, Integer> statuses = (Map<String, Integer>) adminStats.get("statuses");
        Integer approvedWorkers = jdbc.queryForObject(
            "SELECT count(*)::int FROM worker_profiles p JOIN accounts a ON a.id = p.user_id WHERE a.active AND p.verification = 'approved'",
            Integer.class
        );
        GetPlatformStatsResponse response = new GetPlatformStatsResponse();
        response.setTotalUsers(((Number) adminStats.get("users")).intValue());
        response.setApprovedWorkers(approvedWorkers != null ? approvedWorkers : 0);
        response.setCustomers(((Number) adminStats.get("customers")).intValue());
        response.setTotalBookings(((Number) adminStats.get("total")).intValue());
        response.setCompletedBookings(statuses.getOrDefault("completed", 0) + statuses.getOrDefault("confirmed", 0));
        response.setPendingVerifications(((Number) adminStats.get("pendingVerifications")).intValue());
        return response;
    }

    private WorkerSoap toWorkerSoap(WorkerCard w) {
        WorkerSoap soap = new WorkerSoap();
        soap.setId(w.id().toString());
        soap.setFullName(w.fullName());
        soap.setCity(w.city());
        soap.setCategory(w.category());
        soap.setExperience(w.experience());
        soap.setRate(w.rate());
        soap.setAvailability(w.availability());
        soap.setRating(w.rating());
        soap.setReviewCount(w.reviewCount());
        soap.setCompletedJobs(w.completed());
        soap.setBio(w.bio());
        soap.setSkills(w.skills());
        return soap;
    }

    private BookingSoap toBookingSoap(BookingView b) {
        BookingSoap soap = new BookingSoap();
        soap.setId(b.id().toString());
        soap.setReference(b.reference());
        soap.setTitle(b.title());
        soap.setStatus(b.status());
        soap.setLocation(b.location());
        soap.setPreferredAt(b.preferredAt());
        soap.setBudget(b.budget());
        soap.setCustomerName(b.customerName());
        soap.setWorkerName(b.workerName());
        soap.setCategory(b.category());
        return soap;
    }
}
