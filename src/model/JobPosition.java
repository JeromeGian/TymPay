package model;

import java.math.BigDecimal;
import java.util.List;

public class JobPosition {
    private final String name;
    private final BigDecimal minimumSalary;
    private final BigDecimal maximumSalary;
    public JobPosition(String name, String min, String max) {
        this.name = name; this.minimumSalary = new BigDecimal(min); this.maximumSalary = new BigDecimal(max);
    }
    public String getName() { return name; }
    public BigDecimal getMinimumSalary() { return minimumSalary; }
    public BigDecimal getMaximumSalary() { return maximumSalary; }
    public boolean contains(BigDecimal salary) {
        return salary != null && salary.compareTo(minimumSalary) >= 0 && salary.compareTo(maximumSalary) <= 0;
    }
    public String getRangeLabel() {
        return String.format("Allowed monthly salary: ₱%,.2f - ₱%,.2f", minimumSalary, maximumSalary);
    }
    @Override public String toString() { return name; }
    public static List<JobPosition> standardPositions() {
        return List.of(
            new JobPosition("IT Helpdesk / Technical Support", "17700.00", "22500.00"),
            new JobPosition("Junior Software Developer", "27000.00", "32000.00"),
            new JobPosition("QA Automation Engineer", "35000.00", "43000.00"),
            new JobPosition("Senior Systems & Network Administrator", "52000.00", "67000.00")
        );
    }
    public static JobPosition find(String name) {
        return standardPositions().stream().filter(p -> p.name.equals(name)).findFirst().orElse(null);
    }
}
