package utils;

import models.User;

public class SessionManager {
    private static User currentUser;

    public static void setCurrentUser(User user) {
        currentUser = user;
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static int getCurrentUserId() {
        if (currentUser == null) {
            throw new IllegalStateException("Chưa có người dùng đăng nhập trong phiên hiện tại.");
        }
        return currentUser.getId();
    }

    public static boolean hasRole(String role) {
        return currentUser != null
            && currentUser.getRole() != null
            && currentUser.getRole().equalsIgnoreCase(role);
    }

    public static void clearSession() {
        currentUser = null;
    }
}