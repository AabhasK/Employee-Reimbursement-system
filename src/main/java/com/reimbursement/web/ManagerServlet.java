package com.reimbursement.web;

import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;

@WebServlet("/manager")
@MultipartConfig(maxFileSize = 10 * 1024 * 1024, maxRequestSize = 25 * 1024 * 1024)
public class ManagerServlet extends ApprovalServlet {

    @Override
    protected String page() {
        return "manager";
    }
}
