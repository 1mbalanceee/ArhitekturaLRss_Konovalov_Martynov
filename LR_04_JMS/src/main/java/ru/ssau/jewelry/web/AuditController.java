package ru.ssau.jewelry.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import ru.ssau.jewelry.dto.AuditViewDto;
import ru.ssau.jewelry.repository.AuditLogRepository;

@Controller
public class AuditController {
    private final AuditLogRepository audit;

    public AuditController(AuditLogRepository audit) {
        this.audit = audit;
    }

    @GetMapping("/audit")
    public String list(Model model) {
        model.addAttribute("entries", audit.findAllByOrderByOccurredAtDescIdDesc().stream()
                .map(AuditViewDto::from).toList());
        return "audit";
    }
}
