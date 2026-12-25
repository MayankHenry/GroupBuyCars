package com.groupbuy.group;

import com.groupbuy.catalog.Variant;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "purchase_groups")
@Getter
@Setter
@NoArgsConstructor
public class PurchaseGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "variant_id")
    private Variant variant;

    private String city;

    @Enumerated(EnumType.STRING)
    private PurchaseTimeline purchaseTimeline;

    private int minSize;

    @Enumerated(EnumType.STRING)
    private GroupStatus status = GroupStatus.COLLECTING;

    private Long createdBy;

    private Instant quoteDeadline;

    private Instant createdAt = Instant.now();

    private Instant updatedAt = Instant.now();
}
