package service;

import dao.PinDAO;

/**
 * Rules for setting and changing an employee's PIN.
 * The UI calls this class; this class calls PinDAO (the PIN is stored hashed in system_users).
 * Methods that can fail return an error message to show the user, or null on success.
 */
public class EmployeeService {

    // PIN rules. Change here only; the UI messages read from these constants.
    public static final int PIN_MIN_LENGTH = 4;
    public static final int PIN_MAX_LENGTH = 6;

    private final PinDAO pinDAO = new PinDAO();

    /** Returns null when the PIN is acceptable, otherwise the message to show. */
    public String validatePin(String pin, String confirmPin) {
        if (pin == null || pin.isEmpty()) {
            return "Please enter a PIN.";
        }
        if (!pin.matches("\\d{" + PIN_MIN_LENGTH + "," + PIN_MAX_LENGTH + "}")) {
            return "PIN must be " + PIN_MIN_LENGTH + " to " + PIN_MAX_LENGTH + " digits (numbers only).";
        }
        if (confirmPin == null || !pin.equals(confirmPin)) {
            return "PIN and Confirm PIN do not match.";
        }
        return null;
    }

    /** Manager resets an employee's PIN (no old PIN needed). */
    public String resetPin(int employeeId, String newPin, String confirmPin) {
        String pinError = validatePin(newPin, confirmPin);
        if (pinError != null) {
            return pinError;
        }

        boolean updated = pinDAO.updatePin(employeeId, newPin);
        return updated ? null : "The PIN could not be updated. Please try again.";
    }
}
