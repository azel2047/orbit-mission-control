package com.orbit.model;

import com.orbit.util.ValidationUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Astronaut profile mapped to the {@code astronauts} table. */
public class Astronaut {

    private long astronautId;
    private String fullName;
    private String nationality;
    private String gender;
    private LocalDate dateOfBirth;
    private String specialization;
    private int experienceYears;
    private MedicalStatus medicalStatus = MedicalStatus.FIT;
    private AstronautStatus status = AstronautStatus.AVAILABLE;
    private LocalDateTime createdAt;

    public Astronaut() {
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        ValidationUtil.required(errors, fullName, "Full name");
        ValidationUtil.maxLength(errors, fullName, 100, "Full name");
        ValidationUtil.maxLength(errors, nationality, 50, "Nationality");
        ValidationUtil.maxLength(errors, gender, 20, "Gender");
        ValidationUtil.maxLength(errors, specialization, 100, "Specialization");
        ValidationUtil.range(errors, experienceYears, 0, 60, "Experience years");
        ValidationUtil.notInFuture(errors, dateOfBirth, "Date of birth");
        if (dateOfBirth != null && Period.between(dateOfBirth, LocalDate.now()).getYears() < 18) {
            errors.add("Astronaut must be at least 18 years old.");
        }
        ValidationUtil.required(errors, status, "Status");
        return errors;
    }

    public Integer getAge() {
        return dateOfBirth == null ? null : Period.between(dateOfBirth, LocalDate.now()).getYears();
    }

    public long getAstronautId() { return astronautId; }
    public void setAstronautId(long astronautId) { this.astronautId = astronautId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }
    public int getExperienceYears() { return experienceYears; }
    public void setExperienceYears(int experienceYears) { this.experienceYears = experienceYears; }
    public MedicalStatus getMedicalStatus() { return medicalStatus; }
    public void setMedicalStatus(MedicalStatus medicalStatus) { this.medicalStatus = medicalStatus; }
    public AstronautStatus getStatus() { return status; }
    public void setStatus(AstronautStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Astronaut a && astronautId > 0 && astronautId == a.astronautId);
    }

    @Override
    public int hashCode() { return Objects.hash(astronautId); }

    @Override
    public String toString() {
        return fullName + (specialization != null ? " — " + specialization : "");
    }
}
