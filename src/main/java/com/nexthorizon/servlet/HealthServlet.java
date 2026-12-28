package com.nexthorizon.servlet;

import com.nexthorizon.config.DatabaseConnectionPool;
import com.nexthorizon.util.JsonUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/health"})
public class HealthServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM DUAL");
             ResultSet rs = ps.executeQuery()) {
            boolean ok = rs.next();
            JsonUtil.writeSuccess(resp, 200, "Service healthy.",
                Map.of("status", ok ? "UP" : "DEGRADED", "database", "Oracle AI Database 26ai Free", "runtime", "Apache Tomcat 9"));
        } catch (Exception ex) {
            JsonUtil.writeError(resp, 503, "Database connectivity unavailable. Verify external db.properties.", null);
        }
    }
}
