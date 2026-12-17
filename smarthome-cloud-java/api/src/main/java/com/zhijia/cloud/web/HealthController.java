package com.zhijia.cloud.web;

import com.zhijia.cloud.web.api.SkipUnifiedResponse;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SkipUnifiedResponse
public class HealthController {
    @GetMapping("/v1/health")
    public Map<String, String> health() {
        return Map.of("status", "ok", "base", "/v1", "service", "zhijia-cloud");
    }
}