package com.paytrack.security;

public record LoginRequest(Long tenantId, String email, String password) {}

