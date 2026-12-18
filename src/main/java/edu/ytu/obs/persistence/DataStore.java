package edu.ytu.obs.persistence;

import edu.ytu.obs.model.Classroom;
import edu.ytu.obs.model.Course;
import edu.ytu.obs.model.Enrollment;
import edu.ytu.obs.model.Section;
import edu.ytu.obs.model.Semester;
import edu.ytu.obs.model.Staff;
import edu.ytu.obs.model.Student;

import java.util.ArrayList;
import java.util.List;

// AI: Gemini (Antigravity) — reviewed by Deniz Arda Şanal, 18.12.2026 — UML stub & boilerplate generated
public class DataStore {
    private List<Course> courses;
    private List<Section> sections;
    private List<Classroom> classrooms;
    private List<Semester> semesters;
    private List<Student> students;
    private List<Staff> staffMembers;
    private List<Enrollment> enrollments;

    public DataStore() {
        this.courses = new ArrayList<>();
        this.sections = new ArrayList<>();
        this.classrooms = new ArrayList<>();
        this.semesters = new ArrayList<>();
        this.students = new ArrayList<>();
        this.staffMembers = new ArrayList<>();
        this.enrollments = new ArrayList<>();
    }

    public List<Course> getCourses() {
        return courses;
    }

    public void setCourses(List<Course> courses) {
        this.courses = courses;
    }

    public List<Section> getSections() {
        return sections;
    }

    public void setSections(List<Section> sections) {
        this.sections = sections;
    }

    public List<Classroom> getClassrooms() {
        return classrooms;
    }

    public void setClassrooms(List<Classroom> classrooms) {
        this.classrooms = classrooms;
    }

    public List<Semester> getSemesters() {
        return semesters;
    }

    public void setSemesters(List<Semester> semesters) {
        this.semesters = semesters;
    }

    public List<Student> getStudents() {
        return students;
    }

    public void setStudents(List<Student> students) {
        this.students = students;
    }

    public List<Staff> getStaffMembers() {
        return staffMembers;
    }

    public void setStaffMembers(List<Staff> staffMembers) {
        this.staffMembers = staffMembers;
    }

    public List<Enrollment> getEnrollments() {
        return enrollments;
    }

    public void setEnrollments(List<Enrollment> enrollments) {
        this.enrollments = enrollments;
    }
}
