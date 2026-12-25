package com.groupbuy.dealer;

import com.groupbuy.dealer.DealerDtos.*;
import com.groupbuy.user.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** ADMIN-only: review and decide on dealer registrations. */
@RestController
@RequestMapping("/api/admin/dealers")
public class AdminDealerController {

    private final DealerService dealers;
    private final CurrentUserService currentUser;

    public AdminDealerController(DealerService dealers, CurrentUserService currentUser) {
        this.dealers = dealers;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<DealerDto> list(@RequestParam(required = false) DealerStatus status) {
        return dealers.list(status);
    }

    @PostMapping("/{id}/approve")
    public DealerDto approve(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest body,
                             Authentication auth) {
        return dealers.decide(currentUser.require(auth), id, DealerStatus.APPROVED, reason(body));
    }

    @PostMapping("/{id}/reject")
    public DealerDto reject(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest body,
                            Authentication auth) {
        return dealers.decide(currentUser.require(auth), id, DealerStatus.REJECTED, reason(body));
    }

    @PostMapping("/{id}/suspend")
    public DealerDto suspend(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionRequest body,
                             Authentication auth) {
        return dealers.decide(currentUser.require(auth), id, DealerStatus.SUSPENDED, reason(body));
    }

    private String reason(DecisionRequest body) {
        return body == null ? null : body.reason();
    }
}
