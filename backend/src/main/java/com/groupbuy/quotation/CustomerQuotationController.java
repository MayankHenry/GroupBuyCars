package com.groupbuy.quotation;

import com.groupbuy.quotation.QuotationDtos.ComparisonDto;
import com.groupbuy.user.CurrentUserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** CUSTOMER-only: compare the offers for a group the caller has joined. */
@RestController
@RequestMapping("/api/customer/groups/{groupId}/quotations")
public class CustomerQuotationController {

    private final QuotationService quotes;
    private final CurrentUserService currentUser;

    public CustomerQuotationController(QuotationService quotes, CurrentUserService currentUser) {
        this.quotes = quotes;
        this.currentUser = currentUser;
    }

    @GetMapping
    public ComparisonDto compare(@PathVariable Long groupId, Authentication auth) {
        return quotes.compare(currentUser.require(auth), groupId);
    }
}
