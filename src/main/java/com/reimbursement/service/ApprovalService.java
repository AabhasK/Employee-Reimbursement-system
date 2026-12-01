package com.reimbursement.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.reimbursement.dao.AuditDAO;
import com.reimbursement.dao.ClaimDAO;
import com.reimbursement.dao.ProofDAO;
import com.reimbursement.exception.DataAccessException;
import com.reimbursement.exception.InvalidClaimStateException;
import com.reimbursement.exception.ReimbursementException;
import com.reimbursement.exception.SelfApprovalException;
import com.reimbursement.exception.UnauthorizedActionException;
import com.reimbursement.model.AuditEntry;
import com.reimbursement.model.Claim;
import com.reimbursement.model.ClaimStatus;
import com.reimbursement.model.Employee;
import com.reimbursement.model.ProofDocument;
import com.reimbursement.model.Role;

public class ApprovalService implements Approvable {

    public static final BigDecimal FINANCE_THRESHOLD = new BigDecimal("5000");

    private final ClaimDAO claimDAO;
    private final AuditDAO auditDAO;
    private final ProofDAO proofDAO;

    public ApprovalService(ClaimDAO claimDAO, AuditDAO auditDAO, ProofDAO proofDAO) {
        this.claimDAO = claimDAO;
        this.auditDAO = auditDAO;
        this.proofDAO = proofDAO;
    }

    @Override
    public void approve(Claim claim, Employee approver, String note) throws ReimbursementException {
        approve(claim, approver, note, false);
    }

    // proofChecked is the tick the manager gives after opening the attached documents
    public void approve(Claim claim, Employee approver, String note, boolean proofChecked)
            throws ReimbursementException {
        checkCanAct(claim, approver);
        claim.checkCanMoveTo(ClaimStatus.APPROVED);
        checkLength(note, "Note");
        boolean managerApproved = isManagerApproved(claim);

        if (approver.getRole() == Role.MANAGER) {
            if (managerApproved) {
                throw new InvalidClaimStateException("Claim #" + claim.getId()
                        + " is already approved by you and is waiting for finance");
            }
            if (hasEmployeeFiles(claim)) {
                if (!proofChecked) {
                    throw new ReimbursementException("Open the attached documents and tick Proof checked "
                            + "before approving claim #" + claim.getId());
                }
                claim.setProofChecked(true);
                claimDAO.update(claim);
            }
            if (needsFinance(claim)) {
                auditDAO.save(new AuditEntry(claim.getId(), approver.getId(),
                        ClaimStatus.SUBMITTED, ClaimStatus.SUBMITTED, note));
                return;
            }
        } else {
            if (!needsFinance(claim)) {
                throw new UnauthorizedActionException("Claims up to Rs " + FINANCE_THRESHOLD
                        + " are approved by the employee's manager, not finance");
            }
            if (!managerApproved) {
                throw new InvalidClaimStateException("Claim #" + claim.getId()
                        + " needs the manager's approval before finance can approve it");
            }
        }
        moveTo(claim, approver, ClaimStatus.APPROVED, note);
    }

    @Override
    public void reject(Claim claim, Employee approver, String reason) throws ReimbursementException {
        checkCanAct(claim, approver);
        if (reason == null || reason.isBlank()) {
            throw new ReimbursementException("Write a reason before rejecting a claim");
        }
        checkLength(reason, "Reason");
        claim.checkCanMoveTo(ClaimStatus.REJECTED);
        claim.setRejectReason(reason);
        moveTo(claim, approver, ClaimStatus.REJECTED, reason);
    }

    public void markReimbursed(Claim claim, Employee actor) throws ReimbursementException {
        if (actor.getRole() != Role.FINANCE) {
            throw new UnauthorizedActionException("Only finance can mark a claim as reimbursed");
        }
        if (claim.getEmployee().getId() == actor.getId()) {
            throw new SelfApprovalException("You cannot reimburse your own claim");
        }
        checkOrganization(claim, actor);
        moveTo(claim, actor, ClaimStatus.REIMBURSED, "Reimbursed");
    }

    public Claim findClaim(int claimId, Employee viewer) throws ReimbursementException {
        Claim claim = claimDAO.findById(claimId)
                .orElseThrow(() -> new ReimbursementException("Claim #" + claimId + " was not found"));
        checkOrganization(claim, viewer);
        return claim;
    }

    public List<Claim> findPendingFor(Employee approver) throws DataAccessException {
        List<Claim> pending = new ArrayList<>();
        for (Claim claim : claimDAO.findByStatus(ClaimStatus.SUBMITTED)) {
            if (isWaitingFor(claim, approver)) {
                pending.add(claim);
            }
        }
        return pending;
    }

    public List<Claim> findReadyToReimburse(Employee viewer) throws DataAccessException {
        List<Claim> ready = new ArrayList<>();
        if (viewer.getRole() == Role.FINANCE) {
            for (Claim claim : claimDAO.findByStatus(ClaimStatus.APPROVED)) {
                if (claim.getEmployee().isUniversity() == viewer.isUniversity()) {
                    ready.add(claim);
                }
            }
        }
        return ready;
    }

    public boolean needsFinance(Claim claim) {
        return claim.getAmount().compareTo(FINANCE_THRESHOLD) > 0;
    }

    // Ids of claims the manager has approved that still wait for finance
    public Set<Integer> findWaitingForFinance(List<Claim> claims) throws DataAccessException {
        Set<Integer> ids = new HashSet<>();
        for (Claim claim : claims) {
            if (claim.getStatus() == ClaimStatus.SUBMITTED && isManagerApproved(claim)) {
                ids.add(claim.getId());
            }
        }
        return ids;
    }

    private boolean isWaitingFor(Claim claim, Employee approver) throws DataAccessException {
        Employee owner = claim.getEmployee();
        if (owner.getId() == approver.getId() || owner.isUniversity() != approver.isUniversity()) {
            return false;
        }
        if (approver.getRole() == Role.MANAGER) {
            return isManagerOf(approver, owner) && !isManagerApproved(claim);
        }
        if (approver.getRole() == Role.FINANCE) {
            return needsFinance(claim) && isManagerApproved(claim);
        }
        return false;
    }

    private void checkCanAct(Claim claim, Employee approver) throws ReimbursementException {
        checkOrganization(claim, approver);
        Employee owner = claim.getEmployee();
        if (owner.getId() == approver.getId()) {
            throw new SelfApprovalException("You cannot approve or reject your own claim");
        }
        if (!isManagerOf(approver, owner) && approver.getRole() != Role.FINANCE) {
            throw new UnauthorizedActionException("Only " + owner.getName()
                    + "'s manager or finance can act on this claim");
        }
    }

    private void checkOrganization(Claim claim, Employee viewer) throws UnauthorizedActionException {
        if (claim.getEmployee().isUniversity() != viewer.isUniversity()) {
            throw new UnauthorizedActionException("This claim belongs to another organization");
        }
    }

    private void checkLength(String text, String field) throws ReimbursementException {
        if (text != null && text.length() > Claim.MAX_TEXT_LENGTH) {
            throw new ReimbursementException(field + " can be at most " + Claim.MAX_TEXT_LENGTH + " characters");
        }
    }

    private boolean isManagerOf(Employee approver, Employee owner) {
        return approver.getRole() == Role.MANAGER
                && owner.getManagerId() != null
                && owner.getManagerId() == approver.getId();
    }

    private boolean isManagerApproved(Claim claim) throws DataAccessException {
        List<AuditEntry> history = auditDAO.findByClaim(claim.getId());
        if (history.isEmpty()) {
            return false;
        }
        AuditEntry last = history.get(history.size() - 1);
        // A manager approval that still needs finance is logged as SUBMITTED to SUBMITTED
        return last.getFromStatus() == ClaimStatus.SUBMITTED && last.getToStatus() == ClaimStatus.SUBMITTED;
    }

    // A file the manager or finance attached is not something the manager has to check
    private boolean hasEmployeeFiles(Claim claim) throws DataAccessException {
        for (ProofDocument doc : proofDAO.findByClaim(claim.getId())) {
            if (!doc.getKind().isFromReviewer()) {
                return true;
            }
        }
        return false;
    }

    private void moveTo(Claim claim, Employee actor, ClaimStatus next, String note) throws ReimbursementException {
        ClaimStatus from = claim.getStatus();
        claim.moveTo(next);
        claimDAO.update(claim);
        auditDAO.save(new AuditEntry(claim.getId(), actor.getId(), from, next, note));
    }
}
