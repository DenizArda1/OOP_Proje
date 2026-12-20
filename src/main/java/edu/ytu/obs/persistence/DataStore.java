package edu.ytu.obs.persistence;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Staff;
import edu.ytu.obs.model.Student;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 20.12.2026 — Made all CopyOnWriteArrayList references volatile for safe cross-thread visibility on setter replacement
public class DataStore {
    private volatile CopyOnWriteArrayList<Course> courses;
    private volatile CopyOnWriteArrayList<Section> sections;
    private volatile CopyOnWriteArrayList<Classroom> classrooms;
    private volatile CopyOnWriteArrayList<Semester> semesters;
    private volatile CopyOnWriteArrayList<Student> students;
    private volatile CopyOnWriteArrayList<Staff> staffMembers;
    private volatile CopyOnWriteArrayList<Enrollment> enrollments;

    public DataStore() {
        this.courses = new CopyOnWriteArrayList<>();
        this.sections = new CopyOnWriteArrayList<>();
        this.classrooms = new CopyOnWriteArrayList<>();
        this.semesters = new CopyOnWriteArrayList<>();
        this.students = new CopyOnWriteArrayList<>();
        this.staffMembers = new CopyOnWriteArrayList<>();
        this.enrollments = new CopyOnWriteArrayList<>();
    }

    public List<Course> getCourses() {
        return courses;
    }

    public void setCourses(List<Course> courses) {
        this.courses = toThreadSafeCopy(courses, "courses");
    }

    public List<Section> getSections() {
        return sections;
    }

    public void setSections(List<Section> sections) {
        this.sections = toThreadSafeCopy(sections, "sections");
    }

    public List<Classroom> getClassrooms() {
        return classrooms;
    }

    public void setClassrooms(List<Classroom> classrooms) {
        this.classrooms = toThreadSafeCopy(classrooms, "classrooms");
    }

    public List<Semester> getSemesters() {
        return semesters;
    }

    public void setSemesters(List<Semester> semesters) {
        this.semesters = toThreadSafeCopy(semesters, "semesters");
    }

    public List<Student> getStudents() {
        return students;
    }

    public void setStudents(List<Student> students) {
        this.students = toThreadSafeCopy(students, "students");
    }

    public List<Staff> getStaffMembers() {
        return staffMembers;
    }

    public void setStaffMembers(List<Staff> staffMembers) {
        this.staffMembers = toThreadSafeCopy(staffMembers, "staffMembers");
    }

    public List<Enrollment> getEnrollments() {
        return enrollments;
    }

    public void setEnrollments(List<Enrollment> enrollments) {
        this.enrollments = toThreadSafeCopy(enrollments, "enrollments");
    }

    private static <T> CopyOnWriteArrayList<T> toThreadSafeCopy(List<T> source, String fieldName) {
        Objects.requireNonNull(source, fieldName + " cannot be null");
        for (T element : source) {
            Objects.requireNonNull(element, fieldName + " must not contain null elements");
        }
        return new CopyOnWriteArrayList<>(source);
    }
}
