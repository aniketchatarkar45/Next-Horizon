package com.nexthorizon.servlet;

import com.nexthorizon.dao.EvidenceDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@WebServlet(urlPatterns = {"/api/evidence", "/api/evidence/*"})
public class EvidenceServlet extends BaseServlet {
    private static final Set<String> TYPES = Set.of("GITHUB_REPO", "PROJECT", "CERTIFICATE", "PORTFOLIO", "OTHER");
    private final EvidenceDao dao = new EvidenceDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long userId = requireUserId(req);
            JsonUtil.writeSuccess(resp, 200, "Submitted evidence loaded.", dao.listEvidenceForUser(userId));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long userId = requireUserId(req);
            EvidenceReq body = JsonUtil.readBody(req, EvidenceReq.class);
            Map<String, String> errors = validate(body, true);
            if (!errors.isEmpty()) throw AppException.validation("Fix the evidence submission fields.", errors);
            long id = dao.createEvidence(userId, body.skillId(), body.evidenceType().toUpperCase(),
                body.title().trim(), body.evidenceUrl().trim(), body.description().trim());
            JsonUtil.writeSuccess(resp, 201, "Evidence submitted for administrator review.", Map.of("evidenceId", id));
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
            if (id == null) throw AppException.badRequest("Invalid evidence ID.");
            EvidenceReq body = JsonUtil.readBody(req, EvidenceReq.class);
            Map<String, String> errors = validate(body, false);
            if (!errors.isEmpty()) throw AppException.validation("Fix the evidence fields.", errors);
            boolean ok = dao.updateEvidenceOwned(userId, id, body.title().trim(), body.evidenceType().toUpperCase(),
                body.evidenceUrl().trim(), body.description().trim());
            if (!ok) throw AppException.forbidden("Evidence record not found or access denied.");
            JsonUtil.writeSuccess(resp, 200, "Evidence updated and queued for re-review.", null);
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
            if (id == null) throw AppException.badRequest("Invalid evidence ID.");
            boolean ok = dao.deleteEvidenceOwned(userId, id);
            if (!ok) throw AppException.forbidden("Approved evidence cannot be deleted, or record was not found.");
            resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private Map<String, String> validate(EvidenceReq body, boolean requireSkill) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (requireSkill && body.skillId() == null) errors.put("skillId", "Select a skill.");
        if (!ValidationUtil.isValidEnum(body.evidenceType(), TYPES)) errors.put("evidenceType", "Choose a valid evidence type.");
        if (ValidationUtil.isBlank(body.title()) || body.title().trim().length() < 3) errors.put("title", "Title must be at least 3 characters.");
        if (!ValidationUtil.isValidHttpUrl(body.evidenceUrl())) errors.put("evidenceUrl", "Provide a valid http:// or https:// URL.");
        if (ValidationUtil.isBlank(body.description()) || body.description().trim().length() < 10) errors.put("description", "Describe your proof of learning (at least 10 characters).");
        return errors;
    }

    private record EvidenceReq(Long skillId, String evidenceType, String title, String evidenceUrl, String description) {}
}
