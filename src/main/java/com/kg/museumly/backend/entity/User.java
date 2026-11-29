package com.kg.museumly.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Why each piece:
 *
 * @Entity tells JPA: this class maps to a database table. @Table(name = "users") says which one —
 * without it, JPA would guess the table name from the class name (User → maybe user), so being explicit avoids mismatches.
 * @Id marks the primary key field. Unlike auto-increment integer IDs, JPA won’t generate this value
 * for you — your SQL default (gen_random_uuid()) does that, at the database level, on insert. So no @GeneratedValue here.
 * @Column(name = "google_sub", ...) — Java convention is camelCase (googleSub), SQL convention
 * is snake_case (google_sub). JPA doesn’t guess this mapping reliably across all setups, so being explicit avoids surprises.
 * I didn’t add it to email or id since those names are already identical in both conventions.
 * Instant createdAt — maps to timestamptz. Instant is Java’s “a single point in time, UTC,
 * no timezone ambiguity” type, which matches your timestamptz decision.
 * (LocalDateTime would be the wrong choice here — it has no timezone concept at all.)
 * The no-arg protected User() constructor — JPA/Hibernate builds objects via
 * reflection without calling your constructor, but it still requires some
 * constructor to exist. protected (not public) signals “this is for the framework,
 * not for you to call” while still satisfying that requirement.
 * The real constructor plus getters, no setters. The only thing that changes after creation is the Google profile
 * (displayName, pictureUrl), and only through updateProfile(), which copies Google's values on each login, nulls included.
 * memberNumber is the public, unique number shown to users; it's assigned once and never changes.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(name = "google_sub", nullable = false, unique = true)
    private String googleSub;

    @Column(nullable = false)
    private String email;

    public String getDisplayName() {
        return displayName;
    }

    public String getPictureUrl() {
        return pictureUrl;
    }

    public int getMemberNumber() {
        return memberNumber;
    }

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "picture_url")
    private String pictureUrl;

    @Column(name = "member_number", nullable = false, unique = true)
    private int memberNumber;

    @Column(name = "created_at" , nullable = false)
    private Instant createdAt;

    // jpa requires it.
    protected User(){

    }

    public User(UUID id, String googleSub, String email, int memberNumber,
                String displayName, String pictureUrl, Instant createdAt) {
        this.id = id;
        this.googleSub = googleSub;
        this.email = email;
        this.memberNumber = memberNumber;
        this.displayName = displayName;
        this.pictureUrl = pictureUrl;
        this.createdAt = createdAt;
    }
    public void updateProfile(String displayName, String pictureUrl) {
        this.displayName = displayName;
        this.pictureUrl = pictureUrl;
    }
    public UUID getId() {
        return id;
    }

    public String getGoogleSub() {
        return googleSub;
    }

    public String getEmail() {
        return email;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
