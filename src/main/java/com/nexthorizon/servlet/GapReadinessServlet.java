package com.nexthorizon.servlet;

import com.nexthorizon.dao.AnalyticsDao;
import com.nexthorizon.dao.AssessmentDao;
import com.nexthorizon.dao.LearningDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.service.AnalysisService;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/analysis/*"})
public class GapReadinessServlet extends BaseServlet {
    private final AnalysisService analysisService = new AnalysisService();
    private final AnalyticsDao analyticsDao = new AnalyticsDao();
    private final AssessmentDao assessmentDao = new AssessmentDao();
    private final LearningDao learningDao = new LearningDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long userId = requireUserId(req);
            switch (path) {
                case "/gap", "/priority", "/readiness" -> {
                    Long roleId = ValidationUtil.parseLongId(req.getParameter("roleId"));
                    if (roleId == null) throw AppException.badRequest("A valid roleId query parameter is required.");
                    String basis = req.getParameter("basis");
                    String verParam = req.getParameter("version");
                    Integer ver = (verParam == null || verParam.isBlank()) ? null : Integer.parseInt(verParam);
                    JsonUtil.writeSuccess(resp, 200, "Analysis completed.",
                        analysisService.analyzeRoleForUser(userId, roleId, ver, basis));
                }
                case "/reality-check" -> {
                    Long roleId = ValidationUtil.parseLongId(req.getParameter("roleId"));
                    JsonUtil.writeSuccess(resp, 200, "Skill reality check built.",
                        analysisService.buildRealityCheck(userId, roleId));
                }
                case "/snapshots" -> {
                    Long roleId = ValidationUtil.parseLongId(req.getParameter("roleId"));
                    JsonUtil.writeSuccess(resp, 200, "Readiness snapshots loaded.",
                        analyticsDao.listSnapshots(userId, roleId));
                }
                case "/progress" -> {
                    Map<String, Object> progress = new LinkedHashMap<>();
                    progress.put("snapshots", analyticsDao.listSnapshots(userId, null));
                    progress.put("attempts", assessmentDao.listHistory(userId));
                    progress.put("roadmaps", learningDao.listRoadmaps(userId));
                    progress.put("applications", analyticsDao.getApplicationInsights(userId));
                    JsonUtil.writeSuccess(resp, 200, "Progress analytics loaded.", progress);
                }
                default -> throw AppException.notFound("Unknown analysis endpoint.");
            }
        } catch (NumberFormatException ex) {
            handleError(resp, AppException.badRequest("Invalid numeric parameter."));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            if (!"/snapshots".equals(path)) throw AppException.notFound("Unknown endpoint.");
            long userId = requireUserId(req);
            SnapshotReq body = JsonUtil.readBody(req, SnapshotReq.class);
            if (body.roleId() == null) throw AppException.badRequest("roleId is required.");
            JsonUtil.writeSuccess(resp, 201, "Readiness snapshot saved to history.",
                analysisService.saveReadinessSnapshot(userId, body.roleId(), body.basis()));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private record SnapshotReq(Long roleId, String basis) {}
}
