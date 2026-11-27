package dev.andreijiroh.studentops.projects.oopLabs.finalsProject;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

/**
 * Console entry point for the Doctor and Check-up Appointment module.
 *
 * Two areas, chosen from the main menu:
 *   Appointments  front desk work, booking and cancelling
 *   Staff         manage the doctor and patient registry
 *
 * Everything read from the keyboard goes through nextLine(), which avoids the
 * nextInt() newline trap, and an EOF throws ExitRequested so no loop spins.
 */
public class AppointmentSystem {

    private static final Scanner IN = new Scanner(System.in);
    private static final AppointmentService CLINIC =
            new AppointmentService(new InMemoryAppointmentRepository());
    private static int appointmentCounter = 0;

    public static void main(String[] args) {
        seed();

        try {
            boolean running = true;
            while (running) {
                System.out.println();
                System.out.println("=== Clinic system ===");
                System.out.println("1) Appointments");
                System.out.println("2) Staff: doctors and patients");
                System.out.println("0) Exit");

                switch (readLine("> ")) {
                    case "1" -> appointmentsMenu();
                    case "2" -> staffMenu();
                    case "0" -> running = false;
                    default -> System.out.println("Pick a number from 0 to 2.");
                }
            }
            System.out.println("Goodbye.");
        } catch (ExitRequested done) {
            System.out.println("Goodbye.");
        }
    }

    // ------------------------------------------------------- appointments

    private static void appointmentsMenu() {
        boolean back = false;
        while (!back) {
            System.out.println();
            System.out.println("--- Appointments ---");
            System.out.println("1) Book a check-up");
            System.out.println("2) Book a follow-up");
            System.out.println("3) Show one doctor's agenda");
            System.out.println("4) Cancel an appointment");
            System.out.println("5) List every appointment");
            System.out.println("0) Back");

            switch (readLine("> ")) {
                case "1" -> bookCheckUp();
                case "2" -> bookFollowUp();
                case "3" -> showAgenda(pickDoctor());
                case "4" -> cancelAppointment();
                case "5" -> listAppointments();
                case "0" -> back = true;
                default -> System.out.println("Pick a number from 0 to 5.");
            }
        }
    }

    private static void bookCheckUp() {
        if (guardRegistry()) {
            return;
        }
        Doctor doctor = pickDoctor();
        Patient patient = pickPatient();
        TimeSlot slot = askSlot();

        Appointment appointment =
                new CheckUpAppointment(nextAppointmentId(), doctor, patient, slot);
        CLINIC.book(appointment);
        System.out.println("Booked " + appointment.getId() + ": " + appointment.kind()
                + " with " + doctor.getName() + " for " + patient.getName()
                + ", PHP " + appointment.fee());
    }

    private static void bookFollowUp() {
        if (guardRegistry()) {
            return;
        }
        Doctor doctor = pickDoctor();
        Patient patient = pickPatient();
        TimeSlot slot = askSlot();
        String previous = readLine("Previous appointment id: ");

        Appointment appointment = new FollowUpAppointment(
                nextAppointmentId(), doctor, patient, slot, previous);
        CLINIC.book(appointment);
        System.out.println("Booked " + appointment.getId() + ": " + appointment.kind()
                + " with " + doctor.getName() + " for " + patient.getName()
                + ", PHP " + appointment.fee());
    }

    private static void cancelAppointment() {
        List<Appointment> every = CLINIC.everyAppointment();
        if (every.isEmpty()) {
            System.out.println("Nothing booked yet.");
            return;
        }
        for (int i = 0; i < every.size(); i++) {
            Appointment appointment = every.get(i);
            System.out.println("  " + (i + 1) + ") " + appointment.getId()
                    + "  " + appointment.getSlot()
                    + "  " + appointment.kind()
                    + "  " + appointment.getStatus());
        }
        int index = askNumber("Appointment number: ", 1, every.size()) - 1;
        Appointment appointment = every.get(index);
        String reason = readLine("Reason (optional): ");

        try {
            appointment.cancel(reason);
            System.out.println("Cancelled " + appointment.getId() + ".");
        } catch (IllegalStateException already) {
            System.out.println("Cannot cancel: " + already.getMessage());
        }
    }

    private static void listAppointments() {
        List<Appointment> every = CLINIC.everyAppointment();
        if (every.isEmpty()) {
            System.out.println("Nothing booked yet.");
            return;
        }
        for (Appointment appointment : every) {
            System.out.println("  " + appointment.getId()
                    + "  " + appointment.getSlot()
                    + "  " + appointment.kind()
                    + "  " + appointment.getDoctor().getName()
                    + " / " + appointment.getPatient().getName()
                    + "  PHP " + appointment.fee()
                    + "  " + appointment.getStatus());
        }
    }

    // -------------------------------------------------------------- staff

    private static void staffMenu() {
        boolean back = false;
        while (!back) {
            System.out.println();
            System.out.println("--- Staff: registry ---");
            System.out.println("1) Add a doctor");
            System.out.println("2) Add a patient");
            System.out.println("3) List doctors");
            System.out.println("4) List patients");
            System.out.println("5) Remove a doctor");
            System.out.println("6) Remove a patient");
            System.out.println("0) Back");

            switch (readLine("> ")) {
                case "1" -> addDoctor();
                case "2" -> addPatient();
                case "3" -> listDoctors();
                case "4" -> listPatients();
                case "5" -> removeDoctor();
                case "6" -> removePatient();
                case "0" -> back = true;
                default -> System.out.println("Pick a number from 0 to 6.");
            }
        }
    }

    private static void addDoctor() {
        String id = askNewId("Doctor id (blank to auto-assign): ", true);
        String name = askNonBlank("Full name: ");
        String contact = askNonBlank("Contact number: ");
        String license = askNonBlank("PRC license number: ");
        Specialization specialization = pickSpecialization();

        try {
            String feeInput = readLine("Consultation fee in PHP, or blank for the default: ");
            Doctor doctor;
            if (feeInput.isBlank()) {
                doctor = new Doctor(id, name, contact, license, specialization, Doctor.DEFAULT_FEE);
            } else {
                doctor = new Doctor(id, name, contact, license, specialization,
                        new BigDecimal(feeInput));
            }
            CLINIC.registerDoctor(doctor);
            System.out.println("Added " + doctor.describe());
        } catch (IllegalArgumentException rejected) {
            System.out.println("Not saved: " + rejected.getMessage());
        }
    }

    private static void addPatient() {
        String id = askNewId("Patient id (blank to auto-assign): ", false);
        String name = askNonBlank("Full name: ");
        String contact = askNonBlank("Contact number: ");
        String philhealth = readLine("PhilHealth number, or blank if none: ");

        try {
            Patient patient = philhealth.isBlank()
                    ? new Patient(id, name, contact)
                    : new Patient(id, name, contact, philhealth);
            CLINIC.registerPatient(patient);
            System.out.println("Added " + patient.describe());
        } catch (IllegalArgumentException rejected) {
            System.out.println("Not saved: " + rejected.getMessage());
        }
    }

    private static void listDoctors() {
        List<Doctor> doctors = CLINIC.everyDoctor();
        if (doctors.isEmpty()) {
            System.out.println("No doctors registered.");
            return;
        }
        for (Doctor doctor : doctors) {
            System.out.println("  " + doctor.getId() + "  " + doctor.describe()
                    + "  PHP " + doctor.getConsultationFee());
        }
    }

    private static void listPatients() {
        List<Patient> patients = CLINIC.everyPatient();
        if (patients.isEmpty()) {
            System.out.println("No patients registered.");
            return;
        }
        for (Patient patient : patients) {
            System.out.println("  " + patient.getId() + "  " + patient.describe()
                    + "  " + patient.getContactNumber()
                    + (patient.getPhilhealthNumber() == null
                            ? ""
                            : "  PhilHealth " + patient.getPhilhealthNumber()));
        }
    }

    private static void removeDoctor() {
        List<Doctor> doctors = CLINIC.everyDoctor();
        if (doctors.isEmpty()) {
            System.out.println("No doctors registered.");
            return;
        }
        Doctor doctor = pickDoctor();

        if (!CLINIC.agendaFor(doctor.getId()).isEmpty()) {
            System.out.println("Refused: " + doctor.getName()
                    + " still has appointments. Cancel or reassign them first.");
            return;
        }
        if (CLINIC.removeDoctor(doctor.getId())) {
            System.out.println("Removed " + doctor.getName() + ".");
        }
    }

    private static void removePatient() {
        List<Patient> patients = CLINIC.everyPatient();
        if (patients.isEmpty()) {
            System.out.println("No patients registered.");
            return;
        }
        Patient patient = pickPatient();

        if (!CLINIC.appointmentsForPatient(patient.getId()).isEmpty()) {
            System.out.println("Refused: " + patient.getName()
                    + " still has appointments on record.");
            return;
        }
        if (CLINIC.removePatient(patient.getId())) {
            System.out.println("Removed " + patient.getName() + ".");
        }
    }

    private static Specialization pickSpecialization() {
        Specialization[] all = Specialization.values();
        System.out.println("Specialization:");
        for (int i = 0; i < all.length; i++) {
            System.out.println("  " + (i + 1) + ") " + all[i]);
        }
        int index = askNumber("Specialization number: ", 1, all.length) - 1;
        return all[index];
    }

    private static String askNewId(String prompt, boolean doctor) {
        String prefix = doctor ? "D" : "P";
        String suggestion = nextFreeId(prefix, doctor);
        while (true) {
            String value = readLine(prompt + "[" + suggestion + "] ");
            if (value.isBlank()) {
                return suggestion;
            }
            boolean taken = doctor
                    ? CLINIC.findDoctor(value).isPresent()
                    : CLINIC.findPatient(value).isPresent();
            if (!taken) {
                return value;
            }
            suggestion = nextFreeId(prefix, doctor);
            System.out.println("That id is already registered. Next free one is "
                    + suggestion + ".");
        }
    }

    /** Highest existing number for the prefix, plus one, zero padded. */
    private static String nextFreeId(String prefix, boolean doctor) {
        int highest = 0;
        List<String> existing = doctor
                ? CLINIC.everyDoctor().stream().map(Doctor::getId).toList()
                : CLINIC.everyPatient().stream().map(Patient::getId).toList();
        for (String id : existing) {
            if (id.startsWith(prefix + "-")) {
                try {
                    highest = Math.max(highest, Integer.parseInt(id.substring(2)));
                } catch (NumberFormatException ignored) {
                    // ids he typed by hand that are not numeric are simply skipped
                }
            }
        }
        return String.format("%s-%02d", prefix, highest + 1);
    }

    // ------------------------------------------------------------- picking

    private static Doctor pickDoctor() {
        List<Doctor> doctors = CLINIC.everyDoctor();
        if (doctors.isEmpty()) {
            throw new IllegalStateException("no doctors registered yet");
        }
        System.out.println("Doctors:");
        for (int i = 0; i < doctors.size(); i++) {
            System.out.println("  " + (i + 1) + ") " + doctors.get(i).describe());
        }
        return doctors.get(askNumber("Doctor number: ", 1, doctors.size()) - 1);
    }

    private static Patient pickPatient() {
        List<Patient> patients = CLINIC.everyPatient();
        if (patients.isEmpty()) {
            throw new IllegalStateException("no patients registered yet");
        }
        System.out.println("Patients:");
        for (int i = 0; i < patients.size(); i++) {
            System.out.println("  " + (i + 1) + ") " + patients.get(i).describe());
        }
        return patients.get(askNumber("Patient number: ", 1, patients.size()) - 1);
    }

    /** Tells the user to visit the staff menu when the registry is empty. */
    private static boolean guardRegistry() {
        if (CLINIC.everyDoctor().isEmpty()) {
            System.out.println("No doctors yet. Add one in the staff menu first.");
            return true;
        }
        if (CLINIC.everyPatient().isEmpty()) {
            System.out.println("No patients yet. Add one in the staff menu first.");
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------- prompts

    private static TimeSlot askSlot() {
        LocalDate date = askDate();
        LocalTime time = askTime();
        int minutes = askNumber("Duration in minutes (10 to 120): ", 10, 120);
        return new TimeSlot(LocalDateTime.of(date, time), minutes);
    }

    private static LocalDate askDate() {
        while (true) {
            String value = readLine("Date (YYYY-MM-DD): ");
            try {
                return LocalDate.parse(value);
            } catch (DateTimeParseException wrong) {
                System.out.println("That is not a date. Try 2026-11-30.");
            }
        }
    }

    private static LocalTime askTime() {
        while (true) {
            String value = readLine("Time (HH:MM, 24 hour): ");
            try {
                return LocalTime.parse(value);
            } catch (DateTimeParseException wrong) {
                System.out.println("That is not a time. Try 09:30.");
            }
        }
    }

    private static int askNumber(String prompt, int min, int max) {
        while (true) {
            String value = readLine(prompt);
            try {
                int parsed = Integer.parseInt(value);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
            } catch (NumberFormatException wrong) {
                // fall through to the message below
            }
            System.out.println("Enter a whole number from " + min + " to " + max + ".");
        }
    }

    private static String askNonBlank(String prompt) {
        while (true) {
            String value = readLine(prompt);
            if (!value.isBlank()) {
                return value;
            }
            System.out.println("This one cannot be empty.");
        }
    }

    /** Reads one line. Throws when input ends, so no loop can spin forever. */
    private static String readLine(String prompt) {
        System.out.print(prompt);
        if (!IN.hasNextLine()) {
            throw new ExitRequested();
        }
        return IN.nextLine().trim();
    }

    // ------------------------------------------------------------ helpers

    private static String nextAppointmentId() {
        appointmentCounter++;
        return String.format("A-%02d", appointmentCounter);
    }

    private static void showAgenda(Doctor doctor) {
        System.out.println();
        System.out.println("Agenda for " + doctor.describe());
        List<Appointment> agenda = CLINIC.agendaFor(doctor.getId());

        if (agenda.isEmpty()) {
            System.out.println("  nothing booked");
            return;
        }

        BigDecimal scheduledTotal = BigDecimal.ZERO;
        for (Appointment appointment : agenda) {
            System.out.println("  " + appointment.getId()
                    + "  " + appointment.getSlot()
                    + "  " + appointment.kind()
                    + "  " + appointment.getPatient().getName()
                    + "  PHP " + appointment.fee()
                    + "  " + appointment.getStatus());

            if (appointment.getStatus() == Appointment.Status.SCHEDULED) {
                scheduledTotal = scheduledTotal.add(appointment.fee());
            }
        }
        System.out.println("  scheduled total: PHP " + scheduledTotal);
    }

    private static void seed() {
        Doctor cardiologist = new Doctor("D-01", "Maria Santos", "0917-555-0101",
                "PRC-123456", Specialization.CARDIOLOGY, new BigDecimal("800.00"));
        Doctor pediatrician = new Doctor("D-02", "Jose Reyes", "PRC-223344", Specialization.PEDIATRICS);

        Patient juan = new Patient("P-01", "Juan Cruz", "0918-555-0202");
        Patient ana = new Patient("P-02", "Ana Lim", "0919-555-0303", "PH-88112233");

        CLINIC.registerDoctor(cardiologist);
        CLINIC.registerDoctor(pediatrician);
        CLINIC.registerPatient(juan);
        CLINIC.registerPatient(ana);
    }

    /** Thrown when the keyboard closes, so the menu can exit politely. */
    private static final class ExitRequested extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
