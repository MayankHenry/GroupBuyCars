package com.groupbuy.dealer;

import com.groupbuy.catalog.Brand;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "dealers")
@Getter
@Setter
@NoArgsConstructor
public class Dealer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    private String dealershipName;

    private String contactPerson;

    private String phone;

    private String email;

    private String gstNumber;

    private String businessRegNo;

    private String address;

    private String city;

    private Double latitude;

    private Double longitude;

    @Enumerated(EnumType.STRING)
    private DealerStatus status = DealerStatus.PENDING;

    private Instant verifiedAt;

    private Instant createdAt = Instant.now();

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "dealer_brands",
            joinColumns = @JoinColumn(name = "dealer_id"),
            inverseJoinColumns = @JoinColumn(name = "brand_id"))
    private Set<Brand> brands = new HashSet<>();
}
