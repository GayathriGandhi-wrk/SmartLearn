package com.student.performance.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Maps the specialization departments offered at registration (Software
 * Engineering, AI, Data Science, Cybersecurity, Cloud Computing, Networking,
 * Web Development, and the Medicine &amp; Health Sciences programmes) to the
 * subjects that make up each programme.
 *
 * A subject is identified by its code. A token such as "WEB" matches every
 * subject whose code starts with "WEB"; a full code such as "CORE107" matches
 * exactly that subject. "Computer Science" and "Information Technology" are not
 * listed here because subjects already carry those departments directly in the
 * database, so they keep working through the normal repository lookup.
 */
public final class DepartmentCatalog {

    private static final Map<String, List<String>> SPECIALIZATIONS = new LinkedHashMap<>();

    static {
        SPECIALIZATIONS.put("software engineering", List.of(
                "PROG", "CORE101", "CORE102", "CORE103", "CORE106", "CORE107",
                "CORE109", "CORE110", "CORE111", "WEB"));

        SPECIALIZATIONS.put("ai", List.of(
                "AI"));

        SPECIALIZATIONS.put("data science", List.of(
                "AI102", "AI104", "AI106", "AI107", "DBMS106", "CORE101", "CORE102"));

        SPECIALIZATIONS.put("cybersecurity", List.of(
                "CLD102", "CLD104", "CLD106", "CLD107", "CLD108", "NET105"));

        SPECIALIZATIONS.put("cloud computing", List.of(
                "CLD101", "CLD103", "CLD105", "CLD108", "OS103", "NET106"));

        SPECIALIZATIONS.put("networking", List.of(
                "NET"));

        SPECIALIZATIONS.put("web development", List.of(
                "WEB", "PROG105", "DBMS105"));

        // --- Medicine & Health Sciences ---
        SPECIALIZATIONS.put("medicine", List.of("MED"));
        SPECIALIZATIONS.put("nursing", List.of("NUR"));
        SPECIALIZATIONS.put("pharmacy", List.of("PHA"));
        SPECIALIZATIONS.put("dentistry", List.of("DEN"));
        SPECIALIZATIONS.put("physiotherapy", List.of("PHT"));
        SPECIALIZATIONS.put("nutrition", List.of("NUT"));
        SPECIALIZATIONS.put("public health", List.of("PBH"));
        SPECIALIZATIONS.put("medical laboratory science", List.of("MLS"));

        // --- Natural Sciences & Mathematics ---
        // Biology already carries its own department (BIO101-BIO105), so it is
        // resolved through the normal repository lookup rather than here.
        SPECIALIZATIONS.put("physics", List.of("PHY201", "PHY202"));
        SPECIALIZATIONS.put("chemistry", List.of("CHM"));
        SPECIALIZATIONS.put("mathematics", List.of("MTH201", "MTH202"));
        SPECIALIZATIONS.put("statistics", List.of("STA"));
        SPECIALIZATIONS.put("astronomy", List.of("AST"));
        SPECIALIZATIONS.put("geology", List.of("GEO"));
        SPECIALIZATIONS.put("environmental science", List.of("ENV"));

        // --- Business & Management ---
        SPECIALIZATIONS.put("business administration", List.of("BBA"));
        SPECIALIZATIONS.put("accounting", List.of("ACC"));
        SPECIALIZATIONS.put("finance", List.of("FIN"));
        SPECIALIZATIONS.put("marketing", List.of("MKT"));
        SPECIALIZATIONS.put("human resources", List.of("HRM"));
        SPECIALIZATIONS.put("economics", List.of("ECO"));
        SPECIALIZATIONS.put("entrepreneurship", List.of("ENT"));
        SPECIALIZATIONS.put("supply chain management", List.of("SCM"));

        // --- Social Sciences ---
        SPECIALIZATIONS.put("psychology", List.of("PSY"));
        SPECIALIZATIONS.put("sociology", List.of("SOC"));
        SPECIALIZATIONS.put("political science", List.of("POL"));
        SPECIALIZATIONS.put("anthropology", List.of("ANT"));
        SPECIALIZATIONS.put("international relations", List.of("INR"));
        SPECIALIZATIONS.put("geography", List.of("GRY"));
        SPECIALIZATIONS.put("criminology", List.of("CRM"));

        // --- Media & Communication ---
        SPECIALIZATIONS.put("journalism", List.of("JRN"));
        SPECIALIZATIONS.put("mass communication", List.of("MCM"));
        SPECIALIZATIONS.put("film production", List.of("FLM"));
        SPECIALIZATIONS.put("animation", List.of("ANM"));
        SPECIALIZATIONS.put("digital media", List.of("DGM"));
        SPECIALIZATIONS.put("public relations", List.of("PUR"));
    }

    private DepartmentCatalog() {
    }

    /**
     * @return true when the department is one of the mapped specializations.
     */
    public static boolean isSpecialization(String department) {
        return department != null && SPECIALIZATIONS.containsKey(normalize(department));
    }

    /**
     * @return the subject codes/prefixes for a specialization, or an empty list.
     */
    public static List<String> subjectTokens(String department) {
        if (department == null) {
            return List.of();
        }
        return SPECIALIZATIONS.getOrDefault(normalize(department), List.of());
    }

    /**
     * @return true when the subject code belongs to the given specialization.
     */
    public static boolean matches(String department, String subjectCode) {
        if (subjectCode == null) {
            return false;
        }
        String code = subjectCode.trim().toUpperCase(Locale.ROOT);
        return subjectTokens(department).stream().anyMatch(code::startsWith);
    }

    /**
     * @return the specialization department names, for populating dropdowns.
     */
    public static List<String> specializationDepartments() {
        return List.of(
                "AI", "Cloud Computing", "Cybersecurity", "Data Science",
                "Networking", "Software Engineering", "Web Development",
                "Dentistry", "Medical Laboratory Science", "Medicine", "Nursing",
                "Nutrition", "Pharmacy", "Physiotherapy", "Public Health",
                "Astronomy", "Chemistry", "Environmental Science", "Geology",
                "Mathematics", "Physics", "Statistics",
                "Accounting", "Business Administration", "Economics",
                "Entrepreneurship", "Finance", "Human Resources", "Marketing",
                "Supply Chain Management",
                "Anthropology", "Criminology", "Geography", "International Relations",
                "Political Science", "Psychology", "Sociology",
                "Animation", "Digital Media", "Film Production", "Journalism",
                "Mass Communication", "Public Relations");
    }

    private static String normalize(String department) {
        return department.trim().toLowerCase(Locale.ROOT);
    }
}
