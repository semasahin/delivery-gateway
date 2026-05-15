package com.example.delivery_gateway.controller;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.repository.CompanyRepository;
import com.example.delivery_gateway.response.CompanyCreatedResponse;
import com.example.delivery_gateway.service.AuditService;
import com.example.delivery_gateway.service.CompanyService;
import com.example.delivery_gateway.util.MessageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CompanyService companyService;

    @MockBean
    private CompanyRepository companyRepository;

    @MockBean
    private MessageService messageService;

    @MockBean
    private AuditService auditService;

    private final String ADMIN_KEY = "master-admin-key";

    @BeforeEach
    void setUp() {
        Company admin = Company.builder()
                .name("SystemAdmin")
                .apiKey(ADMIN_KEY)
                .active(true)
                .build();

        when(companyRepository.findByApiKey(ADMIN_KEY)).thenReturn(Optional.of(admin));
    }

    @Test
    void it_should_add_company() throws Exception {
        //Given
        String newCompanyName = "Test";
        UUID generatedId = UUID.randomUUID();
        CompanyCreatedResponse response = new CompanyCreatedResponse(generatedId, newCompanyName, "ty-secret-key");

        when(companyService.addCompany(newCompanyName)).thenReturn(response);

        //When
        mockMvc.perform(post("/admin/companies")
                        .header("X-API-KEY", ADMIN_KEY)
                        .param("name", newCompanyName)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(newCompanyName))
                .andExpect(jsonPath("$.apiKey").isNotEmpty());

        //Then
        verify(companyService).addCompany(anyString());
    }
}