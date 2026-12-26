package com.groupbuy.quotation;

import com.groupbuy.audit.AuditService;
import com.groupbuy.common.ApiException;
import com.groupbuy.dealer.Dealer;
import com.groupbuy.dealer.DealerRepository;
import com.groupbuy.dealer.DealerStatus;
import com.groupbuy.group.GroupMemberRepository;
import com.groupbuy.group.GroupStatus;
import com.groupbuy.group.MemberStatus;
import com.groupbuy.group.PurchaseGroup;
import com.groupbuy.group.PurchaseGroupRepository;
import com.groupbuy.quotation.QuotationDtos.*;
import com.groupbuy.quotation.QuoteCalculator.Line;
import com.groupbuy.quotation.QuoteRanker.Candidate;
import com.groupbuy.quotation.QuoteRanker.Ranked;
import com.groupbuy.user.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuotationService {

    private static final List<QuotationStatus> LIVE = List.of(QuotationStatus.SUBMITTED, QuotationStatus.REVISED);

    private final QuotationRepository quotations;
    private final PurchaseGroupRepository groups;
    private final GroupMemberRepository members;
    private final DealerRepository dealers;
    private final AuditService audit;
    private final int maxRevisions;
    private final int minValidityDays;
    private final int maxValidityDays;
    private final int tolerancePercent;

    public QuotationService(QuotationRepository quotations, PurchaseGroupRepository groups,
                            GroupMemberRepository members, DealerRepository dealers, AuditService audit,
                            @Value("${app.quotes.max-revisions}") int maxRevisions,
                            @Value("${app.quotes.min-validity-days-after-deadline}") int minValidityDays,
                            @Value("${app.quotes.max-validity-days}") int maxValidityDays,
                            @Value("${app.quotes.ex-showroom-tolerance-percent}") int tolerancePercent) {
        this.quotations = quotations;
        this.groups = groups;
        this.members = members;
        this.dealers = dealers;
        this.audit = audit;
        this.maxRevisions = maxRevisions;
        this.minValidityDays = minValidityDays;
        this.maxValidityDays = maxValidityDays;
        this.tolerancePercent = tolerancePercent;
    }

    // ---------------- dealer side ----------------

    @Transactional(readOnly = true)
    public List<OpportunityDto> opportunities(User user) {
        Dealer dealer = approvedDealer(user);
        Set<Long> brandIds = dealer.getBrands().stream().map(b -> b.getId()).collect(Collectors.toSet());
        if (brandIds.isEmpty()) {
            return List.of();
        }
        Instant now = Instant.now();
        String city = dealer.getCity().toLowerCase();
        Specification<PurchaseGroup> spec = (r, q, cb) -> cb.and(
                cb.equal(r.get("status"), GroupStatus.OPEN_FOR_QUOTES),
                cb.greaterThan(r.<Instant>get("quoteDeadline"), now),
                r.get("variant").get("model").get("brand").get("id").in(brandIds),
                cb.equal(cb.lower(r.get("city")), city));

        return groups.findAll(spec).stream().map(g -> {
            var v = g.getVariant();
            var mine = quotations.findByGroupIdAndDealerId(g.getId(), dealer.getId());
            long active = members.countByGroupIdAndStatus(g.getId(), MemberStatus.ACTIVE);
            return new OpportunityDto(g.getId(), v.getModel().getBrand().getName(), v.getModel().getName(),
                    v.getName(), v.getFuelType(), v.getTransmission(), v.getExShowroomPrice(), g.getCity(),
                    active, g.getQuoteDeadline(),
                    mine.map(Quotation::getId).orElse(null), mine.map(Quotation::getTotalOnRoad).orElse(null));
        }).toList();
    }

    @Transactional
    public QuotationDto submit(User user, Long groupId, QuotationRequest req) {
        Dealer dealer = approvedDealer(user);
        PurchaseGroup g = openGroupFor(dealer, groupId);
        if (quotations.findByGroupIdAndDealerId(groupId, dealer.getId()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "You already quoted this group. Use PUT to revise or DELETE to withdraw");
        }
        List<Line> lines = toLines(req);
        BigDecimal total = validatePrice(g, lines, req.validUntil());

        Quotation q = new Quotation();
        q.setGroupId(groupId);
        q.setDealerId(dealer.getId());
        q.setValidUntil(req.validUntil());
        q.setTotalOnRoad(total);
        replaceItems(q, lines);
        quotations.save(q);
        audit.log(user.getId(), "QUOTATION_SUBMITTED", "QUOTATION", q.getId(),
                Map.of("groupId", groupId, "total", total.toPlainString()));
        return toDto(q, dealer.getDealershipName());
    }

    @Transactional
    public QuotationDto revise(User user, Long groupId, QuotationRequest req) {
        Dealer dealer = approvedDealer(user);
        PurchaseGroup g = openGroupFor(dealer, groupId);
        Quotation q = quotations.findByGroupIdAndDealerId(groupId, dealer.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "You have not quoted this group yet"));
        if (q.getRevisionCount() >= maxRevisions) {
            throw new ApiException(HttpStatus.CONFLICT, "Revision limit reached (" + maxRevisions + ")");
        }
        List<Line> lines = toLines(req);
        BigDecimal newTotal = validatePrice(g, lines, req.validUntil());
        BigDecimal oldTotal = q.getTotalOnRoad();

        replaceItems(q, lines);
        q.setTotalOnRoad(newTotal);
        q.setValidUntil(req.validUntil());
        q.setRevisionCount(q.getRevisionCount() + 1);
        q.setStatus(QuotationStatus.REVISED);
        q.setUpdatedAt(Instant.now());
        audit.log(user.getId(), "QUOTATION_REVISED", "QUOTATION", q.getId(),
                Map.of("oldTotal", oldTotal.toPlainString(), "newTotal", newTotal.toPlainString(),
                        "revision", q.getRevisionCount()));
        return toDto(q, dealer.getDealershipName());
    }

    @Transactional
    public QuotationDto withdraw(User user, Long groupId) {
        Dealer dealer = approvedDealer(user);
        openGroupFor(dealer, groupId);
        Quotation q = quotations.findByGroupIdAndDealerId(groupId, dealer.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "You have not quoted this group yet"));
        if (!LIVE.contains(q.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Quotation is already " + q.getStatus());
        }
        q.setStatus(QuotationStatus.WITHDRAWN);
        q.setUpdatedAt(Instant.now());
        audit.log(user.getId(), "QUOTATION_WITHDRAWN", "QUOTATION", q.getId(), Map.of("groupId", groupId));
        return toDto(q, dealer.getDealershipName());
    }

    @Transactional(readOnly = true)
    public List<QuotationDto> myQuotations(User user) {
        Dealer dealer = dealers.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No dealer profile yet"));
        return quotations.findByDealerIdOrderByUpdatedAtDesc(dealer.getId()).stream()
                .map(q -> toDto(q, dealer.getDealershipName())).toList();
    }

    // ---------------- customer side ----------------

    /** Valid offers for a group the caller belongs to, cheapest final on-road total first. */
    @Transactional(readOnly = true)
    public ComparisonDto compare(User customer, Long groupId) {
        PurchaseGroup g = groups.findById(groupId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Group not found"));
        if (!members.existsByGroupIdAndUserIdAndStatus(groupId, customer.getId(), MemberStatus.ACTIVE)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Join this group to see its offers");
        }
        Instant now = Instant.now();
        List<Quotation> live = quotations.findByGroupId(groupId).stream()
                .filter(q -> LIVE.contains(q.getStatus()) && q.getValidUntil().isAfter(now))
                .toList();
        Map<Long, Quotation> byId = live.stream().collect(Collectors.toMap(Quotation::getId, Function.identity()));
        Map<Long, Dealer> dealerById = dealerMap(live.stream().map(Quotation::getDealerId).collect(Collectors.toSet()));

        List<Ranked> ranked = QuoteRanker.rank(live.stream()
                .map(q -> new Candidate(q.getId(), q.getTotalOnRoad(), q.getUpdatedAt())).toList());

        List<OfferDto> offers = ranked.stream().map(r -> {
            Quotation q = byId.get(r.id());
            Dealer d = dealerById.get(q.getDealerId());
            List<Line> lines = q.getItems().stream()
                    .map(i -> new Line(i.getItemType(), i.getLabel(), i.getAmount())).toList();
            return new OfferDto(r.rank(), q.getId(), q.getDealerId(),
                    d == null ? null : d.getDealershipName(), d == null ? null : d.getCity(),
                    q.getStatus(), q.getRevisionCount(), q.getValidUntil(),
                    QuoteCalculator.exShowroom(lines), QuoteCalculator.totalDiscounts(lines),
                    r.total(), r.savingsVsHighest(), r.best(), q.getUpdatedAt(), itemDtos(q));
        }).toList();

        BigDecimal best = offers.isEmpty() ? null : offers.get(0).totalOnRoad();
        return new ComparisonDto(g.getId(), g.getStatus(), g.getQuoteDeadline(), offers.size(), best, offers);
    }

    // ---------------- admin side ----------------

    @Transactional(readOnly = true)
    public List<QuotationDto> adminList(Long groupId) {
        List<Quotation> all = quotations.findByGroupId(groupId);
        Map<Long, Dealer> dealerById = dealerMap(all.stream().map(Quotation::getDealerId).collect(Collectors.toSet()));
        return all.stream().map(q -> {
            Dealer d = dealerById.get(q.getDealerId());
            return toDto(q, d == null ? null : d.getDealershipName());
        }).toList();
    }

    // ---------------- helpers ----------------

    private Dealer approvedDealer(User user) {
        Dealer dealer = dealers.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Complete your dealer profile first"));
        if (dealer.getStatus() != DealerStatus.APPROVED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your dealer account is " + dealer.getStatus());
        }
        return dealer;
    }

    /** The group must be accepting quotes, and the dealer must be authorised for its brand and city. */
    private PurchaseGroup openGroupFor(Dealer dealer, Long groupId) {
        PurchaseGroup g = groups.findById(groupId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Group not found"));
        if (g.getStatus() != GroupStatus.OPEN_FOR_QUOTES || g.getQuoteDeadline() == null
                || !g.getQuoteDeadline().isAfter(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "This group is not accepting quotations");
        }
        Long brandId = g.getVariant().getModel().getBrand().getId();
        boolean brandOk = dealer.getBrands().stream().anyMatch(b -> b.getId().equals(brandId));
        boolean cityOk = dealer.getCity().equalsIgnoreCase(g.getCity());
        if (!brandOk || !cityOk) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This group is outside your brands or city");
        }
        return g;
    }

    private List<Line> toLines(QuotationRequest req) {
        return req.items().stream().map(i -> new Line(i.itemType(), i.label().trim(), i.amount())).toList();
    }

    private BigDecimal validatePrice(PurchaseGroup g, List<Line> lines, Instant validUntil) {
        BigDecimal total = QuoteCalculator.total(lines);

        // Anti-manipulation: the quoted ex-showroom price must stay close to the catalog reference price.
        BigDecimal reference = g.getVariant().getExShowroomPrice();
        BigDecimal diffPercent = QuoteCalculator.exShowroom(lines).subtract(reference).abs()
                .multiply(BigDecimal.valueOf(100)).divide(reference, 2, RoundingMode.HALF_UP);
        if (diffPercent.compareTo(BigDecimal.valueOf(tolerancePercent)) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Ex-showroom price differs from the catalog price by more than " + tolerancePercent + "%");
        }

        Instant earliest = g.getQuoteDeadline().plus(minValidityDays, ChronoUnit.DAYS);
        if (validUntil.isBefore(earliest)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Offer must stay valid for at least " + minValidityDays + " days after the quote deadline");
        }
        if (validUntil.isAfter(Instant.now().plus(maxValidityDays, ChronoUnit.DAYS))) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Offer validity cannot exceed " + maxValidityDays + " days");
        }
        return total;
    }

    private void replaceItems(Quotation q, List<Line> lines) {
        q.getItems().clear();
        for (Line l : lines) {
            QuotationItem item = new QuotationItem();
            item.setQuotation(q);
            item.setItemType(l.type());
            item.setLabel(l.label());
            item.setAmount(l.amount().setScale(2, RoundingMode.HALF_UP));
            q.getItems().add(item);
        }
    }

    private Map<Long, Dealer> dealerMap(Set<Long> ids) {
        Map<Long, Dealer> map = new HashMap<>();
        dealers.findAllById(ids).forEach(d -> map.put(d.getId(), d));
        return map;
    }

    private List<QuoteItemDto> itemDtos(Quotation q) {
        return q.getItems().stream()
                .map(i -> new QuoteItemDto(i.getItemType(), i.getLabel(), i.getAmount())).toList();
    }

    private QuotationDto toDto(Quotation q, String dealerName) {
        return new QuotationDto(q.getId(), q.getGroupId(), q.getDealerId(), dealerName, q.getStatus(),
                q.getRevisionCount(), q.getValidUntil(), q.getTotalOnRoad(), q.getCreatedAt(),
                q.getUpdatedAt(), itemDtos(q));
    }
}
