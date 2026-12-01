package com.reimbursement.web;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import com.reimbursement.exception.ReimbursementException;
import com.reimbursement.exception.UnauthorizedActionException;
import com.reimbursement.model.Claim;
import com.reimbursement.model.ClaimStatus;
import com.reimbursement.model.Employee;
import com.reimbursement.model.ProofKind;
import com.reimbursement.service.ApprovalService;
import com.reimbursement.service.ProofService;
import com.reimbursement.service.ProofUpload;
import com.reimbursement.service.ReportService;
import com.reimbursement.util.AppContext;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

public abstract class ApprovalServlet extends HttpServlet {

    protected final ApprovalService approvalService = AppContext.getApprovalService();
    protected final ReportService reportService = AppContext.getReportService();
    protected final ProofService proofService = AppContext.getProofService();

    // Name of the template and of the URL, like "manager"
    protected abstract String page();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        show(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Employee user = AuthFilter.userOf(request);
        try {
            // Read first, so a file that is too big gives that error and not a missing claim id
            List<ProofUpload> uploads = readDocument(request, user);
            proofService.checkUploads(uploads);
            Claim claim = approvalService.findClaim(ClaimForm.parseClaimId(request.getParameter("claimId")), user);
            String action = request.getParameter("action");
            boolean proofChecked = "on".equals(request.getParameter("proofChecked"));
            String message = handle(action, claim, user, request.getParameter("note"), proofChecked);
            proofService.saveUploads(claim, uploads);
            if (!uploads.isEmpty()) {
                message += ", document attached";
            }
            Views.flash(request, message);
            response.sendRedirect(request.getContextPath() + "/" + page());
        } catch (UnauthorizedActionException e) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (ReimbursementException e) {
            request.setAttribute("error", Messages.describe(e));
            show(request, response);
        } catch (IllegalStateException | ServletException e) {
            // Thrown by Tomcat when the file is bigger than @MultipartConfig allows
            request.setAttribute("error", "The document must be 5 MB or smaller");
            show(request, response);
        }
    }

    // The optional file a manager or finance attaches to a decision or a payment
    private List<ProofUpload> readDocument(HttpServletRequest request, Employee user)
            throws IOException, ServletException {
        String type = request.getContentType();
        if (type == null || !type.startsWith("multipart/")) {
            return List.of();
        }
        Part part = request.getPart("document");
        if (part == null || part.getSize() == 0) {
            return List.of();
        }
        byte[] bytes;
        try (InputStream in = part.getInputStream()) {
            bytes = in.readAllBytes();
        }
        ProofKind kind = ProofKind.forReviewer(user.getRole(), request.getParameter("action"));
        return List.of(new ProofUpload(kind, part.getSubmittedFileName(), part.getContentType(), bytes));
    }

    protected String handle(String action, Claim claim, Employee user, String note, boolean proofChecked)
            throws ReimbursementException {
        if ("approve".equals(action)) {
            approvalService.approve(claim, user, note, proofChecked);
            if (claim.getStatus() == ClaimStatus.APPROVED) {
                return "Claim #" + claim.getId() + " approved";
            }
            return "Claim #" + claim.getId() + " approved and sent to finance";
        }
        if ("reject".equals(action)) {
            approvalService.reject(claim, user, note);
            return "Claim #" + claim.getId() + " rejected";
        }
        throw new ReimbursementException("Unknown action");
    }

    protected void addPageData(HttpServletRequest request, Employee user) throws ReimbursementException {
    }

    private void show(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Employee user = AuthFilter.userOf(request);
        List<Claim> pending = new ArrayList<>();
        try {
            pending = approvalService.findPendingFor(user);
            addPageData(request, user);
        } catch (ReimbursementException e) {
            request.setAttribute("error", Messages.describe(e));
        }
        request.setAttribute("pending", pending);
        try {
            request.setAttribute("proofs", proofService.findFor(pending));
        } catch (ReimbursementException e) {
            request.setAttribute("error", Messages.describe(e));
        }
        request.setAttribute("pendingTotal", reportService.totalOf(pending));
        request.setAttribute("financeThreshold", ApprovalService.FINANCE_THRESHOLD);
        Views.render(page(), request, response);
    }
}
