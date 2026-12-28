package com.nexthorizon.servlet;

import com.nexthorizon.dao.AnalyticsDao;
import com.nexthorizon.dao.RoleSkillDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.JdExtractorUtil;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/jd", "/api/jd/*"})
public class JdExtractorServlet extends BaseServlet {
    private final RoleSkillDao roleSkillDao = new RoleSkillDao();
    private final AnalyticsDao analyticsDao = new AnalyticsDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long userId = requireUserId(req);
            JsonUtil.writeSuccess(resp, 200, "Saved job description analyses loaded.", analyticsDao.listJdAnalyses(userId));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long userId = requireUserId(req);
            if ("/extract".equals(path)) {
                ExtractReq body = JsonUtil.readBody(req, ExtractReq.class);
                if (ValidationUtil.isBlank(body.rawText()) || body.rawText().trim().length() < 20) {
                    throw AppException.validation("Provide a job description of at least 20 characters.",
                        Map.of("rawText", "Paste at least 20 characters of job description text."));
                }
                JdExtractorUtil.ExtractionResult res = JdExtractorUtil.extract(body.rawText(), roleSkillDao.loadSkillDictionary());
                JsonUtil.writeSuccess(resp, 200, "Rule-based keyword extraction complete.", res);
                return;
            }
            if ("/save".equals(path)) {
                SaveReq body = JsonUtil.readBody(req, SaveReq.class);
                if (ValidationUtil.isBlank(body.jobTitle()) || ValidationUtil.isBlank(body.rawText())) {
                    throw AppException.validation("Job title and description are required.",
                        Map.of("jobTitle", "Enter the job title."));
                }
                JdExtractorUtil.ExtractionResult res = JdExtractorUtil.extract(body.rawText(), roleSkillDao.loadSkillDictionary());
                long id = analyticsDao.saveJdAnalysis(
                    userId,
                    body.jobTitle().trim(),
                    ValidationUtil.trim(body.companyName()),
                    body.rawText().trim(),
                    JsonUtil.gson().toJson(res.matchedSkills()),
                    JsonUtil.gson().toJson(res.unrecognizedKeywords()),
                    res.matchedSkills().size()
                );
                JsonUtil.writeSuccess(resp, 201, "Job description analysis saved.", Map.of("analysisId", id, "result", res));
                return;
            }
            throw AppException.notFound("Unknown JD endpoint.");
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
            if (id == null) throw AppException.badRequest("Invalid analysis ID.");
            if (!analyticsDao.deleteJdAnalysisOwned(userId, id)) {
                throw AppException.forbidden("Analysis not found or access denied.");
            }
            resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private record ExtractReq(String rawText) {}
    private record SaveReq(String jobTitle, String companyName, String rawText) {}
}
