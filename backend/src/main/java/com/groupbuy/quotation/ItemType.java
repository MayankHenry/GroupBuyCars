package com.groupbuy.quotation;

public enum ItemType {
    EX_SHOWROOM(false), REGISTRATION(false), INSURANCE(false), WARRANTY(false), ACCESSORY(false),
    DEALER_DISCOUNT(true), MANUFACTURER_DISCOUNT(true), OTHER(false);

    private final boolean deduction;

    ItemType(boolean deduction) {
        this.deduction = deduction;
    }

    /** Deductions are sent as positive amounts and subtracted from the total. */
    public boolean isDeduction() {
        return deduction;
    }
}
