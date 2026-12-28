package com.nexthorizon.servlet;

import com.nexthorizon.dao.RoleSkillDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.service.AnalysisService;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/roles", "/api/roles/*"})
public class RolesServlet extends BaseServlet {
    private final RoleSkillDao dao = new RoleSkillDao();
    private final AnalysisService analysisService = new AnalysisService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo();
        try {
            if (path == null || path.equals("/") || path.isEmpty()) {
                List<Map<String, Object>> roles = dao.listRoles(
                    req.getParameter("search"),
                    req.getParameter("category"),
                    req.getParameter("level"),
                    false
                );
                JsonUtil.writeSuccess(resp, 200, "Job roles retrieved.", roles);
                return;
            }
            if (path.equals("/compare")) {
                Long leftId = ValidationUtil.parseLongId(req.getParameter("leftId"));
                Long rightId = ValidationUtil.parseLongId(req.getParameter("rightId"));
                if (leftId == null || rightId == null) throw AppException.badRequest("Valid leftId and rightId are required.");
                Map<String, Object> left = dao.getRoleDetail(leftId, null).orElseThrow(() -> AppException.notFound("First role not found."));
                Map<String, Object> right = dao.getRoleDetail(rightId, null).orElseThrow(() -> AppException.notFound("Second role not found."));
                JsonUtil.writeSuccess(resp, 200, "Role comparison ready.", Map.of("left", left, "right", right));
                return;
            }
            String[] parts = path.substring(1).split("/");
            Long roleId = ValidationUtil.parseLongId(parts[0]);
            if (roleId == null) throw AppException.badRequest("Invalid role ID.");

            if (parts.length == 2 && "diff".equals(parts[1])) {
                int fromV = Integer.parseInt(req.getParameter("from"));
                int toV = Integer.parseInt(req.getParameter("to"));
                JsonUtil.writeSuccess(resp, 200, "Version diff computed.", analysisService.diffRoleVersions(roleId, fromV, toV));
                return;
            }
            String verParam = req.getParameter("version");
            Integer version = verParam == null || verParam.isBlank() ? null : Integer.parseInt(verParam);
            Map<String, Object> detail = dao.getRoleDetail(roleId, version).orElseThrow(() -> AppException.notFound("Job role not found."));
            JsonUtil.writeSuccess(resp, 200, "Job role details retrieved.", detail);
        } catch (NumberFormatException ex) {
            handleError(resp, AppException.badRequest("Invalid numeric parameter."));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }
}
