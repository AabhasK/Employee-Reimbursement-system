package com.reimbursement.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProofKindTest {

    @Test
    void reviewerKindsAreKeptApartFromEmployeeFiles() {
        assertTrue(ProofKind.MANAGER_DOCUMENT.isFromReviewer());
        assertTrue(ProofKind.FINANCE_DOCUMENT.isFromReviewer());
        assertTrue(ProofKind.PAYMENT_RECEIPT.isFromReviewer());
        assertFalse(ProofKind.TICKET.isFromReviewer());
        assertFalse(ProofKind.APPROVAL_LETTER.isFromReviewer());
    }

    @Test
    void onlyTheEmployeesBillCountsAsTheReceipt() {
        assertTrue(ProofKind.TICKET.countsAsReceipt());
        assertTrue(ProofKind.OTHER.countsAsReceipt());
        assertFalse(ProofKind.APPROVAL_LETTER.countsAsReceipt());
        assertFalse(ProofKind.MANAGER_DOCUMENT.countsAsReceipt());
        assertFalse(ProofKind.PAYMENT_RECEIPT.countsAsReceipt());
    }

    @Test
    void reviewerKindComesFromRoleAndAction() {
        assertEquals(ProofKind.MANAGER_DOCUMENT, ProofKind.forReviewer(Role.MANAGER, "approve"));
        assertEquals(ProofKind.MANAGER_DOCUMENT, ProofKind.forReviewer(Role.MANAGER, "reject"));
        assertEquals(ProofKind.FINANCE_DOCUMENT, ProofKind.forReviewer(Role.FINANCE, "approve"));
        assertEquals(ProofKind.FINANCE_DOCUMENT, ProofKind.forReviewer(Role.FINANCE, "reject"));
        assertEquals(ProofKind.PAYMENT_RECEIPT, ProofKind.forReviewer(Role.FINANCE, "reimburse"));
    }

    @Test
    void employeeCannotPickAReviewerKind() {
        assertEquals(ProofKind.OTHER, ProofKind.parseForEmployee("PAYMENT_RECEIPT"));
        assertEquals(ProofKind.OTHER, ProofKind.parseForEmployee("MANAGER_DOCUMENT"));
        assertEquals(ProofKind.TICKET, ProofKind.parseForEmployee("TICKET"));
        assertEquals(ProofKind.OTHER, ProofKind.parseForEmployee(null));
    }
}
