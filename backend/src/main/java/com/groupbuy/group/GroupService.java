package com.groupbuy.group;

import com.groupbuy.audit.AuditService;
import com.groupbuy.catalog.Variant;
import com.groupbuy.catalog.VariantRepository;
import com.groupbuy.common.ApiException;
import com.groupbuy.group.GroupDtos.*;
import com.groupbuy.user.User;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GroupService {

    private static final Logger log = LoggerFactory.getLogger(GroupService.class);

    private final PurchaseGroupRepository groups;
    private final GroupMemberRepository members;
    private final VariantRepository variants;
    private final GroupStateMachine stateMachine;
    private final AuditService audit;
    private final int defaultMinSize;
    private final long quoteWindowMinutes;
    private final long collectWindowDays;

    public GroupService(PurchaseGroupRepository groups, GroupMemberRepository members,
                        VariantRepository variants, GroupStateMachine stateMachine, AuditService audit,
                        @Value("${app.groups.default-min-size}") int defaultMinSize,
                        @Value("${app.groups.quote-window-minutes}") long quoteWindowMinutes,
                        @Value("${app.groups.collect-window-days}") long collectWindowDays) {
        this.groups = groups;
        this.members = members;
        this.variants = variants;
        this.stateMachine = stateMachine;
        this.audit = audit;
        this.defaultMinSize = defaultMinSize;
        this.quoteWindowMinutes = quoteWindowMinutes;
        this.collectWindowDays = collectWindowDays;
    }

    /**
     * Matching rule: same variant + city (case-insensitive) + purchase timeline, still COLLECTING.
     * If a match exists the caller joins it, otherwise a new group is created with the caller as first member.
     */
    @Transactional
    public CreateResult createOrJoin(User user, CreateGroupRequest req) {
        Variant variant = variants.findById(req.variantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Variant not found"));
        String city = normalizeCity(req.city());

        var match = groups.findFirstByVariantIdAndPurchaseTimelineAndStatusAndCityIgnoreCaseOrderByCreatedAtAsc(
                variant.getId(), req.purchaseTimeline(), GroupStatus.COLLECTING, city);
        if (match.isPresent()) {
            PurchaseGroup g = lock(match.get().getId());
            if (g.getStatus() == GroupStatus.COLLECTING) {
                addMember(g, user);
                evaluateThreshold(g);
                return new CreateResult(toDto(g, true), false);
            }
        }

        PurchaseGroup g = new PurchaseGroup();
        g.setVariant(variant);
        g.setCity(city);
        g.setPurchaseTimeline(req.purchaseTimeline());
        g.setMinSize(req.minSize() != null ? req.minSize() : defaultMinSize);
        g.setCreatedBy(user.getId());
        groups.save(g);
        audit.log(user.getId(), "GROUP_CREATED", "PURCHASE_GROUP", g.getId(),
                Map.of("variantId", variant.getId(), "city", city, "minSize", g.getMinSize()));
        addMember(g, user);
        evaluateThreshold(g);
        return new CreateResult(toDto(g, true), true);
    }

    @Transactional
    public GroupDto join(User user, Long groupId) {
        PurchaseGroup g = lock(groupId);
        if (g.getStatus() != GroupStatus.COLLECTING) {
            throw new ApiException(HttpStatus.CONFLICT, "This group is no longer accepting members");
        }
        addMember(g, user);
        evaluateThreshold(g);
        return toDto(g, true);
    }

    @Transactional
    public GroupDto leave(User user, Long groupId) {
        PurchaseGroup g = lock(groupId);
        if (g.getStatus() != GroupStatus.COLLECTING && g.getStatus() != GroupStatus.OPEN_FOR_QUOTES) {
            throw new ApiException(HttpStatus.CONFLICT, "You can no longer leave this group");
        }
        GroupMember m = members.findByGroupIdAndUserId(groupId, user.getId())
                .filter(x -> x.getStatus() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "You are not a member of this group"));
        m.setStatus(MemberStatus.LEFT);
        audit.log(user.getId(), "GROUP_LEFT", "PURCHASE_GROUP", groupId, Map.of());
        return toDto(g, false);
    }

    @Transactional(readOnly = true)
    public GroupDto get(Long id, User viewer) {
        PurchaseGroup g = groups.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Group not found"));
        return toDto(g, isMember(g.getId(), viewer));
    }

    @Transactional(readOnly = true)
    public List<GroupDto> list(Long variantId, Long modelId, String city, GroupStatus status, User viewer) {
        Specification<PurchaseGroup> spec = (r, q, cb) -> cb.conjunction();
        if (variantId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("variant").get("id"), variantId));
        }
        if (modelId != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("variant").get("model").get("id"), modelId));
        }
        if (city != null && !city.isBlank()) {
            String c = city.trim().toLowerCase();
            spec = spec.and((r, q, cb) -> cb.equal(cb.lower(r.get("city")), c));
        }
        if (status != null) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("status"), status));
        } else {
            spec = spec.and((r, q, cb) -> r.get("status").in(GroupStatus.COLLECTING, GroupStatus.OPEN_FOR_QUOTES));
        }
        return groups.findAll(spec, PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent().stream()
                .map(g -> toDto(g, isMember(g.getId(), viewer)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GroupDto> myGroups(User user) {
        return members.findByUserIdAndStatusOrderByJoinedAtDesc(user.getId(), MemberStatus.ACTIVE).stream()
                .map(m -> toDto(m.getGroup(), true))
                .toList();
    }

    // ---------- scheduler entry points ----------

    /** OPEN_FOR_QUOTES groups whose deadline passed move to CLOSED. */
    @Transactional
    public int closeExpiredQuoteWindows() {
        List<PurchaseGroup> due = groups.findByStatusAndQuoteDeadlineBefore(GroupStatus.OPEN_FOR_QUOTES, Instant.now());
        due.forEach(g -> stateMachine.transition(g, GroupStatus.CLOSED, null, "Quote deadline passed"));
        if (!due.isEmpty()) {
            log.info("Closed {} group(s) after quote deadline", due.size());
        }
        return due.size();
    }

    /** COLLECTING groups that never reached the threshold within the collect window expire. */
    @Transactional
    public int expireStaleCollectingGroups() {
        Instant cutoff = Instant.now().minus(Duration.ofDays(collectWindowDays));
        List<PurchaseGroup> stale = groups.findByStatusAndCreatedAtBefore(GroupStatus.COLLECTING, cutoff);
        stale.forEach(g -> stateMachine.transition(g, GroupStatus.EXPIRED, null, "Threshold not reached in time"));
        if (!stale.isEmpty()) {
            log.info("Expired {} stale group(s)", stale.size());
        }
        return stale.size();
    }

    // ---------- helpers ----------

    private PurchaseGroup lock(Long id) {
        return groups.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Group not found"));
    }

    private void addMember(PurchaseGroup g, User user) {
        var existing = members.findByGroupIdAndUserId(g.getId(), user.getId());
        if (existing.isPresent()) {
            GroupMember m = existing.get();
            if (m.getStatus() == MemberStatus.ACTIVE) {
                throw new ApiException(HttpStatus.CONFLICT, "You have already joined this group");
            }
            m.setStatus(MemberStatus.ACTIVE);
            m.setJoinedAt(Instant.now());
        } else {
            GroupMember m = new GroupMember();
            m.setGroup(g);
            m.setUserId(user.getId());
            members.save(m);
        }
        audit.log(user.getId(), "GROUP_JOINED", "PURCHASE_GROUP", g.getId(), Map.of());
    }

    private void evaluateThreshold(PurchaseGroup g) {
        long active = members.countByGroupIdAndStatus(g.getId(), MemberStatus.ACTIVE);
        if (g.getStatus() == GroupStatus.COLLECTING && active >= g.getMinSize()) {
            g.setQuoteDeadline(Instant.now().plus(Duration.ofMinutes(quoteWindowMinutes)));
            stateMachine.transition(g, GroupStatus.OPEN_FOR_QUOTES, null, "Minimum group size reached");
        }
    }

    private boolean isMember(Long groupId, User viewer) {
        return viewer != null
                && members.existsByGroupIdAndUserIdAndStatus(groupId, viewer.getId(), MemberStatus.ACTIVE);
    }

    private String normalizeCity(String city) {
        String c = city.trim().replaceAll("\\s+", " ");
        if (c.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "City is required");
        }
        return c;
    }

    private GroupDto toDto(PurchaseGroup g, boolean joined) {
        Variant v = g.getVariant();
        long active = members.countByGroupIdAndStatus(g.getId(), MemberStatus.ACTIVE);
        return new GroupDto(g.getId(), v.getId(), v.getModel().getBrand().getName(), v.getModel().getName(),
                v.getName(), v.getFuelType(), v.getTransmission(), v.getExShowroomPrice(), g.getCity(),
                g.getPurchaseTimeline(), g.getMinSize(), active, g.getStatus(), g.getQuoteDeadline(),
                g.getCreatedAt(), joined);
    }
}
