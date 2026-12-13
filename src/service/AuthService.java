package service;

import dao.UserDAO;
import model.SystemConstants;
import model.User;

public class AuthService {

    private UserDAO userDAO = new UserDAO();

    /**
     * Returns the User if login is successful, otherwise throws an exception
     * with a message that can be shown on the login screen.
     */
    public User login(String username, String password) throws Exception {
        if (username.isEmpty() || password.isEmpty()) {
            throw new Exception("Please enter your username and password.");
        }

        User user = userDAO.findByUsername(username);
        if (user == null) {
            throw new Exception("Invalid username or password.");
        }

        if (!user.getAccountStatus().equals(SystemConstants.ACCOUNT_ACTIVE)) {
            throw new Exception("This account is inactive.");
        }

        //  timeout after 5 failed attempts
        // TODO: actual timeout duration (right now it just stays locked)
        if (user.getLoginAttempts() >= SystemConstants.MAX_LOGIN_ATTEMPTS) {
            throw new Exception("Too many failed attempts. Please try again later.");
        }

        // Employees log in with PIN, Manager and Payroll Clerk use password
        String storedHash;
        if (user.getUserRole().equals(SystemConstants.ROLE_EMPLOYEE)) {
            storedHash = user.getEmployeePinHash();
        } else {
            storedHash = user.getPasswordHash();
        }

        if (!PasswordUtil.verify(password, storedHash)) {
            userDAO.updateLoginAttempts(user.getUserId(), user.getLoginAttempts() + 1);
            throw new Exception("Invalid username or password.");
        }

        if (PasswordUtil.isLegacyHash(storedHash)) {
            userDAO.updateCredentialHash(user.getUserId(), user.getUserRole(), PasswordUtil.hash(password));
        }
        userDAO.updateLastLogin(user.getUserId());
        return user;
    }

    // TODO: logout, session timeout, change password, account recovery
}
