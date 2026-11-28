package lk.serveflow.tenancy.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;

import lk.serveflow.tenancy.internal.model.Branch;
import lk.serveflow.tenancy.internal.model.BranchStatus;

/** A branch as returned by the branches API (issue #16). Rates are fractions, e.g. {@code 0.1000} = 10%. */
public record BranchResponse(
        UUID id,
        UUID restaurantId,
        String name,
        String code,
        String address,
        String phone,
        String email,
        String timezone,
        BigDecimal serviceChargeRate,
        BigDecimal taxRate,
        boolean qrOrderingEnabled,
        boolean qrAutoAccept,
        BranchStatus status) {

    public static BranchResponse of(Branch branch) {
        return new BranchResponse(branch.getId(), branch.getRestaurantId(), branch.getName(), branch.getCode(),
            branch.getAddress(), branch.getPhone(), branch.getEmail(), branch.getTimezone(), branch.getServiceChargeRate(),
            branch.getTaxRate(), branch.isQrOrderingEnabled(), branch.isQrAutoAccept(), branch.getStatus());
    }
}
