# BLM2012 Proje UML Sınıf Diyagramı (Revize Edilmiş UML v0 Referansı)

> [!IMPORTANT]
> **Şimdi Yapılacak Adım:** Bu revize edilmiş şemayı kağıda elle çizip net bir fotoğrafını çekin (**UML v0**). Aşağıdaki 4. bölümde yer alan 5 eleştiri ve kararınızı da `Design Notebook` ve `AI Interaction Log` belgeleriniz için saklayın.

---

## 1. Revize Edilmiş UML Sınıf Diyagramı

```mermaid
classDiagram
    direction TB

    %% ==================== USER & STUDENT MODULE ====================
    class User {
        <<abstract>>
        #String id
        #String name
        #String surname
        #String password
    }

    class Staff {
        -String title
    }

    class Student {
        -int year
        -Transcript transcript
        -List~Enrollment~ currentEnrollments
        +getStudentId() String
        +getCurrentTotalCredits() int
    }

    class Enrollment {
        -String enrollmentId
        -Student student
        -Section section
        -LocalDateTime dateOfEnrollment
        -EnrollmentStatus status
    }

    class EnrollmentStatus {
        <<enumeration>>
        ACTIVE
        DROPPED
        WAITLISTED
    }

    class Transcript {
        -List~TranscriptEntry~ entries
        +addCourseGrade(Course c, LetterGrade g) void
    }

    class TranscriptEntry {
        -Course course
        -LetterGrade grade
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

    %% ==================== ACADEMIC CATALOGUE MODULE ====================
    class Semester {
        -String name
        -LocalDate registrationStart
        -LocalDate registrationEnd
        +isRegistrationOpen() boolean
    }

    class Course {
        -String courseCode
        -String title
        -int credits
        -int targetYear
        -List~Course~ prerequisites
        +addPrerequisite(Course c) void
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
        +isFull() boolean
        +getLock() ReentrantLock
    }

    class TimeSlot {
        -DayOfWeek day
        -LocalTime startHour
        -LocalTime endHour
        +overlapsWith(TimeSlot other) boolean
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
    }

    %% ==================== RULES (POLYMORPHISM) ====================
    class EnrollmentRule {
        <<interface>>
        +validate(Student s, Section sec) void
    }

    class PrerequisiteCourseRule {
        +validate(Student s, Section sec) void
    }

    class CreditLimitRule {
        -int maxCredits
        +validate(Student s, Section sec) void
    }

    class YearRule {
        +validate(Student s, Section sec) void
    }

    class RegistrationPeriodRule {
        +validate(Student s, Section sec) void
    }

    %% ==================== CENTRAL DATA & PERSISTENCE ====================
    class DataStore {
        -CopyOnWriteArrayList~Course~ courses
        -CopyOnWriteArrayList~Section~ sections
        -CopyOnWriteArrayList~Classroom~ classrooms
        -CopyOnWriteArrayList~Semester~ semesters
        -CopyOnWriteArrayList~Student~ students
        -CopyOnWriteArrayList~Staff~ staffMembers
        -CopyOnWriteArrayList~Enrollment~ enrollments
    }

    class FilePersistenceManager {
        -ReadWriteLock rwLock
        +saveAll(DataStore store) void
        +loadAll(DataStore store) void
    }

    %% ==================== SERVICES & MANAGERS ====================
    class SectionManager {
        -DataStore dataStore
        -TimetableConflictChecker conflictChecker
        +createSection(String id, Course c, Semester sem, String instr, int quota) Section
        +updateSection(Section sec) void
        +deleteSection(String sectionId) void
        +assignClassroom(Section sec, Classroom room) void
    }

    class EnrollmentManager {
        -DataStore dataStore
        -PrerequisiteChecker prerequisiteChecker
        -TimetableConflictChecker conflictChecker
        +enroll(Student s, Section sec) Enrollment
        +enrollUnsynchronized(Student s, Section sec) Enrollment
        +drop(Student s, Section sec) void
    }

    class PrerequisiteChecker {
        -List~EnrollmentRule~ rules
        +checkEligibility(Student s, Section sec) void
    }

    class TimetableConflictChecker {
        +findStudentConflicts(Student s, Section candidate) List~Section~
        +findClassroomConflicts(Section candidate, List~Section~ allSections) List~Section~
    }

    class GpaCalculator {
        +calculateGpa(Transcript t) double
        +calculateTotalCredits(Transcript t) int
    }

    class ReportGenerator {
        -DataStore dataStore
        +generateReportAsync() Thread
    }

    %% ==================== RELATIONSHIPS ====================
    User <|-- Student
    User <|-- Staff

    Student *-- Transcript : owns
    Transcript *-- TranscriptEntry : contains
    TranscriptEntry --> Course
    TranscriptEntry --> LetterGrade

    Student "1" --> "*" Enrollment : currentEnrollments
    Enrollment --> Section
    Enrollment --> EnrollmentStatus

    Course --> "*" Course : prerequisites
    Section --> Course : of
    Section --> Semester : offeredIn
    Section *-- "1..*" TimeSlot : schedule
    TimeSlot --> DayOfWeek
    Section o-- "0..1" Classroom : assignedTo

    EnrollmentRule <|.. PrerequisiteCourseRule
    EnrollmentRule <|.. CreditLimitRule
    EnrollmentRule <|.. YearRule
    EnrollmentRule <|.. RegistrationPeriodRule
    RegistrationPeriodRule ..> Semester : checks
    YearRule ..> Course : checks targetYear
    PrerequisiteChecker o-- "*" EnrollmentRule : checks

    DataStore o-- "*" Course
    DataStore o-- "*" Section
    DataStore o-- "*" Classroom
    DataStore o-- "*" Semester
    DataStore o-- "*" Student
    DataStore o-- "*" Staff
    DataStore o-- "*" Enrollment

    FilePersistenceManager --> DataStore : reads/writes
    SectionManager --> DataStore
    SectionManager --> TimetableConflictChecker
    EnrollmentManager --> DataStore
    EnrollmentManager --> PrerequisiteChecker
    EnrollmentManager --> TimetableConflictChecker
    EnrollmentManager ..> Enrollment : creates
    GpaCalculator ..> Transcript : computes
    ReportGenerator --> DataStore : analyzes
```

---

## 2. Güncellenmiş Sınıf Sahipliği (İş Bölümü)

| Katman | Kişi 1 | Kişi 2 |
| :--- | :--- | :--- |
| **Model** | `Student`, `Enrollment`, `EnrollmentStatus`, `Transcript`, `TranscriptEntry`, `LetterGrade` | `User`, `Staff`, `Semester`, `Course`, `Section`, `TimeSlot`, `DayOfWeek`, `Classroom` |
| **Kurallar & Servis** | `EnrollmentRule`, `PrerequisiteCourseRule`, `CreditLimitRule`, `YearRule`, `RegistrationPeriodRule`, `PrerequisiteChecker`, `GpaCalculator`, `EnrollmentManager` *(Senaryo 1)* | `SectionManager`, `TimetableConflictChecker`, `ReportGenerator` *(Senaryo 2)* |
| **Veri & Kalıcılık** | — *(Ortak `DataStore` üzerinden okur/yazar)* | `DataStore`, `FilePersistenceManager` *(Thread-safe dosya kayıt/okuma + örnek başlangıç verisi)* |
| **JavaFX GUI** | Ders Arama/Kayıt Ekranı, Ders Programım, Simülasyon Ekranı | Ana Pencere + Login Ekranı, Admin & Asenkron Rapor Ekranı |

---

## 3. Design Notebook & AI Log İçin Kayda Geçen 5 Tasarım Kararınız

> [!TIP]
> Bu 5 madde doğrudan AI'ın ilk UML taslağını reddedip/düzelttiğiniz gerçek mühendislik kararlarıdır; `design_<grupNo>.pdf` ve `ailog_<grupNo>.pdf` içinde kendi cümlelerinizle kullanabilirsiniz.

1. **`Semester` ve `RegistrationPeriodRule` Entegrasyonu:** AI'ın ilk UML taslağında `Semester` sınıfı kopuktu. `Section --> Semester` ilişkisi eklendi ve kayıt dönemi kontrolü `EnrollmentManager` içine gömülmek yerine polimorfik `RegistrationPeriodRule` sınıfı olarak `EnrollmentRule` ailesine bağlandı.
2. **`Course.targetYear` Eklenmesi:** AI `YearRule` sınıfını önermesine rağmen `Course` sınıfına dersin hedef sınıf yılını eklemeyi unutmuştu. `Course` içine `int targetYear` alanı eklenerek kuralın çalışabilir olması sağlandı.
3. **`User.id` Kalıtım Tekrarının Giderilmesi:** AI ilk taslakta hem `User` içinde `id` hem de `Student` içinde `studentId` tanımlayarak veri tekrarına yol açmıştı. `Student.studentId` alanı kaldırılıp üst sınıftaki `id` alanına `getStudentId()` üzerinden erişilmesi kararlaştırıldı.
4. **Şube Bazlı Kilitleme (`Section.lock`) ve Simülasyon Ayrımı:** Tüm `EnrollmentManager`'ı tek kilitle bloklamak yerine her `Section` nesnesine kendi `ReentrantLock` alanı verildi (farklı şubelere paralel kayıt imkanı). Ayrıca üretim metoduna `boolean syncMode` bayrağı sokmak yerine `enroll()` ve `enrollUnsynchronized()` ayrıldı.
5. **Merkezi `DataStore` Mimarisi:** Verilerin servisler arasında dağınık listelerde tutulması yerine tüm koleksiyonları barındıran merkezi bir `DataStore` tasarlandı; `FilePersistenceManager` ve tüm yöneticiler bu tek kaynak üzerinden çalışacak şekilde düzenlendi.
