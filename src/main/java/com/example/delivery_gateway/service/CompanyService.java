package com.example.delivery_gateway.service;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.repository.CompanyRepository;
import com.example.delivery_gateway.response.CompanyCreatedResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;

    public CompanyCreatedResponse addCompany(String name) {
        Company company = Company.builder()
                .name(name)
                .apiKey(UUID.randomUUID().toString())
                .active(true)
                .build();
        Company saved = companyRepository.save(company);
        return new CompanyCreatedResponse(saved.getId(), saved.getName(), saved.getApiKey());
    }
}
