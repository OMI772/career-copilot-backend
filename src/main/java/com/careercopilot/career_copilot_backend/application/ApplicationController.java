package com.careercopilot.career_copilot_backend.application;

import com.careercopilot.career_copilot_backend.common.ApiException;
import com.careercopilot.career_copilot_backend.config.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApplicationController {

    /** Body of PATCH /applications/{id}: {"status": "interviewing"} */
    public record StatusChange(@NotBlank String status) {
    }

    private final ApplicationRepository applications;
    private final CurrentUser user;

    public ApplicationController(ApplicationRepository applications, CurrentUser user) {
        this.applications = applications;
        this.user = user;
    }

    /** GET /applications[?status=submitted] -> the Applications page table, newest first. */
    @GetMapping("/applications")
    public List<JobApplication> list(@RequestParam(required = false) String status) {
        List<JobApplication> all = applications.listNewestFirst(user.id());
        if (status == null || status.isBlank()) {
            return all;
        }
        String wanted = ApplicationStatus.from(status).value();
        return all.stream().filter(a -> wanted.equals(a.status())).toList();
    }

    @GetMapping("/applications/{id}")
    public JobApplication get(@PathVariable String id) {
        return applications.get(user.id(), id);
    }

    /** Move an application along its life cycle, e.g. after you got an interview invite. */
    @PatchMapping("/applications/{id}")
    public JobApplication changeStatus(@PathVariable String id, @Valid @RequestBody StatusChange body) {
        ApplicationStatus next = ApplicationStatus.from(body.status());
        return applications.update(user.id(), id, app -> {
            ApplicationStatus current = app.statusEnum();
            if (!current.manualNext().contains(next)) {
                throw ApiException.conflict("Cannot move an application from " + current.value() + " to "
                        + next.value());
            }
            return app.withStatus(next);
        });
    }
}
