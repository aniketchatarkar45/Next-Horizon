package com.nexthorizon.servlet;

import com.nexthorizon.dao.LearningDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.service.RoadmapService;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

@WebServlet(urlPatterns = {"/api/roadmaps", "/api/roadmaps/*"})
public class RoadmapServlet extends BaseServlet {
    private static final Set<String> PRIORITIES = Set.of("HIGH", "MEDIUM", "LOW");
    private static final Set<String> STATUSES = Set.of("NOT_STARTED", "IN_PROGRESS", "COMPLETED");

    private final LearningDao learningDao = new LearningDao();
    private final RoadmapService roadmapService = new RoadmapService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long userId = requireUserId(req);
            JsonUtil.writeSuccess(resp, 200, "Learning roadmaps loaded.", learningDao.listRoadmaps(userId));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long userId = requireUserId(req);
            if ("/generate".equals(path)) {
                GenReq body = JsonUtil.readBody(req, GenReq.class);
                if (body.roleId() == null) throw AppException.badRequest("roleId is required.");
                long id = roadmapService.generateRoadmapForRole(userId, body.roleId(), body.title());
                JsonUtil.writeSuccess(resp, 201, "Personalized learning roadmap generated.",
                    Map.of("roadmapId", id, "roadmaps", learningDao.listRoadmaps(userId)));
                return;
            }
            if (path.matches("^/\\d+/reorder$")) {
                long roadmapId = Long.parseLong(path.split("/")[1]);
                ReorderReq body = JsonUtil.readBody(req, ReorderReq.class);
                if (body.taskIds() == null || body.taskIds().isEmpty()) {
                    throw AppException.badRequest("taskIds list is required.");
                }
                boolean ok = learningDao.reorderTasksOwned(userId, roadmapId, body.taskIds());
                if (!ok) throw AppException.forbidden("Roadmap not found or access denied.");
                JsonUtil.writeSuccess(resp, 200, "Task order saved.", learningDao.listRoadmaps(userId));
                return;
            }
            throw AppException.notFound("Unknown roadmap endpoint.");
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long userId = requireUserId(req);
            if (!path.matches("^/tasks/\\d+$")) throw AppException.notFound("Unknown task endpoint.");
            long taskId = Long.parseLong(path.split("/")[2]);
            TaskUpdateReq body = JsonUtil.readBody(req, TaskUpdateReq.class);
            if (ValidationUtil.isBlank(body.title())) throw AppException.validation("Task title is required.", Map.of("title", "Enter a title."));
            if (!ValidationUtil.isValidEnum(body.priority(), PRIORITIES)) throw AppException.badRequest("Invalid priority.");
            if (!ValidationUtil.isValidEnum(body.status(), STATUSES)) throw AppException.badRequest("Invalid task status.");
            boolean ok = learningDao.updateTaskOwned(
                userId, taskId, body.title().trim(), ValidationUtil.trim(body.description()),
                body.priority().toUpperCase(), body.status().toUpperCase(),
                body.progressPercent() == null ? 0.0 : body.progressPercent(),
                body.sortOrder() == null ? 1 : body.sortOrder()
            );
            if (!ok) throw AppException.forbidden("Task not found or access denied.");
            JsonUtil.writeSuccess(resp, 200, "Roadmap task updated.", learningDao.listRoadmaps(userId));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private record GenReq(Long roleId, String title) {}
    private record ReorderReq(List<Long> taskIds) {}
    private record TaskUpdateReq(String title, String description, String priority, String status, Double progressPercent, Integer sortOrder) {}
}
