package com.reimbursement.model;

public enum ProofKind {
    TICKET("Ticket or boarding pass"),
    HOTEL_INVOICE("Hotel or hostel invoice"),
    TRANSIT_RECEIPT("Cab, auto or metro receipt"),
    FOOD_BILL("Itemized food bill"),
    FEE_RECEIPT("Fee receipt or certificate"),
    EQUIPMENT_INVOICE("Equipment purchase invoice"),
    MEDICAL_BILL("Medical bill or prescription"),
    APPROVAL_LETTER("Approval letter from HoD or Dean"),
    MANAGER_DOCUMENT("Manager's document"),
    FINANCE_DOCUMENT("Finance's document"),
    PAYMENT_RECEIPT("Payment receipt"),
    OTHER("Other document");

    private final String label;

    ProofKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isFromReviewer() {
        return this == MANAGER_DOCUMENT || this == FINANCE_DOCUMENT || this == PAYMENT_RECEIPT;
    }

    // Only the employee's own bill or ticket proves the expense
    public boolean countsAsReceipt() {
        return this != APPROVAL_LETTER && !isFromReviewer();
    }

    public static ProofKind forReviewer(Role role, String action) {
        if ("reimburse".equals(action)) {
            return PAYMENT_RECEIPT;
        }
        return role == Role.FINANCE ? FINANCE_DOCUMENT : MANAGER_DOCUMENT;
    }

    // So an employee cannot label their own file as a payment receipt
    public static ProofKind parseForEmployee(String name) {
        ProofKind kind = parse(name);
        return kind.isFromReviewer() ? OTHER : kind;
    }

    public static ProofKind forClaimType(String type) {
        return switch (type) {
            case "TRAVEL" -> TICKET;
            case "ACCOMMODATION" -> HOTEL_INVOICE;
            case "FOOD" -> FOOD_BILL;
            case "LOCAL" -> TRANSIT_RECEIPT;
            case "EVENT" -> FEE_RECEIPT;
            case "EQUIPMENT" -> EQUIPMENT_INVOICE;
            case "MEDICAL" -> MEDICAL_BILL;
            default -> OTHER;
        };
    }

    public static ProofKind parse(String name) {
        for (ProofKind kind : values()) {
            if (kind.name().equals(name)) {
                return kind;
            }
        }
        return OTHER;
    }
}
