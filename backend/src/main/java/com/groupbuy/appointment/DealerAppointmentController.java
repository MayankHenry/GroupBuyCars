package com.groupbuy.appointment;

import com.groupbuy.appointment.AppointmentDtos.AppointmentDto;
import com.groupbuy.user.CurrentUserService;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** DEALER-only: see visit requests and confirm, cancel or complete them. */
@RestController
@RequestMapping("/api/dealer/appointments")
public class DealerAppointmentController {

    private final AppointmentService service;
    private final CurrentUserService currentUser;

    public DealerAppointmentController(AppointmentService service, CurrentUserService currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<AppointmentDto> list(Authentication auth) {
        return service.forDealer(currentUser.require(auth));
    }

    @PostMapping("/{id}/confirm")
    public AppointmentDto confirm(@PathVariable Long id, Authentication auth) {
        return service.dealerDecide(currentUser.require(auth), id, AppointmentStatus.CONFIRMED);
    }

    @PostMapping("/{id}/cancel")
    public AppointmentDto cancel(@PathVariable Long id, Authentication auth) {
        return service.dealerDecide(currentUser.require(auth), id, AppointmentStatus.CANCELLED);
    }

    @PostMapping("/{id}/complete")
    public AppointmentDto complete(@PathVariable Long id, Authentication auth) {
        return service.dealerDecide(currentUser.require(auth), id, AppointmentStatus.COMPLETED);
    }
}
