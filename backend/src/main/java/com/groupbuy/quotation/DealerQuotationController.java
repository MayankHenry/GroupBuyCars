package com.groupbuy.quotation;

import com.groupbuy.quotation.QuotationDtos.*;
import com.groupbuy.user.CurrentUserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** DEALER-only: see opportunities and manage the dealer's own quotations. */
@RestController
@RequestMapping("/api/dealer")
public class DealerQuotationController {

    private final QuotationService quotes;
    private final CurrentUserService currentUser;

    public DealerQuotationController(QuotationService quotes, CurrentUserService currentUser) {
        this.quotes = quotes;
        this.currentUser = currentUser;
    }

    @GetMapping("/opportunities")
    public List<OpportunityDto> opportunities(Authentication auth) {
        return quotes.opportunities(currentUser.require(auth));
    }

    @PostMapping("/groups/{groupId}/quotation")
    @ResponseStatus(HttpStatus.CREATED)
    public QuotationDto submit(@PathVariable Long groupId, @Valid @RequestBody QuotationRequest req,
                               Authentication auth) {
        return quotes.submit(currentUser.require(auth), groupId, req);
    }

    @PutMapping("/groups/{groupId}/quotation")
    public QuotationDto revise(@PathVariable Long groupId, @Valid @RequestBody QuotationRequest req,
                               Authentication auth) {
        return quotes.revise(currentUser.require(auth), groupId, req);
    }

    @DeleteMapping("/groups/{groupId}/quotation")
    public QuotationDto withdraw(@PathVariable Long groupId, Authentication auth) {
        return quotes.withdraw(currentUser.require(auth), groupId);
    }

    @GetMapping("/quotations")
    public List<QuotationDto> mine(Authentication auth) {
        return quotes.myQuotations(currentUser.require(auth));
    }
}
