package it.orbita.consulting.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.util.Strings;

/** Referente di un'azienda cliente. */
@Embeddable
public class ClientContact {

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "job_title", length = 100)
    private @Nullable String jobTitle;

    @Column(length = 254)
    private @Nullable String email;

    @Column(length = 30)
    private @Nullable String phone;

    protected ClientContact() {}

    public ClientContact(String name, @Nullable String jobTitle, @Nullable String email, @Nullable String phone) {
        this.name = Strings.requireText(name, "Nome del referente");
        this.jobTitle = Strings.trimToNull(jobTitle);
        this.email = Strings.trimToNull(email);
        this.phone = Strings.trimToNull(phone);
    }

    public String getName() {
        return name;
    }

    public @Nullable String getJobTitle() {
        return jobTitle;
    }

    public @Nullable String getEmail() {
        return email;
    }

    public @Nullable String getPhone() {
        return phone;
    }
}
