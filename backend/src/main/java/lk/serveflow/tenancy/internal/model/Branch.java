package lk.serveflow.tenancy.internal.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lk.serveflow.shared.Emails;
import lk.serveflow.shared.persistence.BaseEntity;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * An outlet of a restaurant ({@code branches}). Tenant-owned. Holds the timezone used for the
 * business date (ADR-07, BR-028) and the tax and service-charge rates as {@code NUMERIC(5,4)}
 * (ADR-06, BR-026). The email, if any, is stored normalised ({@link Emails#normalize}); the code
 * is stored trimmed and upper-cased.
 */
@Entity
@Table(name = "branches")
public class Branch extends BaseEntity {

    private static final BigDecimal ZERO_RATE = new BigDecimal("0.0000");

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "restaurant_id", nullable = false, updatable = false)
    private UUID restaurantId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "address", length = 300)
    private String address;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "email", columnDefinition = "citext")
    private String email;

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone;

    @Column(name = "service_charge_rate", nullable = false, precision = 5, scale = 4)
    private BigDecimal serviceChargeRate = ZERO_RATE;

    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 4)
    private BigDecimal taxRate = ZERO_RATE;

    @Column(name = "qr_ordering_enabled", nullable = false)
    private boolean qrOrderingEnabled = true;

    @Column(name = "qr_auto_accept", nullable = false)
    private boolean qrAutoAccept = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BranchStatus status = BranchStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Branch() {
    }

    public Branch(UUID tenantId, UUID restaurantId, String name, String code, String timezone) {
        super(UUID.randomUUID());
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId");
        setName(name);
        setCode(code);
        setTimezone(timezone);
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getRestaurantId() {
        return restaurantId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public String getCode() {
        return code;
    }

    /** Stored trimmed and upper-cased ({@code ck_branches_code}: {@code ^[A-Z0-9-]{2,20}$}). */
    public void setCode(String code) {
        this.code = Objects.requireNonNull(code, "code").trim().toUpperCase(Locale.ROOT);
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = Emails.normalize(email);
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = Objects.requireNonNull(timezone, "timezone");
    }

    public BigDecimal getServiceChargeRate() {
        return serviceChargeRate;
    }

    public void setServiceChargeRate(BigDecimal serviceChargeRate) {
        this.serviceChargeRate = Objects.requireNonNull(serviceChargeRate, "serviceChargeRate");
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = Objects.requireNonNull(taxRate, "taxRate");
    }

    public boolean isQrOrderingEnabled() {
        return qrOrderingEnabled;
    }

    public void setQrOrderingEnabled(boolean qrOrderingEnabled) {
        this.qrOrderingEnabled = qrOrderingEnabled;
    }

    public boolean isQrAutoAccept() {
        return qrAutoAccept;
    }

    public void setQrAutoAccept(boolean qrAutoAccept) {
        this.qrAutoAccept = qrAutoAccept;
    }

    public BranchStatus getStatus() {
        return status;
    }

    public void setStatus(BranchStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
