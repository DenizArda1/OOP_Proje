# Senaryo 1 — UML Sequence Diyagramı (Eşzamanlı Ders Kaydı)

> [!NOTE]
> Bu diyagram şartname **Bölüm 4 ("Draw one UML sequence diagram for Scenario 1 (enrollment under concurrency)")** maddesi için hazırlanmıştır ve `EnrollmentManager.java` ile `SimulationView.java` içindeki nihai küresel kilit hiyerarşisiyle (**`FilePersistenceManager.readLock()` -> `synchronized(Student)` -> `Section.ReentrantLock`**) birebir eşleşir.

```mermaid
sequenceDiagram
    autonumber
    actor User as User
    participant UI as SimulationView (JavaFX)
    participant Gate as CountDownLatch (startGate)
    participant Thread as StudentThread (1..200)
    participant EM as EnrollmentManager
    participant RWLock as FilePersistenceManager.readLock
    participant SecLock as Section.ReentrantLock
    participant PC as PrerequisiteChecker
    participant TC as TimetableConflictChecker
    participant Sec as Section
    participant Stu as Student
    participant Store as DataStore (CopyOnWriteArrayList)

    User->>UI: "Synchronized (Section Lock Active)" seçer ve "Run Simulation" tıklar
    UI->>UI: 5 Section (60, 20, 20, 30, 40) ve 200 Student oluşturur
    loop 200 Öğrenci İçin
        UI->>Thread: start()
        Thread->>Gate: readyLatch.countDown() ve startGate.await()
    end
    UI->>Gate: startGate.countDown() (200 thread aynı anda serbest kalır)

    alt Synchronized Mod (Küresel Hiyerarşik Kilitleme Aktif)
        Thread->>EM: enroll(student, chosenSection)
        activate EM
        EM->>RWLock: lock() (Seviye 1: Paylaşımlı Okuma Kilidi)
        activate RWLock
        EM->>Store: verifySectionExists (registered == chosenSection)
        Note over EM,Stu: Seviye 2 Kilit: synchronized(student)
        EM->>SecLock: lock() (Seviye 3 Kilit)
        activate SecLock
        EM->>Store: verifySectionExists (TOCTOU tekrar doğrulama)
        EM->>PC: checkEligibility(student, chosenSection)
        PC-->>EM: uygun (veya EnrollmentException)
        EM->>TC: findStudentConflicts(student, chosenSection)
        TC-->>EM: empty List (çakışma yok)
        EM->>Sec: isFull()
        alt Kontenjan Uygun (enrolledCount < quota)
            EM->>Sec: setEnrolledCount(enrolledCount + 1)
            EM->>EM: new Enrollment(ACTIVE)
            EM->>Stu: getCurrentEnrollments().add(enrollment)
            EM->>Store: getEnrollments().add(enrollment)
            SecLock-->>EM: unlock() (finally bloğu)
            deactivate SecLock
            RWLock-->>EM: unlock() (finally bloğu)
            deactivate RWLock
            EM-->>Thread: Enrollment nesnesi döner
        else Kontenjan Dolu (enrolledCount >= quota)
            SecLock-->>EM: unlock() (finally bloğu)
            deactivate SecLock
            RWLock-->>EM: unlock() (finally bloğu)
            deactivate RWLock
            EM-->>Thread: throw QuotaExceededException
        end
        deactivate EM
    else Unsynchronized Mod (Tüm Kilitler Devre Dışı)
        Thread->>EM: enrollUnsynchronized(student, chosenSection)
        activate EM
        EM->>Store: verifySectionExists (registered == chosenSection)
        EM->>PC: checkEligibility(student, chosenSection)
        EM->>TC: findStudentConflicts(student, chosenSection)
        EM->>Sec: isFull() (Kilitsiz Check-Then-Act!)
        Note over Thread,Sec: Birden fazla thread aynı anda isFull()==false görür
        EM->>Sec: setEnrolledCount(observedCount + 1) (Atomik olmayan RMW)
        EM->>Stu: getCurrentEnrollments().add(enrollment)
        EM->>Store: getEnrollments().add(enrollment)
        EM-->>Thread: Kontenjan aşımı veya Lost Update oluşur
        deactivate EM
    end

    Thread->>UI: Platform.runLater (uiRefreshPending ile birleştirilmiş canlı bar güncellemesi)
    Note over UI,Store: Tüm 200 thread tamamlandığında (finished == true):
    UI->>Store: countActualActive(sections, store) (tutarlı final sayım)
    UI->>UI: Final barları ve yarış durumu özeti güncellenir
```
