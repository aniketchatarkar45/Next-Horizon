package com.nexthorizon.servlet;

import com.nexthorizon.dao.AssessmentDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/assessments", "/api/assessments/*"})
public class AssessmentServlet extends BaseServlet {
    private final AssessmentDao dao = new AssessmentDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            switch (path) {
                case "", "/" -> JsonUtil.writeSuccess(resp, 200, "Assessments retrieved.", dao.listAssessments(optionalUserId(req)));
                case "/history" -> {
                    long userId = requireUserId(req);
                    JsonUtil.writeSuccess(resp, 200, "Assessment history loaded.", dao.listHistory(userId));
                }
                case "/interviews" -> {
                    Long roleId = ValidationUtil.parseLongId(req.getParameter("roleId"));
                    Long skillId = ValidationUtil.parseLongId(req.getParameter("skillId"));
                    JsonUtil.writeSuccess(resp, 200, "Interview question bank retrieved.",
                        dao.listInterviewQuestions(roleId, skillId, req.getParameter("difficulty"), req.getParameter("search")));
                }
                default -> throw AppException.notFound("Unknown assessment endpoint.");
            }
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long userId = requireUserId(req);
            if (path.matches("^/\\d+/start$")) {
                long assessmentId = Long.parseLong(path.split("/")[1]);
                JsonUtil.writeSuccess(resp, 201, "Assessment started. Correct answers are hidden until submission.",
                    dao.startAttempt(assessmentId, userId));
                return;
            }
            if (path.matches("^/attempts/\\d+/submit$")) {
                long attemptId = Long.parseLong(path.split("/")[2]);
                SubmitReq body = JsonUtil.readBody(req, SubmitReq.class);
                Map<Long, Long> answers = new HashMap<>();
                if (body.answers() != null) {
                    for (Map.Entry<String, Long> e : body.answers().entrySet()) {
                        Long qId = ValidationUtil.parseLongId(e.getKey());
                        if (qId != null && e.getValue() != null) answers.put(qId, e.getValue());
                    }
                }
                JsonUtil.writeSuccess(resp, 200, "Assessment graded and skill proficiencies updated.",
                    dao.submitAttempt(attemptId, userId, answers));
                return;
            }
            throw AppException.notFound("Unknown assessment action.");
        } catch (IllegalStateException ex) {
            switch (ex.getMessage()) {
                case "ASSESSMENT_NOT_FOUND", "ATTEMPT_NOT_FOUND" -> handleError(resp, AppException.notFound("Assessment or attempt not found."));
                case "FORBIDDEN" -> handleError(resp, AppException.forbidden("You do not own this assessment attempt."));
                case "ALREADY_SUBMITTED" -> handleError(resp, AppException.conflict("This assessment attempt has already been submitted."));
                default -> handleError(resp, ex);
            }
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private record SubmitReq(Map<String, Long> answers) {}
}
