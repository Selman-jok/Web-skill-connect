package com.skillconnect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "SKILLCONNECT_INTEGRATION", matches = "1")
class SkillConnectIntegrationTest {

    @Autowired
    TestRestTemplate rest;

    @Autowired
    ObjectMapper mapper;

    @Test
    void fullRestAndSoapWorkflowAgainstPostgres() throws Exception {
        // 1. Health & Categories
        ResponseEntity<String> health = rest.getForEntity("/health", String.class);
        assertEquals(HttpStatus.OK, health.getStatusCode());
        assertEquals("ready", mapper.readTree(health.getBody()).get("data").get("status").asText());

        ResponseEntity<String> catsRes = rest.getForEntity("/api/v1/categories", String.class);
        assertEquals(HttpStatus.OK, catsRes.getStatusCode());
        assertEquals(21, mapper.readTree(catsRes.getBody()).get("data").size());

        // 2. Public directory & Nearby search
        ResponseEntity<String> workersRes = rest.getForEntity("/api/v1/workers?sort=rating&limit=5", String.class);
        assertEquals(HttpStatus.OK, workersRes.getStatusCode());
        JsonNode workersItems = mapper.readTree(workersRes.getBody()).get("data").get("items");
        assertTrue(workersItems.size() > 0);
        String workerId = workersItems.get(0).get("id").asText();

        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> nearbyRes = rest.postForEntity(
            "/api/v1/workers/nearby",
            new HttpEntity<>("{\"latitude\":9.01,\"longitude\":38.77,\"radius\":20}", jsonHeaders),
            String.class
        );
        assertEquals(HttpStatus.OK, nearbyRes.getStatusCode());
        assertTrue(mapper.readTree(nearbyRes.getBody()).get("data").get("items").get(0).has("distanceKm"));

        // 3. Register new customer, login, create booking
        String uniqueEmail = "int-cust-" + UUID.randomUUID() + "@example.test";
        ResponseEntity<String> regRes = rest.postForEntity(
            "/api/v1/auth/register",
            new HttpEntity<>("""
                {"role":"customer","fullName":"Integration Customer","email":"%s","phone":"0911223344","city":"Addis Ababa","password":"Password123!","confirmPassword":"Password123!"}
                """.formatted(uniqueEmail), jsonHeaders),
            String.class
        );
        assertEquals(HttpStatus.CREATED, regRes.getStatusCode());

        ResponseEntity<String> loginRes = rest.postForEntity(
            "/api/v1/auth/login",
            new HttpEntity<>("{\"email\":\"%s\",\"password\":\"Password123!\"}".formatted(uniqueEmail), jsonHeaders),
            String.class
        );
        assertEquals(HttpStatus.OK, loginRes.getStatusCode());
        String custToken = mapper.readTree(loginRes.getBody()).get("data").get("token").asText();

        HttpHeaders authHeaders = new HttpHeaders();
        authHeaders.setContentType(MediaType.APPLICATION_JSON);
        authHeaders.setBearerAuth(custToken);
        String future = Instant.now().plus(2, ChronoUnit.DAYS).toString();
        ResponseEntity<String> bookRes = rest.postForEntity(
            "/api/v1/requests",
            new HttpEntity<>("""
                {"workerId":"%s","title":"Install porch spotlight","description":"Need a weatherproof spotlight installed near the front gate.","location":"Bole, Addis Ababa","preferredAt":"%s","budget":900}
                """.formatted(workerId, future), authHeaders),
            String.class
        );
        assertEquals(HttpStatus.CREATED, bookRes.getStatusCode());
        String bookingId = mapper.readTree(bookRes.getBody()).get("data").get("id").asText();

        // 4. Real Tomcat SOAP WSDL and SOAP XML endpoints
        ResponseEntity<String> wsdlRes = rest.getForEntity("/ws/skillconnect.wsdl", String.class);
        assertEquals(HttpStatus.OK, wsdlRes.getStatusCode());
        assertTrue(wsdlRes.getBody().contains("SkillConnectPort"));

        HttpHeaders xmlHeaders = new HttpHeaders();
        xmlHeaders.setContentType(MediaType.TEXT_XML);
        String soapStats = """
            <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ws="http://skillconnect.com/ws">
              <soapenv:Header/>
              <soapenv:Body><ws:GetPlatformStatsRequest/></soapenv:Body>
            </soapenv:Envelope>
            """;
        ResponseEntity<String> statsRes = rest.postForEntity("/ws", new HttpEntity<>(soapStats, xmlHeaders), String.class);
        assertEquals(HttpStatus.OK, statsRes.getStatusCode());
        assertTrue(statsRes.getBody().contains("approvedWorkers"));

        String soapBooking = """
            <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ws="http://skillconnect.com/ws">
              <soapenv:Header/>
              <soapenv:Body><ws:GetBookingStatusRequest><ws:bookingId>%s</ws:bookingId></ws:GetBookingStatusRequest></soapenv:Body>
            </soapenv:Envelope>
            """.formatted(bookingId);
        ResponseEntity<String> soapBookRes = rest.postForEntity("/ws", new HttpEntity<>(soapBooking, xmlHeaders), String.class);
        assertEquals(HttpStatus.OK, soapBookRes.getStatusCode());
        assertTrue(soapBookRes.getBody().contains("Install porch spotlight"));

        // 5. OpenAPI / Swagger docs & Web client SPA
        ResponseEntity<String> apiDocs = rest.getForEntity("/v3/api-docs", String.class);
        assertEquals(HttpStatus.OK, apiDocs.getStatusCode());
        assertTrue(apiDocs.getBody().contains("Skill Connect Web Services API"));

        ResponseEntity<String> spaRes = rest.getForEntity("/api-tester", String.class);
        assertEquals(HttpStatus.OK, spaRes.getStatusCode());
        assertTrue(spaRes.getBody().contains("Skill Connect"));
    }
}
