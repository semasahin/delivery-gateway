package com.example.delivery_gateway.controller;

import com.example.delivery_gateway.response.CompanyCreatedResponse;
import com.example.delivery_gateway.service.CompanyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final CompanyService companyService;

    @PostMapping("/companies")
    public ResponseEntity<CompanyCreatedResponse> addCompany(@RequestParam String name) {
        return ResponseEntity.ok(companyService.addCompany(name));
    }
}
