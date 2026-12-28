package com.nexthorizon.servlet;

import com.nexthorizon.dao.LearningDao;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet(urlPatterns = {"/api/resources"})
public class ResourceServlet extends BaseServlet {
    private final LearningDao dao = new LearningDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            Long skillId = ValidationUtil.parseLongId(req.getParameter("skillId"));
            JsonUtil.writeSuccess(resp, 200, "Learning resources loaded.",
                dao.listResources(req.getParameter("search"), skillId, req.getParameter("category"), req.getParameter("difficulty")));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }
}
