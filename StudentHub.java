import java.util.*;
import java.util.function.*;
import java.util.stream.*;

public class StudentHub {
    public static void main(String[] args) {


        // ---------- Domain ----------
         class Student {
            private final int id;
            private final String name;
            private final String city;
            private final int age;
            private final String email; // may be null

            public Student(int id, String name, String city, int age, String email) {
                this.id = id;
                this.name = name;
                this.city = city;
                this.age = age;
                this.email = email;
            }

            public int getId() {
                return id;
            }

            public String getName() {
                return name;
            }

            public String getCity() {
                return city;
            }

            public int getAge() {
                return age;
            }

            public Optional<String> getEmail() {
                return Optional.ofNullable(email);
            }

            @Override
            public String toString() {
                return "Student{id=%d, name='%s', city='%s', age=%d, email=%s}"
                        .formatted(id, name, city, age, email);
            }
        }

         class Course {
            private final int id;
            private final String title;
            private final String category;
            private final int credits;

            public Course(int id, String title, String category, int credits) {
                this.id = id;
                this.title = title;
                this.category = category;
                this.credits = credits;
            }

            public int getId() {
                return id;
            }

            public String getTitle() {
                return title;
            }

            public String getCategory() {
                return category;
            }

            public int getCredits() {
                return credits;
            }

            @Override
            public String toString() {
                return "Course{id=%d, title='%s', category='%s', credits=%d}"
                        .formatted(id, title, category, credits);
            }
        }

         class Enrollment {
            private final int studentId;
            private final int courseId;
            private final Double grade; // may be null when not graded yet

            public Enrollment(int studentId, int courseId, Double grade) {
                this.studentId = studentId;
                this.courseId = courseId;
                this.grade = grade;
            }

            public int getStudentId() {
                return studentId;
            }

            public int getCourseId() {
                return courseId;
            }

            public Optional<Double> getGrade() {
                return Optional.ofNullable(grade);
            }

            @Override
            public String toString() {
                return "Enrollment{studentId=%d, courseId=%d, grade=%s}"
                        .formatted(studentId, courseId, grade);
            }
        }

        // ---------- Fake Repository ----------
         class Repo {
            final List<Student> students = List.of(
                    new Student(1, "Ali", "Rabat", 22, "ali@example.com"),
                    new Student(2, "Sara", "Casablanca", 19, null),
                    new Student(3, "Mohamed", "Rabat", 30, "mohamed@example.com"),
                    new Student(4, "Omar", "Marrakech", 17, null),
                    new Student(5, "Aya", "Tangier", 24, "aya@example.com")
            );

            final List<Course> courses = List.of(
                    new Course(10, "Java Programming", "CS", 6),
                    new Course(11, "Databases", "CS", 5),
                    new Course(12, "Statistics", "Math", 4),
                    new Course(13, "Web Development", "CS", 5)
            );

            final List<Enrollment> enrollments = List.of(
                    new Enrollment(1, 10, 15.5),
                    new Enrollment(1, 11, 13.0),
                    new Enrollment(2, 10, null),     // not graded yet → Optional.empty()
                    new Enrollment(2, 13, 14.0),
                    new Enrollment(3, 10, 16.5),
                    new Enrollment(3, 11, 12.0),
                    new Enrollment(3, 12, 11.5),
                    new Enrollment(4, 10, 9.0),
                    new Enrollment(5, 13, 17.0)
            );

            // Lookups returning Optional
            Optional<Student> findStudentById(int id) {
                return students.stream().filter(s -> s.getId() == id).findFirst();
            }

            Optional<Course> findCourseById(int id) {
                return courses.stream().filter(c -> c.getId() == id).findFirst();
            }
        }

        // ---------- Service Layer (Streams + Optional + Lambdas) ----------
         class StudentService {
            private final Repo repo;

            public StudentService(Repo repo) {
                this.repo = repo;
            }

            // 1) Generic search using a Lambda Predicate
            List<Student> searchStudents(Predicate<Student> predicate) {
                return repo.students.stream().filter(predicate).toList();
            }

            // 2) Students from a city, sorted by name
            List<Student> studentsFromCitySorted(String city) {
                return repo.students.stream()
                        .filter(s -> s.getCity().equalsIgnoreCase(city))
                        .sorted(Comparator.comparing(Student::getName))
                        .toList();
            }

            // 3) Student emails (Optional → default)
            Map<Integer, String> studentEmailsOrDefault(String defaultEmail) {
                return repo.students.stream()
                        .collect(Collectors.toMap(
                                Student::getId,
                                s -> s.getEmail().orElse(defaultEmail)
                        ));
            }

            // 4) Course titles for a given student (join enrollments→courses)
            List<String> courseTitlesForStudent(int studentId) {
                return repo.enrollments.stream()
                        .filter(e -> e.getStudentId() == studentId)
                        .map(Enrollment::getCourseId)
                        .map(repo::findCourseById)              // Stream<Optional<Course>>
                        .flatMap(Optional::stream)              // Stream<Course>
                        .map(Course::getTitle)
                        .distinct()
                        .toList();
            }

            // 5) Average grade per student (ignoring missing grades)
            OptionalDouble averageGradeForStudent(int studentId) {
                return repo.enrollments.stream()
                        .filter(e -> e.getStudentId() == studentId)
                        .map(Enrollment::getGrade)              // Optional<Double>
                        .flatMap(Optional::stream)              // Stream<Double>
                        .mapToDouble(Double::doubleValue)
                        .average();                              // OptionalDouble
            }

            // 6) Top N students by GPA (average of available grades)
            List<Map.Entry<Student, Double>> topStudentsByGpa(int topN) {
                // Compute GPA per studentId
                Map<Integer, Double> gpaByStudent = repo.enrollments.stream()
                        .collect(Collectors.groupingBy(
                                Enrollment::getStudentId,
                                Collectors.collectingAndThen(
                                        Collectors.mapping(Enrollment::getGrade, Collectors.toList()),
                                        grades -> {
                                            var present = grades.stream().flatMap(Optional::stream)
                                                    .mapToDouble(Double::doubleValue).toArray();
                                            if (present.length == 0) return Double.NaN; // no grades
                                            return Arrays.stream(present).average().orElse(Double.NaN);
                                        }
                                )
                        ));

                // Join with Student objects, drop NaN, sort desc
                return gpaByStudent.entrySet().stream()
                        .map(e -> {
                            Optional<Student> s = repo.findStudentById(e.getKey());
                            return s.<Map.Entry<Student, Double>>map(student ->
                                    Map.entry(student, e.getValue())
                            ).orElse(null);
                        })
                        .filter(Objects::nonNull)
                        .filter(entry -> !entry.getValue().isNaN())
                        .sorted(Map.Entry.<Student, Double>comparingByValue().reversed())
                        .limit(topN)
                        .toList();
            }

            // 7) Pass rate (percentage of graded enrollments with grade >= passMark)
            double passRate(double passMark) {
                long graded = repo.enrollments.stream().filter(e -> e.getGrade().isPresent()).count();
                if (graded == 0) return 0.0;
                long passed = repo.enrollments.stream()
                        .map(Enrollment::getGrade).flatMap(Optional::stream)
                        .filter(g -> g >= passMark)
                        .count();
                return (passed * 100.0) / graded;
            }

            // 8) Group students by city
            Map<String, List<Student>> groupByCity() {
                return repo.students.stream().collect(Collectors.groupingBy(Student::getCity));
            }

            // 9) Total credits for a student (sum of enrolled course credits)
            int totalCreditsForStudent(int studentId) {
                return repo.enrollments.stream()
                        .filter(e -> e.getStudentId() == studentId)
                        .map(Enrollment::getCourseId)
                        .map(repo::findCourseById)
                        .flatMap(Optional::stream)
                        .mapToInt(Course::getCredits)
                        .sum();
            }
        }

        // ---------- Demo ----------

        Repo repo = new Repo();
        StudentService svc = new StudentService(repo);

        System.out.println("1) Search with a Lambda Predicate (age >= 20):");
        var adults = svc.searchStudents(s -> s.getAge() >= 20);
        adults.forEach(System.out::println);

        System.out.println("\n2) Students from Rabat sorted by name:");
        svc.studentsFromCitySorted("Rabat").forEach(System.out::println);

        System.out.println("\n3) Student emails (Optional → default):");
        var emails = svc.studentEmailsOrDefault("no-email@default.com");
        emails.forEach((id, mail) -> System.out.println(id + " -> " + mail));

        System.out.println("\n4) Course titles for student #3:");
        System.out.println(svc.courseTitlesForStudent(3));

        System.out.println("\n5) Average grade for student #1:");
        var avg1 = svc.averageGradeForStudent(1);
        System.out.println(avg1.isPresent() ? avg1.getAsDouble() : "No grades");

        System.out.println("\n6) Top 3 students by GPA:");
        svc.topStudentsByGpa(3).forEach(e ->
                System.out.println(e.getKey().getName() + " -> " + String.format(Locale.US, "%.2f", e.getValue()))
        );

        System.out.println("\n7) Pass rate (>= 10.0): " + String.format(Locale.US, "%.2f%%", svc.passRate(10.0)));

        System.out.println("\n8) Group by city:");
        svc.groupByCity().forEach((city, list) ->
                System.out.println(city + " -> " + list.stream().map(Student::getName).toList())
        );

        System.out.println("\n9) Total credits for student #1:");
        System.out.println(svc.totalCreditsForStudent(1) + " ECTS");
    }
}
