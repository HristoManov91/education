package edu.dsf;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReportController {
    @GetMapping("/reports")
    public String report(@RequestParam String role, @RequestParam boolean active, @RequestParam int score) {
        return allowed(role, active, score) ? "report" : "denied";
    }

    // Intentional exact clone: a future AccessPolicy edit will not reach this method.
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
