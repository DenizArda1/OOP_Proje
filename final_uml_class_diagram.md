# BLM2012 Proje — Final UML Sınıf Diyagramı (Kod Tabanı ile %100 Uyumlu)

> [!NOTE]
> Bu diyagram projenin son kaynak koduyla (`edu.ytu.obs` altındaki tüm **50** üst seviye sınıf, arayüz, enum ve `record` tipi) birebir örtüşecek şekilde üretilmiştir. İlk tasarım referansı olan [uml_class_diagram.md](file:///Users/denizardasanal/OOP_Project/uml_class_diagram.md) (`UML v0`) korunmuştur ve değiştirilmemiştir.
>
> * **Bölüm 1:** Tüm katmanları tek şemada gösteren **Bütünleşik Final UML Sınıf Diyagramı** (`design_<grupNo>.pdf` veya geniş sayfa çıktısı için).
> * **Bölüm 2:** `report_<grupNo>.pdf` içinde A4 sayfalarına okunaklı boyutta yerleştirebilmeniz için **3 Katmanlı Alt Diyagram** (*Model & Kurallar*, *Servis & Kalıcılık*, *JavaFX GUI*).
> * **Bölüm 3:** `UML v0` ile `Final UML` arasındaki mimari farkların kontrol tablosu (`Design Notebook` yazımında kendi cümlelerinizle referans almanız için).

---

## 1. Bütünleşik Final UML Sınıf Diyagramı (Tam Sistem)

```mermaid
classDiagram
    direction TB

    %% ==================== MODEL PACKAGE ====================
    class User {
        <<abstract>>
        #String id
        #String name
        #String surname
        #String password
        +getId() String
        +setId(String id) void
        +getName() String
        +setName(String name) void
        +getSurname() String
        +setSurname(String surname) void
        +getPassword() String
        +setPassword(String password) void
    }

    class Staff {
        -String title
        +getTitle() String
        +setTitle(String title) void
    }

    class Student {
        +int MIN_YEAR
        +int MAX_YEAR
        -int year
        -Transcript transcript
        -List~Enrollment~ currentEnrollments
        +getStudentId() String
        +getYear() int
        +setYear(int year) void
        +getTranscript() Transcript
        +setTranscript(Transcript t) void
        +getCompletedCourses() Map~Course,LetterGrade~
        +hasPassedCourse(Course course) boolean
        +getCurrentEnrollments() List~Enrollment~
        +setCurrentEnrollments(List~Enrollment~ list) void
        +getCurrentTotalCredits() int
        +getCurrentTotalCredits(Semester semester) int
    }

    class Enrollment {
        -String enrollmentId
        -Student student
        -Section section
        -LocalDateTime dateOfEnrollment
        -EnrollmentStatus status
        +getEnrollmentId() String
        +getStudent() Student
        +getSection() Section
        +getDateOfEnrollment() LocalDateTime
        +getStatus() EnrollmentStatus
        +setStatus(EnrollmentStatus status) void
    }

    class EnrollmentStatus {
        <<enumeration>>
        ACTIVE
        DROPPED
        WAITLISTED
    }

    class Transcript {
        -GpaCalculator GPA_CALCULATOR
        -CopyOnWriteArrayList~TranscriptEntry~ entries
        +getEntries() List~TranscriptEntry~
        +setEntries(List~TranscriptEntry~ entries) void
        +addCourseGrade(Course c, LetterGrade g) void
        +getLatestGradesByCourse() Map~Course,LetterGrade~
        +computeGpa() double
        +computeTotalCredits() int
    }

    class TranscriptEntry {
        -Course course
        -LetterGrade grade
        +getCourse() Course
        +getGrade() LetterGrade
    }

    class LetterGrade {
        <<enumeration>>
        AA
        BA
        BB
        CB
        CC
        DC
        DD
        FD
        FF
        -double coefficient
        +getCoefficient() double
        +isPassing() boolean
    }

    class Semester {
        -String name
        -LocalDate registrationStart
        -LocalDate registrationEnd
        +getName() String
        +setName(String name) void
        +getRegistrationStart() LocalDate
        +setRegistrationStart(LocalDate start) void
        +getRegistrationEnd() LocalDate
        +setRegistrationEnd(LocalDate end) void
        +isRegistrationOpen() boolean
    }

    class Course {
        +int MAX_CREDITS
        -String courseCode
        -String title
        -int credits
        -int targetYear
        -List~Course~ prerequisites
        +getCourseCode() String
        +getTitle() String
        +getCredits() int
        +getTargetYear() int
        +getPrerequisites() List~Course~
        +addPrerequisite(Course prerequisite) void
        +removePrerequisite(Course prerequisite) void
    }

    class Section {
        -String sectionId
        -Course course
        -Semester semester
        -String instructorName
        -int quota
        -int enrolledCount
        -List~TimeSlot~ timeSlots
        -Classroom classroom
        -ReentrantLock lock
        +getSectionId() String
        +getCourse() Course
        +getSemester() Semester
        +getInstructorName() String
        +getQuota() int
        +getEnrolledCount() int
        +setEnrolledCount(int count) void
        +getTimeSlots() List~TimeSlot~
        +addTimeSlot(TimeSlot slot) void
        +getClassroom() Classroom
        +setClassroom(Classroom room) void
        +getOccupancy() Section_Occupancy
        +getLock() ReentrantLock
        +isFull() boolean
    }

    class Section_Occupancy {
        <<record>>
        -int enrolledCount
        -int quota
        +enrolledCount() int
        +quota() int
    }

    class TimeSlot {
        +LocalTime EARLIEST_START
        +LocalTime LATEST_END
        -DayOfWeek day
        -LocalTime startHour
        -LocalTime endHour
        +getDay() DayOfWeek
        +getStartHour() LocalTime
        +getEndHour() LocalTime
        +overlapsWith(TimeSlot other) boolean
        +parse(String text) TimeSlot
    }

    class DayOfWeek {
        <<enumeration>>
        MON
        TUE
        WED
        THU
        FRI
    }

    class Classroom {
        -String roomId
        -int capacity
        -String building
        +getRoomId() String
        +getCapacity() int
        +setCapacity(int capacity) void
        +getBuilding() String
    }

    class Keys {
        +clean(String value) String
        +fold(String value) String
        +same(String a, String b) boolean
    }

    %% ==================== RULE & EXCEPTION PACKAGES ====================
    class EnrollmentRule {
        <<interface>>
        +validate(Student student, Section section) void
    }

    class PrerequisiteCourseRule {
        +validate(Student student, Section section) void
    }

    class CreditLimitRule {
        +int DEFAULT_MAX_CREDITS
        -int maxCredits
        +getMaxCredits() int
        +validate(Student student, Section section) void
    }

    class YearRule {
        +double UPPER_YEAR_MIN_GPA
        +validate(Student student, Section section) void
    }

    class RegistrationPeriodRule {
        +validate(Student student, Section section) void
    }

    class RuntimeException {
        <<JavaSE>>
    }

    class EnrollmentException {
        +EnrollmentException(String message)
    }

    class QuotaExceededException {
        +QuotaExceededException(String message)
    }

    class SectionNotFoundException {
        +SectionNotFoundException(String message)
    }

    %% ==================== PERSISTENCE PACKAGE ====================
    class DataStore {
        -CopyOnWriteArrayList~Course~ courses
        -CopyOnWriteArrayList~Section~ sections
        -CopyOnWriteArrayList~Classroom~ classrooms
        -CopyOnWriteArrayList~Semester~ semesters
        -CopyOnWriteArrayList~Student~ students
        -CopyOnWriteArrayList~Staff~ staffMembers
        -CopyOnWriteArrayList~Enrollment~ enrollments
        +getCourses() List~Course~
        +getSections() List~Section~
        +getClassrooms() List~Classroom~
        +getSemesters() List~Semester~
        +getStudents() List~Student~
        +getStaffMembers() List~Staff~
        +getEnrollments() List~Enrollment~
    }

    class FilePersistenceManager {
        -FilePersistenceManager INSTANCE
        +Path DEFAULT_DIR
        +Duration AUTO_SAVE_INTERVAL
        -ReadWriteLock rwLock
        -ReentrantLock saveLock
        -ScheduledExecutorService autoSave
        +getInstance() FilePersistenceManager
        +getRwLock() ReadWriteLock
        +saveAll(DataStore store) void
        +loadAll(DataStore store) LoadResult
        +lockDataFolder() boolean
        +startAutoSave(DataStore store, Consumer onFailure) void
        +stopAutoSave() void
    }

    class LoadResult {
        <<record>>
        -int rejectedRows
        -boolean initialDataCreated
        -boolean defaultAdminAdded
    }

    class DataFiles {
        ~render(DataStore store) Map~String,String~
        ~load(DataStore store, Map~String,String~ files) List~DataFiles_Rejected~
    }

    class DataFiles_Rejected {
        <<record>>
        -String file
        -int lineNumber
        -String reason
        -String raw
    }

    class Csv {
        ~line(List~String~ fields) String
        ~parse(String content) List~Csv_Row~
    }

    class Csv_Row {
        <<record>>
        -int lineNumber
        -List~String~ fields
        -String raw
    }

    class InitialData {
        ~fill(DataStore store, LocalDate today) void
        ~addAdmin(DataStore store) void
    }

    %% ==================== SERVICE PACKAGE ====================
    class SectionManager {
        -DataStore dataStore
        -TimetableConflictChecker conflictChecker
        -ReentrantLock MANAGER_LOCK
        +createSection(String id, Course c, Semester sem, String instr, int quota) Section
        +createCourse(String code, String title, int credits, int year) Course
        +createSemester(String name) Semester
        +createClassroom(String roomId, int cap, String building) Classroom
        +updateSection(Section sec) List~Student~
        +deleteSection(String sectionId) List~Enrollment~
        +assignClassroom(Section sec, Classroom room) void
        +unassignClassroom(Section sec) void
        +changeClassroomCapacity(Classroom room, int cap) void
        +updateCourse(Course c, String title, int credits, int year) List~Student~
        +addPrerequisite(Course c, Course prereq) void
        +removePrerequisite(Course c, Course prereq) void
        +setRegistrationPeriod(Semester sem, LocalDate start, LocalDate end) void
    }

    class EnrollmentManager {
        -DataStore dataStore
        -PrerequisiteChecker prerequisiteChecker
        -TimetableConflictChecker conflictChecker
        +enroll(Student student, Section section) Enrollment
        +enrollUnsynchronized(Student student, Section section) Enrollment
        +drop(Student student, Section section) void
    }

    class PrerequisiteChecker {
        -List~EnrollmentRule~ rules
        +getRules() List~EnrollmentRule~
        +checkEligibility(Student student, Section section) void
        +isEligible(Student student, Section section) boolean
    }

    class TimetableConflictChecker {
        +findStudentConflicts(Student student, Section candidate) List~Section~
        +findClassroomConflicts(Section candidate, List~Section~ allSections) List~Section~
    }

    class GpaCalculator {
        +calculateGpa(Transcript transcript) double
        +calculateTotalCredits(Transcript transcript) int
    }

    class PasswordHasher {
        +hash(String password) String
        +matches(String password, String stored) boolean
    }

    class ReportGenerator {
        +long DEFAULT_DELAY_MILLIS
        -DataStore dataStore
        -TimetableConflictChecker conflictChecker
        -ExecutorService worker
        -ReentrantLock queueLock
        -CompletableFuture~Report~ running
        -CompletableFuture~Report~ waiting
        +generateReportAsync() CompletableFuture~Report~
    }

    class Report {
        <<record>>
        -List~SemesterReport~ semesters
        +toText() String
    }

    class SemesterReport {
        <<record>>
        -String semesterName
        -List~SectionOccupancy~ sections
        -List~ClassroomOccupancy~ classrooms
        -List~InstructorLoad~ instructors
        -List~ClassroomConflict~ conflicts
        +toText() String
    }

    class SectionOccupancy {
        <<record>>
        -String sectionId
        -String courseCode
        -int enrolled
        -int quota
        +rate() double
    }

    class ClassroomOccupancy {
        <<record>>
        -String roomId
        -String building
        -int usedMinutes
        -int availableMinutes
        +rate() double
    }

    class InstructorLoad {
        <<record>>
        -String instructorName
        -int sectionCount
        -int studentCount
        -int teachingMinutes
    }

    class ClassroomConflict {
        <<record>>
        -String roomId
        -String building
        -String sectionIdA
        -String sectionIdB
    }

    %% ==================== GUI & LAUNCHER PACKAGES ====================
    class Launcher {
        +main(String args) void
    }

    class ObsApp {
        -DataStore store
        -FilePersistenceManager files
        -SectionManager sectionManager
        -EnrollmentManager enrollmentManager
        -ReportGenerator reportGenerator
        +start(Stage stage) void
        +main(String args) void
    }

    class LoginView {
        +LoginView(DataStore store, Consumer onStudent, Consumer onStaff)
    }

    class AdminView {
        -DataStore store
        -SectionManager manager
        -ReportGenerator reportGenerator
    }

    class StudentPortalView {
        -CourseSearchView courseSearchView
        -MyTimetableView myTimetableView
        -SimulationView simulationView
        +getCourseSearchView() CourseSearchView
        +getMyTimetableView() MyTimetableView
        +getSimulationView() SimulationView
    }

    class CourseSearchView {
        -Student student
        -DataStore dataStore
        -EnrollmentManager enrollmentManager
        +refreshView() void
        ~matchesSectionFilter(Section sec, Semester sem, String code, String instr, String day) boolean
    }

    class MyTimetableView {
        -Student student
        -DataStore dataStore
        -TimetableConflictChecker conflictChecker
        +refreshTimetable() void
        ~filterActiveSectionsBySemester(Student s, Semester sem) List~Section~
        ~hasCellConflict(List~Section~ sections, TimeSlot window) boolean
    }

    class SimulationView {
        ~int TOTAL_STUDENTS
        +SimulationView()
        ~runSimulationBatch(boolean sync, BiConsumer onStep) SimulationResult
    }

    %% ==================== RELATIONSHIPS ====================
    User <|-- Student
    User <|-- Staff

    Student *-- Transcript : owns
    Transcript *-- "*" TranscriptEntry : contains
    Transcript --> GpaCalculator : delegates
    TranscriptEntry --> Course
    TranscriptEntry --> LetterGrade

    Student "1" --> "*" Enrollment : currentEnrollments
    Enrollment --> Section
    Enrollment --> EnrollmentStatus

    Course --> "*" Course : prerequisites
    Section --> Course : of
    Section --> Semester : offeredIn
    Section *-- "*" TimeSlot : schedule
    Section ..> Section_Occupancy : snapshots
    TimeSlot --> DayOfWeek
    Section o-- "0..1" Classroom : assignedTo

    EnrollmentRule <|.. PrerequisiteCourseRule
    EnrollmentRule <|.. CreditLimitRule
    EnrollmentRule <|.. YearRule
    EnrollmentRule <|.. RegistrationPeriodRule
    RegistrationPeriodRule ..> Semester : checks
    YearRule ..> Course : checks targetYear
    PrerequisiteCourseRule ..> EnrollmentException : throws
    CreditLimitRule ..> EnrollmentException : throws
    YearRule ..> EnrollmentException : throws
    RegistrationPeriodRule ..> EnrollmentException : throws

    RuntimeException <|-- EnrollmentException
    EnrollmentException <|-- QuotaExceededException
    EnrollmentException <|-- SectionNotFoundException

    PrerequisiteChecker o-- "*" EnrollmentRule : evaluates

    DataStore o-- "*" Course
    DataStore o-- "*" Section
    DataStore o-- "*" Classroom
    DataStore o-- "*" Semester
    DataStore o-- "*" Student
    DataStore o-- "*" Staff
    DataStore o-- "*" Enrollment

    FilePersistenceManager --> DataStore : reads/writes
    FilePersistenceManager ..> LoadResult : returns
    FilePersistenceManager ..> DataFiles : uses
    FilePersistenceManager ..> InitialData : seeds
    DataFiles ..> Csv : parses/formats
    DataFiles ..> DataFiles_Rejected : reports
    Csv ..> Csv_Row : produces
    InitialData ..> PasswordHasher : hashes

    SectionManager --> DataStore
    SectionManager --> TimetableConflictChecker
    SectionManager ..> FilePersistenceManager : readLock/writeLock

    EnrollmentManager --> DataStore
    EnrollmentManager --> PrerequisiteChecker
    EnrollmentManager --> TimetableConflictChecker
    EnrollmentManager ..> FilePersistenceManager : readLock
    EnrollmentManager ..> Enrollment : creates
    EnrollmentManager ..> QuotaExceededException : throws
    EnrollmentManager ..> SectionNotFoundException : throws

    GpaCalculator ..> Transcript : computes

    ReportGenerator --> DataStore : snapshots
    ReportGenerator --> TimetableConflictChecker
    ReportGenerator ..> FilePersistenceManager : writeLock
    ReportGenerator ..> Report : produces
    Report *-- "*" SemesterReport
    SemesterReport *-- "*" SectionOccupancy
    SemesterReport *-- "*" ClassroomOccupancy
    SemesterReport *-- "*" InstructorLoad
    SemesterReport *-- "*" ClassroomConflict

    Launcher ..> ObsApp : launches
    ObsApp --> DataStore
    ObsApp --> FilePersistenceManager
    ObsApp --> SectionManager
    ObsApp --> EnrollmentManager
    ObsApp --> ReportGenerator
    ObsApp ..> LoginView : displays
    ObsApp ..> AdminView : displays
    ObsApp ..> StudentPortalView : displays

    LoginView ..> DataStore : authenticates
    LoginView ..> PasswordHasher : verifies
    AdminView --> DataStore
    AdminView --> SectionManager
    AdminView --> ReportGenerator

    StudentPortalView *-- CourseSearchView
    StudentPortalView *-- MyTimetableView
    StudentPortalView *-- SimulationView

    CourseSearchView --> Student
    CourseSearchView --> DataStore
    CourseSearchView --> EnrollmentManager
    CourseSearchView ..> Keys : folds search
    MyTimetableView --> Student
    MyTimetableView --> DataStore
    MyTimetableView --> TimetableConflictChecker
    SimulationView ..> EnrollmentManager : runs 200 threads
```

---

## 2. Rapor (`report_<grupNo>.pdf`) İçin Okunaklı Modüler Alt Diyagramlar

> [!TIP]
> 50 sınıflık tek bir görsel A4 sayfasında küçük kalırsa, raporunuzda mimariyi aşağıdaki 3 alt diyagram halinde arka arkaya koyabilirsiniz. Üçü birleştiğinde kod tabanının tamamını eksiksiz kapsar.

### 2A. Domain Model, Kayıt Kuralları ve Özel İstisnalar (`model`, `rule`, `exception`)

```mermaid
classDiagram
    direction TB

    class User {
        <<abstract>>
        #String id
        #String name
        #String surname
        #String password
        +getId() String
        +getName() String
        +getSurname() String
        +getPassword() String
    }

    class Staff {
        -String title
        +getTitle() String
        +setTitle(String title) void
    }

    class Student {
        +int MIN_YEAR
        +int MAX_YEAR
        -int year
        -Transcript transcript
        -List~Enrollment~ currentEnrollments
        +getStudentId() String
        +getYear() int
        +setYear(int year) void
        +getTranscript() Transcript
        +getCompletedCourses() Map~Course,LetterGrade~
        +hasPassedCourse(Course course) boolean
        +getCurrentEnrollments() List~Enrollment~
        +getCurrentTotalCredits() int
        +getCurrentTotalCredits(Semester semester) int
    }

    class Transcript {
        -GpaCalculator GPA_CALCULATOR
        -CopyOnWriteArrayList~TranscriptEntry~ entries
        +getEntries() List~TranscriptEntry~
        +addCourseGrade(Course c, LetterGrade g) void
        +getLatestGradesByCourse() Map~Course,LetterGrade~
        +computeGpa() double
        +computeTotalCredits() int
    }

    class TranscriptEntry {
        -Course course
        -LetterGrade grade
        +getCourse() Course
        +getGrade() LetterGrade
    }

    class LetterGrade {
        <<enumeration>>
        AA
        BA
        BB
        CB
        CC
        DC
        DD
        FD
        FF
        -double coefficient
        +getCoefficient() double
        +isPassing() boolean
    }

    class Enrollment {
        -String enrollmentId
        -Student student
        -Section section
        -LocalDateTime dateOfEnrollment
        -EnrollmentStatus status
        +getEnrollmentId() String
        +getStudent() Student
        +getSection() Section
        +getDateOfEnrollment() LocalDateTime
        +getStatus() EnrollmentStatus
        +setStatus(EnrollmentStatus status) void
    }

    class EnrollmentStatus {
        <<enumeration>>
        ACTIVE
        DROPPED
        WAITLISTED
    }

    class Semester {
        -String name
        -LocalDate registrationStart
        -LocalDate registrationEnd
        +getName() String
        +getRegistrationStart() LocalDate
        +getRegistrationEnd() LocalDate
        +isRegistrationOpen() boolean
    }

    class Course {
        +int MAX_CREDITS
        -String courseCode
        -String title
        -int credits
        -int targetYear
        -List~Course~ prerequisites
        +getCourseCode() String
        +getTitle() String
        +getCredits() int
        +getTargetYear() int
        +getPrerequisites() List~Course~
        +addPrerequisite(Course prerequisite) void
        +removePrerequisite(Course prerequisite) void
    }

    class Section {
        -String sectionId
        -Course course
        -Semester semester
        -String instructorName
        -int quota
        -int enrolledCount
        -List~TimeSlot~ timeSlots
        -Classroom classroom
        -ReentrantLock lock
        +getSectionId() String
        +getCourse() Course
        +getSemester() Semester
        +getInstructorName() String
        +getQuota() int
        +getEnrolledCount() int
        +getTimeSlots() List~TimeSlot~
        +getClassroom() Classroom
        +getOccupancy() Section_Occupancy
        +getLock() ReentrantLock
        +isFull() boolean
    }

    class Section_Occupancy {
        <<record>>
        -int enrolledCount
        -int quota
    }

    class TimeSlot {
        +LocalTime EARLIEST_START
        +LocalTime LATEST_END
        -DayOfWeek day
        -LocalTime startHour
        -LocalTime endHour
        +overlapsWith(TimeSlot other) boolean
        +parse(String text) TimeSlot
    }

    class DayOfWeek {
        <<enumeration>>
        MON
        TUE
        WED
        THU
        FRI
    }

    class Classroom {
        -String roomId
        -int capacity
        -String building
        +getRoomId() String
        +getCapacity() int
        +getBuilding() String
    }

    class Keys {
        +clean(String value) String
        +fold(String value) String
        +same(String a, String b) boolean
    }

    class EnrollmentRule {
        <<interface>>
        +validate(Student student, Section section) void
    }

    class PrerequisiteCourseRule {
        +validate(Student student, Section section) void
    }

    class CreditLimitRule {
        +int DEFAULT_MAX_CREDITS
        -int maxCredits
        +validate(Student student, Section section) void
    }

    class YearRule {
        +double UPPER_YEAR_MIN_GPA
        +validate(Student student, Section section) void
    }

    class RegistrationPeriodRule {
        +validate(Student student, Section section) void
    }

    class RuntimeException {
        <<JavaSE>>
    }

    class EnrollmentException {
        +EnrollmentException(String message)
    }

    class QuotaExceededException {
        +QuotaExceededException(String message)
    }

    class SectionNotFoundException {
        +SectionNotFoundException(String message)
    }

    User <|-- Student
    User <|-- Staff
    Student *-- Transcript
    Transcript *-- "*" TranscriptEntry
    TranscriptEntry --> Course
    TranscriptEntry --> LetterGrade
    Student "1" --> "*" Enrollment
    Enrollment --> Section
    Enrollment --> EnrollmentStatus
    Course --> "*" Course : prerequisites
    Section --> Course
    Section --> Semester
    Section *-- "*" TimeSlot
    Section ..> Section_Occupancy
    Section o-- "0..1" Classroom
    TimeSlot --> DayOfWeek
    Course ..> Keys
    Semester ..> Keys
    Classroom ..> Keys

    EnrollmentRule <|.. PrerequisiteCourseRule
    EnrollmentRule <|.. CreditLimitRule
    EnrollmentRule <|.. YearRule
    EnrollmentRule <|.. RegistrationPeriodRule
    PrerequisiteCourseRule ..> EnrollmentException : throws
    CreditLimitRule ..> EnrollmentException : throws
    YearRule ..> EnrollmentException : throws
    RegistrationPeriodRule ..> EnrollmentException : throws

    RuntimeException <|-- EnrollmentException
    EnrollmentException <|-- QuotaExceededException
    EnrollmentException <|-- SectionNotFoundException
```

### 2B. Servis Katmanı, Asenkron Raporlama ve Thread-Safe CSV Kalıcılık (`service`, `persistence`)

```mermaid
classDiagram
    direction TB

    class DataStore {
        -CopyOnWriteArrayList~Course~ courses
        -CopyOnWriteArrayList~Section~ sections
        -CopyOnWriteArrayList~Classroom~ classrooms
        -CopyOnWriteArrayList~Semester~ semesters
        -CopyOnWriteArrayList~Student~ students
        -CopyOnWriteArrayList~Staff~ staffMembers
        -CopyOnWriteArrayList~Enrollment~ enrollments
        +getCourses() List~Course~
        +getSections() List~Section~
        +getClassrooms() List~Classroom~
        +getSemesters() List~Semester~
        +getStudents() List~Student~
        +getStaffMembers() List~Staff~
        +getEnrollments() List~Enrollment~
    }

    class FilePersistenceManager {
        -FilePersistenceManager INSTANCE
        +Path DEFAULT_DIR
        +Duration AUTO_SAVE_INTERVAL
        -ReadWriteLock rwLock
        -ReentrantLock saveLock
        -ScheduledExecutorService autoSave
        +getInstance() FilePersistenceManager
        +getRwLock() ReadWriteLock
        +saveAll(DataStore store) void
        +loadAll(DataStore store) LoadResult
        +lockDataFolder() boolean
        +startAutoSave(DataStore store, Consumer onFailure) void
        +stopAutoSave() void
    }

    class LoadResult {
        <<record>>
        -int rejectedRows
        -boolean initialDataCreated
        -boolean defaultAdminAdded
    }

    class DataFiles {
        ~render(DataStore store) Map~String,String~
        ~load(DataStore store, Map~String,String~ files) List~DataFiles_Rejected~
    }

    class DataFiles_Rejected {
        <<record>>
        -String file
        -int lineNumber
        -String reason
        -String raw
    }

    class Csv {
        ~line(List~String~ fields) String
        ~parse(String content) List~Csv_Row~
    }

    class Csv_Row {
        <<record>>
        -int lineNumber
        -List~String~ fields
        -String raw
    }

    class InitialData {
        ~fill(DataStore store, LocalDate today) void
        ~addAdmin(DataStore store) void
    }

    class EnrollmentManager {
        -DataStore dataStore
        -PrerequisiteChecker prerequisiteChecker
        -TimetableConflictChecker conflictChecker
        +enroll(Student student, Section section) Enrollment
        +enrollUnsynchronized(Student student, Section section) Enrollment
        +drop(Student student, Section section) void
    }

    class PrerequisiteChecker {
        -List~EnrollmentRule~ rules
        +getRules() List~EnrollmentRule~
        +checkEligibility(Student student, Section section) void
        +isEligible(Student student, Section section) boolean
    }

    class TimetableConflictChecker {
        +findStudentConflicts(Student student, Section candidate) List~Section~
        +findClassroomConflicts(Section candidate, List~Section~ allSections) List~Section~
    }

    class SectionManager {
        -DataStore dataStore
        -TimetableConflictChecker conflictChecker
        -ReentrantLock MANAGER_LOCK
        +createSection(String id, Course c, Semester sem, String instr, int quota) Section
        +createCourse(String code, String title, int credits, int year) Course
        +createSemester(String name) Semester
        +createClassroom(String roomId, int cap, String building) Classroom
        +updateSection(Section sec) List~Student~
        +deleteSection(String sectionId) List~Enrollment~
        +assignClassroom(Section sec, Classroom room) void
        +unassignClassroom(Section sec) void
        +changeClassroomCapacity(Classroom room, int cap) void
        +updateCourse(Course c, String title, int credits, int year) List~Student~
        +addPrerequisite(Course c, Course prereq) void
        +removePrerequisite(Course c, Course prereq) void
        +setRegistrationPeriod(Semester sem, LocalDate start, LocalDate end) void
    }

    class GpaCalculator {
        +calculateGpa(Transcript transcript) double
        +calculateTotalCredits(Transcript transcript) int
    }

    class PasswordHasher {
        +hash(String password) String
        +matches(String password, String stored) boolean
    }

    class ReportGenerator {
        +long DEFAULT_DELAY_MILLIS
        -DataStore dataStore
        -TimetableConflictChecker conflictChecker
        -ExecutorService worker
        -ReentrantLock queueLock
        -CompletableFuture~Report~ running
        -CompletableFuture~Report~ waiting
        +generateReportAsync() CompletableFuture~Report~
    }

    class Report {
        <<record>>
        -List~SemesterReport~ semesters
        +toText() String
    }

    class SemesterReport {
        <<record>>
        -String semesterName
        -List~SectionOccupancy~ sections
        -List~ClassroomOccupancy~ classrooms
        -List~InstructorLoad~ instructors
        -List~ClassroomConflict~ conflicts
        +toText() String
    }

    class SectionOccupancy {
        <<record>>
        -String sectionId
        -String courseCode
        -int enrolled
        -int quota
        +rate() double
    }

    class ClassroomOccupancy {
        <<record>>
        -String roomId
        -String building
        -int usedMinutes
        -int availableMinutes
        +rate() double
    }

    class InstructorLoad {
        <<record>>
        -String instructorName
        -int sectionCount
        -int studentCount
        -int teachingMinutes
    }

    class ClassroomConflict {
        <<record>>
        -String roomId
        -String building
        -String sectionIdA
        -String sectionIdB
    }

    FilePersistenceManager --> DataStore : reads/writes
    FilePersistenceManager ..> LoadResult : returns
    FilePersistenceManager ..> DataFiles : delegates CSV
    FilePersistenceManager ..> InitialData : seeds default data
    DataFiles ..> Csv
    DataFiles ..> DataFiles_Rejected
    Csv ..> Csv_Row
    InitialData ..> PasswordHasher

    EnrollmentManager --> DataStore
    EnrollmentManager --> PrerequisiteChecker
    EnrollmentManager --> TimetableConflictChecker
    EnrollmentManager ..> FilePersistenceManager : acquires readLock

    SectionManager --> DataStore
    SectionManager --> TimetableConflictChecker
    SectionManager ..> FilePersistenceManager : acquires readLock/writeLock

    ReportGenerator --> DataStore
    ReportGenerator --> TimetableConflictChecker
    ReportGenerator ..> FilePersistenceManager : acquires writeLock for snapshot
    ReportGenerator ..> Report : produces
    Report *-- "*" SemesterReport
    SemesterReport *-- "*" SectionOccupancy
    SemesterReport *-- "*" ClassroomOccupancy
    SemesterReport *-- "*" InstructorLoad
    SemesterReport *-- "*" ClassroomConflict
```

### 2C. JavaFX Sunum Katmanı (`Launcher`, `gui`)

```mermaid
classDiagram
    direction TB

    class Launcher {
        +main(String args) void
    }

    class Application {
        <<JavaFX>>
    }

    class ObsApp {
        -DataStore store
        -FilePersistenceManager files
        -SectionManager sectionManager
        -EnrollmentManager enrollmentManager
        -ReportGenerator reportGenerator
        -Scene scene
        +start(Stage stage) void
        +main(String args) void
    }

    class LoginView {
        +LoginView(DataStore store, Consumer onStudent, Consumer onStaff)
    }

    class AdminView {
        -DataStore store
        -SectionManager manager
        -ReportGenerator reportGenerator
        -int pendingReports
        +AdminView(DataStore store, SectionManager manager, ReportGenerator reportGenerator)
    }

    class StudentPortalView {
        -CourseSearchView courseSearchView
        -MyTimetableView myTimetableView
        -SimulationView simulationView
        +getCourseSearchView() CourseSearchView
        +getMyTimetableView() MyTimetableView
        +getSimulationView() SimulationView
    }

    class CourseSearchView {
        -Student student
        -DataStore dataStore
        -EnrollmentManager enrollmentManager
        +refreshView() void
        ~matchesSectionFilter(Section sec, Semester sem, String code, String instr, String day) boolean
    }

    class MyTimetableView {
        -Student student
        -DataStore dataStore
        -TimetableConflictChecker conflictChecker
        +refreshTimetable() void
        ~filterActiveSectionsBySemester(Student s, Semester sem) List~Section~
        ~hasCellConflict(List~Section~ sections, TimeSlot window) boolean
    }

    class SimulationView {
        ~int TOTAL_STUDENTS
        ~int SECTION_QUOTAS
        +SimulationView()
        ~runSimulationBatch(boolean sync, BiConsumer onStep) SimulationResult
    }

    Launcher ..> ObsApp : launches fat JAR
    Application <|-- ObsApp
    ObsApp ..> LoginView : shows
    ObsApp ..> AdminView : shows for Staff
    ObsApp ..> StudentPortalView : shows for Student
    StudentPortalView *-- CourseSearchView : Tab 1
    StudentPortalView *-- MyTimetableView : Tab 2
    StudentPortalView *-- SimulationView : Tab 3
```

---

## 3. `UML v0` → `Final UML` Mimari Evrim Kontrol Tablosu

| Mimari Alan | `UML v0` Durumu | `Final UML` (Son Kod) Durumu | Değişiklik Nedeni |
| :--- | :--- | :--- | :--- |
| **Çakışma Kontrolü (`TimetableConflictChecker`)** | `hasStudentConflict(...) : boolean`, `hasClassroomConflict(...) : boolean` | `findStudentConflicts(...) : List<Section>`, `findClassroomConflicts(...) : List<Section>` | Çakışma olduğunda sadece `true/false` yerine hangi şubelerle çakıştığını hata mesajında ve haftalık programda gösterebilmek için. |
| **Zaman Dilimi (`TimeSlot`)** | `int startHour`, `int endHour` | `LocalTime startHour`, `LocalTime endHour` + `TimeSlot.parse(String)` | Buçuklu/dakikalı ders saatlerini (`09:30-11:30` vb.) desteklemek ve sahte hücre çakışmalarını önlemek için. |
| **Özel İstisna Hiyerarşisi (`exception`)** | `UML v0`'da ayrı paket olarak gösterilmemişti | `EnrollmentException` $\leftarrow$ `QuotaExceededException`, `SectionNotFoundException` | Kontenjan doluluğu, kayıtsız şube ve akademik kural ihlallerini birbirinden ayırt edip UI ve testlerde net yakalamak için. |
| **Eşzamanlı Veri ve Kilit Mimarisi** | Düz `List<...>` alanları ve bağımsız `FilePersistenceManager` örneği | `DataStore` ve `Transcript` içinde `volatile CopyOnWriteArrayList`, Singleton `FilePersistenceManager.getInstance().getRwLock()` (`readLock -> Student -> Section.lock`) | Kayıt/bırakma devam ederken arka plan otomatik kayıt (`saveAll`) ve asenkron rapor (`ReportGenerator`) snapshot'larında yarım kalmış veri okunmasını ve `ConcurrentModificationException` hatalarını önlemek için. |
| **Çoklu Dönem (Multi-Semester) Kapsamı** | `Student.getCurrentTotalCredits()` tek parametresiz metoddu | `getCurrentTotalCredits(Semester)` aşırı yüklemesi (overload) eklendi | Aktif kredi limitinin (`28`), çift kayıt engelinin ve haftalık programın dönem bazında izole çalışması için. |
| **Asenkron Rapor Modeli (`ReportGenerator`)** | `generateReportAsync() : Thread` | `generateReportAsync() : CompletableFuture<Report>` + immutable `Report`, `SemesterReport`, `SectionOccupancy`, `ClassroomOccupancy`, `InstructorLoad`, `ClassroomConflict` record'ları | Arka plan iş parçacığından tip güvenli rapor sonucu döndürmek ve eşzamanlı rapor isteklerini kuyruklamak için. |
| **Kalıcılık Yardımcıları & Güvenlik** | Tek `FilePersistenceManager` sınıfı | `DataFiles`, `Csv`, `LoadResult`, `InitialData` + `PasswordHasher` (PBKDF2) ve `Keys` (Türkçe karakter katlama) | Harici kütüphane kullanmadan bozuk CSV satırı reddi/raporlaması, atomik dosya yazımı, şifre özetleme ve Türkçe `I`/`ı` uyumlu arama/anahtar eşleşmesi sağlamak için. |
| **JavaFX Arayüz Katmanı (`gui`)** | `UML v0`'da yalnız kavramsal iş bölümünde listelenmişti | `Launcher`, `ObsApp`, `LoginView`, `AdminView`, `StudentPortalView`, `CourseSearchView`, `MyTimetableView`, `SimulationView` | Cross-platform çalıştırılabilir fat JAR giriş noktası (`Launcher`) ve modüler öğrenci/yönetici/simülasyon ekranlarının somutlaşması. |
