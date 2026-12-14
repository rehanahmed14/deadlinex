package com.deadlinex.dto;

public record StartSessionRequest(
        Long taskId,
        String notes
) {}
