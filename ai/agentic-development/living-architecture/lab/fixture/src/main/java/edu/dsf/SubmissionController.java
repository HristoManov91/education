package edu.dsf;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SubmissionController {
    private final AccessPolicy policy;

    public SubmissionController(AccessPolicy policy) {
        this.policy = policy;
    }

    @GetMapping("/submissions")
    public String submissions(@RequestParam String role, @RequestParam boolean active, @RequestParam int score) {
        return policy.allowed(role, active, score) ? "submissions" : "denied";
    }
}
