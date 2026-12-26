package com.groupbuy.appointment;

import com.groupbuy.appointment.AppointmentDtos.*;
import com.groupbuy.audit.AuditService;
import com.groupbuy.common.ApiException;
import com.groupbuy.dealer.Dealer;
import com.groupbuy.dealer.DealerRepository;
import com.groupbuy.dealer.DealerStatus;
import com.groupbuy.group.GroupMember;
import com.groupbuy.group.GroupMemberRepository;
import com.groupbuy.group.GroupStatus;
import com.groupbuy.group.MemberStatus;
import com.groupbuy.group.PurchaseGroup;
import com.groupbuy.group.PurchaseGroupRepository;
import com.groupbuy.quotation.Quotation;
import com.groupbuy.quotation.QuotationRepository;
import com.groupbuy.quotation.QuotationStatus;
import com.groupbuy.user.User;
import com.groupbuy.user.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppointmentService {

    private static final Set<AppointmentStatus> ACTIVE =
            EnumSet.of(AppointmentStatus.REQUESTED, AppointmentStatus.CONFIRMED);

    private static final Map<AppointmentStatus, Set<AppointmentStatus>> ALLOWED = Map.of(
            AppointmentStatus.REQUESTED, EnumSet.of(AppointmentStatus.CONFIRMED, AppointmentStatus.CANCELLED),
            AppointmentStatus.CONFIRMED, EnumSet.of(AppointmentStatus.COMPLETED, AppointmentStatus.CANCELLED),
            AppointmentStatus.COMPLETED, EnumSet.noneOf(AppointmentStatus.class),
            AppointmentStatus.CANCELLED, EnumSet.noneOf(AppointmentStatus.class));

    private final AppointmentRepository appointments;
    private final QuotationRepository quotations;
    private final PurchaseGroupRepository groups;
    private final GroupMemberRepository members;
    private final DealerRepository dealers;
    private final UserRepository users;
    private final AuditService audit;

    public AppointmentService(AppointmentRepository appointments, QuotationRepository quotations,
                              PurchaseGroupRepository groups, GroupMemberRepository members,
                              DealerRepository dealers, UserRepository users, AuditService audit) {
        this.appointments = appointments;
        this.quotations = quotations;
        this.groups = groups;
        this.members = members;
        this.dealers = dealers;
        this.users = users;
        this.audit = audit;
    }

    // ---------------- customer ----------------

    @Transactional
    public AppointmentDto request(User customer, CreateAppointmentRequest req) {
        Quotation q = quotations.findById(req.quotationId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Quotation not found"));
        PurchaseGroup g = groups.findById(q.getGroupId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Group not found"));
        GroupMember member = members.findByGroupIdAndUserId(g.getId(), customer.getId())
                .filter(m -> m.getStatus() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Join the group before booking a visit"));

        Instant now = Instant.now();
        boolean live = q.getStatus() == QuotationStatus.SUBMITTED || q.getStatus() == QuotationStatus.REVISED;
        if (!live || !q.getValidUntil().isAfter(now)) {
            throw new ApiException(HttpStatus.CONFLICT, "This offer is no longer valid");
        }
        if (!EnumSet.of(GroupStatus.OPEN_FOR_QUOTES, GroupStatus.CLOSED, GroupStatus.SELECTION).contains(g.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "This group is not in a state where visits can be booked");
        }
        Dealer dealer = dealers.findById(q.getDealerId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Dealer not found"));
        if (dealer.getStatus() != DealerStatus.APPROVED) {
            throw new ApiException(HttpStatus.CONFLICT, "This dealer is no longer available");
        }
        if (!req.scheduledAt().isAfter(now.plus(1, ChronoUnit.HOURS))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a time at least one hour from now");
        }
        if (req.scheduledAt().isAfter(q.getValidUntil())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The visit must be before the offer expires");
        }
        if (appointments.existsByQuotationIdAndUserIdAndStatusIn(q.getId(), customer.getId(), ACTIVE)) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have a visit request for this offer");
        }

        Appointment a = new Appointment();
        a.setQuotationId(q.getId());
        a.setUserId(customer.getId());
        a.setDealerId(dealer.getId());
        a.setScheduledAt(req.scheduledAt());
        a.setTestDrive(req.testDrive());
        a.setShareContact(req.shareContact());
        appointments.save(a);
        member.setConsentShareContact(req.shareContact());
        audit.log(customer.getId(), "APPOINTMENT_REQUESTED", "APPOINTMENT", a.getId(),
                Map.of("quotationId", q.getId(), "shareContact", req.shareContact()));
        return toDtos(List.of(a), false).get(0);
    }

    @Transactional(readOnly = true)
    public List<AppointmentDto> mine(User customer) {
        return toDtos(appointments.findByUserIdOrderByScheduledAtAsc(customer.getId()), false);
    }

    @Transactional
    public AppointmentDto customerCancel(User customer, Long id) {
        Appointment a = appointments.findById(id)
                .filter(x -> x.getUserId().equals(customer.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
        change(a, AppointmentStatus.CANCELLED, customer.getId());
        return toDtos(List.of(a), false).get(0);
    }

    // ---------------- dealer ----------------

    @Transactional(readOnly = true)
    public List<AppointmentDto> forDealer(User dealerUser) {
        Dealer dealer = dealerOf(dealerUser);
        return toDtos(appointments.findByDealerIdOrderByScheduledAtAsc(dealer.getId()), true);
    }

    @Transactional
    public AppointmentDto dealerDecide(User dealerUser, Long id, AppointmentStatus to) {
        Dealer dealer = dealerOf(dealerUser);
        Appointment a = appointments.findById(id)
                .filter(x -> x.getDealerId().equals(dealer.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
        change(a, to, dealerUser.getId());
        return toDtos(List.of(a), true).get(0);
    }

    // ---------------- helpers ----------------

    private void change(Appointment a, AppointmentStatus to, Long actorId) {
        AppointmentStatus from = a.getStatus();
        if (!ALLOWED.get(from).contains(to)) {
            throw new ApiException(HttpStatus.CONFLICT, "Cannot change appointment from " + from + " to " + to);
        }
        a.setStatus(to);
        audit.log(actorId, "APPOINTMENT_" + to.name(), "APPOINTMENT", a.getId(),
                Map.of("from", from.name(), "to", to.name()));
    }

    private Dealer dealerOf(User user) {
        return dealers.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No dealer profile yet"));
    }

    /** forDealer=true hides the customer's name and phone unless they agreed to share them. */
    private List<AppointmentDto> toDtos(List<Appointment> list, boolean forDealer) {
        Map<Long, Quotation> qById = new HashMap<>();
        quotations.findAllById(list.stream().map(Appointment::getQuotationId).collect(Collectors.toSet()))
                .forEach(q -> qById.put(q.getId(), q));
        Map<Long, Dealer> dById = new HashMap<>();
        dealers.findAllById(list.stream().map(Appointment::getDealerId).collect(Collectors.toSet()))
                .forEach(d -> dById.put(d.getId(), d));
        Map<Long, User> uById = new HashMap<>();
        users.findAllById(list.stream().map(Appointment::getUserId).collect(Collectors.toSet()))
                .forEach(u -> uById.put(u.getId(), u));

        return list.stream().map(a -> {
            Quotation q = qById.get(a.getQuotationId());
            Dealer d = dById.get(a.getDealerId());
            User u = uById.get(a.getUserId());
            boolean visible = !forDealer || a.isShareContact();
            return new AppointmentDto(a.getId(), a.getQuotationId(), q == null ? null : q.getGroupId(),
                    a.getDealerId(), d == null ? null : d.getDealershipName(),
                    visible && u != null ? u.getFullName() : "Customer (contact not shared)",
                    visible && u != null ? u.getPhone() : null,
                    a.getScheduledAt(), a.isTestDrive(), a.isShareContact(), a.getStatus(), a.getCreatedAt());
        }).toList();
    }
}
