package com.groupbuy.appointment;

import com.groupbuy.appointment.AppointmentDtos.*;
import com.groupbuy.user.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** CUSTOMER-only: request, list and cancel showroom visits. */
@RestController
@RequestMapping("/api/customer/appointments")
public class CustomerAppointmentController {

    private final AppointmentService service;
    private final CurrentUserService currentUser;

    public CustomerAppointmentController(AppointmentService service, CurrentUserService currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentDto request(@Valid @RequestBody CreateAppointmentRequest req, Authentication auth) {
        return service.request(currentUser.require(auth), req);
    }

    @GetMapping
    public List<AppointmentDto> mine(Authentication auth) {
        return service.mine(currentUser.require(auth));
    }

    @PostMapping("/{id}/cancel")
    public AppointmentDto cancel(@PathVariable Long id, Authentication auth) {
        return service.customerCancel(currentUser.require(auth), id);
    }
}
