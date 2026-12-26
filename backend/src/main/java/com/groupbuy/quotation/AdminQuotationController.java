package com.groupbuy.quotation;

import com.groupbuy.quotation.QuotationDtos.QuotationDto;
import java.util.List;
import org.springframework.web.bind.annotation.*;

/** ADMIN-only: monitor every quotation (including withdrawn ones) for a group. */
@RestController
@RequestMapping("/api/admin/groups/{groupId}/quotations")
public class AdminQuotationController {

    private final QuotationService quotes;

    public AdminQuotationController(QuotationService quotes) {
        this.quotes = quotes;
    }

    @GetMapping
    public List<QuotationDto> list(@PathVariable Long groupId) {
        return quotes.adminList(groupId);
    }
}
