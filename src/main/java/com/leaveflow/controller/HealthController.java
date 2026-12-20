package com.leaveflow.controller;

import com.leaveflow.dto.ApiDtos.MessageDto;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    @GetMapping("/api/health")
    @Operation(security = {})
    public MessageDto health() {
        return new MessageDto("LeaveFlow API is running.");
    }
}
