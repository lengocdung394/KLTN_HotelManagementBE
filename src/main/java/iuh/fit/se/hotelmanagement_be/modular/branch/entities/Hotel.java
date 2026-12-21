package iuh.fit.se.hotelmanagement_be.modular.branch.entities;

import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Employee;
import iuh.fit.se.hotelmanagement_be.modular.promotion.entities.Promotion;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.List;

@EqualsAndHashCode(callSuper = false)
@Data
@SuperBuilder
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Entity
@Table(name = "hotels")
public class Hotel {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    String address;

    String name;

    @Column(name = "province_name")
    String provinceName;

    String phone;

    @Builder.Default
    @Column(name = "payment_timeout_minutes")
    Integer paymentTimeoutMinutes = 5;

    public static final int DEFAULT_PAYMENT_TIMEOUT_MINUTES = 5;
    public static final int MIN_PAYMENT_TIMEOUT_MINUTES = 1;
    public static final int MAX_PAYMENT_TIMEOUT_MINUTES = 1440;

    @PrePersist
    void ensureDefaultPaymentTimeout() {
        if (this.paymentTimeoutMinutes == null || this.paymentTimeoutMinutes < MIN_PAYMENT_TIMEOUT_MINUTES) {
            this.paymentTimeoutMinutes = DEFAULT_PAYMENT_TIMEOUT_MINUTES;
        }
    }

    @Transient
    public int getEffectivePaymentTimeoutMinutes() {
        if (this.paymentTimeoutMinutes == null
                || this.paymentTimeoutMinutes < MIN_PAYMENT_TIMEOUT_MINUTES
                || this.paymentTimeoutMinutes > MAX_PAYMENT_TIMEOUT_MINUTES) {
            return DEFAULT_PAYMENT_TIMEOUT_MINUTES;
        }
        return this.paymentTimeoutMinutes;
    }

    @ElementCollection
    @CollectionTable(name = "hotel_images", joinColumns = @JoinColumn(name = "hotel_id"))
    @Column(name = "image_url", nullable = false, length = 2048)
    @OrderColumn(name = "display_order")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    List<String> imageUrls;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "hotel", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    List<Building> buildings;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "hotel", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    List<Employee> employees;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "hotel", cascade = CascadeType.ALL, orphanRemoval = true)
    List<Promotion> promotions;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "hotel", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    List<BranchRoomPolicy> roomPolicies;

    // --- TỰ ĐỘNG SINH MÃ KHÁCH SẠN NẾU CHƯA CÓ ---

}
