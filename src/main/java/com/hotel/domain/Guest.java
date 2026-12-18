package com.hotel.domain;

/** A person with an account: books rooms (USER) or manages the hotel (ADMIN). */
public final class Guest {

    private Long id;
    private String name;
    private String email;
    private String phone;
    private String passwordHash = "";
    private Role role = Role.USER;

    public Guest(Long id, String name, String email, String phone) {
        this.id = id;
        setName(name);
        setEmail(email);
        this.phone = phone == null ? "" : phone;
    }

    public Guest(String name, String email, String phone) {
        this(null, name, email, phone);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Name must not be blank");
        this.name = name.trim();
    }

    public String getEmail() { return email; }
    public void setEmail(String email) {
        if (email == null || !email.contains("@")) throw new IllegalArgumentException("Email is invalid: " + email);
        this.email = email.trim().toLowerCase();
    }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone == null ? "" : phone; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    @Override
    public String toString() {
        return "Guest{id=" + id + ", name='" + name + "', email='" + email + "', role=" + role + "}";
    }
}
