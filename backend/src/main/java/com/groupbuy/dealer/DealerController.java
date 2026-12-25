package com.groupbuy.dealer;

import com.groupbuy.dealer.DealerDtos.*;
import com.groupbuy.user.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** DEALER-only: submit and view the caller's own dealership profile. */
@RestController
@RequestMapping("/api/dealer/profile")
public class DealerController {

    private final DealerService dealers;
    private final CurrentUserService currentUser;

    public DealerController(DealerService dealers, CurrentUserService currentUser) {
        this.dealers = dealers;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DealerDto register(@Valid @RequestBody DealerRegisterRequest req, Authentication auth) {
        return dealers.register(currentUser.require(auth), req);
    }

    @GetMapping
    public DealerDto mine(Authentication auth) {
        return dealers.getMine(currentUser.require(auth));
    }
}
