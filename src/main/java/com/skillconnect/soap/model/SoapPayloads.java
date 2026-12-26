package com.skillconnect.soap.model;

import jakarta.xml.bind.annotation.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class SoapPayloads {
    private SoapPayloads() {}

    @XmlRootElement(name = "GetCategoriesRequest", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetCategoriesRequest {}

    @XmlRootElement(name = "GetCategoriesResponse", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetCategoriesResponse {
        @XmlElement(name = "category")
        private List<CategorySoap> categories = new ArrayList<>();
        public List<CategorySoap> getCategories() { return categories; }
        public void setCategories(List<CategorySoap> categories) { this.categories = categories; }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class CategorySoap {
        @XmlElement(required = true)
        private String id;
        @XmlElement(required = true)
        private String name;
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    @XmlRootElement(name = "SearchWorkersRequest", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class SearchWorkersRequest {
        private String query;
        private String city;
        private String category;
        private String availability;
        private Integer limit;
        public String getQuery() { return query; }
        public void setQuery(String query) { this.query = query; }
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getAvailability() { return availability; }
        public void setAvailability(String availability) { this.availability = availability; }
        public Integer getLimit() { return limit; }
        public void setLimit(Integer limit) { this.limit = limit; }
    }

    @XmlRootElement(name = "SearchWorkersResponse", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class SearchWorkersResponse {
        private int total;
        @XmlElement(name = "worker")
        private List<WorkerSoap> workers = new ArrayList<>();
        public int getTotal() { return total; }
        public void setTotal(int total) { this.total = total; }
        public List<WorkerSoap> getWorkers() { return workers; }
        public void setWorkers(List<WorkerSoap> workers) { this.workers = workers; }
    }

    @XmlRootElement(name = "GetWorkerDetailsRequest", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetWorkerDetailsRequest {
        @XmlElement(required = true)
        private String workerId;
        public String getWorkerId() { return workerId; }
        public void setWorkerId(String workerId) { this.workerId = workerId; }
    }

    @XmlRootElement(name = "GetWorkerDetailsResponse", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetWorkerDetailsResponse {
        @XmlElement(required = true)
        private WorkerSoap worker;
        public WorkerSoap getWorker() { return worker; }
        public void setWorker(WorkerSoap worker) { this.worker = worker; }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class WorkerSoap {
        private String id;
        private String fullName;
        private String city;
        private String category;
        private int experience;
        private String rate;
        private String availability;
        private double rating;
        private int reviewCount;
        private int completedJobs;
        private String bio;
        @XmlElement(name = "skills")
        private List<String> skills = new ArrayList<>();

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public int getExperience() { return experience; }
        public void setExperience(int experience) { this.experience = experience; }
        public String getRate() { return rate; }
        public void setRate(String rate) { this.rate = rate; }
        public String getAvailability() { return availability; }
        public void setAvailability(String availability) { this.availability = availability; }
        public double getRating() { return rating; }
        public void setRating(double rating) { this.rating = rating; }
        public int getReviewCount() { return reviewCount; }
        public void setReviewCount(int reviewCount) { this.reviewCount = reviewCount; }
        public int getCompletedJobs() { return completedJobs; }
        public void setCompletedJobs(int completedJobs) { this.completedJobs = completedJobs; }
        public String getBio() { return bio; }
        public void setBio(String bio) { this.bio = bio; }
        public List<String> getSkills() { return skills; }
        public void setSkills(List<String> skills) { this.skills = skills; }
    }

    @XmlRootElement(name = "GetBookingStatusRequest", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetBookingStatusRequest {
        @XmlElement(required = true)
        private String bookingId;
        public String getBookingId() { return bookingId; }
        public void setBookingId(String bookingId) { this.bookingId = bookingId; }
    }

    @XmlRootElement(name = "GetBookingStatusResponse", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetBookingStatusResponse {
        @XmlElement(required = true)
        private BookingSoap booking;
        public BookingSoap getBooking() { return booking; }
        public void setBooking(BookingSoap booking) { this.booking = booking; }
    }

    @XmlRootElement(name = "CreateBookingRequest", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class CreateBookingRequest {
        @XmlElement(required = true)
        private String customerEmail;
        @XmlElement(required = true)
        private String workerId;
        @XmlElement(required = true)
        private String title;
        @XmlElement(required = true)
        private String description;
        @XmlElement(required = true)
        private String location;
        @XmlElement(required = true)
        private String preferredAt;
        private BigDecimal budget;

        public String getCustomerEmail() { return customerEmail; }
        public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
        public String getWorkerId() { return workerId; }
        public void setWorkerId(String workerId) { this.workerId = workerId; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getLocation() { return location; }
        public void setLocation(String location) { this.location = location; }
        public String getPreferredAt() { return preferredAt; }
        public void setPreferredAt(String preferredAt) { this.preferredAt = preferredAt; }
        public BigDecimal getBudget() { return budget; }
        public void setBudget(BigDecimal budget) { this.budget = budget; }
    }

    @XmlRootElement(name = "CreateBookingResponse", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class CreateBookingResponse {
        @XmlElement(required = true)
        private BookingSoap booking;
        public BookingSoap getBooking() { return booking; }
        public void setBooking(BookingSoap booking) { this.booking = booking; }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    public static class BookingSoap {
        private String id;
        private String reference;
        private String title;
        private String status;
        private String location;
        private String preferredAt;
        private String budget;
        private String customerName;
        private String workerName;
        private String category;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getReference() { return reference; }
        public void setReference(String reference) { this.reference = reference; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getLocation() { return location; }
        public void setLocation(String location) { this.location = location; }
        public String getPreferredAt() { return preferredAt; }
        public void setPreferredAt(String preferredAt) { this.preferredAt = preferredAt; }
        public String getBudget() { return budget; }
        public void setBudget(String budget) { this.budget = budget; }
        public String getCustomerName() { return customerName; }
        public void setCustomerName(String customerName) { this.customerName = customerName; }
        public String getWorkerName() { return workerName; }
        public void setWorkerName(String workerName) { this.workerName = workerName; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
    }

    @XmlRootElement(name = "GetPlatformStatsRequest", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetPlatformStatsRequest {}

    @XmlRootElement(name = "GetPlatformStatsResponse", namespace = "http://skillconnect.com/ws")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class GetPlatformStatsResponse {
        private int totalUsers;
        private int approvedWorkers;
        private int customers;
        private int totalBookings;
        private int completedBookings;
        private int pendingVerifications;

        public int getTotalUsers() { return totalUsers; }
        public void setTotalUsers(int totalUsers) { this.totalUsers = totalUsers; }
        public int getApprovedWorkers() { return approvedWorkers; }
        public void setApprovedWorkers(int approvedWorkers) { this.approvedWorkers = approvedWorkers; }
        public int getCustomers() { return customers; }
        public void setCustomers(int customers) { this.customers = customers; }
        public int getTotalBookings() { return totalBookings; }
        public void setTotalBookings(int totalBookings) { this.totalBookings = totalBookings; }
        public int getCompletedBookings() { return completedBookings; }
        public void setCompletedBookings(int completedBookings) { this.completedBookings = completedBookings; }
        public int getPendingVerifications() { return pendingVerifications; }
        public void setPendingVerifications(int pendingVerifications) { this.pendingVerifications = pendingVerifications; }
    }
}
