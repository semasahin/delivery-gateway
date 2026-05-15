package com.example.delivery_gateway.service;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.repository.CompanyRepository;
import com.example.delivery_gateway.response.CompanyCreatedResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock
    private CompanyRepository companyRepository;

    @InjectMocks
    private CompanyService companyService;

    @Test
    void it_should_add_company_successfully() {
        // Given
        String companyName = "Test";
        UUID generatedId = UUID.randomUUID();

        when(companyRepository.save(any(Company.class))).thenAnswer(invocation -> {
            Company savedCompany = invocation.getArgument(0);
            return Company.builder()
                    .id(generatedId)
                    .name(savedCompany.getName())
                    .apiKey(savedCompany.getApiKey())
                    .active(true)
                    .build();
        });

        // When
        CompanyCreatedResponse response = companyService.addCompany(companyName);

        // Then
        assertNotNull(response);
        assertEquals(generatedId, response.id());
        assertEquals(companyName, response.name());
        assertNotNull(response.apiKey());
        assertFalse(response.apiKey().isEmpty());
        verify(companyRepository, times(1)).save(any(Company.class));
    }

    @Test
    void it_should_generate_unique_api_key_each_time() {
        // Given
        when(companyRepository.save(any(Company.class))).thenAnswer(i -> i.getArgument(0));

        // When
        CompanyCreatedResponse first = companyService.addCompany("Company A");
        CompanyCreatedResponse second = companyService.addCompany("Company B");

        // Then
        assertNotEquals(first.apiKey(), second.apiKey());
    }
}