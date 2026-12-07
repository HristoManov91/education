package edu.dsf;

import org.springframework.stereotype.Component;

@Component
public class AccessPolicy {
    public boolean allowed(String role, boolean active, int score) {
        if (role == null || role.isBlank() || !active) {
            return false;
        }
        if (score < 0 || score > 100) {
            return false;
        }
        return role.equals("reviewer") && score >= 50;
    }
}
