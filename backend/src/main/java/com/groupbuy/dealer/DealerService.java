package com.groupbuy.dealer;

import com.groupbuy.audit.AuditService;
import com.groupbuy.catalog.Brand;
import com.groupbuy.catalog.BrandRepository;
import com.groupbuy.common.ApiException;
import com.groupbuy.dealer.DealerDtos.*;
import com.groupbuy.user.User;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DealerService {

    private static final Map<DealerStatus, Set<DealerStatus>> ALLOWED = Map.of(
            DealerStatus.PENDING, EnumSet.of(DealerStatus.APPROVED, DealerStatus.REJECTED),
            DealerStatus.APPROVED, EnumSet.of(DealerStatus.SUSPENDED),
            DealerStatus.SUSPENDED, EnumSet.of(DealerStatus.APPROVED),
            DealerStatus.REJECTED, EnumSet.noneOf(DealerStatus.class));

    private final DealerRepository dealers;
    private final BrandRepository brands;
    private final AuditService audit;

    public DealerService(DealerRepository dealers, BrandRepository brands, AuditService audit) {
        this.dealers = dealers;
        this.brands = brands;
        this.audit = audit;
    }

    @Transactional
    public DealerDto register(User user, DealerRegisterRequest req) {
        if (dealers.existsByUserId(user.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Dealer profile already exists for this account");
        }
        String gst = req.gstNumber().trim().toUpperCase();
        if (dealers.existsByGstNumber(gst)) {
            throw new ApiException(HttpStatus.CONFLICT, "This GST number is already registered");
        }
        Set<Long> wanted = new HashSet<>(req.brandIds());
        List<Brand> found = brands.findAllById(wanted);
        if (found.size() != wanted.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "One or more brand ids do not exist");
        }

        Dealer d = new Dealer();
        d.setUserId(user.getId());
        d.setDealershipName(req.dealershipName().trim());
        d.setContactPerson(req.contactPerson().trim());
        d.setPhone(req.phone().trim());
        d.setEmail(req.email().trim().toLowerCase());
        d.setGstNumber(gst);
        d.setBusinessRegNo(req.businessRegNo() == null || req.businessRegNo().isBlank() ? null : req.businessRegNo().trim());
        d.setAddress(req.address().trim());
        d.setCity(req.city().trim());
        d.setLatitude(req.latitude());
        d.setLongitude(req.longitude());
        d.setBrands(new HashSet<>(found));
        dealers.save(d);
        audit.log(user.getId(), "DEALER_REGISTERED", "DEALER", d.getId(), Map.of("gst", gst, "city", d.getCity()));
        return DealerDto.from(d);
    }

    @Transactional(readOnly = true)
    public DealerDto getMine(User user) {
        return dealers.findByUserId(user.getId())
                .map(DealerDto::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No dealer profile yet"));
    }

    @Transactional(readOnly = true)
    public List<DealerDto> list(DealerStatus status) {
        List<Dealer> result = status == null
                ? dealers.findAll(org.springframework.data.domain.Sort.by("createdAt"))
                : dealers.findByStatusOrderByCreatedAtAsc(status);
        return result.stream().map(DealerDto::from).toList();
    }

    @Transactional
    public DealerDto decide(User admin, Long dealerId, DealerStatus to, String reason) {
        Dealer d = dealers.findById(dealerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Dealer not found"));
        DealerStatus from = d.getStatus();
        if (!ALLOWED.get(from).contains(to)) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot change dealer from " + from + " to " + to);
        }
        d.setStatus(to);
        if (to == DealerStatus.APPROVED) {
            d.setVerifiedAt(Instant.now());
        }
        audit.log(admin.getId(), "DEALER_" + to.name(), "DEALER", d.getId(),
                Map.of("from", from.name(), "to", to.name(), "reason", reason == null ? "" : reason));
        return DealerDto.from(d);
    }
}
