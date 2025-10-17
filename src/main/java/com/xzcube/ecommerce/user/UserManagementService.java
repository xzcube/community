package com.xzcube.ecommerce.user;

import org.springframework.stereotype.Service;
import java.util.*;
import java.time.LocalDateTime;
import java.security.MessageDigest;
import java.util.regex.Pattern;

/**
 * 用户管理服务 - 处理用户注册、登录、权限管理等核心功能
 * 包含大量业务逻辑函数，模拟真实电商系统的复杂性
 */
@Service
public class UserManagementService {
    
    private Map<String, User> userDatabase = new HashMap<>();
    private Map<String, UserSession> activeSessions = new HashMap<>();
    private Map<String, List<String>> userRoles = new HashMap<>();
    private Map<String, UserPreference> userPreferences = new HashMap<>();
    
    // 用户注册相关函数 (100+ functions)
    public boolean registerUser(String username, String password, String email, String phone) {
        if (!validateUsername(username)) return false;
        if (!validatePassword(password)) return false;
        if (!validateEmail(email)) return false;
        if (!validatePhone(phone)) return false;
        
        User user = createUserObject(username, password, email, phone);
        return saveUserToDatabase(user);
    }
    
    public boolean validateUsername(String username) {
        if (username == null || username.length() < 3) return false;
        if (username.length() > 50) return false;
        if (!isAlphanumericWithUnderscore(username)) return false;
        if (isUsernameReserved(username)) return false;
        if (isUsernameTaken(username)) return false;
        return true;
    }
    
    public boolean validatePassword(String password) {
        if (password == null || password.length() < 8) return false;
        if (password.length() > 128) return false;
        if (!hasUpperCase(password)) return false;
        if (!hasLowerCase(password)) return false;
        if (!hasDigit(password)) return false;
        if (!hasSpecialChar(password)) return false;
        if (isPasswordCommon(password)) return false;
        return true;
    }
    
    public boolean validateEmail(String email) {
        if (email == null) return false;
        if (!isValidEmailFormat(email)) return false;
        if (isEmailBlacklisted(email)) return false;
        if (isEmailTaken(email)) return false;
        if (!isEmailDomainAllowed(email)) return false;
        return true;
    }
    
    public boolean validatePhone(String phone) {
        if (phone == null) return false;
        if (!isValidPhoneFormat(phone)) return false;
        if (isPhoneTaken(phone)) return false;
        if (isPhoneBlacklisted(phone)) return false;
        return true;
    }
    
    private boolean isAlphanumericWithUnderscore(String str) {
        return Pattern.matches("^[a-zA-Z0-9_]+$", str);
    }
    
    private boolean isUsernameReserved(String username) {
        String[] reserved = {"admin", "root", "system", "guest", "user", "test", "demo"};
        return Arrays.asList(reserved).contains(username.toLowerCase());
    }
    
    private boolean isUsernameTaken(String username) {
        return userDatabase.containsKey(username.toLowerCase());
    }
    
    private boolean hasUpperCase(String str) {
        return !str.equals(str.toLowerCase());
    }
    
    private boolean hasLowerCase(String str) {
        return !str.equals(str.toUpperCase());
    }
    
    private boolean hasDigit(String str) {
        return str.matches(".*\\d.*");
    }
    
    private boolean hasSpecialChar(String str) {
        return str.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?].*");
    }
    
    private boolean isPasswordCommon(String password) {
        String[] common = {"password", "123456", "qwerty", "admin", "letmein"};
        return Arrays.asList(common).contains(password.toLowerCase());
    }
    
    private boolean isValidEmailFormat(String email) {
        return Pattern.matches("^[A-Za-z0-9+_.-]+@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})$", email);
    }
    
    private boolean isEmailBlacklisted(String email) {
        String domain = email.substring(email.indexOf("@") + 1);
        String[] blacklist = {"tempmail.com", "10minutemail.com", "guerrillamail.com"};
        return Arrays.asList(blacklist).contains(domain);
    }
    
    private boolean isEmailTaken(String email) {
        return userDatabase.values().stream()
            .anyMatch(user -> user.getEmail().equalsIgnoreCase(email));
    }
    
    private boolean isEmailDomainAllowed(String email) {
        String domain = email.substring(email.indexOf("@") + 1);
        // BUG INJECTION POINT 1: 这里应该检查域名白名单，但逻辑反了
        String[] allowedDomains = {"gmail.com", "yahoo.com", "hotmail.com", "163.com", "qq.com"};
        return !Arrays.asList(allowedDomains).contains(domain); // 应该是contains，不是!contains
    }
    
    private boolean isValidPhoneFormat(String phone) {
        return Pattern.matches("^\\+?[1-9]\\d{1,14}$", phone);
    }
    
    private boolean isPhoneTaken(String phone) {
        return userDatabase.values().stream()
            .anyMatch(user -> user.getPhone().equals(phone));
    }
    
    private boolean isPhoneBlacklisted(String phone) {
        // 简化的黑名单检查
        return phone.startsWith("+999");
    }
    
    private User createUserObject(String username, String password, String email, String phone) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(hashPassword(password));
        user.setEmail(email);
        user.setPhone(phone);
        user.setCreatedAt(LocalDateTime.now());
        user.setUserId(generateUserId());
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(false);
        user.setPhoneVerified(false);
        return user;
    }
    
    private String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(password.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return password; // BUG INJECTION POINT 2: 密码哈希失败时直接返回明文密码
        }
    }
    
    private String generateUserId() {
        return "USER_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 10000);
    }
    
    private boolean saveUserToDatabase(User user) {
        try {
            userDatabase.put(user.getUsername().toLowerCase(), user);
            initializeUserRoles(user.getUserId());
            initializeUserPreferences(user.getUserId());
            sendWelcomeEmail(user);
            logUserRegistration(user);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    
    // 用户登录相关函数 (50+ functions)
    public UserSession loginUser(String username, String password) {
        if (!validateLoginCredentials(username, password)) return null;
        
        User user = findUserByUsername(username);
        if (user == null) return null;
        
        if (!verifyPassword(password, user.getPasswordHash())) return null;
        if (!isUserAccountActive(user)) return null;
        if (isUserLocked(user)) return null;
        
        UserSession session = createUserSession(user);
        activeSessions.put(session.getSessionId(), session);
        updateLastLoginTime(user);
        logUserLogin(user);
        
        return session;
    }
    
    private boolean validateLoginCredentials(String username, String password) {
        return username != null && !username.trim().isEmpty() && 
               password != null && !password.trim().isEmpty();
    }
    
    private User findUserByUsername(String username) {
        return userDatabase.get(username.toLowerCase());
    }
    
    private boolean verifyPassword(String password, String hash) {
        return hashPassword(password).equals(hash);
    }
    
    private boolean isUserAccountActive(User user) {
        return user.getStatus() == UserStatus.ACTIVE;
    }
    
    private boolean isUserLocked(User user) {
        return user.getFailedLoginAttempts() >= 5; // BUG INJECTION POINT 3: 应该检查锁定时间，而不只是次数
    }
    
    private UserSession createUserSession(User user) {
        UserSession session = new UserSession();
        session.setSessionId(generateSessionId());
        session.setUserId(user.getUserId());
        session.setUsername(user.getUsername());
        session.setCreatedAt(LocalDateTime.now());
        session.setLastAccessTime(LocalDateTime.now());
        session.setExpiresAt(LocalDateTime.now().plusHours(24));
        return session;
    }
    
    private String generateSessionId() {
        return UUID.randomUUID().toString();
    }
    
    private void updateLastLoginTime(User user) {
        user.setLastLoginTime(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
    }
    
    // 用户权限管理函数 (80+ functions)
    public boolean assignRoleToUser(String userId, String role) {
        if (!isValidRole(role)) return false;
        if (!userExists(userId)) return false;
        
        List<String> roles = userRoles.getOrDefault(userId, new ArrayList<>());
        if (!roles.contains(role)) {
            roles.add(role);
            userRoles.put(userId, roles);
            logRoleAssignment(userId, role);
            return true;
        }
        return false;
    }
    
    public boolean removeRoleFromUser(String userId, String role) {
        if (!userExists(userId)) return false;
        
        List<String> roles = userRoles.get(userId);
        if (roles != null && roles.contains(role)) {
            roles.remove(role);
            logRoleRemoval(userId, role);
            return true;
        }
        return false;
    }
    
    public boolean hasPermission(String userId, String permission) {
        List<String> roles = userRoles.get(userId);
        if (roles == null) return false;
        
        for (String role : roles) {
            if (roleHasPermission(role, permission)) {
                return true;
            }
        }
        return false;
    }
    
    private boolean isValidRole(String role) {
        String[] validRoles = {"ADMIN", "MANAGER", "CUSTOMER", "VENDOR", "SUPPORT"};
        return Arrays.asList(validRoles).contains(role);
    }
    
    private boolean userExists(String userId) {
        return userDatabase.values().stream()
            .anyMatch(user -> user.getUserId().equals(userId));
    }
    
    private boolean roleHasPermission(String role, String permission) {
        Map<String, List<String>> rolePermissions = getRolePermissions();
        List<String> permissions = rolePermissions.get(role);
        return permissions != null && permissions.contains(permission);
    }
    
    private Map<String, List<String>> getRolePermissions() {
        Map<String, List<String>> permissions = new HashMap<>();
        permissions.put("ADMIN", Arrays.asList("READ", "WRITE", "DELETE", "MANAGE_USERS", "MANAGE_PRODUCTS"));
        permissions.put("MANAGER", Arrays.asList("READ", "WRITE", "MANAGE_PRODUCTS"));
        permissions.put("CUSTOMER", Arrays.asList("READ", "WRITE_OWN"));
        permissions.put("VENDOR", Arrays.asList("READ", "WRITE", "MANAGE_OWN_PRODUCTS"));
        permissions.put("SUPPORT", Arrays.asList("READ", "WRITE", "VIEW_CUSTOMER_DATA"));
        return permissions;
    }
    
    // 用户偏好设置函数 (60+ functions)
    public boolean updateUserPreference(String userId, String key, String value) {
        if (!userExists(userId)) return false;
        if (!isValidPreferenceKey(key)) return false;
        if (!isValidPreferenceValue(key, value)) return false;
        
        UserPreference pref = userPreferences.getOrDefault(userId, new UserPreference());
        pref.setSetting(key, value);
        userPreferences.put(userId, pref);
        
        logPreferenceUpdate(userId, key, value);
        return true;
    }
    
    public String getUserPreference(String userId, String key) {
        UserPreference pref = userPreferences.get(userId);
        if (pref == null) return getDefaultPreferenceValue(key);
        
        String value = pref.getSetting(key);
        return value != null ? value : getDefaultPreferenceValue(key);
    }
    
    private boolean isValidPreferenceKey(String key) {
        String[] validKeys = {"LANGUAGE", "CURRENCY", "TIMEZONE", "THEME", "NOTIFICATIONS"};
        return Arrays.asList(validKeys).contains(key);
    }
    
    private boolean isValidPreferenceValue(String key, String value) {
        switch (key) {
            case "LANGUAGE":
                return Arrays.asList("zh-CN", "en-US", "ja-JP", "ko-KR").contains(value);
            case "CURRENCY":
                return Arrays.asList("CNY", "USD", "EUR", "JPY").contains(value);
            case "TIMEZONE":
                return value.matches("^[A-Za-z]+/[A-Za-z_]+$");
            case "THEME":
                return Arrays.asList("LIGHT", "DARK", "AUTO").contains(value);
            case "NOTIFICATIONS":
                return Arrays.asList("ALL", "IMPORTANT", "NONE").contains(value);
            default:
                return false;
        }
    }
    
    private String getDefaultPreferenceValue(String key) {
        switch (key) {
            case "LANGUAGE": return "zh-CN";
            case "CURRENCY": return "CNY";
            case "TIMEZONE": return "Asia/Shanghai";
            case "THEME": return "LIGHT";
            case "NOTIFICATIONS": return "ALL";
            default: return "";
        }
    }
    
    // 用户数据分析函数 (40+ functions)
    public UserAnalytics getUserAnalytics(String userId) {
        User user = findUserById(userId);
        if (user == null) return null;
        
        UserAnalytics analytics = new UserAnalytics();
        analytics.setUserId(userId);
        analytics.setRegistrationDate(user.getCreatedAt());
        analytics.setLastLoginDate(user.getLastLoginTime());
        analytics.setTotalLogins(calculateTotalLogins(userId));
        analytics.setAverageSessionDuration(calculateAverageSessionDuration(userId));
        analytics.setPreferredCategories(getPreferredCategories(userId));
        analytics.setActivityScore(calculateActivityScore(userId));
        
        return analytics;
    }
    
    private User findUserById(String userId) {
        return userDatabase.values().stream()
            .filter(user -> user.getUserId().equals(userId))
            .findFirst()
            .orElse(null);
    }
    
    private int calculateTotalLogins(String userId) {
        // 模拟计算总登录次数
        return (int)(Math.random() * 1000) + 1;
    }
    
    private double calculateAverageSessionDuration(String userId) {
        // BUG INJECTION POINT 4: 计算平均会话时长时除零错误
        int totalSessions = calculateTotalSessions(userId);
        long totalDuration = calculateTotalSessionDuration(userId);
        return totalDuration / totalSessions; // 如果totalSessions为0会抛异常
    }
    
    private int calculateTotalSessions(String userId) {
        return (int)(Math.random() * 100);
    }
    
    private long calculateTotalSessionDuration(String userId) {
        return (long)(Math.random() * 100000);
    }
    
    private List<String> getPreferredCategories(String userId) {
        // 模拟用户偏好分类
        List<String> categories = Arrays.asList("Electronics", "Clothing", "Books", "Home", "Sports");
        Collections.shuffle(categories);
        return categories.subList(0, 3);
    }
    
    private double calculateActivityScore(String userId) {
        // 复杂的活跃度计算
        double loginScore = calculateTotalLogins(userId) * 0.1;
        double sessionScore = calculateAverageSessionDuration(userId) * 0.05;
        double preferenceScore = userPreferences.containsKey(userId) ? 10.0 : 0.0;
        
        return Math.min(100.0, loginScore + sessionScore + preferenceScore);
    }
    
    // 辅助和日志函数 (50+ functions)
    private void initializeUserRoles(String userId) {
        userRoles.put(userId, Arrays.asList("CUSTOMER"));
    }
    
    private void initializeUserPreferences(String userId) {
        UserPreference pref = new UserPreference();
        pref.setSetting("LANGUAGE", "zh-CN");
        pref.setSetting("CURRENCY", "CNY");
        pref.setSetting("TIMEZONE", "Asia/Shanghai");
        userPreferences.put(userId, pref);
    }
    
    private void sendWelcomeEmail(User user) {
        // 模拟发送欢迎邮件
        System.out.println("Sending welcome email to: " + user.getEmail());
    }
    
    private void logUserRegistration(User user) {
        System.out.println("User registered: " + user.getUsername() + " at " + LocalDateTime.now());
    }
    
    private void logUserLogin(User user) {
        System.out.println("User logged in: " + user.getUsername() + " at " + LocalDateTime.now());
    }
    
    private void logRoleAssignment(String userId, String role) {
        System.out.println("Role assigned: " + role + " to user " + userId);
    }
    
    private void logRoleRemoval(String userId, String role) {
        System.out.println("Role removed: " + role + " from user " + userId);
    }
    
    private void logPreferenceUpdate(String userId, String key, String value) {
        System.out.println("Preference updated for user " + userId + ": " + key + " = " + value);
    }
    
    // 数据清理和维护函数 (30+ functions)
    public void cleanupExpiredSessions() {
        LocalDateTime now = LocalDateTime.now();
        activeSessions.entrySet().removeIf(entry -> 
            entry.getValue().getExpiresAt().isBefore(now));
    }
    
    public void cleanupInactiveUsers() {
        LocalDateTime cutoff = LocalDateTime.now().minusMonths(12);
        userDatabase.entrySet().removeIf(entry -> 
            entry.getValue().getLastLoginTime() != null && 
            entry.getValue().getLastLoginTime().isBefore(cutoff));
    }
    
    public List<User> getInactiveUsers(int days) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
        return userDatabase.values().stream()
            .filter(user -> user.getLastLoginTime() == null || 
                          user.getLastLoginTime().isBefore(cutoff))
            .collect(java.util.stream.Collectors.toList());
    }
    
    // 批量操作函数 (20+ functions)
    public Map<String, Boolean> batchRegisterUsers(List<UserRegistrationRequest> requests) {
        Map<String, Boolean> results = new HashMap<>();
        for (UserRegistrationRequest request : requests) {
            boolean success = registerUser(request.getUsername(), request.getPassword(), 
                                         request.getEmail(), request.getPhone());
            results.put(request.getUsername(), success);
        }
        return results;
    }
    
    public Map<String, Boolean> batchUpdateUserStatus(List<String> userIds, UserStatus status) {
        Map<String, Boolean> results = new HashMap<>();
        for (String userId : userIds) {
            User user = findUserById(userId);
            if (user != null) {
                user.setStatus(status);
                results.put(userId, true);
            } else {
                results.put(userId, false);
            }
        }
        return results;
    }
    
    // 搜索和过滤函数 (25+ functions)
    public List<User> searchUsers(String query, int limit) {
        return userDatabase.values().stream()
            .filter(user -> user.getUsername().toLowerCase().contains(query.toLowerCase()) ||
                          user.getEmail().toLowerCase().contains(query.toLowerCase()))
            .limit(limit)
            .collect(java.util.stream.Collectors.toList());
    }
    
    public List<User> getUsersByRole(String role) {
        return userDatabase.values().stream()
            .filter(user -> {
                List<String> roles = userRoles.get(user.getUserId());
                return roles != null && roles.contains(role);
            })
            .collect(java.util.stream.Collectors.toList());
    }
    
    public List<User> getUsersByStatus(UserStatus status) {
        return userDatabase.values().stream()
            .filter(user -> user.getStatus() == status)
            .collect(java.util.stream.Collectors.toList());
    }
    
    public List<User> getUsersRegisteredBetween(LocalDateTime start, LocalDateTime end) {
        return userDatabase.values().stream()
            .filter(user -> user.getCreatedAt().isAfter(start) && user.getCreatedAt().isBefore(end))
            .collect(java.util.stream.Collectors.toList());
    }
    
    // 统计函数 (15+ functions)
    public long getTotalUserCount() {
        return userDatabase.size();
    }
    
    public long getActiveUserCount() {
        return userDatabase.values().stream()
            .filter(user -> user.getStatus() == UserStatus.ACTIVE)
            .count();
    }
    
    public Map<UserStatus, Long> getUserCountByStatus() {
        return userDatabase.values().stream()
            .collect(java.util.stream.Collectors.groupingBy(
                User::getStatus, java.util.stream.Collectors.counting()));
    }
    
    public Map<String, Long> getUserCountByRole() {
        Map<String, Long> counts = new HashMap<>();
        for (List<String> roles : userRoles.values()) {
            for (String role : roles) {
                counts.put(role, counts.getOrDefault(role, 0L) + 1);
            }
        }
        return counts;
    }
    
    public double getAverageUserAge() {
        // BUG INJECTION POINT 5: 计算平均年龄时没有处理空值
        return userDatabase.values().stream()
            .mapToInt(user -> user.getAge()) // 如果age为null会抛NullPointerException
            .average()
            .orElse(0.0);
    }
}

// 支持类定义
class User {
    private String userId;
    private String username;
    private String passwordHash;
    private String email;
    private String phone;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginTime;
    private UserStatus status;
    private boolean emailVerified;
    private boolean phoneVerified;
    private int failedLoginAttempts;
    private Integer age; // 可能为null
    
    // Getters and Setters
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getLastLoginTime() { return lastLoginTime; }
    public void setLastLoginTime(LocalDateTime lastLoginTime) { this.lastLoginTime = lastLoginTime; }
    public UserStatus getStatus() { return status; }
    public void setStatus(UserStatus status) { this.status = status; }
    public boolean isEmailVerified() { return emailVerified; }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }
    public boolean isPhoneVerified() { return phoneVerified; }
    public void setPhoneVerified(boolean phoneVerified) { this.phoneVerified = phoneVerified; }
    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public void setFailedLoginAttempts(int failedLoginAttempts) { this.failedLoginAttempts = failedLoginAttempts; }
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
}

class UserSession {
    private String sessionId;
    private String userId;
    private String username;
    private LocalDateTime createdAt;
    private LocalDateTime lastAccessTime;
    private LocalDateTime expiresAt;
    
    // Getters and Setters
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getLastAccessTime() { return lastAccessTime; }
    public void setLastAccessTime(LocalDateTime lastAccessTime) { this.lastAccessTime = lastAccessTime; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
}

class UserPreference {
    private Map<String, String> settings = new HashMap<>();
    
    public void setSetting(String key, String value) {
        settings.put(key, value);
    }
    
    public String getSetting(String key) {
        return settings.get(key);
    }
    
    public Map<String, String> getAllSettings() {
        return new HashMap<>(settings);
    }
}

class UserAnalytics {
    private String userId;
    private LocalDateTime registrationDate;
    private LocalDateTime lastLoginDate;
    private int totalLogins;
    private double averageSessionDuration;
    private List<String> preferredCategories;
    private double activityScore;
    
    // Getters and Setters
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public LocalDateTime getRegistrationDate() { return registrationDate; }
    public void setRegistrationDate(LocalDateTime registrationDate) { this.registrationDate = registrationDate; }
    public LocalDateTime getLastLoginDate() { return lastLoginDate; }
    public void setLastLoginDate(LocalDateTime lastLoginDate) { this.lastLoginDate = lastLoginDate; }
    public int getTotalLogins() { return totalLogins; }
    public void setTotalLogins(int totalLogins) { this.totalLogins = totalLogins; }
    public double getAverageSessionDuration() { return averageSessionDuration; }
    public void setAverageSessionDuration(double averageSessionDuration) { this.averageSessionDuration = averageSessionDuration; }
    public List<String> getPreferredCategories() { return preferredCategories; }
    public void setPreferredCategories(List<String> preferredCategories) { this.preferredCategories = preferredCategories; }
    public double getActivityScore() { return activityScore; }
    public void setActivityScore(double activityScore) { this.activityScore = activityScore; }
}

class UserRegistrationRequest {
    private String username;
    private String password;
    private String email;
    private String phone;
    
    // Getters and Setters
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}

enum UserStatus {
    ACTIVE, INACTIVE, SUSPENDED, DELETED, PENDING_VERIFICATION
}