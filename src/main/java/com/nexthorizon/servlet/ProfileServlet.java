package com.nexthorizon.servlet;

import com.nexthorizon.dao.UserDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/profile"})
public class ProfileServlet extends BaseServlet {
    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long userId = requireUserId(req);
            Map<String, Object> profile = userDao.getProfileByUserId(userId)
                .orElseThrow(() -> AppException.notFound("Profile not found."));
            JsonUtil.writeSuccess(resp, 200, "Profile loaded.", profile);
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long userId = requireUserId(req);
            ProfileReq body = JsonUtil.readBody(req, ProfileReq.class);
            Map<String, String> errors = new LinkedHashMap<>();
            if (ValidationUtil.isBlank(body.fullName()) || body.fullName().trim().length() < 2) {
                errors.put("fullName", "Full name is required (min 2 characters).");
            }
            if (!ValidationUtil.isValidPhone(body.phone())) {
                errors.put("phone", "Enter a valid contact number.");
            }
            if (!ValidationUtil.isValidGraduationYear(body.graduationYear())) {
                errors.put("graduationYear", "Graduation year must be between 1950 and 2040.");
            }
            if (!ValidationUtil.isBlank(body.avatarUrl()) && !ValidationUtil.isValidHttpUrl(body.avatarUrl())) {
                errors.put("avatarUrl", "Avatar URL must use http:// or https://.");
            }
            if (!ValidationUtil.isBlank(body.githubUrl()) && !ValidationUtil.isValidHttpUrl(body.githubUrl())) {
                errors.put("githubUrl", "GitHub URL must use http:// or https://.");
            }
            if (!ValidationUtil.isBlank(body.linkedinUrl()) && !ValidationUtil.isValidHttpUrl(body.linkedinUrl())) {
                errors.put("linkedinUrl", "LinkedIn URL must use http:// or https://.");
            }
            if (!ValidationUtil.isBlank(body.portfolioUrl()) && !ValidationUtil.isValidHttpUrl(body.portfolioUrl())) {
                errors.put("portfolioUrl", "Portfolio URL must use http:// or https://.");
            }
            if (!errors.isEmpty()) throw AppException.validation("Please fix the profile validation errors.", errors);

            Map<String, Object> fields = new HashMap<>();
            fields.put("fullName", ValidationUtil.trim(body.fullName()));
            fields.put("phone", ValidationUtil.trim(body.phone()));
            fields.put("location", ValidationUtil.trim(body.location()));
            fields.put("qualification", ValidationUtil.trim(body.qualification()));
            fields.put("collegeUniversity", ValidationUtil.trim(body.collegeUniversity()));
            fields.put("graduationYear", body.graduationYear());
            fields.put("bio", ValidationUtil.trim(body.bio()));
            fields.put("avatarUrl", ValidationUtil.trim(body.avatarUrl()));
            fields.put("githubUrl", ValidationUtil.trim(body.githubUrl()));
            fields.put("linkedinUrl", ValidationUtil.trim(body.linkedinUrl()));
            fields.put("portfolioUrl", ValidationUtil.trim(body.portfolioUrl()));
            fields.put("targetRoleId", body.targetRoleId());

            userDao.updateProfile(userId, fields);
            Map<String, Object> updated = userDao.getProfileByUserId(userId).orElseThrow();
            JsonUtil.writeSuccess(resp, 200, "Profile updated successfully.", updated);
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private record ProfileReq(String fullName, String phone, String location, String qualification,
                              String collegeUniversity, Integer graduationYear, String bio,
                              String avatarUrl, String githubUrl, String linkedinUrl,
                              String portfolioUrl, Long targetRoleId) {}
}
