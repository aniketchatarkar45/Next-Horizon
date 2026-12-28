package com.nexthorizon.servlet;

import com.nexthorizon.dao.AnalyticsDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@WebServlet(urlPatterns = {"/api/applications", "/api/applications/*"})
public class ApplicationServlet extends BaseServlet {
    private static final Set<String> STATUSES = Set.of("APPLIED", "SHORTLISTED", "INTERVIEW", "SELECTED", "REJECTED", "WITHDRAWN");
    private final AnalyticsDao dao = new AnalyticsDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long userId = requireUserId(req);
            if ("/insights".equals(path)) {
                JsonUtil.writeSuccess(resp, 200, "Application pattern insights computed from database records.",
                    dao.getApplicationInsights(userId));
                return;
            }
            int page = ValidationUtil.clampPage(req.getParameter("page"));
            int pageSize = ValidationUtil.clampPageSize(req.getParameter("pageSize"), 10, 50);
            JsonUtil.writeSuccess(resp, 200, "Job applications retrieved.",
                dao.listApplications(userId, req.getParameter("search"), req.getParameter("status"), page, pageSize));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long userId = requireUserId(req);
            AppReq body = JsonUtil.readBody(req, AppReq.class);
            LocalDate[] dates = validate(body);
            long id = dao.createApplication(userId, body.companyName().trim(), body.jobTitle().trim(),
                ValidationUtil.trim(body.jobUrl()), ValidationUtil.trim(body.location()),
                dates[0], dates[1], body.status().toUpperCase(),
                ValidationUtil.trim(body.salaryRange()), ValidationUtil.trim(body.notes()));
            JsonUtil.writeSuccess(resp, 201, "Job application added.", Map.of("applicationId", id));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long userId = requireUserId(req);
            Long id = ValidationUtil.parseLongId(path.startsWith("/") ? path.substring(1) : path);
            if (id == null) throw AppException.badRequest("Invalid application ID.");
            AppReq body = JsonUtil.readBody(req, AppReq.class);
            LocalDate[] dates = validate(body);
            boolean ok = dao.updateApplicationOwned(userId, id, body.companyName().trim(), body.jobTitle().trim(),
                ValidationUtil.trim(body.jobUrl()), ValidationUtil.trim(body.location()),
                dates[0], dates[1], body.status().toUpperCase(),
                ValidationUtil.trim(body.salaryRange()), ValidationUtil.trim(body.notes()));
            if (!ok) throw AppException.forbidden("Application not found or access denied.");
            JsonUtil.writeSuccess(resp, 200, "Job application updated.", null);
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long userId = requireUserId(req);
            Long id = ValidationUtil.parseLongId(path.startsWith("/") ? path.substring(1) : path);
            if (id == null) throw AppException.badRequest("Invalid application ID.");
            if (!dao.deleteApplicationOwned(userId, id)) {
                throw AppException.forbidden("Application not found or access denied.");
            }
            resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private LocalDate[] validate(AppReq body) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (ValidationUtil.isBlank(body.companyName())) errors.put("companyName", "Company name is required.");
        if (ValidationUtil.isBlank(body.jobTitle())) errors.put("jobTitle", "Job title is required.");
        if (!ValidationUtil.isBlank(body.jobUrl()) && !ValidationUtil.isValidHttpUrl(body.jobUrl())) {
            errors.put("jobUrl", "Use a valid http:// or https:// URL.");
        }
        LocalDate appDate = ValidationUtil.parseIsoDate(body.applicationDate());
        LocalDate intDate = ValidationUtil.parseIsoDate(body.interviewDate());
        if (appDate == null) errors.put("applicationDate", "Provide a valid YYYY-MM-DD application date.");
        if (!ValidationUtil.isBlank(body.interviewDate()) && intDate == null) errors.put("interviewDate", "Provide a valid YYYY-MM-DD interview date.");
        if (appDate != null && intDate != null && intDate.isBefore(appDate)) errors.put("interviewDate", "Interview date cannot precede application date.");
        if (!ValidationUtil.isValidEnum(body.status(), STATUSES)) errors.put("status", "Choose a valid status.");
        if (!errors.isEmpty()) throw AppException.validation("Fix the application validation errors.", errors);
        return new LocalDate[]{appDate, intDate};
    }

    private record AppReq(String companyName, String jobTitle, String jobUrl, String location,
                          String applicationDate, String interviewDate, String status,
                          String salaryRange, String notes) {}
}
