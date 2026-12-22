package it.orbita.ecommerce.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Chi ha comprato, copiato sull'ordine: vale per l'ospite e per chi ha un account. */
@Embeddable
public class OrderCustomer {

    @Column(nullable = false, length = 200)
    private String email;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(length = 50)
    private @Nullable String phone;

    protected OrderCustomer() {}

    public OrderCustomer(String email, String firstName, String lastName, @Nullable String phone) {
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
    }

    /** Un marketplace puo' non dire chi ha comprato. */
    boolean isAnonymous() {
        return firstName.isBlank() && lastName.isBlank();
    }

    /** Vuota se il marketplace non la comunica. */
    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public @Nullable String getPhone() {
        return phone;
    }
}
