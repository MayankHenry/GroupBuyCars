package com.groupbuy.auth;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tiny endpoints used to verify role-based access. Safe to delete once real endpoints exist. */
@RestController
public class RoleCheckController {

    @GetMapping("/api/admin/ping")
    public Map<String, String> admin() {
        return Map.of("area", "admin", "status", "ok");
    }

    @GetMapping("/api/dealer/ping")
    public Map<String, String> dealer() {
        return Map.of("area", "dealer", "status", "ok");
    }

    @GetMapping("/api/customer/ping")
    public Map<String, String> customer() {
        return Map.of("area", "customer", "status", "ok");
    }
}
